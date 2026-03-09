package com.manageengine.adssp.server.mfa.authenticators.rsa;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.common.util.FileUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.mfa.authenticators.RSAAuthenticator;
import com.manageengine.adssp.server.util.StringUtil;
import com.rsa.authagent.authapi.AuthSession;
import com.rsa.authagent.authapi.AuthSessionFactory;
import com.rsa.authagent.authapi.PinData;
import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class RSASDKConnector implements RSAConnector {
   private static Logger logger = Logger.getLogger(RSASDKConnector.class.getName());
   AuthSessionFactory rsaAuthSessionFactory = null;
   AuthSession rsaAuthSession = null;
   JSONObject rsaAuthSessionObject;
   String rsaUserName;

   public static boolean isRSASDKPresent() {
      try {
         Class.forName("com.rsa.authagent.authapi.AuthSessionFactory");
         return true;
      } catch (Error var1) {
         logger.log(Level.INFO, "RSASDKConnector :: RSASDKConnector :: ClassNotFoundException - Valid RSA SDK jars not present");
         return false;
      } catch (ClassNotFoundException var2) {
         logger.log(Level.INFO, "RSASDKConnector :: isRSASDKPropsLoaded :: ClassNotFoundException - RSA SDK jars not present");
         return false;
      }
   }

   public static String getNameOfSdconf(Long configId) {
      String rsaSdConfPath = RSAAuthenticator.RSA_SDCONF_PATH_PREFIX + configId + ".rec";
      return new File(rsaSdConfPath).exists() ? "sdconf_" + configId + ".rec" : null;
   }

   public RSASDKConnector() {
   }

   @Override
   public void test(JSONObject params) throws Exception {
      if (!isRSASDKPresent()) {
         throw new Exception("adssp.configuration.mfa.authenticators.rsa.sdk.important_note_jar");
      } else {
         String recFileName = params.optString("FILE_NAME");
         boolean isValidfileExtension = FileUtil.validateFileExtension(recFileName, "RSA_SD_CONF_PATH", "rec", 1000L, new String[]{"rec"});
         if ((!isValidfileExtension || StringUtil.isEmpty(recFileName)) && params.optString("configId") != null) {
            String sdConfFile = RSAAuthenticator.RSA_SDCONF_PATH_PREFIX + params.optString("configId") + ".rec";
            if (!new File(sdConfFile).exists()) {
               throw new Exception("adssp.configuration.mfa.authenticators.rsa.sdk.alert_invalid_rsa_rec_file");
            }
         }
      }
   }

   public RSASDKConnector(Long policyId, JSONObject sessionObject, String rsaUserName) throws Exception {
      this.rsaUserName = rsaUserName;
      this.rsaAuthSessionObject = sessionObject;
      Criteria criteria = new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "POLICY_ID"), policyId, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("SSPAuthConfigVsPolicies", "AUTH_ID"), MFAConfigurationHandler.RSA_VERIFICATION_ID, 0));
      Long configuredId = (Long)DBUtil.getColumnValue("SSPAuthConfigVsPolicies", "CONFIG_ID", criteria);
      String rsaPropLoc = RSAAuthenticator.RSA_SDK_PROPS_PATH_PREFIX + configuredId + ".properties";
      if (!this.rsaAuthSessionObject.has("RSA_AUTH_SESSION_OBJECTS")) {
         try {
            if (isRSASDKPresent()) {
               try {
                  this.rsaAuthSessionFactory = !StringUtil.isEmpty(rsaPropLoc) ? AuthSessionFactory.getInstance(rsaPropLoc) : AuthSessionFactory.getInstance();
                  this.rsaAuthSession = this.rsaAuthSessionFactory.createUserSession();
               } catch (Error var8) {
                  logger.log(Level.SEVERE, "RSASDKConnector :: RSASDKConnector :: Error", (Throwable)var8);
                  throw new Exception("adssp.mfa.domain_user.rsa.error_unexpected");
               } catch (Exception var9) {
                  logger.log(Level.SEVERE, "RSASDKConnector :: RSASDKConnector :: Exception", (Throwable)var9);
                  throw new Exception("adssp.mfa.domain_user.rsa.error_unexpected");
               }

               JSONObject rsaAuthSessionObjs = new JSONObject();
               rsaAuthSessionObjs.put("RSA_API", this.rsaAuthSessionFactory);
               rsaAuthSessionObjs.put("RSA_API_SESSION", this.rsaAuthSession);
               rsaAuthSessionObjs.put("INTEG_TYPE", 1);
               this.rsaAuthSessionObject.put("RSA_AUTH_SESSION_OBJECTS", rsaAuthSessionObjs);
            }
         } catch (Exception var10) {
            logger.log(Level.SEVERE, "RSASDKConnector :: RSASDKConnector :: Exception", (Throwable)var10);
            throw var10;
         }
      } else {
         this.rsaAuthSessionFactory = (AuthSessionFactory)this.rsaAuthSessionObject.getJSONObject("RSA_AUTH_SESSION_OBJECTS").get("RSA_API");
         this.rsaAuthSession = (AuthSession)this.rsaAuthSessionObject.getJSONObject("RSA_AUTH_SESSION_OBJECTS").get("RSA_API_SESSION");
      }
   }

   @Override
   public RSAConnector.RSAAuthnStatus setPin(String pin) throws Exception {
      try {
         int status = this.rsaAuthSession.pin(pin);
         if (status == 6) {
            return RSAConnector.RSAAuthnStatus.PIN_ACCEPTED;
         } else if (status == 7) {
            return RSAConnector.RSAAuthnStatus.PIN_REJECTED;
         } else {
            logger.log(Level.SEVERE, "RSASDKConnector :: setPin :: Exception", "Got invalid response to set pin from RSA SecurId server");
            throw new Exception();
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "RSASDKConnector :: setPin :: Exception", (Throwable)var4);
         throw var4;
      }
   }

   @Override
   public RSAConnector.RSAAuthnStatus verifyPasscode(String passCode) throws Exception {
      try {
         int status = this.rsaAuthSession.check(this.rsaUserName, passCode);
         switch (status) {
            case 0:
               return RSAConnector.RSAAuthnStatus.ACCESS_OK;
            case 1:
               return RSAConnector.RSAAuthnStatus.ACCESS_DENIED;
            case 2:
               return RSAConnector.RSAAuthnStatus.NEXT_CODE_REQUIRED;
            case 3:
            case 4:
            default:
               logger.log(Level.SEVERE, "RSASDKConnector :: verifyPasscode :: Exception", "Got invalid response to verify passcode from RSA SecurId server");
               throw new Exception();
            case 5:
               return RSAConnector.RSAAuthnStatus.NEW_PIN_REQUIRED;
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "RSASDKConnector :: verifyPasscode :: Exception", (Throwable)var4);
         throw var4;
      }
   }

   @Override
   public RSAConnector.RSAAuthnStatus verifyNextPasscode(String nextCode) throws Exception {
      try {
         int status = this.rsaAuthSession.next(nextCode);
         if (status == 4) {
            return RSAConnector.RSAAuthnStatus.NEXT_CODE_BAD;
         } else if (status == 0) {
            return RSAConnector.RSAAuthnStatus.ACCESS_OK;
         } else {
            logger.log(Level.SEVERE, "RSASDKConnector :: verifyPasscode :: Exception", "Got invalid response to verify passcode from RSA SecurId server");
            throw new Exception();
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "RSASDKConnector :: verifyNextPasscode :: Exception", (Throwable)var4);
         throw var4;
      }
   }

   @Override
   public void clearAuthnSession() {
      try {
         this.rsaAuthSessionObject.remove("RSA_AUTH_SESSION_OBJECTS");
         if (this.rsaAuthSession != null) {
            this.rsaAuthSession.close();
         }

         if (this.rsaAuthSessionFactory != null) {
            this.rsaAuthSessionFactory.shutdown();
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "RSASDKConnector :: clearAuthnSession :: Exception", (Throwable)var2);
         var2.printStackTrace();
      }
   }

   @Override
   public void handlePinChange(JSONObject rsaStatus) throws Exception {
      PinData pinData = this.rsaAuthSession.getPinData();
      JSONObject statusMessage = new JSONObject();
      int pinGenerationType = pinData.getUserSelectable();
      if (pinGenerationType == 0) {
         int status = this.rsaAuthSession.pin(pinData.getSystemPin());
         this.clearAuthnSession();
         RSAConnector.RSAAuthnStatus index = status == 6 ? RSAConnector.RSAAuthnStatus.PIN_ACCEPTED : RSAConnector.RSAAuthnStatus.PIN_REJECTED;
         rsaStatus.put("STATUS", index);
         if (status == 6) {
            JSONObject rsaPinData = new JSONObject();
            rsaPinData.put("SYSTEM_PIN", pinData.getSystemPin());
            rsaStatus.put("PASS_CODE_POLICY", rsaPinData);
         } else {
            statusMessage.put("statusMessage", "adssp.login.tfa.rsa_system_pin_not_accepted");
            statusMessage.put("status", "error");
            rsaStatus.put("statusObject", statusMessage);
         }
      } else if (pinGenerationType == 1 || pinGenerationType == 2) {
         JSONObject rsaPinData = new JSONObject();
         rsaPinData.put("MIN_LEN", pinData.getMinPinLength());
         rsaPinData.put("MAX_LEN", pinData.getMaxPinLength());
         rsaPinData.put("IS_ALPHA_NUMERIC", pinData.isAlphanumeric());
         if (pinGenerationType == 2) {
            rsaPinData.put("SYSTEM_PIN", pinData.getSystemPin());
         }

         rsaStatus.put("PASS_CODE_POLICY", rsaPinData);
         rsaStatus.put("STATUS", RSAConnector.RSAAuthnStatus.NEW_PIN_REQUIRED);
         statusMessage.put("statusMessage", "adssp.login.tfa.rsa_new_pin_required");
         statusMessage.put("status", "success");
         rsaStatus.put("statusObject", statusMessage);
      }
   }
}
