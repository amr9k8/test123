package com.adventnet.tools.update;

public class FeatureVersionComp {
   private String[] versions = new String[0];
   private String version = null;
   private String option = null;

   public void addVersion(String fName, String option, String versionName) {
      int len = this.versions.length;
      String[] tmp = new String[len + 3];
      System.arraycopy(this.versions, 0, tmp, 0, len);
      tmp[len] = fName;
      tmp[len + 1] = option;
      tmp[len + 2] = versionName;
      this.versions = tmp;
   }

   public String[] getVersions() {
      return this.versions;
   }

   public void setCompPatchOption(String opt) {
      this.option = opt;
   }

   public String getCompPatchOption() {
      return this.option;
   }

   public void setCompPatchVersion(String ver) {
      this.version = ver;
   }

   public String getCompPatchVersion() {
      return this.version;
   }
}
