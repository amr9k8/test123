package com.manageengine.adssp.client.api;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.api.RelationalAPI;
import com.manageengine.ads.fw.db.backup.AutoBackupHandler;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetHandler;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ProductDataProvider;
import com.manageengine.adssp.server.api.ADSUserAdapterImpl;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSProductDataProvider extends ProductDataProvider {
   private static Logger logger = Logger.getLogger(ADSProductDataProvider.class.getName());
   private static final String OAUTH_REFEREE_URL_PATH = "/webclient/index.html?#/admin/mail-sms-settings?tab=mailSettings";

   public JSONObject getSAMLCertConfigDetails() {
      JSONObject certDetails = new JSONObject();

      try {
         certDetails.put("CN", "ADSelfServicePlus");
         certDetails.put("ORGANIZATIONALUNIT", "SSO");
         certDetails.put("ORGANIZATION", "ZohoCorp");
         certDetails.put("CITY", "Chennai");
         certDetails.put("STATE", "TN");
         certDetails.put("COUNTRYCODE", "IN");
         certDetails.put("VALIDITY", 1);
      } catch (Exception var3) {
         logger.log(Level.INFO, "error in getting SAML certDetails " + var3.getMessage());
      }

      return certDetails;
   }

   public Locale getAdminLocale() {
      Locale locale = new Locale("en", "US");

      try {
         ResourceBundleMgr i18nBundle = ResourceBundleMgr.getInstance();
         locale = i18nBundle.getLocale(i18nBundle.getUserLocaleId(1L));
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return locale;
   }

   public boolean isProductAdmin() {
      Long loginId = AuthUtil.getUserCredential().getLoginId();
      return ADSSPRoleHandler.isADSSPUser(loginId) && ADSSPRoleHandler.isAdminUser(loginId);
   }

   public JSONObject isDBSupported() {
      RelationalAPI relationalAPI = RelationalAPI.getInstance();
      String bundledDBName = AutoBackupHandler.getDBName();
      DBAdapter adapter = relationalAPI.getDBAdapter();
      JSONObject result = new JSONObject();
      if (adapter != null && !adapter.isBundledDB()) {
         try {
            if (HAHandler.isHAEnabled() && !HAHandler.isMasterServer()) {
               result.put("ERROR_KEY", "adssp.admin.autobackup.ha.slave_server_db_backup_not_supported");
            } else {
               result.put("ERROR_KEY", "adssp.admin.customization.dbbackup_scheduler.supports_only_inbuilt_db");
            }

            result.put("DB_SUPPORTED", false);
         } catch (JSONException var6) {
            logger.log(Level.SEVERE, "Exception while inserting into json object", (Throwable)var6);
         }

         return result;
      } else if (bundledDBName.equalsIgnoreCase("mysql")) {
         result.put("DB_SUPPORTED", true);
         return result;
      } else {
         return super.isDBSupported();
      }
   }

   public JSONArray getAllDefaultAccounts() {
      JSONArray defaultAccounts = new JSONArray();
      JSONObject admin = new JSONObject();
      admin.put("USER_NAME", "admin");
      admin.put("SERVICE_NAME", "System");
      admin.put("DOMAIN_NAME", CommonUtil.getApplicationDomainName());
      admin.put("DEFAULT_PASSWORD", "admin");
      admin.put("IS_DEFAULT_ADMIN", true);
      admin.put("FORCE_LOGIN_CHANGE_PASSWORD_ENABLED", true);
      defaultAccounts.put(admin);
      return defaultAccounts;
   }

   public boolean isAccessRestricted(String loginName, String domainName) {
      Long loginId = ADSSPUserHandler.getLoginId(loginName, domainName);
      if ((
            !ForcePasswordResetHandler.isDefaultAdmin(loginName, domainName) && ADSSPRoleHandler.isTechnician(loginName, domainName)
               || ADSSPRoleHandler.isDomainUserTechnician(loginId, domainName)
         )
         && com.manageengine.adssp.server.util.CommonUtil.isRegisteredUser()) {
         JSONObject forcePswdResetParams = ForcePasswordResetUtil.getResetPasswordParams(CommonUtil.getProductId())
            .getJSONObject(String.valueOf(CommonUtil.getProductId()));
         String accessToProductDisabled = forcePswdResetParams.optString("ACCESS_TO_PRODUCT_DISABLED", null);
         if (accessToProductDisabled != null && accessToProductDisabled.equalsIgnoreCase("true")) {
            return true;
         }
      }

      return false;
   }

   public String getOAuthRefereURLPath() {
      return "/webclient/index.html?#/admin/mail-sms-settings?tab=mailSettings";
   }

   public String getFormattedDateTime(Long time) throws Exception {
      Long loginId = TechnicianUtil.getDefaultAdminLoginId();
      if (AuthUtil.getUserCredential() != null) {
         loginId = AuthUtil.getUserCredential().getLoginId();
      }

      ADSUserAdapterImpl adsUserAdapter = new ADSUserAdapterImpl();
      return TimeZoneUtil.getTimeInCustomFormat(time, loginId, adsUserAdapter.getLocale(loginId));
   }

   public String maskInstallationDir(String path) {
      return FileUtil.maskInstallationDirectory(path);
   }

   public String unmaskInstallationDir(String path) {
      return FileUtil.unmaskInstallationDir(path);
   }

   public String getDowntimeAdminContact() {
      return ADSSPPersUtil.getSyMParameter("ADMIN_MOBILE_NO");
   }
}
