package com.adventnet.tools.update;

import java.util.ArrayList;

public class NewFileGroup {
   private String versionName = null;
   private ArrayList fileList = null;

   public NewFileGroup() {
      this.fileList = new ArrayList();
   }

   public void setVersionName(String name) {
      this.versionName = name;
   }

   public String getVersionName() {
      return this.versionName;
   }

   public ArrayList getFilesList() {
      return this.fileList;
   }
}
