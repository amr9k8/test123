package com.manageengine.ads.fw.api;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ADSDomainAPIErrorHandler extends ExposedAPIErrorHandlerImpl {
   public static final String INVALID_DOMAIN = "INVALID_DOMAIN";
   public static final String DOMAIN_NOT_AVAILABLE = "DOMAIN_NOT_AVAILABLE";
   public static final String INVALID_OR_INSUFFICIENT_CREDENTIAL = "INVALID_OR_INSUFFICIENT_CREDENTIAL";
   public static final String FAILURE_IN_SERVER = "FAILURE_IN_SERVER";
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public JSONObject getErrorResponse(String code) {
      JSONObject error = new JSONObject();

      try {
         error.put("DOMAIN_STATUS", "FAILURE");
         error.put("ERROR_MSG", code);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Unable to format error response for given code. ", (Throwable)var4);
      }

      return error;
   }
}
