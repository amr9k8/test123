package com.manageengine.ads.fw.mobile.mobilemanager.enrollment;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.CreatorV2API;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.DeviceHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import com.manageengine.ads.fw.onpremise.audit.AuditInterface;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class DeviceEnrollHandler {
   private static Logger out = Logger.getLogger(DeviceEnrollHandler.class.getName());
   private static AuditInterface auditInterface = null;

   public static String getSecMail(String samAccountName, String domainName) {
      String allSecMails = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), samAccountName, 0);
         crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get(new ArrayList<>(Arrays.asList("AaaLogin", "ADMPUsersPersonal")), crit);
         if (!dObj.isEmpty()) {
            Iterator iter = dObj.getRows("ADMPUsersPersonal");

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               allSecMails = (String)row.get("EMAIL_ADDRESSES");
               if (allSecMails.charAt(allSecMails.length() - 1) == ',') {
                  allSecMails = allSecMails.substring(0, allSecMails.length() - 1);
               }
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception occured at getSecMail " + var7.getMessage());
      }

      return allSecMails;
   }

   public static JSONObject sendMailWithOTP(String[] userGuids, String domainName, String mdmUserRegStr, JSONObject guidUserKeyMappingObj, ADSResourceBundle rb) {
      return sendMailWithOTP(userGuids, domainName, mdmUserRegStr, guidUserKeyMappingObj, new JSONObject(), rb);
   }

   public static JSONObject sendMailWithOTP(
      String[] userGuids, String domainName, String mdmUserRegStr, JSONObject guidUserKeyMappingObj, JSONObject params, ADSResourceBundle rb
   ) {
      boolean result = false;
      JSONObject sendMailResponse = new JSONObject();

      try {
         JSONArray jArr = new JSONArray();
         JSONObject mdmUserReg = new JSONObject(mdmUserRegStr);
         String status = mdmUserReg.optString("status");
         if (status != null && status.equalsIgnoreCase("SUCCESS")) {
            JSONObject mailSettings = MailHandler.getMailSettings();
            String fromMailId = mailSettings.optString("FROM_MAIL_ID");
            boolean enableHtmlFormat = mailSettings.optBoolean("ENABLE_HTML_FORMAT");
            if (fromMailId == null || fromMailId.length() == 0) {
               return null;
            }

            String mdmServerUrl = getUrl(0);
            String subject = rb.getString("ads.configuration.mdm.deviceenrollment.subject.val");
            String content = rb.getString("ads.configuration.mdm.deviceenrollment.content.val.external_mdm");
            if (enableHtmlFormat) {
               content = rb.getString("ads.configuration.mdm.deviceenrollment.content.val_html.external_mdm");
            }

            content = MessageFormat.format(content, "{0}", "{1}", "{2}", "{3}", "{4}");
            JSONObject mpmUserList = (JSONObject)mdmUserReg.get("MPM_USER_LIST");
            JSONArray userDetails = DeviceHandler.getUserDetails(userGuids, domainName);
            int successCount = 0;

            for (int i = 0; i < userDetails.length(); i++) {
               JSONObject usrObj = userDetails.getJSONObject(i);
               String guid = (String)usrObj.get("OBJECT_GUID");
               String currentUserKey = (String)guidUserKeyMappingObj.get(guid);
               JSONObject currentUserProp = (JSONObject)mpmUserList.get(currentUserKey);
               String userName = (String)usrObj.get("USER_NAME");
               String otp = (String)currentUserProp.get("MPM_USER_OTP");
               Integer expiryTime = (Integer)currentUserProp.get("EXPIRY_TIME") / 60;
               String otpDuration = expiryTime > 60 ? expiryTime / 60 + " hours" : expiryTime + " minutes";
               String userContent = MessageFormat.format(content, userName, otp, otpDuration, mdmServerUrl, mdmServerUrl);
               JSONObject mailProps = new JSONObject();
               mailProps.put("TO_ADDRESSES", usrObj.get("E_MAIL"));
               mailProps.put("SUBJECT", subject);
               mailProps.put("MESSAGE", userContent);
               mailProps.put("FROM_MAIL_ID", fromMailId);
               mailProps.put("DOMAIN_NAME", domainName);
               mailProps.put("FEATURE_NAME", params.optString("FEATURE_NAME"));
               mailProps.put("NAME", userName);
               mailProps.put("OBJECT_GUID", guid);
               mailProps.put("NOTIFICATION_TYPE", "MAIL");
               JSONObject mailStatus = safeSendMail(mailProps, rb);
               boolean isSuccess = (Boolean)mailStatus.get("status");
               if (isSuccess) {
                  successCount++;
                  usrObj.put("STATUS_MESSAGE", "ads.configuration.mdm.users.notified");
                  jArr.put(usrObj);
               } else {
                  usrObj.put("STATUS_MESSAGE", (String)mailStatus.get("error"));
                  jArr.put(usrObj);
               }
            }

            sendMailResponse.put("USER_MAIL_STATUS", jArr);
            sendMailResponse.put("SUCCESS_COUNT", successCount);
         }
      } catch (Exception var33) {
         out.log(Level.WARNING, var33.getMessage());
      }

      return sendMailResponse;
   }

   public static JSONObject sendMailToUsersExternal(String[] userGuids, String domainName, JSONObject mpmUserList, ADSResourceBundle rb) {
      return sendMailToUsersExternal(userGuids, domainName, mpmUserList, new JSONObject(), rb);
   }

   public static JSONObject sendMailToUsersExternal(String[] userGuids, String domainName, JSONObject mpmUserList, JSONObject params, ADSResourceBundle rb) {
      JSONObject status = new JSONObject();
      boolean showDefaultError = true;
      JSONArray usrArr = null;
      String mpmServerResStr = null;

      JSONObject fromMailId;
      try {
         JSONObject mailSettings = MailHandler.getMailSettings();
         usrArr = DeviceHandler.getUserDetails(userGuids, domainName);
         JSONObject guidUserKeyMappingObj = (JSONObject)mpmUserList.get("GUID_USERKEY_MAP");
         if (mailSettings != null && mailSettings.length() != 0) {
            String fromMailIdx = mailSettings.optString("FROM_MAIL_ID");
            if (fromMailIdx != null && !fromMailIdx.equals("")) {
               CreatorV2API creatorV2API = new CreatorV2API("MPM_USER_REG");
               JSONObject mpmUserkeyList = new JSONObject();
               mpmUserkeyList.put("MDM_USER_LIST", mpmUserList.get("MDM_USER_LIST"));
               JSONObject parameters = new JSONObject();
               parameters.put("OrganizationToken", IOSProfileConfigHandler.getOrganizationToken());
               parameters.put("UserKeys", mpmUserkeyList.toString());
               JSONObject response = creatorV2API.addRecord("ADSMPMUserReg", parameters);
               int responseCode = response.getInt("RESPONSE_CODE");
               if (responseCode == 200) {
                  String responseStr = (String)response.get("RESPONSE_STR");
                  JSONObject creatorResponse = new JSONObject(responseStr);
                  String respCode = creatorResponse.optString("code", null);
                  if (respCode != null && respCode.equals("3000")) {
                     Long recordId = new Long((String)creatorResponse.getJSONObject("data").get("ID"));
                     response = creatorV2API.viewRecords("ADSMPMUserReg_Report", "ID=" + recordId);
                     responseCode = response.getInt("RESPONSE_CODE");
                     if (responseCode == 200) {
                        responseStr = (String)response.get("RESPONSE_STR");
                        creatorResponse = new JSONObject(responseStr);
                        mpmServerResStr = creatorResponse.getJSONArray("data").getJSONObject(0).optString("MPMServerResponse", null);
                        JSONObject mailResponse = sendMailWithOTP(userGuids, domainName, mpmServerResStr, guidUserKeyMappingObj, params, rb);
                        if (mailResponse.has("error")) {
                           DeviceHandler.addExternalNotifiedUsers(
                              usrArr, mpmServerResStr, domainName, userGuids, guidUserKeyMappingObj, (String)mailResponse.get("error")
                           );
                           showDefaultError = false;
                           status.put("eSTATUS", rb.getString("ads.configuration.server_settings.mail_settings.send_fail"));
                           return status;
                        } else {
                           JSONArray jArr = (JSONArray)mailResponse.get("USER_MAIL_STATUS");
                           int successCount = mailResponse.has("SUCCESS_COUNT") ? (Integer)mailResponse.get("SUCCESS_COUNT") : 0;
                           if (successCount == 0) {
                              DeviceHandler.addExternalNotifiedUsers(jArr, mpmServerResStr, domainName, userGuids, guidUserKeyMappingObj);
                              showDefaultError = false;
                              status.put("eSTATUS", rb.getString("ads.configuration.mdm.deviceenrollment.warning.mail_sent"));
                           } else {
                              DeviceHandler.addExternalNotifiedUsers(jArr, mpmServerResStr, domainName, userGuids, guidUserKeyMappingObj);
                              showDefaultError = false;
                              String txt = rb.getString("ads.configuration.mdm.deviceenrollment.mail_sent");
                              status.put("sSTATUS", txt.replace("%num%", String.valueOf(successCount)));
                           }

                           return status;
                        }
                     } else {
                        out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
                        return status;
                     }
                  } else {
                     out.log(Level.WARNING, "Creator form Response Code - " + respCode);
                     return status;
                  }
               } else {
                  out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
                  return status;
               }
            } else {
               DeviceHandler.addExternalNotifiedUsers(
                  usrArr,
                  mpmServerResStr,
                  domainName,
                  userGuids,
                  guidUserKeyMappingObj,
                  "ads.configuration.mdm.pushmanager_settings.notification_status.incorrect_from_id"
               );
               showDefaultError = false;
               status.put("eSTATUS", "ads.configuration.server_settings.mail_settings.send_fail");
               return status;
            }
         }

         DeviceHandler.addExternalNotifiedUsers(
            usrArr,
            null,
            domainName,
            userGuids,
            guidUserKeyMappingObj,
            "ads.configuration.mdm.pushmanager_settings.notification_status.mail_settings.not_configured"
         );
         status.put("eSTATUS", "ads.configuration.server_settings.mail_settings.send_fail");
         fromMailId = status;
      } catch (Exception var34) {
         out.log(Level.WARNING, var34.getMessage());
         return status;
      } finally {
         if (showDefaultError) {
            try {
               JSONObject guidUserKeyMappingObj = (JSONObject)mpmUserList.get("GUID_USERKEY_MAP");
               DeviceHandler.addExternalNotifiedUsers(
                  usrArr, mpmServerResStr, domainName, userGuids, guidUserKeyMappingObj, "ads.configuration.server_settings.mail_settings.send_fail"
               );
               status.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.configuration.server_settings.mail_settings.send_fail"));
            } catch (Exception var33) {
               out.log(Level.INFO, "Exception occured at sendMailToUsersExternal : " + var33.getMessage());
            }
         }
      }

      return fromMailId;
   }

   public static boolean sendApnsCertExpiredMail(ADSResourceBundle rb) {
      boolean isSuccess = false;

      try {
         JSONObject mailSettings = MailHandler.getMailSettings();
         if (mailSettings == null || mailSettings.length() == 0) {
            return isSuccess;
         }

         String fromMailId = mailSettings.optString("FROM_MAIL_ID", null);
         String adminMailId = mailSettings.optString("ADMIN_MAIL_ID", null);
         boolean enableHtmlFormat = mailSettings.optBoolean("ENABLE_HTML_FORMAT");
         if (fromMailId == null || fromMailId.length() == 0 || adminMailId == null || adminMailId.length() == 0) {
            return isSuccess;
         }

         String subject = rb.getString("ads.configuration.mdm.schedulers.apns_expiry_mail.subject");
         String message = rb.getString("ads.configuration.mdm.schedulers.apns_expiry_mail.content");
         if (enableHtmlFormat) {
            message = rb.getString("ads.configuration.mdm.schedulers.apns_expiry_mail.content_html");
         }

         JSONObject mailProps = new JSONObject();
         mailProps.put("TO_ADDRESSES", adminMailId);
         mailProps.put("SUBJECT", subject);
         mailProps.put("MESSAGE", message);
         mailProps.put("FROM_MAIL_ID", fromMailId);
         JSONObject mailStatus = safeSendMail(mailProps, rb);
         isSuccess = (Boolean)mailStatus.get("status");
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return isSuccess;
   }

   public static JSONObject getExternalMDMProfile(String mdmUserToken, String otp) {
      JSONObject status = new JSONObject();
      boolean showDefaultError = true;

      try {
         JSONObject creatorParams = new JSONObject();
         creatorParams.put("OrganizationToken", IOSProfileConfigHandler.getOrganizationToken());
         creatorParams.put("UserToken", mdmUserToken);
         creatorParams.put("VerificationCode", otp);
         CreatorV2API creatorV2API = new CreatorV2API("MPM_USER_AUTH");
         JSONObject response = creatorV2API.addRecord("ADSMPMUserAuth", creatorParams);
         int responseCode = response.getInt("RESPONSE_CODE");
         if (responseCode == 200) {
            String responseStr = (String)response.get("RESPONSE_STR");
            JSONObject creatorResponse = new JSONObject(responseStr);
            String respCode = creatorResponse.optString("code", null);
            if (respCode != null && respCode.equals("3000")) {
               Long recordId = new Long((String)creatorResponse.getJSONObject("data").get("ID"));
               response = creatorV2API.viewRecords("ADSMPMUserAuth_Report", "ID=" + recordId);
               responseCode = response.getInt("RESPONSE_CODE");
               if (responseCode == 200) {
                  responseStr = (String)response.get("RESPONSE_STR");
                  creatorResponse = new JSONObject(responseStr);
                  String mpmServerResStr = creatorResponse.getJSONArray("data").getJSONObject(0).optString("MPMServerResponse", null);
                  status = new JSONObject(mpmServerResStr);
                  showDefaultError = false;
               } else {
                  out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
               }
            } else {
               out.log(Level.WARNING, "Creator form Response Code from Creator - " + respCode);
            }
         } else {
            out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
         }
      } catch (Exception var21) {
         showDefaultError = true;
         out.log(Level.WARNING, var21.getMessage());
      } finally {
         if (showDefaultError) {
            try {
               status.put("error", "ads.configuration.mdm.pushmanager_settings.unexpected.error");
            } catch (Exception var20) {
               out.log(Level.INFO, " Exception occured at getExternalMDMProfile : " + var20.getMessage());
            }
         }
      }

      return status;
   }

   public static boolean isEnrolledExternalMDM(String installationId) {
      boolean isEnrolled = false;

      try {
         if (installationId == null) {
            return isEnrolled;
         }

         JSONObject creatorParams = new JSONObject();
         creatorParams.put("StatusType", "EnrollmentStatus");
         creatorParams.put("OrganizationToken", IOSProfileConfigHandler.getOrganizationToken());
         creatorParams.put("UserToken", installationId);
         CreatorV2API creatorV2API = new CreatorV2API("MPM_DEVICE_STATUS_CHECK");
         JSONObject response = creatorV2API.addRecord("ADSMPMStatusCheck", creatorParams);
         int responseCode = response.getInt("RESPONSE_CODE");
         if (responseCode == 200) {
            String responseStr = (String)response.get("RESPONSE_STR");
            JSONObject creatorResponse = new JSONObject(responseStr);
            String respCode = creatorResponse.optString("code", null);
            if (respCode != null && respCode.equals("3000")) {
               Long recordId = new Long((String)creatorResponse.getJSONObject("data").get("ID"));
               response = creatorV2API.viewRecords("ADSMPMStatusCheck_Report", "ID=" + recordId);
               responseCode = response.getInt("RESPONSE_CODE");
               if (responseCode == 200) {
                  responseStr = (String)response.get("RESPONSE_STR");
                  creatorResponse = new JSONObject(responseStr);
                  String mpmServerResStr = creatorResponse.getJSONArray("data").getJSONObject(0).optString("MPMServerResponse", null);
                  JSONObject mpmServerResponse = new JSONObject(mpmServerResStr);
                  DeviceHandler.handleStatusResponse(mpmServerResponse);
                  if (DeviceHandler.isEnrolledDevice(installationId)) {
                     isEnrolled = true;
                  }
               } else {
                  out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
               }
            } else {
               out.log(Level.WARNING, "Creator form Response Code from Creator - " + respCode);
            }
         } else {
            out.log(Level.WARNING, "Status code from an HTTP response message is not 200:HTTP_OK");
         }
      } catch (Exception var12) {
         out.log(Level.WARNING, var12.getMessage());
      }

      return isEnrolled;
   }

   public static JSONObject sendMailToUsers(String[] userGuids, String domainName, ADSResourceBundle rb) {
      return sendMailToUsers(userGuids, domainName, new JSONObject(), rb);
   }

   public static JSONObject sendMailToUsers(String[] userGuids, String domainName, JSONObject params, ADSResourceBundle rb) {
      try {
         JSONArray usrArr = DeviceHandler.getUserDetails(userGuids, domainName);
         JSONObject mailResponse = sendMailUsers(usrArr, domainName, params, rb);
         if (mailResponse.has("error")) {
            DeviceHandler.addNotifiedUsers(usrArr, domainName, userGuids, (String)mailResponse.get("error"));
            return new JSONObject().put("eSTATUS", rb.getString("ads.configuration.server_settings.mail_settings.send_fail"));
         } else {
            JSONArray jArr = (JSONArray)mailResponse.get("USER_MAIL_STATUS");
            int successCount = mailResponse.has("SUCCESS_COUNT") ? (Integer)mailResponse.get("SUCCESS_COUNT") : 0;
            if (successCount == 0) {
               DeviceHandler.addNotifiedUsers(jArr, domainName, userGuids);
               return new JSONObject().put("eSTATUS", rb.getString("ads.configuration.mdm.deviceenrollment.warning.mail_sent"));
            } else {
               DeviceHandler.addNotifiedUsers(jArr, domainName, userGuids);
               String txt = rb.getString("ads.configuration.mdm.deviceenrollment.mail_sent");
               return new JSONObject().put("sSTATUS", txt.replace("%num%", String.valueOf(successCount)));
            }
         }
      } catch (Exception var10) {
         out.log(Level.INFO, "Exception occured at sendMailToUsers");
         var10.printStackTrace();

         try {
            return new JSONObject().put("eSTATUS", rb.getString("ads.configuration.server_settings.mail_settings.send_fail"));
         } catch (Exception var9) {
            out.log(Level.INFO, "Exception occured at sendMailToUsers " + var9.getMessage());
            return null;
         }
      }
   }

   public static String getUrl(int currentPort) {
      try {
         String port = null;
         String serverName = null;
         String protocol = null;
         String contextPath = "";
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         Iterator<?> it = dObj.getRows("ADSMPMProperties", (Criteria)null);
         if (it.hasNext()) {
            Row r = (Row)it.next();
            port = r.get("PORT").toString();
            serverName = r.get("DNS_NAME").toString();
            protocol = (String)r.get("PROTOCOL");
         }

         boolean isExternalMDM = IOSProfileConfigHandler.isExternalMDMServerConfigured();
         if (isExternalMDM && serverName.indexOf("/") != -1) {
            contextPath = serverName.substring(serverName.indexOf("/"));
            serverName = serverName.split("/")[0];
         } else {
            contextPath = IOSProfileConfigHandler.getContextPath();
         }

         String appCatalog_URL = protocol
            + "://"
            + (serverName == null ? IOSProfileConfigHandler.getServerName() : serverName)
            + ":"
            + (port == null ? Integer.toString(currentPort) : port)
            + contextPath;
         if (!isExternalMDM && FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
            appCatalog_URL = ClusterUtil.getClusterParam("BALANCER_ACCESS_URL", appCatalog_URL);
         }

         return appCatalog_URL;
      } catch (Exception var9) {
         out.log(Level.INFO, "Exception occured at getURL " + var9.getMessage());
         return null;
      }
   }

   public static JSONObject sendMailUsers(JSONArray usrArr, String domainName, ADSResourceBundle rb) throws Exception {
      return sendMailUsers(usrArr, domainName, new JSONObject(), rb);
   }

   public static JSONObject sendMailUsers(JSONArray usrArr, String domainName, JSONObject params, ADSResourceBundle rb) throws Exception {
      JSONObject sendMailResponse = new JSONObject();
      JSONArray jArr = new JSONArray();
      JSONObject mailSettings = MailHandler.getMailSettings();
      if (mailSettings != null && mailSettings.length() != 0) {
         String fromMailId = mailSettings.optString("FROM_MAIL_ID", null);
         if (fromMailId != null && fromMailId.length() != 0) {
            String mdmServerUrl = getUrl(0);
            String subject = rb.getString("ads.configuration.mdm.deviceenrollment.subject.val");
            String content = rb.getString("ads.configuration.mdm.deviceenrollment.content.val");
            Boolean enableHtmlFormat = mailSettings.getBoolean("ENABLE_HTML_FORMAT");
            if (enableHtmlFormat) {
               content = rb.getString("ads.configuration.mdm.deviceenrollment.content.val_html");
            }

            content = MessageFormat.format(content, "{0}", "{1}", "{2}");
            int successCount = 0;

            for (int i = 0; i < usrArr.length(); i++) {
               JSONObject usrObj = usrArr.getJSONObject(i);
               JSONObject mailProps = new JSONObject();
               String userName = (String)usrObj.get("USER_NAME");
               String objectGUID = (String)usrObj.get("OBJECT_GUID");
               String userContent = MessageFormat.format(content, userName, mdmServerUrl, mdmServerUrl);
               mailProps.put("TO_ADDRESSES", usrObj.get("E_MAIL"));
               mailProps.put("SUBJECT", subject);
               mailProps.put("MESSAGE", userContent);
               mailProps.put("FROM_MAIL_ID", fromMailId);
               mailProps.put("DOMAIN_NAME", domainName);
               mailProps.put("FEATURE_NAME", params.optString("FEATURE_NAME"));
               mailProps.put("SCHEDULE_NAME", params.optString("SCHEDULE_NAME"));
               mailProps.put("NAME", userName);
               mailProps.put("OBJECT_GUID", objectGUID);
               mailProps.put("NOTIFICATION_TYPE", "MAIL");
               JSONObject mailStatus = safeSendMail(mailProps, rb);
               boolean isSuccess = (Boolean)mailStatus.get("status");
               if (isSuccess) {
                  successCount++;
                  jArr.put(usrObj);
                  usrObj.put("STATUS_MESSAGE", "ads.configuration.mdm.users.notified");
               } else {
                  jArr.put(usrObj);
                  usrObj.put("STATUS_MESSAGE", (String)mailStatus.get("error"));
               }
            }

            sendMailResponse.put("USER_MAIL_STATUS", jArr);
            sendMailResponse.put("SUCCESS_COUNT", successCount);
            return sendMailResponse;
         } else {
            sendMailResponse.put("error", "ads.configuration.mdm.pushmanager_settings.notification_status.incorrect_from_id");
            return sendMailResponse;
         }
      } else {
         sendMailResponse.put("error", "ads.configuration.mdm.pushmanager_settings.notification_status.mail_settings.not_configured");
         return sendMailResponse;
      }
   }

   public static JSONObject safeSendMail(JSONObject mailProps, ADSResourceBundle rb) {
      String toMailID = null;
      JSONObject status = new JSONObject();
      JSONObject auditProps = new JSONObject(mailProps.toString());

      try {
         if (auditInterface == null) {
            auditInterface = ADSObjectBuilder.getInstance().getAuditImpl();
         }

         toMailID = (String)mailProps.get("TO_ADDRESSES");
         String[] toMailIDs = ((String)mailProps.get("TO_ADDRESSES")).split(",");
         Boolean notifyAll = "true".equals(CommonUtil.getProductParamValue("NOTIFY_SECONDARY"));
         if (!notifyAll) {
            toMailID = getFirstValidMailID(toMailIDs);
            mailProps.put("TO_ADDRESSES", toMailID);
            MailAction.sendMail(mailProps, rb);
            auditInterface.updateAuditDetails(auditProps.optString("FEATURE_NAME"), null, auditProps);
         } else {
            for (int i = 0; i < toMailIDs.length; i++) {
               String mail = toMailIDs[i];
               if (!isValidMailID(mail)) {
                  status.put("error", "ads.admin.server_settings.mail_settings_excep.invalid_mail");
                  status.put("status", false);
                  auditProps.put("error", status);
                  auditInterface.updateAuditDetails(auditProps.optString("FEATURE_NAME"), null, auditProps);
                  return status;
               }

               mailProps.put("TO_ADDRESSES", mail);
               MailAction.sendMail(mailProps, rb);
               auditProps.put("STATUS", true);
               auditInterface.updateAuditDetails(auditProps.optString("FEATURE_NAME"), null, auditProps);
            }
         }

         status.put("status", true);
      } catch (Exception var10) {
         Exception e = var10;

         try {
            status.put("error", e.getMessage());
            status.put("status", false);
            auditProps.put("error", status);
            auditInterface.updateAuditDetails(auditProps.optString("FEATURE_NAME"), null, auditProps);
         } catch (Exception var9) {
            out.log(Level.WARNING, var9.getMessage());
         }

         out.log(Level.WARNING, var10.getMessage());
      }

      return status;
   }

   public static String getFirstValidMailID(String[] toMailIDs) {
      try {
         for (int i = 0; i < toMailIDs.length; i++) {
            String mail = toMailIDs[i];
            if (isValidMailID(mail)) {
               return mail;
            }
         }
      } catch (Exception var3) {
         out.log(Level.WARNING, "Exception occured at getFirstValidMailID, while getting first valid mail ID from " + toMailIDs);
      }

      return toMailIDs[0];
   }

   public static Boolean isValidMailID(String mail) {
      return mail.contains("@") && mail.contains(".") && mail.length() > mail.lastIndexOf(46) + 1 && mail.lastIndexOf(46) > mail.lastIndexOf(64) ? true : false;
   }

   public static Boolean getManagedAppConfigStatus() {
      try {
         DataObject mpmPropDO = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         if (!mpmPropDO.isEmpty()) {
            Row mpmPropRow = mpmPropDO.getFirstRow("ADSMPMProperties");
            return (Boolean)mpmPropRow.get("MANAGED_APP_CONFIG");
         }
      } catch (Exception var2) {
         out.log(Level.WARNING, var2.getMessage());
      }

      return false;
   }

   public static void enabledManagedAppConfigStatus(boolean enableFlag) {
      try {
         DataObject mpmPropDO = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         if (!mpmPropDO.isEmpty()) {
            Row mpmPropRow = mpmPropDO.getFirstRow("ADSMPMProperties");
            mpmPropRow.set("MANAGED_APP_CONFIG", enableFlag);
            mpmPropDO.updateRow(mpmPropRow);
            CommonUtil.getPersistence(new boolean[0]).update(mpmPropDO);
         }
      } catch (Exception var3) {
         out.log(Level.WARNING, var3.getMessage());
      }
   }

   public static JSONObject getMPMProperties() {
      JSONObject mpmProps = null;

      try {
         String[] columns = new String[]{"DNS_NAME", "PORT", "MANAGED_APP_CONFIG"};
         DataObject mpmPropDO = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         if (!mpmPropDO.isEmpty()) {
            mpmProps = new JSONObject();
            Row mpmPropRow = mpmPropDO.getFirstRow("ADSMPMProperties");

            for (int i = 0; i < columns.length; i++) {
               mpmProps.put(columns[i], mpmPropRow.get(columns[i]));
            }
         }
      } catch (Exception var5) {
         out.log(Level.WARNING, var5.getMessage());
      }

      return mpmProps;
   }

   public static void addNotificationAudit(JSONObject notifRes, String mdmUserToken) {
      try {
         String reason = notifRes.optString("reason");
         if (reason.equals("ads.installation.mdm.pushmanager_settings.profile_limit.reached")
            || reason.equals("ads.installation.mdm.pushmanager_settings.otp_auth.invalid")) {
            if (reason.equals("ads.installation.mdm.pushmanager_settings.otp_auth.invalid")) {
               notifRes.put("reason", "ads.configuration.mdm.users.otp_expired");
            } else {
               notifRes.put("reason", "ads.configuration.mdm.users.max_limit_reached");
            }

            DeviceHandler.addNotificationAudit(notifRes, mdmUserToken);
         }
      } catch (Exception var3) {
         out.log(Level.WARNING, var3.getMessage());
      }
   }
}
