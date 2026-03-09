package com.zoho.waf.util;

import com.google.common.io.ByteStreams;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.FilenameFilter;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class FileUtil {
   private static final Logger LOGGER = Logger.getLogger(FileUtil.class.getName());
   public static final String USER_HOME = System.getProperty("user.home");

   public static String getUserHomeDir() {
      return USER_HOME;
   }

   public static Map<String, String> getLoadedPropertiesMap(String fileName) throws Exception {
      return new HashMap<>(getLoadedProperties(fileName));
   }

   public static Properties getLoadedProperties(String fileName) throws IOException {
      return getLoadedProperties(new File(fileName));
   }

   public static Properties getLoadedProperties(File propFile) throws IOException {
      Properties props = new Properties();
      getLoadedProperties(props, propFile);
      return props;
   }

   private static void getLoadedProperties(Properties prop, File propFile) throws IOException {
      InputStream propStream = null;

      try {
         propStream = new FileInputStream(propFile);
         prop.load(propStream);
      } finally {
         IOUtil.close(propStream);
      }
   }

   public static Map<String, String> getLoadedPropertiesMap(Properties props, InputStream propStream) throws Exception {
      try {
         props.load(propStream);
      } finally {
         IOUtil.close(propStream);
      }

      return new HashMap<>(props);
   }

   public static boolean deleteDir(String dirName) {
      return deleteDir(new File(dirName));
   }

   public static boolean deleteDir(File dir) {
      if (dir.isDirectory()) {
         String[] children = dir.list();

         for (int i = 0; i < children.length; i++) {
            boolean success = deleteDir(new File(dir, children[i]));
            if (!success) {
               return false;
            }
         }
      }

      return dir.delete();
   }

   public static byte[] readFile(File file) throws IOException {
      return readFile(file, 1048576);
   }

   public static byte[] readFile(File file, int maxLength) throws IOException {
      if (file.length() > maxLength) {
         throw new IllegalStateException("File size cannot be more than 1MB. File length: " + file.length());
      } else {
         FileInputStream fis = null;

         byte[] var4;
         try {
            fis = new FileInputStream(file);
            byte[] dataBytes = new byte[(int)file.length()];
            ByteStreams.readFully(fis, dataBytes);
            var4 = dataBytes;
         } finally {
            IOUtil.close(fis);
         }

         return var4;
      }
   }

   public static String readFileAsString(String file) throws IOException {
      return readFileAsString(new File(file));
   }

   public static String readFileAsString(File file) throws IOException {
      return new String(readFile(file));
   }

   public static void writeFile(byte[] bytes, File target) throws IOException {
      writeFile(new ByteArrayInputStream(bytes), target);
   }

   public static void writeFile(InputStream in, File target) throws IOException {
      writeFile(in, target, false);
   }

   public static void writeFile(InputStream in, File target, boolean append) throws IOException {
      FileOutputStream fileOutputStream = null;

      try {
         fileOutputStream = new FileOutputStream(target, append);
         ByteStreams.copy(in, fileOutputStream);
      } finally {
         IOUtil.close(fileOutputStream);
         IOUtil.close(in);
      }
   }

   public static void writeFile(String fileName, String fileContent) throws IOException {
      writeFile(new File(fileName), false, fileContent);
   }

   public static void writeFile(File file, String fileContent) throws IOException {
      writeFile(file, false, fileContent);
   }

   public static void writeFile(File file, boolean isAppend, String fileContent) throws IOException {
      createDirAndWriteFile(file, isAppend, fileContent, false);
   }

   public static void createDirAndWriteFile(File file, String fileContent) throws IOException {
      createDirAndWriteFile(file, false, fileContent, true);
   }

   public static void createDirAndWriteFile(File file, boolean isAppend, String fileContent) throws IOException {
      createDirAndWriteFile(file, isAppend, fileContent, true);
   }

   public static void createDirAndWriteFile(File file, boolean isAppend, String fileContent, boolean createDir) throws IOException {
      if (createDir) {
         File parentFile = file.getParentFile();
         createDirIfNotExists(parentFile.getAbsolutePath());
      }

      FileWriter writer = null;

      try {
         writer = new FileWriter(file, isAppend);
         writer.write(fileContent);
      } finally {
         IOUtil.close(writer);
      }
   }

   public static void createDir(String dirPath) {
      File logDir = new File(dirPath);
      logDir.mkdirs();
   }

   public static boolean createDirIfNotExists(String dirPath) {
      File logDir = new File(dirPath);
      return !logDir.exists() ? logDir.mkdirs() : true;
   }

   public static File[] filterFilesStartsWith(File dir, String startsWithStr) {
      if (!dir.exists()) {
         LOGGER.log(Level.INFO, "File path {0} does not exists.", dir.getName());
         return null;
      } else {
         FilenameFilter filter = (dir1, name) -> {
            return name.startsWith(startsWithStr);
         };
         return dir.listFiles(filter);
      }
   }

   public static File[] filterFilesNotStartsWith(File dir, String startsWithStr) {
      if (!dir.exists()) {
         LOGGER.log(Level.INFO, "File path {0} does not exists.", dir.getName());
         return null;
      } else {
         FilenameFilter filter = (dir1, name) -> {
            return !name.startsWith(startsWithStr);
         };
         return dir.listFiles(filter);
      }
   }

   public static boolean deleteFiles(File[] files) {
      return deleteFiles(files, true);
   }

   public static boolean deleteFiles(File[] files, boolean log) {
      if (files == null) {
         LOGGER.log(Level.INFO, "Skipped Removing files, Getting empty file list.");
         return false;
      } else {
         for (File file : files) {
            if (!file.delete()) {
               LOGGER.log(Level.INFO, "old file {0} deletion failed", file.getName());
               return false;
            }

            if (log) {
               LOGGER.log(Level.INFO, "old file {0} removed successfully", file.getName());
            }
         }

         return true;
      }
   }

   public static boolean isGZipped(String path) {
      int magic = 0;

      try {
         RandomAccessFile raf = new RandomAccessFile(path, "r");
         magic = raf.read() & 0xFF | raf.read() << 8 & 0xFF00;
         raf.close();
      } catch (Exception var3) {
         LOGGER.log(Level.FINEST, "Error in reading first 2 bytes {0}", path);
      }

      return magic == 35615;
   }

   public static List<String> getContainsDirectory(String path) {
      List<String> dirlist = new ArrayList<>();
      File[] files = new File(path).listFiles();
      if (files != null) {
         for (int i = 0; i < files.length; i++) {
            if (files[i].isDirectory()) {
               dirlist.add(files[i].getName());
            }
         }
      }

      return dirlist;
   }

   private static List<String> getFilteredFileOrDirectoryList(String path, String patternRegex, boolean isFile) {
      List<String> filelist = new ArrayList<>();
      File file = new File(path);
      FilenameFilter filter = (dir, name) -> {
         return name.matches(patternRegex);
      };
      File[] files = file.listFiles(filter);
      if (files == null) {
         return filelist;
      } else {
         for (int i = 0; i < files.length; i++) {
            if (isFile && files[i].isFile() || !isFile && files[i].isDirectory()) {
               filelist.add(files[i].getName());
            }
         }

         return filelist;
      }
   }

   public static List<String> getFilteredFileList(String path, String patternRegex) {
      return getFilteredFileOrDirectoryList(path, patternRegex, true);
   }

   public static List<String> getFilteredDirectoryList(String path, String patternRegex) {
      return getFilteredFileOrDirectoryList(path, patternRegex, false);
   }

   public static String[] filterFilesNames(String directory, String... suffixes) {
      return filterFileNames(new File(directory), suffixes);
   }

   private static String[] filterFileNames(File directory, String... suffixes) {
      return directory.list((dir, name) -> {
         for (String suffix : suffixes) {
            if (name.endsWith(suffix)) {
               return true;
            }
         }

         return false;
      });
   }

   public static File[] filterFiles(String directory, String... suffixes) {
      return filterFile(new File(directory), suffixes);
   }

   private static File[] filterFile(File directory, String... suffixes) {
      return directory.listFiles((dir, name) -> {
         for (String suffix : suffixes) {
            if (name.endsWith(suffix)) {
               return true;
            }
         }

         return false;
      });
   }

   public static List<String> filterFileRecursively(String directory, String suffixes) throws Exception {
      Stream<Path> walk = Files.walk(Paths.get(directory));

      List var4;
      try {
         List<String> result = walk.<String>map(x -> {
            return x.toString();
         }).filter(f -> {
            return f.endsWith(suffixes);
         }).collect(Collectors.toList());
         var4 = result;
      } catch (Throwable var6) {
         if (walk != null) {
            try {
               walk.close();
            } catch (Throwable var5) {
               var6.addSuppressed(var5);
            }
         }

         throw var6;
      }

      if (walk != null) {
         walk.close();
      }

      return var4;
   }

   public static void flushSafely(OutputStream out) throws IOException {
      if (out != null) {
         out.flush();
      }
   }

   public static boolean deleteFile(Collection<String> files) {
      if (files.size() >= 0) {
         for (String filepath : files) {
            File file = new File(filepath);
            if (!file.delete()) {
               LOGGER.log(Level.WARNING, "File deletion failed ({0})", file.getName());
            }
         }

         return true;
      } else {
         LOGGER.log(Level.FINE, "Skipping deletion, passed empty map");
         return false;
      }
   }

   public static boolean deleteFile(Collection<String> files, String dir) {
      if (files.size() >= 0) {
         for (String filepath : files) {
            File file = new File(dir, filepath);
            if (!file.delete()) {
               LOGGER.log(Level.INFO, "File deletion failed ({0})", file.getName());
            }
         }

         return true;
      } else {
         LOGGER.log(Level.INFO, "Skipping deletion, passed empty map");
         return false;
      }
   }

   public static void deleteFile(File file) {
      if (file.exists() && file.isFile()) {
         file.delete();
      }
   }

   public static File[] listFiles(File source, String type) {
      return source.listFiles(new FileNameFilterImpl(FileNameFilterImpl.FILTER_TYPE.TYPE.name(), type));
   }

   public static File[] listFiles(File source, String type, boolean recursive) {
      File[] files = listFiles(source, type);
      if (!recursive) {
         return files;
      } else {
         FileNameFilterImpl fileNameFilter = new FileNameFilterImpl(FileNameFilterImpl.FILTER_TYPE.TYPE.name(), type);
         fileNameFilter.setRecursive();
         File[] sourceFiles = source.listFiles(fileNameFilter);
         List<File> childFiles = fileNameFilter.getChildDirectoryFiles();
         if (childFiles == null) {
            childFiles = new ArrayList<>();
         }

         childFiles.addAll(Arrays.asList(sourceFiles));
         return childFiles.toArray(new File[childFiles.size()]);
      }
   }

   public static File findFile(String fileName, File folder) {
      File searchFile = null;
      File[] list = folder.listFiles();
      if (list != null) {
         for (File file : list) {
            if (file.isDirectory()) {
               searchFile = findFile(fileName, file);
               if (searchFile != null) {
                  return searchFile;
               }
            } else if (fileName.equalsIgnoreCase(file.getName())) {
               searchFile = file;
            }
         }
      }

      return searchFile;
   }

   public static File createFileOverride(String location) throws IOException {
      File f = new File(location);
      if (f.exists()) {
         f.delete();
      }

      f.createNewFile();
      return f;
   }

   public static boolean renameFile(String oldFilePath, String newFilePath) {
      File oldFile = new File(oldFilePath);
      return oldFile.renameTo(new File(newFilePath));
   }

   public static void copyFile(String source, String dest) throws IOException {
      File sourceFile = new File(source);
      File destFile = new File(dest);
      copyFile(sourceFile, destFile);
   }

   public static void copyFolder(String source, String dest) throws IOException {
      File sourceFile = new File(source);
      File destFile = new File(dest);
      copyFolder(sourceFile, destFile);
   }

   public static void copyFolder(File sourceFile, File dstFile) throws IOException {
      if (sourceFile.isDirectory()) {
         if (!dstFile.exists()) {
            dstFile.mkdirs();
         }

         File[] files = sourceFile.listFiles();

         for (File source : files) {
            File dst = new File(dstFile, source.getName());
            copyFolder(source, dst);
         }
      } else {
         if (!dstFile.exists()) {
            dstFile.createNewFile();
         }

         copyFile(sourceFile, dstFile);
      }
   }

   public static void copyFile(File source, File dest) throws IOException {
      InputStream is = new FileInputStream(source);
      writeFile(is, dest);
   }
}
