package com.zoho.waf.core.validator;

public final class ParsedObject {
   private Object value;

   public ParsedObject(Object value) {
      this.value = value;
   }

   public boolean hasValue() {
      return this.getValue() != null;
   }

   public Object getValue() {
      return this.value;
   }

   void merge(Object value) {
      if (this.value != null) {
         Class<?> currentValueClass = this.value.getClass();
         Class<?> incomingValueClss = value.getClass();
         if (!currentValueClass.isAssignableFrom(incomingValueClss)) {
            this.value = value;
         }
      }
   }
}
