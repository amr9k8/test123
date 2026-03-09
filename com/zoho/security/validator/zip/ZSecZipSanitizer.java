package com.zoho.security.validator.zip;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.iam.security.SecurityFilterProperties;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.iam.security.ZSecConstants;
import com.zoho.security.util.CommonUtil;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Enumeration;
import java.util.LinkedList;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipException;

public class ZSecZipSanitizer {
   private static final Logger LOGGER = Logger.getLogger(ZSecZipSanitizer.class.getName());
   private static final int BUFFER_SIZE = 8096;
   private static final String ZIP_EXTENSION = ".zip";

   public static boolean isSafeArchive(ZipSanitizerRule zipSanitizerRule, File sourceArchive) {
      return isSafeArchive(zipSanitizerRule, sourceArchive, null);
   }

   public static boolean isSafeArchive(SecurityFilterProperties securityFilterConfig, String zipSanitizerName, File sourceArchive) {
      return isSafeArchive(securityFilterConfig.getZipSanitizerRule(zipSanitizerName), sourceArchive, false);
   }

   public static boolean isSafeArchive(ZipSanitizerRule zipSanitizerRule, File sourceArchive, boolean validate7ZipArchive) {
      return isSafeArchive(zipSanitizerRule, sourceArchive, null);
   }

   public static void extract(SecurityFilterProperties securityFilterConfig, String zipSanitizerName, File sourceArchive, File destinationFile) {
      extract(securityFilterConfig.getZipSanitizerRule(zipSanitizerName), sourceArchive, destinationFile);
   }

   public static void extract(ZipSanitizerRule zipSanitizerRule, File sourceArchive, File destinationFile) {
      if (destinationFile != null && !destinationFile.getName().endsWith(".zip")) {
         extractToFolder(zipSanitizerRule, sourceArchive, destinationFile, false);
      } else {
         extractToArchive(zipSanitizerRule, sourceArchive, destinationFile, false);
      }
   }

   public static boolean isSafeArchive(ZipSanitizerRule zipSanitizerRule, File sourceArchive, String password) {
      return isSafeArchive(zipSanitizerRule, sourceArchive, password, false);
   }

   public static boolean isSafeArchive(ZipSanitizerRule zipSanitizerRule, File sourceArchive, String password, boolean validate7ZIPSourceArchive) {
      try {
         extract(zipSanitizerRule, sourceArchive, null, password, ZSecConstants.DESTINATION_TYPE.NONE, true, sourceArchive.getName());
         return true;
      } catch (Exception var5) {
         return false;
      }
   }

   public static void validateArchive(ZipSanitizerRule rule, File sourceArchive) throws IAMSecurityException {
      validateArchive(rule, sourceArchive, null);
   }

   public static void validateArchive(ZipSanitizerRule rule, File sourceArchive, String password) throws IAMSecurityException {
      extract(rule, sourceArchive, null, password, ZSecConstants.DESTINATION_TYPE.NONE, true, sourceArchive.getName());
   }

   public static void extractToFolder(ZipSanitizerRule rule, File sourceArchive, File destinationFolder, boolean validate7ZIPSourceArchive) {
      extractToFolder(rule, sourceArchive, destinationFolder, null, validate7ZIPSourceArchive);
   }

   public static void extractToFolder(ZipSanitizerRule rule, File sourceArchive, File destinationFolder, String password, boolean validate7ZIPSourceArchive) {
      extract(rule, sourceArchive, destinationFolder, password, ZSecConstants.DESTINATION_TYPE.FOLDER, validate7ZIPSourceArchive, sourceArchive.getName());
   }

   public static void extractToArchive(ZipSanitizerRule rule, File sourceArchive, File destinationArchive, boolean validate7ZIPSourceArchive) {
      extractToArchive(rule, sourceArchive, destinationArchive, null, validate7ZIPSourceArchive);
   }

   public static void extractToArchive(ZipSanitizerRule rule, File sourceArchive, File destinationArchive, String password, boolean validate7ZIPSourceArchive) {
      extract(rule, sourceArchive, destinationArchive, password, ZSecConstants.DESTINATION_TYPE.ZIP, validate7ZIPSourceArchive, sourceArchive.getName());
   }

