package com.manageengine.adssp.server.admin;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.start.util.SDInstallUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import com.manageengine.adssp.server.mfa.authenticators.FIDOAuthenticator;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.ImageUtil;
import java.io.File;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.management.Attribute;
import javax.management.MBeanServer;
import javax.management.MBeanServerFactory;
import javax.management.ObjectName;
import org.json.JSONObject;

public class AccessURLHandler {
   public static final String LOGON_SCRIPT = "ADSelfService_Enroll.hta";
   public static final String SERVER_NAME = "SERVER_NAME";
   public static final String HOST = "HOST";
   public static final String PORT = "PORT";
   public static final String PORT_NO = "PORT_NO";
   public static final String PROTOCOL = "PROTOCOL";
   public static final String CONTEXT = "CONTEXT";
   public static final String GINA_INSTALL_SCHEDULE = "adssp.configuration.admin_tools.gina_install_scheduler_title";
   public static final String GINA_CUSTOM_SCHEDULE = "adssp.configuration.admin_tools.gina_custom_scheduler_title";
   public static final String ENROLL_REMIND_SCHEDULE = "adssp.config.management.agent_scheduler.enroll_remind_scheduler";
   private static final Logger LOGGER = Logger.getLogger(AccessURLHandler.class.getName());

   public static JSONObject getAccessURLProperties() throws Exception {
      String tableName = "ADSProductAccessURL";
      Criteria c = new Criteria(Column.getColumn(tableName, "PRODUCT_ID"), CommonUtil.getProductId(), 0);
      DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(tableName, c);
      JSONObject props = JSONUtil.getTableFirstRowAsJSON(dataObject, tableName);
      if (props != null && props.length() != 0) {
         props.put("PORT_NO", props.getInt("PORT"));
      } else {
         props = getAccessURLFromServerXML();
         updateAccessURLInDB(props);
      }

      if (props.has("CONTEXT")) {
         String contextPath = props.optString("CONTEXT");
         props.put("CONTEXT", contextPath.isEmpty() ? contextPath : (contextPath.startsWith("/") ? contextPath.replaceFirst("//", "/") : contextPath));
      }

      return props;
   }

   private static JSONObject getAccessURLFromServerXML() throws Exception {
      JSONObject props = new JSONObject();
      XMLHandler serverXML = new XMLHandler("server.xml");
      JSONObject connectionDetails = serverXML.getConnectionDetails();
      Boolean isSSLEnabled = connectionDetails.getBoolean("IS_SSL_ENABLED");
      props.put("PORT_NO", isSSLEnabled ? connectionDetails.getInt("HTTPS_PORT") : connectionDetails.getInt("HTTP_PORT"));
      props.put("PORT", isSSLEnabled ? connectionDetails.getInt("HTTPS_PORT") : connectionDetails.getInt("HTTP_PORT"));
      props.put("PROTOCOL", isSSLEnabled ? "https" : "http");
      String contextPath = serverXML.getContextPath();
      if (contextPath == null) {
         contextPath = "";
      }

      props.put("CONTEXT", contextPath.isEmpty() ? contextPath : (contextPath.startsWith("/") ? contextPath.replaceFirst("//", "/") : "/" + contextPath));
      String webServerPortFile = System.getProperty("server.home") + "\\conf\\server.xml";
      String adsspServer = getADSSPServerName(webServerPortFile);
      adsspServer = getADSSPServerName(adsspServer);
      props.put("SERVER_NAME", adsspServer);
      props.put("HOST", adsspServer);
      return props;
   }

