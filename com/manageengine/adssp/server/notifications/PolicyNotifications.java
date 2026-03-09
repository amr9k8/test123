package com.manageengine.adssp.server.notifications;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.AdminHandler;
import com.adventnet.sym.adsm.common.server.admin.SecondaryAttributesHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mail.SendMailAPI;
import com.adventnet.sym.adsm.common.server.sms.SMSAction;
import com.adventnet.sym.adsm.common.server.sms.SMSErrorHandler;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.FormatUtil;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.ads.fw.logforward.LogForwarderAPI;
import com.manageengine.ads.fw.mobile.pushnotification.PNEnrollmentHandler;
import com.manageengine.ads.fw.mobile.pushnotification.SendPushNotification;
import com.manageengine.adssp.server.admin.ConnectionHandler;
import com.manageengine.adssp.server.admin.SDPCloudHandler;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.configuration.EnrollmentNotifyHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.commons.lang3.StringEscapeUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class PolicyNotifications {
   public static final Long RESET_PASSWORD_MAIL = 1L;
   public static final Long UNLOCK_ACCOUNT_MAIL = 2L;
   public static final Long CHANGE_PASSWORD_MAIL = 3L;
   public static final Long VERIFICATION_CODE_MAIL = 4L;
   public static final Long RP_VERIFICATION_CODE_MOBILE = 5L;
   public static final Long UA_VERIFICATION_CODE_MOBILE = 34L;
   public static final Long RESET_PASSWORD_SMS = 6L;
   public static final Long UNLOCK_ACCOUNT_SMS = 7L;
   public static final Long CHANGE_PASSWORD_SMS = 8L;
   public static final Long ADMIN_NOTIFICATION_ID = 9L;
   public static final Long ADMIN_FAILURE_NOTIFICATION_ID = 32L;
   public static final Long TICKET_GENERATION_ID = 21L;
   public static final Long SDP_CLOUD_TICKET_GENERATION_ID = 33L;
   private static Logger logger = Logger.getLogger(PolicyNotifications.class.getName());

   public static String sendNotification(String domainName, String samAccountName, Long policyId, ArrayList nIds, Hashtable keyPairValue) {
      String returnStr = "failed";

      try {
         ArrayList forceNotificationIds = keyPairValue.containsKey("forceNotificationIds") ? (ArrayList)keyPairValue.get("forceNotificationIds") : null;
         Criteria c = new Criteria(Column.getColumn("PolicyNotifications", "POLICY_ID"), policyId, 0);
         Criteria nC = new Criteria(Column.getColumn("PolicyNotifications", "NOTIFICATION_ID"), nIds.get(0), 0);

         for (int i = 1; i < nIds.size(); i++) {
            nC = nC.or(new Criteria(Column.getColumn("PolicyNotifications", "NOTIFICATION_ID"), nIds.get(i), 0));
         }

         c = c.and(nC);
         DataObject obj = CommonUtil.getPersistence().get("PolicyNotifications", c);
         String accessURL = AdminHandler.getAccessURL();
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("PolicyNotifications");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String nId = row.get("NOTIFICATION_ID").toString();
               Long enabled = forceNotificationIds != null && forceNotificationIds.contains((Long)row.get("NOTIFICATION_ID")) ? 1L : (Long)row.get("ENABLED");
               if (enabled == 1L) {
                  String action = (String)keyPairValue.get("action");
                  Boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
                  if (nId.equals(ADMIN_NOTIFICATION_ID.toString())) {
                     keyPairValue.put("emailAddress", (String)row.get("MAIL_ID"));
                     keyPairValue.remove("password");
                  } else if (nId.equals(ADMIN_FAILURE_NOTIFICATION_ID.toString())) {
                     keyPairValue.put("emailAddress", (String)row.get("MAIL_ID"));
                  }

                  if (!TICKET_GENERATION_ID.toString().equalsIgnoreCase(nId)
                     && !SDP_CLOUD_TICKET_GENERATION_ID.toString().equalsIgnoreCase(nId)
                     && !ADMIN_NOTIFICATION_ID.toString().equalsIgnoreCase(nId)
                     && !ADMIN_FAILURE_NOTIFICATION_ID.toString().equalsIgnoreCase(nId)) {
                     keyPairValue.put("accessURL", accessURL);
                  } else {
                     keyPairValue.remove("accessURL");
                  }

                  String subject = (String)row.get("SUBJECT");
                  String mailText = (String)row.get("MAIL_CONTENT");
                  String sendVia = (String)row.get("SEND_VIA");
                  String attPath = (String)row.get("MAIL_ATT_PATH");
                  attPath = StringUtil.isEmpty(attPath)
                     ? ""
                     : new File(System.getProperty("server.home")).getAbsolutePath().replaceFirst("\\\\bin\\\\..", "\\\\webapps\\\\adssp\\\\" + attPath);
                  String priority = (String)row.get("MAIL_PRIORITY");
                  Properties p = null;
                  if (!TICKET_GENERATION_ID.toString().equalsIgnoreCase(nId) && !SDP_CLOUD_TICKET_GENERATION_ID.toString().equalsIgnoreCase(nId)) {
                     p = getPCNotifyProps(samAccountName, domainName, mailText, subject, keyPairValue);
                  } else {
                     keyPairValue.remove("password");
                     JSONObject object = new JSONObject(mailText);
                     JSONObject info = object.getJSONObject("request");
                     parse(info, samAccountName, domainName, mailText, subject, keyPairValue);
                     p = getPCNotifyProps(samAccountName, domainName, mailText, subject, keyPairValue, false);
                     p.setProperty("mailText", object.toString());
                  }

                  subject = (String)p.get("subject");
                  ArrayList contactAtt = (ArrayList)p.get("contactAtt");
                  mailText = p.getProperty("mailText");
                  subject = StringEscapeUtils.unescapeHtml4(subject);
                  if (!sendVia.equalsIgnoreCase("mail")) {
                     mailText = StringEscapeUtils.unescapeHtml4(mailText);
                  }

                  Properties prop = (Properties)contactAtt.get(0);
                  ArrayList primaryMailIds = (ArrayList)prop.getOrDefault("primMailIds", new ArrayList());
                  ArrayList secondaryMailIds = (ArrayList)prop.getOrDefault("secMailIds", new ArrayList());
                  ArrayList primaryMobileNos = (ArrayList)prop.getOrDefault("mobNumber", new ArrayList());
                  ArrayList secondarMobileNos = (ArrayList)prop.getOrDefault("secMobileNos", new ArrayList());
                  prop.put("sendVia", sendVia);
                  prop.put("subject", subject);
                  prop.put("mailText", mailText);
                  prop.put("policyId", policyId);
                  prop.put("domainName", domainName);
                  prop.put("samAccountName", samAccountName);
                  prop.put("nId", nId);
                  prop.put("priority", priority);
                  if (!StringUtil.isEmpty(attPath)) {
                     prop.put("attPath", attPath);
                  }

                  keyPairValue.put("userName", (String)prop.get("name"));
                  String exemptedDeviceId = keyPairValue.containsKey("EXEMPTED_DEVICE") ? (String)keyPairValue.get("EXEMPTED_DEVICE") : null;
                  if (exemptedDeviceId != null) {
                     prop.put("EXEMPTED_DEVICE", exemptedDeviceId);
                  }

                  if (sendVia.equalsIgnoreCase("MAIL")) {
                     if (nId.equals(ADMIN_NOTIFICATION_ID.toString()) || nId.equals(ADMIN_FAILURE_NOTIFICATION_ID.toString())) {
                        prop.put("isAdmin", true);
                        prop.put("adminNotificationId", keyPairValue.getOrDefault("adminNotificationId", 9));
                        sendMailNotification(prop);
                     } else if (nId.equals(TICKET_GENERATION_ID.toString())) {
                        raiseTicket(prop);
                     } else if (SDP_CLOUD_TICKET_GENERATION_ID.toString().equalsIgnoreCase(nId)) {
                        SDPCloudHandler.createSDPCloudRequest(prop);
                     } else if (isVCNotification(nId)) {
                        if (keyPairValue.containsKey("secureLink")) {
                           prop.put("nId", String.valueOf(36L));
                           prop.put("IS_CC_ADDRESS_REQUIRED", false);
                        }

                        returnStr = sendVCMailNotification(prop);
                     } else {
                        Boolean notifySecondary = isLocalUserDomain
                           || ADSSPPersUtil.getSymParamInBool("NOTIFY_SECONDARY")
                              && !keyPairValue.containsKey("confirmCode")
                              && !keyPairValue.containsKey("secureLink");
                        prop.put("notifySecondary", notifySecondary);
                        prop.setProperty("IS_CONTACT_EMPTY", String.valueOf(primaryMailIds.isEmpty() && secondaryMailIds.isEmpty()));
                        prop.remove("mail");
                        returnStr = sendMailNotification(prop);
                     }
                  } else if (sendVia.equalsIgnoreCase("SMS")) {
                     Boolean notifySecondaryMobie = isLocalUserDomain
                        || ADSSPPersUtil.getSymParamInBool("NOTIFY_SECONDARY_MOBILE")
                           && !keyPairValue.containsKey("confirmCode")
                           && !keyPairValue.containsKey("secureLink");
                     prop.put("notifySecondary", notifySecondaryMobie);
                     prop.setProperty("IS_CONTACT_EMPTY", String.valueOf(primaryMobileNos.isEmpty() && secondarMobileNos.isEmpty()));
                     prop.put(
                        "IS_OTP",
                        RP_VERIFICATION_CODE_MOBILE.equals(row.get("NOTIFICATION_ID")) || UA_VERIFICATION_CODE_MOBILE.equals(row.get("NOTIFICATION_ID"))
                     );
                     returnStr = sendSMSNotification(prop);
                  } else if (sendVia.equals("PushNotification")) {
                     returnStr = sendPushNotification(prop);
                  }
               }
            }
         }
      } catch (Exception var31) {
         logger.log(Level.SEVERE, "PolicyNotifications:: Exception while send notification :: " + var31.getMessage(), (Throwable)var31);
         returnStr = var31.getMessage();
      }

      return returnStr;
   }

   private static boolean isVCNotification(String nId) {
      Long nIdLong = Long.parseLong(nId);
      List<Long> notificationIds = Arrays.asList(22L, 26L, 24L, 30L, 28L, 36L, 4L, 34L);
      return notificationIds.contains(nIdLong);
   }

   public static void parse(JSONObject json, String samAccountName, String domainName, String mailText, String subject, Hashtable keyPairValue) throws JSONException {
      Iterator<String> keys = json.keys();

      while (keys.hasNext()) {
         String key = keys.next();
         String val = null;

         try {
            JSONObject value = json.getJSONObject(key);
            parse(value, samAccountName, domainName, mailText, subject, keyPairValue);
         } catch (Exception var10) {
            val = json.optString(key, null);
            val = StrUtil.jsonEscape(getPCNotifyProps(samAccountName, domainName, val, subject, keyPairValue, false).getProperty("mailText"));
         }

         if (val != null) {
            json.put(key, val);
            if (key.equalsIgnoreCase("requester") && val.equalsIgnoreCase("")) {
               json.put(key, samAccountName);
            }
         }
      }
   }

   public static Properties getPCNotifyProps(String samAccountName, String domainName, String mailText, String subject, Hashtable keyPairValue) {
      return getPCNotifyProps(samAccountName, domainName, mailText, subject, keyPairValue, true);
   }

   public static Properties getPCNotifyProps(
      String samAccountName, String domainName, String mailText, String subject, Hashtable keyPairValue, boolean isHTMLEscapeNeeded
   ) {
      Properties retProps = new Properties();

      try {
         ArrayList mailAttributes = SecondaryAttributesHandler.getAttributes(domainName, "MAIL");
         ArrayList mobileAttributes = SecondaryAttributesHandler.getAttributes(domainName, "MOBILE");
         ArrayList attributes = new ArrayList();
         attributes.addAll(mailAttributes);
         attributes.removeAll(mobileAttributes);
         attributes.addAll(mobileAttributes);
         attributes.add("name");
         attributes.add("objectGUID");
         ArrayList mailids = new ArrayList();
         ArrayList mobileNos = new ArrayList();
         Properties props = UserUtil.getObjValList(samAccountName, DomainHandler.getConfiguredValues(domainName, new Long(1L)), attributes);
         String name = samAccountName;
         String guid = null;
         if (CommonUtil.isADDomain(domainName)) {
            ArrayList getName = (ArrayList)props.get("name");
            ArrayList getGuid = (ArrayList)props.get("objectGUID");
            name = (String)getName.get(0);
            guid = (String)getGuid.get(0);
         }

         for (int i = 0; i < mailAttributes.size(); i++) {
            String attributeKey = (String)mailAttributes.get(i);
            ArrayList attributeValue = (ArrayList)props.get(attributeKey);
            if (attributeValue != null) {
               for (int j = 0; j < attributeValue.size(); j++) {
                  String value = (String)attributeValue.get(j);
                  if (StrUtil.isValidEmailID(value) && !mailids.contains(value)) {
                     mailids.add(value);
                  }
               }
            }
         }

         for (int ix = 0; ix < mobileAttributes.size(); ix++) {
            String attributeKey = (String)mobileAttributes.get(ix);
            ArrayList attributeValue = (ArrayList)props.get(attributeKey);
            if (attributeValue != null) {
               for (int jx = 0; jx < attributeValue.size(); jx++) {
                  String value = (String)attributeValue.get(jx);
                  mobileNos.add(value);
               }
            }
         }

         ArrayList conAtt = new ArrayList();
         Properties p = new Properties();
         String email = (String)keyPairValue.get("emailAddress");
         String mobile = (String)keyPairValue.get("mobileNumber");
         p.put("primMailIds", mailids);
         if (email == null && mailids != null && mailids.size() != 0) {
            p.put("mail", mailids);
         } else if (email != null) {
            ArrayList mailList = new ArrayList();
            if (email.contains(",")) {
               String[] mails = email.split(",");

               for (int jx = 0; jx < mails.length; jx++) {
                  mailList.add(mails[jx]);
               }
            } else {
               mailList = new ArrayList<>(Arrays.asList(email));
            }

            p.put("mail", mailList);
         }

         if ((mobile == null || mobile.equalsIgnoreCase("null")) && mobileNos != null && mobileNos.size() != 0) {
            p.put("mobNumber", mobileNos);
         } else if (mobile != null) {
            p.put("mobNumber", new ArrayList<>(Arrays.asList(mobile)));
         }

         p.put("secMailIds", UserUtil.getUserSecondaryMailIds(samAccountName, domainName));
         p.put("secMobileNos", com.manageengine.adssp.server.util.UserUtil.getUserSecondaryMobileNos(samAccountName, domainName));
         p.put("name", name);
         if (CommonUtil.isADDomain(domainName)) {
            p.put("objectGUID", guid);
         }

         conAtt.add(p);
         keyPairValue.put("userName", name);
         retProps.put("contactAtt", conAtt);
         retProps.put("mailText", FormatUtil.getNameFormats(domainName, mailText, guid, "objectGUID", keyPairValue, isHTMLEscapeNeeded));
         retProps.put("subject", FormatUtil.getNameFormats(domainName, subject, guid, "objectGUID", keyPairValue));
      } catch (Exception var22) {
         logger.log(Level.SEVERE, "PolicyNotifications:: Exception while get policy notification props:: " + var22.getMessage(), (Throwable)var22);
      }

      return retProps;
   }

   public static void raiseTicket(Properties prop) {
      try {
         prop.put("actionName", new JSONObject(AdvancedPolicyHandler.policyMailNotify).optString((String)prop.get("nId"), null));
         Hashtable map = new Hashtable();
         map.put("DOMAIN_NAME", prop.get("domainName"));
         map.put("OBJECT_GUID", prop.get("objectGUID"));
         map.put("NAME", prop.get("samAccountName"));
         map.put("MAIL_SENT_TIME", System.currentTimeMillis());
         map.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.mail");
         map.put("ACTION_NAME", prop.get("actionName"));
         map.put("DELIEVERED_TIME", System.currentTimeMillis());
         prop.setProperty("REQUEST_METHOD", "POST");
         Properties resultProp = ConnectionHandler.callSDPAPI(prop);
         if (resultProp.getProperty("MESSAGE").equalsIgnoreCase("failed") && resultProp.getProperty("MESSAGE").equals("")) {
            map.put("STATUS", "adssp.common.text.failed");
         } else {
            String status = resultProp.getProperty("STATUS");
            if (status.equalsIgnoreCase("success")) {
               String result = resultProp.getProperty("MESSAGE");
               JSONObject jsonResult = new JSONObject(result);
               jsonResult = jsonResult.getJSONObject("response_status");
               if (jsonResult.optString("status", null).equalsIgnoreCase("success")) {
                  map.put("STATUS", "adssp.common.text.success");
               } else {
                  map.put("STATUS", jsonResult.optString("message", null));
               }
            } else {
               map.put("STATUS", resultProp.getProperty("MESSAGE"));
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in raiseTicket method :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static JSONObject sendPassword(String domainName, String samAccountName, Long policyId, Hashtable keyPairValue) {
      JSONObject returnObj = new JSONObject();

      try {
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         String smsStatus = sendNotification(domainName, samAccountName, policyId, new ArrayList<>(Arrays.asList(RESET_PASSWORD_SMS)), keyPairValue);
         String mailStatus = sendNotification(domainName, samAccountName, policyId, new ArrayList<>(Arrays.asList(RESET_PASSWORD_MAIL)), keyPairValue);
         String pushStatus = sendNotification(domainName, samAccountName, policyId, new ArrayList<>(Arrays.asList(10L)), keyPairValue);
         returnObj.put("SMS", smsStatus);
         returnObj.put("MAIL", mailStatus);
         returnObj.put("PushNotification", pushStatus);
         keyPairValue.put("actionPhrase", rb.getString("adssp.notification.actio.reset_pwd_admin"));
         keyPairValue.put("action", rb.getString("adssp.common.text.reset_pwd"));
         String adminDateTime = (String)keyPairValue.get("adminDateTime");
         if (adminDateTime != null && !"".equals(adminDateTime)) {
            keyPairValue.put("dateTime", adminDateTime);
         }

         ArrayList colNames = new ArrayList();
         colNames.add("SEND_AUTO_GEN_PWD");
         Hashtable colValues = APCUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
         String sendAutoGenPwd = (String)colValues.get("SEND_AUTO_GEN_PWD");
         if (!sendAutoGenPwd.equals("1")
            || mailStatus.equalsIgnoreCase("adssp.common.text.mail_sent_success")
            || smsStatus.equalsIgnoreCase("adssp.common.text.smssent")
            || pushStatus.equalsIgnoreCase("success")) {
            sendMailToAdmin(domainName, samAccountName, policyId, keyPairValue, "RESET_PASSWORD", true);
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception in sendPassword method :: " + var13.getMessage(), (Throwable)var13);
      }

      return returnObj;
   }

   public static void sendMailToAdmin(
      String domainName, String samAccountName, Long policyId, Hashtable keyPairValue, String notificationAction, Boolean isSuccess
   ) {
      try {
         if (keyPairValue.get("updatedAttributes") == null) {
            keyPairValue.put("updatedAttributes", new JSONArray());
         }

         if (keyPairValue.get("accounts") == null) {
            keyPairValue.put("accounts", new String(""));
         }

         ArrayList<Long> adminNIds = new ArrayList<>();
         if (isSuccess) {
            if (AdvancedPolicyHandler.isEnableNotificationType(policyId, "ADMIN_NOTIFICATION_TYPES", notificationAction)) {
               adminNIds.add(9L);
            }

            if (AdvancedPolicyHandler.isEnableNotificationType(policyId, "SDP_NOTIFICATION_TYPES", notificationAction)) {
               adminNIds.add(21L);
            }

            if (AdvancedPolicyHandler.isEnableNotificationType(policyId, "SDP_CLOUD_NOTIFICATION_TYPES", notificationAction)) {
               adminNIds.add(33L);
            }
         } else {
            if (AdvancedPolicyHandler.isEnableNotificationType(policyId, "ADMIN_FAILURE_NOTIFICATION_TYPES", notificationAction)) {
               adminNIds.add(32L);
            }

            if (notificationAction.equals("BLOCKED_USER")
               && AdvancedPolicyHandler.isEnableNotificationType(policyId, "SDP_NOTIFICATION_TYPES", notificationAction)) {
               adminNIds.add(21L);
            }

            if (notificationAction.equals("BLOCKED_USER")
               && AdvancedPolicyHandler.isEnableNotificationType(policyId, "SDP_CLOUD_NOTIFICATION_TYPES", notificationAction)) {
               adminNIds.add(33L);
            }
         }

         if (!adminNIds.isEmpty()) {
            JSONObject notificationObject = new JSONObject();
            AdvancedPolicyHandler.getAdminNotificationTypes(notificationAction, notificationObject);
            keyPairValue.put("adminNotificationId", notificationObject.optString("MAIL_NID"));
            sendNotification(domainName, samAccountName, policyId, adminNIds, keyPairValue);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in sendMailToAdmin method :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static String sendVCMailNotification(Properties prop) throws Exception {
      Hashtable auditProps = new Hashtable();
      Hashtable endUserAuditProps = new Hashtable();
      JSONObject sentToObject = new JSONObject();
      String domainName = (String)prop.get("domainName");
      String objectGUID = CommonUtil.isNonADDomain(domainName) ? (String)prop.get("samAccountName") : (String)prop.get("objectGUID");
      Long mailSentTIme = System.currentTimeMillis();
      ArrayList mailIds = prop.get("mail") != null ? (ArrayList)prop.get("mail") : new ArrayList();
      ArrayList sentMailList = new ArrayList();
      Boolean notifyAll = prop.get("notifySecondary") != null ? (Boolean)prop.get("notifySecondary") : false;
      Boolean isAdmin = (Boolean)prop.getOrDefault("isAdmin", false);
      String nId = (String)prop.get("nId");
      boolean isCCAddressRequired = prop.get("IS_CC_ADDRESS_REQUIRED") != null ? (Boolean)prop.get("IS_CC_ADDRESS_REQUIRED") : true;
      String returnStr = "";

      try {
         JSONObject policyMailNotifyJson = new JSONObject(AdvancedPolicyHandler.policyMailNotify);
         String actionName = policyMailNotifyJson.optString(nId, "");
         prop.put("actionName", actionName);
         HashMap map = constructMailProperties(prop, domainName, objectGUID, mailSentTIme);
         Properties mailServerProp = ADSMPersUtil.getMailServerSettings();
         Boolean isInvalidMailId = false;
         Long policyId = (Long)prop.get("policyId");
         if (isCCAddressRequired) {
            addAdminOrManagerAddressAsCC(policyId, objectGUID, domainName, map, false);
         }

         for (String mailId : new LinkedHashSet(mailIds)) {
            if (StringUtil.isValidEmailID(mailId)) {
               isInvalidMailId = false;
               map.put("MAIL_IDS", new String[]{mailId});
               returnStr = SendMailAPI.getInstance().sendMail(map, auditProps, mailServerProp);
               AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, returnStr, mailId);
               if (returnStr.equals("adssp.common.text.mail_sent_success")) {
                  sentMailList.add(mailId);
                  if (!isAdmin && !notifyAll) {
                     break;
                  }
               }
            }
         }

         if (map.containsKey("CC_ADDRESS") && !"".equals(map.get("CC_ADDRESS"))) {
            ArrayList ccAddress = new ArrayList(Arrays.asList((String[])map.get("CC_ADDRESS")));

            for (int i = 0; i < ccAddress.size(); i++) {
               String ccMailId = (String)ccAddress.get(i);
               AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, returnStr, ccMailId);
            }

            ccAddress.removeAll(sentMailList);
            sentMailList.addAll(ccAddress);
         }

         Hashtable<String, Object> originalMailAuditProps = (Hashtable<String, Object>)auditProps.get(objectGUID);
         if (!"".equalsIgnoreCase(returnStr)) {
            Hashtable<String, Object> mailAuditPropsForEndUser = new Hashtable<>(originalMailAuditProps);
            mailAuditPropsForEndUser.put("NOTIFICATION_SENT_TO", sentToObject);
            endUserAuditProps.put(objectGUID, mailAuditPropsForEndUser);
            AuditAPI.getInstance();
            AuditAPI.addNotificationAuditLogs(endUserAuditProps);
         }
      } catch (Exception var24) {
         returnStr = var24.getMessage();
      }

      return returnStr;
   }

   public static String sendMailNotification(Properties prop) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      Hashtable auditProps = new Hashtable();
      String returnStr = null;

      try {
         Hashtable adminAuditProps = new Hashtable();
         Hashtable managerAuditProps = new Hashtable();
         Hashtable endUserAuditProps = new Hashtable();
         String domainName = (String)prop.get("domainName");
         String objectGUID = CommonUtil.isNonADDomain(domainName) ? (String)prop.get("samAccountName") : (String)prop.get("objectGUID");
         Long mailSentTIme = System.currentTimeMillis();
         ArrayList mailIds = prop.get("mail") != null ? (ArrayList)prop.get("mail") : new ArrayList();
         ArrayList primMailIds = prop.get("primMailIds") != null ? (ArrayList)prop.get("primMailIds") : new ArrayList();
         ArrayList secMailIds = prop.get("secMailIds") != null ? (ArrayList)prop.get("secMailIds") : new ArrayList();
         ArrayList sentMailList = new ArrayList();
         Boolean notifyAll = prop.get("notifySecondary") != null ? (Boolean)prop.get("notifySecondary") : false;
         Boolean isAdmin = (Boolean)prop.getOrDefault("isAdmin", false);
         String nId = (String)prop.get("nId");
         String adminNotificationId = (String)prop.get("adminNotificationId");
         JSONObject policyMailNotifyJson = new JSONObject(AdvancedPolicyHandler.policyMailNotify);
         String actionName = !nId.equalsIgnoreCase(Long.toString(9L)) && !nId.equalsIgnoreCase(Long.toString(32L))
            ? policyMailNotifyJson.optString(nId, null)
            : policyMailNotifyJson.optString(adminNotificationId, null);
         prop.put("actionName", actionName);
         HashMap map = constructMailProperties(prop, domainName, objectGUID, mailSentTIme);
         String tempStatus = "";
         Properties mailServerProp = ADSMPersUtil.getMailServerSettings();
         Boolean isInvalidMailId = true;
         Boolean isContactEmpty = Boolean.parseBoolean((String)prop.getOrDefault("IS_CONTACT_EMPTY", ""));
         Set<String> mailSet = new LinkedHashSet<>(mailIds);
         ArrayList<String> managerMailIds = new ArrayList<>();
         if (mailSet.contains("%manager%")) {
            managerMailIds = com.manageengine.adssp.server.util.UserUtil.getManagerMailIds(objectGUID, domainName, true);
            mailSet.remove("%manager%");
            if (managerMailIds.isEmpty()) {
               logger.log(Level.INFO, "Manager mail address is either invalid or the user does not have the manager");
            }
         }

         JSONObject endUserSentToObject = new JSONObject();
         JSONObject managerSentToObject = new JSONObject();
         JSONObject adminSentToObject = new JSONObject();

         for (String mailId : mailSet) {
            if (StringUtil.isValidEmailID(mailId)) {
               isInvalidMailId = false;
               map.put("MAIL_IDS", new String[]{mailId});
               returnStr = SendMailAPI.getInstance().sendMail(map, auditProps, mailServerProp);
               AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(adminSentToObject, returnStr, mailId);
               if (returnStr.equals("adssp.common.text.mail_sent_success")) {
                  sentMailList.add(mailId);
                  tempStatus = "adssp.common.text.success";
                  if (!isAdmin) {
                     break;
                  }
               }
            }
         }

         for (int i = 0; i < managerMailIds.size(); i++) {
            String mailIdx = managerMailIds.get(i);
            if (StringUtil.isValidEmailID(mailIdx)) {
               isInvalidMailId = false;
               if (sentMailList.contains(mailIdx)) {
                  break;
               }

               map.put("MAIL_IDS", new String[]{managerMailIds.get(i)});
               returnStr = SendMailAPI.getInstance().sendMail(map, auditProps, mailServerProp);
               AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(managerSentToObject, returnStr, managerMailIds.get(i));
               if (returnStr.equals("adssp.common.text.mail_sent_success")) {
                  sentMailList.add(managerMailIds.get(i));
                  tempStatus = "adssp.common.text.success";
                  break;
               }
            }
         }

         for (int ix = 0; ix < primMailIds.size() && !isAdmin; ix++) {
            String mailIdx = (String)primMailIds.get(ix);
            if (StringUtil.isValidEmailID(mailIdx) && !sentMailList.contains(mailIdx)) {
               isInvalidMailId = false;
               map.put("MAIL_IDS", new String[]{(String)primMailIds.get(ix)});
               returnStr = SendMailAPI.getInstance().sendMail(map, auditProps, mailServerProp);
               AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(endUserSentToObject, returnStr, (String)primMailIds.get(ix));
               if (returnStr.equals("adssp.common.text.mail_sent_success")) {
                  sentMailList.add(primMailIds.get(ix));
                  tempStatus = "adssp.common.text.success";
                  if (!notifyAll) {
                     break;
                  }
               }
            }
         }

         for (int ixx = 0; ixx < secMailIds.size() && notifyAll; ixx++) {
            String mailIdx = (String)secMailIds.get(ixx);
            if (StringUtil.isValidEmailID(mailIdx) && !sentMailList.contains(mailIdx)) {
               isInvalidMailId = false;
               map.put("MAIL_IDS", new String[]{(String)secMailIds.get(ixx)});
               returnStr = SendMailAPI.getInstance().sendMail(map, auditProps, mailServerProp);
               AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(endUserSentToObject, returnStr, (String)secMailIds.get(ixx));
               if (returnStr.equals("adssp.common.text.mail_sent_success")) {
                  sentMailList.add(secMailIds.get(ixx));
                  tempStatus = "adssp.common.text.success";
               }
            }
         }

         if (isInvalidMailId) {
            logger.log(Level.INFO, "Unable to send email as the mailID is not valid ");
            if (domainName != null) {
               String statusMsg = isContactEmpty ? "adssp.reports.delivery_rep_invalid_contact.email" : "adssp.reports.delivery_rep_invalid_email_id";
               auditProps.put("DOMAIN_NAME", domainName);
               auditProps.put("MAIL_SENT_TIME", mailSentTIme);
               auditProps.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.mail");
               auditProps.put("ACTION_NAME", actionName);
               auditProps.put("NAME", (String)prop.get("samAccountName"));
               auditProps.put("STATUS", rb.getString(statusMsg));
               auditProps.put("NOTIFICATION_CATEGORY", "adssp.reports.audit_report.notification_delivery_report.category.enduser");
               endUserAuditProps.put(objectGUID, auditProps);
               AuditAPI.getInstance();
               AuditAPI.addNotificationAuditLogs(endUserAuditProps);
            }

            return "adssp.common.text.unable_send_notification";
         }

         Hashtable<String, Object> originalMailAuditProps = (Hashtable<String, Object>)auditProps.get(objectGUID);
         if (!isAdmin) {
            Hashtable<String, Object> mailAuditPropsForEndUser = new Hashtable<>(originalMailAuditProps);
            mailAuditPropsForEndUser.put("NOTIFICATION_SENT_TO", endUserSentToObject);
            endUserAuditProps.put(objectGUID, mailAuditPropsForEndUser);
            AuditAPI.getInstance();
            AuditAPI.addNotificationAuditLogs(endUserAuditProps);
         }

         if (!managerSentToObject.isEmpty() && isAdmin) {
            Hashtable<String, Object> mailAuditPropsForManager = new Hashtable<>(originalMailAuditProps);
            mailAuditPropsForManager.put("NOTIFICATION_SENT_TO", managerSentToObject);
            mailAuditPropsForManager.put("NOTIFICATION_CATEGORY", "adssp.reports.audit_report.notification_delivery_report.category.manager");
            adminAuditProps.put(objectGUID, mailAuditPropsForManager);
            AuditAPI.getInstance();
            AuditAPI.addNotificationAuditLogs(adminAuditProps);
         }

         if (!adminSentToObject.isEmpty() && isAdmin) {
            Hashtable<String, Object> mailAuditPropsForAdmin = new Hashtable<>(originalMailAuditProps);
            mailAuditPropsForAdmin.put("NOTIFICATION_SENT_TO", adminSentToObject);
            mailAuditPropsForAdmin.put("NOTIFICATION_CATEGORY", "adssp.reports.audit_report.notification_delivery_report.category.admin");
            managerAuditProps.put(objectGUID, mailAuditPropsForAdmin);
            AuditAPI.getInstance();
            AuditAPI.addNotificationAuditLogs(managerAuditProps);
         }
      } catch (Exception var32) {
         logger.log(Level.SEVERE, "Exception in sendMailNotification method :: " + var32.getMessage(), (Throwable)var32);
         returnStr = var32.getMessage();
      }

      return returnStr;
   }

   private static HashMap constructMailProperties(Properties prop, String domainName, String objectGUID, Long mailSentTIme) {
      Properties mailConfig = ADSMPersUtil.getMailServerSettings();
      String mailAttPath = prop.get("attPath") != null ? (String)prop.get("attPath") : null;
      HashMap map = new HashMap();
      map.put("MAIL_SERVER", (String)mailConfig.get("MAIL_SERVER"));
      map.put("FROM_ADDRESS", (String)mailConfig.get("FROM_ADDRESS"));
      map.put("MAIL_SUBJECT", (String)prop.get("subject"));
      map.put("MAIL_CONTENT", (String)prop.get("mailText"));
      map.put("SMTP_PORT", (String)mailConfig.get("SMTP_PORT"));
      map.put("MAIL_SERVER_USER", (String)mailConfig.get("MAIL_SERVER_USER"));
      map.put("MAIL_SERVER_PWD", (String)mailConfig.get("MAIL_SERVER_PWD"));
      map.put("DOMAIN_NAME", domainName);
      map.put("OBJECT_GUID", objectGUID);
      map.put("NAME", (String)prop.get("samAccountName"));
      map.put("MAIL_SENT_TIME", mailSentTIme);
      map.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.mail");
      map.put("ACTION_NAME", (String)prop.get("actionName"));
      map.put("ATTACHMENT_TYPE", "IMAGE");
      map.put("IMG_ATTACHMENT", "true");
      map.put("IMG_CONTENT", "../image_links");
      map.put("IMG_DIRECTORY_PATH", SendMailAPI.DEFAULT_MAIL_IMAGE_STORAGE_LOCATION);
      map.put("MAIL_ATT_PATH", mailAttPath);
      if (CommonUtil.isNonADDomain(domainName)) {
         map.put("OBJECT_GUID", (String)prop.get("samAccountName"));
      }

      return map;
   }

   public static String sendSMSNotification(Properties prop) {
      String returnStr = null;
      String errorMsg = returnStr;

      try {
         Hashtable auditLogs = new Hashtable();
         Properties auditProps = new Properties();
         String domainName = (String)prop.get("domainName");
         String objectGuID = CommonUtil.isNonADDomain(domainName) ? (String)prop.get("samAccountName") : (String)prop.get("objectGUID");
         prop.put("actionName", new JSONObject(AdvancedPolicyHandler.policySMSNotify).optString((String)prop.get("nId"), null));
         prop.put("domainName", prop.get("domainName"));
         ArrayList mobNumber = prop.get("mobNumber") != null ? (ArrayList)prop.get("mobNumber") : new ArrayList();
         ArrayList secMobNumber = prop.get("secMobileNos") != null ? (ArrayList)prop.get("secMobileNos") : new ArrayList();
         Boolean isInvalidMobNo = true;
         Boolean isContactEmpty = Boolean.parseBoolean((String)prop.getOrDefault("IS_CONTACT_EMPTY", ""));
         Boolean notifySecondary = prop.get("notifySecondary") != null ? (Boolean)prop.get("notifySecondary") : false;
         JSONObject sentToObject = new JSONObject();
         JSONObject smsSettingsCofigured = ServerUtil.getSMSSettings();
         if (!smsSettingsCofigured.has("API_SETTINGS")) {
            return "adssp.common.text.failure";
         }

         JSONObject smsSettings = smsSettingsCofigured.getJSONArray("API_SETTINGS").getJSONObject(0);
         String providerName = smsSettingsCofigured.optString("SELECTED_PROVIDER", null);
         String accessParams = smsSettings.optString("ACCESS_PARAM", null);
         String smsType = SMSErrorHandler.getProviderName(providerName, accessParams);
         if (mobNumber != null && mobNumber.size() != 0) {
            for (int i = 0; i < mobNumber.size(); i++) {
               if (!mobNumber.get(i).equals("")) {
                  isInvalidMobNo = false;
                  String mobNo = (String)mobNumber.get(i);
                  returnStr = SMSAction.sendSMS(mobNo, (String)prop.get("mailText"), (Boolean)prop.get("IS_OTP"));
                  if (returnStr.equals("adssp.common.text.smssent")) {
                     AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, returnStr, mobNo);
                     errorMsg = "adssp.common.text.success";
                     if (!notifySecondary) {
                        break;
                     }
                  } else {
                     JSONObject serverResponseDetails = SMSErrorHandler.getServerResponse(returnStr, smsType);
                     errorMsg = serverResponseDetails.optString("responseMsg", null);
                     AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, errorMsg, mobNo);
                  }
               }
            }
         }

         if (notifySecondary) {
            for (Object secMobileNo : secMobNumber) {
               if (!mobNumber.contains(secMobileNo)) {
                  isInvalidMobNo = false;
                  returnStr = SMSAction.sendSMS((String)secMobileNo, (String)prop.get("mailText"), (Boolean)prop.get("IS_OTP"));
                  if (returnStr.equals("adssp.common.text.smssent")) {
                     AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, returnStr, (String)secMobileNo);
                     errorMsg = "adssp.common.text.success";
                  } else {
                     JSONObject serverResponseDetails = SMSErrorHandler.getServerResponse(returnStr, smsType);
                     errorMsg = serverResponseDetails.optString("responseMsg", null);
                     AuditAPI.getInstance().updateNotificationDeliveryStatusDetails(sentToObject, errorMsg, (String)secMobileNo);
                  }
               }
            }
         }

         if (isInvalidMobNo) {
            logger.log(Level.INFO, "Unable to send SMS as the mobile number is not valid ");
            errorMsg = isContactEmpty ? "adssp.reports.delivery_rep_invalid_contact.sms" : "adssp.reports.ste_delivery_rep_invalid_mobile_number";
            returnStr = "adssp.common.text.unable_send_notification";
         }

         auditProps.put("NOTIFICATION_SENT_TO", sentToObject);
         auditProps.put("ACTION_NAME", (String)prop.get("actionName"));
         auditProps.put("DOMAIN_NAME", domainName);
         auditProps.put("NOTIFICATION_TYPE", "adssp.reports.audit_report.notification_delivery_report.sms");
         auditProps.put("MAIL_SENT_TIME", System.currentTimeMillis());
         auditProps.put("STATUS", errorMsg);
         auditProps.put("NAME", prop.get("samAccountName"));
         auditLogs.put(objectGuID, auditProps);
         AuditAPI.getInstance();
         AuditAPI.addNotificationAuditLogs(auditLogs);
      } catch (Exception var21) {
         logger.log(Level.SEVERE, "Exception in sendSMSNotification method :: " + var21.getMessage(), (Throwable)var21);
         returnStr = var21.getMessage();
      }

      return returnStr;
   }

   public static String sendPushNotification(Properties userProperty) {
      try {
         String pushSubject = (String)userProperty.get("subject");
         String pushMsg = (String)userProperty.get("mailText");
         JSONObject customAttribs = new JSONObject();
         customAttribs.put("NA", 4);
         JSONObject pnMessageContainer = PNEnrollmentHandler.getMessageBody(pushSubject, pushMsg, customAttribs);
         String deviceId = (String)userProperty.get("EXEMPTED_DEVICE");
         if (deviceId != null) {
            pnMessageContainer.put("EXEMPTED_DEVICE_TOKEN", PNEnrollmentHandler.getDeviceTokensFromDeviceIds(new String[]{deviceId}));
         }

         String domainName = (String)userProperty.get("domainName");
         String samAccountName = (String)userProperty.get("samAccountName");
         if (domainName != null && samAccountName != null) {
            JSONObject accountDetails = com.manageengine.adssp.server.util.UserUtil.getUserAccountDetails(samAccountName, domainName);
            Long loginId = (Long)accountDetails.get("LOGIN_ID");
            JSONObject returnValueJSON = SendPushNotification.getInstance()
               .sendNotification(new Long[]{loginId}, new JSONObject().put(String.valueOf(loginId), pnMessageContainer), null, "");
            Hashtable notificationProps = new Hashtable();
            notificationProps.put("ACTION_NAME", new JSONObject(AdvancedPolicyHandler.policyPNNotify).optString((String)userProperty.get("nId"), null));
            notificationProps.put("NOTIFICATION_FROM", "QUICK_ENROLLMENT");
            String status = returnValueJSON.optString("STATUS", null);
            if (status != null && status.equals("success")) {
               JSONArray notifiedUserList = returnValueJSON.getJSONArray("DELIVERY_DETAILS");
               EnrollmentNotifyHandler.auditProcess(notifiedUserList, notificationProps);
               return "success";
            }
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in sendPushNotification method :: " + var14.getMessage(), (Throwable)var14);
      }

      return "Failed";
   }

   public static JSONObject getNotificationDetails(Long policyId, Long notifyId, String columnName) {
      JSONObject json = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("PolicyNotifications", "POLICY_ID"), policyId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("PolicyNotifications", "NOTIFICATION_ID"), notifyId, 0));
         DataObject obj = CommonUtil.getPersistence().get("PolicyNotifications", criteria);
         if (!obj.isEmpty()) {
            Row row = obj.getFirstRow("PolicyNotifications");
            json.put(columnName, row.get(columnName));
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getNotificationDetails method :: " + var7.getMessage(), (Throwable)var7);
      }

      return json;
   }

   private static void addAdminOrManagerAddressAsCC(Long policyId, String objectGUID, String domainName, HashMap mailProp, boolean notifyAll) {
      String notifyVCAsCC = MFAUtil.getRequiredPCValue(policyId, "NOTIFY_VC_MANAGER", "SSPSecurity");
      if ("1".equals(notifyVCAsCC)) {
         String mailAddress = MFAUtil.getRequiredPCValue(policyId, "NOTIFY_VC_AS_CC_EMAIL_ADDRESS", "SSPSecurity");
         if (mailAddress != null && !mailAddress.equalsIgnoreCase("")) {
            Set<String> mailAddressSet = new HashSet<>(new ArrayList<>(Arrays.asList(mailAddress.split(","))));
            if (mailAddressSet.contains("%manager%")) {
               ArrayList managerMailIds = com.manageengine.adssp.server.util.UserUtil.getManagerMailIds(objectGUID, domainName, notifyAll);
               mailAddressSet.remove("%manager%");
               if (managerMailIds.isEmpty()) {
                  logger.log(Level.INFO, "Manager mail address is either invalid or not configured");
               } else {
                  mailAddressSet.addAll(managerMailIds);
               }
            }

            ArrayList<String> mailAddressList = new ArrayList<>(mailAddressSet);
            if (mailProp.containsKey("CC_ADDRESS")) {
               ArrayList existingMailAddressList = new ArrayList(Arrays.asList((String[])mailProp.get("CC_ADDRESS")));
               existingMailAddressList.removeAll(mailAddressList);
               mailAddressList.addAll(existingMailAddressList);
            }

            mailProp.put("CC_ADDRESS", mailAddressList.toArray(new String[0]));
         }
      }
   }

   public static JSONObject sendEnrolledAcknowledgement(HttpServletRequest request, Long policyId, String domainName, String logonName) throws Exception {
      JSONObject adMsg = new JSONObject();
      JSONObject adStatus = new JSONObject();

      try {
         Hashtable keyPairValue = new Hashtable();
         keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, null));
         String ipAddress = com.adventnet.sym.adsm.common.server.util.CommonUtil.getIPAddress(request);
         Map result = (HashMap)com.adventnet.sym.adsm.common.server.util.CommonUtil.getHostDetails(ipAddress);
         keyPairValue.put("hostName", (String)result.get("host"));
         keyPairValue.put("ipAddress", (String)result.get("ip"));
         keyPairValue.put("accessURL", AdminHandler.getAccessURL());
         ArrayList nIds = new ArrayList();
         nIds.add(new Long(13L));
         nIds.add(new Long(14L));
         nIds.add(new Long(19L));
         if (MobileUtil.isNativeApp(request) && request.getParameterMap().containsKey("DEVICE_ID")) {
            String deviceId = MobileUtil.getDeviceID(request);
            keyPairValue.put("EXEMPTED_DEVICE", deviceId);
         }

         List<Long> authId = getAuthId(request);
         ADSSPResourceBundle rb = com.manageengine.adssp.server.i18n.ResourceBundleMgr.getInstance().getBundle(request);
         String authenticatorName = EnrollmentHandler.constructAuthDisplayName(EnrollmentHandler.getLocalizedAuthenticatorNames(authId, policyId, rb));
         keyPairValue.put("authenticatorName", authenticatorName);
         keyPairValue.put("EnrollmentAction", rb.getString("adssp.admin.policies.adv_policy_config.new_user_enrollment"));
         sendNotification(domainName, logonName, policyId, nIds, keyPairValue);
         AdventNetResourceBundle adminRb = ResourceBundleMgr.getInstance().getBundle();
         keyPairValue.put("actionPhrase", adminRb.getString("adssp.notification.actio.enrollment_admin"));
         keyPairValue.put("action", adminRb.getString("adssp.admin.policies.policy_config.apc_enrollment"));
         keyPairValue.put("dateTime", TimeZoneUtil.getPresentDateTime(request, 1L));
         JSONObject jsonLog = AuditAPI.getInstance()
            .setAuditProps(
               logonName,
               domainName,
               System.currentTimeMillis(),
               "adssp.admin.policies.policy_config.apc_enrollment",
               (String)result.get("ip"),
               (String)result.get("host"),
               "",
               "adssp.common.text.success"
            );
         jsonLog.put("ENROLLMENT_SOURCE", request.getAttribute("SOURCE"));
         logger.log(Level.INFO, "calling logForwarder : " + jsonLog.toString());
         LogForwarderAPI.getInstance().sendMessage(jsonLog);
         sendMailToAdmin(domainName, logonName, policyId, keyPairValue, "ENROLLMENT", true);
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "PolicyNotifications:: Exception while send enrollment acknowledgement :: " + var15.getMessage(), (Throwable)var15);
      }

      adMsg.put("sSTATUS", "success");
      adMsg.put("DISPLAY_MESSAGE", request.getAttribute("statusMsg"));
      return adStatus;
   }

   private static List getAuthId(HttpServletRequest request) throws Exception {
      HttpSession session = request.getSession();
      List<Long> authIds = (List<Long>)session.getAttribute("authList");
      session.removeAttribute("authList");
      return authIds;
   }
}