   public static void extract(
      SecurityFilterProperties securityFilterConfig,
      String zipSanitizerName,
      File sourceArchive,
      File destinationFile,
      ZSecConstants.DESTINATION_TYPE destinationType,
      boolean validate7ZIPSourceArchive
   ) {
      extract(securityFilterConfig, zipSanitizerName, sourceArchive, destinationFile, null, destinationType, validate7ZIPSourceArchive);
   }

   public static void extract(
      SecurityFilterProperties securityFilterConfig,
      String zipSanitizerName,
      File sourceArchive,
      File destinationFile,
      String password,
      ZSecConstants.DESTINATION_TYPE destinationType,
      boolean validate7ZIPSourceArchive
   ) {
      extract(
         securityFilterConfig.getZipSanitizerRule(zipSanitizerName),
         sourceArchive,
         destinationFile,
         password,
         destinationType,
         validate7ZIPSourceArchive,
         sourceArchive.getName()
      );
   }

   public static void extract(
      ZipSanitizerRule zipSanitizerRule,
      File sourceArchive,
      File destinationFile,
      ZSecConstants.DESTINATION_TYPE destinationType,
      boolean validate7ZIPSourceArchive
   ) {
      extract(zipSanitizerRule, sourceArchive, destinationFile, null, destinationType, validate7ZIPSourceArchive, sourceArchive.getName());
   }

   public static void extract(
      ZipSanitizerRule zipSanitizerRule,
      File sourceArchive,
      File destinationFile,
      String password,
      ZSecConstants.DESTINATION_TYPE destinationType,
      boolean validate7ZIPSourceArchive,
      String filename
   ) {
      boolean is7ZipArchive = false;

      try {
         is7ZipArchive = validate7ZIPSourceArchive && SecurityUtil.is7Zip(SecurityUtil.getMimeTypeUsingTika(sourceArchive, sourceArchive.getName()));
      } catch (IOException var23) {
         LOGGER.log(Level.SEVERE, "Exception occurred while ZIP sanitization, Message : {0}", var23.getMessage());
         throw new IAMSecurityException("ZIPSANITIZER_INVALID_ZIP");
      }

      ZipValidator zipValidator = new ZipValidator(zipSanitizerRule, destinationType);
      ZSecZipFile zipSourceFile = null;

      try {
         zipSourceFile = new ZSecZipFile(sourceArchive, password, is7ZipArchive);
         zipSourceFile.setFileName(filename);
         extract(zipValidator, zipSourceFile, destinationFile);
      } catch (ZipException var20) {
         LOGGER.log(Level.SEVERE, "ZipException thrown while Sanitization , exception  :  ", (Throwable)var20);
         cleanUpFiles(zipValidator.filesToCleanUp.get(ZipValidator.FILE_TO_DELETE.ZIPFILES));
         throw new IAMSecurityException("ZIPSANITIZER_UNSUPPORTED_ZIP");
      } catch (IOException var21) {
         LOGGER.log(Level.SEVERE, "Exception occurred while  ZIP sanitization , exception  : ", (Throwable)var21);
         cleanUpFiles(zipValidator.filesToCleanUp.get(ZipValidator.FILE_TO_DELETE.ZIPFILES));
         throw new IAMSecurityException("ZIPSANITIZER_INVALID_ZIP");
      } finally {
         if (zipSourceFile != null) {
            try {
               zipSourceFile.close();
            } catch (IOException var19) {
               LOGGER.log(Level.SEVERE, "Unable to close the ZIP File, exception : ", var19.getMessage());
            }
         }
      }
   }

