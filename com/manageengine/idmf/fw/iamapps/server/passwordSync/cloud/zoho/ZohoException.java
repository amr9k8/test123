package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.zoho;

import com.manageengine.idmf.fw.iamapps.client.IDMAppsAPI;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ZohoException extends Exception {
   private static final long serialVersionUID = -3029843632991306639L;
   private static final Logger LOGGER = Logger.getLogger("IDMFLogger");
   private String message;

   public ZohoException(String message) {
      this.message = message;
   }

   public ZohoException(ZohoException.ErrorCode errorCode) {
      this(errorCode.getIDMMessage());
   }

   @Override
   public String getMessage() {
      return this.message;
   }

   public static String getErrorMessage(String errorCode) {
      String msg = IDMAppsAPI.setIDMErrorMessage("00009");

      try {
         msg = ZohoException.ErrorCode.valueOf(errorCode).getIDMMessage();
      } catch (Exception var3) {
         LOGGER.log(Level.WARNING, "Unhandled ErrorCode : {0}, Exception : {1}", new Object[]{errorCode, var3.getMessage()});
         LOGGER.log(Level.FINE, null, var3);
      }

      return msg;
   }

   public static enum ErrorCode {
      API100("Operation not allowed. Authorization failed", IDMAppsAPI.setIDMErrorMessage("00025")),
      API101("API not enabled", IDMAppsAPI.setIDMErrorMessage("00003")),
      API102("Error occured", IDMAppsAPI.setIDMErrorMessage("00009")),
      API104("Invalid authorization header", IDMAppsAPI.setIDMErrorMessage("00024")),
      API105("IP not allowed for API Invocation", IDMAppsAPI.setIDMErrorMessage("00023")),
      API106("APIKEY is invalid. APIKEY should be renewed", IDMAppsAPI.setIDMErrorMessage("00022")),
      API107("Unsupported API", IDMAppsAPI.setIDMErrorMessage("00021")),
      U101("User not found", IDMAppsAPI.setIDMErrorMessage("00013")),
      U102("Email address not found", IDMAppsAPI.setIDMErrorMessage("00014")),
      U103("User not enabled ", IDMAppsAPI.setIDMErrorMessage("00016")),
      O102("No such domain", IDMAppsAPI.setIDMErrorMessage("00006")),
      O103("Org Domain is not yet verified", IDMAppsAPI.setIDMErrorMessage("00020")),
      AUTH001("Invalid User Name or Password", IDMAppsAPI.setIDMErrorMessage("00002"));

      private final String idmMessage;
      private final String zohoMessage;

      private ErrorCode(String zohoMessage, String adsMessage) {
         this.zohoMessage = zohoMessage;
         this.idmMessage = adsMessage;
      }

      public String getZohoMessage() {
         return this.zohoMessage;
      }

      public String getIDMMessage() {
         return this.idmMessage;
      }
   }
}
