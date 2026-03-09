package com.adventnet.iam.security;

public class RequestConstants {
   public static enum HEADER_NAME {
      AUTHORIZATION("Authorization"),
      SYSTEM_AUTHORIZATION("ZS-SystemAuthorization");

      private String value = null;

      private HEADER_NAME(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }
   }

   public static enum PARAM_NAME {
      ISC_SIGNATURE_PARAM_NAME("iscsignature");

      private String value = null;

      private PARAM_NAME(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }
   }
}
