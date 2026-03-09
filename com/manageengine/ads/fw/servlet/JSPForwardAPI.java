package com.manageengine.ads.fw.servlet;

import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class JSPForwardAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile JSPForwardAPI instance = null;

   public static JSPForwardAPI getInstance() {
      if (instance == null) {
         synchronized (JSPForwardAPI.class) {
            if (instance == null) {
               instance = new JSPForwardAPI();
            }
         }
      }

      return instance;
   }

   private JSPForwardAPI() {
   }

   public String unspecified(HttpServletRequest request, HttpServletResponse response) {
      return "success";
   }
}
