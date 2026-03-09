package com.manageengine.adssp.server.mfa.authenticators;

import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.mfa.RADIUSConfigHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.mfa.audit.MFAAudit;
import com.manageengine.adssp.server.mfa.util.RADIUSUtil;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentToken;
import java.util.HashMap;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class AzureNPSMFAuthenticator implements MultiFactAuthenticatorInterface {
   private static Logger logger = Logger.getLogger(AzureNPSMFAuthenticator.class.getName());
   private static HashMap<String, String> authBasedErrHandling = new HashMap() {
      {
         this.put("adssp.login.radius.error.authentication_failed_no_respone", "adssp.login.azure_nps_mfa.error.authentication_failed_no_respone");
         this.put("adssp.login.radius.error.unknown_host", "adssp.login.azure_nps_mfa.error.unknown_host");
         this.put("adssp.login.radius.error.authentication_failed", "adssp.login.azure_nps_mfa.error.authentication_failed");
         this.put("adssp.login.radius.error.access_reject", "adssp.login.azure_nps_mfa.error.access_reject");
         this.put("adssp.admin.tfa.radius_server_invalid", "adssp.login.azure_nps_mfa.error.nps_server_invalid");
         this.put("adssp.admin.configuration.mfa.radius.error.unknown_host", "adssp.admin.configuration.mfa.azure_nps_mfa.error.unknown_host");
         this.put("adssp.admin.configuration.mfa.radius.error.no_response", "adssp.admin.configuration.mfa.azure_nps_mfa.error.no_response");
      }
   };

   public void load(HttpSession session, Long policyId, String domainName, String loginName, JSONObject responseObject) throws Exception {
      try {
         String azureNpsUserName = "";
         JSONObject radiusServerProps = RADIUSConfigHandler.getServerProps(policyId, MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID);
         azureNpsUserName = RADIUSConfigHandler.getRadiusUserName(azureNpsUserName, radiusServerProps, domainName, loginName, responseObject);
         JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
         mfaProps.put("azureNpsUserName", azureNpsUserName);
         responseObject.put("RADIUS_USER_NAME", azureNpsUserName);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "AzureNPSMFAuthenticator :: load :: Exception - ", (Throwable)var9);
      }
   }

   public void validate(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      String state = null;
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");

      String status;
      String message;
      try {
         String userName = mfaProps.optString("azureNpsUserName");
         String radiusPassword = "dummy_pwd";
         state = mfaProps.optString("AZURE_NPS_MFA_STATE", null);
         if (state != null) {
            radiusPassword = requestObject.optString("radiusChallenge");
         }

         if (radiusPassword == null || "".equals(radiusPassword.trim())) {
            throw new Exception("adssp.common.error.empty_input_field");
         }

         JSONObject serverProps = RADIUSConfigHandler.getServerProps(policyId, MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID);
         JSONObject radiusResponse = RADIUSUtil.sendRequest(userName, radiusPassword, state, serverProps, false);
         status = radiusResponse.optString("STATUS", null);
         message = radiusResponse.optString("MESSAGE", null);
         logger.log(Level.FINE, "validate radiusResponse : " + radiusResponse.toString());
         if ("radius_challenge".equalsIgnoreCase(status)) {
            responseObject.put("IS_CHALLENGE", true);
            responseObject.put("RADIUS_REPLY_MESSAGE", radiusResponse.getString("RADIUS_REPLY_MESSAGE"));
            mfaProps.put("AZURE_NPS_MFA_PROMPT_TEXT", radiusResponse.getString("RADIUS_REPLY_MESSAGE"));
            if (radiusResponse.has("RADIUS_STATE")) {
               mfaProps.put("AZURE_NPS_MFA_STATE", radiusResponse.getString("RADIUS_STATE"));
            }
         }
      } catch (Exception var13) {
         status = "error";
         message = authBasedErrHandling.get(var13.getMessage()) != null ? authBasedErrHandling.get(var13.getMessage()) : var13.getMessage();
         var13.printStackTrace();
      }

      if (!"radius_challenge".equalsIgnoreCase(status) && state != null && !"adssp.common.error.empty_input_field".equals(message)) {
         mfaProps.remove("AZURE_NPS_MFA_STATE");
      }

      responseObject.put("STATUS", status);
      responseObject.put("MESSAGE", message);
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      return "TRUE";
   }

   @Override
   public void doEnrollmentAction(JSONObject requestObject, JSONObject responseObject) throws Exception {
   }

   @Override
   public void disEnroll(String domainName, String[] users, boolean isIN, Long loginId, Long enrollmentTypeID, JSONObject disEnrollData) throws Exception {
   }

   @Override
   public void doAuthenticate(JSONObject requestObject, JSONObject responseObject) throws Exception {
      HttpSession session = (HttpSession)requestObject.opt("SESSION");
      EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      Long captchaBitValueForAzure = MFAUtil.getDefaultCaptchaBitValues().getLong("AZURE_NPS_MFA_AUTHENTICATOR");
      if (mfaProps.has("azureNpsUserName")
         && requestObject.has("isAuthComponent")
         && (!mfaProps.has("AZURE_NPS_MFA_STATE") || mfaProps.has("AZURE_NPS_MFA_STATE") && requestObject.has("radiusChallenge"))) {
         if ((mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForAzure) != 0L || SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
            JSONObject result = new JSONObject();
            this.validate(enrollmentToken.getPolicyId(), requestObject, result);
            if (result.optString("STATUS", null).equalsIgnoreCase("SUCCESS")) {
               MFAAudit.addMFAAccessAuthenticatorAudit(
                  MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID, "adssp.domain.enrollment.azure_nps_mfa.heading", 1, "adssp.common.text.success"
               );
               MFAUtil.enrollBlocking(enrollmentToken.getLoginId(), enrollmentToken.getPolicyId(), true, requestObject);
               responseObject.put("sSTATUS", result.optString("MESSAGE", null));
               throw new ADSSPException("VERIFICATION_SUCCESS");
            }

            if ("error".equals(result.optString("STATUS", null)) && "adssp.common.error.empty_input_field".equals(result.optString("MESSAGE"))) {
               responseObject.put("eSTATUS", result.optString("MESSAGE", null));
            } else {
               if ("adssp.login.azure_nps_mfa.error.access_reject".equals(result.optString("MESSAGE"))) {
                  Boolean isModuleEnabled = session.getAttribute("IS_MODULE_BLOCKING_ENABLED") != null
                     ? (Boolean)session.getAttribute("IS_MODULE_BLOCKING_ENABLED")
                     : true;
                  MFAAudit.addMFAAccessAuthenticatorAudit(
                     MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID,
                     "adssp.domain.enrollment.azure_nps_mfa.heading",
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
                        mfaProps.remove("azureNpsUserName");
                        mfaProps.remove("AZURE_NPS_MFA_STATE");
                        mfaProps.remove("AZURE_NPS_MFA_PROMPT_TEXT");
                     }
                  }
               } else if (result.optBoolean("IS_CHALLENGE", false)) {
                  responseObject.put("IS_CHALLENGE", true);
                  responseObject.put("CHALLENGE_PROMPT_TEXT", result.getString("RADIUS_REPLY_MESSAGE"));
               }

               if (!result.optBoolean("IS_CHALLENGE", false)) {
                  responseObject.put("eSTATUS", result.optString("MESSAGE", null));
                  if ("error".equals(result.optString("STATUS", null))
                     && "adssp.login.azure_nps_mfa.error.authentication_failed_no_respone".equals(result.optString("MESSAGE"))) {
                     MFAAudit.addMFAAccessAuthenticatorAudit(
                        MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID,
                        "adssp.domain.enrollment.azure_nps_mfa.heading",
                        3,
                        result.optString("MESSAGE", "adssp.common.text.failure")
                     );
                  }

                  if (result.has("RADIUS_REPLY_MESSAGE")) {
                     responseObject.put("eSTATUS", result.getString("RADIUS_REPLY_MESSAGE"));
                  }

                  if (mfaProps.optBoolean("CHOOSE_VERIFICATION") && !"adssp.login.azure_nps_mfa.error.access_reject".equals(result.optString("MESSAGE"))) {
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
               .getJSONObject(Long.toString(MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID))
               .optString("VERIFICATION_AUTH_COMPONENT", null)
         );
         responseObject.put(
            "ICON_CLASS",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID))
               .optString("AUTHENTICATOR_ICON_CLASS", null)
         );
      }

      if (mfaProps.has("AZURE_NPS_MFA_STATE")) {
         responseObject.put("IS_CHALLENGE", true);
         responseObject.put("CHALLENGE_PROMPT_TEXT", "adssp.login.radius.verification.access_challenge.heading");
      }

      responseObject.put("IS_PASSWORD_VERIFICATION_REQUIRED", false);
      responseObject.put("UI_TEXT_PROPS", getUITextProps(requestObject.optBoolean("IS_MOBILE", false)));
      responseObject.put("RADIUS_USER_NAME", mfaProps.optString("azureNpsUserName", ""));
      responseObject.put("CAPTCHA", (mfaProps.optLong("HIDE_CAPTCHA") & captchaBitValueForAzure) == 0L);
   }

   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      JSONObject uiTextProps = new JSONObject();
      uiTextProps.put("HEADING_SERVER_NAME", "adssp.configuration.mfa.azure_nps_mfa.server_name.heading");
      uiTextProps.put("HEADING_SERVER_PORT", "adssp.configuration.mfa.azure_nps_mfa.server_port.heading");
      uiTextProps.put("HEADING_SERVER_PROTOCOL", "adssp.configuration.mfa.azure_nps_mfa.server_protocol.heading");
      uiTextProps.put("HEADING_SERVER_SECRET", "adssp.configuration.mfa.azure_nps_mfa.server_secret.heading");
      uiTextProps.put("HEADING_USERNAME", "adssp.configuration.mfa.azure_nps_mfa.user_name.heading");
      uiTextProps.put("HEADING_TIMEOUT", "adssp.configuration.mfa.azure_nps_mfa.time_out_heading");
      uiTextProps.put("UI_ID_PREFIX", "AZURE_NPS_MFA");
      uiTextProps.put("BUTTON_SAVE", "adssp.configuration.azure_nps_mfa.button.save");
      uiTextProps.put("ERROR_INVALID_PORT", "adssp.configuration.mfa.azure_nps_mfa.error.invalid_port");
      uiTextProps.put("ERROR_INVALID_SERVER", "adssp.configuration.mfa.azure_nps_mfa.error.invalid_server");
      uiTextProps.put("ERROR_INVALID_PATTERN", "adssp.configuration.mfa.azure_nps_mfa.error.invalid_pattern");
      uiTextProps.put("ERROR_INVALID_PATTERN_TWICE", "adssp_login_tfa_alert_username_twice_in_radius_pattern");
      uiTextProps.put("AUTH_CONFIG_NAME", "adssp.domain.enrollment.azure_nps_mfa.heading");
      responseObject.put("UI_TEXT_PROPS", uiTextProps);
      responseObject.put("RADIUS_PROPS", RADIUSConfigHandler.getConfiguration(authId, policyId));
   }

   @Override
   public void loadListViewData(JSONObject requestObject, JSONObject responseObject) throws Exception {
      try {
         HttpSession session = (HttpSession)requestObject.opt("SESSION");
         EnrollmentToken enrollmentToken = (EnrollmentToken)session.getAttribute("ENROLLMENT_TOKEN");
         String radiusUserName = "";
         responseObject.put(
            "ENROLLED_TIME",
            EnrollmentHandler.getFormattedEnrolledTime(
               enrollmentToken.getLoginId(),
               (Locale)requestObject.get("LOCALE"),
               EnrollmentHandler.getEnrolledTime(enrollmentToken.getLoginId(), MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID)
            )
         );
         JSONObject radiusServerPorps = RADIUSConfigHandler.getServerProps(enrollmentToken.getPolicyId(), MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID);
         radiusUserName = RADIUSConfigHandler.getRadiusUserName(
            radiusUserName, radiusServerPorps, enrollmentToken.getDomainName(), enrollmentToken.getLoginName(), responseObject
         );
         responseObject.put("RADIUS_USER_NAME", radiusUserName);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "AzureNPSMFAuthenticator :: loadListViewData :: Exception - ", (Throwable)var7);
      }
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      boolean var5;
      try {
         Long configId = requestObject.has("CONFIG_ID") ? requestObject.getLong("CONFIG_ID") : null;
         requestObject.put("IS_PASSWORD_VERIFICATION_REQUIRED", false);
         requestObject.put("AUTH_RETRIES", 1);
         requestObject.put("SERVER_SECRET", ClientEncryptionHandler.getPlainText(requestObject.optString("SERVER_SECRET", null)));
         if (configId != null && configId == 0L) {
            configId = null;
         }

         var5 = RADIUSConfigHandler.setServerProps(
            MFAConfigurationHandler.AZURE_NPS_MFA_VERIFICATION_ID, policyId, configId, requestObject, authBasedErrHandling
         );
      } finally {
         MFAConfigurationHandler.assignUnMappedPolicies();
      }

      return var5;
   }

   @Override
   public void removeConfiguration(Long configId, Long authId) throws Exception {
      DBUtil.delete("SSPRadiusConfiguration", "CONFIG_ID", configId, 0);
      MultiFactAuthenticatorInterface.super.removeConfiguration(configId, authId);
   }

   private static JSONObject getUITextProps(Boolean isMobile) {
      JSONObject uiTextProps = new JSONObject();
      uiTextProps.put("AUTH_HEADING", isMobile ? "adssp.mobile.enrollment.azure_nps_mfa.heading" : "adssp.login.azure_nps_mfa.verification.heading");
      uiTextProps.put("PASSWORD_FIELD_DISABLED", "adssp.login.azure_nps_mfa.verification.click_continue");
      uiTextProps.put("PASSWORD_FIELD_DISABLED_TOOLTIP", "adssp.login.azure_nps_mfa.verification.click_continue.help_note");
      uiTextProps.put("CHALLENGE_TOOLTIP", "adssp.login.azure_nps_mfa.verification.challenge.help_note");
      return uiTextProps;
   }
}
