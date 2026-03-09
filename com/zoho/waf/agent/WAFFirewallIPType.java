package com.zoho.waf.agent;

public enum WAFFirewallIPType {
   WHITE_LIST,
   BLACK_LIST,
   GREY_LIST;

   public static WAFFirewallIPType getByName(String name) {
      for (WAFFirewallIPType ipType : values()) {
         if (ipType.name().equals(name)) {
            return ipType;
         }
      }

      return null;
   }

   // $VF: synthetic method
   private static WAFFirewallIPType[] $values() {
      return new WAFFirewallIPType[]{WHITE_LIST, BLACK_LIST, GREY_LIST};
   }
}