   private static void extract(ZipValidator zipValidator, ZSecZipFile sourceArchive, File destinationFile) {
      if ("sanitize".equals(zipValidator.zipSanitizerRule.getAction()) && zipValidator.destinationType == ZSecConstants.DESTINATION_TYPE.NONE) {
         LOGGER.log(Level.SEVERE, "INVALID ARGUMENTS PASSED : destination type must be either ZIP/FOLDER for action = sanitize");
         throw new IAMSecurityException("INVALID_ARGUMENT(S)_PASSED");
      } else {
         try {
            switch (zipValidator.destinationType) {
               case FOLDER:
                  validateAndSanitize(sourceArchive, zipValidator, destinationFile, sourceArchive.getFileName());
                  break;
               case ZIP:
                  File tmpZip = createTmpZip(sourceArchive.getName(), "SFZEW", zipValidator, destinationFile);
                  validateAndSanitize(sourceArchive, zipValidator, tmpZip, sourceArchive.getFileName());
                  if (zipValidator.isEmptyZip(tmpZip, sourceArchive.getPassword(), sourceArchive.is7Zip)) {
                     LOGGER.log(Level.SEVERE, "SANITIZED ZIP  {0} ,FOUND TO BE UNSAFE. ZIP EMPTY", new Object[]{sourceArchive.getName()});
                     String exception = "ZIPSANITIZER_UNSAFE_ZIP";
                     throw new IAMSecurityException(exception);
                  }

                  String finalDestPath = null;
                  if (destinationFile == null) {
                     sourceArchive.close();
                     finalDestPath = sourceArchive.getName();
                  } else {
                     finalDestPath = destinationFile.getPath();
                  }

                  Files.move(tmpZip.toPath(), Paths.get(finalDestPath), StandardCopyOption.REPLACE_EXISTING);
                  break;
               case NONE:
                  validateAndSanitize(sourceArchive, zipValidator, null, sourceArchive.getFileName());
            }
         } catch (IAMSecurityException var10) {
            cleanUpFiles(zipValidator.filesToCleanUp.get(ZipValidator.FILE_TO_DELETE.ZIPFILES));
            throw var10;
         } catch (ZipException var11) {
            LOGGER.log(Level.SEVERE, "ZipException thrown while Sanitization , exception  :  ", (Throwable)var11);
            cleanUpFiles(zipValidator.filesToCleanUp.get(ZipValidator.FILE_TO_DELETE.ZIPFILES));
            throw new IAMSecurityException("ZIPSANITIZER_UNSUPPORTED_ZIP");
         } catch (Exception var12) {
            LOGGER.log(Level.SEVERE, "Exception occurred while  ZIP sanitization , exception  : ", (Throwable)var12);
            cleanUpFiles(zipValidator.filesToCleanUp.get(ZipValidator.FILE_TO_DELETE.ZIPFILES));
            throw new IAMSecurityException("ZIPSANITIZER_INVALID_ZIP");
         } finally {
            cleanUpFiles(zipValidator.filesToCleanUp.get(ZipValidator.FILE_TO_DELETE.TMPFILES));
         }
      }
   }

   static void cleanUpFiles(LinkedList<File> filesToCleanUp) {
      for (File file : filesToCleanUp) {
         if (file.exists()) {
            file.delete();
         }
      }
   }

   private static File createTmpZip(String entryName, String prefix, ZipValidator zipvalidator, File destinationFile) throws IOException {
      File tmp = null;
      String name = ZipValidator.getName(entryName);
      if (destinationFile == null) {
         tmp = ZipValidator.createTempFile(prefix, name);
      } else {
         if (!destinationFile.getParentFile().exists()) {
            destinationFile.getParentFile().mkdirs();
         }

         tmp = ZipValidator.createTempFile(prefix, name, new File(destinationFile.getParent()));
      }

      zipvalidator.filesToCleanUp.get(ZipValidator.FILE_TO_DELETE.TMPFILES).add(tmp);
      return tmp;
   }

   private static void validateAndSanitize(ZSecZipFile zipSourceFile, ZipValidator zipValidator, File destination, String entryName) throws IOException {
      ZSecZipOutputFile zipOutputFile = null;
      ZSecZipEntry zipEntry = null;

      try {
         zipOutputFile = ZSecConstants.DESTINATION_TYPE.ZIP == zipValidator.destinationType
            ? new ZSecZipOutputFile(destination, zipSourceFile.getPassword(), zipSourceFile.is7ZipFile())
            : null;

         for (Enumeration zipFileEntries = zipSourceFile.entries();
            zipFileEntries != null && zipFileEntries.hasMoreElements() && zipValidator.isValid;
            zipSourceFile.closeEntry(zipEntry)
         ) {
            zipEntry = (ZSecZipEntry)zipFileEntries.nextElement();
            if (!zipValidator.checkForSafeZipConditions(zipValidator.zipSanitizerRule, zipEntry)) {
               break;
            }

            entryName = ZipValidator.sanitizeZipEntryName(zipEntry.getName());
            if (zipValidator.isValidZip(zipValidator.zipSanitizerRule, zipEntry, entryName)) {
               switch (zipValidator.destinationType) {
                  case FOLDER:
                     sanitizeToFolder(zipEntry, zipValidator, zipSourceFile, destination, entryName);
                     break;
                  case ZIP:
                     sanitizeToZip(zipEntry, zipValidator, zipSourceFile, zipOutputFile, destination, entryName);
                     break;
                  case NONE:
                     validateOnly(zipEntry, zipValidator, zipSourceFile, destination, entryName);
               }
            }
         }
      } catch (IAMSecurityException var12) {
         throw var12;
      } catch (Exception var13) {
         if (!(var13 instanceof ZipException) && !(var13 instanceof IOException) || !zipValidator.zipSanitizerRule.isSkipInvalidEntries()) {
            throw var13;
         }

         addUnvalidatedZipEntries(entryName, var13.getMessage());
         if (zipValidator.level > 1) {
            File file = new File(zipSourceFile.getName());
            if (file.exists()) {
               file.delete();
            }
         }
      } finally {
         if (zipSourceFile != null) {
            zipSourceFile.close();
            if (zipEntry != null) {
               zipSourceFile.closeEntry(zipEntry);
            }
         }

         if (zipOutputFile != null) {
            zipOutputFile.close();
         }
      }
   }

