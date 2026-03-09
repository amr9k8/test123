package com.zoho.waf.core.rule;

public enum Mode {
   CONTROL,
   LEARNING;

   public static boolean isLearning(String value) {
      return LEARNING.name().equals(value);
   }

   // $VF: synthetic method
   private static Mode[] $values() {
      return new Mode[]{CONTROL, LEARNING};
   }
}
