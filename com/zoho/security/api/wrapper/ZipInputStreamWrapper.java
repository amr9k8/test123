package com.zoho.security.api.wrapper;

import com.adventnet.iam.security.IAMSecurityException;
import com.zoho.security.validator.zip.ZSecZipEntry;
import com.zoho.security.validator.zip.ZSecZipSanitizer;
import com.zoho.security.validator.zip.ZipSanitizerRule;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.lingala.zip4j.io.inputstream.ZipInputStream;
import net.lingala.zip4j.model.LocalFileHeader;

public class ZipInputStreamWrapper {
   private static final Logger LOGGER = Logger.getLogger(ZipInputStreamWrapper.class.getName());
   private ZipInputStream safeInputStream;
   private File tmpDestArchive;
   private ZipFileWrapper fileWrapper;
   private boolean isRead = false;

   public ZipInputStreamWrapper(InputStream in) {
      this(in, new ZipSanitizerRule());
   }

   public ZipInputStreamWrapper(InputStream in, ZipSanitizerRule rule) {
      this(in, StandardCharsets.UTF_8, rule);
   }

   public ZipInputStreamWrapper(InputStream in, Charset charset, ZipSanitizerRule rule) {
      this(in, charset, null, rule);
   }

   public ZipInputStreamWrapper(InputStream in, String password, ZipSanitizerRule rule) {
      this(in, StandardCharsets.UTF_8, password, rule);
   }

   public ZipInputStreamWrapper(InputStream in, Charset charset, String password, ZipSanitizerRule rule) {
      try {
         this.tmpDestArchive = ZipFileWrapper.createTempFile("SFZEW_FIS", ".zip");
         ZSecZipSanitizer.copyStreamToFile(this.tmpDestArchive, in);
         this.fileWrapper = new ZipFileWrapper(this.tmpDestArchive, charset, password, rule, false);
         FileInputStream var7;
         if ("sanitize".equals(rule.getAction())) {
            var7 = new FileInputStream(this.fileWrapper.getSafeTmpFile());
         } else {
            var7 = new FileInputStream(this.tmpDestArchive);
         }

         this.safeInputStream = password == null ? new ZipInputStream(var7, charset) : new ZipInputStream(var7, password.toCharArray(), charset);
      } catch (Exception var6) {
         if (this.tmpDestArchive != null && this.tmpDestArchive.exists()) {
            this.tmpDestArchive.delete();
         }

         if (var6 instanceof IAMSecurityException) {
            throw (IAMSecurityException)var6;
         } else {
            LOGGER.log(Level.SEVERE, " IOException while creating ZipInputStream : {0}", var6.getMessage());
            throw new IAMSecurityException("ZIPSANITIZER_ERROR");
         }
      }
   }

   public ZSecZipEntry getNextEntry() throws IOException {
      this.isRead = true;
      if (this.safeInputStream == null) {
         return null;
      } else {
         LocalFileHeader localFileHeader = this.safeInputStream.getNextEntry();
         return localFileHeader != null ? new ZSecZipEntry(localFileHeader, false) : null;
      }
   }

   public int available() throws IOException {
      return this.safeInputStream == null ? 0 : this.safeInputStream.available();
   }

   public int read(byte[] b, int off, int len) throws IOException {
      return this.safeInputStream == null ? 0 : this.safeInputStream.read(b, off, len);
   }

   public long skip(long n) throws IOException {
      return this.safeInputStream == null ? 0L : this.safeInputStream.skip(n);
   }

   public void close() throws IOException {
      if (this.safeInputStream != null) {
         if (!this.isRead) {
            this.safeInputStream.getNextEntry();
         }

         this.safeInputStream.close();
      }

      if (this.fileWrapper != null) {
         this.fileWrapper.close();
      }

      if (this.tmpDestArchive != null && this.tmpDestArchive.exists()) {
         this.tmpDestArchive.delete();
      }
   }

   public ZipInputStream getStream() {
      return this.safeInputStream;
   }

   public ZipFileWrapper getFileWrapper() {
      return this.fileWrapper;
   }
}
