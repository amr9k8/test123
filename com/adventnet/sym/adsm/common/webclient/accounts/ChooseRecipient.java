package com.adventnet.sym.adsm.common.webclient.accounts;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.SecondaryAttributesHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.configuration.APCModuleHandler;
import com.adventnet.sym.adsm.common.server.configuration.IdentityVerifyHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.common.server.util.VpnUtil;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSConstants;
import com.adventnet.sym.adsm.common.webclient.util.HtmlUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONObject;

public class ChooseRecipient implements PSSConstants {
   public static ArrayList choose(HttpServletRequest request, DynaValidatorForm bean) {
      String forward = "ChooseRecipient";
      ArrayList forwardList = (ArrayList)bean.get("FORWARDLIST");

      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         HttpSession session = request.getSession();
         Long captcha = new Long((String)bean.get("HIDE_CAPTCHA_CH"));
         String verifyVia = request.getParameter("VerifyVia");
         if (captcha != 1L && !ValidationUtil.validateCaptcha(request, session)) {
            return forwardList;
         }

         String userName = (String)bean.get("USERNAME");
         String domainName = (String)bean.get("DOMAIN_NAME");
         Long loginId = ADMPUserHandler.getLoginId(userName, domainName);
         bean.set("LOGIN_ID", loginId);
         String sendVia = request.getParameter("SendVia");
         if (verifyVia != null && !verifyVia.equalsIgnoreCase("verCode") && !verifyVia.equalsIgnoreCase("PUSH_NOTIFICATION_AUTH")) {
            if (verifyVia.equals("securityQA")) {
               forwardList.set(0, "SecurityQA");
            } else if (verifyVia.equals("authenticator")) {
               forwardList.set(0, "MobileAuthCode");
            } else if (verifyVia.equals("YK_AUTH")) {
               forwardList.set(0, "YK_AUTH");
            } else if (verifyVia.equals("MS_AUTH")) {
               forwardList.set(0, "MS_AUTH");
            } else if (verifyVia.equals("DuoWeb")) {
               forwardList.set(0, "DuoWeb");
            } else if (verifyVia.equals("RSA")) {
               forwardList.set(0, "RSA");
            } else if (verifyVia.equals("RADIUS")) {
               forwardList.set(0, "RADIUS");
            } else if (verifyVia.equals("FINGER_PRINT_AUTH")) {
               forwardList.set(0, "FINGER_PRINT_AUTH");
            } else if (verifyVia.equals("QR_CODE_AUTH")) {
               forwardList.set(0, "QR_CODE_AUTH");
            } else if (verifyVia.equals("TOTP_AUTH")) {
               forwardList.set(0, "TOTP_AUTH");
            } else if (verifyVia.equals("SAML_IDP_AUTH")) {
               forwardList.set(0, "SAML_IDP_AUTH");
            } else if (verifyVia.equals("ADSecurityQA")) {
               forwardList.set(0, "ADSecurityQA");
            }

            return forwardList;
         }

         if (verifyVia != null && verifyVia.equals("PUSH_NOTIFICATION_AUTH")) {
            boolean isPushSuccess = MobileOneAuth.sendPushNotification(request, bean);
            if (isPushSuccess) {
               forwardList.set(0, "PUSH_NOTIFICATION_AUTH");
            } else {
               request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.status.mobile_one_auth.push_send_failed");
            }

            return forwardList;
         }

         if (sendVia == null && (Boolean)bean.get("ChooseMode")) {
            return forwardList;
         }

         Boolean isEnrolled = (Boolean)bean.get("isEnrolled");
         if (!isServerConfigured(sendVia)) {
            request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.status.unable_send_code");
            return forwardList;
         }

         forwardList = sendVerifyCode(request, bean);
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return forwardList;
   }

