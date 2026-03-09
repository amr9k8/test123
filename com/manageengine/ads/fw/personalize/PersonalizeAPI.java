package com.manageengine.ads.fw.personalize;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.authentication.mickey.ChangePasswordHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.ServletRequestHandler;
import com.manageengine.ads.fw.onpremise.passwordpolicy.PasswordPolicyHandler;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetHandler;
import com.manageengine.ads.fw.onpremise.resetpassword.PasswordResetAdapter;
import com.manageengine.ads.fw.onpremise.util.FileUtil;
import com.manageengine.ads.fw.util.ADSErrorHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class PersonalizeAPI {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static volatile PersonalizeAPI instance = null;

   private PersonalizeAPI() {
   }

   public static PersonalizeAPI getInstance() {
      if (instance == null) {
         synchronized (PersonalizeAPI.class) {
            if (instance == null) {
               instance = new PersonalizeAPI();
            }
         }
      }

      return instance;
   }

   public String unspecified(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject personalizeSettings = PersonalizeHandler.getPersonalizeSettings(request);
         request.setAttribute("personalizeSettings", personalizeSettings);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return "personalizeSettings";
   }

   public String getPersonalizeSettings(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject personalizeSettings = PersonalizeHandler.getPersonalizeSettings(request);
         personalizeSettings.put("PASSWORD_POLICY", ForcePasswordResetHandler.getPasswordPolicy(request));
         CommonUtil.setResponseText(response, personalizeSettings.toString());
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return null;
   }

   public void personalize(HttpServletRequest request, HttpServletResponse response) {
      try {
         JSONObject uploadedFiles = this.getRequestData(request);
         JSONObject requestParams = uploadedFiles.getJSONObject("requestParams");
         this.personalize(request, response, requestParams, uploadedFiles);
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public String personalize(HttpServletRequest request, HttpServletResponse response, JSONObject requestparams, JSONObject uploadedFiles) throws Exception {
      String errorMsg = null;

      try {
         PersonalizeHandler.updateSettings(request, requestparams, uploadedFiles);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      JSONObject personalizeSettings = PersonalizeHandler.getPersonalizeSettings(request);
      request.setAttribute("personalizeSettings", personalizeSettings);
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      if (errorMsg == null) {
         request.setAttribute("sSTATUS", rb.getString("ads.admin.personalize.message.success"));
      } else {
         request.setAttribute("eSTATUS", rb.getString(errorMsg));
      }

      return "personalizeSettings";
   }

   public void updatePersonalizeSettings(HttpServletRequest request, HttpServletResponse response) {
      try {
         List requestItem = null;
         JSONObject requestParams = null;
         JSONObject uploadedFiles = this.getRequestData(request);
         requestParams = uploadedFiles.getJSONObject("requestParams");
         this.updatePersonalizeSettings(request, response, requestParams, uploadedFiles);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   private JSONObject getRequestData(HttpServletRequest request) {
      JSONObject requestData = new JSONObject();

      try {
         List requestItem = null;
         JSONObject requestParams = ServletRequestHandler.getMultipartRequestParamters(request);
         JSONObject logoPath = requestParams.has("REQUEST_ITEMS")
            ? FileUtil.getFileFromMultipartRequest((List)requestParams.get("REQUEST_ITEMS"), "LOGO_PATH")
            : FileUtil.getFileFromRequest(request, "LOGO_PATH");
         JSONObject favIcon = requestParams.has("REQUEST_ITEMS")
            ? FileUtil.getFileFromMultipartRequest((List)requestParams.get("REQUEST_ITEMS"), "FAVICON_PATH")
            : FileUtil.getFileFromRequest(request, "FAVICON_PATH");
         requestData.put("LOGO_PATH", logoPath);
         requestData.put("FAVICON_PATH", favIcon);
         requestData.put("requestParams", requestParams.getJSONObject("REQUEST_PARAMS"));
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return requestData;
   }

   public String updatePersonalizeSettings(HttpServletRequest request, HttpServletResponse response, JSONObject requestParams, JSONObject uploadedFiles) throws Exception {
      JSONObject personalizeSettings = new JSONObject();
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         PersonalizeHandler.updateSettings(request, requestParams, uploadedFiles);
         personalizeSettings.put("sSTATUS", rb.getString("ads.admin.personalize.message.success"));
      } catch (Exception var8) {
         personalizeSettings.put("eSTATUS", rb.getString("ads.admin.personalize.message.fail_to_save"));
         var8.printStackTrace();
      }

      CommonUtil.setResponseText(response, personalizeSettings.toString());
      return null;
   }

   public String restoreDefaults(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);

      try {
         PersonalizeHandler.updateDefaultSettings(request);
         HttpSession session = request.getSession();
         session.removeAttribute("AAA_SYSTEM_SETTINGS");
         JSONObject personalizeSettings = PersonalizeHandler.getPersonalizeSettings(request);
         request.setAttribute("sSTATUS", rb.getString("ads.admin.personalize.message.success"));
         request.setAttribute("personalizeSettings", personalizeSettings);
      } catch (Exception var6) {
         request.setAttribute("eSTATUS", rb.getString("ads.admin.personalize.message.fail"));
         var6.printStackTrace();
      }

      return "personalizeSettings";
   }

   public void changePassword(HttpServletRequest request, HttpServletResponse response) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject pwdStatus = new JSONObject();
      JSONObject policyCheckStatus = new JSONObject();
      JSONObject userObject = new JSONObject();
      Credential credential = AuthUtil.getUserCredential();
      String loginName = credential.getLoginName();
      userObject.put("LOGIN_NAME", loginName);
      userObject.put("DOMAIN_NAME", credential.getDomainName());
      userObject.put("request", request);

      try {
         String oldPass = request.getParameter("OLD_PASSWORD");
         String newPass = request.getParameter("NEW_PASSWORD");
         if (oldPass != null && !oldPass.equals("") && newPass != null && !newPass.equals("")) {
            if (oldPass.equals(newPass)) {
               throw new Exception("00020000");
            }

            policyCheckStatus = PasswordPolicyHandler.verifyWithPasswordPolicy(loginName, newPass, oldPass);
            if (policyCheckStatus.has("eSTATUS")) {
               throw new Exception("00010000");
            }

            ChangePasswordHandler.changePassword(oldPass, newPass);
            pwdStatus.put("sSTATUS", rb.getString("ads.admin.personalize.message.success"));
            PasswordResetAdapter passwordResetAdapter = (PasswordResetAdapter)ObjectFactory.getInstance().getImpl("PASSWORD_RESET_IMPL_CLASS");
            passwordResetAdapter.postChangePassword(userObject);
         }
      } catch (Exception var12) {
         String message = var12.getMessage();
         if (message.equalsIgnoreCase("Old password specified does not match")) {
            pwdStatus.put("eSTATUS", rb.getString("ads.admin.personalize.message.fail.old.password.doesnt.match"));
         } else if (message.contains("Length of the new password is smaller than expected value")) {
            pwdStatus.put("eSTATUS", rb.getString("ads.admin.personalize.new_password.length.minimum_five_characters"));
         } else if (message.equals("00020000")) {
            pwdStatus.put("eSTATUS", rb.getString(ADSErrorHandler.getErrorObject(message).optString("STATUS_MESSAGE", null)));
         } else if (message.equals("00010000")) {
            pwdStatus.put("eSTATUS", rb.getString(ADSErrorHandler.getErrorObject(message).optString("STATUS_MESSAGE", null)));
         } else if (message.equals("00050000")) {
            pwdStatus.put("eSTATUS", rb.getString(ADSErrorHandler.getErrorObject(message).optString("STATUS_MESSAGE", null)));
         } else {
            pwdStatus.put("eSTATUS", rb.getString("ads.admin.personalize.message.fail"));
         }

         if (policyCheckStatus != null) {
            pwdStatus.put("policyCheckStatus", policyCheckStatus);
            policyCheckStatus = null;
         }

         out.log(Level.INFO, "Exception in PersonalizeAPI  : " + message);
      }

      CommonUtil.setResponseText(response, pwdStatus.toString());
   }
}
