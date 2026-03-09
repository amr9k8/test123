package com.adventnet.tools.update.installer;

import java.io.Externalizable;
import java.io.IOException;
import java.io.ObjectInput;
import java.io.ObjectOutput;
import java.util.Properties;

public class PatchInfo implements Externalizable {
   private static final long serialVersionUID = 4652469667967483948L;
   private String fileName;
   private String productVersion;
   private String checkSum;

   public PatchInfo() {
   }

   public PatchInfo(String fileName, String productVersion) {
      this.fileName = fileName;
      this.productVersion = productVersion;
   }

   public String getFileName() {
      return this.fileName;
   }

   public String getProductVersion() {
      return this.productVersion;
   }

   public String getCheckSum() {
      return this.checkSum;
   }

   public void setCheckSum(String checkSum) {
      this.checkSum = checkSum;
   }

   @Override
   public void writeExternal(ObjectOutput out) throws IOException {
      out.writeObject(this.fileName);
      out.writeObject(this.productVersion);
      if (this.checkSum != null) {
         out.writeObject(this.checkSum);
      }
   }

   @Override
   public void readExternal(ObjectInput in) throws IOException, ClassNotFoundException {
      this.fileName = (String)in.readObject();
      this.productVersion = (String)in.readObject();
      if (in.available() >= 0) {
         this.checkSum = (String)in.readObject();
      }
   }

   public Properties getAsProperties() {
      String flag = this.fileName.concat(".");
      Properties properties = new Properties();
      properties.put(flag.concat("productVersion"), this.productVersion);
      if (this.checkSum != null) {
         properties.put(flag.concat("checkSum"), this.checkSum);
      }

      return properties;
   }

   public static PatchInfo parseProperty(Properties properties, String filename) {
      String flag = filename.concat(".");
      PatchInfo patchInfo = new PatchInfo(filename, properties.getProperty(flag.concat("productVersion")));
      String checkSum = properties.getProperty(flag.concat("checkSum"));
      if (checkSum != null) {
         patchInfo.setCheckSum(checkSum);
      }

      return patchInfo;
   }
}
