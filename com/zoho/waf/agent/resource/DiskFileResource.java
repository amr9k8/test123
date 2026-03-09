package com.zoho.waf.agent.resource;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.io.File;

public class DiskFileResource extends AppResource {
   private String directory;
   private String fileName;
   private String fileExtension;

   public DiskFileResource(File file) {
      super(file.toString(), AppResource.RESOURCE_TYPE.FILE);
      this.directory = file.getParent();
      this.fileName = file.getName();
      int extensionIndex = this.fileName.lastIndexOf(46);
      if (extensionIndex != -1 && extensionIndex + 1 < this.fileName.length()) {
         this.fileExtension = this.fileName.substring(extensionIndex + 1);
      }
   }

   public DiskFileResource(DataFormat data) {
      super(data);
      this.directory = data.getString("DIRECTORY");
      this.fileName = data.getString("FILE_NAME");
      this.fileExtension = data.getString("FILE_EXTENSION");
   }

   public String getDirectory() {
      return this.directory;
   }

   public String getFileName() {
      return this.fileName;
   }

   public String getFileExtension() {
      return this.fileExtension;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      data.put("DIRECTORY", this.getDirectory());
      data.put("FILE_NAME", this.getFileName());
      data.put("FILE_EXTENSION", this.getFileExtension());
      return data;
   }
}
