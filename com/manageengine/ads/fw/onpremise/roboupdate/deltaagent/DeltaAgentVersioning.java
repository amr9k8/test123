package com.manageengine.ads.fw.onpremise.roboupdate.deltaagent;

import com.manageengine.ads.fw.util.CommonUtil;
import com.zoho.versioning.Component;
import com.zoho.versioning.PatchType;

public class DeltaAgentVersioning implements Component {
   public String name() {
      return CommonUtil.getProductName();
   }

   public String version() {
      return CommonUtil.getBuildNumber();
   }

   public PatchType getPatchType(String version) {
      return version.equalsIgnoreCase(this.version()) ? PatchType.SAME : PatchType.MAJOR;
   }

   public int compare(String version1, String version2) {
      return new Integer(version1).compareTo(new Integer(version2));
   }

   // $VF: synthetic method
   // $VF: bridge method
   public int compare(Object var1, Object var2) {
      return this.compare((String)var1, (String)var2);
   }
}
