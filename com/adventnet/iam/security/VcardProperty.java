package com.adventnet.iam.security;

public class VcardProperty {
   private String key = null;
   private String value = null;

   public VcardProperty() {
   }

   public VcardProperty(String key, String value) {
      this.key = key;
      this.value = value;
   }

   public String getKey() {
      return this.key;
   }

   public String getValue() {
      return this.value;
   }

   public void setValue(String value) {
      this.value = value;
   }
}
