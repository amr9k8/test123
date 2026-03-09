package com.zoho.waf.agent;

import com.zoho.waf.util.HashCodeUtil;
import com.zoho.waf.util.format.DataFormat;

public class WAFAgentMilestone implements WAFPackage {
   public static final String WAF_MILESTONE_PACKAGE_NAME = "WAFMilestone";
   protected String version;

   protected WAFAgentMilestone() {
      this.version = WAFAgentProxy.class.getPackage().getImplementationVersion();
   }

   public WAFAgentMilestone(DataFormat data) {
      this.version = data.getString("VERSION");
   }

   @Override
   public String getName() {
      return "WAFMilestone";
   }

   @Override
   public String getVersion() {
      return this.version;
   }

   @Override
   public String getChecksum() {
      return null;
   }

   @Override
   public int hashCode() {
      return HashCodeUtil.hash(this.version);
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
         WAFAgentMilestone other = (WAFAgentMilestone)obj;
         if (this.version == null) {
            if (other.version != null) {
               return false;
            }
         } else if (!this.version.equals(other.version)) {
            return false;
         }

         return true;
      }
   }
}
