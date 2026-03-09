package com.zoho.waf.api.http;

public enum WAFStatus {
   allowed,
   suspected,
   blocked;

   // $VF: synthetic method
   private static WAFStatus[] $values() {
      return new WAFStatus[]{allowed, suspected, blocked};
   }
}
