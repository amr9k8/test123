package com.zoho.waf.core.rule;

public enum VALIDATION_MODE {
   MATCH,
   BLOCK,
   MONITOR;

   // $VF: synthetic method
   private static VALIDATION_MODE[] $values() {
      return new VALIDATION_MODE[]{MATCH, BLOCK, MONITOR};
   }
}
