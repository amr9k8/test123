package com.manageengine.ads.fw.productsettings;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.dbsync.DBSyncLogHandler;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.security.SecurityManager;
import com.manageengine.ads.fw.service.util.ProductUniqueSeqGenerator;
import com.manageengine.ads.fw.ssl.HostVerifier;
import com.manageengine.ads.fw.ssl.SSLHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.ConnectionUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import com.manageengine.ads.startup.util.ServerHandler;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class ConnectionHandler {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public static void notifyConnectionSettings() throws Exception {
      Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_ID"), CommonUtil.getProductId(), 1);
      DataObject obj = CommonUtil.getPersistence().get(Arrays.asList("ADSProductDetails", "ADSProducts"), c);
      if (obj.containsTable("ADSProductDetails")) {
         Iterator it = obj.getRows("ADSProducts");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Long productId = (Long)r.get("PRODUCT_ID");
            Properties params = new Properties();
            boolean bindAddressPresent = true;
            String host = ServerHandler.getWebServerAddress(null);
            if (host == null || host == "") {
               host = InetAddress.getLocalHost().getHostName();
               bindAddressPresent = false;
            }

            params.put("INTEGRATED_PRODUCT_NAME", CommonUtil.getProductName());
            params.put("PROTOCOL", SSLHandler.isSSLEnabled() ? "HTTPS" : "HTTP");
            params.put("HOST", host);
            JSONObject connectionDetails = SSLHandler.getConnectionDetails();
            params.put("PORT", SSLHandler.isSSLEnabled() ? connectionDetails.getInt("HTTPS_PORT") : connectionDetails.getInt("HTTP_PORT"));
            String context = HAHandler.getContextPathValue(null);
            if (context != null && !context.equals("")) {
               params.put("CONTEXT", context);
            }

            params.put("UPDATE_TYPE", "update");
            params.put("EVENT_INDEX", DBSyncLogHandler.getLatestIndex());
            params.put("SEQUENCE_ID", ProductUniqueSeqGenerator.getCurrentSeqNumber());
            if (!bindAddressPresent) {
               params.put(
                  "HOST",
                  HostVerifier.getValidHostName(
                     (String)params.get("PROTOCOL"), (String)params.get("HOST"), (Integer)params.get("PORT"), params.getProperty("CONTEXT", null)
                  )
               );
               System.setProperty("java.net.preferIPv4Stack", "true");
               HashSet<String> uniqueHostNames = new HashSet<>();
               InetAddress[] inetAddresses = InetAddress.getAllByName((String)params.get("HOST"));

               for (InetAddress hostAddress : inetAddresses) {
                  if (!(hostAddress instanceof Inet6Address)) {
                     uniqueHostNames.add(hostAddress.getHostName());
                     uniqueHostNames.add(hostAddress.getCanonicalHostName());
                     uniqueHostNames.add(hostAddress.getHostAddress());
                  }
               }

               params.put("HOST_NAMES", uniqueHostNames);
            }

            if (HAHandler.isHAEnabled(CommonUtil.getProductName())) {
               params.put("HOST", HAHandler.getVirtualHostName(CommonUtil.getProductName()));
            }

            try {
               RestAPI api = new RestAPI();
               api.execute(productId, "UPDATE_PRODUCT_DETAILS", params);
               String responseText = api.getResponseText();
               if (!responseText.equalsIgnoreCase("success")) {
                  logger.log(Level.INFO, "Error while updating connector settings to child components");
               }
            } catch (Exception var16) {
               logger.log(Level.INFO, "Exception while updating child product details " + var16.getMessage());
            }
         }
      }
   }

   public static JSONObject getURIProperties(boolean includeIpAddresses) {
      JSONObject URIProperties = new JSONObject();

      try {
         URIProperties.put("ACCESS_URL", getAccessURL());
         URIProperties.put("BIND_IP", getBindAddress());
         if (includeIpAddresses) {
            URIProperties.put("SERVER_IPADDRESSES", getIPAddresses());
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception while fetching URI properties", (Throwable)var3);
      }

      return URIProperties;
   }

   public static String getBindAddress() {
      String serverBindIP = new XMLHandler("server.xml").getBindAddress();
      return serverBindIP != null && !serverBindIP.equals("") ? serverBindIP : "0.0.0.0";
   }

   public static JSONArray getIPAddresses() {
      boolean bindIPAdded = false;
      JSONArray serverIPAddresses = new JSONArray();
      String serverBindIP = getBindAddress();

      for (String ip : CommonUtil.getAllIPAddresses()) {
         JSONObject serverIPDetail = new JSONObject();
         serverIPDetail.put("SERVER_VALUE", ip);
         serverIPDetail.put("CLIENT_VALUE", ip);
         if (ip.equals(serverBindIP)) {
            bindIPAdded = true;
         }

         serverIPAddresses.put(serverIPDetail);
      }

      if (!bindIPAdded && !serverBindIP.equals("0.0.0.0")) {
         JSONObject serverIPDetail = new JSONObject();
         serverIPDetail.put("SERVER_VALUE", serverBindIP);
         serverIPDetail.put("CLIENT_VALUE", serverBindIP);
         serverIPAddresses.put(serverIPDetail);
      }

      return serverIPAddresses;
   }

   public static String getAccessURL() {
      try {
         return ADSObjectBuilder.getInstance().getProductDataProviderImpl().getProductAccessUrl(true);
      } catch (Exception var1) {
         logger.log(Level.INFO, "Exception fetching product access url", (Throwable)var1);
         return null;
      }
   }

   public static String updateURIProperties(JSONObject uriProperties) {
      new XMLHandler("server.xml").updateBindAddress(uriProperties.getString("BIND_IP"));
      String error = null;
      String hostName = uriProperties.getString("URL_HOST");
      if (isLocalHost(hostName)) {
         String protocol = uriProperties.getString("SELECTED_PROTOCOL_VALUE");
         String port = String.valueOf(uriProperties.get("URL_PORT"));
         JSONObject row = new JSONObject();
         row.put("PROTOCOL", protocol);
         row.put("SERVER_NAME", hostName);
         row.put("PORT", port);
         boolean didUpdate = CommonUtil.updateProductAccessURL(row);
         if (!didUpdate) {
            error = "ads.admin.product_settings.connection.uri_settings.update_access_url_failed";
         }
      } else {
         error = "ads.admin.product_settings.connection.uri_settings.access_url_unknown_device";
      }

      return error;
   }

   public static JSONObject getSettings(HttpSession session) {
      JSONObject connectionSettings = new JSONObject();
      String productName = "";
      String domainURL = "";
      String reverseProxyTag = null;

      try {
         JSONObject advSettings = new XMLHandler("server.xml").getAdvancedConnectionSettings();
         boolean SSL_ENABLED = (Boolean)advSettings.get("SSL_ENABLED");
         boolean IS_CIPHERS_ENABLED = (Boolean)advSettings.get("IS_CIPHERS_ENABLED");
         String sslEnabledProtocols = (String)advSettings.get("SSL_ENABLED_PROTOCOLS_LIST");
         String[] sslEnabledProtocolsArray = sslEnabledProtocols.split(",");
         JSONArray sslProtocols = getSSLProtocols(CommonUtil.isFIPSModeEnabled());
         JSONArray protocolList = new JSONArray();

         for (int k = 0; k < sslProtocols.length(); k++) {
            boolean isEnabled = false;
            JSONObject protocolObject = (JSONObject)sslProtocols.get(k);
            String versionName = (String)protocolObject.get("VERSION_NAME");
            Long versionID = (Long)protocolObject.get("VERSION_ID");

            for (int j = 0; j < sslEnabledProtocolsArray.length; j++) {
               if (versionName.equalsIgnoreCase(sslEnabledProtocolsArray[j]) || !SSL_ENABLED) {
                  isEnabled = true;
                  break;
               }
            }

            JSONObject protocolDetails = new JSONObject();
            protocolDetails.put("DISPLAY_NAME", versionName);
            protocolDetails.put("ID", String.valueOf(versionID));
            protocolDetails.put("IS_ENABLED", isEnabled);
            protocolList.put(protocolDetails);
         }

         JSONArray availableCiphers = getAvailableCiphers(CommonUtil.isFIPSModeEnabled());
         JSONArray cipherArray = new JSONArray();
         String ciphers = (String)advSettings.get("CIPHERS_LIST");
         String[] ciphersList = ciphers.split(",");
         if (ciphers != "") {
            for (int k = 0; k < ciphersList.length; k++) {
               JSONObject json = new JSONObject();
               String cipherName = ciphersList[k];

               for (int i = 0; i < availableCiphers.length(); i++) {
                  JSONObject jobj = (JSONObject)availableCiphers.get(i);
                  if (cipherName.equalsIgnoreCase((String)jobj.get("CIPHER_NAME"))) {
                     json.put("CIPHER_ID", jobj.get("CIPHER_ID"));
                     json.put("supportedVersions", jobj.get("supportedVersions"));
                     break;
                  }
               }

               json.put("CIPHER_NAME", cipherName);
               cipherArray.put(json);
            }
         }

         boolean isResponseHeadersEnabled = FeatureUtil.isFeatureEnabled("RESPONSE_HEADERS");
         connectionSettings.put("IS_RESPONSE_HEADERS_ENABLED", isResponseHeadersEnabled);
         if (isResponseHeadersEnabled) {
            productName = (String)session.getAttribute("APPSPANE_PRODUCT_NAME");
            if (productName != null && !productName.isEmpty()) {
               reverseProxyTag = (String)session.getAttribute("REVERSE_PROXY_TAG_NAME");
               domainURL = SecurityManager.getAllowedDomainsUrlString(productName, reverseProxyTag, false, session);
               connectionSettings.put("ALLOWED_URLS", domainURL);
            }

            JSONArray responseHeaders = getConfiguredResponseHeaders(domainURL);
            JSONArray availableResponseHeaders = getAvailableResponseHeaders();
            connectionSettings.put("responseHeaders", responseHeaders);
            connectionSettings.put("availableResponseHeaders", availableResponseHeaders);
         }

         connectionSettings.put("SSL_ENABLED_PROTOCOLS_LIST", protocolList);
         connectionSettings.put("IS_CIPHERS_ENABLED", IS_CIPHERS_ENABLED);
         connectionSettings.put("CIPHERS_LIST", cipherArray);
         connectionSettings.put("AVAILABLE_CIPHERS", availableCiphers);
         return connectionSettings;
      } catch (Exception var21) {
         logger.log(Level.INFO, "", (Throwable)var21);
         return null;
      }
   }

   public static JSONArray getSSLProtocols(boolean onlyFipsCompliantProtocols) {
      JSONArray sslProtocols = new JSONArray();

      try {
         DataObject dataObject = DBHandler.getPersistenceObject()
            .get("ADSConnectionSecurity", new Criteria(Column.getColumn("ADSConnectionSecurity", "NAME"), "TLS", 0));
         Row r = dataObject.getFirstRow("ADSConnectionSecurity");
         Long protocolId = (Long)r.get("CONNECTION_SECURITY_ID");
         Criteria criteria = new Criteria(Column.getColumn("ADSConnectionSecurityVersions", "CONNECTION_SECURITY_ID"), protocolId, 0);
         if (onlyFipsCompliantProtocols) {
            criteria = criteria.and(new Criteria(Column.getColumn("ADSConnectionSecurityVersions", "IS_FIPS_COMPLIANT"), true, 0));
         }

         dataObject = DBHandler.getPersistenceObject().get("ADSConnectionSecurityVersions", criteria);
         Iterator itr = dataObject.getRows("ADSConnectionSecurityVersions");

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            JSONObject jobj = new JSONObject();
            String version_name = (String)row.get("VERSION_NAME");
            Long version_id = (Long)row.get("VERSION_ID");
            jobj.put("VERSION_NAME", version_name);
            jobj.put("VERSION_ID", version_id);
            sslProtocols.put(jobj);
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "", (Throwable)var11);
      }

      return sslProtocols;
   }

   public static JSONArray getSSLProtocols() {
      return getSSLProtocols(false);
   }

   public static JSONArray getAvailableCiphers() {
      return getAvailableCiphers(false);
   }

   public static JSONArray getAvailableCiphers(boolean onlyFipsCompliantCiphers) {
      JSONArray result = new JSONArray();

      try {
         Persistence persistence = DBHandler.getPersistenceObject();
         List<String> tables = new ArrayList<>();
         tables.add("ADSCipherSuites");
         tables.add("ADSConnectionSecurityVersionVsCipher");
         Criteria criteria = null;
         if (onlyFipsCompliantCiphers) {
            criteria = new Criteria(Column.getColumn("ADSCipherSuites", "IS_FIPS_COMPLIANT"), true, 0);
         }

         DataObject dataObject = persistence.get(tables, criteria);
         Iterator<?> itr = dataObject.getRows("ADSCipherSuites");

         while (itr.hasNext()) {
            Row row = (Row)itr.next();
            Long cipherId = (Long)row.get("CIPHER_ID");
            Criteria crit = new Criteria(Column.getColumn("ADSConnectionSecurityVersionVsCipher", "CIPHER_ID"), cipherId, 0);
            Iterator it = dataObject.getRows("ADSConnectionSecurityVersionVsCipher", crit);
            JSONArray supportedVersion = new JSONArray();

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long version_id = (Long)r.get("VERSION_ID");
               supportedVersion.put(String.valueOf(version_id));
            }

            String cipherName = (String)row.get("CIPHER_NAME");
            JSONObject json = new JSONObject();
            json.put("CIPHER_ID", cipherId);
            json.put("CIPHER_NAME", cipherName);
            json.put("supportedVersions", supportedVersion);
            result.put(json);
         }

         return result;
      } catch (Exception var14) {
         logger.log(Level.INFO, "", (Throwable)var14);
         return null;
      }
   }

   public static void removeCipherSuitesFromXML() {
      try {
         JSONArray availableCiphers = getAvailableCiphers();
         XMLHandler xmlHandler = new XMLHandler("server.xml");
         String sslEnabledProtocols = xmlHandler.getConnectionSettings("name", "SSL", "sslEnabledProtocols");
         if (sslEnabledProtocols != null) {
            String ciphers = xmlHandler.getConnectionSettings("name", "SSL", "ciphers");
            if (ciphers != null) {
               String newCipherString = "";
               String[] ciphersList = ciphers.split(",");

               for (int k = 0; k < ciphersList.length; k++) {
                  String cipherName = ciphersList[k];

                  for (int i = 0; i < availableCiphers.length(); i++) {
                     JSONObject jobj = (JSONObject)availableCiphers.get(i);
                     if (cipherName.equalsIgnoreCase((String)jobj.get("CIPHER_NAME"))) {
                        if (newCipherString.equalsIgnoreCase("")) {
                           newCipherString = cipherName;
                        } else {
                           newCipherString = newCipherString + "," + cipherName;
                        }
                        break;
                     }
                  }
               }

               xmlHandler.updateConnectionSettings("name", "SSL", "ciphers", newCipherString);
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public static String validatePortAndProtocol(HttpServletRequest request) {
      String ssl = request.getParameter("SSL");
      int old_https = Integer.parseInt(request.getParameter("OLD_HTTPS"));
      int https = Integer.parseInt(request.getParameter("HTTPS"));
      int old_http = Integer.parseInt(request.getParameter("OLD_HTTP"));
      int http = Integer.parseInt(request.getParameter("HTTP"));
      Boolean disableHttp = Boolean.valueOf(request.getParameter("DISABLE_HTTP") == null ? "false" : request.getParameter("DISABLE_HTTP"));
      JSONObject existingSettings = new XMLHandler("server.xml").getConnectionSettings();
      String oldSSL = (String)existingSettings.get("SSL");
      if (https == http) {
         return "ads_admin_product_settings_connection_select_protocol_different_http_https_port";
      } else {
         if (!oldSSL.equalsIgnoreCase(ssl) || ssl.equalsIgnoreCase("FALSE") && http != old_http || ssl.equalsIgnoreCase("TRUE") && https != old_https) {
            if (ssl.equalsIgnoreCase("FALSE") && http != old_http && !PersistenceUtil.isPortFree(http)) {
               return "ads.admin.product_settings.connection.select_protocol.http_used";
            }

            if (ssl.equalsIgnoreCase("TRUE")) {
               if (https != old_https && !PersistenceUtil.isPortFree(https) || https == http) {
                  return "ads.admin.product_settings.connection.select_protocol.https_used";
               }

               if (!disableHttp && http != old_http && !PersistenceUtil.isPortFree(http)) {
                  return "ads.admin.product_settings.connection.select_protocol.https_notused_http_used";
               }
            }
         }

         return null;
      }
   }

   public static boolean isLocalHost(String host) {
      boolean result = Boolean.FALSE;
      if (!ConnectionUtil.isValidInet4Address(host)) {
         if (ConnectionUtil.verifyHostname(ConnectionUtil.getLocalHost(), host)) {
            result = Boolean.TRUE;
         } else {
            try {
               host = InetAddress.getByName(host).getHostAddress();
            } catch (UnknownHostException var5) {
               logger.log(Level.INFO, "Unable to find host address for hostname: {0}", host);
               logger.log(Level.INFO, "Exception", (Throwable)var5);
            }
         }
      }

      if (!result) {
         try {
            for (InetAddress ip : ConnectionUtil.getAllLocalIPAddress()) {
               if (ip.getHostAddress() != null && ip.getHostAddress().equals(host) && !ip.isLinkLocalAddress()) {
                  result = Boolean.TRUE;
               }
            }
         } catch (SocketException var6) {
            logger.log(Level.INFO, "Unable to fetch local IP addresses", (Throwable)var6);
         }
      }

      return result;
   }

   public static JSONArray getConfiguredResponseHeaders(String domainURL) {
      JSONArray responseHeaders = new JSONArray();

      try {
         Map<String, String> props = SecurityManager.getResponseHeaders();

         for (Entry<String, String> entry : props.entrySet()) {
            JSONObject responseHeader = new JSONObject();
            String headerName = entry.getKey();
            responseHeader.put("key", headerName);
            responseHeader.put("value", SecurityManager.replacePlaceholder(entry.getValue(), domainURL));
            if (SecurityManager.defaultHeaders.containsKey(headerName)) {
               responseHeader.put("isDefault", true);
            } else {
               responseHeader.put("isDefault", false);
            }

            responseHeaders.put(responseHeader);
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception while fetching configured response headers " + var7.getMessage());
      }

      return responseHeaders;
   }

   public static JSONArray getAvailableResponseHeaders() {
      JSONArray availableResponseHeaders = new JSONArray();

      try {
         Iterator itr = DBUtil.getRows("ADSSecurityResponseHeaders", (Criteria)null);

         while (itr != null && itr.hasNext()) {
            Row row = (Row)itr.next();
            JSONObject jobj = new JSONObject();
            jobj.put("HEADER_NAME", (String)row.get("HEADER_NAME"));
            jobj.put("HEADER_DISPLAY_NAME", (String)row.get("HEADER_DISPLAY_NAME"));
            jobj.put("HEADER_FORMAT", (String)row.get("HEADER_FORMAT"));
            availableResponseHeaders.put(jobj);
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while fetching available response headers from DB " + var4.getMessage());
      }

      return availableResponseHeaders;
   }

   public static boolean validateProtocolsAndCiphers(JSONObject request) {
      String[] sslEnabledProtocols = request.getString("SSL_ENABLED_PROTOCOLS_LIST").split(",");
      List<String> supportedProtocols = getProductProtocolNames();

      for (String sslProtocols : sslEnabledProtocols) {
         if (!supportedProtocols.contains(sslProtocols)) {
            return false;
         }
      }

      List<String> availableCipher = getProductCipherNames();

      for (String ciphers : getParamValueFromJsonArray((JSONArray)request.get("CIPHERS_LIST"), "CIPHER_NAME")) {
         if (!availableCipher.contains(ciphers)) {
            return false;
         }
      }

      return true;
   }

   public static List<String> getProductProtocolNames() {
      JSONArray jsonArray = getSSLProtocols(CommonUtil.isFIPSModeEnabled());
      return getParamValueFromJsonArray(jsonArray, "VERSION_NAME");
   }

   public static List<String> getProductCipherNames() {
      JSONArray jsonArray = getAvailableCiphers(CommonUtil.isFIPSModeEnabled());
      return getParamValueFromJsonArray(jsonArray, "CIPHER_NAME");
   }

   private static List<String> getParamValueFromJsonArray(JSONArray inputJsonArray, String paramName) {
      List<String> outputList = new ArrayList<>();

      for (Object object : inputJsonArray) {
         JSONObject jobj = (JSONObject)object;
         outputList.add(jobj.getString(paramName));
      }

      return outputList;
   }
}
