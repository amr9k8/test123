package com.manageengine.ads.fw.onpremise.util;

import com.manageengine.ads.fw.util.CommonUtil;
import com.zoho.framework.utils.FileUtils;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class SevenZipUtil {
   private static Logger logger = Logger.getLogger(SevenZipUtil.class.getName());
   public static int success = 0;
   public static int diskSpaceError = 2;
   public static int otherError = 1;
   public static String statusCode = "STATUS_CODE";
   public static String statusMessage = "STATUS_MESSAGE";

   public static JSONObject zip(
      File zipFolder,
      String zipFileName,
      File contentDirectory,
      boolean includeContentDirectoryToo,
      boolean includeFilesInContentDirectory,
      List<String> includeFileList,
      List<String> excludeFileList,
      String archivePassword,
      String encAlgo,
      ArrayList<String> additionalCmd,
      String sevenZipHome
   ) throws IOException, InterruptedException, JSONException {
      JSONObject status = new JSONObject();
      logger.log(
         Level.INFO,
         "Entered createZip(), backupDir :: [{0}], zipFileName :: [{1}], contentDirectory :: [{2}], includeContentDirectoryToo :: [{3}], includeFileList :: [{4}], excludeFileList :: [{5}]",
         new Object[]{zipFolder, zipFileName, contentDirectory, includeContentDirectoryToo, includeFileList, excludeFileList}
      );
      if (!zipFolder.exists()) {
         zipFolder.mkdirs();
      }

      logger.log(Level.INFO, "Going to create the Incremental/Full BackUpFile :: [{0}]", zipFileName);
      List<String> commandList = new ArrayList<>();
      commandList.add(get7zPath(sevenZipHome));
      commandList.add("u");
      commandList.add(zipFolder.getAbsolutePath() + File.separator + zipFileName);
      commandList.add("-tzip");
      if (additionalCmd != null && additionalCmd.size() > 0) {
         commandList.addAll(additionalCmd);
      }

      if (includeContentDirectoryToo) {
         commandList.add(contentDirectory.getAbsolutePath());
      }

      if (includeFilesInContentDirectory) {
         commandList.add(contentDirectory.getAbsolutePath() + File.separator + "*");
      }

      if (includeFileList != null) {
         for (String file : includeFileList) {
            commandList.add("-i!" + file);
         }
      }

      if (excludeFileList != null) {
         for (String file : excludeFileList) {
            commandList.add("-x!" + file);
         }
      }

      addEncryptionToCommand(commandList, archivePassword, encAlgo);
      Process start = null;
      BufferedReader ipBuf = null;
      String data = "";

      int exitValue;
      try {
         logger.info("commandList: " + commandList);
         ProcessBuilder pb = new ProcessBuilder();
         pb.command(commandList);
         start = pb.start();
         ipBuf = new BufferedReader(new InputStreamReader(start.getInputStream()));
         String line = null;

         while ((line = ipBuf.readLine()) != null) {
            data = data + System.lineSeparator() + line;
            logger.info(line);
         }

         start.waitFor();
         exitValue = start.exitValue();
      } finally {
         if (ipBuf != null) {
            ipBuf.close();
         }

         if (start != null) {
            start.destroy();
         }
      }

      if (exitValue != 0) {
         String error = "Error Occured during Zipping";
         if (data.contains("System error:")) {
            error = data.substring(data.indexOf("System error:")).trim();
         }

         status.put(statusMessage, error);
         if (error.contains("There is not enough space on the disk.")) {
            status.put(statusCode, diskSpaceError);
         } else {
            status.put(statusCode, otherError);
         }
      } else {
         status.put(statusMessage, "SUCCESS");
         status.put(statusCode, success);
      }

      logger.log(Level.INFO, "Exiting createZip() with value :: [{0}]", exitValue);
      return status;
   }

   public static JSONObject appendInZip(String zipFilePath, List<String> includeFileList, ArrayList<String> additionalCmd, String sevenZipHome) throws IOException, InterruptedException, JSONException {
      return appendInZip(zipFilePath, includeFileList, (String)null, (String)null, additionalCmd, sevenZipHome);
   }

   public static JSONObject appendInZip(
      String zipFilePath, List<String> includeFileList, String archivePassword, String encAlgo, ArrayList<String> additionalCmd, String sevenZipHome
   ) throws IOException, InterruptedException, JSONException {
      JSONObject status = new JSONObject();
      logger.log(Level.INFO, "Entered appendInZip(), zipFileName :: [{0}], includeFileList :: [{1}],", new Object[]{zipFilePath, includeFileList});
      if (!new File(zipFilePath).exists()) {
         throw new IOException("Zip File does not exists :: " + zipFilePath);
      } else {
         logger.log(Level.INFO, "Going to append files to zip :: [{0}]", zipFilePath);
         List<String> commandList = new ArrayList<>();
         commandList.add(get7zPath(sevenZipHome));
         commandList.add("u");
         commandList.add(new File(zipFilePath).getAbsolutePath());
         commandList.add("-tzip");
         if (additionalCmd != null && additionalCmd.size() > 0) {
            commandList.addAll(additionalCmd);
         }

         if (includeFileList != null) {
            for (String file : includeFileList) {
               commandList.add("-i!" + file);
            }
         }

         addEncryptionToCommand(commandList, archivePassword, encAlgo);
         Process start = null;
         BufferedReader ipBuf = null;
         String data = "";

         int exitValue;
         try {
            ProcessBuilder pb = new ProcessBuilder();
            pb.command(commandList);
            start = pb.start();
            ipBuf = new BufferedReader(new InputStreamReader(start.getInputStream()));
            String line = null;

            while ((line = ipBuf.readLine()) != null) {
               data = data + System.lineSeparator() + line;
               logger.info(line);
            }

            start.waitFor();
            exitValue = start.exitValue();
         } finally {
            if (ipBuf != null) {
               ipBuf.close();
            }

            if (start != null) {
               start.destroy();
            }
         }

         if (exitValue != 0) {
            String error = "Error Occured during Zipping";
            if (data.contains("System error:")) {
               error = data.substring(data.indexOf("System error:")).trim();
            }

            status.put(statusMessage, error);
            if (error.contains("There is not enough space on the disk.")) {
               status.put(statusCode, diskSpaceError);
            } else {
               status.put(statusCode, otherError);
            }
         } else {
            status.put(statusMessage, "SUCCESS");
            status.put(statusCode, success);
         }

         logger.log(Level.INFO, "Exiting appendInZip() with value :: [{0}]", exitValue);
         return status;
      }
   }

   public static int unZip(
      File zipFile,
      File destinationFolder,
      List<String> includeFileList,
      List<String> excludeFileList,
      String archivePassword,
      ArrayList<String> additionalCmd,
      String sevenZipHome
   ) throws IOException, InterruptedException {
      return unZip(zipFile, destinationFolder, includeFileList, excludeFileList, archivePassword, additionalCmd, false, (String)null, sevenZipHome);
   }

   public static int unZip(
      File zipFile,
      File destinationFolder,
      List<String> includeFileList,
      List<String> excludeFileList,
      String archivePassword,
      ArrayList<String> additionalCmd,
      boolean runAsDifferentUser,
      String userName,
      String sevenZipHome
   ) throws IOException, InterruptedException {
      logger.log(Level.INFO, "Entered extract7zipFile() :: zipFileName :: [{0}]", zipFile);
      List<String> commandList = new ArrayList<>();
      if (runAsDifferentUser) {
         commandList.add("sudo");
         commandList.add("-u");
         commandList.add(userName);
      }

      commandList.add(get7zPath(sevenZipHome));
      commandList.add("x");
      commandList.add(zipFile.getCanonicalPath());
      commandList.add("-y");
      commandList.add("-o" + (destinationFolder == null ? "tmp" : destinationFolder.getCanonicalPath()));
      if (additionalCmd != null && additionalCmd.size() > 0) {
         commandList.addAll(additionalCmd);
      }

      if (includeFileList != null) {
         for (String file : includeFileList) {
            commandList.add("-i!" + file);
         }
      }

      if (excludeFileList != null) {
         for (String file : excludeFileList) {
            commandList.add("-x!" + file);
         }
      }

      if (archivePassword != null && archivePassword.length() > 0) {
         commandList.add(getPasswordArgument(archivePassword));
      }

      Process start = null;
      BufferedReader ipBuf = null;

      int exitValue;
      try {
         logger.info("commandList: " + commandList);
         ProcessBuilder pb = new ProcessBuilder();
         pb.command(commandList);
         start = pb.start();
         ipBuf = new BufferedReader(new InputStreamReader(start.getInputStream()));
         String line = null;

         while ((line = ipBuf.readLine()) != null) {
            logger.info(line);
         }

         start.waitFor();
         exitValue = start.exitValue();
      } finally {
         if (ipBuf != null) {
            ipBuf.close();
         }

         if (start != null) {
            start.destroy();
         }
      }

      logger.log(Level.INFO, "Exiting extract7zipFile() with value :: [{0}]", exitValue);
      return exitValue;
   }

   private static void addEncryptionToCommand(List<String> commandList, String archivePassword, String encAlgo) {
      if (archivePassword != null && archivePassword.length() > 0) {
         commandList.add(getPasswordArgument(archivePassword));
         if (encAlgo != null) {
            commandList.add("-mem=" + encAlgo);
         }
      }
   }

   private static String getPasswordArgument(String archivePassword) {
      return CommonUtil.isWindows() ? "-p\"" + archivePassword + '"' : "-p" + archivePassword;
   }

   public static String get7zPath(String sevenZipHome) throws IOException, InterruptedException {
      String sevenZPath = null;
      if (CommonUtil.isWindows()) {
         sevenZPath = sevenZipHome + File.separator + "7za.exe";
      } else {
         FileUtils.changePermissionForFile(sevenZipHome + File.separator + "7za");
         sevenZPath = sevenZipHome + File.separator + "7za";
      }

      return sevenZPath;
   }

   public static JSONObject zip(File zipFile, File entryToInclude, String archivePassword, String sevenZipHome) throws InterruptedException, JSONException, IOException {
      return zip(zipFile.getParentFile(), zipFile.getName(), entryToInclude, true, false, null, null, archivePassword, null, null, sevenZipHome);
   }
}
