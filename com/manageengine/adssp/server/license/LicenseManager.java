package com.manageengine.adssp.server.license;

import com.adventnet.tools.prevalent.DataClass;
import com.adventnet.tools.prevalent.InputFileParser;
import com.adventnet.tools.prevalent.Wield;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.collections.ListUtils;
import org.json.JSONObject;

public class LicenseManager {
   private static LicenseManager licenseManager = null;
   public static final String GROUP_SUBSCRIPTION_COMPONENT = "DirectoryUpdate";
   public static final String PWD_SYNC_COMPONENT = "PasswordSync";
   public static final String GINACP_COMPONENT = "WinLogonExtension";
   public static final String CACHED_CRED_COMPONENT = "CachedCredential";
   public static final String WIN_TFA_COMPONENT = "WinLogonTFA";
   public static final String CONDITIONAL_ACCESS_COMPONENT = "ConditionalAccess";
   public static final String ENDPOINT_MFA_MODULE = "ENDPOINT_MFA";
   public static final String CLOUD_APPS_MFA_MODULE = "CLOUD_APPS_MFA";
   public static final String GINA_SSPR = "GINA_SSPR";
   public static final List<String> TOTAL_COMPONENTS = Arrays.asList("PasswordSelfService", "PasswordSelfServicePro", "DirectoryUpdate");
   public static final List<String> PASSWORD_PRO_COMPONENTS = Arrays.asList("WinLogonExtension", "PasswordSync");
   public static final List<String> FREE_COMPONENTS = Arrays.asList("ExpiryNotifier");
   public static final List<String> FREE_VERSION_RESTRICTED_MODULE = Arrays.asList(
      "WinLogonExtension", "CachedCredential", "WinLogonTFA", "ConditionalAccess", "GINA_SSPR"
   );
   public static final List<String> OLD_FREE_VERSION_RESTRICTED_MODULE = Arrays.asList("CLOUD_APPS_MFA");
   public static final List<String> PROFESSIONAL_VERSION_MODULES = Arrays.asList(
      "WinLogonExtension", "CachedCredential", "WinLogonTFA", "ConditionalAccess", "GINA_SSPR"
   );
   private String productName = null;
   private String userType = null;
   private String licenseType = null;
   private Double licenseProductVersion = null;
   private ArrayList<String> compList = null;
   private Hashtable<String, Properties> licenseProps = new Hashtable<>();
   private static Logger logger = Logger.getLogger(LicenseManager.class.getName());
   public static JSONObject componentVsTileName = new JSONObject();
   public static JSONObject componentVsReports = new JSONObject();

   private LicenseManager() {
   }

   public static LicenseManager getInstance() {
      try {
         if (licenseManager == null) {
            licenseManager = new LicenseManager();
            componentVsTileName = new JSONObject() {
               {
                  this.put(
                     "PasswordSelfService",
                     new String[]{
                        "PolicyConfiguration",
                        "GroupSubscription",
                        "Enrollment",
                        "pwdStrength",
                        "qaSetting",
                        "antiHack",
                        "DCConfiguration",
                        "LogonCustomization",
                        "schedule",
                        "RestrictUsersSettings",
                        "IAMApps",
                        "PasswordPolicyEnforcer",
                        "MobileAppDeployment"
                     }
                  );
                  this.put(
                     "PasswordSelfServicePro", new String[]{"IAMApps", "GinaPolicy", "Enrollment", "LogonCustomization", "schedule", "RestrictUsersSettings"}
                  );
                  this.put("ExpiryNotifier", new String[]{"SoonToExpire"});
                  this.put(
                     "DirectoryUpdate",
                     new String[]{"EmployeeSearch", "DirectorySelfService", "WorkflowConfiguration", "LogonCustomization", "schedule", "RestrictUsersSettings"}
                  );
                  this.put(
                     "common",
                     new String[]{
                        "TechnicianConfiguration",
                        "LogoCustomization",
                        "PersonaliseSettings",
                        "DBBackupSchedule",
                        "ConnectionSettings",
                        "ServerSettings",
                        "NTServiceSettings"
                     }
                  );
               }
            };
            componentVsReports = new JSONObject() {
               {
                  this.put(
                     "PasswordSelfService", new Integer[]{1, 2, 3, 4, 101, 102, 103, 104, 105, 106, 107, 108, 109, 110, 301, 302, 303, 304, 305, 306, 309}
                  );
                  this.put(
                     "PasswordSelfServicePro",
                     new Integer[]{1, 2, 3, 4, 101, 102, 103, 104, 105, 106, 107, 108, 109, 110, 301, 302, 303, 304, 305, 306, 309, 401, 402}
                  );
                  this.put("ExpiryNotifier", new Integer[]{110});
                  this.put("DirectoryUpdate", new Integer[]{1, 2, 3, 4, 103, 107, 108, 10001});
                  this.put("common", new Integer[]{111});
               }
            };
            if (licenseManager.isFreeTool() && System.getProperty("freeTool") == null) {
               System.setProperty("freeTool", "true");
               FileUtil.writePropertyToFile(
                  System.getProperty("server.dir") + File.separator + "conf" + File.separator + "system_properties.conf",
                  "freeTool",
                  "true",
                  false,
                  FileUtil.WHITE_LISTED_FILE_PATHS.PRODUCT_LICENSE
               );
            }
         }
      } catch (Exception var1) {
         var1.printStackTrace();
      }

      return licenseManager;
   }

