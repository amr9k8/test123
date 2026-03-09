package com.manageengine.adssp.server.configuration.securitycenter;

import com.adventnet.sym.adsm.common.webclient.api.ADSCentralizedSSLAPI;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.ads.fw.util.XMLHandler;
import com.manageengine.adssp.server.admin.AgentSchedulerHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.db.backup.ADSSPBackupPasswordProvider;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.directorysearch.DirectorySearchHandler;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.security.SecurityAlertDataHandlerImpl;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ProductSecurityImpl implements SecurityCenterInterface {
   private static final Logger LOGGER = Logger.getLogger(ProductSecurityImpl.class.getName());
   private static XMLHandler serverXMLFile = null;
   private static volatile ProductSecurityImpl instance = null;

   public static ProductSecurityImpl getInstance() {
      if (instance == null) {
         synchronized (ProductSecurityImpl.class) {
            if (instance == null) {
               instance = new ProductSecurityImpl();
            }
         }
      }

      return instance;
   }

   public XMLHandler getServerXMLFile() {
      if (serverXMLFile == null) {
         serverXMLFile = new XMLHandler("server.xml");
      }

      return serverXMLFile;
   }

   @Override
   public JSONObject getSettings(Long userId, JSONObject settings, boolean isConfigStatusAloneNeeded) {
      JSONObject securitySettings = new JSONObject();

      try {
         ProductSecurityImpl prodSecurityImpl = getInstance();
         Method methodName = ProductSecurityImpl.class.getMethod(settings.optString("METHOD_NAME"), Long.class, JSONObject.class, boolean.class);
         if (!Objects.isNull(methodName)) {
            securitySettings = (JSONObject)methodName.invoke(prodSecurityImpl, userId, settings, isConfigStatusAloneNeeded);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in the  getSettings:: " + var7.getMessage(), (Throwable)var7);
      }

      return securitySettings;
   }

   private JSONObject populateCommonSettings(
      JSONObject settings,
      boolean isConfigured,
      boolean isSkipped,
      String descriptionKey,
      String actionTextKey,
      String popupFunction,
      boolean hideAction,
      String alertKeyText
   ) {
      settings.put("IS_SKIPPED", isSkipped);
      settings.put("IS_CONFIGURED", isSkipped ? false : isConfigured);
      settings.put("DESCRIPTION", descriptionKey);
      if (actionTextKey == null) {
         settings.put("ACTION_TEXT", isConfigured ? "ads.common.text.enabled" : "ads.common.text.enable");
      } else {
         settings.put("ACTION_TEXT", actionTextKey);
      }

      if (popupFunction != null) {
         settings.put("POPUP_REDIRECT_FUNCTION", popupFunction);
      }

      if (alertKeyText != null) {
         settings.put("ALERT_TEXT", alertKeyText);
      }

      settings.put("HIDE_ACTION", hideAction);
      return settings;
   }

   private JSONObject populateCommonSettings(
      JSONObject settings, boolean isConfigured, boolean isSkipped, String descriptionKey, String actionTextKey, String popupFunction
   ) {
      return this.populateCommonSettings(settings, isConfigured, isSkipped, descriptionKey, actionTextKey, popupFunction, false, null);
   }

   private JSONObject populateCommonSettings(JSONObject settings, boolean isConfigured, boolean isSkipped, String descriptionKey) {
      return this.populateCommonSettings(settings, isConfigured, isSkipped, descriptionKey, null, null);
   }

   private JSONObject populateCommonSettings(JSONObject settings, boolean isConfigured, boolean isSkipped, String descriptionKey, String actionTextKey) {
      return this.populateCommonSettings(settings, isConfigured, isSkipped, descriptionKey, actionTextKey, null);
   }

   public JSONObject getHTTPSDetails(Long userId, JSONObject settings, boolean isConfigStatusAloneNeeded) {
      boolean isConfigured = this.getServerXMLFile().getConnectionDetails().optBoolean("IS_SSL_ENABLED");
      return this.populateCommonSettings(settings, isConfigured, false, "adssp.configuration.sc.product_security.https_settings.enable_https.description");
   }

   public JSONObject getSecureTLSVersionDetails(Long userId, JSONObject settings, boolean isConfigStatusAloneNeeded) {
      String tlsVersions = this.getServerXMLFile().getConnectionSettings("name", "SSL", "sslEnabledProtocols");
      boolean isConfigured = tlsVersions != null && "TLSv1.2".equals(tlsVersions);
      return this.populateCommonSettings(settings, isConfigured, false, "adssp.configuration.sc.product_security.https_settings.enable_secure_tls.description");
   }

   public JSONObject getMailConnectionSecurityDetails(Long userId, JSONObject settings, boolean isConfigStatusAloneNeeded) throws Exception {
      boolean isSkipped = true;
      boolean isConfigured = false;
      JSONObject mailSettings = MailHandler.getMailSettings();
      if (mailSettings.has("SERVER_NAME")) {
         isSkipped = false;
         if (mailSettings.optLong("CONNECTION_SECURITY_ID") > 0L) {
            isConfigured = true;
         }
      }

      settings.put("IS_CONFIGURED", isConfigured);
      return this.populateCommonSettings(
         settings,
         isConfigured,
         isSkipped,
         "adssp.configuration.sc.product_security.other_product_settings.configure_mail_connection_security.description",
         settings.optBoolean("IS_CONFIGURED") ? "adssp.login.tfa.configured" : "ads.common.text.configure"
      );
   }

   public JSONObject getSecureCipherSuitesDetails(Long userId, JSONObject settings, boolean isConfigStatusAloneNeeded) {
      boolean isConfigured = false;
      JSONObject advConnSettings = this.getServerXMLFile().getAdvancedConnectionSettings();
      if (advConnSettings.optBoolean("SSL_ENABLED") && advConnSettings.optBoolean("IS_CIPHERS_ENABLED")) {
         String ciphers = advConnSettings.optString("CIPHERS_LIST");
         if (!StringUtil.isEmpty(ciphers)) {
            if (ciphers.equals("HIGH:!aNULL:!eNULL:!EXPORT:!DES:!RC4:!MD5:!kRSA:!3DES:!DHE:!AES128:!CBC:!TLSv1.0:!TLSv1.1")) {
               isConfigured = true;
            } else {
               String[] ciphersList = ciphers.split(",");
               String[] secureCipherSuites = ADSSPPersUtil.SECURE_CIPHER_SUITES_LIST.toArray(new String[0]);
               isConfigured = Arrays.stream(ciphersList).allMatch(cipherName -> {
                  return Arrays.stream(secureCipherSuites).anyMatch(cipherName::contains);
               });
            }
         }
      }

      return this.populateCommonSettings(
         settings, isConfigured, false, "adssp.configuration.sc.product_security.https_settings.enable_secure_cipher_suites.description"
      );
   }

   public JSONObject getKeystorePwdEncryptionDetails(Long userId, JSONObject settings, boolean isConfigStatusAloneNeeded) {
      boolean isConfigured = new ADSCentralizedSSLAPI().isKeystoreEncryptionEnabled();
      settings.put("IS_CONFIGURED", isConfigured);
      return this.populateCommonSettings(
         settings,
         isConfigured,
         false,
         "adssp.configuration.sc.product_security.https_settings.configure_keystore_encryption.description",
         settings.optBoolean("IS_CONFIGURED") ? "adssp.login.tfa.configured" : "ads.common.text.configure"
      );
   }

   public JSONObject getLoginEmpSearchDetails(Long userId, JSONObject settings, boolean isConfigStatusAloneNeeded) {
      DirectorySearchHandler dirSearch = DirectorySearchHandler.getInstance();
      boolean isSkipped = false;
      boolean isConfigured = false;
      if (!"1".equals(dirSearch.getReqValues("IS_ENABLED", 1L)) || LicenseUtil.isFreeToolModule()) {
         isSkipped = true;
      } else if (!"1".equals(dirSearch.getReqValues("SHOW_ON_LOGIN_PAGE", 1L))) {
         isConfigured = true;
      }

      return this.populateCommonSettings(
         settings,
         isConfigured,
         isSkipped,
         "adssp.configuration.sc.product_security.other_product_settings.restrict_emp_search_at_login.description",
         null,
         null,
         LicenseUtil.isFreeToolModule(),
         null
      );
   }

   public JSONObject getLDAPSSLDetails(Long userId, JSONObject settings, boolean isConfigStatusAloneNeeded) {
      boolean isConfigured = "true".equals(ADSSPPersUtil.getSyMParameter("LdapSSL"));
      return this.populateCommonSettings(
         settings, isConfigured, false, "adssp.configuration.sc.product_security.other_product_settings.enable_ldap_ssl.description"
      );
   }

   public JSONObject getMobileSSLPinningDetails(Long userId, JSONObject settings, boolean isConfigStatusAloneNeeded) {
      JSONObject mobileAppSettings = MobileUtil.getMobileAppSettings();
      boolean isSkipped = LicenseUtil.isFreeToolModule() || mobileAppSettings.optLong("RESTRICT_MOBILE_ACCESS") > 1L;
      boolean isConfigured = mobileAppSettings.optBoolean("FORCE_SSL_PINNING", false);
      return this.populateCommonSettings(
         settings,
         isConfigured,
         isSkipped,
         "adssp.configuration.sc.product_security.other_product_settings.enable_ssl_pinning.description",
         null,
         null,
         LicenseUtil.isFreeToolModule(),
         null
      );
   }

   public JSONObject getDBBackupPwdDetails(Long userId, JSONObject settings, boolean isConfigStatusAloneNeeded) {
      boolean isSkipped = !DBUtil.isBundledPostgresDB();
      boolean isConfigured = ADSSPBackupPasswordProvider.getPassword() != null;
      return this.populateCommonSettings(
         settings,
         isConfigured,
         isSkipped,
         "adssp.configuration.sc.product_security.other_product_settings.change_db_backup_password.description",
         isConfigured ? "adssp.common.text.changed" : "adssp.common.text.change"
      );
   }

   public JSONObject getContactCollectionDetails(Long userId, JSONObject settings, boolean isConfigStatusAloneNeeded) {
      new SecurityAlertDataHandlerImpl();
      JSONObject mailVerificationStatus = SecurityAlertDataHandlerImpl.getCustomerMailVerificationStatus(isConfigStatusAloneNeeded);
      String actionText = "";
      boolean isConfigured = false;
      if (mailVerificationStatus.optInt("TOTAL_MAIL_COUNT") == 0) {
         actionText = "ads.common.text.configure";
      } else if (mailVerificationStatus.optInt("UNVERIFIED_MAIL_COUNT") > 0) {
         actionText = "adssp.common.text.pending";
      } else {
         isConfigured = true;
         actionText = "adssp.login.tfa.configured";
      }

      return this.populateCommonSettings(
         settings,
         isConfigured,
         false,
         "adssp.configuration.sc.product_security.customer_contact_collection.description",
         actionText,
         "openContactCollectionPopup",
         false,
         ADSSPRoleHandler.isDefaultAdmin() ? null : "ads.restapi.error.user_not_authorized"
      );
   }

   public JSONObject getDefaultAdminPwdDetails(Long userId, JSONObject settings, boolean isConfigStatusAloneNeeded) {
      int paramValue = 0;

      try {
         String valStr = ADSSPPersUtil.getSyMParameter("IS_PASSWORD_CHANGED", false);
         if (!StringUtil.isEmpty(valStr)) {
            paramValue = Integer.parseInt(valStr);
         }
      } catch (Exception var8) {
         paramValue = 0;
      }

      boolean isConfigured = paramValue == 1;
      String popupFunction = ADSSPRoleHandler.isDefaultAdmin(userId) ? "openPasswordChangePopUp" : "showForecAdminChangePasswordAlert";
      String actionText = isConfigured ? "adssp.common.text.changed" : "adssp.common.text.change";
      return this.populateCommonSettings(
         settings,
         isConfigured,
         false,
         "adssp.configuration.sc.product_security.other_product_settings.change_admin_password.description",
         actionText,
         popupFunction
      );
   }

   public JSONObject getRestrictBadCertificateDetails(Long userId, JSONObject settings, boolean isConfigStatusAloneNeeded) {
      boolean isAgentInstalled = LogonAgentInstallationHandler.getComputersCount("INSTALLED") > 0;
      boolean isSkipped = !isAgentInstalled || LicenseUtil.isFreeToolModule();
      boolean isConfigured = false;
      if (isAgentInstalled) {
         isConfigured = AgentSchedulerHandler.getCustomProps().optBoolean("RESTRICT_BAD_CERT", false);
      }

      return this.populateCommonSettings(
         settings,
         isConfigured,
         isSkipped,
         "adssp.configuration.sc.product_security.https_settings.enable_restrict_bad_cert.description",
         null,
         null,
         LicenseUtil.isFreeToolModule(),
         null
      );
   }
}