   public static Boolean isServerConfigured(String server) {
      try {
         if (server.equals("SMS")) {
            JSONObject smsProp = ServerUtil.getSMSSettings();
            if (smsProp.isNull("SELECTED_PROVIDER")) {
               return false;
            }
         } else {
            Properties mailProp = ADSMPersUtil.getMailServerSettings();
            if (((String)mailProp.get("MAIL_SERVER")).equals("")) {
               return false;
            }
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return true;
   }

   public static boolean fillVerificationRecipient(Hashtable vcParams, DynaValidatorForm bean, HttpServletRequest request) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      Long loginId = (Long)vcParams.get("LOGIN_ID");
      Long policyId = (Long)vcParams.get("POLICY_ID");
      String loginName = (String)vcParams.get("LOGIN_NAME");
      String domainName = (String)vcParams.get("DOMAIN_NAME");
      boolean isFill = true;

      try {
         JSONObject jsonObj = APCModuleHandler.getModuleFlagValues(policyId, "VERIFICATION_CODE");
         Long enSecMail = new Long((String)jsonObj.get("ENABLE_SEC_MAIL"));
         Long enSecMobile = new Long((String)jsonObj.get("ENABLE_SEC_MOBILE"));
         int isDefValEnabled = Integer.parseInt(AdvancedPolicyHandler.getRequiredPCValue(policyId, "SHOW_SELECT_MAIL_MOB", "SSPSecurity"));
         ArrayList attrList = new ArrayList();
         new ArrayList();
         new ArrayList();
         JSONObject jsonMob = new JSONObject();
         JSONObject jsonMail = new JSONObject();
         int mailIndex = 0;
         int mobIndex = 0;
         if (isDefValEnabled == 1) {
            mailIndex = 1;
            mobIndex = 1;
         }

         Criteria c = new Criteria(new Column("PolicyNotifications", "POLICY_ID"), policyId, 0);
         Criteria nC = new Criteria(new Column("PolicyNotifications", "NOTIFICATION_ID"), 4L, 0);
         nC = nC.or(new Criteria(new Column("PolicyNotifications", "NOTIFICATION_ID"), 5L, 0));
         c = c.and(nC);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("PolicyNotifications", c);
         if (!obj.isEmpty()) {
            String showPartially = AdvancedPolicyHandler.getRequiredPCValue(policyId, "SHOW_IDENTITY_PARTIALLY", "SSPSecurity");
            Iterator it = obj.getRows("PolicyNotifications");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Long nId = (Long)row.get("NOTIFICATION_ID");
               Long isEnabled = (Long)row.get("ENABLED");
               if (nId == 4L && isEnabled == 1L) {
                  attrList.add("mail");
               } else if (nId == 5L && isEnabled == 1L) {
                  attrList.add("mobile");
               }
            }

            Properties properties = new Properties();
            if (attrList.contains("mail") && attrList.contains("mobile")) {
               properties = SecondaryAttributesHandler.getNotificationAttributes(loginName, domainName);
            } else if (attrList.contains("mail") || attrList.contains("mobile")) {
               String attributeType = attrList.contains("mail") ? "MAIL" : "MOBILE";
               properties = SecondaryAttributesHandler.getNotificationAttributes(loginName, domainName, attributeType);
            }

            ArrayList adMobList = (ArrayList)properties.get("MOBILE_NUMBERS");
            ArrayList adMailList = (ArrayList)properties.get("MAIL_IDS");
            Iterator itr = obj.getRows("PolicyNotifications");

            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               Long nId = (Long)row.get("NOTIFICATION_ID");
               Long isEnabled = (Long)row.get("ENABLED");
               String[] ele = new String[]{"EMAIL_ADDRESSES", "MOBILE_NUMBERS"};
               Hashtable userHash = UserUtil.getUserPersonal(loginId, ele);
               String mailIds = null;
               String mobileNos = null;
               if (!userHash.isEmpty()) {
                  mailIds = !loginId.equals(0L) ? (String)userHash.get(ele[0]) : "-";
                  mobileNos = !loginId.equals(0L) ? (String)userHash.get(ele[1]) : "-";
               }

               if (nId != 4L || isEnabled != 1L || mailIds == null || enSecMail != 1L && adMailList != null && !adMailList.isEmpty()) {
                  if (nId == 5L
                     && isEnabled == 1L
                     && mobileNos != null
                     && (enSecMobile == 1L || adMobList == null || adMobList.isEmpty())
                     && !mobileNos.equals("-")) {
                     String[] idsArr = mobileNos.split(",");

                     for (int i = 0; i < idsArr.length; i++) {
                        String mobileNo = idsArr[i];
                        JSONObject json = new JSONObject();
                        if (mobileNo != null && !mobileNo.equals("")) {
                           String displayValue = showPartially.equals("1") ? StrUtil.getPartialMobNo(mobileNo) : mobileNo;
                           json.put("SERVER_VALUE", mobileNo);
                           json.put("CLIENT_VALUE", HtmlUtil.htmlEscape(displayValue));
                           jsonMob.put(Integer.toString(mobIndex++), json);
                        }
                     }
                  }
               } else if (!mailIds.equals("-")) {
                  String[] idsArr = mailIds.split(",");

                  for (int ix = 0; ix < idsArr.length; ix++) {
                     String mailId = idsArr[ix];
                     JSONObject json = new JSONObject();
                     if (mailId != null && !mailId.equals("") && StrUtil.isValidEmailID(mailId)) {
                        String displayValue = showPartially.equals("1") ? StrUtil.getPartialMailID(mailId) : mailId;
                        json.put("SERVER_VALUE", mailId);
                        json.put("CLIENT_VALUE", HtmlUtil.htmlEscape(displayValue));
                        jsonMail.put(Integer.toString(mailIndex++), json);
                     }
                  }
               }
            }

            if (adMobList != null) {
               for (int ixx = 0; ixx < adMobList.size(); ixx++) {
                  String mobileNo = (String)adMobList.get(ixx);
                  JSONObject json = new JSONObject();
                  if (mobileNo != null && mobileNo != "") {
                     String displayValue = showPartially.equals("1") ? StrUtil.getPartialMobNo(mobileNo) : mobileNo;
                     json.put("SERVER_VALUE", mobileNo);
                     json.put("CLIENT_VALUE", displayValue);
                  }

                  jsonMob.put(Integer.toString(mobIndex++), json);
               }
            }

            if (adMailList != null) {
               for (int ixx = 0; ixx < adMailList.size(); ixx++) {
                  String mailId = (String)adMailList.get(ixx);
                  JSONObject json = new JSONObject();
                  if (mailId != null && !mailId.equals("") && StrUtil.isValidEmailID(mailId)) {
                     String displayValue = showPartially.equals("1") ? StrUtil.getPartialMailID(mailId) : mailId;
                     json.put("SERVER_VALUE", mailId);
                     json.put("CLIENT_VALUE", displayValue);
                     jsonMail.put(Integer.toString(mailIndex++), json);
                  }
               }
            }
         }

         if (isDefValEnabled == 1) {
            ResourceBundleMgr resourceBundleMgr = ResourceBundleMgr.getInstance();
            AdventNetResourceBundle rbClient = resourceBundleMgr.getBundle(resourceBundleMgr.getClientLocale(request));
            if (jsonMob.length() != 0) {
               JSONObject init = new JSONObject();
               init.put("SERVER_VALUE", "-1");
               init.put("CLIENT_VALUE", rbClient.getString("adssp.reset_unlock.accounts.ver_code.select_mob"));
               jsonMob.put(Integer.toString(0), init);
            }

            if (jsonMail.length() != 0) {
               JSONObject init = new JSONObject();
               init.put("SERVER_VALUE", "-1");
               init.put("CLIENT_VALUE", rbClient.getString("adssp.reset_unlock.accounts.ver_code.select_mail"));
               jsonMail.put(Integer.toString(0), init);
            }
         }

         bean.set("OTHER_EMAIL", jsonMail);
         bean.set("OTHER_MOBILE", jsonMob);
         Long vcEnrollmentType = 0L;
         if (jsonMail.length() > 0) {
            vcEnrollmentType = vcEnrollmentType + 4L;
         }

         if (jsonMob.length() > 0) {
            vcEnrollmentType = vcEnrollmentType + 8L;
         }

         vcParams.put("VC_ENROLLMENT_TYPE", vcEnrollmentType);
         if (jsonMail.length() == 0 && jsonMob.length() == 0) {
            isFill = false;
         }
      } catch (Exception var41) {
         var41.printStackTrace();
      }

