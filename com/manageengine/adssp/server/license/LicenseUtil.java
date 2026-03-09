package com.manageengine.adssp.server.license;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.authentication.EncryptDecrypt;
import com.adventnet.sym.adsm.common.server.reports.LicensedUsersHandler;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.adventnet.taskengine.Scheduler;
import com.adventnet.taskengine.util.PersistenceUtil;
import com.adventnet.tools.prevalent.CMDClass;
import com.adventnet.tools.prevalent.Component;
import com.adventnet.tools.prevalent.DataClass;
import com.adventnet.tools.prevalent.Details;
import com.adventnet.tools.prevalent.InputFileParser;
import com.adventnet.tools.prevalent.User;
import com.adventnet.tools.prevalent.Validation;
import com.adventnet.tools.prevalent.Wield;
import com.manageengine.ads.fw.license.ADSLicenseUtil;
import com.manageengine.ads.fw.license.LicenseHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.sms.SMSHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import org.jgroups.Address;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class LicenseUtil extends ADSLicenseUtil {
   private static Logger logger = Logger.getLogger(LicenseUtil.class.getName());
   private static final String[] PWD_SELF_SERVICE_COMPONENTS = new String[]{"PasswordSelfService", "PasswordSelfServicePro"};
   private static final Double ALLOWED_MINIMIUM_REGISTERED_VERSION = 4.0;
   public static final Double MINIMUM_VERSION = 4.0;
   public static final LinkedHashMap<String, String> LICENSE_VERSION_VS_BUILD_RELEASED = new LinkedHashMap<String, String>() {
      {
         this.put("6.0", "6306");
         this.put("5.0", "6208");
         this.put("4.0", "1000");
      }
   };
   public static final int ONE_MILLION = 1000000;
   public static final int EMFA_FREE_LICENSE_COUNT = 10;
   public static final String LICENSE_WARNING = "LICENSE_WARNING";
   public static final String LICENSE_BUTTON_TEXT = "LICENSE_BUTTON_TEXT";
   public static final String IS_MODULE_LICENSED = "IS_MODULE_LICENSED";
   public static final String ENTERPRISE_ADDON = "EnterpriseEssentials";
   public static final String ENDPOINT_MFA_ADDON = "EndpointMFA";
   public static final String SUPPORT_TYPE = "SupportType";
   public static final String PREMIUM_SUPPORT = "Premium";
   public static final String TYPE = "Type";
   public static final String EXPIRY = "Expiry";
   public static final String COUNTRY = "country";
   public static final int LICENSE_ERR_VALID = 1;
   public static final int LICENSE_ERR_INVALID = -1;
   public static final int LICENSE_ERR_VERSION_INCOMPATIBLE = -2;
   public static final int LICENSE_ERR_PROFESSIONAL_AUTH_ENABLED = -5;
   public static final int LICENSE_ERR_PASSWORDLESS_MFA_ENABLED = -6;
   public static final int LICENSE_ERR_EMFA_PROFESSIONAL_FEATURES_ENABLED = -7;
   public static final long FREE_TOOL = 1L;
   public static final long STANDARD_EDITION = 2L;
   public static final long PROFESSIONAL_EDITION = 4L;
   public static final long ENTERPRISE_EDITION = 8L;
   public static final long FREE_EDITION = 16L;
   public static final long TRAIL_EDITION = 32L;
   private static Properties productDetails = null;

   public static int getUsedSSPRLicenseCount() {
      return LicensedUsersHandler.getUsedSSPRLicenseCount();
   }

   public static int getPurchasedUserCountForSSPR() {
      String userCount = LicenseManager.getInstance().getLicenseProperty("DomainUsers", "NumberOfUsers");
      return userCount != null && !userCount.equalsIgnoreCase("0") ? Integer.parseInt(userCount) : 50;
   }

   public static int getPurchasedUserCountforEMFA() {
      int count = 10;

      try {
         LicenseManager licenseMgr = LicenseManager.getInstance();
         if (licenseMgr.isModuleLicensed("ENDPOINT_MFA")) {
            if (licenseMgr.isTrial() || LicenseManager.isEnterprise()) {
               count = 1000000;
            } else if (!licenseMgr.isFree()) {
               String usersCount = licenseMgr.getLicenseProperty("EndpointMFA", "NumberOfUsers");
               if (StringUtil.isEmpty(usersCount) && Boolean.valueOf(licenseMgr.getLicenseProperty("EndpointMFA", "ALL_FEATURES"))
                  || licenseMgr.getLicenseProductVersion(null) < 5.0 && licenseMgr.isProfessional()) {
                  usersCount = licenseMgr.getLicenseProperty("DomainUsers", "NumberOfUsers");
               }

               count = !StringUtil.isEmpty(usersCount) && !"0".equalsIgnoreCase(usersCount) ? Integer.parseInt(usersCount) : 10;
            }
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "getPurchasedUserCountforEMFA - Exception occured " + var3.getMessage(), (Throwable)var3);
      }

      return count;
   }

   public static int getPurchasedDomains() {
      String count = LicenseManager.getInstance().getLicenseProperty("Domains", "NumberOfDomains");
      return count == null ? 100 : Integer.parseInt(count);
   }

   public static boolean isSSPRUserCountExceeded() throws ADSSPException {
      int usedCount = getUsedSSPRLicenseCount();
      int purchasedCount = getPurchasedUserCountForSSPR();
      if (usedCount >= purchasedCount) {
         logger.log(Level.INFO, "Used License Count :: " + usedCount + " :::: Purchased Count :: " + purchasedCount);
         throw new ADSSPException("adssp.exception.java.license.license_exceeded_contact_admin");
      } else {
         return false;
      }
   }

   public static boolean isUserCountExceededInAllComponent() {
      try {
         return isSSPRUserCountExceeded();
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "isUserCountExceeded : SSPR License limit exceeded hence checking EMFA license count " + var1.getMessage());
         return isEMFAUserCountExceeded();
      }
   }

   public static boolean isUserCountExceeded() throws ADSSPException {
      return isUserCountExceeded(null);
   }

   public static boolean isUserCountExceeded(Integer licenseComponent) throws ADSSPException {
      if (LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0) {
         if (licenseComponent != null && LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId() == licenseComponent) {
            return isEMFAUserCountExceeded();
         } else {
            return licenseComponent != null && licenseComponent == LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId()
               ? isSSPRUserCountExceeded()
               : isUserCountExceededInAllComponent();
         }
      } else {
         return isSSPRUserCountExceeded();
      }
   }

   public static JSONObject getLicenseInfo() {
      JSONObject licenseInfo = null;
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         licenseInfo = new JSONObject();
         int purchaseCountForEMFA = getPurchasedUserCountforEMFA();
         int usedUsersCountForEMFA = LicenseComponentUtil.getUsedLicenseCountForComponent(LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId());
         int purchaseCount = getPurchasedUserCountForSSPR();
         int usedUsersCount = getUsedSSPRLicenseCount();
         int enrollCount = LicensedUsersHandler.getEnrolledUsersCount();
         int unusedUserCount = purchaseCount - usedUsersCount;
         int nonEnrollCount = LicensedUsersHandler.getUserCountFromAAALoginTable() - enrollCount;
         int enrollCountForEMFA = LicenseComponentUtil.getEnrolledUsersCount(LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId());
         int unusedUserCountForEMFA = purchaseCountForEMFA - usedUsersCountForEMFA;
         int nonEnrollCountForEMFA = usedUsersCountForEMFA - enrollCountForEMFA;
         String purchasedCount = String.valueOf(purchaseCount);
         String unUsedCount = String.valueOf(Math.max(unusedUserCount, 0));
         if (purchaseCount >= 1000000) {
            unUsedCount = purchasedCount = rb.getString("adssp.tab.license.text.unlimited_license");
         }

         licenseInfo.put("PURCHASED_USER_COUNT", purchasedCount);
         licenseInfo.put("USED_USER_COUNT", String.valueOf(usedUsersCount));
         licenseInfo.put("ENROLLED_USER_COUNT", String.valueOf(enrollCount));
         licenseInfo.put("UNUSED_USER_COUNT", unUsedCount);
         licenseInfo.put("NON_ENROLL_USER_COUNT", String.valueOf(nonEnrollCount));
         String purchasedCountForEmfa = String.valueOf(purchaseCountForEMFA);
         String unUsedCountForEmfa = String.valueOf(Math.max(unusedUserCountForEMFA, 0));
         if (purchaseCountForEMFA >= 1000000) {
            unUsedCountForEmfa = purchasedCountForEmfa = rb.getString("adssp.tab.license.text.unlimited_license");
         }

         licenseInfo.put("EMFA_PURCHASED_USER_COUNT", purchasedCountForEmfa);
         licenseInfo.put("EMFA_UNUSED_USER_COUNT", unUsedCountForEmfa);
         licenseInfo.put("EMFA_USED_USER_COUNT", String.valueOf(usedUsersCountForEMFA));
         licenseInfo.put("EMFA_ENROLLED_USER_COUNT", String.valueOf(enrollCountForEMFA));
         licenseInfo.put("EMFA_NON_ENROLL_USER_COUNT", String.valueOf(nonEnrollCountForEMFA));
      } catch (Exception var16) {
         logger.log(Level.SEVERE, "Exception while getLicenseInfo" + var16.getMessage(), (Throwable)var16);
      }

      return licenseInfo;
   }

   public static String getPurchasedUserCountDisplayName() {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      int purchasedCount = getPurchasedUserCountForSSPR();
      String usersCountName = String.valueOf(purchasedCount);
      if (purchasedCount >= 1000000) {
         usersCountName = rb.getString("adssp.tab.license.text.unlimited_license");
      }

      return usersCountName;
   }

   public static JSONObject getLicenseDetails(HttpServletRequest request) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      JSONObject requestObject = new JSONObject();
      CommonUtil.parseRequest(request, requestObject);
      JSONObject licenseSettings = new JSONObject();

      try {
         boolean isFreeTool = isFreeToolModule();
         LicenseManager licenseMgr = LicenseManager.getInstance();
         String productExpiryDate = licenseMgr.getLicenseProperty("UserInfo", "expiryDate");
         String licenseType = licenseMgr.getLicenseType();
         String userType = licenseMgr.getUserType();
         long noOfDays = Long.parseLong(licenseMgr.getLicenseProperty("UserInfo", "daysToExpire"));
         licenseSettings.put("USER_TYPE", userType);
         if (userType.equals("T")) {
            userType = "adssp.tab.component.license.evaluation_trial";
            licenseSettings.put("NO_OF_DAYS_TO_EXPIRE", String.valueOf(noOfDays));
            licenseSettings.put("PRODUCT_EXPIRY_DATE", String.valueOf(noOfDays));
            if (noOfDays > 0L && noOfDays < 30L && noOfDays > 15L) {
               licenseSettings.put("SHOW_PURCHASE_NOW", true);
            } else {
               licenseSettings.put("SHOW_PURCHASE_NOW", false);
            }
         } else if (userType.equals("F")) {
            userType = "adssp.tab.component.license.free_edition";
         } else if (userType.equals("R")) {
            userType = licenseType + " - " + rb.getString("adssp.tab.component.license.registered_edition");
            String numberOfDomains = licenseMgr.getLicenseProperty("Domains", "NumberOfDomains");
            String numberOfUsers = licenseMgr.getLicenseProperty("DomainUsers", "NumberOfUsers");
            int numberOfUsersCount = !StringUtil.isEmpty(numberOfUsers) ? Integer.parseInt(numberOfUsers) : 0;
            if ("never".equalsIgnoreCase(productExpiryDate)) {
               productExpiryDate = rb.getString("adssp.tab.license.text.license_validity_forever");
               licenseSettings.put("IS_AMS", true);
               String amsExpiry = licenseMgr.getLicenseProperty("AMS", "Expiry");
               if (amsExpiry != null) {
                  SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
                  Date amsExpiryDate = sdf.parse(amsExpiry);
                  Date currentDate = new Date();
                  long diff = amsExpiryDate.getTime() - currentDate.getTime();
                  long days = diff / 86400000L;
                  licenseSettings.put("AMS_DAYS_TO_EXPIRE", days);
                  amsExpiry = amsExpiry.replaceAll("-", " ");
                  Long time = getLongForPdtExpiryDate(amsExpiry);
                  amsExpiry = TimeZoneUtil.getDateInCustomFormat(time, requestObject);
                  String amsExpiryDateMsg = MessageFormat.format(rb.getString("adssp.layout.component.text.license.ams.expired"), amsExpiry);
                  if ("yesterday".equalsIgnoreCase(amsExpiry)) {
                     amsExpiryDateMsg = rb.getString("adssp.layout.component.text.license.ams.expiry_yesterday");
                  } else if ("today".equalsIgnoreCase(amsExpiry)) {
                     amsExpiryDateMsg = rb.getString("adssp.layout.component.text.license.ams.expiry_today");
                  } else if (days == 0L) {
                     amsExpiryDateMsg = rb.getString("adssp.layout.component.text.license.ams.expiry_tomorrow");
                  } else if (days >= 1L) {
                     amsExpiryDateMsg = MessageFormat.format(rb.getString("adssp.layout.component.text.license.ams.expiring_on"), amsExpiry);
                  }

                  licenseSettings.put("AMS_EXPIRE_MSG", amsExpiryDateMsg);
               }
            } else {
               Long time = getLongForPdtExpiryDate(productExpiryDate);
               SimpleDateFormat sdf = new SimpleDateFormat("MMM dd, yyyy");
               productExpiryDate = sdf.format(time);
               licenseSettings.put("NO_OF_DAYS_TO_EXPIRE", String.valueOf(noOfDays));
            }

            licenseSettings.put("PRODUCT_EXPIRY_DATE", productExpiryDate);
            licenseSettings.put("LICENSE_TO", licenseMgr.getLicenseProperty("UserInfo", "companyName"));
            licenseSettings.put("NO_OF_DOMAINS", numberOfDomains);
            if (!isFreeTool) {
               licenseSettings.put(
                  "PRODUCT_LICENSE_PURCHASED_COUNT",
                  numberOfUsersCount >= 1000000 ? rb.getString("adssp.tab.license.text.unlimited_license") : numberOfUsersCount
               );
               licenseSettings.put("PRODUCT_LICENSE_CONSUMED_COUNT", getUsedSSPRLicenseCount());
            }
         }

         licenseSettings.put("LICENSE_TYPE", rb.getString(userType));
         String supportType = licenseMgr.getLicenseProperty("SupportType", "Type");
         if (!StringUtil.isEmpty(supportType) && supportType.equalsIgnoreCase("Premium")) {
            licenseSettings.put("SUPPORT_TYPE", rb.getString("adssp.support.tab.premium_support"));
         } else {
            licenseSettings.put("SUPPORT_TYPE", rb.getString("adssp.support.tab.classic_support"));
         }

         Properties pdtDetails = getProductDetails();
         if (pdtDetails.containsKey("product.rebranding_enabled") && Boolean.parseBoolean((String)pdtDetails.get("product.rebranding_enabled"))) {
            licenseSettings.put("PRODUCT_NAME", pdtDetails.get("product.rebranding_name"));
         } else {
            licenseSettings.put("PRODUCT_NAME", LicenseManager.getInstance().getProductName());
         }

         licenseSettings.put("PRODUCT_VERSION", pdtDetails.get("product.version"));
         licenseSettings.put("PRODUCT_ARCHITECTURE", pdtDetails.get("product.processor_architecture"));
         licenseSettings.put("BUILD_NUMBER", pdtDetails.get("product.build_number"));
         String isSMSPurchased = licenseMgr.getLicenseProperty("SMSGateway", "NumberOfSMS");
         Long noOfSMSPurchased = isSMSPurchased != null ? Long.parseLong(isSMSPurchased) : new Long(0L);
         if (noOfSMSPurchased > 0L && SMSHandler.isSMSAddonConfigured()) {
            String providerName = licenseMgr.getLicenseProperty("SMSGateway", "ProviderName");
            licenseSettings.put("SMS_LICENSE_PURCHASED_COUNT", noOfSMSPurchased);
            licenseSettings.put("SMS_LICENSE_CONSUMED_COUNT", SMSHandler.getSMSSentCount(providerName));
         } else if (noOfSMSPurchased > 0L) {
            licenseSettings.put("SMS_GATEWAY_ADDON_MSG", rb.getString("adssp.tabcomponents.license.smsgateway_apply_api_settings"));
         }

         String compPurchased = LicenseManager.getInstance().getPurchasedComponents();
         if (userType != null && !userType.equalsIgnoreCase("adssp.tab.component.license.free_edition") && compPurchased != null) {
            String shortStr = compPurchased.length() > 50 ? compPurchased.substring(0, 47) + "..." : compPurchased;
            licenseSettings.put("COMPONENTS_PURCHASED", shortStr);
         }

         if (!isFreeTool) {
            licenseSettings.put("IS_ENTERPRISE_LICENSED", Boolean.valueOf(licenseMgr.getLicenseProperty("EnterpriseEssentials", "ALL_FEATURES")));
            Boolean isEMFAAddonPurchased = licenseMgr.isModuleLicensed("ENDPOINT_MFA");
            if (isEMFAAddonPurchased) {
               int purchasedUserCountForEMFA = getPurchasedUserCountforEMFA();
               licenseSettings.put(
                  "EMFA_LICENSE_PURCHASED_COUNT",
                  purchasedUserCountForEMFA >= 1000000 ? rb.getString("adssp.tab.license.text.unlimited_license") : purchasedUserCountForEMFA
               );
               licenseSettings.put(
                  "EMFA_LICENSE_CONSUMED_COUNT",
                  LicenseComponentUtil.getUsedLicenseCountForComponent(LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId())
               );
            }

            licenseSettings.put("IS_ENDPOINT_MFA_MODULE_LICENSED", isEMFAAddonPurchased);
            licenseSettings.put("LICENSE_VERSION", String.valueOf(licenseMgr.getLicenseProductVersion(null)));
            licenseSettings.put("IS_ENTERPRISE_EDITION", LicenseManager.isEnterprise());
         }
      } catch (Exception var24) {
         logger.log(Level.SEVERE, "Exception while loading upgrade license page " + var24.getMessage(), (Throwable)var24);
      }

      return licenseSettings;
   }

   public static String upgradeLicense(HttpServletRequest request, String licensePath) {
      String upgradeStatus = "";

      try {
         String rootElement = getDefaultRootElement(licensePath);
         if (rootElement.equalsIgnoreCase("SMSGateway")) {
            String isSMSPurchased = LicenseManager.getInstance().getLicenseProperty("SMSGateway", "NumberOfSMS");
            if (isSMSPurchased != null && Long.parseLong(isSMSPurchased) > 0L) {
               upgradeStatus = applySMSGatewayLicense(licensePath);
            } else {
               upgradeStatus = "adssp.tabcomponents.license.apply_default_sms_addon_license";
            }
         } else {
            upgradeStatus = applyAdventNetLicense(request, licensePath);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception while upgradeLicense" + var5.getMessage(), (Throwable)var5);
      }

      return upgradeStatus;
   }

   public static String applyAdventNetLicense(HttpServletRequest request, String licensePath) {
      String upgradeStatus = "";

      try {
         LicenseManager licMgr = LicenseManager.getInstance();
         boolean isFreeTool = licMgr.isFreeTool();
         int isLicenseValid = isValidLicense(licensePath);
         if (isLicenseValid == 1) {
            upgradeStatus = "adssp.tabcomponents.license.upgraded";
            System.setProperty("licenseType", Validation.getInstance().getUserType());
            request.getSession().setAttribute("licenseType", Validation.getInstance().getUserType());
            licMgr.resetValues();
            if (isFreeTool && !licMgr.isFree() && licMgr.wasFreeTool()) {
               System.setProperty("freeTool", "false");
               FileUtil.writePropertyToFile(
                  System.getProperty("server.dir") + File.separator + "conf" + File.separator + "system_properties.conf",
                  "freeTool",
                  "false",
                  false,
                  FileUtil.WHITE_LISTED_FILE_PATHS.PRODUCT_LICENSE
               );
            }
         } else if (isLicenseValid == -2) {
            upgradeStatus = "adssp.tabcomponents.license.incompatible_buildno_license_version";
         } else if (isLicenseValid == -5) {
            upgradeStatus = "adssp.tabcomponents.license.authenticators_enabled_required_professional_license";
         } else if (isLicenseValid == -7) {
            upgradeStatus = "adssp.tabcomponents.license_notsupported.emfa_professional_feature_enabled";
         } else if (isLicenseValid == -6) {
            upgradeStatus = "adssp.tabcomponents.license_notsupported.passwordless_mfa_feature_enabled";
         } else {
            upgradeStatus = "adssp.tabcomponents.license.enter_valid_license";
         }
      } catch (Exception var6) {
         upgradeStatus = "adssp.tabcomponents.license.contact_sales";
         logger.log(Level.SEVERE, "LicenseUtil :: applyAdventNetLicense : e - " + var6.getMessage(), (Throwable)var6);
      }

      if ("adssp.tabcomponents.license.upgraded".equals(upgradeStatus) && ClusterUtil.isClusteringEnabled()) {
         applyLicenseInClusterNodes(licensePath.replace(System.getProperty("server.dir"), ""), null);
      }

      if (upgradeStatus.equals("adssp.tabcomponents.license.upgraded")) {
         scheduleLicenseComponentUpdateTask("LICENSE_UPGRADE_TASK");
      }

      return upgradeStatus;
   }

   public static void applyLicenseInClusterNodes(String licensePath, List<Address> addresses) {
      FileInputStream fis = null;

      try {
         if (licensePath == null) {
            licensePath = File.separator + "lib" + File.separator + "AdventNetLicense.xml";
         }

         File file = new File(System.getProperty("server.dir") + licensePath);
         fis = new FileInputStream(file);
         byte[] bytes = new byte[fis.available()];
         fis.read(bytes);
         HashMap<String, Object> licenseData = new HashMap<>();
         licenseData.put("OPERATION", "APPLY_LICENSE");
         licenseData.put("FILE_NAME", file.getName());
         licenseData.put("LICENSE_FILE", bytes);
         licenseData.put("IS_EVAL_LICENSE", LicenseManager.getInstance().isTrial());
         ClusterManager.getInstance().sendMessage(licenseData, addresses, -1L);
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception while applyLicenseInClusterNodes" + var9.getMessage(), (Throwable)var9);
      } finally {
         com.manageengine.ads.fw.util.CommonUtil.closeSilently(new AutoCloseable[]{fis});
      }
   }

   public static String applySMSGatewayLicense(String licensePath) {
      String upgradeStatus = "adssp.tabcomponents.license.upgraded";

      try {
         File file = new File(licensePath);
         Document doc = SecurityUtil.getDocumentBuilder().parse(file);
         Element ele = doc.getDocumentElement();
         String smsKey = ((Element)ele.getElementsByTagName("Properties").item(0)).getAttribute("Value");
         JSONObject apiSettings = new JSONObject(EncryptDecrypt.decrypt(smsKey));
         if (!apiSettings.isNull("PROVIDER_NAME")
            && !apiSettings.isNull("API_TYPE")
            && !apiSettings.isNull("API_ID")
            && !apiSettings.isNull("USER_NAME")
            && !apiSettings.isNull("PASSWORD")
            && !apiSettings.isNull("ACCESS_PARAM")) {
            Criteria c = new Criteria(Column.getColumn("ADSSMSProvider", "PROVIDER_NAME"), apiSettings.optString("PROVIDER_NAME", null), 0);
            DataObject obj = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence(new boolean[0]).get("ADSSMSProvider", c);
            if (!obj.isEmpty()) {
               Row r = obj.getRow("ADSSMSProvider");
               Long providerId = (Long)r.get("PROVIDER_ID");
               apiSettings.remove("PROVIDER_NAME");
               apiSettings.put("PROVIDER_ID", providerId);
               JSONObject smsSettings = new JSONObject();
               smsSettings.put("PROVIDER_ID", providerId);
               JSONArray apiSettingsArr = new JSONArray();
               apiSettingsArr.put(apiSettings);
               smsSettings.put("API_SETTINGS", apiSettingsArr);
               ServerUtil.setSMSSettings(smsSettings);
            }
         } else {
            upgradeStatus = "adssp.tabcomponents.license.enter_valid_license";
         }
      } catch (Exception var13) {
         upgradeStatus = "adssp.tabcomponents.license.contact_sales";
         logger.log(Level.SEVERE, "Exception while applySMSGatewayLicense " + var13.getMessage(), (Throwable)var13);
      }

      return upgradeStatus;
   }

   public static String getDefaultRootElement(String licensePath) {
      String rootName = "";

      try {
         File file = new File(licensePath);
         Document doc = SecurityUtil.getDocumentBuilder().parse(file);
         Element ele = doc.getDocumentElement();
         rootName = ele.getTagName();
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception while getDefaultRootElement" + var5.getMessage(), (Throwable)var5);
      }

      return rootName;
   }

   public static String storeFile(String fileName, File formFile) throws Exception {
      FileOutputStream fout = null;
      File saveFile = null;
      InputStream fileInput = null;

      String var9;
      try {
         fileInput = new FileInputStream(formFile);
         byte[] file = new byte[fileInput.available()];
         fileInput.read(file);
         String currentPath = System.getProperty("user.dir");
         String directory = currentPath + File.separator + "license";
         File saveDir = new File(directory);
         if (!saveDir.exists()) {
            saveDir.mkdirs();
         }

         saveFile = new File(directory + File.separator + fileName);
         fout = new FileOutputStream(saveFile);
         fout.write(file);
         fout.close();
         logger.log(Level.INFO, "The License File " + fileName + " stored successfully...");
         var9 = saveFile.getAbsolutePath();
      } catch (FileNotFoundException var14) {
         logger.log(Level.WARNING, "Exception while storing the licence file under license directory ", (Throwable)var14);
         throw var14;
      } catch (IOException var15) {
         logger.log(Level.WARNING, "Exception while storing the licence file under license directory ", (Throwable)var15);
         throw var15;
      } finally {
         CommonUtil.closeResources(fout, fileInput);
      }

      return var9;
   }

   public static long getLongForPdtExpiryDate(String expiryDate) {
      long expDateInLong = -1L;
      Calendar cal = Calendar.getInstance();
      StringTokenizer st = new StringTokenizer(expiryDate, " ");
      if (st.countTokens() == 3) {
         int yyyy = Integer.parseInt(st.nextToken());
         int mm = Integer.parseInt(st.nextToken()) - 1;
         int dd = Integer.parseInt(st.nextToken());
         cal.set(yyyy, mm, dd);
         expDateInLong = cal.getTimeInMillis();
      }

      return expDateInLong;
   }

   public static Properties getProductDetails() {
      if (productDetails != null) {
         return productDetails;
      } else {
         productDetails = new Properties();

         try {
            String confFile = System.getProperty("server.home") + File.separator + "conf" + File.separator + "product.conf";
            File installFile = new File(confFile);
            if (installFile.exists()) {
               productDetails.load(new FileInputStream(installFile));
            }
         } catch (Exception var2) {
            logger.log(Level.SEVERE, "Exception while getProductDetails" + var2.getMessage(), (Throwable)var2);
         }

         return productDetails;
      }
   }

   public static boolean isFreeToolModule() {
      return LicenseManager.getInstance().isFreeTool() && !isPSSModulePurchased();
   }

   public static boolean isPSSModulePurchased() {
      for (String components : PWD_SELF_SERVICE_COMPONENTS) {
         if (LicenseManager.getInstance().isModuleLicensed(components)) {
            return true;
         }
      }

      return false;
   }

   public static boolean isDirUpdPurchased() {
      boolean purchased = true;

      try {
         ArrayList<String> compList = LicenseManager.getInstance().getPurchasedComponentsList();
         if (LicenseManager.getInstance().isFreeTool() && compList != null && !compList.contains("DirectoryUpdate")) {
            purchased = false;
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception while isDirUpdPurchased" + var2.getMessage(), (Throwable)var2);
      }

      return purchased;
   }

   public static void changeFeaturesStatus(String status) {
      ADSMPersUtil.updateSyMParameter("ENABLE_ALL_FEATURES", status);
      Wield.getInstance().validateInvoke("License Manager", ".", false, "lib", true);
      LicenseManager.getInstance().resetValues();
   }

   public static boolean isALLFeaturesEnabled() {
      boolean result = true;
      String isEnabled = ADSMPersUtil.getSyMParameter("ENABLE_ALL_FEATURES");
      if (isEnabled == null || isEnabled != null && isEnabled.equalsIgnoreCase("false")) {
         result = false;
      }

      return result;
   }

   public JSONArray getLicenseParamDetails(JSONObject comp) {
      JSONArray paramArray = new JSONArray();

      try {
         JSONObject paramJSON = new JSONObject();
         if (comp.has("DomainUsers") && comp.getBoolean("DomainUsers")) {
            int enrolledUsers = getUsedSSPRLicenseCount();
            paramJSON.put("USED_COUNT", enrolledUsers);
            paramJSON.put("COMPONENT", "DomainUsers");
         }

         paramArray.put(paramJSON);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception while getLicenseParamDetails" + var5.getMessage(), (Throwable)var5);
      }

      return paramArray;
   }

   public static boolean isLicenseMessageNeeded() {
      LicenseManager licManager = LicenseManager.getInstance();
      boolean isCompLicensed = licManager.isCompBasedLicense();
      String userLicType = licManager.getUserType();
      String licenseCompName = "WinLogonTFA";
      Boolean showLicenseMessage = userLicType.equalsIgnoreCase("T")
         ? !isCompLicensed && LicenseManager.PROFESSIONAL_VERSION_MODULES.contains(licenseCompName)
         : !licManager.isModuleLicensed(licenseCompName);
      return showLicenseMessage;
   }

   public static int isValidLicense(String licensePath) throws Exception {
      int licenseStatus = -1;

      try {
         InputFileParser parse = new InputFileParser(licensePath);
         DataClass data = parse.getDataClass();
         ArrayList licenseMap = data.getDetails();
         Details details = (Details)licenseMap.get(1);
         ArrayList componentsVector = details.getComponents();
         ArrayList<String> detailsList = new ArrayList<>(Arrays.asList("NumberOfDomains", "NumberOfUsers", "NumberOfSMS"));
         User userDetails = (User)data.getUsers().get(1);
         String licenseType = userDetails.getLicenseType();
         Double licenseVersion = Double.parseDouble(details.getProductVersion());
         if (licenseType != null && licenseType.equalsIgnoreCase("Registered") && ALLOWED_MINIMIUM_REGISTERED_VERSION > licenseVersion) {
            int var21 = -2;
            logger.log(Level.SEVERE, "LicenseUtil :: isValidLicense : License Version incompatible for build number");
            return var21;
         }

         for (int i = 0; i < componentsVector.size(); i++) {
            Component comp = (Component)componentsVector.get(i);
            ArrayList list = comp.getProperties();
            if (list.size() > 0 && detailsList.contains(list.get(0))) {
               int value = Integer.parseInt((String)list.get(1));
            } else if (list.size() > 2 && detailsList.contains(list.get(2))) {
               int e = Integer.parseInt((String)list.get(3));
            }
         }

         String existingLicenseFile = null;
         Wield wield = null;
         String serverHome = System.getProperty("user.dir");
         existingLicenseFile = serverHome + File.separator + ".." + File.separator;
         CMDClass cmd = new CMDClass();
         String user = (String)cmd.getUserList(licensePath).elementAt(0);
         logger.log(Level.INFO, "User Name : " + user);
         wield = Wield.getInstance();
         int statusCode;
         if (licenseVersion >= 6.0 && (statusCode = LicenseComponentUtil.blockLicenseUpdate(licenseType, details)) != 1) {
            logger.log(Level.SEVERE, "LicenseUtil :: isValidLicense : error while appliying license " + statusCode);
            return statusCode;
         }

         boolean status = wield.doValidation(existingLicenseFile, user, licensePath, false, true);
         if (status) {
            licenseStatus = 1;
            Validation valid = Validation.getInstance();
            valid.copyLicenseFile(System.getProperty("server.home"), licensePath);
            if (wield.getUserType().equalsIgnoreCase("R")) {
               updateLicenseAppliedDetails(wield, licenseVersion);
            }
         } else {
            wield.validateInvoke("License Manager", ".", false, "lib", true);
            logger.log(Level.SEVERE, "Invalid License File!");
         }
      } catch (Exception var20) {
         licenseStatus = -1;
         logger.log(Level.SEVERE, "LicenseUtil :: isValidLicense : exception - " + var20.getMessage(), (Throwable)var20);
      }

      return licenseStatus;
   }

   public static boolean isModuleLicensed(String componentName, JSONObject response, ADSSPResourceBundle rb) {
      try {
         LicenseManager licenseManager = LicenseManager.getInstance();
         String licenseWarning = "";
         String licenseButtonText = "adssp.common.button.buy_now";
         boolean isComponentBasedLicense = licenseManager.isCompBasedLicense();
         boolean isTrialUser = licenseManager.isTrial();
         if (componentName.equalsIgnoreCase("free") && isTrialUser) {
            licenseWarning = rb.getString("adssp.common.text.license_msg.expiry_notifier_free");
         } else if (componentName.equalsIgnoreCase("PolicyConfiguration") && isComponentBasedLicense) {
            boolean isSelfServiceLicensed = licenseManager.isModuleLicensed("PasswordSelfService");
            boolean isDirectoryUpdateLicensed = licenseManager.isModuleLicensed("DirectoryUpdate");
            if (!isSelfServiceLicensed && !isDirectoryUpdateLicensed) {
               licenseWarning = rb.getString("adssp.common.text.license_msg_components");
            } else if (!isSelfServiceLicensed) {
               licenseWarning = MessageFormat.format(
                  rb.getString("adssp.common.text.license_msg_pwd_selfservice_directory_update"),
                  rb.getString("adssp.common.text.reset_password"),
                  rb.getString("adssp.common.text.unlock_account")
               );
            } else if (!isDirectoryUpdateLicensed) {
               licenseWarning = MessageFormat.format(
                  rb.getString("adssp.common.text.license_msg_pwd_selfservice_directory_update"),
                  rb.getString("adssp.common.text.self_update"),
                  rb.getString("adssp.common.text.change_password")
               );
            }
         } else if (isTrialUser && !isComponentBasedLicense && LicenseManager.PROFESSIONAL_VERSION_MODULES.contains(componentName)) {
            licenseWarning = rb.getString("adssp.common.text.eval_profess");
         } else if (!licenseManager.isModuleLicensed(componentName)) {
            if (isComponentBasedLicense) {
               licenseWarning = "adssp.common.text.license_msg_components";
            } else if (!licenseManager.isProfessional() || licenseManager.isFree()) {
               licenseWarning = rb.getString("adssp.common.text.std_profess");
            }
         }

         if (!licenseWarning.isEmpty()) {
            response.put("LICENSE_BUTTON_TEXT", rb.getString(licenseButtonText));
            response.put("LICENSE_WARNING", licenseWarning);
         }

         return licenseWarning.isEmpty();
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception while isModuleLicensed" + var10.getMessage(), (Throwable)var10);
         return false;
      }
   }

   public static Boolean isEAEnabled() {
      return Boolean.valueOf(ADSSPPersUtil.getSyMParameter("EA_ADDON_RESTRICT_EXEMPTED"))
         || Boolean.valueOf(LicenseManager.getInstance().getLicenseProperty("EnterpriseEssentials", "ALL_FEATURES"));
   }

   public static void applyLicense(Map<String, Object> data) {
      try {
         String fileName = (String)data.get("FILE_NAME");
         String licPath = System.getProperty("server.dir") + File.separator + "bin" + File.separator + "license" + File.separator + fileName;
         byte[] liceFileContent = (byte[])data.get("LICENSE_FILE");
         com.manageengine.ads.fw.util.FileUtil.writeToFile(licPath, liceFileContent);
         LicenseManager licMgr = LicenseManager.getInstance();
         boolean isFreeTool = licMgr.isFreeTool();
         if (isValidLicense(licPath) == 1) {
            System.setProperty("licenseType", Validation.getInstance().getUserType());
            licMgr.resetValues();
            if (isFreeTool && !licMgr.isFree() && licMgr.wasFreeTool()) {
               System.setProperty("freeTool", "false");
               com.adventnet.sym.adsm.common.server.util.CommonUtil.writeToFile(
                  System.getProperty("server.dir") + File.separator + "conf" + File.separator + "system_properties.conf", "freeTool", "false", false
               );
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception while applyLicense" + var6.getMessage(), (Throwable)var6);
      }
   }

   public static boolean isValidLicenseApplied() {
      return LicenseHandler.isLicensePurchased() && !LicenseManager.getInstance().isFree() && !LicenseManager.getInstance().isFreeTool();
   }

   public static boolean isEMFAUserCountExceeded() throws ADSSPException {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      int usedCount = LicenseComponentUtil.getUsedLicenseCountForComponent(LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId());
      int purchasedCount = getPurchasedUserCountforEMFA();
      if (usedCount >= purchasedCount) {
         logger.log(Level.INFO, "Used EMFA License Count :: " + usedCount + " :::: Purchased Count :: " + purchasedCount);
         throw new ADSSPException(MessageFormat.format(rb.getString("adssp.exception.java.license.emfa_purchase_restrict_array"), purchasedCount));
      } else {
         return false;
      }
   }

   public static void scheduleLicenseComponentUpdateTask(String taskInput) {
      try {
         boolean isPPM = "DATA_IMPORT_TASK".equals(taskInput);
         if (!isPPM && !(LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0)) {
            logger.log(Level.SEVERE, "Skipping License update since it is older license");
         } else {
            Long scheduleId = PersistenceUtil.getIDByNameForSchedule("adssp.xml.taskflow.license_update_scheduler");
            Long taskId = PersistenceUtil.getIDByNameForTask("adssp.xml.taskflow.license_update");
            DeleteQuery deleteQuery = new DeleteQueryImpl("Task_Input");
            Criteria crit = new Criteria(new Column("Task_Input", "SCHEDULE_ID"), scheduleId, 0);
            crit = crit.and(new Criteria(new Column("Task_Input", "TASK_ID"), taskId, 0));
            deleteQuery.setCriteria(crit);
            DBUtil.getPersistence().delete(deleteQuery);
            Scheduler scheduler = (Scheduler)BeanUtil.lookup("Scheduler");
            DataObject inputDO = DBUtil.getPersistence().constructDataObject();
            Row taskInputRow = new Row("Task_Input");
            taskInputRow.set("SCHEDULE_ID", scheduleId);
            taskInputRow.set("TASK_ID", taskId);
            inputDO.addRow(taskInputRow);
            Row defInputRow = new Row("Default_Task_Input");
            defInputRow.set("INSTANCE_ID", taskInputRow.get("INSTANCE_ID"));
            defInputRow.set("VARIABLE_NAME", "LICENSE_TASK_TO_BE_EXECUTED");
            defInputRow.set("VARIABLE_VALUE", taskInput);
            inputDO.addRow(defInputRow);
            int inNextNSecond = 10;
            updateCalendarTable(scheduleId, inNextNSecond);
            scheduler.scheduleTask("adssp.xml.taskflow.license_update_scheduler", "adssp.xml.taskflow.license_update", inputDO);
            scheduleRetryHandler(taskId, scheduleId);
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exection while scheduleLicenseComponentUpdateTask " + var11.getMessage(), (Throwable)var11);
      }
   }

   public static void scheduleRetryHandler(Long taskId, Long scheduleId) throws Exception {
      DataObject doj = DBUtil.getPersistence().constructDataObject();
      Row scheduleRow = new Row("scheduledtask_retry");
      scheduleRow.set("TASK_ID", taskId);
      scheduleRow.set("SCHEDULE_ID", scheduleId);
      scheduleRow.set("RETRY_COUNT", 5);
      scheduleRow.set("RETRY_UNIT_OF_TIME", "minutes");
      scheduleRow.set("RETRY_TIME_PERIOD", 5);
      scheduleRow.set("RETRY_FACTOR", 5);
      doj.addRow(scheduleRow);
      DBUtil.getPersistence().update(doj);
      Criteria scheduleCrit = new Criteria(Column.getColumn("scheduled_task", "TASK_ID"), taskId, 0);
      scheduleCrit = scheduleCrit.and(new Criteria(Column.getColumn("scheduled_task", "SCHEDULE_ID"), scheduleId, 0));
      doj = DBUtil.getDataObject("scheduled_task", scheduleCrit);
      Row row = doj.getRow("scheduled_task");
      row.set("RETRY_HANDLER", "com.adventnet.taskengine.internal.DefaultScheduleRetryHandler");
      doj.updateRow(row);
      DBUtil.getPersistence().update(doj);
   }

   public static void updateCalendarTable(Long schedId, int inNextNSecond) {
      try {
         logger.log(Level.INFO, "updateCalendarTable method invoked");
         Criteria criteria = new Criteria(Column.getColumn("Calendar", "SCHEDULE_ID"), schedId, 0);
         DataObject dataObject = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence(new boolean[0]).get("Calendar", criteria);
         if (!dataObject.isEmpty()) {
            Row calendarRow = dataObject.getRow("Calendar");
            Calendar currentTime = Calendar.getInstance();
            Long tempScheduleTime = new Long(currentTime.get(11) * 60 * 60 + currentTime.get(12) * 60 + currentTime.get(13) + inNextNSecond);
            if (tempScheduleTime > 86400L) {
               tempScheduleTime = 86200L;
            }

            logger.log(Level.INFO, "Current Time :: " + currentTime + " and tempScheduleTime :: " + tempScheduleTime + " :: MONTH : " + currentTime.get(2));
            calendarRow.set("DATE_OF_MONTH", currentTime.get(5));
            calendarRow.set("MONTH_OF_YEAR", currentTime.get(2));
            calendarRow.set("YEAR_OF_DECADE", currentTime.get(1));
            calendarRow.set("REPEAT_FREQUENCY", "None");
            calendarRow.set("DAY_OF_WEEK", -1);
            calendarRow.set("SKIP_FREQUENCY", 0);
            calendarRow.set("UNIT_OF_TIME", "Seconds");
            calendarRow.set("TIME_OF_DAY", tempScheduleTime);
            calendarRow.set("TZ", TimeZone.getDefault().getID());
            dataObject.updateRow(calendarRow);
            com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception while updating calender for Task " + var7.getMessage(), (Throwable)var7);
      }

      logger.log(Level.INFO, "updateCalendarTable method Ends");
   }

   public static void updateUserActiveStatus() throws Exception {
      int purchasedUserCountForEMFA = getPurchasedUserCountforEMFA();
      int licensedUserCountForEMFA = LicenseComponentUtil.getUsedLicenseCountForComponent(LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId());
      if (licensedUserCountForEMFA != purchasedUserCountForEMFA) {
         Boolean isPurchasedCountGreater = purchasedUserCountForEMFA > licensedUserCountForEMFA;
         LicenseComponentUtil.updateUserActiveStatus(
            LicenseComponentUtil.getUserLicenseUpdateStatusCriteria(
               purchasedUserCountForEMFA,
               licensedUserCountForEMFA,
               LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId(),
               isPurchasedCountGreater
            ),
            isPurchasedCountGreater
         );
      }

      int licensedUser = getUsedSSPRLicenseCount();
      int purchasedUserCount = getPurchasedUserCountForSSPR();
      if (licensedUser != purchasedUserCount) {
         Boolean isPurchasedCountGreater = purchasedUserCount > licensedUser;
         LicenseComponentUtil.updateUserActiveStatus(
            LicenseComponentUtil.getUserLicenseUpdateStatusCriteria(
               purchasedUserCount, licensedUser, LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId(), isPurchasedCountGreater
            ),
            isPurchasedCountGreater
         );
      }
   }

   public static void checkAndImportDataFromAAALogin() throws Exception {
      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         Table aaaLogin = new Table("AaaLogin");

         try {
            SelectQuery query = new SelectQueryImpl(aaaLogin);
            query.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
            Join licenseComponentJoin = new Join(
               Table.getTable("AaaLogin"), Table.getTable("SSPLicenseComponentVsUserEntity"), new String[]{"LOGIN_ID"}, new String[]{"USER_ID"}, 2
            );
            query.addJoin(licenseComponentJoin);
            Criteria joinCrit = new Criteria(
               new Column("SSPLicenseComponentVsUserEntity", "COMPONENT_ID"), LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId(), 0
            );
            query.setCriteria(joinCrit);
            DerivedColumn newDerivedCol = new DerivedColumn("AaaLogin", query);
            SelectQuery getQuery = new SelectQueryImpl(aaaLogin);
            Criteria criteria = new Criteria(new Column("AaaLogin", "LOGIN_ID"), TechnicianUtil.getDefaultAdminLoginId(), 1);
            criteria = criteria.and(new Criteria(new Column("AaaLogin", "LOGIN_ID"), newDerivedCol, 9));
            getQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
            getQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
            getQuery.setCriteria(criteria);
            Connection connection = null;
            DataObject writeObject = null;
            DataSet dataSet = null;
            Pattern pattern = Pattern.compile("_DE_\\d+$");

            try {
               connection = relationalAPI.getConnection();
               writeObject = DBUtil.getPersistence().constructDataObject();
               connection.setAutoCommit(false);
               logger.info("Query execution started");
               dataSet = relationalAPI.executeQuery(getQuery, connection);
               logger.info("Query execution completed");
               int batchCount = 0;
               logger.info("Dataset iteration started");

               while (dataSet.next()) {
                  Long loginId = dataSet.getAsLong("LOGIN_ID");
                  String name = dataSet.getString("NAME");
                  Matcher matcher = pattern.matcher(name);
                  if (matcher.find()) {
                     logger.log(Level.INFO, "user with name " + name + " is ignored for license");
                  } else {
                     Row r = new Row("SSPLicenseComponentVsUserEntity");
                     r.set("USER_ID", loginId);
                     r.set("COMPONENT_ID", LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId());
                     r.set("STATUS", false);
                     writeObject.addRow(r);
                     if (batchCount >= 5000) {
                        logger.info("Updating objects in batch");
                        DBUtil.getPersistence().update(writeObject);
                        batchCount = 0;
                     } else {
                        batchCount++;
                     }
                  }
               }

               logger.info("Dataset iteration completed");
               if (batchCount > 0) {
                  logger.info("Updating objects in batch");
                  DBUtil.getPersistence().update(writeObject);
               }
            } finally {
               CommonUtil.closeResources(dataSet, connection);
            }
         } catch (Exception var22) {
            logger.log(Level.SEVERE, "Exception while updating member details " + var22.getMessage(), (Throwable)var22);
            throw var22;
         }
      } catch (Exception var23) {
         logger.log(Level.SEVERE, "Exception while updating member details " + var23.getMessage(), (Throwable)var23);
         throw var23;
      }
   }

   public static void consumeSSPRLicenseIfNot(Long userLoginId) throws Exception {
      try {
         if (userLoginId != null
            && userLoginId > 0L
            && !ADSSPRoleHandler.isDefaultAdmin(userLoginId)
            && !LicenseComponentUtil.isUserLicensedForComponent(userLoginId, LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId())) {
            try {
               if (LicenseManager.getInstance().getLicenseProductVersion(null) < 6.0 || !isSSPRUserCountExceeded()) {
                  LicenseComponentUtil.assignLicenseComponentToUser(userLoginId, LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId());
                  logger.log(Level.INFO, "consumeUserLicense - license consumed for the user ::" + userLoginId);
               }
            } catch (Exception var2) {
               logger.log(Level.INFO, "Error in adding user to license ::" + userLoginId);
               throw new ADSSPException("adssp.exception.java.license.license_exceeded_contact_admin");
            }
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "consumeEMFALicense : Exception - " + var3.getMessage());
         throw new ADSSPException(var3.getMessage());
      }
   }

   public static void performDynamicLicenseConsumption(Long userLoginId) throws Exception {
      try {
         consumeSSPRLicenseIfNot(userLoginId);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "consumeDefaultUserLicenseIfNot : SSPR License limit exceeded hence consuming EMFA license - " + var2.getMessage());
         MFAUtil.consumeEMFALicenseIfNot(userLoginId, null, null);
      }
   }

   public static void consumeDefaultUserLicenseIfNot(Long userLoginId) throws Exception {
      consumeDefaultUserLicenseIfNot(userLoginId, null);
   }

   public static boolean isLicenseConsumptionRequired(Long userLoginId) {
      return userLoginId == null
         || !ADSSPRoleHandler.isTechnician(userLoginId)
         || !ADSSPRoleHandler.isADSSPUser(userLoginId) && PolicyHandler.getPolicyId(userLoginId) != null
         || !isUserLicensedForSSPR(userLoginId)
            && !LicenseComponentUtil.isUserLicensedForComponent(userLoginId, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId());
   }

   public static void consumeDefaultUserLicenseIfNot(Long userLoginId, Integer licenseComponent) throws Exception {
      try {
         if (isLicenseConsumptionRequired(userLoginId)) {
            if (LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0) {
               if (licenseComponent == null) {
                  performDynamicLicenseConsumption(userLoginId);
               } else if (licenseComponent == LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId()) {
                  MFAUtil.consumeEMFALicenseIfNot(userLoginId, null, null);
               } else if (licenseComponent == LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId()) {
                  consumeSSPRLicenseIfNot(userLoginId);
               }
            } else {
               consumeSSPRLicenseIfNot(userLoginId);
            }
         }
      } catch (Exception var3) {
         throw new ADSSPException("adssp.exception.java.license.license_exceeded_contact_admin");
      }
   }

   public static boolean isUserLicensedForSSPR(Long loginId) {
      return loginId > 0L && LicenseManager.getInstance().getLicenseProductVersion(null) >= 6.0 && !ADSSPRoleHandler.isDefaultAdmin(loginId)
         ? LicenseComponentUtil.isUserLicensedForComponent(loginId, LicenseComponentUtil.LICENSE_COMPONENT.SSPR.getComponentId())
         : true;
   }

   public static boolean isUserLicensedForSSPR(String loginName, String domainName) {
      Long loginId = ADSSPUserHandler.getLoginId(loginName, domainName);
      return isUserLicensedForSSPR(loginId);
   }

   public static Double getMaxCompatibleLicenseVersion(Integer appliedBuildNumber) {
      for (String key : LICENSE_VERSION_VS_BUILD_RELEASED.keySet()) {
         Integer buildnumber = Integer.parseInt(LICENSE_VERSION_VS_BUILD_RELEASED.get(key));
         if (appliedBuildNumber >= buildnumber) {
            return Double.parseDouble(key);
         }
      }

      return MINIMUM_VERSION;
   }

   public static void updateLicenseAppliedDetails(Wield wield, Double licenseVersion) {
      String licensenId = wield.getModuleProperties("LicenseDetails").getProperty("LicenseID");
      String licenseDetails = ADSSPPersUtil.getSyMParameter("APPLIED_LICENSE_DETAILS");
      if (licenseDetails == null || !new JSONObject(licenseDetails).optString("LICENSE_ID").equals(licensenId)) {
         JSONObject licenseDetailsObj = new JSONObject();
         licenseDetailsObj.put("LICENSE_VERSION_NUMBER", licenseVersion);
         licenseDetailsObj.put("LICENSE_ID", licensenId);
         licenseDetailsObj.put("LICENSE_APPLIED_BUILD_NUMBER", com.manageengine.ads.fw.util.CommonUtil.getBuildNumber());
         ADSSPPersUtil.updateSyMParameter("APPLIED_LICENSE_DETAILS", licenseDetailsObj.toString());
      }
   }
}
