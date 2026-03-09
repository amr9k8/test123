package com.manageengine.ads.fw.util;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.adapter.BackupDBParams;
import com.adventnet.db.adapter.BackupRestoreConfigurations.BACKUP_TYPE;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.authentication.ADSAuthenticator;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorHandler;
import com.manageengine.ads.fw.common.delegation.role.RoleConstants;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.db.backup.AutoBackupHandler;
import com.manageengine.ads.fw.db.backup.BackUpRestoreHandler;
import com.manageengine.ads.fw.db.backup.BackupDBUtil;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetHandler;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetUtil;
import com.manageengine.ads.fw.personalize.PersonalizeHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import com.me.tools.zcutil.ZCUtil;
import java.io.File;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class ProductDataProvider {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public String getCustomerID() {
      return new ZCUtil().getCreatorId();
   }

   public JSONObject getSAMLCertConfigDetails() {
      JSONObject certDetails = new JSONObject();

      try {
         certDetails.put("CN", CommonUtil.getProductTagName());
         certDetails.put("ORGANIZATIONALUNIT", "SSO");
         certDetails.put("ORGANIZATION", "ZohoCorp");
         certDetails.put("CITY", "Chennai");
         certDetails.put("STATE", "TN");
         certDetails.put("COUNTRYCODE", "IN");
         certDetails.put("VALIDITY", 1);
      } catch (Exception var3) {
         logger.log(Level.INFO, "error in getting certDetails " + var3.getMessage());
      }

      return certDetails;
   }

   public String getProductAccessUrl() {
      return this.getProductAccessUrl(false);
   }

   public String getProductAccessUrl(boolean excludeReverseProxy) {
      return CommonUtil.getProductAccessUrl(excludeReverseProxy);
   }

   public boolean isApplicationDomain(String domain) {
      return CommonUtil.getApplicationDomainName().equalsIgnoreCase(domain);
   }

   public boolean isAdminUser(String loginName, String domainName) {
      boolean isAdminUser = false;

      try {
         String adminUserName = this.getDefaultAdminCredentials().getString("ADMIN_USER_NAME");
         isAdminUser = loginName.equalsIgnoreCase(adminUserName)
            && AuthUtil.getUserId(loginName, domainName) == AuthUtil.getUserId(adminUserName, ADSAuthenticator.ADS_AUTHENTICATION);
      } catch (Exception var5) {
         logger.log(Level.INFO, "error in isAdminUser " + var5.getMessage());
      }

      return isAdminUser;
   }

   public JSONObject getDefaultAdminCredentials() {
      JSONObject credentials = new JSONObject();

      try {
         credentials.put("ADMIN_USER_NAME", "admin");
         credentials.put("SERVICE_NAME", "System");
         credentials.put("DEFAULT_PASSWORD", "admin");
         credentials.put("DOMAIN_NAME", ADSAuthenticator.ADS_AUTHENTICATION);
      } catch (Exception var3) {
         logger.log(Level.INFO, "error in getting getDefaultAdminCredentials " + var3.getMessage());
      }

      return credentials;
   }

   public JSONObject getOfflineDefaultAdminCredentials() {
      JSONObject data = new JSONObject();

      try {
         data.put("SALT", "12345678");
         data.put("PASSWORD", "Ok6/FqR5WtJY5UCLrnvjQQ==");
         data.put("DEFAULT_PASSWORD_ID", "1");
      } catch (Exception var3) {
         logger.log(Level.INFO, "error in getting getOfflineDefaultAdminCredentials " + var3.getMessage());
      }

      return data;
   }

   public String getAllAdminsMailAddress() {
      return null;
   }

   public JSONObject getIntegratedProductsAdditionalParams(Long productId) {
      return null;
   }

   public Locale getAdminLocale() {
      Locale locale = new Locale("en", "US");

      try {
         Long adminId = AuthUtil.getUserId("admin", CommonUtil.getApplicationDomainName());
         locale = I18NUtil.getLocale(I18NUtil.getLocaleId(adminId));
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }

      return locale;
   }

   public boolean isProductAdmin() {
      try {
         Credential credential = AuthUtil.getUserCredential();
         if (credential != null && credential.getDomainName().equals(CommonUtil.getApplicationDomainName())) {
            DataObject accountDO = AuthDBUtil.getAccountDO(credential.getLoginName(), "System", credential.getDomainName());
            List<String> rolesList = AuthDBUtil.getAuthorizedRoles(accountDO);

            for (String superAdminRole : RoleConstants.SUPER_ADMIN_ROLES) {
               if (rolesList.contains(superAdminRole)) {
                  return true;
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception - ", (Throwable)var8);
      }

      return false;
   }

   public JSONObject isDBSupported() {
      JSONObject dbData = new JSONObject();

      try {
         String bundledDBName = AutoBackupHandler.getDBName();
         logger.log(Level.INFO, "DBName from persistence : " + bundledDBName);
         if ("postgres".equalsIgnoreCase(bundledDBName)) {
            dbData.put("DB_SUPPORTED", true);
            return dbData;
         }

         if ("mssql".equalsIgnoreCase(bundledDBName)) {
            String supportStartsFrom = "10.0";
            if (RelationalAPI.getInstance() == null) {
               String confFileDir = System.getProperty("server.home") + File.separator + "conf";
               PersistenceInitializer.initialize(confFileDir);
               logger.log(Level.INFO, "DB Initialized");
            }

            String currentVersion = RelationalAPI.getInstance().getDBAdapter().getDBInitializer().getVersion();
            if (BackupDBUtil.compareVersion(currentVersion, "10.0") >= 0) {
               dbData.put("DB_SUPPORTED", true);
               return dbData;
            }

            dbData.put("ERROR_KEY", "ads.admin.autobackup.savesettings.dbversionnotsupported");
            dbData.put("DB_SUPPORTED", false);
            return dbData;
         }

         dbData.put("ERROR_KEY", "ads.admin.autobackup.savesettings.dbnotsupported");
         dbData.put("DB_SUPPORTED", false);
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return dbData;
   }

   public JSONArray getUserDelegatedRoles(HttpServletRequest request) {
      JSONArray userRoleIds = null;

      try {
         Long userId = UserHandler.getUserId();
         userRoleIds = ObjectFactory.getInstance().getRoleAdapter().getDelegatedRoles(userId);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while getting user roles:", (Throwable)var4);
      }

      return userRoleIds;
   }

   public void preResponseAction(HttpServletRequest request, HttpServletResponse response) {
   }

   public void restApiErrorResponseAction(HttpServletRequest request, HttpServletResponse response, String errorCode, String resultResponse) {
      try {
         if (errorCode.equals("00000008") || errorCode.equals("00000009")) {
            response.setStatus(401);
         }

         if (errorCode.equals("00000018")) {
            request.getRequestDispatcher("/adsf/jsp/layout/EmbedDashboardError.jsp").forward(request, response);
         } else {
            CommonUtil.setResponseText(response, resultResponse);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }
   }

   public URL getProxyURL() {
      URL url = null;

      try {
         String proxyProtocol = StartupUtil.getProductDetails("PROXY_PROTOCOL");
         String proxyHost = StartupUtil.getProductDetails("PROXY_HOST");
         String proxyPort = StartupUtil.getProductDetails("PROXY_PORT");
         if (!StrUtil.isEmpty(proxyProtocol) && !StrUtil.isEmpty(proxyHost) && !StrUtil.isEmpty(proxyPort)) {
            url = new URL(proxyProtocol, proxyHost, Integer.parseInt(proxyPort), "");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return url;
   }

   public String getBrowserTitle(HttpServletRequest request) {
      JSONObject personalizeSettings = PersonalizeHandler.getPersonalizeSettings(request);
      return personalizeSettings.optString("BROWSER_TITLE", CommonUtil.getProductName());
   }

   public JSONArray getAllDefaultAccounts() {
      JSONArray defaultAccounts = new JSONArray();

      try {
         String domainName = CommonUtil.getApplicationDomainName();
         JSONObject admin = new JSONObject();
         admin.put("USER_NAME", "admin");
         admin.put("SERVICE_NAME", "System");
         admin.put("DOMAIN_NAME", domainName);
         admin.put("DEFAULT_PASSWORD", "admin");
         admin.put("IS_DEFAULT_ADMIN", true);
         admin.put("FORCE_LOGIN_CHANGE_PASSWORD_ENABLED", true);
         admin.put("IS_ACTIVE", TechnicianUtil.isUserActive(CommonUtil.getUserId("admin", domainName)));
         defaultAccounts.put(admin);
         JSONObject operator = new JSONObject();
         operator.put("USER_NAME", "operator");
         operator.put("SERVICE_NAME", "System");
         operator.put("DOMAIN_NAME", domainName);
         operator.put("DEFAULT_PASSWORD", "admin");
         operator.put("IS_DEFAULT_ADMIN", false);
         operator.put("FORCE_LOGIN_CHANGE_PASSWORD_ENABLED", true);
         operator.put("IS_ACTIVE", TechnicianUtil.isUserActive(CommonUtil.getUserId("operator", domainName)));
         defaultAccounts.put(operator);
      } catch (DataAccessException var5) {
         logger.log(Level.INFO, "error in getting default accounts ", (Throwable)var5);
      }

      return defaultAccounts;
   }

   public boolean isColdStart() {
      return PersistenceInitializer.isColdStart();
   }

   public void updateConnectionRow(JSONObject conRow) {
   }

   public boolean isCentralizedRUSupported() {
      String productId = String.valueOf(CommonUtil.getProductId());
      JSONObject featuredProducts = FeatureUtil.getFeatures("CENTRALIZED_ROBO_UPDATER");
      return featuredProducts.has(productId) && featuredProducts.getJSONObject(productId).optBoolean("IS_ENABLED");
   }

   public boolean isAccessRestricted(String loginName, String domainName) {
      if (FeatureUtil.isFeatureEnabled("FORCE_DEFAULT_PASSWORD_RESET") && !ForcePasswordResetHandler.isDefaultAdmin(loginName, domainName)) {
         String accessToProductDisabled = ForcePasswordResetUtil.getResetPasswordParamValue("ACCESS_TO_PRODUCT_DISABLED");
         if (accessToProductDisabled != null && accessToProductDisabled.equalsIgnoreCase("true")) {
            return true;
         }
      }

      return false;
   }

   public void regenerateADSSecretKeys() {
      String[] keyNames = new String[]{"ADS_ENCRYPT_DECRYPT", "DBSYNC_ENCRYPT_DECRYPT", "RU_ENCRYPT_DECRYPT", "DOWNTIME_NOTIFY_ENCRYPT_DECRYPT"};
      this.regenerateADSSecretKeys(keyNames, false);
   }

   public void regenerateADSSecretKeys(String[] keyNames, boolean skipOverride) {
      try {
         int ADS_SECRETS_BLOCK_SIZE = 32;
         logger.log(Level.INFO, "Started generating random ADS secret keys");
         String tableName = "ADSSecretKeys";
         ArrayList<String> list = new ArrayList<>(Arrays.asList(keyNames));
         DataObject dataObject = DataAccess.get(tableName, (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator rowsIterator = dataObject.getRows(tableName);

            while (rowsIterator.hasNext()) {
               Row secretKeyRow = (Row)rowsIterator.next();
               String key = (String)secretKeyRow.get("SECRET_KEY");
               if (list.contains(key) && !skipOverride) {
                  secretKeyRow.set("SECRET_VALUE", StringUtil.generateRandomString(ADS_SECRETS_BLOCK_SIZE));
                  dataObject.updateRow(secretKeyRow);
               }

               list.remove(key);
            }
         }

         if (list.size() > 0) {
            Iterator rowsIterator = list.iterator();

            while (rowsIterator.hasNext()) {
               Row row = new Row(tableName);
               row.set("SECRET_KEY", rowsIterator.next());
               row.set("SECRET_VALUE", StringUtil.generateRandomString(ADS_SECRETS_BLOCK_SIZE));
               dataObject.addRow(row);
            }
         }

         CommonUtil.getPersistence(new boolean[0]).update(dataObject);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Error occurred while regenerating ADS Encryption keys.", (Throwable)var10);
      }
   }

   public String getTOTPAccountName(String loginName, String domainName, String accNameFormat) throws Exception {
      return ADSTwoFactorHandler.getUserNameFromPattern(loginName, domainName, accNameFormat);
   }

   public String getTOTPIssuerName() {
      return CommonUtil.getProductDisplayName();
   }

   public String getOAuthRefereURLPath() {
      return "/webclient/index.html#/admin/serversettings";
   }

   public String getFormattedDateTime(Long time) throws Exception {
      return TimeUtil.getSimpleDateFormat(new Date(time));
   }

   public String getDBBackupPassword(String fileName, String type) {
      String archivePassword = null;

      try {
         Class passwordProvider = Class.forName(BackUpRestoreHandler.getPasswordProvider());
         Object passwordProviderObj = passwordProvider.newInstance();
         if (type.equals("BACKUP")) {
            Method passwordProviderMethod = passwordProvider.getMethod("getPassword", Object.class);
            BackupDBParams backupDBParams = new BackupDBParams();
            backupDBParams.backupType = BACKUP_TYPE.FULL_BACKUP;
            backupDBParams.zipFileName = new File(fileName).getName();
            archivePassword = (String)passwordProviderMethod.invoke(passwordProviderObj, backupDBParams);
         } else {
            Method passwordProviderMethod = passwordProvider.getMethod("getPassword");
            archivePassword = (String)passwordProviderMethod.invoke(passwordProviderObj, null);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Error occurred in getDBBackupPassword ", (Throwable)var8);
      }

      return archivePassword;
   }

   public JSONObject getWebServerConnector(String httpPort, String httpsPort) {
      JSONObject connectorRow = new JSONObject();
      connectorRow.put("connectionTimeout", "20000");
      connectorRow.put("redirectPort", httpsPort);
      connectorRow.put("debug", "3");
      connectorRow.put("disableUploadTimeout", "true");
      connectorRow.put("acceptCount", "100");
      connectorRow.put("URIEncoding", "UTF-8");
      connectorRow.put("enableLookups", "false");
      connectorRow.put("maxThreads", "150");
      connectorRow.put("minSpareThreads", "25");
      connectorRow.put("maxSpareThreads", "75");
      connectorRow.put("name", "WebServer");
      connectorRow.put("port", httpPort);
      return connectorRow;
   }

   public Properties getAdditionalRestAPIParams(Long productId, Long apiId) {
      return null;
   }

   public boolean isAnyProductIntegrated() {
      return CommonUtil.isProductIntegrated();
   }

   public boolean isAuthorizedSSOTicket(Long userId, Long productId) {
      return true;
   }

   public String getmailCheckParam() {
      return null;
   }

   public String getProductApplicationDomainDisplayName() {
      return null;
   }

   public String maskInstallationDir(String path) {
      return path;
   }

   public String unmaskInstallationDir(String path) {
      return path;
   }

   public String getDowntimeAdminContact() {
      return null;
   }
}