   private static void validateOnly(ZSecZipEntry zipEntry, ZipValidator zipValidator, ZSecZipFile zipSourceFile, File destination, String sanitizedEntryName) throws IOException {
      InputStream entryStream = null;

      try {
         if (!zipEntry.isDirectory()) {
            entryStream = zipSourceFile.getInputStream(zipEntry);
            String contentType = SecurityUtil.getMimeTypeUsingTika(entryStream, zipEntry.getName());
            entryStream.close();
            if (zipValidator.checkValidContentTypes(contentType, zipEntry)) {
               if (isZip(zipEntry.getName(), contentType)) {
                  zipValidator.level++;
                  File originalZip = createTmpZip(sanitizedEntryName, "SFZEW_ORIG" + CommonUtil.getSecureRandomNumber(), zipValidator, destination);
                  entryStream = zipSourceFile.getInputStream(zipEntry);
                  copyStreamToFile(originalZip, entryStream);
                  validateAndSanitize(
                     new ZSecZipFile(originalZip, zipSourceFile.getPassword(), SecurityUtil.is7Zip(contentType)), zipValidator, destination, sanitizedEntryName
                  );
                  zipValidator.level--;
               } else {
                  zipValidator.incrementFileCounters(zipEntry);
               }
            }
         }
      } catch (Exception var8) {
         if (!(var8 instanceof ZipException) && !(var8 instanceof IOException) || !zipValidator.zipSanitizerRule.isSkipInvalidEntries()) {
            throw var8;
         }

         addUnvalidatedZipEntries(sanitizedEntryName, var8.getMessage());
      }
   }

   static void sanitizeToZip(
      ZSecZipEntry zipEntry, ZipValidator zipValidator, ZSecZipFile zipSourceFile, ZSecZipOutputFile zipOutputFile, File destination, String sanitizedEntryName
   ) throws IOException {
      InputStream entryStream = null;
      if (!zipEntry.isDirectory()) {
         entryStream = zipSourceFile.getInputStream(zipEntry);
         String contentType = SecurityUtil.getMimeTypeUsingTika(entryStream, zipEntry.getName());
         entryStream.close();
         if (zipValidator.checkValidContentTypes(contentType, zipEntry)) {
            if (isZip(zipEntry.getName(), contentType)) {
               zipValidator.level++;
               int rand_no = CommonUtil.getSecureRandomNumber();
               File originalZip = createTmpZip(sanitizedEntryName, "SFZEW_ORIG" + rand_no, zipValidator, destination);
               entryStream = zipSourceFile.getInputStream(zipEntry);
               copyStreamToFile(originalZip, entryStream);
               destination = createTmpZip(sanitizedEntryName, "SFZEW" + rand_no, zipValidator, destination);
               boolean is7ZipEntry = SecurityUtil.is7Zip(contentType);
               validateAndSanitize(new ZSecZipFile(originalZip, zipSourceFile.getPassword(), is7ZipEntry), zipValidator, destination, sanitizedEntryName);
               if (!zipValidator.isEmptyZip(destination, zipSourceFile.getPassword(), is7ZipEntry)) {
                  zipOutputFile.putEntry(sanitizedEntryName, false, new FileInputStream(destination));
               }

               zipValidator.level--;
            } else {
               zipValidator.incrementFileCounters(zipEntry);
               entryStream = zipSourceFile.getInputStream(zipEntry);
               zipOutputFile.putEntry(sanitizedEntryName, false, entryStream);
               entryStream.close();
            }
         }
      } else {
         entryStream = zipSourceFile.getInputStream(zipEntry);
         zipOutputFile.putEntry(sanitizedEntryName, true, entryStream);
         entryStream.close();
      }
   }

