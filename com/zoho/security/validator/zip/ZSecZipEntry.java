package com.zoho.security.validator.zip;

import java.io.File;
import net.lingala.zip4j.model.FileHeader;
import net.lingala.zip4j.model.LocalFileHeader;
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry;

public class ZSecZipEntry {
   private FileHeader zipEntry;
   private LocalFileHeader localZipEntry;
   private SevenZArchiveEntry sevenZEntry;
   private boolean is7ZipEntry;
   private File sevenZIPTempFile = null;

   public ZSecZipEntry(Object entry, boolean is7ZipFile) {
      if (is7ZipFile) {
         this.sevenZEntry = (SevenZArchiveEntry)entry;
         this.is7ZipEntry = true;
      } else if (entry instanceof FileHeader) {
         this.zipEntry = (FileHeader)entry;
      } else {
         this.localZipEntry = (LocalFileHeader)entry;
      }
   }

   public String getName() {
      if (this.is7ZipEntry) {
         return this.sevenZEntry.getName();
      } else {
         return this.zipEntry != null ? this.zipEntry.getFileName() : this.localZipEntry.getFileName();
      }
   }

   public long getSize() {
      if (this.is7ZipEntry) {
         return this.sevenZEntry.getSize();
      } else {
         return this.zipEntry != null ? this.zipEntry.getUncompressedSize() : this.localZipEntry.getUncompressedSize();
      }
   }

   public FileHeader getZipEntry() {
      return this.zipEntry;
   }

   public LocalFileHeader getLocalZipEntry() {
      return this.localZipEntry;
   }

   public SevenZArchiveEntry getSevenZipEntry() {
      return this.sevenZEntry;
   }

   public boolean isDirectory() {
      if (this.is7ZipEntry) {
         return this.sevenZEntry.isDirectory();
      } else {
         return this.zipEntry != null ? this.zipEntry.isDirectory() : this.localZipEntry.isDirectory();
      }
   }

   protected void setSevenZIPTempFile(File tempFile) {
      this.sevenZIPTempFile = tempFile;
   }

   protected File getSevenZIPTempFile() {
      return this.sevenZIPTempFile;
   }
}
