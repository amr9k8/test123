package com.zoho.security.validator.zip;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.iam.security.SecurityFilterProperties;
import com.adventnet.iam.security.ZSecConstants;
import com.zoho.waf.util.StringUtil;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ZipValidator {
   private static final Logger LOGGER = Logger.getLogger(ZipValidator.class.getName());
   private static final Pattern SLASHDOTDOTSLASH_PATTERN = Pattern.compile("(/\\.\\./)|(\\\\\\.\\.\\\\)|(/\\.\\.\\\\)|(\\\\\\.\\./)");
   int filesCount = 1;
   long filesSize;
   int level = 1;
   ZipSanitizerRule zipSanitizerRule = null;
   ZSecConstants.DESTINATION_TYPE destinationType = null;
   BufferedInputStream bufferedIs = null;
   HashMap<ZipValidator.FILE_TO_DELETE, LinkedList<File>> filesToCleanUp = new HashMap<>();
   boolean isValid = true;
   private static final char UNIX_SEPARATOR = '/';
   private static final char WINDOWS_SEPARATOR = '\\';

   public ZipValidator(ZipSanitizerRule zipSanitizerRule, ZSecConstants.DESTINATION_TYPE type) {
      this.zipSanitizerRule = zipSanitizerRule;
      this.destinationType = type;
      this.filesToCleanUp.put(ZipValidator.FILE_TO_DELETE.TMPFILES, new LinkedList<>());
      this.filesToCleanUp.put(ZipValidator.FILE_TO_DELETE.ZIPFILES, new LinkedList<>());
   }

   public boolean isValidZip(ZipSanitizerRule zipSanitizerRule, ZSecZipEntry zipEntry, String sanitizedEntryName) throws IOException {
      String entryName = zipEntry.getName();
      if (!entryName.equals(sanitizedEntryName)) {
         LOGGER.log(Level.SEVERE, "ZIPSLIP_ATTACK IN ENTRY NAME : {0}, ACTION : {1} ", new Object[]{entryName, zipSanitizerRule.getAction()});
         return this.handleAction(zipSanitizerRule, "ZIPSANITIZER_ZIPSLIP_ATTACK");
      } else {
         if (!zipEntry.isDirectory()) {
            String fileExtension = this.getFileExtension(sanitizedEntryName);
            if (zipSanitizerRule.getBlockedExtensions() != null && zipSanitizerRule.getBlockedExtensions().contains(fileExtension)) {
               LOGGER.log(Level.SEVERE, "BLACKLISTED EXTENSION FOUND {0} , ACTION : {1}", new Object[]{entryName, zipSanitizerRule.getAction()});
               return this.handleAction(zipSanitizerRule, "ZIPSANITIZER_INVALID_FILE_EXTENSION");
            }

            if (zipSanitizerRule.getAllowedExtensions() != null && !zipSanitizerRule.getAllowedExtensions().contains(fileExtension)) {
               LOGGER.log(
                  Level.SEVERE, "EXTENSION - {0} NOT MATCHED WITH ALLOWED EXTENSTIONS , ACTION : {1}", new Object[]{entryName, zipSanitizerRule.getAction()}
               );
               return this.handleAction(zipSanitizerRule, "ZIPSANITIZER_INVALID_FILE_EXTENSION");
            }
         }

         return true;
      }
   }

   public boolean checkForSafeZipConditions(ZipSanitizerRule zipSanitizerRule, ZSecZipEntry zipEntry) {
      String entryName = zipEntry.getName();
      if (this.level > zipSanitizerRule.getMax_level()) {
         LOGGER.log(
            Level.SEVERE,
            "ZIP LEVEL (VERTICAL COUNT) EXCEEDED THE MAX-LEVEL {0} , EXCEEDED AT {1} , ACTION : {2}",
            new Object[]{zipSanitizerRule.getMax_level(), entryName, zipSanitizerRule.getAction()}
         );
         return this.handleAction(zipSanitizerRule, "ZIPSANITIZER_LEVEL_EXCEEDED");
      } else if (this.filesSize > zipSanitizerRule.getMax_extraction_size() || this.filesSize + zipEntry.getSize() > zipSanitizerRule.getMax_extraction_size()) {
         this.isValid = false;
         LOGGER.log(
            Level.SEVERE,
            "EXTRACTED  FILES SIZE EXCEEDED THE MAX_SIZE {0}  EXCEEDED AT {1}, ACTION : {2} ",
            new Object[]{zipSanitizerRule.getMax_extraction_size(), entryName, zipSanitizerRule.getAction()}
         );
         return this.handleAction(zipSanitizerRule, "ZIPSANITIZER_FILES_SIZE_EXCEEDED");
      } else if (this.filesCount > zipSanitizerRule.getMax_files_count()) {
         this.isValid = false;
         LOGGER.log(
            Level.SEVERE,
            "EXTRACTED FILES COUNT EXCEEDED THE MAX-COUNT {0} EXCEEDED AT {1},  ACTION : {2}",
            new Object[]{zipSanitizerRule.getMax_files_count(), entryName, zipSanitizerRule.getAction()}
         );
         return this.handleAction(zipSanitizerRule, "ZIPSANITIZER_FILES_COUNT_EXCEEDED");
      } else {
         return true;
      }
   }

   private boolean handleAction(ZipSanitizerRule zipSanitizerRule, String errorcode) {
      if (zipSanitizerRule.getAction().equals("error")) {
         throw new IAMSecurityException(errorcode);
      } else {
         return false;
      }
   }

   public boolean checkValidContentTypes(String contentType, ZSecZipEntry zipEntry) {
      if (this.zipSanitizerRule.getBlockedContentTypes() != null && this.zipSanitizerRule.getBlockedContentTypes().matcher(contentType).matches()) {
         LOGGER.log(Level.SEVERE, "BLACKLISTED CONTENT-TYPE FOUND {0} , Entry {1}", new Object[]{contentType, zipEntry.getName()});
         return this.handleAction(this.zipSanitizerRule, "ZIPSANITIZER_INVALID_CONTENT_TYPE_FOUND");
      } else if (this.zipSanitizerRule.getAllowedContentTypes() != null && !this.zipSanitizerRule.getAllowedContentTypes().matcher(contentType).matches()) {
         LOGGER.log(Level.SEVERE, "CONTENT TYPE - {0} NOT MATCHED WITH ALLOWED CONTENT_TYPES - Entry {1} ", new Object[]{contentType, zipEntry.getName()});
         return this.handleAction(this.zipSanitizerRule, "ZIPSANITIZER_INVALID_CONTENT_TYPE_FOUND");
      } else {
         return true;
      }
   }

   static String sanitizeZipEntryName(String entryName) {
      for (Matcher matcher = SLASHDOTDOTSLASH_PATTERN.matcher(entryName); matcher.find(); matcher = SLASHDOTDOTSLASH_PATTERN.matcher(entryName)) {
         entryName = matcher.replaceAll("\\/");
      }

      if (entryName.startsWith("../") || entryName.startsWith("..\\")) {
         entryName = entryName.substring(3, entryName.length());
      }

      if (entryName.endsWith("/..") || entryName.endsWith("\\..")) {
         entryName = entryName.substring(0, entryName.length() - 2) + "_";
      } else if (entryName.equals("..")) {
         entryName = "_";
      }

      return entryName;
   }

   static String getName(String name) {
      int unixSepIndex = name.lastIndexOf(47);
      int windowsSepIndex = name.lastIndexOf(92);
      int index = Math.max(unixSepIndex, windowsSepIndex);
      return index > -1 ? name.substring(index + 1, name.length()) : name;
   }

   private String getFileExtension(String name) {
      name = getName(name);
      int index = name.lastIndexOf(46);
      return index > -1 ? StringUtil.toLowerCase(name.substring(index + 1, name.length())) : "";
   }

   public void incrementFileCounters(ZSecZipEntry zipEntry) {
      this.filesCount++;
      this.filesSize = this.filesSize + zipEntry.getSize();
   }

   public void resetBuffer() {
      this.bufferedIs = null;
   }

   public boolean isEmptyZip(File tmpZip, String password, boolean is7ZipArchive) {
      ZSecZipFile tmpZipFile = null;

      boolean ex;
      try {
         tmpZipFile = new ZSecZipFile(tmpZip, password, is7ZipArchive);
         if (!is7ZipArchive) {
            return tmpZipFile.getZipFile().getFile().length() == 0L;
         }

         ex = tmpZipFile.get7ZipFile().getNextEntry() == null;
      } catch (Exception var17) {
         LOGGER.log(Level.SEVERE, null, var17.getMessage());
         return true;
      } finally {
         try {
            tmpZipFile.close();
         } catch (IOException var16) {
            LOGGER.log(Level.SEVERE, "Error occurred while closing the zip file : {0}", var16.getMessage());
         }
      }

      return ex;
   }

   protected static File createTempFile(String prefix, String suffix) throws IOException {
      return createTempFile(prefix, suffix, SecurityFilterProperties.getTemporaryDir());
   }

   protected static File createTempFile(String prefix, String suffix, File directory) throws IOException {
      return File.createTempFile(prefix + System.currentTimeMillis(), suffix, directory);
   }

   static enum FILE_TO_DELETE {
      TMPFILES,
      ZIPFILES;
   }
}
