package com.manageengine.ads.fw.productsettings;

import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.reverseproxy.ReverseProxyHandler;
import com.manageengine.ads.fw.security.SecurityManager;
import com.manageengine.ads.fw.ssl.SSLImpl;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import com.manageengine.ads.fw.util.module.ModuleChangeListener;
import com.manageengine.ads.startup.util.ServerHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class ConnectionAPI {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static volatile ConnectionAPI instance = null;

   private ConnectionAPI() {
   }

   public static ConnectionAPI getInstance() {
      if (instance == null) {
         synchronized (ConnectionAPI.class) {
            if (instance == null) {
               instance = new ConnectionAPI();
            }
         }
      }

      return instance;
   }

   public String getSettings(HttpServletRequest request, HttpServletResponse response) {
      JSONObject connectionSettings = null;

      try {
         connectionSettings = new XMLHandler("server.xml").getConnectionSettings();
         connectionSettings.put("KEYSTORE_ENCRYPTION", new SSLImpl().isKeystoreEncryptionEnabled());
         if (request.getParameter("INCLUDE_SESSION_EXPIRY") != null) {
            connectionSettings.put("SESSION_EXPIRY_TIME", new XMLHandler("web.xml").getSessionSettings());
         }

         JSONArray domainList = ADSDomainHandler.getAllDomainDetails();
         JSONArray ldapDomains = new JSONArray();

         for (int i = 0; i < domainList.length(); i++) {
            JSONObject domain = new JSONObject();
            domain.put("DISPLAY_NAME", domainList.getJSONObject(i).optString("DOMAIN_DNS_NAME", null));
            domain.put("ID", domainList.getJSONObject(i).optString("DOMAIN_DNS_NAME", null));
            domain.put("IS_ENABLED", domainList.getJSONObject(i).getBoolean("IS_LDAP_SSL_ENABLED"));
            ldapDomains.put(domain);
         }

         connectionSettings.put("DOMAIN_LIST", ldapDomains);
         connectionSettings.put("IS_HA_ENABLED", HAHandler.isHAEnabled());
         connectionSettings.put(
            "SHOW_REVERSE_PROXY_WARNING", ReverseProxyHandler.isReverseProxyConfigured() && CommonUtil.getServerDetails().optString("PROTOCOL").equals("HTTP")
         );
         connectionSettings.put("IS_PARENT_PRODUCT", CommonUtil.isParentProduct());
         if (request.getParameter("INCLUDE_ADVANCED_SETTINGS") != null) {
            HttpSession session = request.getSession();
            connectionSettings.put("ADVANCED_SETTINGS", ConnectionHandler.getSettings(session));
         }

         if (request.getParameter("INCLUDE_URI_PROPERTIES") != null) {
            connectionSettings.put("URI_PROPERTIES", ConnectionHandler.getURIProperties(request.getParameter("INCLUDE_IP_ADDRESSES") != null));
         }

         CommonUtil.setResponseText(response, connectionSettings.toString());
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return null;
   }

   public String updateSettings(HttpServletRequest request, HttpServletResponse response) {
      JSONObject result = new JSONObject();

      try {
         String ssl = request.getParameter("SSL");
         if (!ssl.equalsIgnoreCase("TRUE") && CommonUtil.isFIPSModeEnabled()) {
            result.put("eSTATUS", "ads.admin.product_settings.connection.fips.restrict_http");
            CommonUtil.setResponseText(response, result.toString());
            return null;
         }

         String portStatus = ConnectionHandler.validatePortAndProtocol(request);
         if (portStatus != null) {
            result.put("eSTATUS", portStatus);
            CommonUtil.setResponseText(response, result.toString());
            return null;
         }

         new XMLHandler("server.xml").updateConnectionSettings(request);
         new XMLHandler("web.xml").updateConfidential(request);
         CommonUtil.setProductParamValue(String.valueOf(CommonUtil.getProductId()), "NOTIFY_CONNECTION_CHANGE", "true");
         ServerHandler.resetRootElement();
         String isKeystoreEncryptionEnabled = request.getParameter("IS_KEYSTORE_ENCRYPT_ENABLED");
         String keystorePassword = request.getParameter("KEYSTORE_PASS");
         if (request.getParameter("DOMAIN_LIST") != null) {
            JSONArray domains = new JSONArray(request.getParameter("DOMAIN_LIST"));
            ADSDomainHandler.updateLDAPSSL(domains);
         }

         SSLImpl sslImpl = new SSLImpl();
         if (isKeystoreEncryptionEnabled.equalsIgnoreCase("false") && sslImpl.isKeystoreEncryptionEnabled()) {
            if (ssl.equalsIgnoreCase("TRUE") && sslImpl.removeKeystoreMacro()) {
               logger.log(Level.INFO, "Keystore password encryption successfully disabled");
            }

            sslImpl.setKeystoreEncryptionStatus(false);
         }

         if (keystorePassword != null) {
            sslImpl.initalize(null, keystorePassword, null, null);
            if (sslImpl.verifyKeystorePass()) {
               sslImpl.setKeystoreMacro();
               sslImpl.setEncryptedKeystorePass();
               sslImpl.setKeystoreEncryptionStatus(true);
               logger.log(Level.INFO, "Keystore password encryption successfully enabled");
            } else {
               result.put("eSTATUS", "ads.admin.product_settings.connection.incorrect_keystore_password");
               logger.log(Level.INFO, "Error occurred while encrypting Keystore password");
               CommonUtil.setResponseText(response, result.toString());
            }
         }

         String sessionTimeout = request.getParameter("SESSION_EXPIRY_TIME");
         String oldSessionTimeout = new XMLHandler("web.xml").getSessionSettings();
         if (sessionTimeout != null && oldSessionTimeout != sessionTimeout) {
            new XMLHandler("web.xml").updateSessionSettings(sessionTimeout);
         }

         if (request.getParameter("ADVANCED_SETTINGS") != null && ssl.equalsIgnoreCase("TRUE")) {
            String advancedSettingsParams = request.getParameter("ADVANCED_SETTINGS");
            advancedSettingsParams = advancedSettingsParams.replaceAll("&quot;", "\"");
            JSONObject advancedSettings = new JSONObject(advancedSettingsParams);
            if (CommonUtil.isFIPSModeEnabled() && !ConnectionHandler.validateProtocolsAndCiphers(advancedSettings)) {
               result.put("eSTATUS", "ads.admin.advanced_product_settings.update_cipher_protocols_not_fips_compliant");
               logger.log(Level.INFO, "Error occurred while updating cipher and protocols");
               CommonUtil.setResponseText(response, result.toString());
               return null;
            }

            if (advancedSettings != null) {
               boolean updated = false;
               updated = new XMLHandler("server.xml").updateAdvancedConnectionSettings(advancedSettings);
               if (!updated) {
                  result.put("eSTATUS", "ads.admin.advanced_product_settings.update_cipher_failed");
                  logger.log(Level.INFO, "Error occurred while updating cipher");
                  CommonUtil.setResponseText(response, result.toString());
                  return null;
               }

               if ((Boolean)advancedSettings.get("IS_RESPONSE_HEADERS_ENABLED")) {
                  boolean updatedResponseHeaders = false;
                  JSONArray responseHeaders = new JSONArray(advancedSettings.get("responseHeaders").toString());
                  updatedResponseHeaders = SecurityManager.updateResponseHeaders(responseHeaders, (String)advancedSettings.get("ALLOWED_URLS"));
                  if (!updatedResponseHeaders) {
                     result.put("eSTATUS", "ads.admin.advanced_product_settings.update_response_headers_failed");
                     logger.log(Level.INFO, "Error occurred while updating response headers");
                     CommonUtil.setResponseText(response, result.toString());
                     return null;
                  }
               }
            }
         }

         String uriProperties = request.getParameter("URI_PROPERTIES");
         if (uriProperties != null) {
            JSONObject uriSettings = new JSONObject(uriProperties);
            String errorStatus = ConnectionHandler.updateURIProperties(uriSettings);
            if (errorStatus != null) {
               result.put("eSTATUS", errorStatus);
               CommonUtil.setResponseText(response, result.toString());
               return null;
            }
         } else {
            CommonUtil.deleteProductAccessURL();
         }

         result.put("sSTATUS", "ads.admin.product_settings.successful_updated");
         CommonUtil.setResponseText(response, result.toString());
         ModuleChangeListener listener = ADSObjectBuilder.getInstance().getModuleChangeListenerImpl();
         listener.postUpdate("CONNECTION_SETTINGS_CONFIG", null);
      } catch (Exception var16) {
         logger.log(Level.INFO, "", (Throwable)var16);
      }

      return null;
   }

   public String getServerIPAddresses(HttpServletRequest request, HttpServletResponse response) {
      JSONObject serverIPAddresses = new JSONObject().put("SERVER_IPADDRESSES", ConnectionHandler.getIPAddresses());
      CommonUtil.setResponseText(response, serverIPAddresses.toString());
      return null;
   }

   public String verifyAccessURL(HttpServletRequest request, HttpServletResponse response) {
      JSONObject result = new JSONObject();

      try {
         String host = request.getParameter("URL_HOST");
         String portStatus = ConnectionHandler.validatePortAndProtocol(request);
         if (portStatus != null) {
            result.put("eSTATUS", portStatus);
         } else if (!ConnectionHandler.isLocalHost(host)) {
            result.put("eSTATUS", "ads.admin.product_settings.connection.uri_settings.access_url_unknown_device");
         } else {
            result.put("sSTATUS", "ads.admin.product_settings.successful_updated");
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }

      CommonUtil.setResponseText(response, result.toString());
      return null;
   }
}
