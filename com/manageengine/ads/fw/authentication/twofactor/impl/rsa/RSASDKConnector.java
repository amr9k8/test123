package com.manageengine.ads.fw.authentication.twofactor.impl.rsa;

import com.manageengine.ads.fw.common.util.FileUtil;
import com.rsa.authagent.authapi.AuthSession;
import com.rsa.authagent.authapi.AuthSessionFactory;
import com.rsa.authagent.authapi.PinData;
import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class RSASDKConnector implements RSAConnector {
   private static Logger logger = Logger.getLogger("ADSLogger");
   AuthSessionFactory rsaAuthSessionFactory = null;
   AuthSession rsaAuthSession = null;
   JSONObject rsaAuthStatus;
   String rsaUserName;

   public static JSONObject preCheck(JSONObject modeDetails) {
      boolean isRSASDKPresent = false;

      try {
         Class.forName("com.rsa.authagent.authapi.AuthSessionFactory");
         isRSASDKPresent = true;
      } catch (Error var3) {
         logger.log(Level.SEVERE, "RSASDKConnector :: RSASDKConnector :: Exception", (Throwable)var3);
         isRSASDKPresent = false;
      } catch (ClassNotFoundException var4) {
         logger.log(Level.SEVERE, "RSASDKConnector :: isRSASDKPropsLoaded :: Exception", (Throwable)var4);
         isRSASDKPresent = false;
      }

      String recFile = System.getProperty("server.dir") + File.separator + "bin" + File.separator + "sdconf.rec";
      if (new File(recFile).exists()) {
         modeDetails.put("RSA_FILE_LOCATION", new File(recFile));
      }

      modeDetails.put("IS_RSA_API_PRESENT", isRSASDKPresent);
      return modeDetails;
   }

   public RSASDKConnector() {
   }

   @Override
   public void test(JSONObject params) throws Exception {
      if (!preCheck(new JSONObject()).getBoolean("IS_RSA_API_PRESENT")) {
         throw new Exception("ads.admin.logon_settings.tfa.rsa_authenticator.important_note_jar");
      } else {
         String recFileName = null;
         recFileName = params.optString("FILE_NAME");
         boolean isValidfileExtension = FileUtil.validateFileExtension(recFileName, "RSA_SD_CONF_PATH", "rec", 1000L, new String[]{"rec"});
         if (!isValidfileExtension || recFileName == null && "".equalsIgnoreCase(recFileName)) {
            String sdConfFile = System.getProperty("server.dir") + File.separator + "bin" + File.separator + "sdconf.rec";
            if (!new File(sdConfFile).exists()) {
               throw new Exception("ads.admin.logon_settings.tfa_settings.alert_invalid_rsa_rec_file");
            }
         }
      }
   }

   public RSASDKConnector(JSONObject rsaStatus, String rsaUserName) throws Exception {
      this.rsaAuthStatus = rsaStatus;
      this.rsaUserName = rsaUserName;
      JSONObject tfaProviderProps = new JSONObject(this.rsaAuthStatus.toString());
      if (!tfaProviderProps.has("RSA_AUTH_SESSION_OBJECTS")) {
         try {
            if (preCheck(new JSONObject()).getBoolean("IS_RSA_API_PRESENT")) {
               try {
                  this.rsaAuthSessionFactory = AuthSessionFactory.getInstance();
                  this.rsaAuthSession = this.rsaAuthSessionFactory.createUserSession();
               } catch (Error var5) {
                  logger.log(Level.SEVERE, "RSASDKConnector :: RSASDKConnector :: Exception", (Throwable)var5);
                  throw new Exception("ads_login_twofactor_rsa_error_unexpected");
               }

               JSONObject rsaAuthSessionObjs = new JSONObject();
               rsaAuthSessionObjs.put("RSA_API", this.rsaAuthSessionFactory);
               rsaAuthSessionObjs.put("RSA_API_SESSION", this.rsaAuthSession);
               this.rsaAuthStatus.put("RSA_AUTH_SESSION_OBJECTS", rsaAuthSessionObjs);
            }
         } catch (Exception var6) {
            logger.log(Level.SEVERE, "RSASDKConnector :: RSASDKConnector :: Exception", (Throwable)var6);
            throw var6;
         }
      } else {
         this.rsaAuthSessionFactory = (AuthSessionFactory)this.rsaAuthStatus.getJSONObject("RSA_AUTH_SESSION_OBJECTS").get("RSA_API");
         this.rsaAuthSession = (AuthSession)this.rsaAuthStatus.getJSONObject("RSA_AUTH_SESSION_OBJECTS").get("RSA_API_SESSION");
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
            throw new Exception("Got invalid response to set pin from RSA SecurId server");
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
         this.rsaAuthStatus.remove("RSA_AUTH_SESSION_OBJECTS");
         this.rsaAuthStatus.remove("INTEG_TYPE");
         if (this.rsaAuthSession != null) {
            this.rsaAuthSession.close();
         }

         if (this.rsaAuthSessionFactory != null) {
            this.rsaAuthSessionFactory.shutdown();
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "RSASDKConnector :: clearAuthnSession :: Exception", (Throwable)var2);
      }
   }

   @Override
   public void handlePinChange(HttpSession session, JSONObject rsaStatus) throws Exception {
      PinData pinData = this.rsaAuthSession.getPinData();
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
            rsaStatus.put("ERROR_STATUS", true);
            throw new LoginException("ads.login.twofactor.rsa_system_pin_accepted");
         } else {
            rsaStatus.put("ERROR_STATUS", false);
            throw new LoginException("ads.login.twofactor.rsa_system_pin_not_accepted");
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
         rsaStatus.put("ERROR_STATUS", true);
         session.setAttribute("TFA_RSA_AUTHENTICATOR", rsaStatus);
         throw new LoginException("ads_login_twofactor_rsa_new_pin_required");
      }
   }

   static {
      String rsaProperties = System.getProperty("server.dir") + File.separator + "bin" + File.separator + "rsa_api.properties";
      if (!new File(rsaProperties).exists()) {
         System.setProperty("RSA_LOG_LEVEL", "OFF");
      }
   }
}
