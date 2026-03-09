package com.adventnet.iam.security;

import org.json.JSONException;
import org.json.JSONObject;

public class WrappedJSONObject extends JSONObject {
   private JSONObject decryptedObject;

   public WrappedJSONObject() {
      this(false);
   }

   public WrappedJSONObject(boolean encryptionEnabled) {
      if (encryptionEnabled) {
         this.decryptedObject = new JSONObject();
      }
   }

   public WrappedJSONObject put(String key, Object value) throws JSONException {
      super.put(key, value);
      if (this.decryptedObject != null) {
         this.decryptedObject.put(key, value);
      }

      return this;
   }

   public WrappedJSONObject put(String key, Object value, Object encryptedValue) throws JSONException {
      if (encryptedValue != null) {
         super.put(key, encryptedValue);
         this.decryptedObject.put(key, value);
      } else {
         super.put(key, value);
         if (this.decryptedObject != null) {
            this.decryptedObject.put(key, value);
         }
      }

      return this;
   }

   public JSONObject getDecryptedValue() {
      return this.decryptedObject;
   }

   // $VF: synthetic method
   // $VF: bridge method
   public JSONObject put(String var1, Object var2) throws JSONException {
      return this.put(var1, var2);
   }
}
