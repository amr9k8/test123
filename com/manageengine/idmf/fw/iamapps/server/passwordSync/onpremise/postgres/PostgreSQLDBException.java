package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.postgres;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class PostgreSQLDBException extends Exception {
   private String message;
   private static Logger logger = Logger.getLogger("IDMFLogger");

   public PostgreSQLDBException(JSONObject status, String errorState, String errorMessage) {
      try {
         setErrorStatus(status, errorState, errorMessage);
         this.message = (String)status.get("eSTATUS");
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var5);
      }
   }

   public static void setErrorStatus(JSONObject status, String errorState, String errorMessage) {
      try {
         if (!status.has("eSTATUS")) {
            switch (errorState) {
               case "08004":
                  status.put("eSTATUS", "idm.nonad.pwdsync.postgres.error.host_port");
                  break;
               case "08001":
                  status.put("eSTATUS", "idm.nonad.pwdsync.postgres.error.host_port");
                  break;
               case "28P01":
                  status.put("eSTATUS", "idm.nonad.pwdsync.invalid_credential");
                  break;
               case "28000":
                  if (errorMessage.contains("FATAL: no pg_hba.conf entry")) {
                     status.put("eSTATUS", "ads.common.error.remote_file");
                  } else if (errorMessage.contains("FATAL: role") && errorMessage.contains("does not exist")) {
                     status.put("eSTATUS", "idm.nonad.pwdsync.user_not_found");
                  } else if (errorMessage.contains("FATAL: role") && errorMessage.contains("is not permitted to log in")) {
                     status.put("eSTATUS", "idm.nonad.pwdsync.postgres.account_disabled");
                  } else if (errorMessage.contains("is not permitted to log in")) {
                     status.put("eSTATUS", "ads.common.error.account_locked");
                  } else {
                     status.put("eSTATUS", "idm.nonad.pwdsync.internal_error");
                  }
                  break;
               case "3D000":
                  status.put("eSTATUS", "idm.nonad.pwdsync.postgres.invalid_database");
                  break;
               case "XX000":
                  status.put("eSTATUS", "ads.common.error.conf_file");
                  break;
               case "42704":
                  status.put("eSTATUS", "idm.nonad.pwdsync.postgres.user_not_found");
                  break;
               case "42501":
                  status.put("eSTATUS", "idm.nonad.pwdsync.postgres.underprivileged_admin");
                  break;
               case "53300":
                  status.put("eSTATUS", "ads.common.error.max_error_connection");
                  break;
               default:
                  status.put("eSTATUS", "idm.nonad.pwdsync.internal_error");
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var5);
      }
   }

   @Override
   public String getMessage() {
      return this.message;
   }

   @Override
   public String toString() {
      return this.message;
   }
}
