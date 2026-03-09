package com.manageengine.ads.fw.authentication.twofactor;

import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.authentication.ADSAuthDO;
import com.manageengine.ads.fw.authentication.ADSAuthenticatorUtil;
import com.manageengine.ads.fw.authentication.twofactor.impl.ADSBackupVerificationCode;
import com.manageengine.ads.fw.authentication.twofactor.impl.ADSDuoWebAuthenticator;
import com.manageengine.ads.fw.authentication.twofactor.impl.ADSRSAAuthenticator;
import com.manageengine.ads.fw.authentication.twofactor.impl.ADSRadiusAuthenticator;
import com.manageengine.ads.fw.authentication.twofactor.impl.rsa.RSASDKConnector;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.common.util.FileUtil;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.mail.MailAction;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.onpremise.delegation.TechnicianHandler;
import com.manageengine.ads.fw.onpremise.util.ProxyUtil;
import com.manageengine.ads.fw.personalize.PersonalizeHandler;
import com.manageengine.ads.fw.security.CipherUtil;
import com.manageengine.ads.fw.sms.SMSHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ConnectionUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.io.File;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.URLEncoder;
import java.sql.Timestamp;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.TimeZone;
import java.util.TreeMap;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.io.FileUtils;
import org.apache.commons.lang3.StringEscapeUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSTwoFactorHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static final String RADIUS_SERVER_PROTOCOLS = "[{\"SERVER_VALUE\":\"PAP\",\"CLIENT_VALUE\":\"PAP\"},{\"SERVER_VALUE\":\"CHAP\",\"CLIENT_VALUE\":\"CHAP\"},{\"SERVER_VALUE\":\"MSCHAP\",\"CLIENT_VALUE\":\"MSCHAP\"},{\"SERVER_VALUE\":\"MSCHAP2\",\"CLIENT_VALUE\":\"MSCHAP2\"}]";
   private static final String RADIUS_USERNAME_OPTIONS = "[{\"SERVER_VALUE\":\"%domainDNSName%\",\"CLIENT_VALUE\":\"domain_dns_name\"},{\"SERVER_VALUE\":\"%domainFlatName%\",\"CLIENT_VALUE\":\"domain_flat_name\"},{\"SERVER_VALUE\":\"%userName%\",\"CLIENT_VALUE\":\"user_name\"},{\"SERVER_VALUE\":\"%capsDomainDNSName%\",\"CLIENT_VALUE\":\"DOMAIN_DNS_NAME\"},{\"SERVER_VALUE\":\"%capsDomainFlatName%\",\"CLIENT_VALUE\":\"DOMAIN_FLAT_NAME\"},{\"SERVER_VALUE\":\"%capsUserName%\",\"CLIENT_VALUE\":\"USER_NAME\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]";
   private static final String RADIUS_USERNAME_SEPARATOR = "[{\"SERVER_VALUE\":\"%\\\\%\",\"CLIENT_VALUE\":\"\\\\\"},{\"SERVER_VALUE\":\"%@%\",\"CLIENT_VALUE\":\"@\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]";
   private static final String RADIUS_TIME_OUT_OPTIONS = "[{\"SERVER_VALUE\":\"5\",\"CLIENT_VALUE\":\"5\"},{\"SERVER_VALUE\":\"10\",\"CLIENT_VALUE\":\"10\"},{\"SERVER_VALUE\":\"15\",\"CLIENT_VALUE\":\"15\"},{\"SERVER_VALUE\":\"20\",\"CLIENT_VALUE\":\"20\"}]";
   private static final String DUO_USERNAME_OPTIONS = "[{\"SERVER_VALUE\":\"%domainDNSName%\",\"CLIENT_VALUE\":\"domain_dns_name\"},{\"SERVER_VALUE\":\"%domainFlatName%\",\"CLIENT_VALUE\":\"domain_flat_name\"},{\"SERVER_VALUE\":\"%userName%\",\"CLIENT_VALUE\":\"user_name\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]";
   private static final String DUO_USERNAME_SEPARATOR = "[{\"SERVER_VALUE\":\"%\\\\%\",\"CLIENT_VALUE\":\"\\\\\"},{\"SERVER_VALUE\":\"%@%\",\"CLIENT_VALUE\":\"@\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]";
   private static final String RSA_USERNAME_OPTIONS = "[{\"SERVER_VALUE\":\"%domainDNSName%\",\"CLIENT_VALUE\":\"domain_dns_name\"},{\"SERVER_VALUE\":\"%domainFlatName%\",\"CLIENT_VALUE\":\"domain_flat_name\"},{\"SERVER_VALUE\":\"%userName%\",\"CLIENT_VALUE\":\"user_name\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]";
   private static final String RSA_USERNAME_SEPARATOR = "[{\"SERVER_VALUE\":\"%\\\\%\",\"CLIENT_VALUE\":\"\\\\\"},{\"SERVER_VALUE\":\"%@%\",\"CLIENT_VALUE\":\"@\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]";
   private static final String CUSTOM_TOTP_ACC_NAME_FORMAT_OPTIONS = "[{\"SERVER_VALUE\":\"%domainDNSName%\",\"CLIENT_VALUE\":\"domain_dns_name\"},{\"SERVER_VALUE\":\"%domainFlatName%\",\"CLIENT_VALUE\":\"domain_flat_name\"},{\"SERVER_VALUE\":\"%userName%\",\"CLIENT_VALUE\":\"user_name\"},{\"SERVER_VALUE\":\"%capsDomainDNSName%\",\"CLIENT_VALUE\":\"DOMAIN_DNS_NAME\"},{\"SERVER_VALUE\":\"%capsDomainFlatName%\",\"CLIENT_VALUE\":\"DOMAIN_FLAT_NAME\"},{\"SERVER_VALUE\":\"%capsUserName%\",\"CLIENT_VALUE\":\"USER_NAME\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]";
   private static final String CUSTOM_TOTP_ACC_NAME_FORMAT_SEPARATOR = "[{\"SERVER_VALUE\":\"%\\\\%\",\"CLIENT_VALUE\":\"\\\\\"},{\"SERVER_VALUE\":\"%@%\",\"CLIENT_VALUE\":\"@\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]";
   private static final String CUSTOM_TOTP_PASSCODE_LENGTH_OPTIONS = "[{\"SERVER_VALUE\":\"6\",\"CLIENT_VALUE\":\"6\"},{\"SERVER_VALUE\":\"7\",\"CLIENT_VALUE\":\"7\"},{\"SERVER_VALUE\":\"8\",\"CLIENT_VALUE\":\"8\"}]";
   private static final String CUSTOM_TOTP_PASSCODE_EXP_TIME_OPTIONS = "[{\"SERVER_VALUE\":\"10\",\"CLIENT_VALUE\":\"10\"},{\"SERVER_VALUE\":\"15\",\"CLIENT_VALUE\":\"15\"},{\"SERVER_VALUE\":\"20\",\"CLIENT_VALUE\":\"20\"},{\"SERVER_VALUE\":\"25\",\"CLIENT_VALUE\":\"25\"},{\"SERVER_VALUE\":\"30\",\"CLIENT_VALUE\":\"30\"},{\"SERVER_VALUE\":\"35\",\"CLIENT_VALUE\":\"35\"},{\"SERVER_VALUE\":\"40\",\"CLIENT_VALUE\":\"40\"},{\"SERVER_VALUE\":\"45\",\"CLIENT_VALUE\":\"45\"},{\"SERVER_VALUE\":\"50\",\"CLIENT_VALUE\":\"50\"},{\"SERVER_VALUE\":\"55\",\"CLIENT_VALUE\":\"55\"},{\"SERVER_VALUE\":\"60\",\"CLIENT_VALUE\":\"60\"}]";
   private static final String CUSTOM_TOTP_PASSCODE_HASH_ALGORITHM_OPTIONS = "[{\"SERVER_VALUE\":\"SHA1\",\"CLIENT_VALUE\":\"SHA1\"},{\"SERVER_VALUE\":\"SHA256\",\"CLIENT_VALUE\":\"SHA256\"},{\"SERVER_VALUE\":\"SHA512\",\"CLIENT_VALUE\":\"SHA512\"}]";
   public static final String IMAGE_LOCATION = File.separator
      + "images"
      + File.separator
      + "adsf"
      + File.separator
      + "common"
      + File.separator
      + "logos"
      + File.separator
      + "totp"
      + File.separator;
   private static Map<Long, JSONObject> modeIdMap = null;
   private static String bvcVSUser = "ADSTFABVCUserEnrollement";

   public static boolean isTwoFactorAuthEnabled() {
      Boolean isTwoFactorAuthEnabled = Boolean.FALSE;

      try {
         if (isTwoFactorConfigEnabled()) {
            isTwoFactorAuthEnabled = isTwoFactorModeEnabled();
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }

      return isTwoFactorAuthEnabled;
   }

   private static boolean isTwoFactorConfigEnabled() {
      boolean status = Boolean.FALSE;

      try {
         String productTagName = CommonUtil.getProductTagName();
         Long productId = CommonUtil.getProductId();
         JSONObject features = FeatureUtil.getFeatures("CENTRALIZED_TFA");
         JSONObject featureDetails = features.has(productId.toString()) ? features.getJSONObject(productId.toString()) : new JSONObject();
         if (featureDetails.has("IS_ENABLED") && featureDetails.getBoolean("IS_ENABLED")) {
            String productsList = CommonUtil.getCentralizedSettings("TFA_ENABLED_PRODUCTS");
            JSONObject configuredProducts = productsList != null ? new JSONObject(productsList) : new JSONObject();
            if (configuredProducts.has(productTagName) && configuredProducts.getBoolean(productTagName)) {
               status = Boolean.TRUE;
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
      }

      return status;
   }

   private static boolean isTwoFactorModeEnabled() {
      boolean modeStatus = Boolean.FALSE;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSTFAProviderModes", "ENABLED"), Boolean.TRUE, 0);
         criteria = criteria.and(Column.getColumn("ADSTFAProviderModes", "IS_PRIMARY"), Boolean.TRUE, 0);
         DataObject dobj = CommonUtil.getCachedPersistence().get("ADSTFAProviderModes", criteria);
         if (!dobj.isEmpty()) {
            modeStatus = Boolean.TRUE;
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }

      return modeStatus;
   }

   public static boolean getDefaultTrustState() {
      boolean state = Boolean.FALSE;

      try {
         String enableTrust = CommonUtil.getProductParamValue("TFA_ENABLE_TRUST_BY_DEFAULT");
         if (enableTrust != null) {
            state = Boolean.parseBoolean(enableTrust);
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }

      return state;
   }

   public static void setTwoFactorConfigStatus(Boolean isEnabled) {
      try {
         String productTagName = CommonUtil.getProductTagName();
         String tfaSettings = CommonUtil.getCentralizedSettings("TFA_ENABLED_PRODUCTS");
         JSONObject tfaEnabledProducts = tfaSettings != null ? new JSONObject(tfaSettings) : new JSONObject();
         if (!tfaEnabledProducts.has(productTagName) || isEnabled != tfaEnabledProducts.getBoolean(productTagName)) {
            if (!isEnabled) {
               Iterator it = tfaEnabledProducts.keys();

               while (it.hasNext()) {
                  String tagName = (String)it.next();
                  tfaEnabledProducts.put(tagName, false);
               }
            }

            tfaEnabledProducts.put(productTagName, isEnabled);
            CommonUtil.setCentralizedSettings("TFA_ENABLED_PRODUCTS", tfaEnabledProducts.toString());
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }
   }

   public static JSONObject getTwoFactorIntegratedProductStatus() {
      JSONObject status = new JSONObject();

      try {
         JSONArray integratedProductsList = new JSONArray();
         JSONArray enabledProductsList = new JSONArray();
         String productsList = CommonUtil.getCentralizedSettings("TFA_ENABLED_PRODUCTS");
         JSONObject features = FeatureUtil.getFeatures("CENTRALIZED_TFA");
         JSONObject configuredProducts = productsList != null ? new JSONObject(productsList) : new JSONObject();
         JSONObject prodDetails = JumpToHandler.getProductSettingsWOP(null);
         Iterator it = prodDetails.keys();
         ArrayList<Long> priority = new ArrayList<>();

         while (it.hasNext()) {
            String key = (String)it.next();
            priority.add(Long.parseLong(key));
         }

         if (priority.size() > 0) {
            Collections.sort(priority);

            for (Long pId : priority) {
               JSONObject settings = prodDetails.getJSONObject(pId.toString());
               String tagName = settings.optString("TAG_NAME", null);
               Long productId = settings.getLong("PRODUCT_ID");
               boolean isIntegrated = settings.has("IS_INTEGRATED") ? settings.getBoolean("IS_INTEGRATED") : false;
               JSONObject featureDetails = features.has(productId.toString()) ? features.getJSONObject(productId.toString()) : new JSONObject();
               boolean isFeatureEnabled = featureDetails.has("IS_ENABLED") ? featureDetails.getBoolean("IS_ENABLED") : false;
               if (!isFeatureEnabled) {
                  isFeatureEnabled = featureDetails.has("IS_DB_SYNC_ENABLED") ? featureDetails.getBoolean("IS_DB_SYNC_ENABLED") : false;
               }

               if (isIntegrated && isFeatureEnabled) {
                  JSONObject details = new JSONObject();
                  details.put("CLIENT_VALUE", settings.optString("DISPLAY_NAME", null));
                  details.put("SERVER_VALUE", tagName);
                  if (configuredProducts.has(tagName) && configuredProducts.getBoolean(tagName)) {
                     enabledProductsList.put(tagName);
                  }

                  integratedProductsList.put(details);
               }
            }
         }

         status.put("PRODUCTS_LIST", integratedProductsList);
         if (enabledProductsList.length() > 0) {
            status.put("ENABLED_PRODUCTS_LIST", enabledProductsList);
         }
      } catch (Exception var18) {
         logger.log(Level.INFO, "", (Throwable)var18);
      }

      return status;
   }

   public static void setTwoFactorIntegratedProductStatus(JSONArray enabledProductsList) {
      try {
         String productTagName = CommonUtil.getProductTagName();
         String productsList = CommonUtil.getCentralizedSettings("TFA_ENABLED_PRODUCTS");
         JSONObject tfaConfiguredProducts = productsList != null ? new JSONObject(productsList) : new JSONObject();
         if (tfaConfiguredProducts.length() == 0) {
            for (int i = 0; i < enabledProductsList.length(); i++) {
               String tagName = enabledProductsList.optString(i, null);
               tfaConfiguredProducts.put(tagName, true);
            }
         } else {
            JSONObject configuredProductList = new JSONObject();
            configuredProductList.put(productTagName, tfaConfiguredProducts.optBoolean(productTagName));
            JSONArray productList = getTwoFactorIntegratedProductStatus().getJSONArray("PRODUCTS_LIST");

            for (int i = 0; i < productList.length(); i++) {
               JSONObject details = productList.getJSONObject(i);
               configuredProductList.put(details.optString("SERVER_VALUE"), false);
            }

            for (int i = 0; i < enabledProductsList.length(); i++) {
               String tagName = enabledProductsList.optString(i, null);
               if (configuredProductList.has(tagName)) {
                  configuredProductList.put(tagName, true);
               }
            }

            tfaConfiguredProducts = configuredProductList;
         }

         CommonUtil.setCentralizedSettings("TFA_ENABLED_PRODUCTS", tfaConfiguredProducts.toString());
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }
   }

   public static JSONArray getTwoFactorAuthConfig(HttpServletRequest request) {
      JSONArray configList = new JSONArray();

      try {
         SelectQuery providersQuery = new SelectQueryImpl(new Table("AaaPamModule"));
         providersQuery.addJoin(new Join("AaaPamModule", "ADSTFAProviderModes", new String[]{"PAMMODULE_ID"}, new String[]{"PROVIDER_ID"}, 2));
         providersQuery.addSelectColumn(Column.getColumn("AaaPamModule", "*"));
         providersQuery.addSelectColumn(Column.getColumn("ADSTFAProviderModes", "*"));
         providersQuery.addSortColumn(new SortColumn(Column.getColumn("ADSTFAProviderModes", "MODE_ID"), true));
         DataObject providersObj = CommonUtil.getPersistence().get(providersQuery);
         Iterator pamIterator = providersObj.getRows("AaaPamModule");

         while (pamIterator.hasNext()) {
            Row pamRow = (Row)pamIterator.next();
            String modeName = (String)pamRow.get("NAME");
            JSONObject modeDetails = getTwoFactorModeConfig(modeName, request);
            configList.put(modeDetails);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return configList;
   }

   public static boolean isUserEnrolledInTFA(String loginName, String domainName) {
      boolean isEnrolled = false;

      try {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
         Criteria crit = new Criteria(Column.getColumn("ADSTFAUserEnrollment", "LOGIN_NAME"), loginName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("ADSTFAUserEnrollment", "DOMAIN_NAME"), domainName, 0, false));
         DataObject dobj = CommonUtil.getPersistence().get("ADSTFAUserEnrollment", crit);
         if (!dobj.isEmpty()) {
            isEnrolled = true;
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return isEnrolled;
   }

   public static boolean isBackupVerificationCodeConfigured() {
      boolean isEnabled = false;

      try {
         Row r = null;
         Criteria cr = new Criteria(Column.getColumn("ADSTFAProviderModes", "MODE_NAME"), "TFA_BACKUP_VERIFICATION_CODE_AUTHENTICATOR", 0, false);
         DataObject dObj = CommonUtil.getPersistence().get("ADSTFAProviderModes", cr);
         if (!dObj.isEmpty()) {
            r = dObj.getFirstRow("ADSTFAProviderModes");
            isEnabled = (Boolean)r.get("ENABLED");
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return isEnabled;
   }

   public static boolean isBackupVerificationCodeConfigured(String loginName, String domainName) {
      boolean isEnrolled = false;

      try {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
         Criteria cr = new Criteria(Column.getColumn(bvcVSUser, "LOGIN_NAME"), loginName, 0, false);
         cr = cr.and(new Criteria(Column.getColumn(bvcVSUser, "DOMAIN_NAME"), domainName, 0, false));
         DataObject dObj = CommonUtil.getPersistence().get(bvcVSUser, cr);
         if (!dObj.isEmpty()) {
            isEnrolled = true;
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return isEnrolled;
   }

   public static boolean isBackupVerificationCodeAccessible(String loginName, String domainName) {
      boolean isAvailable = false;
      String tableName = "ADSTFABackupVerificationCode";

      try {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
         Long enrollmentID = getBackupVerificationCodeEnrollmentID(loginName, domainName);
         Criteria cr = new Criteria(Column.getColumn(tableName, "ENROLLMENT_ID"), enrollmentID, 0);
         DataObject dObj = CommonUtil.getPersistence().get(tableName, cr);
         if (!dObj.isEmpty()) {
            isAvailable = true;
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
      }

      return isAvailable;
   }

   public static String authenticateUser(String loginName, String password, String domainName) throws LoginException {
      String status = null;
      if (domainName.equals(CommonUtil.getApplicationDomainName())) {
         try {
            DataObject accountDO = AuthDBUtil.getAccountDO(loginName, "System", domainName);
            Row pwdRow = accountDO.getFirstRow("AaaPassword");
            String pwdFrmDB = (String)pwdRow.get("PASSWORD");
            String salt = (String)pwdRow.get("SALT");
            String encAlgorithm = (String)pwdRow.get("ALGORITHM");
            String encPwd = AuthUtil.getEncryptedPassword(password, salt, encAlgorithm);
            if (pwdFrmDB.equals(encPwd)) {
               status = "success";
            } else {
               status = "ads.login.common.error.invalid_login";
            }
         } catch (Exception var10) {
            status = "ads.login.common.error.invalid_login";
            logger.log(Level.INFO, "", (Throwable)var10);
         }

         return status;
      } else {
         return authenticateDomainUser(loginName, password, domainName);
      }
   }

   public static String authenticateDomainUser(String loginName, String password, String domainName) throws LoginException {
      String status = null;

      try {
         Properties statusProp = ADSNativeHandler.DomainUserADAuth(null, domainName, loginName, password, null);
         status = statusProp.getProperty("Status");
         status = status == null ? "ads.login.common.error.invalid_login" : status;
      } catch (Exception var5) {
         status = "ads.login.common.error.invalid_login";
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return status;
   }

   public static Long getBackupVerificationCodeEnrollmentID(String loginName, String domainName) {
      Long enrollmentID = null;

      try {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
         Criteria cr = new Criteria(Column.getColumn(bvcVSUser, "LOGIN_NAME"), loginName, 0, false);
         cr = cr.and(new Criteria(Column.getColumn(bvcVSUser, "DOMAIN_NAME"), domainName, 0, false));
         DataObject dObj = CommonUtil.getPersistence().get(bvcVSUser, cr);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow(bvcVSUser);
            enrollmentID = (Long)r.get("ENROLLMENT_ID");
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }

      return enrollmentID;
   }

   public static void removeBackupVerificationCodeEnrollment(String loginName, String domainName) {
      try {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
         Long enrollmentID = getBackupVerificationCodeEnrollmentID(loginName, domainName);
         CommonUtil.getPersistence().delete(new Criteria(Column.getColumn(bvcVSUser, "ENROLLMENT_ID"), enrollmentID, 0));
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public static void disableTwoFactorSecondaryMode(boolean isTFAEnabled) {
      try {
         if (!isTwoFactorModeEnabled() && !isTFAEnabled) {
            DataObject dObj = CommonUtil.getPersistence()
               .get("ADSTFAProviderModes", new Criteria(Column.getColumn("ADSTFAProviderModes", "IS_PRIMARY"), Boolean.FALSE, 0, false));
            Row row = dObj.getFirstRow("ADSTFAProviderModes");
            row.set("ENABLED", Boolean.FALSE);
            dObj.updateRow(row);
            CommonUtil.getPersistence().update(dObj);
            deleteBackupVerificationCodeEnrollments();
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public static void deleteBackupVerificationCodeEnrollments() {
      try {
         DataObject dObj = CommonUtil.getPersistence().get("ADSTFABackupVerificationCode", (Criteria)null);
         dObj.deleteRows("ADSTFABackupVerificationCode", (Criteria)null);
         CommonUtil.getPersistence().update(dObj);
         dObj = CommonUtil.getPersistence().get(bvcVSUser, (Criteria)null);
         dObj.deleteRows(bvcVSUser, (Criteria)null);
         CommonUtil.getPersistence().update(dObj);
      } catch (Exception var1) {
         logger.log(Level.INFO, "", (Throwable)var1);
      }
   }

   public static void deleteSecondaryModeConfig(Long modeId) {
      try {
         DataObject dObj = CommonUtil.getPersistence()
            .get("ADSTFAUserEnrollment", new Criteria(Column.getColumn("ADSTFAUserEnrollment", "MODE_ID"), modeId, 0));
         Iterator it = dObj.getRows("ADSTFAUserEnrollment");

         while (it.hasNext()) {
            Row modeRow = (Row)it.next();
            String loginName = (String)modeRow.get("LOGIN_NAME");
            String domainName = (String)modeRow.get("DOMAIN_NAME");
            removeBackupVerificationCodeEnrollment(loginName, domainName);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }
   }

   public static String getBackupVerificationCodeGeneratedTime(HttpServletRequest request, String loginName, String domainName) {
      String generatedTime = null;

      try {
         Criteria cr = new Criteria(Column.getColumn("ADSTFABVCUserEnrollement", "LOGIN_NAME"), loginName, 0, false);
         cr = cr.and(new Criteria(Column.getColumn("ADSTFABVCUserEnrollement", "DOMAIN_NAME"), domainName, 0, false));
         DataObject dObj = CommonUtil.getPersistence().get("ADSTFABVCUserEnrollement", cr);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("ADSTFABVCUserEnrollement");
            Long userId = CommonUtil.getUserId(loginName, domainName);
            Long time = (Long)r.get("GENERATED_TIME");
            Date generatedOn = new Date(time);
            Locale locale = I18NUtil.getLocale(request);
            generatedTime = TimeUtil.convertToTimeZone(generatedOn, locale);
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "", (Throwable)var11);
      }

      return generatedTime;
   }

   public static String getBackupVerificationCodeExportContent(HttpServletRequest request, String loginName, String domainName) {
      String verificationCodeDetails = null;

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         StringBuilder codeBuild = new StringBuilder();
         JSONArray codeList = ADSBackupVerificationCode.getBackupVerificationCodes(loginName, domainName);
         String generatedTime = getBackupVerificationCodeGeneratedTime(request, loginName, domainName);
         if (codeList != null) {
            for (int i = 0; i < codeList.length(); i++) {
               codeBuild.append("     " + (i + 1) + ". " + codeList.optString(i, null) + "\n");
            }
         }

         verificationCodeDetails = MessageFormat.format(
            rb.getString("ads.login.twofactor.backup_verification_code_export_content"), loginName, domainName, codeBuild.toString(), generatedTime
         );
      } catch (Exception var9) {
         logger.log(Level.INFO, "", (Throwable)var9);
      }

      return verificationCodeDetails;
   }

   public static String getBackupVerificationCodeHTMLContent(HttpServletRequest request, String loginName, String domainName) {
      String verificationCodeDetails = null;

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         StringBuilder codeBuild = new StringBuilder();
         JSONArray codeList = ADSBackupVerificationCode.getBackupVerificationCodes(loginName, domainName);
         String generatedTime = getBackupVerificationCodeGeneratedTime(request, loginName, domainName);
         String selfProductName = CommonUtil.getProductName();
         if (codeList != null) {
            for (int i = 0; i < codeList.length(); i++) {
               codeBuild.append("&nbsp;" + (i + 1) + ". " + codeList.optString(i, null) + "<br>");
            }
         }

         verificationCodeDetails = MessageFormat.format(
            rb.getString("ads.login.twofactor.backup_verification_code_email_body"),
            loginName,
            domainName,
            generatedTime,
            codeBuild.toString(),
            selfProductName
         );
      } catch (Exception var10) {
         logger.log(Level.INFO, "", (Throwable)var10);
      }

      return verificationCodeDetails;
   }

   public static void exportBackupVerificationCode(HttpServletRequest request, HttpServletResponse response, String loginName, String domainName) {
      String fileName = CommonUtil.getProductName().replaceAll(" ", "_") + "_" + loginName + "_Backup_Verification_Codes.txt";

      try {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
         String encodedFilename = URLEncoder.encode(fileName, "UTF-8").replace("+", "%20");
         response.setContentType("text/plain");
         response.setHeader("content-disposition", "attachment;filename=\"" + encodedFilename + "\"");
         String verificationCodeDetails = getBackupVerificationCodeExportContent(request, loginName, domainName);
         OutputStream out = response.getOutputStream();
         out.write(verificationCodeDetails.getBytes());
         out.close();
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }
   }

   public static void printBackupVerificationCode(HttpServletRequest request, HttpServletResponse response, String loginName, String domainName) {
      StringBuilder style = new StringBuilder();
      StringBuilder bw = new StringBuilder();

      try {
         JSONObject personalizedSettings = PersonalizeHandler.getPersonalizeSettings(request);
         String browserTitle = personalizedSettings != null
            ? personalizedSettings.optString("BROWSER_TITLE", CommonUtil.getProductDisplayName())
            : CommonUtil.getProductDisplayName();
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         JSONArray bvcCodes = ADSBackupVerificationCode.getBackupVerificationCodes(loginName, domainName);
         String genTime = getBackupVerificationCodeGeneratedTime(request, loginName, domainName);
         style.append(
            " body {font-family: \"Verdana\", Helvetica Neue, Helvetica, Arial, sans-serif; line-height: 1.42857143; color: #000; font-size: 12px; background-color: #fff; width: 100%; } table{display: table; border-collapse: separate; border-spacing: 2px; border-color: grey; border-collapse: collapse; border-spacing: 0; width: 96%; margin:2%; max-width: 96%; margin-bottom: 18px; } th{background: #4d5c64; color: #fff; font-weight: 400; border-width: 0!important; text-align: left; padding:5.5px 10px; line-height: 1.6; vertical-align: top; } td {padding:5.5px 10px; line-height: 1.6; border-bottom: 1px solid #ddd; } .page{text-align: center; } .title{text-align: center; font-weight:bold; font-size: 15px; } dt, dd {font-size: 13px; margin-left: 3%; margin-bottom: 10px; } dt { float: left; clear: left; font-weight: bold; width: 15%;} dd { float: left; } .logo{clear: both; float: left; display: block; position: relative; margin:1% 1% 1% 2%;width:200px} .chart{clear: both;float: left;display: block;position: relative; margin: 1% 1% 1% 2%; width: 200px;}"
         );
         bw.append(
            "<!DOCTYPE html> <html lang=\"en\"><head><meta http-equiv=\"Content-Type\" content=\"text/html; charset=UTF-8\"> <title>"
               + browserTitle
               + "</title> <style>"
               + style
               + "</style> </head> <body>"
         );
         bw.append("<p class=\"title\">" + StringEscapeUtils.escapeHtml4(rb.getString("ads.login.twofactor.backup_verification_codes")) + "</p><br>");
         bw.append("<div>");
         bw.append("<dl>");
         bw.append("<dt>" + StringEscapeUtils.escapeHtml4(rb.getString("ads.login.twofactor.description_heading")) + ":</dt>");
         bw.append("<dd>" + StringEscapeUtils.escapeHtml4(rb.getString("ads.login.twofactor.backup_verification_code_print_desc")) + " </dd>");
         bw.append("<dt>" + StringEscapeUtils.escapeHtml4(rb.getString("ads.login.twofactor.login_name")) + ":</dt>");
         bw.append("<dd>" + StringEscapeUtils.escapeHtml4(loginName) + "</dd>");
         bw.append("<dt>" + StringEscapeUtils.escapeHtml4(rb.getString("ads.common.text.domain_name")) + ":</dt>");
         bw.append("<dd>" + StringEscapeUtils.escapeHtml4(domainName) + "</dd>");
         bw.append("<dt>" + StringEscapeUtils.escapeHtml4(rb.getString("ads.login.twofactor.generated_time")) + ":</dt>");
         bw.append("<dd>" + StringEscapeUtils.escapeHtml4(genTime) + "</dd>");
         bw.append("</dl>");
         bw.append("</div>");
         bw.append("<table>");
         bw.append("<tr>");
         bw.append("<th>" + StringEscapeUtils.escapeHtml4(rb.getString("ads.login.twofactor.serial_number")) + "</th>");
         bw.append("<th>" + StringEscapeUtils.escapeHtml4(rb.getString("ads.login.twofactor.backup_verification_code")) + "</th>");
         bw.append("</tr>");

         for (int i = 0; i < bvcCodes.length(); i++) {
            bw.append("<tr>");
            bw.append("<td>" + StringEscapeUtils.escapeHtml4(Integer.toString(i + 1)) + "</td>");
            bw.append("<td>" + StringEscapeUtils.escapeHtml4(bvcCodes.optString(i, null)) + "</td>");
            bw.append("</tr>");
         }

         bw.append("</table>");
      } catch (Exception var12) {
         logger.log(Level.INFO, "", (Throwable)var12);
      }

      CommonUtil.setResponseText(response, bw.toString());
   }

   public static JSONObject emailBackupVerificationCode(HttpServletRequest request, String loginName, String domainName, JSONObject queryParams) {
      JSONObject result = new JSONObject();

      try {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
         JSONObject mailProps = new JSONObject();

         try {
            ADSResourceBundle rb = I18N.getInstance().getBundle(request);
            String toMailId = queryParams.optString("TO_MAILID", null);
            String domainPassword = queryParams.optString("DOMAIN_PASSWORD", null);
            String authenticationStatus = authenticateUser(loginName, domainPassword, domainName);
            boolean isValidEmailID = StrUtil.isValidEmailID(toMailId);
            boolean isValidDomainUser = authenticationStatus.equalsIgnoreCase("success");
            if (isValidEmailID && isValidDomainUser) {
               String subject = rb.getString("ads.login.twofactor.backup_verification_code_email_subject");
               String message = getBackupVerificationCodeHTMLContent(request, loginName, domainName);
               mailProps.put("TO_ADDRESSES", toMailId);
               mailProps.put("SUBJECT", subject);
               mailProps.put("MESSAGE", message);
               mailProps.put("ENABLE_HTML_FORMAT", true);

               try {
                  MailAction.sendMail(mailProps);
                  result.put("IS_SUCCESS", true);
                  result.put("MESSAGE", "ads.login.twofactor.successfully_sent_mail");
               } catch (Exception var15) {
                  result.put("IS_SUCCESS", false);
                  result.put("ERROR_MESSAGE", "ads.login.twofactor.unable_to_send_mail");
                  logger.log(Level.INFO, "", (Throwable)var15);
               }
            } else {
               result.put("IS_SUCCESS", false);
               if (!isValidEmailID) {
                  result.put("ERROR_MESSAGE", "ads.login.twofactor.enter_valid_mail_address");
               } else if (!isValidDomainUser) {
                  String errorMessage = domainName.equals(CommonUtil.getApplicationDomainName())
                     ? "ads.login.twofactor.Invalid_product_password"
                     : "ads.login.twofactor.Invalid_domain_password";
                  result.put("ERROR_MESSAGE", errorMessage);
               }
            }
         } catch (Exception var16) {
            logger.log(Level.INFO, "", (Throwable)var16);
         }
      } catch (Exception var17) {
         logger.log(Level.INFO, "", (Throwable)var17);
      }

      return result;
   }

   public static JSONObject getTwoFactorModeConfig(String modeName, HttpServletRequest request) {
      JSONObject modeDetails = new JSONObject();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         Criteria cri = new Criteria(Column.getColumn("ADSTFAProviderModes", "MODE_NAME"), modeName, 0, false);
         DataObject providersObj = CommonUtil.getPersistence().get("ADSTFAProviderModes", cri);
         if (!providersObj.isEmpty()) {
            Row providerRow = providersObj.getFirstRow("ADSTFAProviderModes");
            Long modeId = (Long)providerRow.get("MODE_ID");
            modeDetails.put("MODE_ID", providerRow.get("MODE_ID"));
            modeDetails.put("MODE_NAME", modeName);
            modeDetails.put("MODE_DISPLAY_NAME", providerRow.get("MODE_DISPLAY_NAME"));
            modeDetails.put("IS_ENABLED", providerRow.get("ENABLED"));
            ADSTwoFactorInterface tfaInterface = ADSObjectBuilder.getInstance().getTFAAuthenticatorImpl();
            JSONArray macroAttributes = tfaInterface.getMacroAttributes();
            if (providerRow.get("HELP_URL") != null) {
               String helpUrl = (String)providerRow.get("HELP_URL");
               JSONObject help = new JSONObject(helpUrl);
               modeDetails.put("HELP_NOTE", help.getJSONArray("help_desc_links"));
            }

            if (modeName.equalsIgnoreCase("TFA_MAIL_AUTHENTICATOR")) {
               modeDetails.put("IS_SERVER_CONFIGURED", MailHandler.isMailConfigured());
               modeDetails.put("MACRO_ATTRIBUTES", macroAttributes);
            } else if (modeName.equalsIgnoreCase("TFA_SMS_AUTHENTICATOR")) {
               modeDetails.put("IS_SERVER_CONFIGURED", SMSHandler.isSMSConfigured());
               modeDetails.put("MACRO_ATTRIBUTES", macroAttributes);
            } else {
               modeDetails.put("IS_SERVER_CONFIGURED", true);
            }

            if (modeName.equalsIgnoreCase("TFA_RADIUS_AUTHENTICATOR")) {
               modeDetails.put(
                  "RADIUS_SERVER_PROTOCOLS",
                  new JSONArray(
                     "[{\"SERVER_VALUE\":\"PAP\",\"CLIENT_VALUE\":\"PAP\"},{\"SERVER_VALUE\":\"CHAP\",\"CLIENT_VALUE\":\"CHAP\"},{\"SERVER_VALUE\":\"MSCHAP\",\"CLIENT_VALUE\":\"MSCHAP\"},{\"SERVER_VALUE\":\"MSCHAP2\",\"CLIENT_VALUE\":\"MSCHAP2\"}]"
                  )
               );
               modeDetails.put(
                  "RADIUS_USERNAME_OPTIONS",
                  new JSONArray(
                     "[{\"SERVER_VALUE\":\"%domainDNSName%\",\"CLIENT_VALUE\":\"domain_dns_name\"},{\"SERVER_VALUE\":\"%domainFlatName%\",\"CLIENT_VALUE\":\"domain_flat_name\"},{\"SERVER_VALUE\":\"%userName%\",\"CLIENT_VALUE\":\"user_name\"},{\"SERVER_VALUE\":\"%capsDomainDNSName%\",\"CLIENT_VALUE\":\"DOMAIN_DNS_NAME\"},{\"SERVER_VALUE\":\"%capsDomainFlatName%\",\"CLIENT_VALUE\":\"DOMAIN_FLAT_NAME\"},{\"SERVER_VALUE\":\"%capsUserName%\",\"CLIENT_VALUE\":\"USER_NAME\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]"
                  )
               );
               modeDetails.put(
                  "RADIUS_USERNAME_SEPARATOR",
                  new JSONArray(
                     "[{\"SERVER_VALUE\":\"%\\\\%\",\"CLIENT_VALUE\":\"\\\\\"},{\"SERVER_VALUE\":\"%@%\",\"CLIENT_VALUE\":\"@\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]"
                  )
               );
               modeDetails.put(
                  "RADIUS_TIME_OUT_OPTIONS",
                  new JSONArray(
                     "[{\"SERVER_VALUE\":\"5\",\"CLIENT_VALUE\":\"5\"},{\"SERVER_VALUE\":\"10\",\"CLIENT_VALUE\":\"10\"},{\"SERVER_VALUE\":\"15\",\"CLIENT_VALUE\":\"15\"},{\"SERVER_VALUE\":\"20\",\"CLIENT_VALUE\":\"20\"}]"
                  )
               );
            }

            if (modeName.equalsIgnoreCase("TFA_DUO_AUTHENTICATOR")) {
               modeDetails.put(
                  "DUO_USERNAME_OPTIONS",
                  new JSONArray(
                     "[{\"SERVER_VALUE\":\"%domainDNSName%\",\"CLIENT_VALUE\":\"domain_dns_name\"},{\"SERVER_VALUE\":\"%domainFlatName%\",\"CLIENT_VALUE\":\"domain_flat_name\"},{\"SERVER_VALUE\":\"%userName%\",\"CLIENT_VALUE\":\"user_name\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]"
                  )
               );
               modeDetails.put(
                  "DUO_USERNAME_SEPARATOR",
                  new JSONArray(
                     "[{\"SERVER_VALUE\":\"%\\\\%\",\"CLIENT_VALUE\":\"\\\\\"},{\"SERVER_VALUE\":\"%@%\",\"CLIENT_VALUE\":\"@\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]"
                  )
               );
            }

            if (modeName.equalsIgnoreCase("TFA_RSA_AUTHENTICATOR")) {
               modeDetails.put(
                  "RSA_USERNAME_OPTIONS",
                  new JSONArray(
                     "[{\"SERVER_VALUE\":\"%domainDNSName%\",\"CLIENT_VALUE\":\"domain_dns_name\"},{\"SERVER_VALUE\":\"%domainFlatName%\",\"CLIENT_VALUE\":\"domain_flat_name\"},{\"SERVER_VALUE\":\"%userName%\",\"CLIENT_VALUE\":\"user_name\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]"
                  )
               );
               modeDetails.put(
                  "RSA_USERNAME_SEPARATOR",
                  new JSONArray(
                     "[{\"SERVER_VALUE\":\"%\\\\%\",\"CLIENT_VALUE\":\"\\\\\"},{\"SERVER_VALUE\":\"%@%\",\"CLIENT_VALUE\":\"@\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]"
                  )
               );
            }

            if (modeName.equalsIgnoreCase("TFA_CUSTOM_TOTP_AUTHENTICATOR")) {
               modeDetails.put(
                  "ACC_NAME_FORMAT_OPTIONS",
                  new JSONArray(
                     "[{\"SERVER_VALUE\":\"%domainDNSName%\",\"CLIENT_VALUE\":\"domain_dns_name\"},{\"SERVER_VALUE\":\"%domainFlatName%\",\"CLIENT_VALUE\":\"domain_flat_name\"},{\"SERVER_VALUE\":\"%userName%\",\"CLIENT_VALUE\":\"user_name\"},{\"SERVER_VALUE\":\"%capsDomainDNSName%\",\"CLIENT_VALUE\":\"DOMAIN_DNS_NAME\"},{\"SERVER_VALUE\":\"%capsDomainFlatName%\",\"CLIENT_VALUE\":\"DOMAIN_FLAT_NAME\"},{\"SERVER_VALUE\":\"%capsUserName%\",\"CLIENT_VALUE\":\"USER_NAME\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]"
                  )
               );
               modeDetails.put(
                  "ACC_NAME_FORMAT_SEPARATOR",
                  new JSONArray(
                     "[{\"SERVER_VALUE\":\"%\\\\%\",\"CLIENT_VALUE\":\"\\\\\"},{\"SERVER_VALUE\":\"%@%\",\"CLIENT_VALUE\":\"@\"},{\"SERVER_VALUE\":\"%%\",\"CLIENT_VALUE\":\"EMPTY\"}]"
                  )
               );
               modeDetails.put(
                  "PASSCODE_LENGTH_OPTIONS",
                  new JSONArray(
                     "[{\"SERVER_VALUE\":\"6\",\"CLIENT_VALUE\":\"6\"},{\"SERVER_VALUE\":\"7\",\"CLIENT_VALUE\":\"7\"},{\"SERVER_VALUE\":\"8\",\"CLIENT_VALUE\":\"8\"}]"
                  )
               );
               modeDetails.put(
                  "PASSCODE_EXP_TIME_OPTIONS",
                  new JSONArray(
                     "[{\"SERVER_VALUE\":\"10\",\"CLIENT_VALUE\":\"10\"},{\"SERVER_VALUE\":\"15\",\"CLIENT_VALUE\":\"15\"},{\"SERVER_VALUE\":\"20\",\"CLIENT_VALUE\":\"20\"},{\"SERVER_VALUE\":\"25\",\"CLIENT_VALUE\":\"25\"},{\"SERVER_VALUE\":\"30\",\"CLIENT_VALUE\":\"30\"},{\"SERVER_VALUE\":\"35\",\"CLIENT_VALUE\":\"35\"},{\"SERVER_VALUE\":\"40\",\"CLIENT_VALUE\":\"40\"},{\"SERVER_VALUE\":\"45\",\"CLIENT_VALUE\":\"45\"},{\"SERVER_VALUE\":\"50\",\"CLIENT_VALUE\":\"50\"},{\"SERVER_VALUE\":\"55\",\"CLIENT_VALUE\":\"55\"},{\"SERVER_VALUE\":\"60\",\"CLIENT_VALUE\":\"60\"}]"
                  )
               );
               modeDetails.put(
                  "PASSCODE_HASH_ALGORITHM_OPTIONS",
                  new JSONArray(
                     "[{\"SERVER_VALUE\":\"SHA1\",\"CLIENT_VALUE\":\"SHA1\"},{\"SERVER_VALUE\":\"SHA256\",\"CLIENT_VALUE\":\"SHA256\"},{\"SERVER_VALUE\":\"SHA512\",\"CLIENT_VALUE\":\"SHA512\"}]"
                  )
               );
            }

            JSONObject paramsList = new JSONObject();
            Criteria paramCri = new Criteria(Column.getColumn("ADSTFAModeParams", "MODE_ID"), modeId, 0, false);
            DataObject paramObj = CommonUtil.getPersistence().get("ADSTFAModeParams", paramCri);
            Iterator paramIterator = paramObj.getRows("ADSTFAModeParams");

            while (paramIterator.hasNext()) {
               Row paramRow = (Row)paramIterator.next();
               String paramName = (String)paramRow.get("PARAM_NAME");
               String paramValue = (String)paramRow.get("PARAM_VALUE");
               if (!"".equals(paramValue)) {
                  paramValue = rb.getString(paramValue);
               }

               if ("".equalsIgnoreCase(paramValue)
                  || !modeName.equalsIgnoreCase("TFA_DUO_AUTHENTICATOR")
                  || !paramName.equalsIgnoreCase("S_KEY") && !paramName.equalsIgnoreCase("AUTH_API_S_KEY")) {
                  if (!"".equalsIgnoreCase(paramValue) && modeName.equalsIgnoreCase("TFA_RADIUS_AUTHENTICATOR") && paramName.equalsIgnoreCase("SERVER_SECRET")) {
                     paramValue = "**********";
                  } else if (!"".equalsIgnoreCase(paramValue)
                     && "TFA_RSA_AUTHENTICATOR".equalsIgnoreCase(modeName)
                     && ("API_ACCESS_KEY".equalsIgnoreCase(paramName) || "API_ACCESS_ID".equalsIgnoreCase(paramName))) {
                     paramValue = "******************************";
                  }
               } else {
                  paramValue = "******************************";
               }

               paramsList.put(paramName, paramValue);
               if (modeName.equalsIgnoreCase("TFA_RADIUS_AUTHENTICATOR") && paramName.equalsIgnoreCase("RADIUS_USER_NAME")) {
                  Pattern pattern = Pattern.compile("%(.*?)%");
                  Matcher match = pattern.matcher(paramValue);
                  String preFix = match.find() ? match.group(0) : "%domainFlatName%";
                  String inFix = match.find() ? match.group(0) : "%\\%";
                  String suFix = match.find() ? match.group(0) : "%userName%";
                  paramsList.put("RADIUS_USER_NAME_PREFIX", preFix);
                  paramsList.put("RADIUS_USER_NAME_INFIX", inFix);
                  paramsList.put("RADIUS_USER_NAME_SUFIX", suFix);
               } else if (modeName.equalsIgnoreCase("TFA_DUO_AUTHENTICATOR") && paramName.equalsIgnoreCase("DUO_USER_NAME")) {
                  Pattern pattern = Pattern.compile("%(.*?)%");
                  Matcher match = pattern.matcher(paramValue);
                  String preFix = match.find() ? match.group(0) : "%domainDNSName%";
                  String inFix = match.find() ? match.group(0) : "%\\%";
                  String suFix = match.find() ? match.group(0) : "%userName%";
                  paramsList.put("DUO_USER_NAME_PREFIX", preFix);
                  paramsList.put("DUO_USER_NAME_INFIX", inFix);
                  paramsList.put("DUO_USER_NAME_SUFIX", suFix);
               } else if (modeName.equalsIgnoreCase("TFA_RSA_AUTHENTICATOR") && paramName.equalsIgnoreCase("RSA_USER_NAME")) {
                  if (!(Boolean)providerRow.get("ENABLED")) {
                     paramsList.put("RSA_USER_NAME_PREFIX", "%userName%");
                     paramsList.put("RSA_USER_NAME_INFIX", "%@%");
                     paramsList.put("RSA_USER_NAME_SUFIX", "%domainDNSName%");
                  } else {
                     Pattern pattern = Pattern.compile("%(.*?)%");
                     Matcher match = pattern.matcher(paramValue);
                     String preFix = match.find() ? match.group(0) : "%userName%";
                     String inFix = match.find() ? match.group(0) : "%@%";
                     String suFix = match.find() ? match.group(0) : "%domainDNSName%";
                     paramsList.put("RSA_USER_NAME_PREFIX", preFix);
                     paramsList.put("RSA_USER_NAME_INFIX", inFix);
                     paramsList.put("RSA_USER_NAME_SUFIX", suFix);
                  }
               } else if (modeName.equalsIgnoreCase("TFA_CUSTOM_TOTP_AUTHENTICATOR") && paramName.equalsIgnoreCase("ACC_NAME_FORMAT")) {
                  Pattern pattern = Pattern.compile("%(.*?)%");
                  Matcher match = pattern.matcher(paramValue);
                  String preFix = match.find() ? match.group(0) : null;
                  String inFix = match.find() ? match.group(0) : null;
                  String suFix = match.find() ? match.group(0) : null;
                  paramsList.put("ACC_NAME_FORMAT_PREFIX", preFix);
                  paramsList.put("ACC_NAME_FORMAT_INFIX", inFix);
                  paramsList.put("ACC_NAME_FORMAT_SUFIX", suFix);
               }
            }

            modeDetails.put("PARAMS", paramsList);
            if ("TFA_RSA_AUTHENTICATOR".equalsIgnoreCase(modeName)) {
               RSASDKConnector.preCheck(modeDetails);
            }
         }
      } catch (Exception var22) {
         logger.log(Level.INFO, "", (Throwable)var22);
      }

      return modeDetails;
   }

   public static JSONArray getUserEnrollmentDetails(JSONObject queryParams) {
      JSONArray enrolledUsers = new JSONArray();

      try {
         SelectQuery enrollementQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
         enrollementQuery.addSelectColumn(Column.getColumn(null, "*"));
         enrollementQuery.addJoin(
            new Join(
               Table.getTable("AaaLogin"),
               Table.getTable("ADSTFAUserEnrollment"),
               new String[]{"NAME", "DOMAINNAME"},
               new String[]{"LOGIN_NAME", "DOMAIN_NAME"},
               2
            )
         );
         enrollementQuery.addSortColumn(new SortColumn(Column.getColumn("AaaLogin", "LOGIN_ID"), true));
         Criteria enrollementCri = new Criteria(Column.getColumn("ADSTFAUserEnrollment", "IS_ENROLLED"), true, 0);
         Criteria cri = getEnrolledUsersSearchCriteria(queryParams);
         if (cri != null) {
            enrollementCri = cri.and(enrollementCri);
         }

         enrollementQuery.setCriteria(enrollementCri);
         JSONObject navigation = getUserEnrollmentNavigation(new JSONObject());
         int recPerPage = queryParams.has("RECORDS_PER_PAGE") ? queryParams.getInt("RECORDS_PER_PAGE") : navigation.getInt("RECORDS_PER_PAGE");
         int pageNav = queryParams.has("PAGE") ? queryParams.getInt("PAGE") : navigation.getInt("PAGE");
         int startCount = 1 + (recPerPage * pageNav - recPerPage);
         startCount = startCount < 0 ? 0 : startCount;
         enrollementQuery.setRange(new Range(startCount, recPerPage));
         DataObject dObj = CommonUtil.getPersistence().get(enrollementQuery);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows("ADSTFAUserEnrollment");

            while (it.hasNext()) {
               Row userEnrol = (Row)it.next();
               Long modeId = (Long)userEnrol.get("MODE_ID");
               String modeDisplayName = modeIdMap.get(modeId).optString("MODE_DISPLAY_NAME", null);
               JSONObject userEnrollmentDetails = new JSONObject();
               String loginName = (String)userEnrol.get("LOGIN_NAME");
               String domainName = (String)userEnrol.get("DOMAIN_NAME");
               Criteria loginCri = new Criteria(Column.getColumn("AaaLogin", "NAME"), loginName, 0, false);
               loginCri = loginCri.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
               Row loginRow = dObj.getRow("AaaLogin", loginCri);
               Long userId = (Long)loginRow.get("USER_ID");
               ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
               String domainProductDisplayName = (String)loginRow.get("DOMAINNAME");
               if (!TechnicianHandler.isDomainUser(userId) && dataProvider.getProductApplicationDomainDisplayName() != null) {
                  domainProductDisplayName = dataProvider.getProductApplicationDomainDisplayName();
               }

               userEnrollmentDetails.put("USER_ID", userId);
               userEnrollmentDetails.put("MODE_ID", modeId);
               userEnrollmentDetails.put("USER_NAME", loginRow.get("NAME"));
               userEnrollmentDetails.put("DOMAIN_NAME", domainProductDisplayName);
               userEnrollmentDetails.put("USER_ID", userId);
               userEnrollmentDetails.put("MODE_DISPLAY_NAME", modeDisplayName);
               userEnrollmentDetails.put("IS_ENROLLED", userEnrol.get("IS_ENROLLED"));
               enrolledUsers.put(userEnrollmentDetails);
            }
         }
      } catch (Exception var22) {
         logger.log(Level.INFO, "", (Throwable)var22);
      }

      return enrolledUsers;
   }

   public static JSONObject getUserEnrollmentNavigation(JSONObject searchObj) {
      JSONObject navigation = new JSONObject();

      try {
         int rowCount = 10;
         int totalCount = getNumberOfEnrolledUsers(searchObj);
         int endCount = rowCount;
         if (totalCount < rowCount) {
            endCount = totalCount;
         }

         navigation.put("PAGE", 1);
         navigation.put("START_COUNT", 1);
         navigation.put("RECORDS_PER_PAGE", rowCount);
         navigation.put("END_COUNT", endCount);
         navigation.put("TOTAL_COUNT", totalCount);
         JSONArray rowConfig = new JSONArray();
         rowConfig.put(10);
         rowConfig.put(20);
         rowConfig.put(50);
         rowConfig.put(100);
         navigation.put("RECORDS_PER_PAGE_OPTIONS", rowConfig);
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }

      return navigation;
   }

   public static int getNumberOfEnrolledUsers(JSONObject searchObj) {
      int noOfUsers = 0;

      try {
         SelectQuery enrollementQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
         enrollementQuery.addSelectColumn(Column.getColumn(null, "*"));
         Column countColumn = Column.getColumn(null, "*");
         enrollementQuery.addSelectColumn(countColumn.count());
         enrollementQuery.addJoin(
            new Join(
               Table.getTable("AaaLogin"),
               Table.getTable("ADSTFAUserEnrollment"),
               new String[]{"NAME", "DOMAINNAME"},
               new String[]{"LOGIN_NAME", "DOMAIN_NAME"},
               2
            )
         );
         Criteria enrollementCri = new Criteria(Column.getColumn("ADSTFAUserEnrollment", "IS_ENROLLED"), true, 0);
         Criteria cri = getEnrolledUsersSearchCriteria(searchObj);
         if (cri != null) {
            enrollementCri = cri.and(enrollementCri);
         }

         enrollementQuery.setCriteria(enrollementCri);
         noOfUsers = DBUtil.getQueryResultCount(enrollementQuery);
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }

      return noOfUsers;
   }

   public static Criteria getEnrolledUsersSearchCriteria(JSONObject searchObj) {
      Criteria cri = null;

      try {
         if (searchObj.has("SEARCH_USER_NAME")) {
            cri = new Criteria(Column.getColumn("AaaLogin", "NAME"), searchObj.optString("SEARCH_USER_NAME", null), 12, false);
         }

         if (searchObj.has("SEARCH_DOMAIN_NAME")) {
            Criteria domaiNameCri = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), searchObj.optString("SEARCH_DOMAIN_NAME", null), 12, false);
            if (cri == null) {
               cri = domaiNameCri;
            } else {
               cri = cri.and(domaiNameCri);
            }
         }

         if (searchObj.has("SEARCH_MODE_OPTION")) {
            Criteria modeCri = new Criteria(Column.getColumn("ADSTFAUserEnrollment", "MODE_ID"), searchObj.get("SEARCH_MODE_OPTION"), 0);
            if (cri == null) {
               cri = modeCri;
            } else {
               cri = cri.and(modeCri);
            }
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }

      return cri;
   }

   public static JSONArray getUserEnrolledModeOptions(HttpServletRequest request) {
      JSONArray options = new JSONArray();

      try {
         ADSResourceBundle resourceBundle = I18N.getInstance().getBundle(request);
         JSONObject details = new JSONObject();
         details.put("CLIENT_VALUE", resourceBundle.getString("ads.common.text.selected_none"));
         details.put("SERVER_VALUE", "none");
         options.put(details);
         Map<Long, JSONObject> modeIdMap = getModeIdMap();

         for (Entry<Long, JSONObject> entry : modeIdMap.entrySet()) {
            Long modeId = entry.getKey();
            JSONObject modeDetails = entry.getValue();
            details = new JSONObject();
            details.put("CLIENT_VALUE", resourceBundle.getString(modeDetails.optString("MODE_DISPLAY_NAME", null)));
            details.put("SERVER_VALUE", modeId);
            options.put(details);
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "", (Throwable)var9);
      }

      return options;
   }

   public static Map<Long, JSONObject> getModeIdMap() {
      if (modeIdMap == null) {
         modeIdMap = new TreeMap<>();

         try {
            DataObject pamdObj = CommonUtil.getPersistence().get("AaaPamModule", (Criteria)null);
            Criteria criteria = new Criteria(Column.getColumn("ADSTFAProviderModes", "IS_PRIMARY"), Boolean.TRUE, 0);
            DataObject dObj = CommonUtil.getPersistence().get("ADSTFAProviderModes", criteria);
            if (!dObj.isEmpty()) {
               Iterator it = dObj.getRows("ADSTFAProviderModes");

               while (it.hasNext()) {
                  JSONObject modeDetails = new JSONObject();
                  Row provider = (Row)it.next();
                  Long modeId = (Long)provider.get("MODE_ID");
                  Long pamId = (Long)provider.get("PROVIDER_ID");

                  for (String col : provider.getColumns()) {
                     modeDetails.put(col, provider.get(col));
                  }

                  Row pamRow = pamdObj.getRow("AaaPamModule", new Criteria(Column.getColumn("AaaPamModule", "PAMMODULE_ID"), pamId, 0));

                  for (String col : pamRow.getColumns()) {
                     modeDetails.put(col, pamRow.get(col));
                  }

                  modeIdMap.put(modeId, modeDetails);
               }
            }
         } catch (Exception var13) {
            logger.log(Level.INFO, "", (Throwable)var13);
         }
      }

      return modeIdMap;
   }

   public static void deleteEnrolledUsers(Long modeId) {
      try {
         CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("ADSTFAUserEnrollment", "MODE_ID"), modeId, 0));
         CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("ADSTFATrust", "MODE_ID"), modeId, 0));
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }
   }

   public static void saveTwoFactorModeConfig(String modeName, JSONObject modeConfig, ADSResourceBundle resourceBundle) throws Exception {
      try {
         boolean isEnabled = modeConfig.getBoolean("IS_ENABLED");
         Long modeId = modeConfig.getLong("MODE_ID");
         if (isEnabled) {
            String configStatus = getModeConfigStatus(modeName, modeConfig, resourceBundle);
            if (!"".equalsIgnoreCase(configStatus)) {
               throw new Exception(configStatus);
            }

            boolean deleteEnrollment = false;
            SelectQuery sq = new SelectQueryImpl(new Table("ADSTFAProviderModes"));
            sq.addJoin(new Join("ADSTFAProviderModes", "ADSTFAModeParams", new String[]{"MODE_ID"}, new String[]{"MODE_ID"}, 1));
            sq.addSelectColumn(Column.getColumn("ADSTFAProviderModes", "*"));
            sq.addSelectColumn(Column.getColumn("ADSTFAModeParams", "*"));
            sq.setCriteria(new Criteria(Column.getColumn("ADSTFAProviderModes", "MODE_ID"), modeId, 0, false));
            DataObject dObj = CommonUtil.getPersistence().get(sq);
            JSONObject customTOTPmodeParams = getTwoFactorAuthProperties("TFA_CUSTOM_TOTP_AUTHENTICATOR");
            boolean resetCustomTOTPLogo = false;
            if (modeConfig.has("PARAMS")) {
               JSONObject params = modeConfig.getJSONObject("PARAMS");
               resetCustomTOTPLogo = params.optBoolean("RESET_LOGO", false);
               if (modeName.equals("TFA_CUSTOM_TOTP_AUTHENTICATOR") && customTOTPmodeParams.has("AUTHENTICATOR_LOGO")) {
                  params.put("AUTHENTICATOR_LOGO", customTOTPmodeParams.get("AUTHENTICATOR_LOGO"));
               }

               String integType = params.has("INTEGRATION_TYPE") ? params.optString("INTEGRATION_TYPE") : "SDK";
               if ("TFA_RSA_AUTHENTICATOR".equals(modeName) && "SDK".equals(integType)) {
                  File recFile = null;
                  String recFileName = null;
                  if (modeConfig.has("RSA_SD_CONF_PATH")) {
                     JSONObject recFileJson = modeConfig.optJSONObject("RSA_SD_CONF_PATH");
                     recFile = (File)recFileJson.opt("FILE");
                     recFileName = recFileJson.optString("FILE_NAME");
                  }

                  if (recFileName != null && !"".equalsIgnoreCase(recFileName)) {
                     try {
                        String destFilePath = System.getProperty("server.dir") + File.separator + "bin" + File.separator;
                        FileUtils.copyFile(recFile, SecurityFileUtil.getFile(destFilePath + recFileName, destFilePath));
                     } catch (Exception var24) {
                        logger.log(Level.SEVERE, "RSASDKConnector :: test :: Exception while storing image file ", (Throwable)var24);
                        throw new Exception("ads.admin.logon_settings.tfa_settings.alert_invalid_rsa_rec_file");
                     }
                  }

                  if (params.has("RSA_USER_NAME")) {
                     String preFix = params.optString("RSA_USER_NAME_PREFIX");
                     String inFix = params.optString("RSA_USER_NAME_INFIX");
                     String suFix = params.optString("RSA_USER_NAME_SUFIX");
                     String patternValue = preFix + inFix + suFix;
                     Criteria userPatternCriteria = new Criteria(new Column("ADSTFAModeParams", "PARAM_NAME"), "RSA_USER_NAME", 0);
                     DBUtil.updateColumn("ADSTFAModeParams", userPatternCriteria, "PARAM_VALUE", patternValue);
                  }

                  if (params.has("INTEGRATION_TYPE")) {
                     Criteria c = new Criteria(new Column("ADSTFAModeParams", "PARAM_NAME"), "INTEGRATION_TYPE", 0);
                     String paramValue = params.optString("INTEGRATION_TYPE", null);
                     DBUtil.updateColumn("ADSTFAModeParams", c, "PARAM_VALUE", paramValue);
                  }
               } else {
                  Iterator paramIterator = dObj.getRows("ADSTFAModeParams");

                  while (paramIterator.hasNext()) {
                     Row paramRow = (Row)paramIterator.next();
                     String paramName = (String)paramRow.get("PARAM_NAME");
                     String paramValue = params.optString(paramName, null);
                     boolean skipUpdate = false;
                     if (modeName.equals("TFA_DUO_AUTHENTICATOR")) {
                        if (!paramName.equals("S_KEY") && !paramName.equals("AUTH_API_S_KEY")) {
                           if (paramName.equals("DUO_USER_NAME")) {
                              String preFix = params.optString("DUO_USER_NAME_PREFIX", null);
                              String inFix = params.optString("DUO_USER_NAME_INFIX", null);
                              String suFix = params.optString("DUO_USER_NAME_SUFIX", null);
                              paramValue = preFix + inFix + suFix;
                           }
                        } else if (paramValue.equalsIgnoreCase("******************************")) {
                           skipUpdate = true;
                        } else {
                           paramValue = CipherUtil.encrypt(paramValue);
                        }
                     } else if (modeName.equals("TFA_RSA_AUTHENTICATOR")) {
                        if (!"API_ACCESS_KEY".equals(paramName) && !"API_ACCESS_ID".equals(paramName)) {
                           if (paramName.equals("RSA_USER_NAME")) {
                              String preFix = params.optString("RSA_USER_NAME_PREFIX");
                              String inFix = params.optString("RSA_USER_NAME_INFIX");
                              String suFix = params.optString("RSA_USER_NAME_SUFIX");
                              paramValue = preFix + inFix + suFix;
                           }
                        } else if (paramValue.equalsIgnoreCase("******************************")) {
                           skipUpdate = true;
                        } else if (!"".equals(paramValue)) {
                           paramValue = CipherUtil.encrypt(paramValue);
                        }
                     } else if (modeName.equalsIgnoreCase("TFA_RADIUS_AUTHENTICATOR")) {
                        if (paramName.equalsIgnoreCase("SERVER_SECRET")) {
                           if (paramValue.equalsIgnoreCase("**********")) {
                              skipUpdate = true;
                           } else {
                              paramValue = CipherUtil.encrypt(paramValue);
                           }
                        } else if (paramName.equalsIgnoreCase("RADIUS_USER_NAME")) {
                           String preFix = params.optString("RADIUS_USER_NAME_PREFIX", null);
                           String inFix = params.optString("RADIUS_USER_NAME_INFIX", null);
                           String suFix = params.optString("RADIUS_USER_NAME_SUFIX", null);
                           paramValue = preFix + inFix + suFix;
                        }
                     } else if (modeName.equalsIgnoreCase("TFA_CUSTOM_TOTP_AUTHENTICATOR")) {
                        if (paramName.equalsIgnoreCase("ACC_NAME_FORMAT")) {
                           String preFix = params.optString("ACC_NAME_FORMAT_PREFIX", null);
                           String inFix = params.optString("ACC_NAME_FORMAT_INFIX", null);
                           String suFix = params.optString("ACC_NAME_FORMAT_SUFIX", null);
                           paramValue = preFix + inFix + suFix;
                        }

                        if (!deleteEnrollment) {
                           if (paramName.equalsIgnoreCase("PASSCODE_HASH_ALGORITHM")) {
                              deleteEnrollment = !paramValue.equals(customTOTPmodeParams.optString("PASSCODE_HASH_ALGORITHM", null));
                           } else if (paramName.equalsIgnoreCase("PASSCODE_LENGTH")) {
                              deleteEnrollment = !paramValue.equals(customTOTPmodeParams.optString("PASSCODE_LENGTH", null));
                           } else if (paramName.equalsIgnoreCase("PASSCODE_EXP_TIME")) {
                              deleteEnrollment = !paramValue.equals(customTOTPmodeParams.optString("PASSCODE_EXP_TIME", null));
                           }
                        }
                     }

                     if (!skipUpdate) {
                        paramRow.set("PARAM_VALUE", paramValue);
                        dObj.updateRow(paramRow);
                     }
                  }

                  CommonUtil.getPersistence().update(dObj);
               }

               if (deleteEnrollment) {
                  deleteSecondaryModeConfig(modeId);
                  deleteEnrolledUsers(modeId);
               }
            }

            if (modeName.equalsIgnoreCase("TFA_CUSTOM_TOTP_AUTHENTICATOR")) {
               File imageFile = null;
               String imageFileName = null;
               if (modeConfig.has("CUSTOM_TOTP_LOGO_PATH")) {
                  JSONObject customLogoFile = modeConfig.optJSONObject("CUSTOM_TOTP_LOGO_PATH");
                  imageFile = (File)customLogoFile.opt("FILE");
                  imageFileName = customLogoFile.optString("FILE_NAME");
                  String path = CommonUtil.getProductParamValue("APPBASE_PATH");
                  if (path == null) {
                     path = "webapps" + File.separator + "ads";
                  } else {
                     path = path.replaceAll("/", Matcher.quoteReplacement(File.separator));
                  }

                  String productHomePath = System.getProperty("server.home") + File.separator + path;
                  boolean isValidImageExtension = FileUtil.validateImageFileExtension(imageFileName, 2048L);
                  boolean isValidImageDimension = FileUtil.validateImageDimension(imageFile, 45, 45);
                  if (imageFileName == null || imageFileName.isEmpty() || !isValidImageExtension || !isValidImageDimension) {
                     throw new Exception("ads.admin.logon_settings.tfa_settings.alert_invalid_custom_totp_image_file");
                  }

                  try {
                     String paramValuex = IMAGE_LOCATION + imageFileName;
                     File destImageFile = SecurityFileUtil.getFile(productHomePath + paramValuex, productHomePath + IMAGE_LOCATION);
                     if (customTOTPmodeParams.optString("AUTHENTICATOR_LOGO", null) != null) {
                        String imagePath = customTOTPmodeParams.getString("AUTHENTICATOR_LOGO");
                        File deleteFile = SecurityFileUtil.getFile(productHomePath + imagePath, productHomePath + IMAGE_LOCATION);
                        com.manageengine.ads.fw.onpremise.util.FileUtil.deleteFile(deleteFile);
                        FileUtils.copyFile(imageFile, destImageFile);
                        Criteria criteria = new Criteria(Column.getColumn("ADSTFAModeParams", "PARAM_NAME"), "AUTHENTICATOR_LOGO", 0);
                        criteria = criteria.and(Column.getColumn("ADSTFAModeParams", "MODE_ID"), modeId, 0);
                        DBUtil.updateColumn("ADSTFAModeParams", criteria, "PARAM_VALUE", paramValuex);
                     } else {
                        FileUtils.copyFile(imageFile, destImageFile);
                        Row row = new Row("ADSTFAModeParams");
                        row.set("MODE_ID", modeId);
                        row.set("PARAM_NAME", "AUTHENTICATOR_LOGO");
                        row.set("PARAM_VALUE", paramValuex);
                        dObj.addRow(row);
                     }

                     CommonUtil.getPersistence().update(dObj);
                  } catch (Exception var23) {
                     logger.log(Level.INFO, "Exception while storing image file ", (Throwable)var23);
                     throw new Exception("ads.admin.logon_settings.tfa_settings.alert_invalid_custom_totp_image_file");
                  }
               } else if (resetCustomTOTPLogo) {
                  Row row = new Row("ADSTFAModeParams");
                  row.set("MODE_ID", modeId);
                  row.set("PARAM_NAME", "AUTHENTICATOR_LOGO");
                  dObj.deleteRow(row);
               }
            }

            Row row = dObj.getFirstRow("ADSTFAProviderModes");
            row.set("ENABLED", isEnabled);
            dObj.updateRow(row);
            CommonUtil.getPersistence().update(dObj);
         } else {
            if (modeName.equals("TFA_BACKUP_VERIFICATION_CODE_AUTHENTICATOR")) {
               deleteBackupVerificationCodeEnrollments();
            }

            DataObject dObjx = CommonUtil.getPersistence()
               .get("ADSTFAProviderModes", new Criteria(Column.getColumn("ADSTFAProviderModes", "MODE_ID"), modeId, 0, false));
            Row row = dObjx.getFirstRow("ADSTFAProviderModes");
            row.set("ENABLED", isEnabled);
            dObjx.updateRow(row);
            CommonUtil.getPersistence().update(dObjx);
            deleteSecondaryModeConfig(modeId);
            deleteEnrolledUsers(modeId);
         }
      } catch (Exception var25) {
         if (!var25.getMessage().startsWith("ads.")) {
            throw new Exception("ads.admin.logon_settings.tfa_settings.settings_failed_to_save");
         } else {
            throw var25;
         }
      }
   }

   public static boolean isTFAModeEnabled(String providerName) {
      try {
         SelectQuery providersQuery = new SelectQueryImpl(new Table("AaaPamModule"));
         providersQuery.addJoin(new Join("AaaPamModule", "ADSTFAProviderModes", new String[]{"NAME"}, new String[]{"MODE_NAME"}, 2));
         providersQuery.addSelectColumn(Column.getColumn("ADSTFAProviderModes", "*"));
         providersQuery.setCriteria(new Criteria(Column.getColumn("ADSTFAProviderModes", "MODE_NAME"), providerName, 0));
         DataObject providersObj = CommonUtil.getPersistence().get(providersQuery);
         Iterator pamIterator = providersObj.getRows("ADSTFAProviderModes");

         while (pamIterator.hasNext()) {
            Row pamRow = (Row)pamIterator.next();
            if (!(Boolean)pamRow.get("ENABLED")) {
               return false;
            }
         }

         return true;
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
         return false;
      }
   }

   public static String getModeConfigStatus(String modeName, JSONObject modeConfig, ADSResourceBundle resourceBundle) {
      String configStatus = "";

      try {
         JSONObject params = modeConfig.has("PARAMS") ? modeConfig.getJSONObject("PARAMS") : new JSONObject();
         if (modeName.equalsIgnoreCase("TFA_MAIL_AUTHENTICATOR")) {
            if (!MailHandler.isMailConfigured()) {
               return "ads.admin.logon_settings.tfa_settings.alert_mail_server_not_configured";
            }

            JSONObject map = new JSONObject();
            map.put("SUBJECT", resourceBundle.getString("ads.login.twofactor.tfa_settings.test_mail_subject"));
            map.put("MESSAGE", resourceBundle.getString("ads.login.twofactor.tfa_settings.test_mail_message"));
            map.put("ENABLE_HTML_FORMAT", true);

            try {
               MailAction.sendMail(map);
            } catch (Exception var24) {
               return "ads.admin.logon_settings.tfa_settings.unable_to_send_test_mail";
            }
         } else if (modeName.equalsIgnoreCase("TFA_SMS_AUTHENTICATOR")) {
            if (!SMSHandler.isSMSConfigured()) {
               return "ads.admin.logon_settings.tfa_settings.alert_sms_server_not_configured";
            }
         } else if (modeName.equalsIgnoreCase("TFA_DUO_AUTHENTICATOR")) {
            try {
               String clientId = params.optString("I_KEY", null);
               String apiHostName = params.optString("API_HOST_NAME", null);
               String secretKey = params.optString("S_KEY", null);
               String authAPIIKey = params.optString("AUTH_API_I_KEY", null);
               String authAPISKey = params.optString("AUTH_API_S_KEY", null);
               if (secretKey.equalsIgnoreCase("******************************")) {
                  secretKey = getTwoFactorAuthProperties("TFA_DUO_AUTHENTICATOR").optString("S_KEY", null);
               }

               if (authAPISKey.equalsIgnoreCase("******************************")) {
                  authAPISKey = getTwoFactorAuthProperties("TFA_DUO_AUTHENTICATOR").optString("AUTH_API_S_KEY", null);
               }

               if (params.optInt("WEB_SDK_VERSION") == 4) {
                  ADSDuoWebAuthenticator.verifyDuoV4Params(clientId, secretKey, apiHostName);
               } else {
                  ADSDuoWebAuthenticator.isValidDuoWebKey(params.optString("I_KEY", null), secretKey, params.optString("API_HOST_NAME", null));
               }

               if (!StrUtil.isEmpty(authAPIIKey) || !StrUtil.isEmpty(authAPISKey)) {
                  String preAuthApiUri = "/auth/v2/preauth";
                  HashMap apiResponse = ADSDuoWebAuthenticator.sendDuoAPIRequest(apiHostName, authAPIIKey, authAPISKey, preAuthApiUri, null, "POST");
                  String errorMsg = (String)apiResponse.get("ERROR");
                  int responseCode = (Integer)apiResponse.get("RESPONSE_CODE");
                  if (!StrUtil.isEmpty(errorMsg) && responseCode != 400) {
                     throw new Exception("ads.login.twofactor.duoweb_invalid_auth_api_keys");
                  }
               }
            } catch (Exception var27) {
               logger.log(Level.INFO, "", (Throwable)var27);
               return var27.getMessage();
            }
         } else if (modeName.equalsIgnoreCase("TFA_RSA_AUTHENTICATOR")) {
            String integType = params.has("INTEGRATION_TYPE") ? params.optString("INTEGRATION_TYPE") : "SDK";
            JSONObject testParams = null;
            if (!params.optString("RSA_USER_NAME_PREFIX").contains("userName") && !params.optString("RSA_USER_NAME_SUFIX").contains("userName")) {
               return "ads.admin.logon_settings.tfa_settings.rsa_authenticator.alert_enter_valid_username_pattern";
            }

            if ("API".equals(integType)) {
               testParams = new JSONObject(params.toString());

               try {
                  String accessKey = params.optString("API_ACCESS_KEY");
                  String accessId = params.optString("API_ACCESS_ID");
                  if ("******************************".equalsIgnoreCase(accessKey)) {
                     accessKey = CipherUtil.decrypt(getTwoFactorAuthProperties("TFA_RSA_AUTHENTICATOR").optString("API_ACCESS_KEY"));
                     testParams.put("API_ACCESS_KEY", accessKey);
                  }

                  if ("******************************".equalsIgnoreCase(accessId)) {
                     accessId = CipherUtil.decrypt(getTwoFactorAuthProperties("TFA_RSA_AUTHENTICATOR").optString("API_ACCESS_ID"));
                     testParams.put("API_ACCESS_ID", accessId);
                  }
               } catch (Exception var23) {
                  logger.log(Level.INFO, "", (Throwable)var23);
                  return "ads.admin.logon_settings.tfa_settings.rsa_authenticator.api.alert_test_failed_unexpected";
               }
            } else if ("SDK".equals(integType)) {
               testParams = (JSONObject)modeConfig.get("RSA_SD_CONF_PATH");
            }

            try {
               ADSRSAAuthenticator.test(testParams, integType);
            } catch (Exception var26) {
               if (var26.getMessage().startsWith("ads.")) {
                  return var26.getMessage();
               }

               return "ads.common.text.alert_unexpected_error";
            }
         } else if (modeName.equalsIgnoreCase("TFA_RADIUS_AUTHENTICATOR")) {
            boolean result = false;
            int intResult = 0;
            String tempUserName = "tespADS";
            String tempPassword = System.currentTimeMillis() + "pass";

            try {
               Properties serverProps = new Properties();
               serverProps.setProperty("SERVERNAME", params.optString("SERVER_NAME", null));
               serverProps.setProperty("PORT", params.optString("SERVER_PORT", null));
               String serverSecret = params.optString("SERVER_SECRET", null);
               if (serverSecret.equalsIgnoreCase("**********")) {
                  serverSecret = getTwoFactorAuthProperties("TFA_RADIUS_AUTHENTICATOR").optString("SERVER_SECRET", null);
               }

               serverProps.setProperty("SERVERSECRET", serverSecret);
               serverProps.setProperty("RETRIES", params.optString("AUTH_RETRIES", null));
               serverProps.setProperty("PROTOCOL", params.optString("SERVER_PROTOCOL", null));
               serverProps.setProperty("TIMEOUT", params.optString("TIME_OUT", null));
               intResult = ADSRadiusAuthenticator.radiusAuthenticate(tempUserName, tempPassword, serverProps);
               result = intResult > 0;
            } catch (Exception var22) {
               result = false;
               logger.log(Level.INFO, "", (Throwable)var22);
            } finally {
               if (intResult == -3) {
                  configStatus = "ads.admin.logon_settings.tfa_settings.radius.error.unknown_host";
               }
            }

            if ("".equalsIgnoreCase(configStatus) && !result) {
               configStatus = "ads.admin.logon_settings.tfa_settings.radius.error.invalid_radius_server";
            }
         }
      } catch (Exception var28) {
         logger.log(Level.INFO, "", (Throwable)var28);
      }

      return configStatus;
   }

   public static void setConfiguredProducts(JSONArray configuredProducts) {
      try {
         JSONObject configuredStatus = new JSONObject();

         for (int i = 0; i < configuredProducts.length(); i++) {
            JSONObject product = (JSONObject)configuredProducts.get(i);
            String tagName = product.optString("ID", null);
            boolean isEnabled = product.getBoolean("IS_ENABLED");
            configuredStatus.put(tagName, isEnabled);
         }

         CommonUtil.setCentralizedSettings("TFA_ENABLED_PRODUCTS", configuredStatus.toString());
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }
   }

   public static String getTwoFactorAuthClassName(String pamModuleName) {
      String className = null;

      try {
         DataObject obj = CommonUtil.getPersistence().get("AaaPamModule", new Criteria(Column.getColumn("AaaPamModule", "NAME"), pamModuleName, 0));
         Row pamRow = obj.getRow("AaaPamModule");
         className = (String)pamRow.get("CLASSNAME");
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return className;
   }

   public static Long getTwoFactorAuthModeID(String modeName) {
      Long modeId = null;

      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable("ADSTFAProviderModes"));
         sq.addSelectColumn(Column.getColumn("ADSTFAProviderModes", "*"));
         sq.setCriteria(new Criteria(Column.getColumn("ADSTFAProviderModes", "MODE_NAME"), modeName, 0));
         DataObject obj = CommonUtil.getPersistence().get(sq);
         Row row = obj.getRow("ADSTFAProviderModes");
         if (row != null) {
            modeId = (Long)row.get("MODE_ID");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return modeId;
   }

   public static JSONArray getEnabledTwoFactorAuthConfig() {
      JSONArray tfaProvidersList = new JSONArray();

      try {
         SelectQuery sq = new SelectQueryImpl(new Table("ADSTFAProviderModes"));
         sq.addSelectColumn(Column.getColumn("ADSTFAProviderModes", "*"));
         Criteria criteria = new Criteria(Column.getColumn("ADSTFAProviderModes", "ENABLED"), Boolean.TRUE, 0);
         criteria = criteria.and(Column.getColumn("ADSTFAProviderModes", "IS_PRIMARY"), Boolean.TRUE, 0);
         sq.setCriteria(criteria);
         sq.addSortColumn(new SortColumn(Column.getColumn("ADSTFAProviderModes", "PROVIDER_ID"), true));
         DataObject obj = CommonUtil.getPersistence().get(sq);
         DataObject pamObj = CommonUtil.getPersistence().get("AaaPamModule", (Criteria)null);
         Iterator it = obj.getRows("ADSTFAProviderModes", (Criteria)null);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            JSONObject tfaProviderMode = new JSONObject();
            tfaProviderMode.put("MODE_ID", r.get("MODE_ID"));
            String modeName = (String)r.get("MODE_NAME");
            tfaProviderMode.put("MODE_NAME", modeName + "_SELF");
            tfaProviderMode.put("MODE_DISPLAY_NAME", r.get("MODE_DISPLAY_NAME"));
            tfaProviderMode.put("HELP_URL", r.get("HELP_URL"));
            if (((String)r.get("MODE_NAME")).equalsIgnoreCase("TFA_CUSTOM_TOTP_AUTHENTICATOR")) {
               JSONObject modeParams = getTwoFactorAuthProperties("TFA_CUSTOM_TOTP_AUTHENTICATOR");
               String imageIcon = modeParams.optString("AUTHENTICATOR_LOGO", null);
               String modeDisplayName = modeParams.optString("AUTHENTICATOR_NAME", null);
               tfaProviderMode.put("MODE_ICON", imageIcon != null ? imageIcon : IMAGE_LOCATION + "totp-default-logo.png");
               tfaProviderMode.put("CUSTOM_AUTH_NAME", modeDisplayName);
            } else if (r.get("HELP_URL") != null) {
               String helpUrlJsonStr = (String)r.get("HELP_URL");
               JSONObject helpUrlJson = new JSONObject(helpUrlJsonStr);
               String imageIcon = (String)helpUrlJson.get("image_icon");
               tfaProviderMode.put("MODE_ICON", imageIcon);
            }

            Long pamId = (Long)r.get("PROVIDER_ID");
            Row pamRow = pamObj.getRow("AaaPamModule", new Criteria(Column.getColumn("AaaPamModule", "PAMMODULE_ID"), pamId, 0));
            tfaProviderMode.put("PAM_CLASS_NAME", pamRow.get("CLASSNAME"));
            tfaProviderMode.put("PAM_MODULE_NAME", pamRow.get("NAME"));
            tfaProviderMode.put("PAM_MODULE_ID", pamId);
            tfaProvidersList.put(tfaProviderMode);
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, "", (Throwable)var12);
      }

      return tfaProvidersList;
   }

   public static JSONObject getTwoFactorAuthUserDetails(String loginName, String domainName) {
      JSONObject details = new JSONObject();

      try {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
         Criteria crit = new Criteria(Column.getColumn("ADSTFAUserEnrollment", "LOGIN_NAME"), loginName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("ADSTFAUserEnrollment", "DOMAIN_NAME"), domainName, 0, false));
         DataObject dobj = CommonUtil.getPersistence().get("ADSTFAUserEnrollment", crit);
         if (!dobj.isEmpty()) {
            Row r = dobj.getFirstRow("ADSTFAUserEnrollment");
            details.put("ATTRIBUTE_VALUE", r.get("ATTRIBUTE_VALUE"));
            details.put("IS_ENROLLED", r.get("IS_ENROLLED"));
            Long modeId = (Long)r.get("MODE_ID");
            String modeName = modeIdMap.get(modeId).optString("MODE_NAME", null);
            String helpUrlJsonStr = modeIdMap.get(modeId).optString("HELP_URL", null);
            String modeDisplayName = modeIdMap.get(modeId).optString("MODE_DISPLAY_NAME", null);
            String imageIcon = null;
            String customAuthName = null;
            if (modeName.equalsIgnoreCase("TFA_CUSTOM_TOTP_AUTHENTICATOR")) {
               JSONObject modeParams = getTwoFactorAuthProperties("TFA_CUSTOM_TOTP_AUTHENTICATOR");
               imageIcon = modeParams.optString("AUTHENTICATOR_LOGO", null);
               customAuthName = modeParams.optString("AUTHENTICATOR_NAME", null);
               details.put("CUSTOM_AUTH_NAME", customAuthName);
               details.put("MODE_ICON", imageIcon != null ? imageIcon : IMAGE_LOCATION + "totp-default-logo.png");
            } else if (helpUrlJsonStr != null) {
               JSONObject helpUrlJson = new JSONObject(helpUrlJsonStr);
               imageIcon = (String)helpUrlJson.get("image_icon");
               details.put("MODE_ICON", imageIcon);
            }

            details.put("MODE_ID", modeId);
            details.put("MODE_NAME", modeName);
            details.put("MODE_DISPLAY_NAME", modeDisplayName);
            details.put("HELP_URL", helpUrlJsonStr);
            details.put("PAMMODULE_NAME", modeIdMap.get(modeId).optString("NAME", null));
            details.put("PAMMODULE_ID", modeIdMap.get(modeId).getLong("PAMMODULE_ID"));
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, "", (Throwable)var13);
      }

      return details;
   }

   public static JSONObject getTwoFactorAuthUserDetails(String loginName, String domainName, String authName) {
      JSONObject details = new JSONObject();

      try {
         JSONObject userDetails = getTwoFactorAuthUserDetails(loginName, domainName);
         if (userDetails.has("PAMMODULE_NAME") && userDetails.optString("PAMMODULE_NAME").equalsIgnoreCase(authName)) {
            details = userDetails;
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return details;
   }

   public static String updateTrustedBrowser(HttpServletRequest request, String loginName, String domainName, String modeName) {
      String tfaTrustToken = null;

      try {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
         String tableName = "ADSTFATrust";
         boolean isNew = false;
         String currentTime = Long.valueOf(System.currentTimeMillis()).toString();
         String ipAddress = getClientIpAddr(request);
         String browserName = CommonUtil.getBrowserName(request);
         Criteria cr = new Criteria(Column.getColumn(tableName, "LOGIN_NAME"), loginName, 0, false);
         cr = cr.and(new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0, false));
         cr = cr.and(new Criteria(Column.getColumn(tableName, "IP"), ipAddress, 0));
         cr = cr.and(new Criteria(Column.getColumn(tableName, "USER_AGENT"), browserName, 0, false));
         DataObject dObj = CommonUtil.getPersistence().get(tableName, cr);
         Row r;
         if (dObj.isEmpty()) {
            r = new Row(tableName);
            isNew = true;
         } else {
            r = dObj.getFirstRow(tableName);
         }

         r.set("LOGIN_NAME", loginName);
         r.set("DOMAIN_NAME", domainName);
         r.set("TIME", currentTime);
         r.set("IP", ipAddress);
         r.set("MODE_ID", getTwoFactorAuthModeID(modeName));
         r.set("USER_AGENT", browserName);
         tfaTrustToken = StrUtil.generateHash();
         r.set("TFA_TRUST_TOKEN", tfaTrustToken);
         if (isNew) {
            dObj.addRow(r);
         } else {
            dObj.updateRow(r);
         }

         CommonUtil.getPersistence().update(dObj);
         request.getSession().setAttribute("VALID_TFA_COOKIE", true);
      } catch (Exception var13) {
         logger.log(Level.INFO, "", (Throwable)var13);
      }

      return tfaTrustToken;
   }

   public static Long getTrustedBrowserID(String columnName, String columnValue, String loginName, String domainName) {
      String tableName = "ADSTFATrust";

      try {
         Criteria c = new Criteria(Column.getColumn(tableName, columnName), columnValue, 0)
            .and(new Criteria(Column.getColumn(tableName, "LOGIN_NAME"), loginName, 0))
            .and(new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0));
         DataObject dObj = CommonUtil.getPersistence().get(tableName, c);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow(tableName);
            return (Long)r.get("ID");
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return null;
   }

   public static String getClientIpAddr(HttpServletRequest request) throws Exception {
      String ip = ProxyUtil.getForwardedHeaderValue(request);
      if (ip != null) {
         String[] ips = ip.split(",");
         ip = ips[0];
         ip = ip.contains(":") ? ip.split(":")[0] : ip;
      }

      if (ip == null || ip.length() == 0 || "unknown".equalsIgnoreCase(ip)) {
         ip = request.getRemoteAddr();
      }

      if (ip.equalsIgnoreCase("127.0.0.1")) {
         try {
            ip = InetAddress.getLocalHost().getHostAddress();
         } catch (Exception var3) {
            ip = "127.0.0.1";
         }
      }

      if (ConnectionUtil.isValidIP(ip)) {
         return ip;
      } else {
         throw new Exception("Invalid IP");
      }
   }

   public static void deleteTrustedBrowsers(JSONArray browserIds, String loginName, String domainName) {
      try {
         Long[] ids = new Long[browserIds.length()];

         for (int i = 0; i < browserIds.length(); i++) {
            ids[i] = browserIds.getLong(i);
         }

         CommonUtil.getPersistence()
            .delete(
               new Criteria(Column.getColumn("ADSTFATrust", "ID"), ids, 8)
                  .and(new Criteria(Column.getColumn("ADSTFATrust", "LOGIN_NAME"), loginName, 0))
                  .and(new Criteria(Column.getColumn("ADSTFATrust", "DOMAIN_NAME"), domainName, 0))
            );
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }
   }

   public static void deleteAllTrustedBrowsers(String loginName, String domainName) {
      try {
         Criteria cri = new Criteria(Column.getColumn("ADSTFATrust", "LOGIN_NAME"), loginName, 0);
         cri = cri.and(new Criteria(Column.getColumn("ADSTFATrust", "DOMAIN_NAME"), domainName, 0));
         CommonUtil.getPersistence().delete(cri);
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public static JSONArray getUserTrustedBrowsers(HttpServletRequest request, String loginName, String domainName, JSONObject queryParams) {
      JSONArray trustedBrowsers = new JSONArray();

      try {
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
         Long userId = CommonUtil.getUserId(loginName, domainName);
         SelectQuery trustedBrowserQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
         trustedBrowserQuery.addSelectColumn(Column.getColumn(null, "*"));
         trustedBrowserQuery.addJoin(
            new Join(
               Table.getTable("AaaLogin"), Table.getTable("ADSTFATrust"), new String[]{"NAME", "DOMAINNAME"}, new String[]{"LOGIN_NAME", "DOMAIN_NAME"}, 2
            )
         );
         trustedBrowserQuery.addSortColumn(new SortColumn(Column.getColumn("AaaLogin", "USER_ID"), true));
         Criteria trustedBrowserCri = new Criteria(Column.getColumn("ADSTFATrust", "LOGIN_NAME"), loginName, 0, false);
         trustedBrowserCri = trustedBrowserCri.and(new Criteria(Column.getColumn("ADSTFATrust", "DOMAIN_NAME"), domainName, 0, false));
         Criteria cri = getTrustedBrowserSearchCriteria(queryParams);
         if (cri != null) {
            trustedBrowserCri = cri.and(trustedBrowserCri);
         }

         trustedBrowserQuery.setCriteria(trustedBrowserCri);
         JSONObject navigation = getUserEnrollmentNavigation(new JSONObject());
         int recPerPage = queryParams.has("RECORDS_PER_PAGE") ? queryParams.getInt("RECORDS_PER_PAGE") : navigation.getInt("RECORDS_PER_PAGE");
         int pageNav = queryParams.has("PAGE") ? queryParams.getInt("PAGE") : navigation.getInt("PAGE");
         int startCount = 1 + (recPerPage * pageNav - recPerPage);
         startCount = startCount < 0 ? 0 : startCount;
         trustedBrowserQuery.setRange(new Range(startCount, recPerPage));
         DataObject dObj = CommonUtil.getPersistence().get(trustedBrowserQuery);
         Long currentEnrollmentId = ADSTwoFactorAuthenticatorUtil.getBrowserEnrollmentId(request, loginName, domainName);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows("ADSTFATrust");

            while (it.hasNext()) {
               Row trustedBrowser = (Row)it.next();
               JSONObject trustDetails = new JSONObject();
               Long browserId = (Long)trustedBrowser.get("ID");
               trustDetails.put("ID", browserId);
               if (browserId.equals(currentEnrollmentId)) {
                  trustDetails.put("CURRENT_BROWSER", true);
               }

               trustDetails.put("LOGIN_NAME", loginName);
               trustDetails.put("DOMAIN_NAME", domainName);
               trustDetails.put("MODE_ID", trustedBrowser.get("MODE_ID"));
               trustDetails.put("IP", trustedBrowser.get("IP"));
               trustDetails.put("USER_AGENT", trustedBrowser.get("USER_AGENT"));
               Long time = (Long)trustedBrowser.get("TIME");
               JSONObject userPersonalizeDetails = PersonalizeUtil.getDateTimeFormat(userId, request);
               SimpleDateFormat dateFormat = new SimpleDateFormat(userPersonalizeDetails.optString("TIME_FORMAT"));
               dateFormat.setTimeZone((TimeZone)userPersonalizeDetails.get("TIME_ZONE_VALUE"));
               Date enrollredOn = new Date(time);
               trustDetails.put("TIME", dateFormat.format(enrollredOn));
               trustedBrowsers.put(trustDetails);
            }
         }
      } catch (Exception var23) {
         logger.log(Level.INFO, "", (Throwable)var23);
      }

      return trustedBrowsers;
   }

   private static Criteria getTrustedBrowserSearchCriteria(JSONObject searchObj) {
      Criteria cri = null;

      try {
         if (searchObj.has("SEARCH_IP_ADDRESS")) {
            cri = new Criteria(Column.getColumn("ADSTFATrust", "IP"), searchObj.optString("SEARCH_IP_ADDRESS", null), 12, false);
         }

         if (searchObj.has("SEARCH_USER_AGENT")) {
            Criteria userAgentCri = new Criteria(Column.getColumn("ADSTFATrust", "USER_AGENT"), searchObj.optString("SEARCH_USER_AGENT", null), 12, false);
            if (cri == null) {
               cri = userAgentCri;
            } else {
               cri = cri.and(userAgentCri);
            }
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }

      return cri;
   }

   public static JSONObject getTrustedBrowsersNavigation(String loginName, String domainName, JSONObject searchObj) {
      JSONObject navigation = new JSONObject();

      try {
         int rowCount = 10;
         int totalCount = getNumberOfTrustedBrowsers(loginName, domainName, searchObj);
         int endCount = rowCount;
         if (totalCount < rowCount) {
            endCount = totalCount;
         }

         navigation.put("PAGE", 1);
         navigation.put("START_COUNT", 1);
         navigation.put("RECORDS_PER_PAGE", rowCount);
         navigation.put("END_COUNT", endCount);
         navigation.put("TOTAL_COUNT", totalCount);
         JSONArray rowConfig = new JSONArray();
         rowConfig.put(10);
         rowConfig.put(20);
         rowConfig.put(50);
         rowConfig.put(100);
         navigation.put("RECORDS_PER_PAGE_OPTIONS", rowConfig);
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return navigation;
   }

   public static int getNumberOfTrustedBrowsers(String loginName, String domainName, JSONObject searchObj) {
      int numberOfTrustedBrowsers = 0;

      try {
         Date date = new Date();
         Date expiredDate = new Date(date.getTime() - ADSTwoFactorAuthenticatorUtil.getCookieValidity() * 24 * 3600 * 1000L);
         Timestamp expiredTime = new Timestamp(expiredDate.getTime());
         CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("ADSTFATrust", "TIME"), expiredTime.getTime(), 7));
         SelectQuery trustedBrowserQuery = new SelectQueryImpl(Table.getTable("AaaLogin"));
         trustedBrowserQuery.addSelectColumn(Column.getColumn(null, "*"));
         Column countColumn = Column.getColumn(null, "*");
         trustedBrowserQuery.addSelectColumn(countColumn.count());
         trustedBrowserQuery.addJoin(
            new Join(
               Table.getTable("AaaLogin"), Table.getTable("ADSTFATrust"), new String[]{"NAME", "DOMAINNAME"}, new String[]{"LOGIN_NAME", "DOMAIN_NAME"}, 2
            )
         );
         Criteria trustedBrowserCri = new Criteria(Column.getColumn("ADSTFATrust", "LOGIN_NAME"), loginName, 0, false);
         trustedBrowserCri = trustedBrowserCri.and(
            new Criteria(Column.getColumn("ADSTFATrust", "DOMAIN_NAME"), ADSAuthenticatorUtil.getAAAMappingDomainName(domainName), 0, false)
         );
         Criteria cri = getTrustedBrowserSearchCriteria(searchObj);
         if (cri != null) {
            trustedBrowserCri = cri.and(trustedBrowserCri);
         }

         trustedBrowserQuery.setCriteria(trustedBrowserCri);
         numberOfTrustedBrowsers = DBUtil.getQueryResultCount(trustedBrowserQuery);
      } catch (Exception var11) {
         logger.log(Level.INFO, "", (Throwable)var11);
      }

      return numberOfTrustedBrowsers;
   }

   public static String enrollUserDetails(String loginName, String domainName, String modeName, Boolean isEnrolled, String secretKey) {
      String secretkey = null;

      try {
         Long modeId = getTwoFactorAuthModeID(modeName);
         domainName = ADSAuthenticatorUtil.getAAAMappingDomainName(domainName);
         Criteria crit = new Criteria(Column.getColumn("ADSTFAUserEnrollment", "LOGIN_NAME"), loginName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("ADSTFAUserEnrollment", "DOMAIN_NAME"), domainName, 0, false));
         DataObject dobj = CommonUtil.getPersistence().get("ADSTFAUserEnrollment", crit);
         Row row = null;
         if (dobj.isEmpty()) {
            row = new Row("ADSTFAUserEnrollment");
            row.set("LOGIN_NAME", loginName);
            row.set("DOMAIN_NAME", domainName);
            row.set("MODE_ID", modeId);
            row.set("ATTRIBUTE_VALUE", secretKey);
            row.set("IS_ENROLLED", isEnrolled);
            dobj.addRow(row);
         } else {
            row = dobj.getFirstRow("ADSTFAUserEnrollment");
            row.set("ATTRIBUTE_VALUE", secretKey);
            row.set("IS_ENROLLED", isEnrolled);
            row.set("MODE_ID", modeId);
            dobj.updateRow(row);
         }

         CommonUtil.getPersistence().update(dobj);
         Criteria cri = new Criteria(Column.getColumn("ADSTFATrust", "LOGIN_NAME"), loginName, 0);
         cri = cri.and(new Criteria(Column.getColumn("ADSTFATrust", "DOMAIN_NAME"), domainName, 0));
         cri = cri.and(new Criteria(Column.getColumn("ADSTFATrust", "MODE_ID"), modeId, 1));
         CommonUtil.getPersistence().delete(cri);
      } catch (Exception var11) {
         logger.log(Level.INFO, "", (Throwable)var11);
      }

      return secretkey;
   }

   public static JSONObject getTwoFactorAuthProperties(String modeName) {
      JSONObject tfaProperties = new JSONObject();

      try {
         SelectQuery sq = new SelectQueryImpl(new Table("ADSTFAProviderModes"));
         sq.addJoin(new Join("ADSTFAProviderModes", "ADSTFAModeParams", new String[]{"MODE_ID"}, new String[]{"MODE_ID"}, 2));
         sq.addSelectColumn(Column.getColumn("ADSTFAProviderModes", "*"));
         sq.addSelectColumn(Column.getColumn("ADSTFAModeParams", "*"));
         sq.setCriteria(new Criteria(Column.getColumn("ADSTFAProviderModes", "MODE_NAME"), modeName, 0));
         DataObject obj = CommonUtil.getPersistence().get(sq);
         Iterator paramIterator = obj.getRows("ADSTFAModeParams");

         while (paramIterator.hasNext()) {
            Row paramRow = (Row)paramIterator.next();
            String paramName = (String)paramRow.get("PARAM_NAME");
            String paramValue = (String)paramRow.get("PARAM_VALUE");
            if (paramName.equals("S_KEY") || paramName.equals("SERVER_SECRET") || paramName.equals("AUTH_API_S_KEY")) {
               paramValue = CipherUtil.decrypt(paramValue);
            }

            tfaProperties.put(paramName, paramValue);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return tfaProperties;
   }

   public static JSONArray getTwoFactorAuthList(List<ADSAuthDO> authDOs) {
      JSONArray providersList = new JSONArray();

      try {
         String[] authNames = new String[authDOs.size()];

         for (int i = 0; i < authDOs.size(); i++) {
            ADSAuthDO auth = authDOs.get(i);
            authNames[i] = auth.getName();
         }

         SelectQuery sq = new SelectQueryImpl(new Table("ADSTFAProviderModes"));
         sq.addSelectColumn(Column.getColumn("ADSTFAProviderModes", "*"));
         Criteria criteria = new Criteria(Column.getColumn("ADSTFAProviderModes", "ENABLED"), Boolean.TRUE, 0);
         criteria = criteria.and(Column.getColumn("ADSTFAProviderModes", "MODE_NAME"), authNames, 8);
         criteria = criteria.and(Column.getColumn("ADSTFAProviderModes", "IS_PRIMARY"), Boolean.TRUE, 0);
         sq.setCriteria(criteria);
         sq.addSortColumn(new SortColumn(Column.getColumn("ADSTFAProviderModes", "PROVIDER_ID"), true));
         DataObject obj = CommonUtil.getPersistence().get(sq);
         DataObject pamObj = CommonUtil.getPersistence().get("AaaPamModule", (Criteria)null);
         Iterator it = obj.getRows("ADSTFAProviderModes", (Criteria)null);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            JSONObject tfaProviderMode = new JSONObject();
            tfaProviderMode.put("MODE_ID", r.get("MODE_ID"));
            tfaProviderMode.put("MODE_NAME", r.get("MODE_NAME"));
            tfaProviderMode.put("MODE_DISPLAY_NAME", r.get("MODE_DISPLAY_NAME"));
            tfaProviderMode.put("HELP_URL", r.get("HELP_URL"));
            if (r.get("HELP_URL") != null && !((String)r.get("MODE_NAME")).equalsIgnoreCase("TFA_CUSTOM_TOTP_AUTHENTICATOR")) {
               String helpUrlJsonStr = (String)r.get("HELP_URL");
               JSONObject helpUrlJson = new JSONObject(helpUrlJsonStr);
               String imageIcon = (String)helpUrlJson.get("image_icon");
               tfaProviderMode.put("MODE_ICON", imageIcon);
            } else if (((String)r.get("MODE_NAME")).equalsIgnoreCase("TFA_CUSTOM_TOTP_AUTHENTICATOR")) {
               JSONObject modeParams = getTwoFactorAuthProperties("TFA_CUSTOM_TOTP_AUTHENTICATOR");
               String imageIcon = modeParams.optString("AUTHENTICATOR_LOGO", null);
               tfaProviderMode.put("CUSTOM_AUTH_NAME", modeParams.optString("AUTHENTICATOR_NAME", null));
               tfaProviderMode.put("MODE_ICON", imageIcon != null ? imageIcon : IMAGE_LOCATION + "totp-default-logo.png");
            }

            Long pamId = (Long)r.get("PROVIDER_ID");
            Row pamRow = pamObj.getRow("AaaPamModule", new Criteria(Column.getColumn("AaaPamModule", "PAMMODULE_ID"), pamId, 0));
            tfaProviderMode.put("PAM_CLASS_NAME", pamRow.get("CLASSNAME"));
            tfaProviderMode.put("PAM_MODULE_NAME", pamRow.get("NAME"));
            tfaProviderMode.put("PAM_MODULE_ID", pamId);
            providersList.put(tfaProviderMode);
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, "", (Throwable)var13);
      }

      return providersList;
   }

   public static List<Long> getEnabledTFAModes() {
      List<Long> enabledTFAModes = new ArrayList<>();

      try {
         DataObject dObj = CommonUtil.getPersistence().get("ADSTFAProviderModes", (Criteria)null);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows("ADSTFAProviderModes");

            while (it.hasNext()) {
               Row providerRow = (Row)it.next();
               Boolean isEnabled = (Boolean)providerRow.get("ENABLED");
               if (isEnabled) {
                  enabledTFAModes.add((Long)providerRow.get("PROVIDER_ID"));
               }
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return enabledTFAModes;
   }

   public static void deleteUserEnrollment(JSONArray userIds) {
      Long[] ids = new Long[userIds.length()];

      for (int i = 0; i < userIds.length(); i++) {
         ids[i] = userIds.getLong(i);
      }

      Criteria aaaloginCriteria = new Criteria(Column.getColumn("AaaLogin", "USER_ID"), ids, 8);
      deleteUserEnrollment(aaaloginCriteria);
   }

   public static void deleteUserEnrollment(Criteria aaaloginCriteria) {
      try {
         Criteria criteria = null;
         Criteria trsutedBrowserCri = null;
         DataObject loginObj = CommonUtil.getPersistence().get("AaaLogin", aaaloginCriteria);
         if (!loginObj.isEmpty()) {
            Iterator it = loginObj.getRows("AaaLogin");

            while (it.hasNext()) {
               Row loginRow = (Row)it.next();
               String loginName = (String)loginRow.get("NAME");
               String domainName = (String)loginRow.get("DOMAINNAME");
               Criteria loginCri = new Criteria(Column.getColumn("ADSTFAUserEnrollment", "LOGIN_NAME"), loginName, 0, false);
               loginCri = loginCri.and(new Criteria(Column.getColumn("ADSTFAUserEnrollment", "DOMAIN_NAME"), domainName, 0, false));
               if (criteria == null) {
                  criteria = loginCri;
               } else {
                  criteria = criteria.or(loginCri);
               }

               Criteria browserCri = new Criteria(Column.getColumn("ADSTFATrust", "LOGIN_NAME"), loginName, 0, false);
               browserCri = browserCri.and(new Criteria(Column.getColumn("ADSTFATrust", "DOMAIN_NAME"), domainName, 0, false));
               if (trsutedBrowserCri == null) {
                  trsutedBrowserCri = browserCri;
               } else {
                  trsutedBrowserCri = trsutedBrowserCri.or(browserCri);
               }

               removeBackupVerificationCodeEnrollment(loginName, domainName);
               ADSTwoFactorTOTPUtil.clearUsedTOTPBuffer(loginName, domainName);
            }

            CommonUtil.getPersistence().delete(criteria);
            CommonUtil.getPersistence().delete(trsutedBrowserCri);
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "", (Throwable)var10);
      }
   }

   public static String getUserNameFromPattern(String loginName, String domainName, String userNamePattern) {
      String userName = null;

      try {
         if (userNamePattern.toLowerCase().indexOf("domainDNSName%".toLowerCase()) != -1) {
            if (ADSDomainHandler.checkDomainExists(domainName)) {
               domainName = ADSDomainHandler.getDomainDetails(domainName).optString("DOMAIN_DNS_NAME", null);
            }

            userName = userNamePattern.indexOf("%domainDNSName%") != -1
               ? userNamePattern.replace("%domainDNSName%", domainName.toLowerCase())
               : userNamePattern.replace("%capsDomainDNSName%", domainName.toUpperCase());
         } else if (userNamePattern.toLowerCase().indexOf("domainFlatName%".toLowerCase()) != -1) {
            if (ADSDomainHandler.checkDomainExists(domainName)) {
               domainName = ADSDomainHandler.getDomainDetails(domainName).optString("DOMAIN_FLAT_NAME", null);
            }

            userName = userNamePattern.indexOf("%domainFlatName%") != -1
               ? userNamePattern.replace("%domainFlatName%", domainName.toLowerCase())
               : userNamePattern.replace("%capsDomainFlatName%", domainName.toUpperCase());
         } else {
            userName = userNamePattern;
         }

         if (userName.toLowerCase().indexOf("userName%".toLowerCase()) != -1) {
            userName = userName.replace("%userName%", loginName.toLowerCase());
            userName = userName.replace("%capsUserName%", loginName.toUpperCase());
         }

         userName = userName.replace("%\\%", "\\");
         userName = userName.replace("%@%", "@");
         userName = userName.replace("%%", "");
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return userName;
   }

   public static String getTFAEnabledModes() {
      List<String> enabledTFAModes = new ArrayList<>();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         DataObject dObj = CommonUtil.getPersistence().get("ADSTFAProviderModes", (Criteria)null);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows("ADSTFAProviderModes");

            while (it.hasNext()) {
               Row providerRow = (Row)it.next();
               Boolean isEnabled = (Boolean)providerRow.get("ENABLED");
               if (isEnabled) {
                  enabledTFAModes.add(rb.getString(providerRow.get("MODE_DISPLAY_NAME").toString()));
               }
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error Occurred while getting TFAEnabled Modes : " + var6.getMessage());
      }

      return enabledTFAModes.isEmpty() ? null : enabledTFAModes.toString();
   }

   public static int getTFAEnabledUsersCount() {
      int noOfUsers = 0;

      try {
         SelectQuery enrollmentQuery = new SelectQueryImpl(Table.getTable("ADSTFAUserEnrollment"));
         Column userCount = Column.getColumn("ADSTFAUserEnrollment", "IS_ENROLLED");
         enrollmentQuery.addSelectColumn(userCount);
         Criteria enrollmentCri = new Criteria(Column.getColumn("ADSTFAUserEnrollment", "IS_ENROLLED"), true, 0);
         enrollmentQuery.setCriteria(enrollmentCri);
         noOfUsers = DBUtil.getQueryResultCount(enrollmentQuery);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Error Occurred while getting TFAEnabled Users Count : " + var4.getMessage());
      }

      return noOfUsers;
   }

   public static Boolean isForceTFAEnabled() {
      String tfaStatus = CommonUtil.getProductParamValue("FORCE_TFA_STATUS");
      return tfaStatus != null && tfaStatus.equalsIgnoreCase("true") ? Boolean.TRUE : Boolean.FALSE;
   }

   public static JSONObject getTwoFactorAdvancedConfig() {
      JSONObject advancedConfig = new JSONObject();

      try {
         if (CommonUtil.getProductParamValue("TFA_COOKIE_VALIDITY") != null) {
            Integer browserTrustDays = Integer.parseInt(CommonUtil.getProductParamValue("TFA_COOKIE_VALIDITY"));
            if (browserTrustDays.equals(0)) {
               advancedConfig.put("IS_TRUST_BROWSER_ENABLED", false);
               advancedConfig.put("TRUST_DAYS", ADSTwoFactorAuthenticatorUtil.getMaxAllowedCookieValidity());
            } else {
               advancedConfig.put("IS_TRUST_BROWSER_ENABLED", true);
               advancedConfig.put("TRUST_DAYS", browserTrustDays);
            }
         } else {
            advancedConfig.put("IS_TRUST_BROWSER_ENABLED", true);
            advancedConfig.put("TRUST_DAYS", ADSTwoFactorAuthenticatorUtil.getMaxAllowedCookieValidity());
         }

         ADSSkipTwoFactorConfigInterface adsSkipTwoFactorConfigInterface = ADSObjectBuilder.getInstance().getSkipTFAImpl();
         if (adsSkipTwoFactorConfigInterface != null) {
            JSONObject skippedTFATechnicianDetails = adsSkipTwoFactorConfigInterface.getSkippedTFATechniciansDetails();
            advancedConfig.put(
               "IS_SKIP_TFA_ENABLED", skippedTFATechnicianDetails.has("IS_SKIP_TFA_ENABLED") ? skippedTFATechnicianDetails.get("IS_SKIP_TFA_ENABLED") : false
            );
            advancedConfig.put("SKIPPED_NAMES", skippedTFATechnicianDetails.has("SKIPPED_NAMES") ? skippedTFATechnicianDetails.get("SKIPPED_NAMES") : "");
         }

         advancedConfig.put("TFA_MAX_BROWSER_TRUST_DAYS", ADSTwoFactorAuthenticatorUtil.getMaxAllowedCookieValidity());
      } catch (Exception var3) {
         logger.log(Level.INFO, "Error Occurred while getting getTwoFactorAdvancedConfig : " + var3.getMessage());
      }

      return advancedConfig;
   }

   static {
      try {
         modeIdMap = getModeIdMap();
      } catch (Exception var1) {
         logger.log(Level.INFO, "", (Throwable)var1);
      }
   }
}
