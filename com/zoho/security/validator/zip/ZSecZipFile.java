package com.zoho.security.validator.zip;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.Enumeration;
import java.util.Iterator;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.exception.ZipException;
import org.apache.commons.compress.archivers.sevenz.SevenZFile;

public class ZSecZipFile {
   private ZipFile zipFile;
   private SevenZFile sevenZFile;
   private String password;
   boolean is7Zip;
   private String filePath;
   private String fileName;

   public ZSecZipFile(File inputFile) throws IOException {
      this(inputFile, false);
   }

   public ZSecZipFile(File inputFile, boolean is7ZipFile) throws IOException {
      this(inputFile, (Charset)null, is7ZipFile);
   }

   public ZSecZipFile(File inputFile, Charset charset, boolean is7ZipFile) throws IOException {
      this(inputFile, charset, null, is7ZipFile);
   }

   public ZSecZipFile(File inputFile, String password, boolean is7ZipFile) throws IOException {
      this(inputFile, null, password, is7ZipFile);
   }

   public ZSecZipFile(File inputFile, Charset charset, String password, boolean is7ZipFile) throws IOException {
      if (is7ZipFile) {
         this.sevenZFile = password == null ? new SevenZFile(inputFile) : new SevenZFile(inputFile, password.toCharArray());
         this.is7Zip = true;
      } else {
         this.zipFile = password == null ? new ZipFile(inputFile) : new ZipFile(inputFile, password.toCharArray());
         if (charset != null) {
            this.zipFile.setCharset(charset);
         }
      }

      this.password = password;
      this.filePath = inputFile.getPath();
   }

   public ZipFile getZipFile() {
      return this.zipFile;
   }

   public SevenZFile get7ZipFile() {
      return this.sevenZFile;
   }

   public String getPassword() {
      return this.password;
   }

   public boolean is7ZipFile() {
      return this.is7Zip;
   }

   public String getName() {
      return this.filePath;
   }

   protected void setFileName(String fileName) {
      this.fileName = fileName;
   }

   public String getFileName() {
      return this.fileName;
   }

   public Enumeration entries() throws ZipException {
      return this.is7Zip
         ? new ZSecZipFile.IterableEnumeration(this.sevenZFile.getEntries().iterator(), this)
         : new ZSecZipFile.IterableEnumeration(this.zipFile.getFileHeaders().iterator(), this);
   }

   public InputStream getInputStream(ZSecZipEntry entry) throws IOException {
      if (this.is7Zip) {
         File tmpFile = entry.getSevenZIPTempFile();
         if (tmpFile == null) {
            InputStream sevenZipStream = this.sevenZFile.getInputStream(entry.getSevenZipEntry());
            tmpFile = ZipValidator.createTempFile("SFZEW_7z", ZipValidator.getName(entry.getName()) + ".tmp");
            this.writeStreamToFile(sevenZipStream, tmpFile);
            entry.setSevenZIPTempFile(tmpFile);
         }

         return new FileInputStream(tmpFile);
      } else {
         return this.zipFile.getInputStream(entry.getZipEntry());
      }
   }

   private void writeStreamToFile(InputStream inputStream, File destFile) throws IOException {
      if (inputStream != null && destFile != null) {
         FileOutputStream outStream = new FileOutputStream(destFile);
         byte[] buffer = new byte[8192];

         int len;
         try {
            while ((len = inputStream.read(buffer)) != -1) {
               outStream.write(buffer, 0, len);
            }
         } finally {
            if (inputStream != null) {
               inputStream.close();
            }

            if (outStream != null) {
               outStream.close();
            }
         }
      }
   }

   protected void closeEntry(ZSecZipEntry entry) {
      if (this.is7Zip) {
         File tmpEntryFile = entry.getSevenZIPTempFile();
         if (tmpEntryFile != null && tmpEntryFile.exists()) {
            tmpEntryFile.delete();
         }
      }
   }

   public void close() throws IOException {
      if (this.is7Zip) {
         this.sevenZFile.close();
      } else {
         this.zipFile.close();
      }
   }

   private class IterableEnumeration implements Enumeration {
      private final Iterator iter;
      private ZSecZipFile zSecZipFile;

      public IterableEnumeration(Iterator iter, ZSecZipFile zSecZipFile) {
         this.iter = iter;
         this.zSecZipFile = zSecZipFile;
      }

      @Override
      public boolean hasMoreElements() {
         return this.iter.hasNext();
      }

      public ZSecZipEntry nextElement() {
         return new ZSecZipEntry(this.iter.next(), ZSecZipFile.this.is7ZipFile());
      }

      // $VF: synthetic method
      // $VF: bridge method
      @Override
      public Object nextElement() {
         return this.nextElement();
      }
   }
}