   public String getProductName() {
      if (this.productName == null) {
         this.productName = Wield.getInstance().getProductName();
      }

      return this.productName;
   }

   public synchronized String getUserType() {
      if (this.userType == null) {
         try {
            this.userType = Wield.getInstance().getUserType();
            logger.log(Level.INFO, "User Type :: " + this.userType);
            if (this.userType == null) {
               this.userType = "";
            }

            if (this.userType.equals("") || "T".equals(this.userType) && this.isCompBasedLicense()) {
               this.userType = "F";
            }
         } catch (Exception var2) {
            var2.printStackTrace();
            this.userType = "F";
         }
      }

      return this.userType;
   }

   public synchronized String getLicenseType() {
      if (this.licenseType == null) {
         try {
            this.licenseType = Wield.getInstance().getLicenseTypeString();
            logger.log(Level.INFO, "License Type :: " + this.licenseType);
         } catch (Exception var2) {
            this.licenseType = "Standard";
            var2.printStackTrace();
         }
      }

      return this.licenseType;
   }

   public String getLicenseProperty(String moduleName, String propertyName) {
      Properties moduleProp = this.licenseProps.get(moduleName);
      if (moduleProp == null) {
         this.fillModuleProps(moduleName);
         moduleProp = this.licenseProps.get(moduleName);
         logger.log(Level.INFO, "Props of " + moduleName + " module :: " + moduleProp);
      }

      return moduleProp != null ? (String)moduleProp.get(propertyName) : null;
   }

   private synchronized void fillModuleProps(String moduleName) {
      Properties moduleProps = null;
      Wield wieldInst = Wield.getInstance();
      if (moduleName.equalsIgnoreCase("UserInfo")) {
         moduleProps = new Properties();
         moduleProps.put("expiryDate", wieldInst.getEvaluationExpiryDate());
         moduleProps.put("licenseType", wieldInst.getUserType());
         moduleProps.put("companyName", wieldInst.getCompanyName());
         Long daysToExpire = wieldInst.getEvaluationDays();
         moduleProps.put("daysToExpire", daysToExpire.toString());
         moduleProps.put("licensedTo", wieldInst.getCompanyName());
      } else {
         moduleProps = wieldInst.getModuleProperties(moduleName);
      }

      if (moduleProps != null) {
         this.licenseProps.put(moduleName, moduleProps);
      }
   }

   public void resetValues() {
      logger.log(Level.INFO, "resetValues of LicenseManager is Called");
      this.licenseProps = new Hashtable<>();
      this.licenseType = null;
      this.userType = null;
      this.compList = null;
      this.productName = null;
      this.licenseProductVersion = null;
   }

   public boolean isComponentLicensed(String componentName) {
      return Wield.getInstance().isModulePresent(componentName);
   }

   public boolean isModuleLicensed(String moduleName) {
      logger.log(Level.FINE, "MODULE NAME :: " + moduleName);
      List<String> freeVersionRestricted = this.getLicenseProductVersion(null) < 6.0 ? OLD_FREE_VERSION_RESTRICTED_MODULE : FREE_VERSION_RESTRICTED_MODULE;
      if ((!this.isTrial() || this.isFreeTool())
         && (!this.isFreeTool() || !LicenseUtil.isALLFeaturesEnabled() || freeVersionRestricted.contains(moduleName))
         && (!this.wasFreeTool() || !LicenseUtil.isALLFeaturesEnabled() || freeVersionRestricted.contains(moduleName))
         && !FREE_COMPONENTS.contains(moduleName)) {
         if ("ENDPOINT_MFA".equals(moduleName)) {
            return this.isEndpointMFAddonEnabled();
         } else if (this.isCompBasedLicense()) {
            logger.log(Level.FINE, "Components Based License");
            if (PASSWORD_PRO_COMPONENTS.contains(moduleName)) {
               moduleName = "PasswordSelfServicePro";
            }

            return moduleName.equalsIgnoreCase("MSSQL") ? true : this.isComponentLicensed(moduleName);
         } else if (!this.isProfessional() && PROFESSIONAL_VERSION_MODULES.contains(moduleName) && !this.isFree()) {
            logger.log(Level.FINE, moduleName + " is part of Professional Package.");
            return false;
         } else if (!"ConditionalAccess".equals(moduleName)
            && PROFESSIONAL_VERSION_MODULES.contains(moduleName)
            && licenseManager.getLicenseProductVersion(null) >= 6.0
            && this.isProfessional()
            && !this.isFree()
            && LicenseUtil.getPurchasedUserCountForSSPR() == 50) {
            return false;
         } else {
            return this.isFree() ? !freeVersionRestricted.contains(moduleName) : true;
         }
      } else {
         return true;
      }
   }

