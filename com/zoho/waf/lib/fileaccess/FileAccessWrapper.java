package com.zoho.waf.lib.fileaccess;

import com.zoho.waf.core.type.def.DiskFileDefinition;
import com.zoho.waf.lib.error.ResourceAccessException;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

public class FileAccessWrapper {
   private final String filePath;
   private final File file;

   public FileAccessWrapper(String filePath) throws ResourceAccessException {
      this.filePath = filePath;
      this.file = new File(filePath);
   }

   public FileAccessWrapper(File file) throws ResourceAccessException {
      this.filePath = file.getPath();
      this.file = file;
   }

   public FileInputStreamWrapper getReadStream() throws ResourceAccessException, FileNotFoundException, IOException {
      DiskFileAccess diskFileAccess = new DiskFileAccess(this.filePath, DiskFileDefinition.ACCESS_TYPE.READ);

      try {
         diskFileAccess.before();
         FileInputStreamWrapper fileInputStreamWrapper = new FileInputStreamWrapper(this);
         diskFileAccess.after();
         return fileInputStreamWrapper;
      } catch (FileNotFoundException var3) {
         diskFileAccess.error(var3.getMessage());
         throw var3;
      }
   }

   public FileOutputStreamWrapper getWriteStream() throws ResourceAccessException, FileNotFoundException, IOException {
      DiskFileAccess diskFileAccess = new DiskFileAccess(this.filePath, DiskFileDefinition.ACCESS_TYPE.CREATE);

      try {
         diskFileAccess.before();
         FileOutputStreamWrapper fileOutputStreamWrapper = new FileOutputStreamWrapper(this, false);
         diskFileAccess.after();
         return fileOutputStreamWrapper;
      } catch (FileNotFoundException var3) {
         diskFileAccess.error(var3.getMessage());
         throw var3;
      }
   }

   public FileOutputStreamWrapper getUpdateStream() throws ResourceAccessException, FileNotFoundException, IOException {
      DiskFileAccess diskFileAccess = new DiskFileAccess(this.filePath, DiskFileDefinition.ACCESS_TYPE.UPDATE);

      try {
         diskFileAccess.before();
         FileOutputStreamWrapper fileOutputStreamWrapper = new FileOutputStreamWrapper(this, true);
         diskFileAccess.after();
         return fileOutputStreamWrapper;
      } catch (FileNotFoundException var3) {
         diskFileAccess.error(var3.getMessage());
         throw var3;
      }
   }

   public FileReaderWrapper getReader() throws ResourceAccessException, FileNotFoundException, IOException {
      DiskFileAccess diskFileAccess = new DiskFileAccess(this.filePath, DiskFileDefinition.ACCESS_TYPE.READ);

      try {
         diskFileAccess.before();
         FileReaderWrapper fileReaderWrapper = new FileReaderWrapper(this);
         diskFileAccess.after();
         return fileReaderWrapper;
      } catch (FileNotFoundException var3) {
         diskFileAccess.error(var3.getMessage());
         throw var3;
      }
   }

   public FileWriterWrapper getWriter() throws ResourceAccessException, IOException {
      DiskFileAccess diskFileAccess = new DiskFileAccess(this.filePath, DiskFileDefinition.ACCESS_TYPE.CREATE);

      try {
         diskFileAccess.before();
         FileWriterWrapper fileWriterWrapper = new FileWriterWrapper(this, false);
         diskFileAccess.after();
         return fileWriterWrapper;
      } catch (IOException var3) {
         diskFileAccess.error(var3.getMessage());
         throw var3;
      }
   }

   public FileWriterWrapper getUpdater() throws ResourceAccessException, IOException {
      DiskFileAccess diskFileAccess = new DiskFileAccess(this.filePath, DiskFileDefinition.ACCESS_TYPE.UPDATE);

      try {
         diskFileAccess.before();
         FileWriterWrapper fileWriterWrapper = new FileWriterWrapper(this, true);
         diskFileAccess.after();
         return fileWriterWrapper;
      } catch (IOException var3) {
         diskFileAccess.error(var3.getMessage());
         throw var3;
      }
   }

   File getValidatedFile() {
      return this.file;
   }
}
