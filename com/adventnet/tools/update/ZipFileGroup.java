package com.adventnet.tools.update;

import java.util.ArrayList;

public class ZipFileGroup {
   private String zipName = null;
   private ArrayList fileList = null;

   public ZipFileGroup() {
      this.fileList = new ArrayList();
   }

   public void setZipName(String name) {
      this.zipName = name;
   }

   public String getZipName() {
      return this.zipName;
   }

   public ArrayList getFilesList() {
      return this.fileList;
   }
}
