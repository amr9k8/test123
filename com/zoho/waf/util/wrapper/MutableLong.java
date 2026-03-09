package com.zoho.waf.util.wrapper;

public class MutableLong {
   private long value;

   public void increment() {
      this.value++;
   }

   public long longValue() {
      return this.value;
   }

   public void add(long operand) {
      this.value += operand;
   }

   public Long getValue() {
      return this.value;
   }
}
