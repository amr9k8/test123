package com.zoho.waf.api.type;

import com.zoho.waf.api.WAFAppAPI;

public interface APIDefinition {
   APIDefinition.PROTOCOL getAPIProtocol();

   WAFAppAPI getAppAPI();

   void setAppAPI(WAFAppAPI var1);

   public static enum PROTOCOL {
      HTTP;

      // $VF: synthetic method
      private static APIDefinition.PROTOCOL[] $values() {
         return new APIDefinition.PROTOCOL[]{HTTP};
      }
   }
}
