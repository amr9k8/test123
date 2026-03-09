package com.manageengine.adssp.server.mfa.authenticators.userenumeration;

import com.manageengine.adssp.server.api.ADSSPAPIUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.mfa.MFAController;
import com.manageengine.adssp.server.mfa.authenticators.MultiFactAuthenticatorInterface;
import com.manageengine.adssp.server.selfservice.SelfServiceUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.text.MessageFormat;
import java.util.Locale;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;
import sun.misc.BASE64Encoder;

public class VCMailAuthenticator implements MultiFactAuthenticatorInterface {
   @Override
   public void getConfiguration(Long authId, Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
   }

   @Override
   public boolean setConfiguration(Long policyId, JSONObject requestObject, JSONObject responseObject) throws Exception {
      return false;
   }

   @Override
   public void removeConfiguration(Long policyId, Long authId) throws Exception {
      throw new Exception("INVALID_AUTH_ID");
   }

   @Override
   public String isEnrolled(Long authId, Long loginId, Long policyId, String loginName, String domainName, JSONObject requestObject) {
      return null;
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
      JSONObject mfaProps = (JSONObject)session.getAttribute("MFA_PROPS");
      String operation = mfaProps.optString("OPERATION", null);
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle((Locale)requestObject.get("LOCALE"));
      if (!requestObject.has("SELECTED_INDEX")) {
         this.getMailAddresses(mfaProps, responseObject, requestObject);
         responseObject.put(
            "LOAD",
            MFAConfigurationHandler.getAuthenticatorDetails()
               .getJSONObject(Long.toString(MFAConfigurationHandler.MAIL_VERIFICATION_ID))
               .optString("VERIFICATION_AUTH_COMPONENT", null)
         );
      } else {
         String prevLoad = (String)session.getAttribute("PERSIST_LOAD");
         boolean skipCaptcha = prevLoad != null && prevLoad.equals("authenticators/choose-authenticator");
         if (skipCaptcha || SelfServiceUtil.validateCaptcha(requestObject, responseObject)) {
            String maskedDisplayname = this.getMaskedMailAddress(mfaProps.optString("WELCOME_NAME"));
            mfaProps.remove("SESSION_EXPIRY_TIME");
            if (!mfaProps.optString("OPERATION").equalsIgnoreCase("twoFactor")) {
               String displayMessage = MessageFormat.format(
                  operation.equalsIgnoreCase("reset")
                     ? rb.getString("adssp.common.text.link_sent_success")
                     : rb.getString("adssp.common.text.link_sent_ua_success"),
                  maskedDisplayname
               );
               MFAController.setMFAClientResponse("MFA_STATUS", "SECURE_LINK", displayMessage, requestObject, false);
               throw new ADSSPException("SECURE_LINK");
            }

            String displayMessage = MessageFormat.format(rb.getString("adssp.common.text.login_link_sent_success"), maskedDisplayname);
            if ((requestObject.optBoolean("IS_MOBILE") || requestObject.optBoolean("IS_MOBILE_ACCESS")) && !requestObject.optBoolean("IS_NATIVE_APP")) {
               responseObject.put("SUCCEEDED_ACCOUNTS", ADSSPAPIUtil.getStatusArray(ADSSPAPIUtil.getStatusObject(displayMessage, "", "SUCCESS", "")));
            } else {
               responseObject.put("SHOW_SL_STATUS", true);
               JSONObject result = new JSONObject();
               result.put("STATUS", "SUCCESS");
               result.put("DISPLAY_MESSAGE", displayMessage);
               responseObject.put("SL_STATUS", result);
            }

            responseObject.put("DISPLAY_MESSAGE", displayMessage);
            responseObject.put("LOAD", "selfservice-components/result-page");
            return;
         }

         responseObject.put("eSTATUS", "adssp.reset_unlock.accounts.captcha.enter_img_text");
         if (requestObject.optBoolean("IS_MOBILE")) {
            this.getMailAddresses(mfaProps, responseObject, requestObject);
         }
      }

      responseObject.put("VERIFICATION_CODE_LENGTH", 8);
      responseObject.put("CAPTCHA_CH", true);
      responseObject.put("CAPTCHA_UV", true);
      responseObject.put("ENABLE_RESEND", true);
   }

   @Override
   public void loadListViewData(JSONObject requestObject, JSONObject responseObject) throws Exception {
   }

   public void getMailAddresses(JSONObject mfaProps, JSONObject responseObject, JSONObject requestObject) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(requestObject);
      if (!mfaProps.has("MAIL_ADDRESSES")) {
         JSONArray mailAddresses = new JSONArray();
         mailAddresses.put(new JSONObject().put("CLIENT_VALUE", rb.getString("adssp.reset_unlock.accounts.ver_code.select_mail")).put("SERVER_VALUE", "-1"));
         mailAddresses.put(new JSONObject().put("CLIENT_VALUE", this.getMaskedMailAddress(mfaProps.optString("WELCOME_NAME"))).put("SERVER_VALUE", "0"));
         mfaProps.put("MAIL_ADDRESSES", mailAddresses);
      }

      responseObject.put("MAIL_ADDRESSES", mfaProps.optJSONArray("MAIL_ADDRESSES"));
   }

   private String getMaskedMailAddress(String userName) {
      if (StringUtil.isEmpty(userName)) {
         userName = "adssp";
      }

      BASE64Encoder encoder = new BASE64Encoder();
      userName = encoder.encode(userName.getBytes());
      String mailDomainName = encoder.encode(userName.getBytes());
      String mailId = "";
      String customizedDomain = ADSSPPersUtil.getSyMParameter("USER_ENUMERATION_CUSTOMIZED_DOMAIN");
      return StringUtil.isEmpty(customizedDomain)
         ? userName.toLowerCase().substring(0, 2) + "******@" + mailDomainName.toLowerCase().substring(0, 2) + "***.com"
         : userName.toLowerCase().substring(0, 2) + "******@" + mailDomainName.toLowerCase().substring(0, 2) + "***" + customizedDomain;
   }
}
