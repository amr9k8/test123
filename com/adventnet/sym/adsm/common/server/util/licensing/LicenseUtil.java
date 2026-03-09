package com.adventnet.sym.adsm.common.server.util.licensing;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.iam.security.SecurityUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.admin.authentication.EncryptDecrypt;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.metracker.METrackHandler;
import com.adventnet.sym.adsm.common.server.reports.AuditReportHandler;
import com.adventnet.sym.adsm.common.server.reports.LicensedUsersHandler;
import com.adventnet.sym.adsm.common.server.taskengine.ProductUsageMailer;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.adventnet.sym.adsm.common.server.util.WrapperUtil;
import com.adventnet.tools.prevalent.CMDClass;
import com.adventnet.tools.prevalent.Component;
import com.adventnet.tools.prevalent.DataClass;
import com.adventnet.tools.prevalent.Details;
import com.adventnet.tools.prevalent.InputFileParser;
import com.adventnet.tools.prevalent.Validation;
import com.adventnet.tools.prevalent.Wield;
import com.manageengine.ads.fw.license.ADSLicenseUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.Properties;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class LicenseUtil extends ADSLicenseUtil {
   private static Logger logger = Logger.getLogger(LicenseUtil.class.getName());
   private static final String[] PWD_SELF_SERVICE_COMPONENTS = new String[]{"PasswordSelfService", "PasswordSelfServicePro"};
   private static final int LICENSED_USER_LIMIT_COUNT = 50;
   private static final float LICENSED_USER_LIMIT_PERCENTAGE = 20.0F;
   private static final String NOTIFY_ADMIN_REG = "NOTIFY_ADMIN_REG";
   private static final String NOTIFY_INSTALL_SERVICE = "NOTIFY_INSTALL_SERVICE";
   private static final String NOTIFY_REG_STATUS = "NOTIFY_REG_STATUS";
   private static final String NOTIFY_SERVICE_STATUS = "NOTIFY_SERVICE_STATUS";
   private static final int ONE_MILLION = 1000000;
   public static final String LICENSE_WARNING = "LICENSE_WARNING";
   public static final String LICENSE_BUTTON_TEXT = "LICENSE_BUTTON_TEXT";
   public static final String LICENSE_WARNING_ICON = "LICENSE_WARNING_ICON";
   public static final String IS_MODULE_LICENSED = "IS_MODULE_LICENSED";
   public static final String IS_TRIAL_USER = "IS_TRIAL_USER";
   private static Properties productDetails = null;

   public static boolean isMSSQLSupported() {
      return LicenseManager.getInstance().isModuleLicensed("MSSQL");
   }

   public static int getUsedSSPRLicenseCount() {
      return LicensedUsersHandler.getUsedSSPRLicenseCount();
   }

   public static int getPurchasedUserCountForSSPR() {
      String userCount = LicenseManager.getInstance().getLicenseProperty("DomainUsers", "NumberOfUsers");
      return userCount == null ? 50 : Integer.parseInt(userCount);
   }

   public static int getPurchasedDomains() {
      String count = LicenseManager.getInstance().getLicenseProperty("Domains", "NumberOfDomains");
      return count == null ? 100 : Integer.parseInt(count);
   }

   public static boolean isUserCountExceeded() throws ADSSPException {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      int usedCount = getUsedSSPRLicenseCount();
      int purchasedCount = getPurchasedUserCountForSSPR();
      if (usedCount >= purchasedCount) {
         LicenseManager licManager = LicenseManager.getInstance();
         logger.log(Level.INFO, "Used License Count :: " + usedCount + " :::: Purchased Count :: " + purchasedCount);
         if (!licManager.isFree() && !licManager.isTrial()) {
            throw new ADSSPException(MessageFormat.format(rb.getString("adssp.exception.java.license.purchase_restrict_array"), purchasedCount));
         } else {
            throw new ADSSPException("adssp.exception.java.license.license_exceeded_contact_admin");
         }
      } else {
         return false;
      }
   }

   public static boolean isUnlimitedUserLicense() {
      int purchasedCount = getPurchasedUserCountForSSPR();
      return purchasedCount >= 1000000;
   }

   public static JSONObject getLicenseInfo() {
      JSONObject licenseInfo = null;
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         licenseInfo = new JSONObject();
         int purchaseCount = getPurchasedUserCountForSSPR();
         int usedUsersCount = getUsedSSPRLicenseCount();
         int enrollCount = LicensedUsersHandler.getEnrolledUsersCount();
         int unusedUserCount = purchaseCount - usedUsersCount;
         int nonEnrollCount = usedUsersCount - enrollCount;
         String purchasedCount = String.valueOf(purchaseCount);
         String unUsedCount = String.valueOf(unusedUserCount);
         if (purchaseCount >= 1000000) {
            unUsedCount = purchasedCount = rb.getString("adssp.tab.license.text.unlimited_license");
         }

         licenseInfo.put("PURCHASED_USER_COUNT", purchasedCount);
         licenseInfo.put("USED_USER_COUNT", String.valueOf(usedUsersCount));
         licenseInfo.put("ENROLLED_USER_COUNT", String.valueOf(enrollCount));
         licenseInfo.put("UNUSED_USER_COUNT", unUsedCount);
         licenseInfo.put("NON_ENROLL_USER_COUNT", String.valueOf(nonEnrollCount));
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return licenseInfo;
   }

   public static String getPurchasedUserCountDisplayName() {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      int purchasedCount = getPurchasedUserCountForSSPR();
      String usersCountName = String.valueOf(purchasedCount);
      if (purchasedCount >= 1000000) {
         usersCountName = rb.getString("adssp.tab.license.text.unlimited_license");
      }

      return usersCountName;
   }

   public static boolean isUserCountLimitReached() throws Exception {
      JSONObject result = isLicenseLimitReached();
      return result.has("IS_LIMIT_REACHED") ? result.getBoolean("IS_LIMIT_REACHED") : false;
   }

   public static JSONObject isLicenseLimitReached() {
      JSONObject result = new JSONObject();

      try {
         boolean isLimitReached = false;
         int usedCount = getUsedSSPRLicenseCount();
         int purchasedCount = getPurchasedUserCountForSSPR();
         int unusedCount = purchasedCount - usedCount;
         String notifyUnusedLicLimit = ADSSPPersUtil.getSyMParameter("NOTIFY_UNUSED_LICENSE_LIMIT") != null
            ? ADSSPPersUtil.getSyMParameter("NOTIFY_UNUSED_LICENSE_LIMIT")
            : "50";
         if (unusedCount != -1 && unusedCount <= Integer.parseInt(notifyUnusedLicLimit)) {
            isLimitReached = true;
         }

         result.put("IS_LIMIT_REACHED", isLimitReached);
         result.put("PURCHASED_LIC_COUNT", purchasedCount);
         result.put("USED_LIC_COUNT", usedCount);
         result.put("UNUSED_LIC_COUNT", unusedCount);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return result;
   }

   public static String getLicenseStatus(HttpServletRequest request) {
      String licenseStatus = null;
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      LicenseManager licManager = LicenseManager.getInstance();

      try {
         boolean isMSSQL = CommonUtil.isMSSQL();
         String expiryDate = licManager.getLicenseProperty("UserInfo", "expiryDate");
         boolean isFreeTool = licManager.isFreeTool();
         boolean wasFreeTool = licManager.wasFreeTool();
         if (isFreeTool || wasFreeTool) {
            expiryDate = "never";
         }

         if (licManager.isFree() && !isFreeTool && !wasFreeTool) {
            licenseStatus = rb.getString("adssp.layout.component.text.license_expired_msg");
         } else if (isMSSQL && !isMSSQLSupported()) {
            licenseStatus = rb.getString("adssp.layout.component.text.license_upgrade_prof_mssql_support");
         } else if (!expiryDate.equalsIgnoreCase("never")) {
            JSONObject licenseDetails = com.manageengine.ads.fw.license.LicenseManager.getLicenseDetails();
            String expireInDays = licenseDetails.has("DAYS_TO_EXPIRE") ? licenseDetails.optString("DAYS_TO_EXPIRE", null) : null;
            int daysToExpire = expireInDays != null ? Integer.parseInt(expireInDays) : 0;
            if (daysToExpire > 0) {
               if (licManager.isTrial()) {
                  licenseStatus = daysToExpire < 15
                     ? MessageFormat.format(rb.getString("adssp.layout.component.text.evaluation_expiry_msg"), daysToExpire)
                     : "adssp.layout.component.text.purchase_now";
               } else if (licManager.isRegistered() && daysToExpire < 30) {
                  licenseStatus = MessageFormat.format(rb.getString("adssp.layout.component.text.license_expiry"), daysToExpire);
               }
            } else if (daysToExpire < 0 || getLongForPdtExpiryDate(expiryDate) < System.currentTimeMillis()) {
               licenseStatus = rb.getString("adssp.layout.component.text.license_got_expried");
               String licensePath = System.getProperty("server.home") + File.separator + "lib" + File.separator + "Free.xml";
               String status = applyAdventNetLicense(request, licensePath);
               if ("adssp.tabcomponents.license.upgraded".equals(status)) {
                  licenseStatus = rb.getString("adssp.layout.component.text.license_expired_msg");
               }
            } else if (daysToExpire == 0) {
               licenseStatus = rb.getString("adssp.layout.component.text.license_gonna_expire_today");
            }
         } else if (expiryDate.equalsIgnoreCase("never")) {
            String amsExpiry = licManager.getLicenseProperty("AMS", "Expiry");
            if (amsExpiry != null) {
               SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
               Date amsExpiryDate = sdf.parse(amsExpiry);
               Date currentDate = new Date();
               long diff = amsExpiryDate.getTime() - currentDate.getTime();
               long days = diff / 86400000L;
               if (days > 0L && days < 30L) {
                  licenseStatus = MessageFormat.format(rb.getString("adssp.layout.component.text.ams_expiry_msg"), days);
               } else if (days < 0L) {
                  licenseStatus = rb.getString("adssp.layout.component.text.ams_license_got_expried");
               } else if (days == 0L) {
                  licenseStatus = rb.getString("adssp.layout.component.text.ams_license_expires_today");
               }
            }
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      return licenseStatus;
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
         var5.printStackTrace();
      }

      return upgradeStatus;
   }

   public static String applyAdventNetLicense(HttpServletRequest request, String licensePath) {
      String upgradeStatus = "";

      try {
         LicenseManager licMgr = LicenseManager.getInstance();
         boolean isFreeTool = licMgr.isFreeTool();
         if (isValidLicense(licensePath)) {
            upgradeStatus = "adssp.tabcomponents.license.upgraded";
            System.setProperty("licenseType", Validation.getInstance().getUserType());
            request.getSession().setAttribute("licenseType", Validation.getInstance().getUserType());
            licMgr.resetValues();
            com.manageengine.adssp.server.license.LicenseManager newLicMgr = com.manageengine.adssp.server.license.LicenseManager.getInstance();
            newLicMgr.resetValues();
            if (isFreeTool && !licMgr.isFree() && licMgr.wasFreeTool()) {
               System.setProperty("freeTool", "false");
               CommonUtil.writeToFile(
                  System.getProperty("server.dir") + File.separator + "conf" + File.separator + "system_properties.conf", "freeTool", "false", false
               );
            }
         } else {
            upgradeStatus = "adssp.tabcomponents.license.enter_valid_license";
         }

         if ("adssp.tabcomponents.license.upgraded".equals(upgradeStatus) && ClusterUtil.isClusteringEnabled()) {
            com.manageengine.adssp.server.license.LicenseUtil.applyLicenseInClusterNodes(licensePath.replace(System.getProperty("server.dir"), ""), null);
         }
      } catch (Exception var6) {
         upgradeStatus = "adssp.tabcomponents.license.contact_sales";
         var6.printStackTrace();
      }

      return upgradeStatus;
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
            DataObject obj = CommonUtil.getPersistence().get("ADSSMSProvider", c);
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
         var13.printStackTrace();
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
         var5.printStackTrace();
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
      } catch (FileNotFoundException var22) {
         logger.log(Level.WARNING, "Exception while storing the licence file under license directory ", (Throwable)var22);
         throw var22;
      } catch (IOException var23) {
         logger.log(Level.WARNING, "Exception while storing the licence file under license directory ", (Throwable)var23);
         throw var23;
      } finally {
         try {
            if (fout != null) {
               fout.close();
            }
         } catch (Exception var21) {
            var21.printStackTrace();
         }

         try {
            if (fileInput != null) {
               fileInput.close();
            }
         } catch (Exception var20) {
            var20.printStackTrace();
         }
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
            var2.printStackTrace();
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

   public static ArrayList getPurchasedComponentReports() {
      return getPurchasedComponentItems("reports");
   }

   public static ArrayList getPurchasedComponentTileNames() {
      return getPurchasedComponentItems("tiles");
   }

   public static ArrayList getPurchasedComponentItems(String itemType) {
      ArrayList items = new ArrayList();

      try {
         ArrayList<String> compList = LicenseManager.getInstance().getPurchasedComponentsList();
         if (isFreeToolModule() && compList != null) {
            LicenseManager.getInstance();
            JSONObject obj = LicenseManager.componentVsTileName;
            if (itemType.equalsIgnoreCase("reports")) {
               LicenseManager.getInstance();
               obj = LicenseManager.componentVsReports;
            }

            for (String component : compList) {
               Object[] tileNames = (Object[])obj.get(component);
               if (items.isEmpty()) {
                  items = new ArrayList<>(Arrays.asList(tileNames));
               } else {
                  items.addAll(Arrays.asList(tileNames));
               }
            }

            items.addAll(Arrays.asList((Object[])obj.get("common")));
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return items;
   }

   public static ArrayList arrangeTabs(ArrayList<Properties> tabList) {
      ArrayList<Properties> newTabList = new ArrayList<>();

      try {
         ArrayList<String> compList = LicenseManager.getInstance().getPurchasedComponentsList();
         if (LicenseManager.getInstance().isFreeTool() && compList != null && compList.size() == 1 && compList.get(0).equalsIgnoreCase("ExpiryNotifier")) {
            String[] tabOrder = new String[]{"configuration", "reports", "admin", "support"};

            for (String tabName : tabOrder) {
               for (Properties tabProp : tabList) {
                  if (tabProp.getProperty("id").equals(tabName)) {
                     newTabList.add(tabProp);
                     break;
                  }
               }
            }
         } else {
            newTabList = tabList;
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return newTabList;
   }

   public static boolean isDirUpdPurchased() {
      boolean purchased = true;

      try {
         ArrayList<String> compList = LicenseManager.getInstance().getPurchasedComponentsList();
         if (LicenseManager.getInstance().isFreeTool() && compList != null && !compList.contains("DirectoryUpdate")) {
            purchased = false;
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return purchased;
   }

   public static void changeFeaturesStatus(String status) {
      ADSSPPersUtil.updateSyMParameter("ENABLE_ALL_FEATURES", status);
      Wield.getInstance().validateInvoke("License Manager", ".", false, "lib", true);
      LicenseManager.getInstance().resetValues();
   }

   public static boolean isALLFeaturesEnabled() {
      boolean result = true;
      String isEnabled = ADSSPPersUtil.getSyMParameter("ENABLE_ALL_FEATURES");
      if (isEnabled == null || isEnabled != null && isEnabled.equalsIgnoreCase("false")) {
         result = false;
      }

      return result;
   }

   public static boolean isAmsLicense() {
      try {
         JSONObject licenseDetails = com.manageengine.ads.fw.license.LicenseManager.getLicenseDetails();
         String expiryDate = licenseDetails.has("EXPIRY_DATE") ? licenseDetails.optString("EXPIRY_DATE", null) : null;
         if ("never".equalsIgnoreCase(expiryDate)) {
            return true;
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return false;
   }

   public static JSONObject getNotifyStatus() {
      JSONObject notifyStatus = new JSONObject();
      long pwdExpiryNotifyCount = 0L;
      boolean regNotify = false;
      boolean installServiceNotify = false;
      boolean isFreeTool = false;
      boolean notifyUsage = false;
      boolean isRegNotiTerminated = false;
      boolean isRegLater = false;
      boolean isServLater = false;
      boolean isInstalledAsService = false;
      String isRegLate = ADSSPPersUtil.getSyMParameter("NOTIFY_REG_STATUS");
      String isSerLate = ADSSPPersUtil.getSyMParameter("NOTIFY_SERVICE_STATUS");
      String firstLogInTime = ADSSPPersUtil.getSyMParameter("FIRST_LOG_IN");
      Long days = 0L;
      if (firstLogInTime == null) {
         ADSSPPersUtil.updateSyMParameter("FIRST_LOG_IN", String.valueOf(System.currentTimeMillis()));
      } else {
         Long currentTimeInMillis = System.currentTimeMillis();
         Long diffInMillis = currentTimeInMillis - Long.parseLong(firstLogInTime);
         days = diffInMillis / 86400000L;
      }

      try {
         if (days > 15L) {
            isInstalledAsService = WrapperUtil.isInstalledAsService();
            isFreeTool = LicenseManager.getInstance().isFreeTool() || LicenseManager.getInstance().wasFreeTool();
            if (AuditReportHandler.isAuditTableExist("SSPSTEMailAudit")) {
               pwdExpiryNotifyCount = METrackHandler.getCount(
                  new String[]{"ACTION_NAME"},
                  new String[]{"adssp.reports.audit_report.notification_delivery_report.password_expire_notificaiton"},
                  "SSPSTEMailAudit"
               );
            }

            notifyUsage = pwdExpiryNotifyCount > 50L;
            if (!isInstalledAsService) {
               isServLater = isSerLate != null && isSerLate.equalsIgnoreCase("LATER");
               installServiceNotify = ProductUsageMailer.isNotifyAllowed("NOTIFY_INSTALL_SERVICE", 15);
            } else {
               regNotify = ProductUsageMailer.isNotifyAllowed("NOTIFY_ADMIN_REG", 15);
               isRegLater = isRegLate != null && isRegLate.equalsIgnoreCase("LATER");
            }
         }

         notifyStatus.put("REG_NOTIFY", regNotify && isFreeTool && notifyUsage);
         notifyStatus.put("INS_SRV_NOTIFY", installServiceNotify && isFreeTool && !isInstalledAsService && notifyUsage);
         notifyStatus.put("IS_REG_LATER", isRegLater && notifyUsage && isFreeTool);
         notifyStatus.put("IS_SERV_LATER", isServLater && isFreeTool && !isInstalledAsService && notifyUsage);
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      return notifyStatus;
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
         var5.printStackTrace();
      }

      return paramArray;
   }

   public static boolean isTrialExpired() {
      LicenseManager licManager = LicenseManager.getInstance();
      boolean isFreeTool = licManager.isFreeTool();
      boolean wasFreeTool = licManager.wasFreeTool();
      return licManager.isFree() && !isFreeTool && !wasFreeTool;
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

   public static boolean isValidLicense(String licensePath) {
      boolean status = true;

      try {
         InputFileParser parse = new InputFileParser(licensePath);
         DataClass data = parse.getDataClass();
         ArrayList licenseMap = data.getDetails();
         Details details = (Details)licenseMap.get(1);
         ArrayList componentsVector = details.getComponents();
         ArrayList<String> detailsList = new ArrayList<>(Arrays.asList("NumberOfDomains", "NumberOfUsers", "NumberOfSMS"));

         for (int i = 0; i < componentsVector.size(); i++) {
            Component comp = (Component)componentsVector.get(i);
            ArrayList list = comp.getProperties();
            if (detailsList.contains(list.get(0))) {
               int value = Integer.parseInt((String)list.get(1));
            } else if (list.size() > 2 && detailsList.contains(list.get(2))) {
               int var17 = Integer.parseInt((String)list.get(3));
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
         status = wield.doValidation(existingLicenseFile, user, licensePath, false, true);
         if (status) {
            Validation valid = Validation.getInstance();
            valid.copyLicenseFile(System.getProperty("server.home"), licensePath);
         }
      } catch (Exception var15) {
         status = false;
         var15.printStackTrace();
      }

      return status;
   }

   public static boolean isModuleLicensed(String componentName, JSONObject response, ADSSPResourceBundle rb) {
      try {
         LicenseManager licenseManager = LicenseManager.getInstance();
         String licenseWarning = "";
         String licenseButtonText = "adssp.common.button.buy_now";
         boolean isComponentBasedLicense = licenseManager.isCompBasedLicense();
         boolean isTrialUser = licenseManager.isTrial();
         if (componentName.equalsIgnoreCase("free")) {
            if (isTrialUser) {
               licenseWarning = rb.getString("adssp.common.text.license_msg.expiry_notifier_free");
            }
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
            } else if (!licenseManager.isProfessional()) {
               licenseWarning = rb.getString("adssp.common.text.std_profess");
            }
         }

         if (!licenseWarning.isEmpty()) {
            response.put("LICENSE_BUTTON_TEXT", rb.getString(licenseButtonText));
            response.put("LICENSE_WARNING", licenseWarning);
            response.put("IS_TRIAL_USER", isTrialUser);
         }

         return licenseWarning.isEmpty();
      } catch (Exception var10) {
         var10.printStackTrace();
         return false;
      }
   }
}
