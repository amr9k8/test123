package com.adventnet.tools.update;

public class FeatureCompInfo {
   private String productName = null;
   private Object[] versions = new Object[0];

   FeatureCompInfo() {
   }

   void addPrdVersionInfo(FeaturePrdVersionInfo name) {
      int len = this.versions.length;
      Object[] tmp = new Object[len + 1];
      System.arraycopy(this.versions, 0, tmp, 0, len);
      tmp[len] = name;
      this.versions = tmp;
   }

   public Object[] getPrdVersionInfo() {
      return this.versions;
   }

   public void setProductName(String name) {
      this.productName = name;
   }

   public String getProductName() {
      return this.productName;
   }
}
