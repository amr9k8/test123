package com.manageengine.ads.fw.onpremise.securityhardening;

import com.manageengine.ads.fw.authentication.AuthConfigHandler;
import com.manageengine.ads.fw.authentication.twofactor.ADSTwoFactorHandler;
import com.manageengine.ads.fw.captcha.CaptchaUtil;
import com.manageengine.ads.fw.common.domain.ADSDomainHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.onpremise.filetamperdetection.FileTamperDetectionUtil;
import com.manageengine.ads.fw.onpremise.resetpassword.ForcePasswordResetHandler;
import com.manageengine.ads.fw.reverseproxy.ReverseProxyHandler;
import com.manageengine.ads.fw.roboupdate.RoboUpdateHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import java.lang.reflect.Method;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

public class SecurityHardeningImpl implements SecurityHardeningInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile SecurityHardeningImpl instance = null;
   private JSONObject securityHardeningMapping = new JSONObject(
      new JSONTokener(
         "{\"SECURED_COMMUNICATION_PROTOCOL\":\"getSecuredProtocolDetails\",\"DEFAULT_PASSWORD\":\"getDefaultPasswordDetails\",\"REVERSE_PROXY\":\"getReverseProxyDetails\",\"AUTO_UPDATE\":\"getAutoUpdateDetails\",\"TWO_FACTOR_AUTHENTICATION\":\"getTFADetails\",\"OLD_TLS_VERSIONS\":\"getOldTLSVersionDetails\",\"LDAP_SSL\":\"getLDAPSSLDetails\",\"CAPTCHA\":\"getLoginCaptchaDetails\",\"BLOCK_USER\":\"getBlockUserDetails\",\"PRODUCT_FILE_TAMPER_DETECTION\":\"getFileTamperDetectionDetails\",\"SECURITY_ADVISORY_SUBSCRIPTION\":\"getSecurityAdvisoryDetails\"}"
      )
   );

   private static SecurityHardeningImpl getInstance() {
      if (instance == null) {
         synchronized (SecurityHardeningImpl.class) {
            if (instance == null) {
               instance = new SecurityHardeningImpl();
            }
         }
      }

      return instance;
   }

   @Override
   public JSONObject getSettings(JSONObject params) {
      JSONObject securitySettings = new JSONObject();

      try {
         SecurityHardeningImpl securityHardeningImpl = getInstance();
         String settingName = params.optString("SETTING_NAME");
         Method methodName = SecurityHardeningImpl.class.getMethod(this.securityHardeningMapping.optString(settingName), JSONObject.class);
         securitySettings = (JSONObject)methodName.invoke(securityHardeningImpl, params);
      } catch (Exception var6) {
         logger.log(Level.INFO, " ", (Throwable)var6);
      }

      return securitySettings;
   }

   public JSONObject getSecuredProtocolDetails(JSONObject params) {
      boolean isConfigured = false;

      try {
         JSONObject serverDetails = CommonUtil.getServerDetails();
         String protocol = serverDetails.optString("PROTOCOL").equals("HTTP") ? "http" : "https";
         if (protocol.equals("https")) {
            isConfigured = true;
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      params.put("IS_CONFIGURED", isConfigured);
      return params;
   }

   public JSONObject getDefaultPasswordDetails(JSONObject params) {
      boolean isConfigured = false;

      try {
         isConfigured = ForcePasswordResetHandler.isDefaultAdminPasswordChanged();
         if (!isConfigured) {
            boolean isDefaultAdmin = UserHandler.isDefaultAdmin();
            if (!isDefaultAdmin) {
               params.put("IS_DISABLED", true);
               params.put("DISABLED_TOOLTIP", "ads.admin.product_settings.securityhardening.disabled_tooltip.default_admin_pwd_change");
            }
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      params.put("IS_CONFIGURED", isConfigured);
      return params;
   }

   public JSONObject getReverseProxyDetails(JSONObject params) {
      boolean isConfigured = false;

      try {
         String productId = String.valueOf(CommonUtil.getProductId());
         isConfigured = ReverseProxyHandler.isReverseProxyConfigured(productId);
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      params.put("IS_CONFIGURED", isConfigured);
      return params;
   }

   public JSONObject getAutoUpdateDetails(JSONObject params) {
      boolean isConfigured = false;

      try {
         if (HAHandler.isHAEnabled()) {
            params.put("IS_SKIPPED", true);
            return params;
         }

         JSONObject autoUpdateSettings = RoboUpdateHandler.getSchedulerSettings();
         isConfigured = autoUpdateSettings.optBoolean("ENABLE_UPDATE", false);
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      params.put("IS_CONFIGURED", isConfigured);
      return params;
   }

   public JSONObject getTFADetails(JSONObject params) {
      boolean isConfigured = false;

      try {
         isConfigured = ADSTwoFactorHandler.isTwoFactorAuthEnabled();
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      params.put("IS_CONFIGURED", isConfigured);
      return params;
   }

   public JSONObject getOldTLSVersionDetails(JSONObject params) {
      boolean isConfigured = false;

      try {
         JSONObject advSettings = new XMLHandler("server.xml").getAdvancedConnectionSettings();
         boolean sslEnabled = advSettings.optBoolean("SSL_ENABLED", false);
         if (sslEnabled) {
            String sslEnabledProtocols = advSettings.optString("SSL_ENABLED_PROTOCOLS_LIST");
            String[] sslEnabledProtocolsArray = sslEnabledProtocols.split(",");
            boolean hasOldTLS = false;

            for (int i = 0; i < sslEnabledProtocolsArray.length; i++) {
               if (sslEnabledProtocolsArray[i].equalsIgnoreCase("TLSv1")
                  || sslEnabledProtocolsArray[i].equalsIgnoreCase("TLSv1.0")
                  || sslEnabledProtocolsArray[i].equalsIgnoreCase("TLSv1.1")) {
                  hasOldTLS = true;
                  break;
               }
            }

            if (!hasOldTLS) {
               isConfigured = true;
            }
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, " ", (Throwable)var9);
      }

      params.put("IS_CONFIGURED", isConfigured);
      return params;
   }

   public JSONObject getLDAPSSLDetails(JSONObject params) {
      boolean isConfigured = false;

      try {
         JSONArray domainDetails = ADSDomainHandler.getDomainDetails();
         if (domainDetails.length() == 0) {
            params.put("IS_SKIPPED", true);
            return params;
         }

         boolean isLDAPSSLEnabled = true;

         for (int i = 0; i < domainDetails.length(); i++) {
            JSONObject domainDetail = domainDetails.getJSONObject(i);
            if (!domainDetail.optBoolean("IS_LDAP_SSL_ENABLED")) {
               isLDAPSSLEnabled = false;
               break;
            }
         }

         if (isLDAPSSLEnabled) {
            isConfigured = true;
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, " ", (Throwable)var7);
      }

      params.put("IS_CONFIGURED", isConfigured);
      return params;
   }

   public JSONObject getLoginCaptchaDetails(JSONObject params) {
      boolean isConfigured = false;

      try {
         String showCaptcha = CaptchaUtil.getCaptchaParam("SHOW_LOGIN_CAPTCHA");
         isConfigured = showCaptcha != null && showCaptcha.equals("true");
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      params.put("IS_CONFIGURED", isConfigured);
      return params;
   }

   public JSONObject getBlockUserDetails(JSONObject params) {
      boolean isConfigured = false;

      try {
         JSONObject blockUserSettings = AuthConfigHandler.getBlockUserSettings();
         isConfigured = blockUserSettings.optBoolean("IS_ENABLED", false);
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      params.put("IS_CONFIGURED", isConfigured);
      return params;
   }

   public JSONObject getFileTamperDetectionDetails(JSONObject params) {
      boolean isConfigured = false;

      try {
         isConfigured = FileTamperDetectionUtil.scheduleStatus();
      } catch (Exception var4) {
         logger.log(Level.INFO, " ", (Throwable)var4);
      }

      params.put("IS_CONFIGURED", isConfigured);
      return params;
   }

   public JSONObject getSecurityAdvisoryDetails(JSONObject params) {
      boolean isConfigured = false;

      try {
         JSONObject popupParams = SecurityAdvisoryHandler.getSecurityAdvisoryDetails();
         boolean isPending = popupParams.optBoolean("IS_PENDING", false);
         params.put("IS_PENDING", isPending);
         if (!isPending && popupParams.has("MAIL_STATUS")) {
            isConfigured = true;
         }

         params.put("POPUP_PARAMS", popupParams);
         params.put("ALLOW_RECONFIGURE", true);
      } catch (Exception var5) {
         logger.log(Level.INFO, " ", (Throwable)var5);
      }

      params.put("IS_CONFIGURED", isConfigured);
      return params;
   }
}
