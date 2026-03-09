package com.manageengine.ads.fw.common.table.constants;

public enum ResponseType {
   APPLICATIONJSON,
   APPLICATIONOCTSTREAM,
   PLAINORHTML,
   APPLICATIONTEXT,
   UNKNOWN;

   public String getResponseType() {
      switch (this) {
         case APPLICATIONJSON:
            return "application/json";
         case APPLICATIONOCTSTREAM:
            return "application/octet-stream";
         case APPLICATIONTEXT:
            return "application/text";
         case PLAINORHTML:
         default:
            return "text/html";
      }
   }

   public static ResponseType get(String contentType) {
      if (contentType == null) {
         return UNKNOWN;
      } else {
         switch (contentType) {
            case "application/json":
               return APPLICATIONJSON;
            case "text/html":
               return PLAINORHTML;
            case "application/octet-stream":
               return APPLICATIONOCTSTREAM;
            case "application/text":
               return APPLICATIONTEXT;
            default:
               return UNKNOWN;
         }
      }
   }
}
