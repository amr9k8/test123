package com.manageengine.adssp.client.admin;

import com.adventnet.sym.adsm.security.server.ServerConfig;
import com.manageengine.ads.fw.authentication.smartcard.SmartCardHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.onpremise.logretention.LogRetentionHandler;
import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.ssl.SSLInterface;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.ConnectionHandler;
import com.manageengine.adssp.server.configuration.logonagent.LogonAgentInstallationHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import com.manageengine.adssp.server.configuration.mfa.SmartCardConfigHandler;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.mfa.authenticators.DUOAuthenticator;
import com.manageengine.adssp.server.mfa.authenticators.FIDOAuthenticator;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.idmf.fw.iamapps.server.oauth.handler.IDMOAuthHandler;
import com.manageengine.idmf.fw.iamapps.server.saml.SSOSAMLHandler;
import java.io.File;
import java.net.ServerSocket;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.SSLServerSocketFactory;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class ConnectionServlet {
   private static final Logger LOGGER = Logger.getLogger(ConnectionServlet.class.getName());
   private static volatile ConnectionServlet instance = null;

   public static ConnectionServlet getInstance() {
      if (instance == null) {
         synchronized (ConnectionServlet.class) {
            if (instance == null) {
               instance = new ConnectionServlet();
            }
         }
      }

      return instance;
   }

   private ConnectionServlet() {
   }

   public void getConnectionSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject productSettings = new JSONObject();

      try {
         XMLHandler serverXML = new XMLHandler("server.xml");
         JSONObject connectionDetails = serverXML.getConnectionDetails();
         int httpPort = connectionDetails.getInt("HTTP_PORT");
         productSettings.put("isSSLEnabled", connectionDetails.getBoolean("IS_SSL_ENABLED"));
         productSettings.put("HTTPPort", httpPort);
         productSettings.put("HTTPSPort", connectionDetails.optInt("HTTPS_PORT", httpPort + 363));
         productSettings.put("isKeystoreEncryptionEnabled", ADSObjectBuilder.getInstance().getSSLImpl().isKeystoreEncryptionEnabled());
         productSettings.put("ldapSSL", Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("LdapSSL")));
         String tlsVersions = serverXML.getConnectionSettings("name", "SSL", "sslEnabledProtocols");
         productSettings.put("selectedTLSVersions", tlsVersions != null ? tlsVersions.split(",") : null);
         SSLServerSocketFactory ssf = (SSLServerSocketFactory)SSLServerSocketFactory.getDefault();
         String[] defaultCiphers = ssf.getDefaultCipherSuites();
         productSettings.put("cipherSuites", defaultCiphers);
         String selectedCiphers = serverXML.getConnectionSettings("name", "SSL", "ciphers");
         productSettings.put("selectedCiphers", selectedCiphers != null ? selectedCiphers.split(",") : null);
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting connection details : " + var11.getMessage(), (Throwable)var11);
      }

      CommonUtil.setResponseJSON(response, productSettings.toString());
   }

   public void updateConnectionSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         String protocol = request.getParameter("protocol");
         Boolean isSSLEnabled = protocol.equals("https");
         String httpPort = request.getParameter("httpPort");
         String httpsPort = request.getParameter("httpsPort");
         if (!isSSLEnabled && (SmartCardConfigHandler.isAnySmartCardConfigEnabled() || SmartCardHandler.isAnySmartCardConfigEnabled())) {
            throw new Exception("adssp.sca.configuration.tfa.ssl_alert.connection_settings");
         }

         XMLHandler serverXML = new XMLHandler("server.xml");
         JSONObject connectionDetails = serverXML.getConnectionDetails();
         Boolean isSSLEnabledAlready = connectionDetails.getBoolean("IS_SSL_ENABLED");
         if (isSSLEnabledAlready != isSSLEnabled) {
            serverXML.updateConnectionSettings(isSSLEnabled, httpPort, httpsPort, true);
            XMLHandler webXML = new XMLHandler("webapps" + File.separator + "adssp" + File.separator + "WEB-INF", "web.xml");
            webXML.updateConfidential(isSSLEnabled);
         } else {
            serverXML.updateConnectionSettings(httpPort, httpsPort);
         }

         ADSSPPersUtil.updateSyMParameter("LdapSSL", request.getParameter("ldapSSL"));
         String ciphers = request.getParameter("cipherSuites");
         if (ciphers != null && !ciphers.isEmpty()) {
            serverXML.updateConnectionSettings("name", "ssl", "ciphers", ciphers);
         }

         String tlsVersions = request.getParameter("TLSVersions");
         if (tlsVersions != null && !tlsVersions.isEmpty()) {
            serverXML.updateConnectionSettings("name", "ssl", "sslEnabledProtocols", tlsVersions);
         }

         serverXML.writeToFile();
         if (isSSLEnabled) {
            ConnectionHandler.addDiscardFacades(System.getProperty("server.home") + File.separator + "conf" + File.separator + "server.xml");
         }

         SSLInterface sslImpl = ADSObjectBuilder.getInstance().getSSLImpl();
         String keystoreEncryption = request.getParameter("isKeystoreEncryptionEnabled");
         if (keystoreEncryption != null) {
            Boolean isKeystoreEncryptionEnabled = Boolean.parseBoolean(keystoreEncryption);
            if (isKeystoreEncryptionEnabled) {
               String password = ClientEncryptionHandler.getPlainText(request.getParameter("keystorePassword"));
               sslImpl.initalize(null, password, null, null);
               if (!sslImpl.verifyKeystorePass()) {
                  throw new Exception("adssp.ssltool.keystore_encryption_failure");
               }

               sslImpl.setKeystoreMacro();
               sslImpl.setEncryptedKeystorePass();
               sslImpl.setKeystoreEncryptionStatus(true);
               LOGGER.log(Level.INFO, "Keystore password encryption successfully enabled");
            } else {
               sslImpl.removeKeystoreMacro();
               sslImpl.setKeystoreEncryptionStatus(false);
            }
         } else if (isSSLEnabled) {
            sslImpl.removeKeystoreMacro();
            sslImpl.setKeystoreEncryptionStatus(false);
         }

         ADSSPPersUtil.updateSyMParameter("SSL", isSSLEnabled.toString());
         String oldHTTPPort = connectionDetails.optString("HTTP_PORT");
         String oldHTTPSPort = connectionDetails.optString("HTTPS_PORT");
         Boolean isSslEnabled = connectionDetails.optBoolean("IS_SSL_ENABLED");
         String existingPort = isSslEnabled ? oldHTTPSPort : oldHTTPPort;
         String updatedPort = isSSLEnabled ? httpsPort : httpPort;
         Boolean isPortChanged = !existingPort.equalsIgnoreCase(updatedPort);
         status.put("sSTATUS", "adssp.admin.connection.success.response");
         status.put("showAccessURLLink", isPortChanged);
      } catch (Exception var21) {
         LOGGER.log(Level.SEVERE, "Exception occurred while updating connection settings" + var21.getMessage(), (Throwable)var21);
         status.put("eSTATUS", var21.getMessage());
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void checkPortAvailability(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         int runningPort = request.getLocalPort();
         int port = Integer.parseInt(request.getParameter("port"));
         if (runningPort != port) {
            ServerSocket sock = new ServerSocket(port);
            sock.close();
         }

         status.put("sSTATUS", "adssp.admin.general.connection.port_avail");
      } catch (Exception var7) {
         status.put("eSTATUS", "adssp.admin.general.connection.port_unavail");
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void getGeneralSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject obj = new JSONObject();

      try {
         obj.put("sessionExpiry", Integer.parseInt(ServerConfig.getSessionTime()) * 60);
         obj.put("denyConcurrentLogin", Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("DENY_CONCURRENT_LOGIN")));
         obj.put("debugLevel", ADSSPPersUtil.getCurrentLogLevel());
         obj.put("sessionTracking", Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("ACCESS_LOG_CONF")));
         obj.put("serviceStartup", ConnectionHandler.isStartServerOnBootup());
         obj.put("isRunningAsService", StartupUtil.isRunningAsService(System.getProperty("server.home")));
         obj.put("ENABLE_LOG_RETENTION", Boolean.parseBoolean(CommonUtil.getProductParamValue("ENABLE_LOG_RETENTION")));
         obj.put("LOG_RETENTION_PERIOD", LogRetentionHandler.getLogRetentionPeriod());
         obj.put("launchWebclient", ConnectionHandler.getDefaultClientSettings());
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting general details : " + var5);
      }

      CommonUtil.setResponseJSON(response, new JSONObject().put("generalSettings", obj).toString());
   }

   public void updateGeneralSettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         JSONObject generalSettings = JSONUtil.convertRequestToJSON(request);
         int sessionExpiry = generalSettings.getInt("sessionExpiry");
         request.getSession().setMaxInactiveInterval(sessionExpiry);
         ServerConfig.setSessionTime(sessionExpiry / 60);
         ADSSPPersUtil.updateSyMParameter("SESSION_EXPIRY_TIME", String.valueOf(sessionExpiry / 60));
         String currLogLevel = ADSSPPersUtil.getCurrentLogLevel();
         String newLogLevel = generalSettings.optString("debugLevel", null);
         if (!currLogLevel.equalsIgnoreCase(newLogLevel)) {
            ADSSPPersUtil.changeLogLevel(newLogLevel);
         }

         Boolean startServerCurrVal = ConnectionHandler.isStartServerOnBootup();
         Boolean startServerNewVal = generalSettings.getBoolean("serviceStartup");
         if (startServerCurrVal != startServerNewVal) {
            ConnectionHandler.setServerStartOnBoot(startServerNewVal);
         }

         String accessLogNewConf = generalSettings.optString("sessionTracking", null);
         String accessLogCurrConf = ADSSPPersUtil.getSyMParameter("ACCESS_LOG_CONF");
         if (!accessLogNewConf.equalsIgnoreCase(accessLogCurrConf)) {
            ADSSPPersUtil.updateSyMParameter("ACCESS_LOG_CONF", accessLogNewConf);
            ADSSPPersUtil.changeAccessLogLevel(accessLogNewConf);
         }

         String logRetention = request.getParameter("ENABLE_LOG_RETENTION");
         if (Boolean.parseBoolean(CommonUtil.getProductParamValue("ENABLE_LOG_RETENTION")) != Boolean.parseBoolean(logRetention)) {
            LogRetentionHandler.enableDisableSchedule(Boolean.parseBoolean(logRetention));
         }

         if (Boolean.parseBoolean(logRetention)) {
            int logRetentionPeriod = Integer.parseInt(request.getParameter("LOG_RETENTION_PERIOD"));
            if (LogRetentionHandler.getLogRetentionPeriod() != logRetentionPeriod) {
               int retentionPeriod = logRetentionPeriod * 24;
               LogRetentionHandler.updateLogRetentionPeriod(String.valueOf(retentionPeriod));
            }
         }

         ConnectionHandler.setDefaultClientSettings(generalSettings.getBoolean("launchWebclient"));
         ConnectionHandler.updateConcurrentLogin(generalSettings.getBoolean("denyConcurrentLogin"));
         status.put("sSTATUS", "ads.admin.logonsettings.message.success");
      } catch (Exception var15) {
         status.put("eSTATUS", "adssp.admin.auto_backup_update.save_failure");
         LOGGER.log(Level.SEVERE, "Exception while updating general Settings: " + var15.getMessage(), (Throwable)var15);
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void closeAllSession(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();
      boolean denyConcurrentLogin = Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("DENY_CONCURRENT_LOGIN"));
      if (denyConcurrentLogin) {
         ConnectionHandler.closeAllSession();
         status.put("sSTATUS", "adssp.admin.connection.concurrent_login_reseted");
      } else {
         status.put("eSTATUS", "adssp.admin.connection.deny_concurrent_login_disabled");
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void getProxySettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         JSONObject proxySettings = ConnectionHandler.getProxySettings();
         proxySettings.put("IS_ENABLED", proxySettings.has("SERVER_NAME"));
         if (proxySettings.has("PASSWORD")) {
            proxySettings.remove("PASSWORD");
         }

         CommonUtil.setResponseJSON(response, proxySettings.toString());
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting proxy settings from DB : " + var4.getMessage(), (Throwable)var4);
      }
   }

   public void updateProxySettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         JSONObject proxySettings = new JSONObject(request.getParameter("PROXY_DATA"));
         proxySettings.put("PASSWORD", ClientEncryptionHandler.getPlainText(proxySettings.optString("PASSWORD")));
         ConnectionHandler.updateProxySettings(proxySettings);
         status.put("sSTATUS", "adssp.admin.server_settings.proxy_settings.success");
      } catch (Exception var5) {
         status.put("eSTATUS", "adssp.admin.server_settings.proxy_settings.fail");
         LOGGER.log(Level.SEVERE, "Error occurred while saving proxy settings : " + var5.getMessage(), (Throwable)var5);
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void testProxySettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         JSONObject proxyData = new JSONObject(request.getParameter("PROXY_DATA"));
         proxyData.put("PASSWORD", ClientEncryptionHandler.getPlainText(proxyData.optString("PASSWORD")));
         if (!proxyData.optString("USER_NAME").isEmpty() && proxyData.optString("PASSWORD").isEmpty()) {
            proxyData.put("PASSWORD", ProxyHandler.getProxySettings().optString("PASSWORD"));
         }

         ConnectionHandler.updateProxySettings(proxyData);
         status.put("sSTATUS", "adssp.admin.connection.proxy.test_success");
      } catch (Exception var5) {
         status.put("eSTATUS", "adssp.admin.connection.proxy.test_failed");
         LOGGER.log(Level.SEVERE, "Exception in testProxySettings", (Throwable)var5);
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void resetProxySettings(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();

      try {
         ProxyHandler.setProxySettings(status, new boolean[0]);
         status.put("sSTATUS", "adssp.admin.connection.proxy.reset_success");
      } catch (Exception var5) {
         status.put("eSTATUS", "adssp.admin.connection.proxy.reset_failed");
         LOGGER.log(Level.SEVERE, "Exception in resetProxySettings", (Throwable)var5);
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void getAccessURLProperties(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject props = AccessURLHandler.getAccessURLProperties();
      props.put("ACCESS_URL", AccessURLHandler.computeAccessURL(props));
      String context = props.optString("CONTEXT");
      if (context.isEmpty()) {
         context = com.adventnet.sym.adsm.common.server.util.CommonUtil.getContextPathFromServerXml();
      }

      JSONObject alertForGINAStatus = new JSONObject();
      this.preValidateAccessUrl(alertForGINAStatus);
      context = context != null ? context.trim() : "";
      props.put("CONTEXT", context);
      props.put("SHOW_HTTPS_ALERT_FOR_GINA", alertForGINAStatus.optBoolean("STATUS") ? LogonAgentInstallationHandler.getComputersCount("INSTALLED") > 0 : false);
      props.put("IS_FIDO_AUTH_ENABLED", FIDOAuthenticator.isAnyFIDOConfigEnabled());
      props.put("FIDO_RP_ID", DBUtil.getColumnValue("SSPFIDOConfiguration", "RELYING_PARTY_IDENTIFIER", null, new SSPPersistenceBean[0]));
      CommonUtil.setResponseJSON(response, props.toString());
   }

   public void updateAccessURLProperties(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject status = new JSONObject();
      JSONObject jumpToSettings = new JSONObject();

      try {
         if (request.getParameter("JUMPTO_SETTINGS") != null) {
            jumpToSettings = new JSONObject(request.getParameter("JUMPTO_SETTINGS"));
         }

         String protocol = request.getParameter("JUMPTO_SETTINGS") != null ? jumpToSettings.optString("PROTOCOL") : request.getParameter("PROTOCOL");
         JSONObject result = new JSONObject();
         if ("http".equalsIgnoreCase(protocol)) {
            this.preValidateAccessUrl(result);
         }

         if (!result.optBoolean("STATUS", true)) {
            status.put("eSTATUS", result.optString("MESSAGE", null));
         } else {
            JSONObject obj = new JSONObject();
            String serverName;
            if (request.getParameter("JUMPTO_SETTINGS") != null) {
               obj.put("PROTOCOL", protocol);
               obj.put("PORT", jumpToSettings.get("SERVER_PORT"));
               serverName = jumpToSettings.optString("SERVER_NAME", null);
            } else {
               obj.put("PROTOCOL", protocol);
               obj.put("PORT", request.getParameter("PORT"));
               serverName = request.getParameter("SERVER_NAME").trim();
            }

            if (MFAConfigurationHandler.isAuthenticatorAssociatedToAnyModule(MFAConfigurationHandler.DUO_VERIFICATION_ID)
               && MFAConfigurationHandler.isDuoV4ConfiguredInAnyPolicies()
               && !DUOAuthenticator.isValidAccessURLHostnameForDuoV4(serverName)) {
               throw new Exception("adssp.login.tfa.duoweb_websdk_v4_invalid_access_url_hostname");
            }

            String context = request.getParameter("CONTEXT") != null ? request.getParameter("CONTEXT") : "";
            if (context.isEmpty()) {
               int index = serverName.indexOf("/");
               if (index >= 0) {
                  context = serverName.substring(index);
                  serverName = serverName.substring(0, index);
               }
            }

            obj.put("CONTEXT", context);
            obj.put("SERVER_NAME", serverName);
            if (FIDOAuthenticator.isAnyFIDOConfigEnabled()) {
               if (protocol.equalsIgnoreCase("http")) {
                  status.put("eSTATUS", "adssp.configuration.mfa.fido.cannot_disable_ssl");
                  CommonUtil.setResponseJSON(response, status.toString());
                  return;
               }

               if (!com.manageengine.adssp.server.util.CommonUtil.isValidDomainName(serverName)) {
                  status.put("eSTATUS", "adssp_admin_general_server_settgs_invalid_domain");
                  CommonUtil.setResponseJSON(response, status.toString());
                  return;
               }
            }

            AccessURLHandler.updateAccessURLInDB(obj);
            status.put("sSTATUS", "adssp.admin.connection.access_url_success");
         }
      } catch (Exception var11) {
         status.put("eSTATUS", var11.getMessage());
      }

      CommonUtil.setResponseJSON(response, status.toString());
   }

   public void preValidateAccessUrl(JSONObject result) {
      Boolean status = true;
      String message = "";

      try {
         String sso = ADSSPPersUtil.getSyMParameter("SingleSignOn");
         String ssoAuthType = ADSSPPersUtil.getSyMParameter("SSOAuthType");
         if (MFAConfigurationHandler.isEndpointMFAEnabled()) {
            status = false;
            message = "adssp.configuration.mfa.win_tfa.ssl_alert.connection_settings";
         } else if (SSOSAMLHandler.isSSOConfiguredForApp(null, true) || IDMOAuthHandler.isOAuthSSOConfiguredForApp(null, true)) {
            status = false;
            message = "adssp.configuration.application.sso.connection_settings";
         } else if (MFAConfigurationHandler.isAuthenticatorAssociatedToAnyModule(MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID)) {
            status = false;
            message = "adssp.configuration.mfa.saml_mfa.ssl_alert.connection_settings";
         } else if (MFAConfigurationHandler.isAuthenticatorAssociatedToAnyModule(MFAConfigurationHandler.DUO_VERIFICATION_ID)
            && MFAConfigurationHandler.isDuoV4ConfiguredInAnyPolicies()) {
            status = false;
            message = "adssp.configuration.mfa.duo_mfa.ssl_alert.connection_settings";
         } else if ("true".equalsIgnoreCase(sso) && "SAML".equalsIgnoreCase(ssoAuthType)) {
            status = false;
            message = "adssp.admin.logon_saml.ssl_alert.connection_settings";
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception in preValidateAccessUrl", (Throwable)var6);
      }

      result.put("STATUS", status);
      result.put("MESSAGE", message);
   }
}
