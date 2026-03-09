package com.zoho.mickey;

import com.zoho.versioning.Component;
import com.zoho.versioning.PatchType;

public class MickeyLite implements Component {
   public int compare(String version1, String version2) {
      return new Integer(version1).compareTo(new Integer(version2));
   }

   public PatchType getPatchType(String version) {
      if (version.equalsIgnoreCase(this.version())) {
         return PatchType.SAME;
      } else if (Double.parseDouble(version) / 1000.0 > Double.parseDouble(this.version()) / 1000.0) {
         return PatchType.MAJOR;
      } else if (Double.parseDouble(version) % 1000.0 / 100.0 > Double.parseDouble(this.version()) % 1000.0 / 100.0) {
         return PatchType.MINOR;
      } else {
         return Double.parseDouble(version) % 10.0 > Double.parseDouble(this.version()) % 10.0 ? PatchType.MAINTENANCE : PatchType.LOWER;
      }
   }

   public String name() {
      return "AdventNetMickeyLite";
   }

   public String version() {
      return "4343";
   }

   public String description() {
      return "Micro Kernel Framework";
   }

   public String[] componentType() {
      return new String[0];
   }

   public String[][] dependencies() {
      return new String[][]{{"Versioning", "1.0.0"}};
   }

   // $VF: synthetic method
   // $VF: bridge method
   public int compare(Object var1, Object var2) {
      return this.compare((String)var1, (String)var2);
   }
}
