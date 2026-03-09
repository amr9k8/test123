package com.zoho.waf.util.function;

@FunctionalInterface
public interface CheckedBooleanSupplier {
   boolean get() throws Exception;

   static boolean trueNoOp() {
      return true;
   }
}