   private static void sanitizeToFolder(
      ZSecZipEntry zipEntry, ZipValidator zipValidator, ZSecZipFile zipSourceFile, File destination, String sanitizedEntryName
   ) throws IOException {
      InputStream entryStream = null;
      File unCompressedFilePath = new File(destination + File.separator + sanitizedEntryName);
      zipValidator.filesToCleanUp.get(ZipValidator.FILE_TO_DELETE.ZIPFILES).addFirst(unCompressedFilePath);
      if (!zipEntry.isDirectory()) {
         entryStream = zipSourceFile.getInputStream(zipEntry);
         String contentType = SecurityUtil.getMimeTypeUsingTika(entryStream, zipEntry.getName());
         entryStream.close();
         if (zipValidator.checkValidContentTypes(contentType, zipEntry)) {
            makeDirectory(unCompressedFilePath.getParentFile(), zipValidator);
            entryStream = zipSourceFile.getInputStream(zipEntry);
            writeFileToDisk(entryStream, unCompressedFilePath);
            if (isZip(zipEntry.getName(), contentType)) {
               zipValidator.level++;
               validateAndSanitize(
                  new ZSecZipFile(unCompressedFilePath, zipSourceFile.getPassword(), SecurityUtil.is7Zip(contentType)),
                  zipValidator,
                  unCompressedFilePath.getParentFile(),
                  sanitizedEntryName
               );
               zipValidator.level--;
            } else {
               zipValidator.incrementFileCounters(zipEntry);
            }
         }
      } else {
         makeDirectory(unCompressedFilePath, zipValidator);
      }
   }

   private static void addUnvalidatedZipEntries(String sanitizedEntryName, String message) {
      Map<String, String> corruptedZipEntries = SecurityUtil.getUnValidatedZipEntries();
      corruptedZipEntries.put(sanitizedEntryName, message);
      LOGGER.log(
         Level.WARNING, "Unable to extract zip entry : {0}, Reason : {1}. Skipping it and continue with next entry.", new Object[]{sanitizedEntryName, message}
      );
   }

   private static boolean isZip(String name, String contentType) {
      return name.endsWith(".zip") && "application/zip".equals(contentType) || SecurityUtil.is7Zip(contentType);
   }

   private static void makeDirectory(File directory, ZipValidator zipValidator) {
      if (!directory.exists()) {
         directory.mkdirs();
         zipValidator.filesToCleanUp.get(ZipValidator.FILE_TO_DELETE.ZIPFILES).addFirst(directory);
      }
   }

   private static void writeFileToDisk(InputStream inputStream, File destFile) throws IOException {
      byte[] data = new byte[8096];
      BufferedOutputStream bufOS = null;

      try {
         bufOS = new BufferedOutputStream(new FileOutputStream(destFile), 8096);

         int currentByte;
         while ((currentByte = inputStream.read(data, 0, 8096)) != -1) {
            bufOS.write(data, 0, currentByte);
         }

         bufOS.flush();
      } finally {
         if (inputStream != null) {
            inputStream.close();
         }

         if (bufOS != null) {
            bufOS.close();
         }
      }
   }

   public static void copyStreamToFile(File originalZip, InputStream inputStream) throws IOException {
      BufferedOutputStream bufOS = null;
      FileOutputStream fOS = null;
      BufferedInputStream bufIS = null;

      try {
         bufIS = new BufferedInputStream(inputStream);
         fOS = new FileOutputStream(originalZip);
         byte[] data = new byte[8096];
         bufOS = new BufferedOutputStream(fOS, 8096);

         int currentByte;
         while ((currentByte = bufIS.read(data, 0, 8096)) != -1) {
            bufOS.write(data, 0, currentByte);
         }

         bufOS.flush();
      } finally {
         if (bufIS != null) {
            bufIS.close();
         }

         if (bufOS != null) {
            bufOS.close();
         }

         if (fOS != null) {
            fOS.close();
         }
      }
   }
}
