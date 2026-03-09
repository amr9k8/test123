package com.adventnet.tools.update.viewer;

import java.io.File;
import java.util.Properties;

public class DocumentNodeProps {
   private String id = null;
   private String desc = null;
   private String dispName = null;
   private String fileName = null;
   private Properties miscProps = new Properties();

   public DocumentNodeProps(String id, String dispName, String fileName) {
      if (id == null) {
         throw new IllegalArgumentException("The ID cannot be null for DocumentNodeProps");
      } else {
         this.id = id;
         if (dispName == null) {
            this.dispName = id;
         } else {
            this.dispName = dispName;
         }

         this.fileName = fileName;
      }
   }

   public String getID() {
      return this.id;
   }

   public String getDisplayName() {
      return this.dispName;
   }

   public void setDescription(String desc) {
      this.desc = desc;
   }

   public String getDescription() {
      return this.desc;
   }

   public void setMiscProperties(Properties props) {
      this.miscProps = props;
   }

   public Properties getMiscProperties() {
      return this.miscProps;
   }

   public File getDocumentFile() {
      return new File(this.fileName);
   }

   @Override
   public String toString() {
      return "DocumentNodeProps - ID : "
         + this.id
         + ", DispName : "
         + this.dispName
         + ", File Name : "
         + this.fileName
         + ", Description : "
         + this.desc
         + ", Misc. Properties : "
         + this.miscProps;
   }
}
