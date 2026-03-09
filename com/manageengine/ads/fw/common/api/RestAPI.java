package com.manageengine.ads.fw.common.api;

public class RestAPI {
   public static enum HTTPMethod {
      GET,
      POST,
      PUT,
      DELETE,
      HEAD,
      CONNECT,
      OPTIONS,
      TRACE,
      PATCH;

      public static String toString(int method) {
         switch (method) {
            case 0:
               return GET.toString();
            case 1:
               return POST.toString();
            case 2:
               return PUT.toString();
            case 3:
               return DELETE.toString();
            case 4:
               return HEAD.toString();
            case 5:
               return CONNECT.toString();
            case 6:
               return OPTIONS.toString();
            case 7:
               return TRACE.toString();
            case 8:
               return PATCH.toString();
            default:
               return null;
         }
      }

      public static int getValue(String name) {
         switch (name) {
            case "GET":
               return 0;
            case "POST":
               return 1;
            case "PUT":
               return 2;
            case "DELETE":
               return 3;
            case "HEAD":
               return 4;
            case "CONNECT":
               return 5;
            case "OPTIONS":
               return 6;
            case "TRACE":
               return 7;
            case "PATCH":
               return 8;
            default:
               return -1;
         }
      }
   }
}
