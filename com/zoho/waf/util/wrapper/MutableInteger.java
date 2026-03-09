package com.zoho.waf.util.wrapper;

public class MutableInteger {
   private int value;

   public void add(int operand) {
      this.value += operand;
   }

   public int intValue() {
      return this.value;
   }

   public void setValue(int value) {
      this.value = value;
   }
}
