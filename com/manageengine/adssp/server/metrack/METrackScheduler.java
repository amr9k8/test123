package com.manageengine.adssp.server.metrack;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.GroupByClause;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.manageengine.ads.fw.authentication.smartcard.SmartCardHandler;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.license.LicenseManager;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.ApplicationHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.mdm.DeviceHandler;
import com.manageengine.ads.fw.mobile.pushnotification.PNEnrollmentHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.ppe.PPEHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.idmf.fw.conditionalaccess.configuration.CAPConfigHandler;
import com.me.tools.upload.Response;
import com.me.tools.zcutil.ApplicationData;
import com.me.tools.zcutil.ZCDataHandler;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.Vector;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class METrackScheduler implements ZCDataHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static Response recentResponse = null;

   public ApplicationData uploadData() {
      ApplicationData appData = new ApplicationData();

      try {
         out.log(Level.INFO, "METrack UploadData Invoked");
         appData.addRecords("inputload", getUploadedData());
         appData.addRecords("inputClientVSPushNotification", getNotificationAuditData());
         appData.addRecords("inputClientVSEntity", METrackHandler.getConfiguredIAMApps());
         appData.addRecords("inputClientVSLocale", METrackHandler.getConfiguredLocales());
         appData.addRecords("inputrumaudit", METrackHandler.rumAudit());
         appData.addRecords("inputClientVsPolicyConfig", getPolicyConfigData());
         appData.addRecords("input_Self_Service_Actions", getSelfServiceActionAuditData());
         appData.addRecords("inputUploadFormExtended1", getExtendedForm1Details());
         appData.addRecords("inputConditionalAccess", getConditionalAccessConfigData());
         appData.addRecords("input_MFA_CONFIGURATION", METrackHandler.getMFAConfigData());
         appData.addRecords("input_MFA_USAGE", METrackHandler.getMFAUsageData());
         appData.addRecords("input_MFA_SETTINGS", METrackHandler.getMFASettingsData());
      } catch (Exception var3) {
         out.log(Level.SEVERE, var3.getMessage());
      }

      return appData;
   }

   public Response getRecentResponse() {
      return recentResponse;
   }

   public void setResponse(Response response) {
      recentResponse = response;
   }

   public Properties getInstallationDetails() {
      return null;
   }

   public void uploadODData(long var1) {
   }

   public int getProductVersion() {
      return Integer.parseInt(CommonUtil.getBuildNumber());
   }

   public String getMultiQueryFile() {
      return null;
   }

   private static Vector getUploadedData() {
      Vector<Properties> uploadedData = null;

      try {
         Properties pro = new Properties();
         setBuildDetails(pro);
         setAuditData(pro);
         setAccessData(pro);
         setDomainData(pro);
         setVPNConfigCount(pro);
         setTechnicianData(pro);
         setWFData(pro);
         setGSData(pro);
         setSynAgentData(pro);
         setEnrollCountData(pro);
         setLicenseData(pro);
         setManualLinkData(pro);
         setSmartCardData(pro);
         setHAData(pro);
         setWindowsLogonTFAData(pro);
         METrackHandler.setGINAInstallCount(pro);
         METrackHandler.setUnrestrictSchedulerData(pro);
         uploadedData = new Vector<>();
         uploadedData.add(pro);
         out.log(Level.INFO, "Uploaded Data " + uploadedData);
      } catch (Exception var2) {
         out.log(Level.SEVERE, var2.getMessage());
      }

      return uploadedData;
   }

   private static void setLoadBalancingData(Properties prop) {
      prop.put("LOAD_BALANCING", ClusterUtil.getMETrackAudit());
      prop.put("LOAD_BALANCING_NODES", ClusterUtil.getAllNodeDetails().size());
   }

   private static void setBuildDetails(Properties pro) {
      try {
         pro.put("BUILD_NO", CommonUtil.getBuildNumber());
         pro.put("IS_FREE_TOOL", System.getProperty("freeTool") != null ? "1" : "0");
         String reg_mail = ADSSPPersUtil.getSyMParameter("FREE_TOOL_REG_MAIL");
         String regMailData = getDomainFromEmail(reg_mail);
         pro.put("FREE_TOOL_REG_MAIL", regMailData != null ? regMailData : "Not Registered");
         pro.put("PRODUCT_ARCHITECTURE", CommonUtil.getBuildArchitecture());
      } catch (Exception var3) {
         out.log(Level.SEVERE, var3.getMessage());
      }
   }

   private static void setAuditData(Properties pro) {
      try {
         if (ReportUtil.isAuditTableExist("SSPSTEMailAudit")) {
            int pwdExpiryNotification = METrackHandler.getCount(
               new String[]{"ACTION_NAME"},
               new String[]{"adssp.reports.audit_report.notification_delivery_report.password_expire_notificaiton"},
               "SSPSTEMailAudit"
            );
            int accExpiryNotification = METrackHandler.getCount(
               new String[]{"ACTION_NAME"},
               new String[]{"adssp.reports.audit_report.notification_delivery_report.account_expire_notificaiton"},
               "SSPSTEMailAudit"
            );
            pro.put("Password_Expiry_Notification", Integer.toString(pwdExpiryNotification));
            pro.put("Account_Expiry_Notification", Integer.toString(accExpiryNotification));
         }
      } catch (Exception var3) {
         out.log(Level.SEVERE, var3.getMessage());
      }
   }

   private static void setAccessData(Properties pro) {
      try {
         Long peopleFinder = METrackHandler.getUrlCount("EmployeeSearch.cc?actionId=Search") + METrackHandler.getUrlCount("ServletAPI/DirSearch/initSearch");
         Long orgChart = METrackHandler.getUrlCount("OrganizationChart.cc")
            + METrackHandler.getUrlCount("ServletAPI/DirSearch/organizationChart/getAllManagers");
         Long myGroup = METrackHandler.getUrlCount("SelfGroupSubscribe.do?selectedTab=MyGroup")
            + METrackHandler.getUrlCount("ServletAPI/selfService/MyGroups/getGroups");
         Long mAppAccessCount = METrackHandler.getUrlCount("m/home");
         Long nAppAndroidAccessCount = METrackHandler.getUrlCount("RestAPI/AuthenticationAPI?PRODUCT_NAME=ADSSP&operation=homeProps&PROVIDER_NAME=android");
         Long nAppIOSAccessCount = METrackHandler.getUrlCount("RestAPI/AuthenticationAPI?PRODUCT_NAME=ADSSP&operation=homeProps&PROVIDER_NAME=ios");
         Long nAppIOSAccessCount1 = METrackHandler.getUrlCount(
            "RestAPI/AuthenticationAPI?PRODUCT_NAME=ManageEngineADSelfServicePlus&operation=homeProps&PROVIDER_NAME=ios"
         );
         pro.put("Employee_Search", Long.toString(peopleFinder));
         pro.put("Org_Chart", Long.toString(orgChart));
         pro.put("MApp_AccessCount", Long.toString(mAppAccessCount));
         pro.put("NApp_Android_AccessCount", Long.toString(nAppAndroidAccessCount));
         pro.put("NApp_IOS_AccessCount", Long.toString(nAppIOSAccessCount + nAppIOSAccessCount1));
         pro.put("GROUP_SUB", Long.toString(myGroup));
      } catch (Exception var8) {
         out.log(Level.SEVERE, var8.getMessage());
      }
   }

   private static void setDomainData(Properties pro) {
      try {
         ArrayList domainList = DomainHandler.getDomainList(false);
         int noOfDomains = domainList.size();
         if (noOfDomains > 0) {
            int noOfUsers = 0;
            int noOfComp = 0;

            for (int i = 0; i < noOfDomains; i++) {
               String domainName = (String)((Properties)domainList.get(i)).get("DOMAIN_NAME");
               int userCount = DomainHandler.getDomainUsersCount(domainName);
               noOfUsers += userCount;
               int compCount = DomainHandler.getDomainComputersCount(domainName);
               noOfComp += compCount;
            }

            pro.put("NO_OF_USERS", Integer.toString(noOfUsers));
            pro.put("NO_OF_DOMAINS", Integer.toString(noOfDomains));
            pro.put("NO_OF_COMP", Integer.toString(noOfComp));
         }
      } catch (Exception var9) {
         out.log(Level.SEVERE, var9.getMessage());
      }
   }

   private static void setTechnicianData(Properties pro) {
      try {
         int techCount = METrackHandler.getTechnicianCount("Operator", false);
         pro.put("PRODUCT_OPERATOR", techCount);
         techCount = METrackHandler.getTechnicianCount("Super Admin", false);
         pro.put("PRODUCT_SUPER_ADMIN", techCount);
         techCount = METrackHandler.getTechnicianCount("Operator", true);
         pro.put("DOMAIN_OPERATOR", techCount);
         techCount = METrackHandler.getTechnicianCount("Super Admin", true);
         pro.put("DOMAIN_SUPER_ADMIN", techCount);
      } catch (Exception var2) {
         out.log(Level.SEVERE, var2.getMessage());
      }
   }

   private static void setWFData(Properties prop) {
      try {
         Criteria wfSubCrit = new Criteria(Column.getColumn("SSPWFAllRequests", "SUBJECT"), "*Group*", 2);
         int noOfWFSubRequest = DBUtil.getRowsCount("SSPWFAllRequests", wfSubCrit);
         prop.put("WF_GROUP_SUBSCRIPTION", noOfWFSubRequest);
         Criteria wfModCrit = new Criteria(Column.getColumn("SSPWFAllRequests", "SUBJECT"), "*Modify*", 2);
         int noOfWFModRequest = DBUtil.getRowsCount("SSPWFAllRequests", wfModCrit);
         prop.put("WF_SELF_UPDATE", noOfWFModRequest);
         Criteria wfUnlockCrit = new Criteria(Column.getColumn("SSPWFAllRequests", "SUBJECT"), "*Unlock*", 2);
         int noOfWFUnlockRequest = DBUtil.getRowsCount("SSPWFAllRequests", wfUnlockCrit);
         prop.put("WF_UNLOCK_ACCOUNT", noOfWFUnlockRequest);
         Criteria wfResetCrit = new Criteria(Column.getColumn("SSPWFAllRequests", "SUBJECT"), "*Reset*", 2);
         int noOfWFResetRequest = DBUtil.getRowsCount("SSPWFAllRequests", wfResetCrit);
         prop.put("WF_RESET_PASSWORD", noOfWFResetRequest);
         String wfEnabled = DBUtil.getRowsCount("SSPWFConfiguration", null) > 0 ? "Enabled" : "-";
         prop.put("WF_ENABLED", wfEnabled);
      } catch (Exception var10) {
         out.log(Level.SEVERE, var10.getMessage());
      }
   }

   private static void setGSData(Properties pro) {
      try {
         int groupSubConf = DBUtil.getRowsCount("SSPGroupSubscriptions");
         pro.put("GS_CONFIGURED", groupSubConf);
      } catch (Exception var2) {
         out.log(Level.SEVERE, var2.getMessage());
      }
   }

   private static void setSynAgentData(Properties pro) {
      try {
         int noOfSynAgent = DBUtil.getRowsCount("ADSAgentDetails");
         pro.put("PS_AGENT_COUNT", noOfSynAgent);
      } catch (Exception var2) {
         out.log(Level.SEVERE, var2.getMessage());
      }
   }

   private static void setEnrollCountData(Properties pro) {
      try {
         int noOFEnrolledADUsers = METrackHandler.getEnrolledUserCount(
            new String[]{"REGISTRATION_STATUS"}, new String[]{"1"}, "SSPUserPropertyMap", "localusers.domain", false
         );
         int noOFEnrolledLocalUsers = METrackHandler.getEnrolledUserCount(
            new String[]{"REGISTRATION_STATUS"}, new String[]{"1"}, "SSPUserPropertyMap", "localusers.domain", true
         );
         pro.put("ENROLLED_USERS", noOFEnrolledADUsers);
         pro.put("LOCAL_USER_ENROLLED_COUNT", noOFEnrolledLocalUsers);
      } catch (Exception var3) {
         out.log(Level.SEVERE, var3.getMessage());
      }
   }

   private static void setLicenseData(Properties pro) {
      try {
         Criteria licensedUserCriteria = new Criteria(new Column("AaaLogin", "DOMAINNAME"), "localusers.domain", 1);
         int noOfLicensedADUsers = DBUtil.getRowsCount("AaaLogin", licensedUserCriteria);
         pro.put("AAA_COUNT", noOfLicensedADUsers);
         licensedUserCriteria = new Criteria(new Column("AaaLogin", "DOMAINNAME"), "localusers.domain", 0);
         int noOfLicensedLocalUsers = DBUtil.getRowsCount("AaaLogin", licensedUserCriteria);
         pro.put("LOCAL_USER_LICENSED_COUNT", noOfLicensedLocalUsers);
         JSONObject licenseDetails = LicenseManager.getLicenseDetails();
         String customerMail = getDomainFromEmail(licenseDetails.optString("LICENSE_MAIL_ID"));
         pro.put("CUSTOMER_EMAIL", customerMail != null ? customerMail : "");
      } catch (Exception var6) {
         out.log(Level.SEVERE, var6.getMessage());
      }
   }

   private static void setManualLinkData(Properties pro) {
      try {
         int noOfManualLinkAcc = DBUtil.getRowsCount("SSPPSLinkedAccounts", null);
         pro.put("MANUAL_LINKED_ACCOUNTS", noOfManualLinkAcc);
      } catch (Exception var2) {
         out.log(Level.SEVERE, var2.getMessage());
      }
   }

   private static void setSmartCardData(Properties pro) {
      try {
         pro.put("IS_SMART_CARD_ENABLED", SmartCardHandler.isSmartCardEnabled());
      } catch (Exception var2) {
         out.log(Level.SEVERE, var2.getMessage());
      }
   }

   private static void setHAData(Properties pro) {
      try {
         pro.put("IS_HA_ENABLED", HAHandler.isHAEnabled());
      } catch (Exception var2) {
         out.log(Level.SEVERE, var2.getMessage());
      }
   }

   private static void setWindowsLogonTFAData(Properties pro) {
      try {
         pro.put("WIN_TFA", MFAConfigurationHandler.isMFAEnabledForAnyPolicy("LOGON", "MACHINE", null));
         Long winTfaAttempts = METrackHandler.getUrlCount("authorization.do?isWinLogTFA=true");
         Long macTfaAttempts = METrackHandler.getUrlCount("authorization.do?isMACLogonTFA=true");
         Long linuxTfaAttempts = METrackHandler.getUrlCount("authorization.do?isLinuxLogonTFA=true");
         pro.put("WIN_TFA_ATTEMPTS", Long.toString(winTfaAttempts));
         pro.put("MAC_TFA_ATTEMPTS", Long.toString(macTfaAttempts));
         pro.put("LINUX_TFA_ATTEMPTS", Long.toString(linuxTfaAttempts));
      } catch (Exception var4) {
         out.log(Level.SEVERE, var4.getMessage());
      }
   }

   private static Vector<Properties> getNotificationAuditData() {
      Vector<Properties> record = new Vector<>();
      Properties pro = new Properties();

      try {
         if (ReportUtil.isAuditTableExist("SSPNotificationAudit")) {
            int androidEnrollPN = METrackHandler.getCount(
               new String[]{"NOTIFICATION_TYPE", "ACTION_NAME"},
               new String[]{
                  "adssp.reports.audit_report.notification_delivery_report.android.push_notification",
                  "adssp.reports.audit_report.notification_delivery_report.enrollment_notificaiton"
               },
               "SSPNotificationAudit"
            );
            int iosEnrollPN = METrackHandler.getCount(
               new String[]{"NOTIFICATION_TYPE", "ACTION_NAME"},
               new String[]{
                  "adssp.reports.audit_report.notification_delivery_report.ios.push_notification",
                  "adssp.reports.audit_report.notification_delivery_report.enrollment_notificaiton"
               },
               "SSPNotificationAudit"
            );
            int mail = METrackHandler.getCount(
               new String[]{"NOTIFICATION_TYPE"}, new String[]{"adssp.reports.audit_report.notification_delivery_report.mail"}, "SSPNotificationAudit"
            );
            int sms = METrackHandler.getCount(
               new String[]{"NOTIFICATION_TYPE"}, new String[]{"adssp.reports.audit_report.notification_delivery_report.sms"}, "SSPNotificationAudit"
            );
            int iOSPush = METrackHandler.getCount(
               new String[]{"NOTIFICATION_TYPE"},
               new String[]{"adssp.reports.audit_report.notification_delivery_report.ios.push_notification"},
               "SSPNotificationAudit"
            );
            int androidPush = METrackHandler.getCount(
               new String[]{"NOTIFICATION_TYPE"},
               new String[]{"adssp.reports.audit_report.notification_delivery_report.android.push_notification"},
               "SSPNotificationAudit"
            );
            int push = iOSPush + androidPush;
            pro.put("MAIL_NOTIFICATIONS", Integer.toString(mail));
            pro.put("SMS_NOTIFICATIONS", Integer.toString(sms));
            pro.put("PUSH_NOTIFICATIONS", Integer.toString(push));
            pro.put("Android_PN_For_Enrollment", Integer.toString(androidEnrollPN));
            pro.put("IOS_PN_For_Enrollment", Integer.toString(iosEnrollPN));
         }

         if (ReportUtil.isAuditTableExist("SSPSTEMailAudit")) {
            int androidPwdPN = METrackHandler.getCount(
               new String[]{"NOTIFICATION_TYPE", "ACTION_NAME"},
               new String[]{
                  "adssp.reports.audit_report.notification_delivery_report.android.push_notification",
                  "adssp.reports.audit_report.notification_delivery_report.password_expire_notificaiton"
               },
               "SSPSTEMailAudit"
            );
            int androidAccountExpiryPN = METrackHandler.getCount(
               new String[]{"NOTIFICATION_TYPE", "ACTION_NAME"},
               new String[]{
                  "adssp.reports.audit_report.notification_delivery_report.android.push_notification",
                  "adssp.reports.audit_report.notification_delivery_report.account_expire_notificaiton"
               },
               "SSPSTEMailAudit"
            );
            int iosPwdPN = METrackHandler.getCount(
               new String[]{"NOTIFICATION_TYPE", "ACTION_NAME"},
               new String[]{
                  "adssp.reports.audit_report.notification_delivery_report.ios.push_notification",
                  "adssp.reports.audit_report.notification_delivery_report.password_expire_notificaiton"
               },
               "SSPSTEMailAudit"
            );
            int iosAccountExpiryPN = METrackHandler.getCount(
               new String[]{"NOTIFICATION_TYPE", "ACTION_NAME"},
               new String[]{
                  "adssp.reports.audit_report.notification_delivery_report.ios.push_notification",
                  "adssp.reports.audit_report.notification_delivery_report.account_expire_notificaiton"
               },
               "SSPSTEMailAudit"
            );
            pro.put("Android_PN_For_PasswordExpiry", Integer.toString(androidPwdPN));
            pro.put("Android_PN_For_AccountExpiry", Integer.toString(androidAccountExpiryPN));
            pro.put("IOS_PN_For_PasswordExpiry", Integer.toString(iosPwdPN));
            pro.put("IOS_PN_For_AccountExpiry", Integer.toString(iosAccountExpiryPN));
         }

         int conAndroidDevices = PNEnrollmentHandler.getPushRegisteredDeviceCount("ANDROID");
         int conIOSDevices = PNEnrollmentHandler.getPushRegisteredDeviceCount("IOS");
         pro.put("Android_PN_Enabled", Integer.toString(conAndroidDevices));
         pro.put("IOS_PN_Enabled", Integer.toString(conIOSDevices));
         pro.put("MDM_CONFIGURED_DEVICES", Integer.toString(DeviceHandler.getRecordCount(null, "ADSMPMEnrolledDevices")));
         pro.put("MDM_APP_INSTALLED_COUNT", Integer.toString(ApplicationHandler.getAppInstalledCount()));
         pro.put("MDM_AUDIT_COUNT", Integer.toString(ApplicationHandler.getTotalAudits()));
      } catch (Exception var9) {
         out.log(Level.SEVERE, var9.getMessage());
      }

      if (pro.size() > 0) {
         record.add(pro);
      }

      out.log(Level.INFO, "Notification Data " + record);
      return record;
   }

   private static Vector<Properties> getPolicyConfigData() {
      Vector<Properties> pcrecord = new Vector<>();
      Properties prop = new Properties();

      try {
         Long technicianPolicyId = PolicyHandler.getTechnicianPolicyID();
         int noOfPolicies = DBUtil.getRowsCount(
            "PolicyConfiguration", new Criteria(Column.getColumn("PolicyConfiguration", "POLICY_ID"), technicianPolicyId, 1, false)
         );
         prop.put("NO_OF_POLICY", noOfPolicies);
         String custScriptStatus = METrackHandler.getCount(new String[]{"IS_ENABLED"}, new String[]{"1"}, "SSPCustomScript") > 0 ? "Enabled" : "-";
         prop.put("CUSTOM_SCRIPT", custScriptStatus);
         String enforcePwdHistStatus = METrackHandler.getCount(new String[]{"ENFORCE_PWD_HIS"}, new String[]{"1"}, "SSPSecurity") > 0 ? "Enabled" : "-";
         prop.put("ENFORCE_PWD_HISTORY", enforcePwdHistStatus);
         prop.put("IS_NOTIFY_ADMIN_MANAGER_ENABLED", METrackHandler.isNotifyAdminManagerUsed());
         prop.put("IS_NOTIFY_ADMIN_MANAGER_FAILURE_NOTIFICATION_ENABLED", METrackHandler.isNotifyAdminManagerFailureUsed());
         String ppeEnabled = PPEHandler.getEnforcedPolicyCount() > 0 ? "Enabled" : "-";
         prop.put("PPE_ENABLED", ppeEnabled);
         String ppeEnabledInGina = PPEHandler.getEnforcedInGinaPolicyCount() > 0 ? "Enabled" : "-";
         prop.put("PPE_GINA", ppeEnabledInGina);
         String ppeShowPolicy = PPEHandler.getShowPolicyEnabledCount() > 0 ? "Enabled" : "-";
         prop.put("PPE_WEB", ppeShowPolicy);
         String ppePwdHistory = PPEHandler.getPasswordHistoryEnabledCount() > 0 ? "Enabled" : "-";
         prop.put("PPE_PWD_HISTORY", ppePwdHistory);
         prop.put("SECONDARY_ATTRIBUTES", METrackHandler.getSecAttributes());
         METrackHandler.setMultiFactorAuthenticators(prop);
         prop.put("HIBP_INTEGRATED", Boolean.valueOf(ADSSPPersUtil.getSyMParameter("HIBP")));
         prop.put("PPE_WIN_DIALOGUE", (Boolean)DBUtil.getColumnValue("SSPASCustomValues", "PPE_POPUP", (Criteria)null));
         prop.put("RESET_PASSWORD_NOTIFICATION_ENABLED", METrackHandler.geEnabledNotificationModes(Arrays.asList(1L, 6L, 10L)));
         prop.put("UNLOCK_ACCOUNT_NOTIFICATION_ENABLED", METrackHandler.geEnabledNotificationModes(Arrays.asList(2L, 7L, 11L)));
         prop.put("CHANGE_PASSWORD_NOTIFICATION_ENABLED", METrackHandler.geEnabledNotificationModes(Arrays.asList(3L, 8L, 12L)));
         prop.put("ENROLMENT_NOTIFICATION_ENABLED", METrackHandler.geEnabledNotificationModes(Arrays.asList(13L, 14L, 19L)));
         prop.put("SELF_UPDATE_NOTIFICATION_ENABLED", METrackHandler.geEnabledNotificationModes(Arrays.asList(15L, 16L)));
         prop.put("BLOCKED_USER_NOTIFICATION_ENABLED", METrackHandler.geEnabledNotificationModes(Arrays.asList(17L, 18L, 20L)));
         pcrecord.add(prop);
         out.log(Level.INFO, "Uploading getPolicyConfigData : " + pcrecord);
      } catch (Exception var10) {
         out.log(Level.SEVERE, "Error at getPolicyConfigData : " + var10.getMessage());
      }

      return pcrecord;
   }

   private static Vector getSelfServiceActionAuditData() {
      Vector uploadedData = null;

      try {
         Properties pro = new Properties();
         setSelfServiceAuditData(pro);
         Long myGroupSubscription = METrackHandler.getUrlCount("SelfGroupSubscribe.do?methodToCall=subscribe&operation=Subscribe")
            + METrackHandler.getUrlCount("ServletAPI/selfService/MyGroups/subscribe");
         Long myGroupUnSubscription = METrackHandler.getUrlCount("SelfGroupSubscribe.do?methodToCall=subscribe&operation=UnSubscribe")
            + METrackHandler.getUrlCount("ServletAPI/selfService/MyGroups/unsubscribe");
         pro.put("GS_SUBSCRIPTION", Long.toString(myGroupSubscription));
         pro.put("GS_UNSUBSCRIPTION", Long.toString(myGroupUnSubscription));
         uploadedData = new Vector();
         uploadedData.add(pro);
      } catch (Exception var4) {
         out.log(Level.SEVERE, var4.getMessage());
      }

      return uploadedData;
   }

   private static void setSelfServiceAuditData(Properties pro) {
      try {
         if (ReportUtil.isAuditTableExist("SSPAudit")) {
            int WRCount = METrackHandler.getCount(new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"WebPage", "audit.action.reset_pwd"}, "SSPAudit");
            int WUCount = METrackHandler.getCount(new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"WebPage", "audit.action.unlocked"}, "SSPAudit");
            int changePwd = METrackHandler.getCount(new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"WebPage", "audit.action.change_pwd"}, "SSPAudit");
            int MAppUACount = METrackHandler.getCount(new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"MApp", "audit.action.unlocked"}, "SSPAudit");
            int MAppRPCount = METrackHandler.getCount(new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"MApp", "audit.action.reset_pwd"}, "SSPAudit");
            int MAppCPCount = METrackHandler.getCount(new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"MApp", "audit.action.change_pwd"}, "SSPAudit");
            int NAppAndroidUACount = METrackHandler.getCount(
               new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"NApp_Android", "audit.action.unlocked"}, "SSPAudit"
            );
            int NAppAndroidRPCount = METrackHandler.getCount(
               new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"NApp_Android", "audit.action.reset_pwd"}, "SSPAudit"
            );
            int NAppAndroidCPCount = METrackHandler.getCount(
               new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"NApp_Android", "audit.action.change_pwd"}, "SSPAudit"
            );
            int NAppIOSUACount = METrackHandler.getCount(new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"NApp_IOS", "audit.action.unlocked"}, "SSPAudit");
            int NAppIOSRPCount = METrackHandler.getCount(new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"NApp_IOS", "audit.action.reset_pwd"}, "SSPAudit");
            int NAppIOSCPCount = METrackHandler.getCount(new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"NApp_IOS", "audit.action.change_pwd"}, "SSPAudit");
            int GRCount = METrackHandler.getCount(new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"GINA", "audit.action.reset_pwd"}, "SSPAudit");
            int GUCount = METrackHandler.getCount(new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"GINA", "audit.action.unlocked"}, "SSPAudit");
            int MacRCount = METrackHandler.getCount(new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"MAC", "audit.action.reset_pwd"}, "SSPAudit");
            int MacUCount = METrackHandler.getCount(new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"MAC", "audit.action.unlocked"}, "SSPAudit");
            int linuxRPCount = METrackHandler.getCount(new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"Linux", "audit.action.reset_pwd"}, "SSPAudit");
            int linuxUACount = METrackHandler.getCount(new String[]{"ACCESS_MODE", "TYPE"}, new String[]{"Linux", "audit.action.unlocked"}, "SSPAudit");
            int selfUpdate = METrackHandler.getCount(new String[]{"TYPE"}, new String[]{"audit.action.self_update"}, "SSPAudit");
            int autoResetPwd = METrackHandler.getCount(new String[]{"TYPE"}, new String[]{"audit.action.automatic_reset_pwd"}, "SSPAudit");
            int autoUnlockAccount = METrackHandler.getCount(new String[]{"TYPE"}, new String[]{"audit.action.automatic_unlock"}, "SSPAudit");
            pro.put("WebPageRESET", Integer.toString(WRCount));
            pro.put("WebPageUNLOCK", Integer.toString(WUCount));
            pro.put("Change_Password", Integer.toString(changePwd));
            pro.put("MApp_UA", Integer.toString(MAppUACount));
            pro.put("MApp_RP", Integer.toString(MAppRPCount));
            pro.put("MApp_CP", Integer.toString(MAppCPCount));
            pro.put("NApp_Android_UA", Integer.toString(NAppAndroidUACount));
            pro.put("NApp_Android_RP", Integer.toString(NAppAndroidRPCount));
            pro.put("NApp_Android_CP", Integer.toString(NAppAndroidCPCount));
            pro.put("NApp_IOS_UA", Integer.toString(NAppIOSUACount));
            pro.put("NApp_IOS_RP", Integer.toString(NAppIOSRPCount));
            pro.put("NApp_IOS_CP", Integer.toString(NAppIOSCPCount));
            pro.put("GinaRESET", Integer.toString(GRCount));
            pro.put("GinaUNLOCK", Integer.toString(GUCount));
            pro.put("Mac_RP", Integer.toString(MacRCount));
            pro.put("Mac_UA", Integer.toString(MacUCount));
            pro.put("LINUX_RP", Integer.toString(linuxRPCount));
            pro.put("LINUX_UA", Integer.toString(linuxUACount));
            pro.put("Self_Update", Integer.toString(selfUpdate));
            pro.put("Automatic_Reset", Integer.toString(autoResetPwd));
            pro.put("Automatic_Unlock", Integer.toString(autoUnlockAccount));
         }
      } catch (Exception var22) {
         out.log(Level.SEVERE, var22.getMessage());
      }
   }

   private static void setEnforcerData(Properties pro) {
      pro.put("ENFORCED_POLICIES", Integer.toString(PPEHandler.getEnforcedPolicyCount()));
   }

   private static void setVPNConfigCount(Properties pro) {
      try {
         int noOfVPNConfig = DBUtil.getRowsCount("ADSVPNProviderSettings");
         pro.put("VPN_CONFIG_COUNT", noOfVPNConfig);
      } catch (Exception var2) {
         out.log(Level.SEVERE, var2.getMessage());
      }
   }

   private static Vector getExtendedForm1Details() {
      Vector<Properties> extendedUploadForm1Data = null;

      try {
         Properties pro = new Properties();
         METrackHandler.setCertificateToolDetails(pro);
         METrackHandler.setLangCustomizationDetails(pro);
         METrackHandler.setEmbeddingFeatureDetails(pro);
         METrackHandler.setMobileSettingsDetails(pro);
         METrackHandler.setIntegratedMEProducts(pro);
         METrackHandler.setLogForwarderDetails(pro);
         METrackHandler.setGINAMode(pro);
         setLoadBalancingData(pro);
         setAgentInstallationDetails(pro);
         pro.put("USER_DISCLAIMER", Boolean.valueOf((String)DBUtil.getColumnValue("SystemUtility", "USER_DISCLAIMER_ENABLE_STATUS", (Criteria)null)));
         String ssoAuthType = ADSSPPersUtil.getSyMParameter("SSOAuthType");
         if (ssoAuthType != null && !ssoAuthType.equalsIgnoreCase("")) {
            pro.put("PRODUCT_SSO_AUTH_TYPE", ssoAuthType);
            if (ssoAuthType.equalsIgnoreCase("SAML")) {
               pro.put("SAML_LOGIN_AUTH_NAME", METrackHandler.getIDPSamlAuthName());
            }
         }

         pro.put("DUL_HTML_CUSTOMIZATION", Boolean.valueOf(ADSSPPersUtil.getSyMParameter("CUSTOMIZED_HTML_LOGIN_ENABLED")));
         pro.put("AUDIO_CAPTCHA", Boolean.valueOf(ADSSPPersUtil.getSyMParameter("audioCaptcha")));
         pro.put("DENY_CONCURRENT_LOGIN", Boolean.valueOf(ADSSPPersUtil.getSyMParameter("DENY_CONCURRENT_LOGIN")));
         Properties productDetails = LicenseUtil.getProductDetails();
         pro.put("IS_ZMONIT_SETUP", productDetails.getProperty("product.rebranding_enabled", "false"));
         extendedUploadForm1Data = new Vector<>();
         extendedUploadForm1Data.add(pro);
         out.log(Level.INFO, "Extended form upload " + extendedUploadForm1Data);
      } catch (Exception var4) {
         out.log(Level.SEVERE, var4.getMessage());
      }

      return extendedUploadForm1Data;
   }

   private static String getDomainFromEmail(String mailAddress) {
      if (mailAddress != null) {
         String[] mailIDParts = mailAddress.split("@");
         if (mailIDParts.length > 1) {
            return mailIDParts[1];
         }
      }

      return null;
   }

   private static Vector<Properties> getConditionalAccessConfigData() {
      Vector<Properties> conditionalAccessConfigDetails = CAPConfigHandler.getUsageStatistics();
      Vector<Properties> conditionalAccessConfigData = new Vector<>();
      String[] capColumnsArray = new String[]{
         "STATIC_IP_ENABLED", "PROXY_IP_ENABLED", "VPN_IP_ENABLED", "BUSINESS_HRS_ENABLED", "GEO_LOC_ENABLED", "NTLM_SSO", "PORTAL_ACCESS"
      };

      for (int i = 0; i < conditionalAccessConfigDetails.size(); i++) {
         Properties data = conditionalAccessConfigDetails.get(i);
         if (data.containsKey("PRODUCT_ACCESS_RESTRICTION")) {
            data.put("PORTAL_ACCESS", data.get("PRODUCT_ACCESS_RESTRICTION"));
            data.remove("PRODUCT_ACCESS_RESTRICTION");
         }

         if (data.containsKey("NTLM_AUTH")) {
            data.put("NTLM_SSO", data.get("NTLM_AUTH"));
            data.remove("NTLM_AUTH");
         }

         for (String columnName : capColumnsArray) {
            if (!data.containsKey(columnName)) {
               data.put(columnName, false);
            }
         }

         if (!data.containsKey("DEVICES_COUNT")) {
            data.put("DEVICES_COUNT", 0);
         }

         if (!data.containsKey("PLATFORMS")) {
            data.put("PLATFORMS", "[]");
         }

         if (!data.containsKey("ASSOCIATED_POLICIES")) {
            data.put("ASSOCIATED_POLICIES", 0);
         }

         conditionalAccessConfigData.add(data);
      }

      return conditionalAccessConfigData;
   }

   private static void setAgentInstallationDetails(Properties prop) {
      JSONObject agentData = new JSONObject();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String[] formColumnArray = new String[]{"REMCOM_INST_COUNT", "PAEXEC_INST_COUNT", "WMI_INST_COUNT"};
         HashMap execNameVsColumn = new HashMap();
         execNameVsColumn.put("REMCOM", formColumnArray[0]);
         execNameVsColumn.put("PAExec", formColumnArray[1]);
         execNameVsColumn.put("WMI", formColumnArray[2]);
         SelectQuery query = new SelectQueryImpl(Table.getTable("AgentComputerDetails"));
         Column executorCol = Column.getColumn("ADSAgentRemoteExecutors", "REMOTE_EXECUTOR_NAME");
         ArrayList colList = new ArrayList();
         colList.add(executorCol);
         Column executorCountCol = executorCol.count();
         executorCountCol.setColumnAlias("AGENT_COUNT");
         colList.add(executorCountCol);
         query.addSelectColumns(colList);
         Criteria c = new Criteria(Column.getColumn("AgentComputerDetails", "REMOTE_EXECUTOR_ID"), 0, 5);
         query.setCriteria(c);
         Join join = new Join("AgentComputerDetails", "ADSAgentRemoteExecutors", new String[]{"REMOTE_EXECUTOR_ID"}, new String[]{"REMOTE_EXECUTOR_ID"}, 2);
         query.addJoin(join);
         List groupList = new ArrayList();
         groupList.add(executorCol);
         query.setGroupByClause(new GroupByClause(groupList));
         RelationalAPI relApi = RelationalAPI.getInstance();
         connection = relApi.getConnection();
         dataSet = relApi.executeQuery(query, connection);

         while (dataSet.next()) {
            String executorName = (String)dataSet.getValue("REMOTE_EXECUTOR_NAME");
            agentData.put((String)execNameVsColumn.get(executorName), dataSet.getValue("AGENT_COUNT"));
         }

         for (String column : formColumnArray) {
            if (agentData.opt(column) == null) {
               agentData.put(column, 0);
            }
         }

         prop.put("GINA_INSTALLATION_MODE_USAGE", agentData.toString());
      } catch (Exception var21) {
         out.log(Level.SEVERE, "Exception in setAgentInstallationDetails method :: " + var21.getMessage(), (Throwable)var21);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }
   }
}
