package com.manageengine.idmf.fw.iamapps.server.passwordSync.onpremise.mssql;

import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class MsSQLDBException extends Exception {
   private String message;
   private static Logger logger = Logger.getLogger("IDMFLogger");

   public MsSQLDBException(JSONObject status, int errorCode) {
      try {
         setErrorStatus(status, errorCode);
         this.message = (String)status.get("eSTATUS");
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var4);
      }
   }

   public static void setErrorStatus(JSONObject status, int errorCode) {
      try {
         if (!status.has("eSTATUS")) {
            switch (errorCode) {
               case 0:
                  status.put("eSTATUS", "idm.nonad.pwdsync.mssql.error.host_port");
                  break;
               case 229:
                  status.put("eSTATUS", "idm.nonad.pwdsync.mssql.underprivileged_admin");
                  break;
               case 15080:
                  status.put("eSTATUS", "idm.nonad.pwdsync.mssql.password_operation_failed");
                  break;
               case 15114:
                  status.put("eSTATUS", "idm.nonad.pwdsync.mssql.password_complexity_mismatch");
                  break;
               case 15115:
                  status.put("eSTATUS", "idm.nonad.pwdsync.mssql.password_complexity_mismatch");
                  break;
               case 15116:
                  status.put("eSTATUS", "idm.nonad.pwdsync.mssql.password_complexity_mismatch");
                  break;
               case 15117:
                  status.put("eSTATUS", "idm.nonad.pwdsync.mssql.password_complexity_mismatch");
                  break;
               case 15118:
                  status.put("eSTATUS", "idm.nonad.pwdsync.mssql.password_complexity_mismatch");
                  break;
               case 15119:
                  status.put("eSTATUS", "idm.nonad.pwdsync.mssql.password_complexity_mismatch");
                  break;
               case 15151:
                  status.put("eSTATUS", "idm.nonad.pwdsync.mssql.underprivileged_admin");
                  break;
               case 18452:
                  status.put("eSTATUS", "idm.nonad.pwdsync.mssql.invalid_win_login");
                  break;
               case 18456:
                  status.put("eSTATUS", "idm.nonad.pwdsync.invalid_credential");
                  break;
               case 18470:
                  status.put("eSTATUS", "ads.common.error.account_disabled");
                  break;
               case 18486:
                  status.put("eSTATUS", "ads.common.error.account_locked");
                  break;
               case 18487:
                  status.put("eSTATUS", "ads.common.error.password_expired");
                  break;
               case 18488:
                  status.put("eSTATUS", "ads.common.error.change_password_next_logon");
                  break;
               default:
                  status.put("eSTATUS", "idm.nonad.pwdsync.internal_error");
            }
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception :: ", (Throwable)var3);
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
