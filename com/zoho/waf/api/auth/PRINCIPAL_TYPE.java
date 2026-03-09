package com.zoho.waf.api.auth;

public enum PRINCIPAL_TYPE {
   USER,
   ORG,
   SYSTEM;

   // $VF: synthetic method
   private static PRINCIPAL_TYPE[] $values() {
      return new PRINCIPAL_TYPE[]{USER, ORG, SYSTEM};
   }
}
