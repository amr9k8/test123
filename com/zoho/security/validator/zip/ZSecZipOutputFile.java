package com.zoho.security.validator.zip;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import net.lingala.zip4j.ZipFile;
import net.lingala.zip4j.exception.ZipException;
import net.lingala.zip4j.model.ZipParameters;
import net.lingala.zip4j.model.enums.CompressionLevel;
import net.lingala.zip4j.model.enums.EncryptionMethod;
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile;

public class ZSecZipOutputFile {
   private ZipFile destZIPFile;
   private SevenZOutputFile sevenZipOutputFile;
   private String password;
   private boolean is7Zip;

   public ZSecZipOutputFile(File destination, boolean is7ZipFile) throws IOException {
      this(destination, null, is7ZipFile);
   }

   public ZSecZipOutputFile(File destination, String password, boolean is7ZipFile) throws IOException {
      if (is7ZipFile) {
         this.sevenZipOutputFile = new SevenZOutputFile(destination);
         this.is7Zip = true;
      } else {
         destination.delete();
         this.destZIPFile = password == null ? new ZipFile(destination) : new ZipFile(destination, password.toCharArray());
      }

      this.password = password;
   }

   public void putEntry(ZSecZipFile zSecZipFile, ZSecZipEntry entry) throws IOException {
      this.putEntry(entry.getName(), entry.isDirectory(), zSecZipFile.getInputStream(entry));
   }

   public void putEntry(String entryName, boolean isDirectory, InputStream entryStream) throws IOException {
      if (this.is7Zip) {
         this.putEntryTo7ZIP(entryName, isDirectory, entryStream);
      } else {
         this.putEntryToZIP(entryName, entryStream);
      }
   }

   private void putEntryToZIP(String entryName, InputStream entryStream) throws ZipException {
      ZipParameters parameters = new ZipParameters();
      parameters.setFileNameInZip(entryName);
      if (this.password != null) {
         parameters.setEncryptFiles(true);
         parameters.setCompressionLevel(CompressionLevel.HIGHER);
         parameters.setEncryptionMethod(EncryptionMethod.AES);
      }

      this.destZIPFile.addStream(entryStream, parameters);
   }

   private void putEntryTo7ZIP(String entryName, boolean isDirectory, InputStream entryStream) throws IOException {
      ZSec7ZipOutputFile.putEntryTo7ZIP(this.sevenZipOutputFile, entryName, isDirectory, entryStream);
   }

   public void closeEntry() throws IOException {
      if (this.is7Zip) {
         this.sevenZipOutputFile.closeArchiveEntry();
      }
   }

   public void close() throws IOException {
      if (this.is7Zip) {
         this.sevenZipOutputFile.close();
      } else {
         this.destZIPFile.close();
      }
   }
}
