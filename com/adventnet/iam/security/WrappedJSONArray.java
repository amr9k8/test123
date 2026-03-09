package com.adventnet.iam.security;

import org.json.JSONArray;
import org.json.JSONException;

public class WrappedJSONArray extends JSONArray {
   private JSONArray decryptedArray;

   public WrappedJSONArray() {
      this(false);
   }

   public WrappedJSONArray(boolean encryptionEnabled) {
      if (encryptionEnabled) {
         this.decryptedArray = new JSONArray();
      }
   }

   public WrappedJSONArray put(Object value) {
      super.put(value);
      if (this.decryptedArray != null) {
         this.decryptedArray.put(value);
      }

      return this;
   }

   public WrappedJSONArray put(Object value, Object encryptedValue) throws JSONException {
      if (encryptedValue != null) {
         super.put(encryptedValue);
         this.decryptedArray.put(value);
      } else {
         super.put(value);
         if (this.decryptedArray != null) {
            this.decryptedArray.put(value);
         }
      }

      return this;
   }

   public JSONArray getDecryptedValue() {
      return this.decryptedArray;
   }

   // $VF: synthetic method
   // $VF: bridge method
   public JSONArray put(Object var1) {
      return this.put(var1);
   }
}