   public boolean isTrial() {
      return this.getUserType().equalsIgnoreCase("T");
   }

   public boolean isRegistered() {
      return this.getUserType().equalsIgnoreCase("R");
   }

   public boolean isFree() {
      return this.getUserType().equalsIgnoreCase("F");
   }

   public boolean isFreeTool() {
      String uType = "";
      uType = this.getUserType();
      return ("T".equalsIgnoreCase(uType) || "F".equalsIgnoreCase(uType)) && this.getLicenseType().equalsIgnoreCase("Components") || this.wasFreeTool();
   }

   public boolean wasFreeTool() {
      return this.isFree()
         && (!this.isFree() || !this.getLicenseType().equalsIgnoreCase("Components"))
         && "true".equalsIgnoreCase(System.getProperty("freeTool"));
   }

   public boolean isCompBasedLicense() {
      return this.getLicenseType().equalsIgnoreCase("Components") || this.wasFreeTool() && !LicenseUtil.isALLFeaturesEnabled();
   }

   public boolean isProfessional() {
      return this.getLicenseType().equalsIgnoreCase("Professional") || isEnterprise();
   }

   public boolean isStandard() {
      return this.getLicenseType().equalsIgnoreCase("Standard");
   }

   public static boolean isEnterprise() {
      String licenseType = getInstance().getLicenseType();
      return licenseType.equalsIgnoreCase("Enterprise");
   }

   public String getPurchasedComponents() {
      if (!this.isCompBasedLicense()) {
         return null;
      } else {
         if (this.compList == null) {
            this.compList = this.getPurchasedComponentsList();
         }

         return this.compList.toString();
      }
   }

   public ArrayList<String> getPurchasedComponentsList() {
      if (!this.isCompBasedLicense()) {
         return null;
      } else {
         if (this.compList == null) {
            this.compList = new ArrayList<>();

            for (String component : LicenseUtil.isFreeToolModule() && !LicenseUtil.isALLFeaturesEnabled()
               ? FREE_COMPONENTS
               : ListUtils.union(TOTAL_COMPONENTS, FREE_COMPONENTS)) {
               if (this.isModuleLicensed(component)) {
                  this.compList.add(component);
               }
            }
         }

         return this.compList;
      }
   }

   private boolean isEndpointMFAddonEnabled() {
      return true;
   }

   public Double getLicenseProductVersion(String licensePath) {
      if (this.licenseProductVersion == null) {
         try {
            if (licensePath == null) {
               licensePath = File.separator + "lib" + File.separator + "AdventNetLicense.xml";
            }

            String licenseFile = System.getProperty("server.dir") + licensePath;
            InputFileParser exp = new InputFileParser(licenseFile);
            DataClass data = exp.getDataClass();
            this.licenseProductVersion = Double.parseDouble(data.getDetails("ID").getProductVersion());
            String licenseDetails = ADSSPPersUtil.getSyMParameter("APPLIED_LICENSE_DETAILS");
            if (this.isRegistered() && licenseDetails != null) {
               JSONObject licenseDetailsObj = new JSONObject(licenseDetails);
               Double licenseAppliedVersion = licenseDetailsObj.optDouble("LICENSE_VERSION_NUMBER");
               Integer licenseAppliedBuildNumber = licenseDetailsObj.optInt("LICENSE_APPLIED_BUILD_NUMBER", 1000);
               String licenseSupportedBuild = LicenseUtil.LICENSE_VERSION_VS_BUILD_RELEASED.get(this.licenseProductVersion.toString());
               if (this.licenseProductVersion.equals(licenseAppliedVersion)
                  && (StringUtil.isEmpty(licenseSupportedBuild) || Integer.parseInt(licenseSupportedBuild) > licenseAppliedBuildNumber)) {
                  this.licenseProductVersion = LicenseUtil.getMaxCompatibleLicenseVersion(licenseAppliedBuildNumber);
                  logger.log(
                     Level.INFO,
                     "since the license "
                        + licenseAppliedVersion
                        + " applied in un-supported build, the license version changed to "
                        + this.licenseProductVersion
                        + " until applies new license"
                  );
               }
            }
         } catch (Exception var10) {
            logger.log(Level.SEVERE, "LicenseUtil :: getLicenseProductVersion - e", (Throwable)var10);
         }
      }

      return this.licenseProductVersion;
   }
}
