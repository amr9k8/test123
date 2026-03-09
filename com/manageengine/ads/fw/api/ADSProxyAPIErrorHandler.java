package com.manageengine.ads.fw.api;

import org.json.JSONObject;

public class ADSProxyAPIErrorHandler extends ExposedAPIErrorHandlerImpl {
   public static final String AUTHENTICATION_REQUIRED = "PS001";
   public static final String PROXY_SERVER_DOWN = "PS002";
   public static final String UPDATE_FAILED = "PS003";

   @Override
   public JSONObject getErrorResponse(String code) {
      JSONObject error = super.getErrorResponse(code);
      if (error != null) {
         return error;
      } else {
         String description = null;
         switch (code) {
            case "PS001":
               description = "ads.restapi.proxyapi.error.authentication_required";
               break;
            case "PS002":
               description = "ads.restapi.proxyapi.error.proxy_server_down";
               break;
            case "PS003":
               description = "ads.restapi.proxyapi.error.update_failed";
         }

         return super.getErrorResponse(code, description);
      }
   }
}
