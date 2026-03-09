package com.manageengine.idmf.fw.mfa.backupcode;

import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.idmf.fw.api.json.IDMResources;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class BackupVerificationCodeAPI {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   private static BackupVerificationCodeAPI instance = null;

   public static synchronized BackupVerificationCodeAPI getInstance() {
      if (instance == null) {
         instance = new BackupVerificationCodeAPI();
      }

      return instance;
   }

   public JSONObject getBackupVerificationCode(JSONObject request) {
      try {
         Long loginId = UserHandler.getLoginId();
         if (BackupVerificationCodeHandler.isBackupVerificationCodeEnabled(loginId)) {
            new JSONObject();
            JSONObject backupCodeDetails;
            if (!request.optBoolean("generateNew") && BackupVerificationCodeHandler.isBackupVerificationCodeEnrolled(loginId, loginId, true)) {
               backupCodeDetails = BackupVerificationCodeHandler.getBackupVerificationCodeDetails(loginId);
            } else {
               backupCodeDetails = BackupVerificationCodeHandler.generateBackupVerificationCodeDetails(request, loginId);
            }

            backupCodeDetails.put("IS_MAIL_CONFIGURED", BackupVerificationCodeHandler.isMailSettingsConfigured());
            JSONObject responseObj = new JSONObject();
            responseObj.put("type", IDMResources.ResourceType.MFA_BACKUP_VERIFICATION_CODE.getResType());
            responseObj.put("attributes", backupCodeDetails);
            responseObj.put("id", "current");
            return JSONAPIUtil.getResourceObject(responseObj);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getBackupVerificationCode :", (Throwable)var5);
      }

      return null;
   }

   public String exportBackupVerificationCode(HttpServletRequest request, HttpServletResponse response) {
      try {
         Long loginId = UserHandler.getLoginId();
         if (BackupVerificationCodeHandler.isBackupVerificationCodeEnabled(loginId)) {
            BackupVerificationCodeHandler.exportBackupVerificationCode(request, response, loginId);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in exportBackupVerificationCode:", (Throwable)var4);
      }

      return null;
   }

   public JSONObject emailBackupVerificationCode(JSONObject requestObj) throws Exception {
      JSONObject result = new JSONObject();
      JSONArray errorsArray = new JSONArray();

      try {
         Long loginId = UserHandler.getLoginId();
         if (BackupVerificationCodeHandler.isBackupVerificationCodeEnabled(loginId)) {
            result = BackupVerificationCodeHandler.emailBackupVerificationCode(loginId, requestObj);
            if (result.has("ERROR_MESSAGE")) {
               errorsArray.put(JSONAPIUtil.getBaseErrorObject(result.getString("ERROR_MESSAGE")));
               result.put("errors", errorsArray);
            }
         }
      } catch (Exception var5) {
         errorsArray.put(JSONAPIUtil.getBaseErrorObject("idm.mfa.backup.unable_to_send_mail"));
         result.put("errors", errorsArray);
         logger.log(Level.SEVERE, "Exception in emailBackupVerificationCode :", (Throwable)var5);
      }

      return result;
   }

   public String printBackupVerificationCode(HttpServletRequest request, HttpServletResponse response) {
      try {
         Long loginId = UserHandler.getLoginId();
         if (BackupVerificationCodeHandler.isBackupVerificationCodeEnabled(loginId)) {
            BackupVerificationCodeHandler.printBackupVerificationCode(request, response, loginId);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in printBackupVerificationCode:", (Throwable)var4);
      }

      return null;
   }
}
