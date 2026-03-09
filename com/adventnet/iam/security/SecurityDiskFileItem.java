package com.adventnet.iam.security;

import java.io.File;
import org.apache.commons.fileupload.disk.DiskFileItem;
import org.apache.commons.fileupload.disk.DiskFileItemFactory;

class SecurityDiskFileItem extends DiskFileItem {
   private final TempFileName tempFileName;
   private transient File tempFile;

   public SecurityDiskFileItem(TempFileName srw, String fieldName, String contentType, boolean isFormField, String fileName, int sizeThreshold, File repository) {
      super(fieldName, contentType, isFormField, fileName, sizeThreshold, repository);
      this.tempFileName = srw;
   }

   protected File getTempFile() {
      if (this.tempFile == null) {
         this.tempFile = SecurityUtil.createTempFile(this.tempFileName);
      }

      return this.tempFile;
   }

   static DiskFileItem createDiskFileItem(
      TempFileName tempFileName, DiskFileItemFactory factory, String fieldName, String contentType, boolean isFormField, String fileName
   ) {
      DiskFileItem fileItem = new SecurityDiskFileItem(
         tempFileName, fieldName, contentType, isFormField, fileName, factory.getSizeThreshold(), factory.getRepository()
      );
      fileItem.setDefaultCharset(factory.getDefaultCharset());
      return fileItem;
   }
}
