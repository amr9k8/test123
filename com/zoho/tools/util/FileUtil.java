package com.zoho.tools.util;

import com.adventnet.tools.update.CommonUtil;
import com.adventnet.tools.update.UpdateManagerUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class FileUtil {
   public static final Logger LOGGER = Logger.getLogger(FileUtil.class.getName());

   public static boolean isFilesDiffer(File f1, File f2) {
      String checksum1 = getSHA512Checksum(f1);
      String checksum2 = getSHA512Checksum(f2);
      return checksum1 != null && checksum2 != null ? !checksum1.equals(checksum2) : true;
   }

   private static String bytesToHex(MessageDigest messageDigest) {
      StringBuilder stringBuilder = new StringBuilder();

      for (byte b : messageDigest.digest()) {
         stringBuilder.append((int)b);
      }

      return stringBuilder.toString();
   }

   @Deprecated
   public static void copyFile(File source, File dest) {
      try {
         dest.getParentFile().mkdirs();
         if (!dest.exists()) {
            dest.createNewFile();
         }

         InputStream in = null;
         OutputStream out = null;

         try {
            in = new FileInputStream(source);
            out = new FileOutputStream(dest);
            int BUFFER_LENGTH = 2048;
            byte[] buf = new byte[BUFFER_LENGTH];

            int len;
            while ((len = in.read(buf, 0, BUFFER_LENGTH)) > 0) {
               out.write(buf, 0, len);
            }

            out.flush();
         } finally {
            if (out != null) {
               out.close();
            }

            if (in != null) {
               in.close();
            }
         }
      } catch (IOException var11) {
         LOGGER.log(Level.SEVERE, var11.getMessage(), (Throwable)var11);
      }
   }

   public static boolean copy(File srcFile, File destFile) {
      try {
         if (!destFile.getCanonicalPath().startsWith(new File(System.getProperty("user.dir")).getCanonicalPath() + File.separator)) {
            throw new IOException("Entry is outside of the target dir: " + destFile.getName());
         } else {
            if (destFile.getParentFile().mkdirs()) {
               LOGGER.log(Level.INFO, "Parent directories doesnot exist for Destination file :: {0} so creating them.", destFile.getAbsolutePath());
            } else {
               LOGGER.log(
                  Level.INFO,
                  "Parent directories for Destination file :: {0} is not created. Either those directories must be present or there could be some permission issues ",
                  destFile.getAbsolutePath()
               );
            }

            if (!destFile.exists()) {
               LOGGER.log(
                  Level.INFO,
                  "Creating Destination file :: {0} as it doesnot exist. Is Destination file :: {0} file created :: {1} ",
                  new Object[]{destFile.getAbsolutePath(), destFile.createNewFile()}
               );
            }

            try (
               InputStream in = new FileInputStream(srcFile);
               OutputStream out = new FileOutputStream(destFile);
            ) {
               int BUFFER_LENGTH = 2048;
               byte[] buf = new byte[BUFFER_LENGTH];

               int len;
               while ((len = in.read(buf, 0, BUFFER_LENGTH)) > 0) {
                  out.write(buf, 0, len);
               }

               out.flush();
            }

            return true;
         }
      } catch (Exception var36) {
         LOGGER.log(Level.SEVERE, var36.getMessage(), (Throwable)var36);
         return false;
      }
   }

   public static void moveDirectory(File srcFile, File destFile) throws IOException {
      if (Files.isDirectory(srcFile.toPath())) {
         if (!destFile.exists()) {
            destFile.mkdirs();
         }

         for (File subFile : srcFile.listFiles()) {
            String fileName = subFile.getCanonicalPath().substring(srcFile.getCanonicalPath().length());
            moveDirectory(subFile, Paths.get(destFile.getPath(), fileName).toFile());
         }

         deleteFiles(srcFile.getCanonicalPath());
      } else {
         Files.move(srcFile.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
      }
   }

   public static void deleteFiles(String... dirNames) throws IOException {
      if (dirNames != null) {
         for (String dirName : dirNames) {
            if (dirName != null) {
               File directoryToList = new File(dirName);
               if (Files.isDirectory(directoryToList.toPath())) {
                  for (Path p : getFolderContentsPaths(directoryToList)) {
                     deleteFiles(p.toFile().getCanonicalPath());
                  }
               }

               LOGGER.log(
                  Level.INFO,
                  "Going to delete the file/folder(if exists) :: {0}. The file/folder exists :: {1}",
                  new Object[]{directoryToList.toPath().toString(), directoryToList.exists()}
               );
               boolean isDeleted = Files.deleteIfExists(directoryToList.toPath());
               LOGGER.log(
                  Level.INFO,
                  "The path of file/folder deleted(if exists) :: {0}. The file/folder deleted(if exists) :: {1}",
                  new Object[]{directoryToList.toPath().toString(), isDeleted}
               );
            }
         }
      }
   }

   private static List<Path> getFolderContentsPaths(File directoryFile) throws IOException {
      List<Path> subFilesPath = new ArrayList<>();

      try (DirectoryStream<Path> newDirectoryStream = Files.newDirectoryStream(directoryFile.toPath())) {
         for (Path p : newDirectoryStream) {
            subFilesPath.add(p);
         }
      }

      return subFilesPath;
   }

   public static String convertfilenameToOsFilename(String filename) {
      if (filename == null) {
         return null;
      } else {
         char thisOsFileSeperator = File.separatorChar;
         char checkForIndex;
         if (thisOsFileSeperator == '/') {
            checkForIndex = '\\';
         } else {
            checkForIndex = '/';
         }

         return filename.replace(checkForIndex, thisOsFileSeperator);
      }
   }

   public static void createAllSubDirectories(String filepath) {
      String osSpecificFilepath = convertfilenameToOsFilename(filepath);
      File t_filePath = new File(osSpecificFilepath);
      if (osSpecificFilepath.indexOf("/") == -1 && osSpecificFilepath.indexOf("\\") == -1) {
         if (!t_filePath.exists()) {
            File temp = new File(osSpecificFilepath);
            temp.mkdir();
         }
      } else if (!t_filePath.exists()) {
         String subDirectory;
         if (osSpecificFilepath.indexOf("/") != -1) {
            subDirectory = osSpecificFilepath.substring(0, osSpecificFilepath.lastIndexOf("/"));
         } else {
            subDirectory = osSpecificFilepath.substring(0, osSpecificFilepath.lastIndexOf("\\"));
         }

         createAllSubDirectories(subDirectory);
         File temp = new File(subDirectory);
         temp.mkdir();
      }
   }

   public static boolean isFileExists(File existingFile, String expectedFileName) {
      if (existingFile.exists()) {
         for (File file : existingFile.getParentFile().listFiles()) {
            if (file.getName().equals(expectedFileName)) {
               return true;
            }
         }
      }

      return false;
   }

   public static String getSHA512Checksum(File file) {
      try {
         MessageDigest md = MessageDigest.getInstance("SHA-512");

         String var22;
         try (FileInputStream fis = new FileInputStream(file)) {
            byte[] dataBytes = new byte[4096];
            int nread = 0;

            while ((nread = fis.read(dataBytes)) != -1) {
               md.update(dataBytes, 0, nread);
            }

            byte[] mdbytes = md.digest();
            StringBuilder sb = new StringBuilder();

            for (int i = 0; i < mdbytes.length; i++) {
               sb.append(Integer.toString((mdbytes[i] & 255) + 256, 16).substring(1));
            }

            var22 = sb.toString();
         }

         return var22;
      } catch (NoSuchAlgorithmException | IOException var20) {
         return null;
      }
   }

   public static String getSHA512Checksum(InputStream in) {
      try {
         MessageDigest md = MessageDigest.getInstance("SHA-512");
         byte[] newBytes = new byte[2048];

         int readCount;
         while ((readCount = in.read(newBytes)) != -1) {
            md.update(newBytes, 0, readCount);
         }

         return bytesToHex(md);
      } catch (IOException | NoSuchAlgorithmException var4) {
         return null;
      }
   }

   public static void modifyFilePermission(String fileName, boolean isReadOnly) {
      boolean windowsOS = CommonUtil.isWindowsPlatform();
      Process process = null;

      try {
         Path filePath = Paths.get(fileName);
         if (!windowsOS) {
            Set<PosixFilePermission> perms = EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.GROUP_READ, PosixFilePermission.OTHERS_READ);
            if (isReadOnly) {
               perms.addAll(EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.GROUP_READ, PosixFilePermission.OTHERS_READ));
            } else {
               perms.addAll(EnumSet.of(PosixFilePermission.OWNER_WRITE));
            }

            Files.setPosixFilePermissions(filePath, perms);
            return;
         }

         Map<String, String> userInfo = UpdateManagerUtil.getUserInformation();
         String username = null;
         String domainName = null;
         if (userInfo.containsKey("USERNAME")) {
            username = userInfo.get("USERNAME");
            if (userInfo.containsKey("USERDOMAIN")) {
               domainName = userInfo.get("USERDOMAIN");
            }

            String currentUser = domainName != null ? domainName + "\\" + username : username;
            String exeCommand;
            if (isReadOnly) {
               exeCommand = "icacls \"" + filePath + "\" /grant:r \"" + currentUser + "\":(R)";
            } else {
               exeCommand = "icacls \"" + filePath + "\" /grant:r \"" + currentUser + "\":(R,M)";
            }

            ProcessBuilder processBuilder = new ProcessBuilder("cmd.exe", "/c", exeCommand);
            process = processBuilder.start();
            process.waitFor();
            return;
         }

         LOGGER.log(
            Level.WARNING, "Unable to modify the permissions for the filepath {0}. Hint: The user needs to login to set permissions.", new Object[]{filePath}
         );
      } catch (InterruptedException | IOException var14) {
         LOGGER.log(Level.SEVERE, var14.getMessage(), (Throwable)var14);
         return;
      } finally {
         if (process != null) {
            process.destroy();
         }
      }
   }

   public static void setLinuxExecutablePermission(String file, String permissions) throws Exception {
      if (!OSCheckUtil.isWindowsPlatform()) {
         ProcessBuilder processBuilder = new ProcessBuilder("/bin/chmod", permissions, file);
         Process process = null;

         try {
            process = processBuilder.start();
            int exitCode = process.waitFor();
            if (exitCode == 0) {
               LOGGER.log(Level.INFO, "The permissions for the file {0} is set to {1} successfully.", new Object[]{file, permissions});
            } else {
               LOGGER.log(Level.INFO, "The permissions for the file {0} is not set to {1} successfully.", new Object[]{file, permissions});
            }
         } finally {
            if (process != null) {
               process.destroy();
            }
         }
      }
   }
}
