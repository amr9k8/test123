package com.manageengine.adssp.server.mfa.authenticators;

import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.RADIUSConfigHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.util.RADIUSUtil;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.util.HashMap;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class RADIUSAuthenticator implements MultiFactAuthenticatorInterface {
   private static Logger logger = Logger.getLogger(RADIUSAuthenticator.class.getName());

   public void load(HttpSession session, Long policyId, String domainName, String loginName, JSONObject responseObject) throws Exception {
      try {
         String radiusUserName = "";
         JSONObject radiusServerProps = RADIUSConfigHandler.getServerProps(policyId, MFAConfigurationHandler.RADIUS_VERIFICATION_ID);
         radiusUserName = RADIUSConfigHandler.getRadiusUserName(radiusUserName, radiusServerProps, domainName, loginName, responseObject);
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         mfaProps.put("radiusUserName", radiusUserName);
         responseObject.put("RADIUS_USER_NAME", radiusUserName);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "RADIUSAuthenticator :: load :: Exception - ", (Throwable)var9);
      }
   }

   public void validate(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      String state = null;
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      JSONObject serverProps = RADIUSConfigHandler.getServerProps(policyId, MFAConfigurationHandler.RADIUS_VERIFICATION_ID);

      String status;
      String message;
      try {
         String userName = mfaProps.optString("radiusUserName");
         String radiusPassword = ClientEncryptionHandler.getPlainText(requestObject.optString("radiusPassword", null));
         state = mfaProps.optString("radiusState", null);
         if (state != null) {
            radiusPassword = requestObject.optString("radiusChallenge");
         } else if (!(Boolean)serverProps.get("IS_PASSWORD_VERIFICATION_REQUIRED") && radiusPassword == null) {
            radiusPassword = "dummy_pwd";
         }

         if (radiusPassword == null || "".equals(radiusPassword.trim())) {
            throw new Exception("adssp.common.error.empty_input_field");
         }

         JSONObject radiusResponse = RADIUSUtil.sendRequest(userName, radiusPassword, state, serverProps, false);
         status = radiusResponse.optString("STATUS", null);
         message = radiusResponse.optString("MESSAGE", null);
         logger.log(Level.FINE, "validate radiusResponse : " + radiusResponse.toString());
         if ("radius_challenge".equalsIgnoreCase(status)) {
            if (requestObject.optBoolean("IS_NATIVE_APP", false) && !MobileUtil.isThisFeatureSupported(requestObject, 155L, 153L)) {
               ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
               throw new Exception(rb.getString("adssp.login.radius.error.access_challenged"));
            }

            responseObject.put("IS_CHALLENGE", true);
            responseObject.put("RADIUS_REPLY_MESSAGE", radiusResponse.getString("RADIUS_REPLY_MESSAGE"));
            mfaProps.put("radiusChallengePrompt", radiusResponse.getString("RADIUS_REPLY_MESSAGE"));
            if (radiusResponse.has("RADIUS_STATE")) {
               mfaProps.put("radiusState", radiusResponse.getString("RADIUS_STATE"));
            }
         }
      } catch (Exception var14) {
         status = "error";
         message = var14.getMessage();
         if ("adssp.login.radius.error.access_reject".equals(message)) {
            if (mfaProps.has("radiusState")) {
               message = "adssp.login.radius.error.access_challenge_rejected";
            } else {
               message = serverProps.optBoolean("IS_PASSWORD_VERIFICATION_REQUIRED", true)
                  ? "adssp.login.radius.error.invalid_pwd"
                  : "adssp.login.radius.error.auth_failed";
            }
         }

         var14.printStackTrace();
      }

      if (!"radius_challenge".equalsIgnoreCase(status) && state != null && !"adssp.common.error.empty_input_field".equals(message)) {
         mfaProps.remove("radiusState");
      }

      responseObject.put("STATUS", status);
      responseObject.put("MESSAGE", message);
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      return "TRUE";
   }

   @Override
   public void disEnroll(String domainName, String[] users, boolean isIN, Long loginId, Long enrollmentTypeID, JSONObject disEnrollData) throws Exception {
   }

   @Override
   public void doEnrollmentAction(JSONObject requestObject, JSONObject responseObject) throws Exception {
   }

   @Override
   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      Long captchaBitValueForRAD = MFAUtil.getDefaultCaptchaBitValues().getLong("RADIUS_AUTHENTICATOR");
      if (mfaProps.has("radiusUserName")
         && (
            requestObject.has("isAuthComponent") && (!mfaProps.has("radiusState") || mfaProps.has("radiusState") && requestObject.has("radiusChallenge"))
               || requestObject.optBoolean("IS_NATIVE_APP", false)
                  && !MobileUtil.isThisFeatureSupported(requestObject, 155L, 153L)
                  && requestObject.has("radiusPassword")
         )) {
         if ((mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForRAD) != 0L || SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
            JSONObject result = new JSONObject();
            this.validate(enrollmentToken.getPolicyId(), requestObject, result);
            if (result.optString("STATUS", null).equalsIgnoreCase("SUCCESS")) {
               responseObject.put("sSTATUS", result.optString("MESSAGE", null));
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.RADIUS_VERIFICATION_ID, "adssp.login.tfa.radius_heading", 1, "adssp.common.text.success"
               );
               MFAUtil.enrollBlocking(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), true, requestObject);
               throw new ADSSPException("VERIFICATION_SUCCESS");
            }

            if ("error".equals(result.optString("STATUS", null)) && "adssp.common.error.empty_input_field".equals(result.optString("MESSAGE"))) {
               responseObject.put("eSTATUS", result.has("RADIUS_REPLY_MESSAGE") ? result.getString("RADIUS_REPLY_MESSAGE") : result.optString("MESSAGE", null));
            } else if ("error".equals(result.optString("STATUS", null)) && ADSSPPersUtil.getSymParamInBool("RADIUS_AUTHN_AVOID_SESSION_DESTROY_ON_REJECT")) {
               responseObject.put("eSTATUS", result.has("RADIUS_REPLY_MESSAGE") ? result.getString("RADIUS_REPLY_MESSAGE") : result.optString("MESSAGE", null));
               Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
                  ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
                  : true;
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.RADIUS_VERIFICATION_ID,
                  "adssp.login.tfa.radius_heading",
                  isModuleEnabled ? 2 : 6,
                  result.optString("MESSAGE", "adssp.common.text.failure")
               );
               if (isModuleEnabled) {
                  JSONObject prop = MFAUtil.enrollBlocking(
                     enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), result.optString("STATUS", null).equalsIgnoreCase("SUCCESS"), requestObject
                  );
                  if (prop.optString("statusMsg").equals("adssp.security.que.rp.ua.page.account.blocked")) {
                     mfaProps.remove("radiusUserName");
                     mfaProps.remove("radiusState");
                     mfaProps.remove("radiusChallengePrompt");
                  }
               }
            } else {
               if (!"adssp.login.radius.error.access_challenge_rejected".equals(result.optString("MESSAGE"))
                  && !"adssp.login.radius.error.invalid_pwd".equals(result.optString("MESSAGE"))
                  && !"adssp.login.radius.error.auth_failed".equals(result.optString("MESSAGE"))) {
                  if (result.optBoolean("IS_CHALLENGE", false)) {
                     responseObject.put("IS_CHALLENGE", true);
                     responseObject.put("CHALLENGE_PROMPT_TEXT", result.getString("RADIUS_REPLY_MESSAGE"));
                  }
               } else {
                  Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
                     ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
                     : true;
                  MFAAudit.addMFAAccessAuthenticatorAudit(
                     MFAConfigurationHandler.RADIUS_VERIFICATION_ID,
                     "adssp.login.tfa.radius_heading",
                     isModuleEnabled ? 2 : 6,
                     result.optString("MESSAGE", "adssp.common.text.failure")
                  );
                  if (isModuleEnabled) {
                     JSONObject prop = MFAUtil.enrollBlocking(
                        enrollmentToken.getLoginId(),
                        enrollmentToken.getPolicyId(),
                        result.optString("STATUS", null).equalsIgnoreCase("SUCCESS"),
                        requestObject
                     );
                     if (prop.optString("statusMsg").equals("adssp.security.que.rp.ua.page.account.blocked")) {
                        mfaProps.remove("radiusUserName");
                        mfaProps.remove("radiusState");
                        mfaProps.remove("radiusChallengePrompt");
                     }
                  }
               }

               if (!result.optBoolean("IS_CHALLENGE", false)) {
                  responseObject.put("eSTATUS", result.optString("MESSAGE", null));
                  if ("error".equals(result.optString("STATUS", null))
                     && "adssp.login.radius.error.authentication_failed_no_respone".equals(result.optString("MESSAGE"))) {
                     MFAAudit.addMFAAccessAuthenticatorAudit(
                        MFAConfigurationHandler.RADIUS_VERIFICATION_ID,
                        "adssp.login.tfa.radius_heading",
                        3,
                        result.optString("MESSAGE", "adssp.common.text.failure")
                     );
                  }

                  if (result.has("RADIUS_REPLY_MESSAGE")) {
                     responseObject.put("eSTATUS", result.getString("RADIUS_REPLY_MESSAGE"));
                  }

                  if (mfaProps.optBoolean("CHOOSE_VERIFICATION")
                     && !"adssp.login.radius.error.access_challenge_rejected".equals(result.optString("MESSAGE"))
                     && !"adssp.login.radius.error.invalid_pwd".equals(result.optString("MESSAGE"))
                     && !"adssp.login.radius.error.auth_failed".equals(result.optString("MESSAGE"))) {
                     throw new ADSSPException("CHOOSE_VERIFY");
                  }

                  throw new ADSSPException(result.optString("MESSAGE"));
               }
            }
         }
      } else {
         this.load(session, enrollmentToken.getPolicyId(), enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), responseObject);
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.RADIUS_VERIFICATION_ID))
               .optString("VERIFICATION_AUTH_COMPONENT", null)
         );
         responseObject.put(
            "ICON_CLASS",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.RADIUS_VERIFICATION_ID))
               .optString("AUTHENTICATOR_ICON_CLASS", null)
         );
      }

      if (mfaProps.has("radiusState")) {
         responseObject.put("IS_CHALLENGE", true);
         responseObject.put("CHALLENGE_PROMPT_TEXT", mfaProps.optString("radiusChallengePrompt"));
      }

      responseObject.put(
         "IS_PASSWORD_VERIFICATION_REQUIRED",
         RADIUSConfigHandler.getServerProps(enrollmentToken.getPolicyId(), MFAConfigurationHandler.RADIUS_VERIFICATION_ID)
            .optBoolean("IS_PASSWORD_VERIFICATION_REQUIRED", true)
      );
      responseObject.put("UI_TEXT_PROPS", getUITextProps(requestObject.optBoolean("IS_MOBILE", false)));
      responseObject.put("RADIUS_USER_NAME", mfaProps.optString("radiusUserName", ""));
      responseObject.put("CAPTCHA", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForRAD) == 0L);
   }

   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject uiTextProps = new JSONObject();
      uiTextProps.put("HEADING_SERVER_NAME", "adssp.login.tfa.radius_server_name_heading");
      uiTextProps.put("HEADING_SERVER_PORT", "adssp.login.tfa.radius_server_port_heading");
      uiTextProps.put("HEADING_SERVER_PROTOCOL", "adssp.login.tfa.radius_server_protocal_heading");
      uiTextProps.put("HEADING_SERVER_SECRET", "adssp.login.tfa.radius_server_secret_heading");
      uiTextProps.put("HEADING_USERNAME", "adssp.login.tfa.radius_user_name_heading");
      uiTextProps.put("HEADING_TIMEOUT", "adssp.login.tfa.radius_time_out_heading");
      uiTextProps.put("UI_ID_PREFIX", "RAD");
      uiTextProps.put("BUTTON_SAVE", "adssp.common.button.save");
      uiTextProps.put("ERROR_INVALID_PORT", "adssp_login_tfa_alert_invalid_radius_port");
      uiTextProps.put("ERROR_INVALID_SERVER", "adssp_login_tfa_alert_invalid_radius_server");
      uiTextProps.put("ERROR_INVALID_PATTERN", "adssp_login_tfa_alert_no_username_in_radius_pattern");
      uiTextProps.put("ERROR_INVALID_PATTERN_TWICE", "adssp_login_tfa_alert_username_twice_in_radius_pattern");
      uiTextProps.put("AUTH_CONFIG_NAME", "adssp_config_mfa_create_configuration_radius_text");
      responseObject.put("UI_TEXT_PROPS", uiTextProps);
      responseObject.put("RADIUS_PROPS", RADIUSConfigHandler.getConfiguration(authId, policyId));
   }

   @Override
   public void loadListViewData(JSONObject requestObject, JSONObject responseObject) throws Exception {
      try {
         String radiusUserName = "";
         HttpSession session = (HttpSession)requestObject.opt("SESSION");
         EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         responseObject.put(
            "ENROLLED_TIME",
            EnrollmentHandler.getFormattedEnrolledTime(
               enrollmentToken.getLoginId(),
               (Locale)requestObject.get("LOCALE"),
               EnrollmentHandler.getEnrolledTime(enrollmentToken.getLoginId(), MFAConfigurationHandler.RADIUS_VERIFICATION_ID)
            )
         );
         JSONObject radiusServerPorps = RADIUSConfigHandler.getServerProps(enrollmentToken.getPolicyId(), MFAConfigurationHandler.RADIUS_VERIFICATION_ID);
         radiusUserName = RADIUSConfigHandler.getRadiusUserName(
            radiusUserName, radiusServerPorps, enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), responseObject
         );
         responseObject.put("RADIUS_USER_NAME", radiusUserName);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "RADIUSAuthenticator :: loadListViewData :: Exception - ", (Throwable)var7);
      }
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      boolean isRadiusValuesChanged = requestObject.optBoolean("isRadiusValuesChanged");

      boolean var6;
      try {
         if (!isRadiusValuesChanged) {
            return true;
         }

         Long configId = requestObject.has("CONFIG_ID") ? requestObject.getLong("CONFIG_ID") : null;
         requestObject.put("SERVER_SECRET", ClientEncryptionHandler.getPlainText(requestObject.optString("SERVER_SECRET", null)));
         if (configId != null && configId == 0L) {
            configId = null;
         }

         var6 = RADIUSConfigHandler.setServerProps(MFAConfigurationHandler.RADIUS_VERIFICATION_ID, policyId, configId, requestObject, new HashMap<>());
      } finally {
         MFAConfigurationHandler.assignUnMappedPolicies();
      }

      return var6;
   }

   @Override
   public void removeConfiguration(Long configId, Long authId) throws Exception {
      DBUtil.delete("SSPRadiusConfiguration", "CONFIG_ID", configId, 0);
      MultiFactAuthenticatorInterface.super.removeConfiguration(configId, authId);
   }

   private static JSONObject getUITextProps(Boolean isMobile) {
      JSONObject uiTextProps = new JSONObject();
      uiTextProps.put("PASSWORD_FIELD_ENABLED", "adssp.mfa.domain_user.radius.enter_radius_pwd_title");
      uiTextProps.put("PASSWORD_FIELD_DISABLED", "adssp.login.radius_auth.verification.click_continue");
      uiTextProps.put("AUTH_HEADING", isMobile ? "adssp.login.tfa.radius_heading" : "adssp.reset_unlock.accounts.radius.auth_desc");
      return uiTextProps;
   }
}