   public static void updateAccessURLInDB(JSONObject productDetails) {
      try {
         String tableName = "ADSProductAccessURL";
         Row row = new Row(tableName);
         Long productId = CommonUtil.getProductId();
         Criteria crit = new Criteria(Column.getColumn(tableName, "PRODUCT_ID"), productId, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(tableName, crit);
         if (!dataObject.isEmpty()) {
            row = dataObject.getFirstRow(tableName);
         }

         if (FIDOAuthenticator.isAnyFIDOConfigEnabled()) {
            String currentServerName = productDetails.optString("SERVER_NAME");
            String oldServerName = (String)row.get("SERVER_NAME");
            boolean isInvalidFIDOConf = oldServerName == null || FIDOAuthenticator.checkForInvalidAccessURLConf(oldServerName, currentServerName);
            if (isInvalidFIDOConf) {
               FIDOAuthenticator.updateRPId(currentServerName);
               FIDOAuthenticator.deleteAllCredentials();
            }
         }

         row.set("PRODUCT_ID", productId);
         row.set("SERVER_NAME", productDetails.optString("SERVER_NAME", null));
         row.set("PORT", productDetails.optString("PORT", null));
         row.set("CONTEXT", productDetails.optString("CONTEXT", ""));
         row.set("PROTOCOL", productDetails.optString("PROTOCOL", null));
         if (!dataObject.isEmpty()) {
            dataObject.updateRow(row);
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         } else {
            dataObject.addRow(row);
            CommonUtil.getPersistence(new boolean[0]).add(dataObject);
         }

         productDetails.put("PORT_NO", productDetails.optString("PORT", null));
         generateQrForSettingsConfiguration(productDetails);
      } catch (Exception var9) {
         LOGGER.log(Level.INFO, "Unable to save access URL in DB : " + var9.getMessage(), (Throwable)var9);
      }
   }

   public static void updateConnector(String protocol, String host, int port) {
      try {
         ArrayList<MBeanServer> servers = MBeanServerFactory.findMBeanServer(null);
         MBeanServer server = servers.get(0);

         for (ObjectName objName : server.queryNames(new ObjectName("Catalina:type=Connector,*"), null)) {
            server.setAttribute(objName, new Attribute("proxyName", host));
            server.setAttribute(objName, new Attribute("proxyPort", port));
            server.setAttribute(objName, new Attribute("scheme", protocol));
         }
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "Cannot update connector via jmx.Please update manually if needed: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static Properties populateServerDetails() {
      Properties prop = new Properties();

      try {
         String productInstallPath = System.getProperty("server.home");
         String webServerPortFile = productInstallPath + "\\conf\\server.xml";
         int portNo = SDInstallUtil.getSSLPort();
         String protocol = "https";
         if (portNo == -1) {
            portNo = SDInstallUtil.getWebServerPort(webServerPortFile);
            protocol = "http";
         }

         String adsspServer = getADSSPServerName(webServerPortFile);
         prop.put("HOST", adsspServer);
         prop.put("PORT", portNo);
         prop.put("PROTOCOL", protocol);
         prop.put("CONTEXT", "");
         ConnectionHandler.addProductDetails(CommonUtil.getProductName(), prop);
      } catch (Exception var6) {
         LOGGER.log(Level.INFO, "Exception occurs in populateServerDetails method: " + var6.getMessage(), (Throwable)var6);
      }

      return prop;
   }

   public static String getADSSPServerName(String webServerPortFile) {
      String hostName = SDInstallUtil.getAliasName(webServerPortFile);
      if (hostName == null) {
         LOGGER.log(Level.INFO, "Alias Name not given. Using the web server name");
         hostName = SDInstallUtil.getWebServerAddr(webServerPortFile);
      }

      if (hostName.equalsIgnoreCase("localhost")) {
         try {
            InetAddress i = InetAddress.getLocalHost();
            hostName = i.getHostName();
         } catch (Exception var3) {
            LOGGER.log(Level.INFO, "Exception occurs in getADSSPServerName method: " + var3.getMessage(), (Throwable)var3);
         }
      }

      return hostName;
   }

   public static String getAccessURL() {
      try {
         JSONObject accessURLProp = getAccessURLProperties();
         return computeAccessURL(accessURLProp);
      } catch (Exception var1) {
         LOGGER.log(Level.INFO, "Exception occurs in getAccessURL method: " + var1.getMessage(), (Throwable)var1);
         return "";
      }
   }

   public static String computeAccessURL(JSONObject accessURLProp) {
      String url = "";

      try {
         String host = accessURLProp.optString("SERVER_NAME", null);
         String protocol = accessURLProp.optString("PROTOCOL", null);
         String context = accessURLProp.optString("CONTEXT");
         Integer port = accessURLProp.optInt("PORT_NO");
         if (StringUtil.isEmpty(context)) {
            context = com.adventnet.sym.adsm.common.server.util.CommonUtil.getContextPathFromServerXml();
         }

         context = context != null ? context.trim() : "";
         url = protocol + "://" + host + ":" + port;
         url = url + (context.length() != 0 ? (context.startsWith("/") ? "" : "/") + context : "");
      } catch (Exception var6) {
         LOGGER.log(Level.INFO, "Exception occurs in computeAccessURL method: " + var6.getMessage(), (Throwable)var6);
      }

      return url;
   }

   public static void generateQrForSettingsConfiguration() throws Exception {
      JSONObject prop = getAccessURLProperties();
      generateQrForSettingsConfiguration(prop);
   }

   public static void generateQrForSettingsConfiguration(JSONObject prop) throws Exception {
      Boolean isMobileAccessHidden = Boolean.parseBoolean(ADSSPPersUtil.getSyMParameter("HIDE_MACCESS_BUTTON"));
      if (!isMobileAccessHidden) {
         String serverName = prop.optString("SERVER_NAME", null);
         String contextPath = prop.optString("CONTEXT", null) != null ? prop.optString("CONTEXT", null) : null;
         if (contextPath != null && !contextPath.equals("")) {
            serverName = serverName + contextPath;
         }

         String serverAccessURL = "adsspsettings://settings?serverName="
            + serverName
            + "&serverPort="
            + prop.optString("PORT_NO", null)
            + "&serverProtocol="
            + prop.optString("PROTOCOL", null);
         String imageDir = System.getProperty("server.home") + File.separator + "webapps" + File.separator + "adssp" + File.separator + "temp" + File.separator;
         String qrName = "adssp-settings-qr.png";
         int size = 90;
         byte var8;
         if (serverAccessURL.length() > 133 && serverAccessURL.length() < 153) {
            var8 = 100;
         } else {
            var8 = 110;
         }

         ImageUtil.generateQRCode(serverAccessURL, qrName, imageDir, var8);
      }
   }

   public static Boolean isHttpsEnabled() {
      try {
         JSONObject accessURLProps = getAccessURLProperties();
         return "HTTPS".equalsIgnoreCase(accessURLProps.optString("PROTOCOL"));
      } catch (Exception var1) {
         LOGGER.log(Level.INFO, "Exception occurs in isHttpsEnabled method: " + var1.getMessage(), (Throwable)var1);
         return false;
      }
   }

   public static Map getHostDetails(String input) {
      String host = input;
      String ip = input;
      Map result = new HashMap();

      try {
         InetAddress addr = InetAddress.getByName(input);
         if (!addr.isAnyLocalAddress() && !addr.isLoopbackAddress()) {
            host = addr.getCanonicalHostName();
            ip = addr.getHostAddress();
         } else {
            host = InetAddress.getLocalHost().getCanonicalHostName();
            ip = "127.0.0.1";
         }
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "Exception occurs in getHostDetails method: " + var8.getMessage(), (Throwable)var8);
      } finally {
         result.put("ip", ip);
         result.put("host", host);
      }

      return result;
   }

   public static String getCustomAccessUrl() {
      String accessUrl = null;

      try {
         JSONObject prop = getAccessURLProperties();
         String portNumber = String.valueOf(prop.getInt("PORT_NO"));
         if (!portNumber.equals("80") && !portNumber.equals("443")) {
            portNumber = ":" + portNumber;
         } else {
            portNumber = "";
         }

         String context = prop.optString("CONTEXT", null);
         if (StringUtil.isEmpty(context)) {
            context = com.adventnet.sym.adsm.common.server.util.CommonUtil.getContextPathFromServerXml();
         }

         if (context.length() != 0) {
            context = context.startsWith("/") ? context : "/" + context;
         }

         context = context.equals("/") ? "" : context;
         accessUrl = prop.optString("PROTOCOL", null) + "://" + prop.optString("SERVER_NAME", null) + portNumber + context;
      } catch (Exception var4) {
         LOGGER.log(Level.INFO, "Exception occurs in getCustomAccessUrl method: " + var4.getMessage(), (Throwable)var4);
      }

      return accessUrl;
   }

   public static String getServerPortNumber() {
      String portNumber = "";
      JSONObject prop = null;

      try {
         prop = getAccessURLProperties();
         portNumber = String.valueOf(prop.optInt("PORT_NO"));
         if (!portNumber.equals("80") && !portNumber.equals("443")) {
            portNumber = ":" + portNumber;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception in AccessURLHandler.getServerPortNumber() ::: " + var3.getMessage(), (Throwable)var3);
      }

      return portNumber;
   }
}
