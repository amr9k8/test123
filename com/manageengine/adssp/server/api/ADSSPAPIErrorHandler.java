package com.manageengine.adssp.server.api;

import com.manageengine.ads.fw.api.RestAPIErrorHandlerImpl;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSSPAPIErrorHandler extends RestAPIErrorHandlerImpl {
   private static Logger logger = Logger.getLogger("ADSLogger");
   public static final String API_NOT_FOUND = "00000006";
   public static final String USER_NOT_AUTH = "00001001";
   public static final String API_NOT_AUTH = "00001002";
   public static final String NOT_LICENSED = "00001003";
   public static final String NO_RESULT_FOUND = "00001004";
   public static final String REQUEST_CREATION_ERROR = "00001005";
   public static final String MOBILE_API_RESTRICTED_ERROR = "00001006";
   public static final String MOBILE_PERMISSION_DENIED = "00001007";

   public Properties getErrorProperties(String errorCode, Properties params) {
      logger.log(Level.INFO, "errorCode = " + errorCode);
      logger.log(Level.INFO, "params = " + params);
      if (errorCode.equals("00001001")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.user_not_authorized", "00001001");
      } else if (errorCode.equals("00001002")) {
         return this.getFormattedStatus("SEVERE", "ads.restapi.error.api_not_authorized", "00001002");
      } else if (errorCode.equals("00001003")) {
         return this.getFormattedStatus("SEVERE", "adssp.config.admin_tools.helpdesk.returned_false", "00001003");
      } else if (errorCode.equals("00001004")) {
         return this.getFormattedStatus("SEVERE", "adssp.common.text.no_results_available", "00001004");
      } else if (errorCode.equals("00001005")) {
         return this.getFormattedStatus("SEVERE", "adssp.domain_user.workflow.request.request_creation_error", "00001005");
      } else if (errorCode.equals("00001006")) {
         return this.getFormattedStatus("SEVERE", "adssp.mobile_app.restapi.restricted_error", "00001006");
      } else {
         return errorCode.equals("00001007") ? ADSSPAPIUtil.getFormattedStatus("00001007") : super.getErrorProperties(errorCode, params);
      }
   }
}
