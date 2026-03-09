package com.zoho.waf.api.ma;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;

public class FileInput {
   private String fileName;
   private String fileExtension;
   private File file;
   private InputStream contentStream;
   private byte[] bytesContent;

   public FileInput(String fileName, File content) {
      this.fileName = fileName;
      this.file = content;
      this.initFileExtension();
   }

   public FileInput(String fileName, InputStream content) {
      this.fileName = fileName;
      this.contentStream = content;
   }

   public FileInput(String fileName, byte[] content) {
      this.fileName = fileName;
      this.bytesContent = content;
   }

   public String getFileName() {
      return this.fileName;
   }

   public String getFileExtension() {
      return this.fileExtension;
   }

   private void initFileExtension() {
      if (this.fileName != null) {
         int idx = this.fileName.lastIndexOf(".");
         if (idx != -1) {
            this.fileExtension = this.fileName.substring(idx + 1);
         }
      }
   }

   public long getFileLength() {
      return this.file != null ? this.file.length() : -1L;
   }

   public InputStream getContent() throws FileNotFoundException {
      if (this.contentStream == null && this.file != null && this.bytesContent == null) {
         this.contentStream = new FileInputStream(this.file);
      } else if (this.contentStream == null && this.file == null && this.bytesContent != null) {
         this.contentStream = new ByteArrayInputStream(this.bytesContent);
      }

      return this.contentStream;
   }
}
