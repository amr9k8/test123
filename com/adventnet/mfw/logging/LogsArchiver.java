package com.adventnet.mfw.logging;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FilenameFilter;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class LogsArchiver {
   private static List<HandlerInfo> fileHandlersInfo = new ArrayList<>();
   private static Logger logger = null;

   public static void addHandlerInfo(HandlerInfo info) {
      fileHandlersInfo.add(info);
   }

   static void flushHandlersInfo() {
      fileHandlersInfo = new ArrayList<>();
      logger = null;
   }

   public static void archiveLogs() throws Exception {
      archiveLogs(fileHandlersInfo);
   }

   private static void archiveLogs(List<HandlerInfo> fileHandlersInfo) throws Exception {
      Map<String, Map<String, List<File>>> archDirVsLogFiles = new HashMap<>();
      Map<String, List<File>> logsDirVsDeleteLogFiles = new HashMap<>();
      configure(fileHandlersInfo, archDirVsLogFiles, logsDirVsDeleteLogFiles);
      cleanup(archDirVsLogFiles, logsDirVsDeleteLogFiles);
   }

   private static void cleanup(Map<String, Map<String, List<File>>> archDirVsLogFiles, Map<String, List<File>> logsDirVsDeleteLogFiles) throws Exception {
      for (String archiveDir : archDirVsLogFiles.keySet()) {
         Map<String, List<File>> filePatternVsFiles = archDirVsLogFiles.get(archiveDir);

         for (String prefix : filePatternVsFiles.keySet()) {
            compressAndDeleteLogFiles(prefix, archiveDir, filePatternVsFiles.get(prefix));
         }
      }

      for (String dirName : logsDirVsDeleteLogFiles.keySet()) {
         List<File> deleteFileList = logsDirVsDeleteLogFiles.get(dirName);
         deleteLogFiles(deleteFileList);
      }
   }

   private static void configure(
      List<HandlerInfo> fileHandlersInfo, Map<String, Map<String, List<File>>> archDirVsLogFiles, Map<String, List<File>> logsDirVsDeleteLogFiles
   ) throws ParseException {
      for (HandlerInfo info : fileHandlersInfo) {
         FilenameFilter filter = (dir, name) -> {
            return name != null && name.startsWith(info.getPrefix());
         };
         configure(info, filter, archDirVsLogFiles, logsDirVsDeleteLogFiles);
      }
   }

   private static void configure(
      HandlerInfo info, FilenameFilter filter, Map<String, Map<String, List<File>>> archDirVsLogFiles, Map<String, List<File>> logsDirVsDeleteLogFiles
   ) throws ParseException {
      String dirName = info.getLogDir();
      String prefixStr = info.getPrefix();
      File logDir = new File(dirName);
      File[] filesInLogDir = logDir.listFiles(filter);
      if (filesInLogDir != null && filesInLogDir.length != 0) {
         getLogger().log(Level.FINE, "isArchive enabled for handler {0} ::: {1}", new Object[]{info.getHandlerName(), info.isArchiveEnabled()});
         if (!info.isArchiveEnabled()) {
            List<File> deleteFileList = logsDirVsDeleteLogFiles.get(dirName);
            if (deleteFileList == null) {
               deleteFileList = new ArrayList<>();
            }

            List<File> excludedFiles = new LinkedList<>();

            for (File logFile : filesInLogDir) {
               if (isLogFileOlderThan(logFile.getName(), info)) {
                  deleteFileList.add(logFile);
               } else {
                  excludedFiles.add(logFile);
               }
            }

            logsDirVsDeleteLogFiles.put(dirName, deleteFileList);
         } else {
            String archDir = info.getArchiveDir();
            Map<String, List<File>> filePatternVsFiles = archDirVsLogFiles.get(archDir);
            if (filePatternVsFiles == null) {
               filePatternVsFiles = new HashMap<>();
            }

            List<File> listOfFilesToBeCompress = filePatternVsFiles.get(prefixStr);
            if (listOfFilesToBeCompress == null) {
               listOfFilesToBeCompress = new ArrayList<>();
            }

            List<File> excludedFiles = new LinkedList<>();

            for (File logFilex : filesInLogDir) {
               if (isLogFileOlderThan(logFilex.getName(), info)) {
                  listOfFilesToBeCompress.add(logFilex);
               } else {
                  excludedFiles.add(logFilex);
               }
            }

            filePatternVsFiles.put(prefixStr, listOfFilesToBeCompress);
            archDirVsLogFiles.put(archDir, filePatternVsFiles);
         }
      }
   }

   private static List<File> logFilesOlderOnCurrentDate(File[] filesInLogDir, HandlerInfo info) {
      if (filesInLogDir.length > info.getMaxFilesPerDay()) {
         Arrays.sort(filesInLogDir, Comparator.comparingLong(File::lastModified).reversed());
         return Arrays.asList(filesInLogDir).subList(info.getMaxFilesPerDay(), filesInLogDir.length);
      } else {
         return Collections.emptyList();
      }
   }

   private static void compressAndDeleteLogFiles(String prefix, String archiveDir, List<File> fileNamesList) throws Exception {
      File dir = new File(archiveDir);
      if (fileNamesList.isEmpty()) {
         getLogger().fine("No files in the compress file list hence archive creation ignored");
      } else {
         SimpleDateFormat currentDate = new SimpleDateFormat("dd-MM-yyyy");
         String dateStr = currentDate.format(System.currentTimeMillis());
         String zipFileName = prefix + dateStr + ".zip";
         if (dir.exists()) {
            String[] existingArchiveFiles = dir.list();
            if (existingArchiveFiles != null && existingArchiveFiles.length != 0) {
               List<String> zipFileNamesList = Arrays.asList(existingArchiveFiles);
               int i = 0;

               while (zipFileNamesList.contains(zipFileName)) {
                  zipFileName = prefix + dateStr + "_" + ++i + ".zip";
               }
            }
         }

         getLogger().log(Level.INFO, "Going to create file :: {0}", zipFileName);
         dir.mkdirs();
         zipLogFiles(archiveDir + zipFileName, fileNamesList);
         deleteLogFiles(fileNamesList);
      }
   }

   private static void zipLogFiles(String zipFileName, List<File> fileNamesList) throws Exception {
      try (ZipOutputStream zOut = new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(zipFileName, true)))) {
         int buffer = 2048;
         byte[] data = new byte[buffer];
         List<String> addedNames = new ArrayList<>();

         for (File fileName : fileNamesList) {
            if (addedNames.contains(fileName.getAbsolutePath())) {
               getLogger().warning("Duplicate log file name [" + fileName + "] received, hence ignoring.");
            } else {
               addedNames.add(fileName.getAbsolutePath());
               getLogger().log(Level.INFO, "Adding: {0}", fileName);

               try (BufferedInputStream buffInputStream = new BufferedInputStream(new FileInputStream(fileName), buffer)) {
                  ZipEntry entry = new ZipEntry(fileName.getName());
                  entry.setMethod(8);
                  zOut.putNextEntry(entry);

                  int count;
                  while ((count = buffInputStream.read(data, 0, buffer)) != -1) {
                     zOut.write(data, 0, count);
                  }
               }
            }
         }
      }
   }

   private static void deleteLogFiles(List<File> fileNamesList) {
      List<File> deletedFileList = new ArrayList<>();

      try {
         for (File logFile : fileNamesList) {
            getLogger().log(Level.INFO, "Deleting old log file {0}", logFile.getName());
            logFile.delete();
            deletedFileList.add(logFile);
         }
      } finally {
         fileNamesList.removeAll(deletedFileList);
      }
   }

   private static boolean isLogFileOlderThan(String fileName, HandlerInfo info) throws ParseException {
      int interval = info.getArchiveInterval();
      Calendar modifiedDate = Calendar.getInstance();
      Calendar currentDate = Calendar.getInstance();
      SimpleDateFormat dateFormatter = new SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH);
      StringBuilder strBuff = new StringBuilder(fileName);
      strBuff.delete(0, info.getPrefix().length());
      strBuff.delete(strBuff.length() - info.getSuffix().length(), strBuff.length());
      String createdDate = strBuff.toString();
      currentDate.setTimeInMillis(System.currentTimeMillis());
      modifiedDate.setTimeInMillis(dateFormatter.parse(createdDate).getTime());
      long olderThan = (currentDate.getTime().getTime() - modifiedDate.getTime().getTime()) / 86400000L;
      return olderThan >= interval;
   }

   private static Logger getLogger() {
      if (logger == null) {
         logger = Logger.getLogger(LogsArchiver.class.getName());
      }

      return logger;
   }

   static void archiveOrDeleteLogs(HandlerInfo info, String fileName) throws Exception {
      File fileToArchive = new File(info.getLogDir(), fileName);
      if (fileToArchive.exists()) {
         Map<String, Map<String, List<File>>> archDirVsLogFiles = new HashMap<>();
         Map<String, List<File>> logsDirVsDeleteLogFiles = new HashMap<>();
         List<File> fileList = Collections.singletonList(fileToArchive);
         if (info.isArchiveEnabled()) {
            Map<String, List<File>> filePatternVsFiles = new HashMap<>(1);
            filePatternVsFiles.put(info.getPrefix(), fileList);
            archDirVsLogFiles.put(info.getArchiveDir(), filePatternVsFiles);
         } else {
            logsDirVsDeleteLogFiles.put(info.getLogDir(), fileList);
         }

         cleanup(archDirVsLogFiles, logsDirVsDeleteLogFiles);
      }
   }

   static void archiveLogs(HandlerInfo info, FilenameFilter filter) throws Exception {
      Map<String, Map<String, List<File>>> archDirVsLogFiles = new HashMap<>();
      Map<String, List<File>> logsDirVsDeleteLogFiles = new HashMap<>();
      configure(info, filter, archDirVsLogFiles, logsDirVsDeleteLogFiles);
      configureDailyLogs(info, filter, archDirVsLogFiles, logsDirVsDeleteLogFiles);
      cleanup(archDirVsLogFiles, logsDirVsDeleteLogFiles);
   }

   private static void configureDailyLogs(
      HandlerInfo info, FilenameFilter filter, Map<String, Map<String, List<File>>> archDirVsLogFiles, Map<String, List<File>> logsDirVsDeleteLogFiles
   ) {
      String dirName = info.getLogDir();
      String prefixStr = info.getPrefix();
      File logDir = new File(dirName);
      File[] filesInLogDir = logDir.listFiles(filter);
      if (filesInLogDir != null && filesInLogDir.length != 0) {
         getLogger().log(Level.INFO, "isArchive enabled for handler {0} ::: {1}", new Object[]{info.getHandlerName(), info.isArchiveEnabled()});
         if (!info.isArchiveEnabled()) {
            List<File> deleteFileList = logsDirVsDeleteLogFiles.get(dirName);
            if (deleteFileList == null) {
               deleteFileList = new ArrayList<>();
            }

            deleteFileList.addAll(logFilesOlderOnCurrentDate(filesInLogDir, info));
            logsDirVsDeleteLogFiles.put(dirName, deleteFileList);
         } else {
            String archDir = info.getArchiveDir();
            Map<String, List<File>> filePatternVsFiles = archDirVsLogFiles.get(archDir);
            if (filePatternVsFiles == null) {
               filePatternVsFiles = new HashMap<>();
            }

            List<File> listOfFilesToBeCompress = filePatternVsFiles.get(prefixStr);
            if (listOfFilesToBeCompress == null) {
               listOfFilesToBeCompress = new ArrayList<>();
            }

            listOfFilesToBeCompress.addAll(logFilesOlderOnCurrentDate(filesInLogDir, info));
            filePatternVsFiles.put(prefixStr, listOfFilesToBeCompress);
            archDirVsLogFiles.put(archDir, filePatternVsFiles);
         }
      }
   }
}
