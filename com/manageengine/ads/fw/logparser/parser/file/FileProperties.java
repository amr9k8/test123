package com.manageengine.ads.fw.logparser.parser.file;

import com.manageengine.ads.fw.logparser.constants.FileSourceTypeEnum;

public class FileProperties {
   private final String deviceAddress;
   private final String userName;
   private final String password;
   private final FileSourceTypeEnum sourceTypeEnum;
   private String fileDir = null;
   private String fileName = null;

   public FileProperties(String deviceAddress, String userName, String password, String filePath, FileSourceTypeEnum sourceTypeEnum) {
      this.deviceAddress = deviceAddress;
      this.userName = userName;
      this.password = password;
      this.sourceTypeEnum = sourceTypeEnum;
      filePath = filePath.replace("\\", "/");
      this.fileDir = filePath.substring(0, filePath.lastIndexOf("/") + 1);
      this.fileName = filePath.substring(filePath.lastIndexOf(47) + 1, filePath.length());
   }

   public String getDeviceAddress() {
      return this.deviceAddress;
   }

   public String getUserName() {
      return this.userName;
   }

   public String getPassword() {
      return this.password;
   }

   public String getFileDir() {
      return this.fileDir;
   }

   public String getFileName() {
      return this.fileName;
   }

   public FileSourceTypeEnum getSourceTypeEnum() {
      return this.sourceTypeEnum;
   }
}
