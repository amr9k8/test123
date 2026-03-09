package com.adventnet.sym.adsm.common.webclient.accounts;

import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.SecondaryAttributesHandler;
import com.adventnet.sym.adsm.common.server.admin.SelfServiceHandler;
import com.adventnet.sym.adsm.common.server.security.PasswordGenerator;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.webclient.util.ReportClientUtil;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.util.UserUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONArray;
import org.json.JSONObject;

public class ValidationUtil {
   public static ArrayList getForwardPage(String isGina, String operation) {
      String forwardPage = "";
      ArrayList forwardList = new ArrayList();

      try {
         if (operation.equalsIgnoreCase("reset")) {
            forwardPage = "EnterUserRP";
         } else {
            forwardPage = "EnterUserUA";
         }

         if (isGina.equalsIgnoreCase("yes")) {
            forwardPage = forwardPage + "Gina";
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      forwardList.add(forwardPage);
      return forwardList;
   }

   public static Boolean validateCaptcha(HttpServletRequest request, HttpSession session) {
      Boolean isValid = true;

      try {
         String hipId = request.getParameter("DIGEST");
         String hip = (String)session.getAttribute("SIMPLE_CAPCHA_SESSION_KEY");
         request.getSession().removeAttribute("SIMPLE_CAPCHA_SESSION_KEY");
         if (hipId == null || hip == null || !hip.equalsIgnoreCase(hipId)) {
            isValid = false;
            request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.captcha.enter_img_text");
            request.setAttribute("status", "error");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return isValid;
   }

   public static void addAudit(HttpServletRequest request, Long loginId, String action, Integer status, String errorMSG) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long userId = loginId != null ? UserUtil.getUserId(loginId) : null;
         String userName = null;
         String domainName = null;
         HttpSession session = request.getSession();
         if (session.getAttribute("ADMP_SESSION_LOGIN_ID") != null) {
            loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
            userId = SelfServiceHandler.getUserId(loginId);
         } else {
            DynaValidatorForm bean = (DynaValidatorForm)session.getAttribute("LoginBean");
            if (bean != null) {
               userName = (String)bean.get("USERNAME");
               domainName = (String)bean.get("DOMAIN_NAME");
            } else {
               userName = (String)request.getAttribute("loginName");
               domainName = (String)request.getAttribute("domainName");
            }

            if (userName != null && domainName != null) {
               userId = SelfServiceHandler.getUserId(userName, domainName);
            }
         }

         String accessMode = ReportClientUtil.getSSPAccessMode(request);
         String ipAddress = CommonUtil.getIPAddress(request);
         String host = request.getRemoteHost();
         Hashtable tempArray = new Hashtable();
         if (request.getAttribute("UPDATED_ATTRIBUTES") != null) {
            JSONArray updatedAttr = (JSONArray)request.getAttribute("UPDATED_ATTRIBUTES");

            for (int i = 0; i < updatedAttr.length(); i++) {
               JSONObject tempObj = new JSONObject();
               JSONObject jsonObj = updatedAttr.getJSONObject(i);
               tempObj.put("DISP_NAME", rb.getString(jsonObj.optString("DISP_NAME", null)));
               tempObj.put("LDAP_NAME", jsonObj.optString("LDAP_NAME", null));
               tempObj.put("VALUE", jsonObj.optString("VALUE", null));
               tempArray.put(i, tempObj);
            }
         }

         AuditAPI.getInstance().addAuditLog(loginId, userId, action, System.currentTimeMillis(), host, ipAddress, tempArray, status, errorMSG, accessMode);
      } catch (Exception var18) {
         var18.printStackTrace();
      }
   }

   public static void resetBean(DynaValidatorForm bean, String operation) {
      try {
         bean.set("OPERATION", operation);
         bean.set("USERNAME", null);
         bean.set("DOMAIN_NAME", null);
         bean.set("IS_ANSWERS_VERIFIED", false);
         bean.set("SEC_QUE_ANSWERED", new ArrayList());
         bean.set("IS_CODE_VERIFIED", false);
         bean.set("IS_RECIPIENT_CHOSEN", false);
         bean.set("SEND_VIA", null);
         bean.set("RECIPIENT_ADDRESS", null);
         bean.set("ChooseMode", false);
         bean.set("FORWARD", null);
         bean.set("FORWARDLIST", new ArrayList());
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static String sendAutoGenPwd(HttpServletRequest request, DynaValidatorForm bean) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      HttpSession session = request.getSession();
      String status = "error";

      try {
         String userName = (String)bean.get("USERNAME");
         Long policyId = (Long)bean.get("POLICY_ID");
         String domainName = (String)bean.get("DOMAIN_NAME");
         ArrayList attrList = new ArrayList();
         boolean isMailAvail = false;
         boolean isSMSAvail = false;
         boolean isPNAvail = false;
         new JSONObject();
         JSONObject json = PolicyNotifications.getNotificationDetails(policyId, PolicyNotifications.RESET_PASSWORD_MAIL, "ENABLED");
         Long isMailEnabled = (Long)json.get("ENABLED");
         json = PolicyNotifications.getNotificationDetails(policyId, PolicyNotifications.RESET_PASSWORD_SMS, "ENABLED");
         Long isSMSEnabled = (Long)json.get("ENABLED");
         json = PolicyNotifications.getNotificationDetails(policyId, 10L, "ENABLED");
         Long isPNEnabled = (Long)json.get("ENABLED");
         Properties mailMobProp = SecondaryAttributesHandler.getNotificationAttributes(userName, domainName);
         if (isMailEnabled.equals(1L)) {
            ArrayList otherMail = (ArrayList)mailMobProp.get("MAIL_IDS");
            if (otherMail != null && otherMail.size() > 0) {
               isMailAvail = true;
            }
         }

         if (isSMSEnabled.equals(1L)) {
            ArrayList otherMobile = (ArrayList)mailMobProp.get("MOBILE_NUMBERS");
            if (otherMobile != null && otherMobile.size() > 0) {
               isSMSAvail = true;
            }
         }

         if (isPNEnabled.equals(1L)) {
            isPNAvail = true;
         }

         if (attrList.size() != 0) {
            Properties p = com.adventnet.sym.adsm.common.server.util.UserUtil.getObjValList(
               userName, DomainHandler.getConfiguredValues(domainName, new Long(1L)), attrList
            );
            if (p.get("mail") != null) {
               isMailAvail = true;
            }

            if (p.get("mobile") != null || p.get("otherMobile") != null) {
               isSMSAvail = true;
            }
         }

         if (isPNAvail || isMailAvail || isSMSAvail || bean.get("SEND_VIA") != null) {
            String password = PasswordGenerator.generatePassword(policyId, userName, domainName);
            request.setAttribute("AD", "enable");
            JSONObject statusMsg = Result.resetPassword(bean, request, password);
            String sendVia = (String)bean.get("SEND_VIA");
            String msg = sendVia != null
               ? "adssp.reset_unlock.accounts.reset_result.reset_pwd_send_to_choosen_address"
               : "adssp.reset_unlock.accounts.reset_result.reset_pwd_send_to_default_address";
            JSONArray msgArray = (JSONArray)statusMsg.get("STATUS");
            JSONObject sMsg = msgArray.getJSONObject(0);
            JSONObject adMsg = (JSONObject)sMsg.get(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"));
            JSONObject notifyStatus = (JSONObject)statusMsg.get("notifyStatus");
            if (adMsg.has("sSTATUS")) {
               adMsg.put("DISPLAY_MESSAGE", msg);
            }

            sMsg.put(rb.getString("adssp.domain_user.link_acc.multiplatform_accounts.active_directory"), adMsg);
            msgArray.put(0, sMsg);
            statusMsg.put("STATUS", msgArray);
            request.setAttribute("STATUS", statusMsg);
            String mailStatus = notifyStatus.has("MAIL") ? (String)notifyStatus.get("MAIL") : "error";
            String SMSStatus = notifyStatus.has("SMS") ? (String)notifyStatus.get("SMS") : "error";
            String pushStatus = notifyStatus.has("PushNotification") ? (String)notifyStatus.get("PushNotification") : "error";
            if (mailStatus.equalsIgnoreCase("adssp.common.text.mail_sent_success")
               || SMSStatus.equalsIgnoreCase("adssp.common.text.smssent")
               || pushStatus.equalsIgnoreCase("success")) {
               status = "success";
            }

            if (((String)request.getAttribute("status")).equalsIgnoreCase("error")) {
               status = "error";
            }
         }
      } catch (Exception var28) {
         var28.printStackTrace();
      }

      return status;
   }
}
