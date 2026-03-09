package com.manageengine.ads.fw.common.security;

import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.zoho.security.api.wrapper.ZipInputStreamWrapper;
import com.zoho.security.validator.zip.ZSecZipEntry;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SecurityFileUtil {
   private static final Logger LOGGER = Logger.getLogger(SecurityFileUtil.class.getName());

   public static boolean isFilePathMatched(File file, ArrayList<String> pathList) {
      String filePath = null;

      try {
         filePath = file.getCanonicalPath();
      } catch (IOException var4) {
         LOGGER.log(Level.SEVERE, "Error while getting filepath : ", (Throwable)var4);
      }

      return isFilePathMatched(filePath, pathList);
   }

   public static boolean isFilePathMatched(String filePath, String... whiteList) {
      ArrayList<String> pathList = new ArrayList<>(Arrays.asList(whiteList));
      return isFilePathMatched(filePath, pathList);
   }

   public static boolean isFilePathMatched(String filePath, ArrayList<String> pathList) {
      boolean isMatched = false;

      try {
         if (filePath != null) {
            filePath = Paths.get(filePath).toFile().getCanonicalPath();

            for (String path : pathList) {
               if (filePath.startsWith(new File(path).getCanonicalPath())) {
                  isMatched = true;
                  break;
               }
            }
         }
      } catch (IOException var5) {
         LOGGER.log(Level.SEVERE, "Error while checking isFilePathMatched : ", (Throwable)var5);
      }

      return isMatched;
   }

   public static Boolean filePathCheck(String filePath, ArrayList<String> whiteListedPaths, ArrayList<String> blackListedPaths) throws IOException {
      File file = new File(filePath);
      return filePathCheck(file, whiteListedPaths, blackListedPaths);
   }

   public static Boolean filePathCheck(File file, ArrayList<String> whiteListedPaths, ArrayList<String> blackListedPaths) throws IOException {
      Boolean isFilePathCheck = true;
      if (whiteListedPaths != null) {
         isFilePathCheck = isFilePathMatched(file.getCanonicalPath(), whiteListedPaths);
      }

      if (blackListedPaths != null) {
         isFilePathCheck = isFilePathCheck && !isFilePathMatched(file.getCanonicalPath(), blackListedPaths);
      }

      return isFilePathCheck;
   }

   public static boolean isListedDirectory(String dirPath, ArrayList<String> listedDirs) {
      boolean isListed = false;

      try {
         if (dirPath != null) {
            dirPath = Paths.get(dirPath).toFile().getCanonicalPath() + File.separator;

            for (String listedDir : listedDirs) {
               String canonicalListedDir = Paths.get(listedDir).toFile().getCanonicalPath() + File.separator;
               if (dirPath.equals(canonicalListedDir) || dirPath.startsWith(canonicalListedDir)) {
                  isListed = true;
                  break;
               }
            }
         }
      } catch (IOException var6) {
         LOGGER.log(Level.SEVERE, "Error while checking isListedPath : ", (Throwable)var6);
      }

      return isListed;
   }

   public static File getFile(String filePath, String... whiteList) throws IOException, BaseStatusCode {
      ArrayList<String> pathList = new ArrayList<>(Arrays.asList(whiteList));
      return getFile(filePath, pathList);
   }

   public static File getFile(String filePath, ArrayList<String> whiteListedPaths) throws BaseStatusCode, IOException {
      return getFile(filePath, whiteListedPaths, null);
   }

   public static File getFile(String filePath, ArrayList<String> whiteListedPaths, ArrayList<String> blackListedPaths) throws BaseStatusCode, IOException {
      if (filePathCheck(filePath, whiteListedPaths, blackListedPaths)) {
         return new File(filePath);
      } else {
         throw BaseStatusCode.getBaseStatusCode(7434);
      }
   }

   public static FileInputStream getFileInputStream(String filePath, ArrayList<String> whiteListedPaths) throws IOException, BaseStatusCode {
      return getFileInputStream(filePath, whiteListedPaths, null);
   }

   public static FileInputStream getFileInputStream(String filePath, ArrayList<String> whiteListedPaths, ArrayList<String> blackListedPaths) throws IOException, BaseStatusCode {
      if (filePathCheck(filePath, whiteListedPaths, blackListedPaths)) {
         return new FileInputStream(filePath);
      } else {
         throw BaseStatusCode.getBaseStatusCode(7434);
      }
   }

   public static FileInputStream getFileInputStream(File file, ArrayList<String> whiteListedPaths) throws BaseStatusCode, IOException {
      return getFileInputStream(file, whiteListedPaths, null);
   }

   public static FileInputStream getFileInputStream(File file, ArrayList<String> whiteListedPaths, ArrayList<String> blackListedPaths) throws BaseStatusCode, IOException {
      if (filePathCheck(file, whiteListedPaths, blackListedPaths)) {
         return new FileInputStream(file);
      } else {
         throw BaseStatusCode.getBaseStatusCode(7434);
      }
   }

   public static FileOutputStream getFileOutputStream(String filePath, ArrayList<String> whiteListedPaths) throws IOException, BaseStatusCode {
      File file = new File(filePath);
      return getFileOutputStream(file, whiteListedPaths, null, false);
   }

   public static FileOutputStream getFileOutputStream(File file, ArrayList<String> whiteListedPaths, ArrayList<String> blackListedPaths, Boolean append) throws BaseStatusCode, IOException {
      if (filePathCheck(file, whiteListedPaths, blackListedPaths)) {
         return new FileOutputStream(file, append);
      } else {
         throw BaseStatusCode.getBaseStatusCode(7434);
      }
   }

   public static FileOutputStream getFileOutputStream(File file, ArrayList<String> whiteListedPaths) throws IOException, BaseStatusCode {
      return getFileOutputStream(file, whiteListedPaths, null, false);
   }

   public static FileWriter getFileWriter(String filePath, ArrayList<String> whiteListedPaths) throws BaseStatusCode, IOException {
      return getFileWriter(filePath, whiteListedPaths, null, false);
   }

   public static FileWriter getFileWriter(String filePath, ArrayList<String> whiteListedPaths, ArrayList<String> blackListedPaths, Boolean append) throws BaseStatusCode, IOException {
      if (filePathCheck(filePath, whiteListedPaths, blackListedPaths)) {
         return new FileWriter(filePath, append);
      } else {
         throw BaseStatusCode.getBaseStatusCode(7434);
      }
   }

   public static Path getPath(String filePath) throws IOException, BaseStatusCode {
      return getPath(filePath, SecurityConstants.WHITELISTEDPATHS);
   }

   public static Path getPath(String filePath, String... whiteListPath) throws IOException, BaseStatusCode {
      ArrayList<String> whiteListedPaths = new ArrayList<>(Arrays.asList(whiteListPath));
      return getPath(filePath, whiteListedPaths);
   }

   public static Path getPath(String filePath, ArrayList<String> whiteListedPaths) throws IOException, BaseStatusCode {
      return getPath(filePath, whiteListedPaths, null);
   }

   public static Path getPath(String filePath, ArrayList<String> whiteListedPaths, ArrayList<String> blackListedPaths) throws IOException, BaseStatusCode {
      if (filePathCheck(filePath, whiteListedPaths, blackListedPaths)) {
         return Paths.get(filePath);
      } else {
         throw BaseStatusCode.getBaseStatusCode(7434);
      }
   }

   public static boolean deleteIfExists(String filePath) throws IOException {
      return deleteIfExists(filePath, SecurityConstants.WHITELISTEDPATHS);
   }

   public static boolean deleteIfExists(String filePath, ArrayList<String> whiteListedPaths) throws IOException {
      return deleteIfExists(filePath, whiteListedPaths, null);
   }

   public static boolean deleteIfExists(String filePath, ArrayList<String> whiteListedPaths, ArrayList<String> blackListedPaths) throws IOException {
      Boolean isFileDeleted;
      if (filePathCheck(filePath, whiteListedPaths, blackListedPaths)) {
         isFileDeleted = Files.deleteIfExists(Paths.get(filePath));
      } else {
         LOGGER.log(Level.SEVERE, "The given file is not from secured Path");
         isFileDeleted = false;
      }

      return isFileDeleted;
   }

   public static boolean deleteFile(File file) throws IOException {
      return deleteFile(file, SecurityConstants.WHITELISTEDPATHS);
   }

   public static boolean deleteFile(File file, ArrayList<String> whiteListedPaths) throws IOException {
      return deleteFile(file, whiteListedPaths, null);
   }

   public static boolean deleteFile(File file, ArrayList<String> whiteListedPaths, ArrayList<String> blackListedPaths) throws IOException {
      boolean isDeleted = false;
      if (filePathCheck(file, whiteListedPaths, blackListedPaths)) {
         isDeleted = file.delete();
      } else {
         LOGGER.log(Level.SEVERE, "The given file is not from secured Path");
      }

      return isDeleted;
   }

   public static RandomAccessFile getRandomAccessFile(File file, String mode, ArrayList<String> whiteListedPathList) throws IOException, BaseStatusCode {
      return getRandomAccessFile(file, mode, whiteListedPathList, null);
   }

   public static RandomAccessFile getRandomAccessFile(File file, String mode, ArrayList<String> whiteListedPathList, ArrayList<String> blackListedPathList) throws IOException, BaseStatusCode {
      if (filePathCheck(file, whiteListedPathList, blackListedPathList)) {
         return new RandomAccessFile(file, mode);
      } else {
         throw BaseStatusCode.getBaseStatusCode(7434);
      }
   }

   public static void unZip(byte[] byteArray, File destinationFolder, ArrayList<String> whiteListedPathList, ArrayList<String> blackListedPathList) throws IOException, BaseStatusCode {
      if (filePathCheck(destinationFolder, whiteListedPathList, blackListedPathList)) {
         ZipInputStreamWrapper zipInputStream = null;

         try {
            zipInputStream = new ZipInputStreamWrapper(new BufferedInputStream(new ByteArrayInputStream(byteArray)));

            ZSecZipEntry zipEntry;
            while ((zipEntry = zipInputStream.getNextEntry()) != null) {
               File certificateFile = new File(destinationFolder.toString(), zipEntry.getName());
               if (!certificateFile.createNewFile()) {
                  throw new IOException("Can't create file");
               }

               LOGGER.log(Level.INFO, "creating file : {0}", zipEntry.getName());

               try (BufferedOutputStream bufferedOutputStream = new BufferedOutputStream(new FileOutputStream(certificateFile))) {
                  byte[] buffer = new byte[2048];

                  int len;
                  while ((len = zipInputStream.read(buffer, 0, 2048)) > 0) {
                     bufferedOutputStream.write(buffer, 0, len);
                  }
               }
            }
         } finally {
            if (zipInputStream != null) {
               try {
                  zipInputStream.close();
               } catch (IOException var28) {
               }
            }
         }
      } else {
         throw BaseStatusCode.getBaseStatusCode(7434);
      }
   }
}