      return isFill;
   }

   private static ArrayList sendSecureLink(HttpServletRequest request, DynaValidatorForm bean, ArrayList nIds, Hashtable keyPairValue) {
      ArrayList forwardList = new ArrayList();
      new ArrayList();

      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         forwardList = new ArrayList((ArrayList)bean.get("FORWARDLIST"));
         ArrayList forwardListError = new ArrayList((ArrayList)bean.get("FORWARDLIST"));
         String userName = (String)bean.get("USERNAME");
         String domainName = (String)bean.get("DOMAIN_NAME");
         Long policyId = (Long)bean.get("POLICY_ID");
         forwardList.remove("ChooseVerifyMode");
         forwardList.remove("VerifyCode");
         forwardList.remove("ChooseRecipient");
         bean.set("FORWARDLIST", forwardList);
         String secureLink = SendSecureLink.getSecureLink(request, bean);
         keyPairValue.put("secureLink", secureLink);
         keyPairValue.put("linkExpireTime", (int)SendSecureLink.getSecureLinkExpireTime() + "");
         String linkStatus = PolicyNotifications.sendNotification(domainName, userName, policyId, nIds, keyPairValue);
         JSONObject status = new JSONObject();
         JSONObject statusMsg = new JSONObject();
         JSONObject statusList = new JSONObject();
         request.setAttribute("IS_VPN_ENABLED", VpnUtil.isVpnEnabled());
         if ("adssp.common.text.mail_sent_success".equals(linkStatus)) {
            String statusDisp = rb.getString("adssp.common.text.link_sent_success");
            String showPartially = AdvancedPolicyHandler.getRequiredPCValue(policyId, "SHOW_IDENTITY_PARTIALLY", "SSPSecurity");
            String mailId = (String)keyPairValue.get("emailAddress");
            String displayValue = showPartially.equals("1") ? StrUtil.getPartialMailID(mailId) : mailId;
            statusList.put("DISPLAY_MESSAGE", statusDisp.replace("{0}", displayValue));
            statusList.put("sStatus", "SUCCESS");
            request.setAttribute("status", "SUCCESS");
            forwardList.clear();
            forwardList.add("Result");
            ValidationUtil.resetBean(bean, (String)bean.get("OPERATION"));
         } else {
            forwardList = forwardListError;
            bean.set("FORWARDLIST", forwardListError);
            statusList.put("DISPLAY_MESSAGE", "adssp.reset_unlock.accounts.status.unable_send_code");
            statusList.put("eStatus", "ERROR");
            request.setAttribute("status", "ERROR");
            request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.status.unable_send_code");
         }

         statusMsg.put("STATUS", statusList);
         status.append("STATUS", statusMsg);
         request.setAttribute("STATUS", status);
      } catch (Exception var19) {
         var19.printStackTrace();
      }

      return forwardList;
   }

   public static ArrayList sendVerifyCode(HttpServletRequest request, DynaValidatorForm bean) {
      ArrayList forwardList = (ArrayList)bean.get("FORWARDLIST");

      try {
         Long nType = 4L;
         String address = "";
         String status = "";
         String confirmCode = "";
         Long sendCount = 0L;
         HttpSession session = request.getSession();
         JSONObject jsonMobList = (JSONObject)bean.get("OTHER_MOBILE");
         JSONObject jsonMailList = (JSONObject)bean.get("OTHER_EMAIL");
         Hashtable keyPairValue = new Hashtable();
         String userName = (String)bean.get("USERNAME");
         String domainName = (String)bean.get("DOMAIN_NAME");
         Long policyId = (Long)bean.get("POLICY_ID");
         String sendVia = request.getParameter("SendVia");
         String verifyVia = request.getParameter("VerifyVia");
         if (!Boolean.valueOf(request.getParameter("RESEND_OTP"))) {
            session.setAttribute("SEND_COUNT", 0);
         }

         sendCount = Long.valueOf(session.getAttribute("SEND_COUNT").toString());
         if (sendVia.equals("SMS")) {
            String sendTo = request.getParameter("otherMobile");
            JSONObject json = (JSONObject)jsonMobList.get(sendTo);
            address = (String)json.get("SERVER_VALUE");
            if (address == null) {
               request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.status.unable_send_code");
               return forwardList;
            }

            keyPairValue.put("mobileNumber", address);
            nType = 5L;
         } else {
            String sendTo = request.getParameter("otherMail");
            JSONObject json = (JSONObject)jsonMailList.get(sendTo);
            address = (String)json.get("SERVER_VALUE");
            if (address == null) {
               request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.status.unable_send_code");
               return forwardList;
            }

            keyPairValue.put("emailAddress", address);
         }

         bean.set("SEND_VIA", sendVia);
         bean.set("RECIPIENT_ADDRESS", address);
         ArrayList nIds = new ArrayList();
         nIds.add(nType);
         JSONObject json = APCModuleHandler.getModuleFlagValues(policyId, "VERIFICATION_CODE");
         String mailLink = (String)json.get("MAIL_SECURE_LINK");
         if (!MFAUtil.isSendLimit(sendCount)) {
            request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.status_msg.resend_limit_exceeded");
            forwardList.set(0, "VerifyCode");
            return forwardList;
         }

         if (sendVia.equalsIgnoreCase("MAIL") && mailLink.equals("1")) {
            String agent = request.getHeader("user-agent");
            if (!agent.contains("NAPP")) {
               return sendSecureLink(request, bean, nIds, keyPairValue);
            }

            confirmCode = IdentityVerifyHandler.generateVerificationCode(request, policyId);
            keyPairValue.put("secureLink", confirmCode);
            keyPairValue.put("confirmCode", confirmCode);
         } else {
            confirmCode = IdentityVerifyHandler.generateVerificationCode(request, policyId);
            keyPairValue.put("confirmCode", confirmCode);
         }

         status = PolicyNotifications.sendNotification(domainName, userName, policyId, nIds, keyPairValue);
         if (!status.equalsIgnoreCase("adssp.common.text.smssent") && !status.equalsIgnoreCase("adssp.common.text.mail_sent_success")) {
            request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.status.unable_send_code");
            return forwardList;
         }

         bean.set("VERIFICATION_CODE", confirmCode);
         sendCount = Long.valueOf(session.getAttribute("SEND_COUNT").toString()) + 1L;
         session.setAttribute("SEND_COUNT", sendCount);
         String statusToast = sendVia.equalsIgnoreCase("MAIL") ? "adssp.common.text.mail_sent_success" : "adssp.common.text.sms_sent_success";
         if (Boolean.valueOf(request.getParameter("RESEND_OTP"))) {
            request.setAttribute("StatusMessage_TOAST", statusToast);
         }

         if (verifyVia != null) {
            forwardList.set(0, "VerifyCode");
         } else {
            forwardList.remove("ChooseRecipient");
            forwardList.remove("ChooseVerifyMode");
         }

         bean.set("IS_RECIPIENT_CHOSEN", true);
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      return forwardList;
   }
}
