package com.adventnet.tools.update;

import java.util.Objects;

public class ReadMe {
   private String readmeFile;
   private String opensWith;

   ReadMe() {
   }

   ReadMe(String readmeFile, String opensWith) {
      this.readmeFile = readmeFile;
      this.opensWith = opensWith;
   }

   public String getReadmeFile() {
      return this.readmeFile;
   }

   public void setReadmeFile(String readmeFile) {
      this.readmeFile = readmeFile;
   }

   public String getOpensWith() {
      return this.opensWith;
   }

   public void setOpensWith(String opensWith) {
      this.opensWith = opensWith;
   }

   @Override
   public int hashCode() {
      return Objects.hash(this.readmeFile);
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj == null) {
         return false;
      } else if (this.getClass() != obj.getClass()) {
         return false;
      } else {
         ReadMe other = (ReadMe)obj;
         return Objects.equals(this.opensWith, other.opensWith) && Objects.equals(this.readmeFile, other.readmeFile);
      }
   }
}
