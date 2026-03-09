package com.adventnet.tools.update;

public class FeaturePrdVersionInfo {
   private String productVersion = null;
   private FeatureVersionComp fvc = null;

   FeaturePrdVersionInfo() {
   }

   public void setFeatureVersionComp(FeatureVersionComp fvc) {
      this.fvc = fvc;
   }

   public FeatureVersionComp getFeatureVersionComp() {
      return this.fvc;
   }

   public void setProductVersion(String name) {
      this.productVersion = name;
   }

   public String getProductVersion() {
      return this.productVersion;
   }
}
