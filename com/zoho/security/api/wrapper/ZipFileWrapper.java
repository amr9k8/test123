package com.zoho.security.api.wrapper;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.iam.security.SecurityFilterProperties;
import com.adventnet.iam.security.SecurityUtil;
import com.zoho.security.validator.zip.ZSecZipEntry;
import com.zoho.security.validator.zip.ZSecZipFile;
import com.zoho.security.validator.zip.ZSecZipSanitizer;
import com.zoho.security.validator.zip.ZipSanitizerRule;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.Enumeration;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.exception.ZipException;
import net.lingala.zip4j.model.FileHeader;

public class ZipFileWrapper {
   private static final Logger LOGGER = Logger.getLogger(ZipFileWrapper.class.getName());
   private ZSecZipFile safeZipFile = null;
   private String originalZIPFileName;
   private File tmpDestArchive;

   public ZipFileWrapper(File file) {
      this(file, new ZipSanitizerRule());
   }

   public ZipFileWrapper(File file, ZipSanitizerRule rule) {
      this(file, rule, false);
   }

   public ZipFileWrapper(File file, Charset charset, ZipSanitizerRule rule) {
      this(file, charset, rule, false);
   }

   public ZipFileWrapper(File file, ZipSanitizerRule rule, boolean validate7ZIPSourceArchive) {
      this(file, (Charset)null, rule, validate7ZIPSourceArchive);
   }

   public ZipFileWrapper(File file, Charset charset, ZipSanitizerRule rule, boolean validate7ZIPSourceArchive) {
      this(file, charset, null, rule, validate7ZIPSourceArchive);
   }

   public ZipFileWrapper(File file, String password, ZipSanitizerRule rule, boolean validate7ZIPSourceArchive) {
      this(file, null, password, rule, validate7ZIPSourceArchive);
   }

   public ZipFileWrapper(File file, Charset charset, String password, ZipSanitizerRule sanitizerRule, boolean validate7ZIPSourceArchive) {
      this.originalZIPFileName = file.getName();

      try {
         boolean is7Zip = validate7ZIPSourceArchive && SecurityUtil.is7Zip(SecurityUtil.getMimeTypeUsingTika(file, this.originalZIPFileName));
         if ("sanitize".equals(sanitizerRule.getAction())) {
            this.tmpDestArchive = createTempFile("SFZEW_FW", this.originalZIPFileName);
            ZSecZipSanitizer.extractToArchive(sanitizerRule, file, this.tmpDestArchive, password, validate7ZIPSourceArchive);
            this.safeZipFile = new ZSecZipFile(this.tmpDestArchive, charset, password, is7Zip);
         } else {
            ZSecZipSanitizer.validateArchive(sanitizerRule, file, password);
            this.safeZipFile = new ZSecZipFile(file, charset, password, is7Zip);
         }
      } catch (Exception var7) {
         if (var7 instanceof IAMSecurityException) {
            throw (IAMSecurityException)var7;
         } else {
            LOGGER.log(Level.SEVERE, " IOException while creating ZipFile Wrapper : {0}", var7.getMessage());
            throw new IAMSecurityException("ZIPSANITIZER_ERROR");
         }
      }
   }

   public ZSecZipFile getZSecZipFile() {
      return this.safeZipFile;
   }

   public Enumeration entries() throws IOException {
      return this.safeZipFile == null ? null : this.safeZipFile.entries();
   }

   public String getName() {
      return this.originalZIPFileName;
   }

   public ZSecZipEntry getEntry(String name) throws ZipException {
      ZipFile zipFile = null;

      try {
         FileHeader fileHeader;
         if (this.safeZipFile != null && (zipFile = this.safeZipFile.getZipFile()) != null && (fileHeader = zipFile.getFileHeader(name)) != null) {
            return new ZSecZipEntry(fileHeader, false);
         }
      } catch (ZipException var5) {
      }

      return null;
   }

   public String getComment() {
      ZipFile zipFile = null;

      try {
         if (this.safeZipFile != null && (zipFile = this.safeZipFile.getZipFile()) != null) {
            return zipFile.getComment();
         }
      } catch (ZipException var3) {
      }

      return null;
   }

   public InputStream getInputStream(ZSecZipEntry entry) throws IOException {
      return this.safeZipFile == null ? null : this.safeZipFile.getInputStream(entry);
   }

   public int size() {
      ZipFile zipFile = null;

      try {
         if (this.safeZipFile != null && (zipFile = this.safeZipFile.getZipFile()) != null) {
            return zipFile.getFileHeaders().size();
         }
      } catch (ZipException var3) {
      }

      return 0;
   }

   protected File getSafeTmpFile() {
      return this.tmpDestArchive;
   }

   public void close() throws IOException {
      if (this.safeZipFile != null) {
         this.safeZipFile.close();
      }

      if (this.tmpDestArchive != null) {
         this.tmpDestArchive.delete();
      }
   }

   protected static File createTempFile(String prefix, String suffix) throws IOException {
      return File.createTempFile(prefix + System.currentTimeMillis(), suffix, SecurityFilterProperties.getTemporaryDir());
   }
}
