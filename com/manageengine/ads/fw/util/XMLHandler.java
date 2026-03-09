package com.manageengine.ads.fw.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.authentication.smartcard.SmartCardHandler;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.productsettings.ConnectionHandler;
import com.manageengine.ads.fw.ssl.SSLConstants;
import com.manageengine.ads.fw.ssl.SSLGenerationTool;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileWriter;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class XMLHandler {
   protected Document document;
   protected Element rootElement = null;
   protected String fileName = null;
   private String serverHome = "..";
   private static Logger logger = Logger.getLogger("ADSLogger");

   public XMLHandler(String xmlFileName) {
      if (System.getProperty("server.home") != null) {
         this.serverHome = System.getProperty("server.home");
      }

      this.fileName = this.serverHome + File.separator + "conf" + File.separator + xmlFileName;
      this.parseXml();
   }

   public XMLHandler(String path, String xmlFileName) {
      if (System.getProperty("server.home") != null) {
         this.serverHome = System.getProperty("server.home");
      }

      this.fileName = this.serverHome + File.separator + path + File.separator + xmlFileName;
      this.parseXml();
   }

   public boolean isFileExist() {
      return this.fileName != null ? new File(this.fileName).exists() : false;
   }

   public void parseXml() {
      try {
         if (!this.isFileExist()) {
            throw new FileNotFoundException(this.fileName);
         }

         DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
         factory.setValidating(false);
         factory.setAttribute("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
         File portFile = new File(this.fileName);
         this.document = factory.newDocumentBuilder().parse(portFile);
         this.rootElement = this.document.getDocumentElement();
      } catch (Exception var3) {
         logger.log(Level.INFO, "Error reading/parsing file ", (Throwable)var3);
      }
   }

   public JSONObject getConnectionDetails() {
      JSONObject connectionSettings = new JSONObject();

      try {
         connectionSettings.put("HTTP_PORT", this.getConnectionSettings("name", "WebServer", "port"));
         String https = this.getConnectionSettings("name", "ssl", "port");
         if (https == null) {
            connectionSettings.put("IS_SSL_ENABLED", false);
         } else {
            connectionSettings.put("IS_SSL_ENABLED", true);
            connectionSettings.put("HTTPS_PORT", https);
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception while fetching connection details", (Throwable)var3);
      }

      return connectionSettings;
   }

   public JSONObject getAdvancedConnectionSettings() {
      JSONObject connectionSettings = new JSONObject();

      try {
         String sslEnabledProtocols = this.getConnectionSettings("name", "SSL", "sslEnabledProtocols");
         if (sslEnabledProtocols == null) {
            sslEnabledProtocols = "";
            connectionSettings.put("SSL_ENABLED", Boolean.parseBoolean("false"));
         } else {
            connectionSettings.put("SSL_ENABLED", Boolean.parseBoolean("true"));
         }

         connectionSettings.put("SSL_ENABLED_PROTOCOLS_LIST", sslEnabledProtocols);
         String ciphers = this.getConnectionSettings("name", "SSL", "ciphers");
         if (ciphers != "" && ciphers != null) {
            connectionSettings.put("IS_CIPHERS_ENABLED", Boolean.parseBoolean("true"));
         } else {
            ciphers = "";
            connectionSettings.put("IS_CIPHERS_ENABLED", Boolean.parseBoolean("false"));
         }

         connectionSettings.put("CIPHERS_LIST", ciphers);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while updating advanced connection settings ", (Throwable)var4);
      }

      return connectionSettings;
   }

   public boolean updateAdvancedConnectionSettings(JSONObject request) {
      boolean result = false;
      new JSONObject();

      try {
         JSONObject existingSettings = this.getAdvancedConnectionSettings();
         String sslEnabledProtocols = request.getString("SSL_ENABLED_PROTOCOLS_LIST");
         String old_sslEnabledProtocols = (String)existingSettings.get("SSL_ENABLED_PROTOCOLS_LIST");
         JSONArray cipherList = (JSONArray)request.get("CIPHERS_LIST");
         String ciphers = "";

         for (int k = 0; k < cipherList.length(); k++) {
            JSONObject jobj = new JSONObject(cipherList.get(k).toString());
            if (ciphers == "") {
               ciphers = jobj.getString("CIPHER_NAME");
            } else {
               ciphers = ciphers + "," + jobj.getString("CIPHER_NAME");
            }
         }

         String old_ciphers = (String)existingSettings.get("CIPHERS_LIST");
         boolean is_ciphers_enabled = (Boolean)request.get("IS_CIPHERS_ENABLED");
         if (!sslEnabledProtocols.equalsIgnoreCase(old_sslEnabledProtocols)) {
            this.updateConnectionSettings("name", "SSL", "sslEnabledProtocols", sslEnabledProtocols);
         }

         if (!is_ciphers_enabled) {
            this.deleteAttribute("name", "SSL", "ciphers");
         } else if (!ciphers.equalsIgnoreCase(old_ciphers)) {
            this.updateConnectionSettings("name", "SSL", "ciphers", ciphers);
         }

         result = true;
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception while updating advanced connection settings ", (Throwable)var10);
      }

      this.writeToFile();
      return result;
   }

   public JSONObject getConnectionSettings() {
      JSONObject connectionSettings = new JSONObject();

      try {
         String http = this.getConnectionSettings("name", "WebServer", "port");
         String https = this.getConnectionSettings("name", "ssl", "port");
         Integer portDifference = 363;
         if (http == null) {
            http = String.valueOf(Integer.valueOf(https) - portDifference);
            connectionSettings.put("disableHTTP", true);
         } else {
            connectionSettings.put("disableHTTP", false);
         }

         connectionSettings.put("HTTP", http);
         if (https == null) {
            connectionSettings.put("SSL", "FALSE");
            connectionSettings.put("HTTPS", "NOT_SET");
         } else {
            connectionSettings.put("SSL", "TRUE");
            connectionSettings.put("HTTPS", https);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception while fetching connection settings ", (Throwable)var5);
      }

      return connectionSettings;
   }

   public String getBindAddress() {
      String address = this.getConnectionSettings("name", "WebServer", "address");
      if (address == null) {
         address = this.getConnectionSettings("name", "ssl", "address");
      }

      return address;
   }

   public void updateBindAddress(String address) {
      this.updateConnectionSettings("name", "WebServer", "address", address);
      this.updateConnectionSettings("name", "ssl", "address", address);
      this.writeToFile();
   }

   public String getConnectionSettings(String matchAttribute, String matchValue, String retrieveAttribute) {
      String retrieveValue = null;
      if (this.rootElement == null) {
         return null;
      } else {
         NodeList nlist = this.rootElement.getElementsByTagName("Service");

         for (int j = 0; j < nlist.getLength(); j++) {
            Node nl = nlist.item(j);
            NodeList clist = ((Element)nl).getElementsByTagName("Connector");

            for (int k = 0; k < clist.getLength(); k++) {
               Node cl = clist.item(k);
               String nodeName = ((Element)cl).getAttribute(matchAttribute);
               if (nodeName != null && nodeName.equalsIgnoreCase(matchValue)) {
                  retrieveValue = ((Element)cl).getAttribute(retrieveAttribute);
                  if (retrieveValue != null) {
                     return retrieveValue;
                  }
               }
            }
         }

         return retrieveValue;
      }
   }

   public String getContextPath() {
      String context = "";
      if (this.rootElement == null) {
         return null;
      } else {
         NodeList nlist = this.rootElement.getElementsByTagName("Service");

         for (int j = 0; j < nlist.getLength(); j++) {
            Node nl = nlist.item(j);
            NodeList clist = ((Element)nl).getElementsByTagName("Context");
            Node cl = clist.item(0);
            context = ((Element)cl).getAttribute("path");
         }

         return context;
      }
   }

   public String getContextPath(String matchAttribute, String matchValue, String retrieveAttribute) {
      String retrieveValue = null;
      if (this.rootElement == null) {
         return null;
      } else {
         NodeList nlist = this.rootElement.getElementsByTagName("Service");

         for (int j = 0; j < nlist.getLength(); j++) {
            Node nl = nlist.item(j);
            NodeList clist = ((Element)nl).getElementsByTagName("Context");

            for (int k = 0; k < clist.getLength(); k++) {
               Node cl = clist.item(k);
               String nodeName = ((Element)cl).getAttribute(matchAttribute);
               if (nodeName != null && nodeName.equalsIgnoreCase(matchValue)) {
                  retrieveValue = ((Element)cl).getAttribute(retrieveAttribute);
                  if (retrieveValue != null) {
                     return retrieveValue;
                  }
               }
            }
         }

         return retrieveValue;
      }
   }

   public boolean updateLoggerSettings(String[] loggerNames, String logLevel) {
      boolean result = false;
      NodeList ndlist = this.rootElement.getElementsByTagName("Logger");

      for (int k = 0; k < ndlist.getLength(); k++) {
         Node nd = ndlist.item(k);
         String loggerName = ((Element)nd).getAttribute("loggername");
         String loggerLevel = ((Element)nd).getAttribute("logger_level");

         for (int i = 0; i < loggerNames.length; i++) {
            if (loggerName.equalsIgnoreCase(loggerNames[i])) {
               ((Element)nd).setAttribute("logger_level", logLevel);
               result = true;
            }
         }
      }

      this.writeToFile();
      return result;
   }

   public void updateConfidential(HttpServletRequest request) {
      String checkSSL = request.getParameter("SSL");
      this.updateConfidential(checkSSL.equalsIgnoreCase("TRUE"));
   }

   public void updateConfidential(Boolean isSSLEnabled) {
      try {
         String confidential = "NONE";
         if (isSSLEnabled) {
            confidential = "CONFIDENTIAL";
         }

         NodeList ndList = this.rootElement.getElementsByTagName("transport-guarantee");

         for (int i = 0; i < ndList.getLength(); i++) {
            Node nd = ndList.item(i);
            nd.getChildNodes().item(0).setNodeValue(confidential);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception while updating confidential in conf\\web.xml ", (Throwable)var6);
      }

      this.writeToFile();
   }

   public void updateConnectionSettings(HttpServletRequest request) {
      try {
         String checkSSL = request.getParameter("SSL");
         String httpPort = request.getParameter("HTTP");
         String httpsPort = request.getParameter("HTTPS");
         Boolean disableHttp = Boolean.valueOf(request.getParameter("DISABLE_HTTP") == null ? "false" : request.getParameter("DISABLE_HTTP"));
         if (CommonUtil.isFIPSModeEnabled()) {
            disableHttp = true;
         }

         JSONObject existingSettings = new XMLHandler("server.xml").getConnectionSettings();
         String oldSSL = (String)existingSettings.get("SSL");
         Boolean isAdvancedSettingsEnabled = false;
         if (request.getParameter("ADVANCED_SETTINGS") != null) {
            isAdvancedSettingsEnabled = true;
         }

         if (checkSSL.equalsIgnoreCase("TRUE") && oldSSL.equalsIgnoreCase("TRUE")) {
            this.updateConnectionSettings(httpPort, httpsPort, disableHttp);
         } else {
            this.updateConnectionSettings(checkSSL.equalsIgnoreCase("TRUE"), httpPort, httpsPort, false, isAdvancedSettingsEnabled, disableHttp);
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Error in updateConnectionSettings" + var9.getMessage());
      }
   }

   public void updateConnectionSettings(String httpPort, String httpsPort) {
      this.updateConnectionSettings(httpPort, httpsPort, false);
   }

   public void updateConnectionSettings(String httpPort, String httpsPort, Boolean disableHTTP) {
      String httpPortFromFile = this.getConnectionSettings("name", "WebServer", "port");
      Boolean isHTTPDisabled = httpPortFromFile == null;
      if (disableHTTP) {
         if (!isHTTPDisabled) {
            this.deleteRow("Connector", "name", "WebServer");
         }

         this.updateConnectionSettings("name", "SSL", "port", httpsPort);
      } else {
         if (isHTTPDisabled) {
            this.createRow("Service", "Connector", this.createHTTPConnector(httpPort, httpsPort), false);
         }

         this.updateConnectionSettings("name", "WebServer", "redirectPort", httpsPort);
         this.updateConnectionSettings("name", "WebServer", "port", httpPort);
         this.updateConnectionSettings("name", "SSL", "port", httpsPort);
      }

      this.writeToFile();
   }

   public JSONObject createHTTPConnector(String httpPort, String httpsPort) {
      JSONObject conRow = new JSONObject();

      try {
         ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         conRow = dataProvider.getWebServerConnector(httpPort, httpsPort);
         this.updateProductSpecificConnectionSettings(conRow);
      } catch (Exception var5) {
         logger.log(Level.INFO, "error in creating Connector " + var5.getMessage());
      }

      return conRow;
   }

   public void updateConnectionSettings(Boolean isSSLEnabled, String httpPort, String httpsPort) {
      this.updateConnectionSettings(isSSLEnabled, httpPort, httpsPort, false);
   }

   public void updateConnectionSettings(Boolean isSSLEnabled, String httpPort, String httpsPort, Boolean createSelfSignedCertWithCA) {
      this.updateConnectionSettings(isSSLEnabled, httpPort, httpsPort, createSelfSignedCertWithCA, false, false);
   }

   public void updateConnectionSettings(
      Boolean isSSLEnabled, String httpPort, String httpsPort, Boolean createSelfSignedCertWithCA, Boolean isAdvancedSettingsEnabled
   ) {
      this.updateConnectionSettings(isSSLEnabled, httpPort, httpsPort, createSelfSignedCertWithCA, isAdvancedSettingsEnabled, false);
   }

   public void updateConnectionSettings(
      Boolean isSSLEnabled, String httpPort, String httpsPort, Boolean createSelfSignedCertWithCA, Boolean isAdvancedSettingsEnabled, Boolean disableHTTP
   ) {
      try {
         String httpPortFromFile = this.getConnectionSettings("name", "WebServer", "port");
         Boolean isHTTPDisabled = httpPortFromFile == null;
         JSONObject productSettings = new JSONObject();
         String hostName = InetAddress.getLocalHost().getHostName();
         productSettings.put("PRODUCT_ID", CommonUtil.getProductId(CommonUtil.getProductName()));
         productSettings.put("HOST", hostName);
         if (isSSLEnabled) {
            if (disableHTTP) {
               if (!isHTTPDisabled) {
                  this.deleteRow("Connector", "name", "WebServer");
               }
            } else if (isHTTPDisabled) {
               this.createRow("Service", "Connector", this.createHTTPConnector(httpPort, httpsPort));
            }

            JSONObject conRow = new JSONObject();
            conRow.put("port", httpsPort);
            conRow.put("name", "SSL");
            conRow.put("maxThreads", "150");
            conRow.put("minSpareThreads", "25");
            conRow.put("maxSpareThreads", "75");
            conRow.put("enableLookups", "false");
            conRow.put("disableUploadTimeout", "true");
            conRow.put("acceptCount", "100");
            conRow.put("debug", "0");
            conRow.put("scheme", "https");
            conRow.put("secure", "true");
            conRow.put("relaxedQueryChars", "\\");
            if (SmartCardHandler.isSmartCardEnabled()) {
               conRow.put("clientAuth", "want");
            } else {
               conRow.put("clientAuth", "false");
            }

            conRow.put("sslProtocol", "TLS");
            String status = null;

            try {
               new SSLGenerationTool().generateSelfSignedCertificate(hostName, "adventnet", createSelfSignedCertWithCA);
               conRow.put("keystorePass", "adventnet");
               conRow.put("keystoreFile", "." + File.separator + "conf" + File.separator + SSLConstants.DEFAULT_STORE_FILE);
               conRow.put("keystoreType", SSLConstants.DEFAULT_KEYSTORE_TYPE);
            } catch (Exception var14) {
               logger.log(Level.INFO, "Unable to generate selfsigned certificate : ", (Throwable)var14);
               conRow.put("keystoreFile", "./conf/server.keystore");
               conRow.put("keystorePass", "adventnet");
            }

            conRow.put("SSLEnabled", "true");
            conRow.put("connectionTimeout", "20000");
            if (System.getProperty("java.version").startsWith("1.8") && !isAdvancedSettingsEnabled) {
               conRow.put("sslEnabledProtocols", SSLConstants.isFIPSModeEnabled ? "TLSv1.2" : "TLSv1,TLSv1.1,TLSv1.2");
               conRow.put(
                  "ciphers",
                  SSLConstants.isFIPSModeEnabled
                     ? "TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA256,TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA,TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA,TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256,TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256,TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384,TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384"
                     : "TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA256,TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA,TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA384,TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA,TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256,TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256,TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384,TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384"
               );
            }

            this.updateProductSpecificConnectionSettings(conRow);
            this.createRow("Service", "Connector", conRow);
            productSettings.put("PORT", httpsPort);
            productSettings.put("PROTOCOL", "HTTPS");
         } else {
            if (isHTTPDisabled) {
               this.createRow("Service", "Connector", this.createHTTPConnector(httpPort, httpsPort));
            }

            this.deleteRow("Connector", "name", "SSL");
         }

         this.updateConnectionSettings("name", "WebServer", "port", httpPort);
         this.updateConnectionSettings("name", "WebServer", "redirectPort", httpsPort);
      } catch (Exception var15) {
         logger.log(Level.INFO, "Exception while updating Connection properties", (Throwable)var15);
      }

      this.writeToFile();
   }

   public boolean updateConnectionSettings(String matchAttribute, String matchValue, String updateAttribute, String updateValue) {
      boolean result = false;
      NodeList nlist = this.rootElement.getElementsByTagName("Service");

      for (int j = 0; j < nlist.getLength(); j++) {
         Node nl = nlist.item(j);
         NodeList clist = ((Element)nl).getElementsByTagName("Connector");

         for (int k = 0; k < clist.getLength(); k++) {
            Node cl = clist.item(k);
            String nodeName = ((Element)cl).getAttribute(matchAttribute);
            if (nodeName.equalsIgnoreCase(matchValue)) {
               String portValue = ((Element)cl).getAttribute(updateAttribute);
               if (!portValue.equals(updateValue)) {
                  ((Element)cl).setAttribute(updateAttribute, updateValue);
                  result = true;
               }
            }
         }
      }

      return result;
   }

   public void writeToFile() {
      try {
         TransformerFactory fac = TransformerFactory.newInstance();
         Transformer trans = fac.newTransformer();
         trans.setOutputProperty("indent", "yes");
         DOMSource domSource = new DOMSource(this.rootElement);
         FileWriter writer = new FileWriter(new File(this.fileName));
         StreamResult streamResult = new StreamResult(writer);
         trans.transform(domSource, streamResult);
         if (writer != null) {
            writer.flush();
            writer.close();
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception while writing file ", (Throwable)var6);
      }
   }

   public boolean createRow(String subRootTag, String createTag, JSONObject conRow) {
      return this.createRow(subRootTag, createTag, conRow, true);
   }

   public boolean createRow(String subRootTag, String createTag, JSONObject conRow, Boolean deleteSSL) {
      boolean check = false;

      try {
         if (deleteSSL) {
            this.deleteRow("Connector", "name", "SSL");
         }

         NodeList childNodelist = this.rootElement.getChildNodes();
         int childNodelistLength = childNodelist.getLength();

         for (int i = 0; i < childNodelistLength; i++) {
            Node childNode = childNodelist.item(i);
            String childNodeName = childNode.getNodeName();
            if (childNodeName.equalsIgnoreCase(subRootTag)) {
               childNode.normalize();
               Element Connection = this.document.createElement(createTag);
               Iterator itr = conRow.keys();

               while (itr.hasNext()) {
                  String name = (String)itr.next();
                  String value = (String)conRow.get(name);
                  Connection.setAttribute(name, value);
               }

               childNode.appendChild(Connection);
               check = true;
            }
         }
      } catch (Exception var15) {
         logger.log(Level.INFO, "Exception while creating tag row ", (Throwable)var15);
      }

      return check;
   }

   public boolean deleteRow(String subRootTag, String matchTag, String matchValue) {
      boolean check = false;

      try {
         NodeList childNodelist = this.rootElement.getChildNodes();
         int childNodelistlength = childNodelist.getLength();

         for (int i = 0; i < childNodelistlength; i++) {
            Node childNode = childNodelist.item(i);
            String childNodeName = childNode.getNodeName();
            if (childNodeName.equalsIgnoreCase("Service")) {
               NodeList subChildNodelist = ((Element)childNode).getElementsByTagName(subRootTag);
               int subChildNodelistlength = subChildNodelist.getLength();

               for (int j = 0; j < subChildNodelistlength; j++) {
                  Node subChildNode = subChildNodelist.item(j);
                  String subChildNodeValue = ((Element)subChildNode).getAttribute(matchTag);
                  if (subChildNodeValue.equalsIgnoreCase(matchValue)) {
                     Node reSubChildNode = childNode.removeChild(subChildNode);
                     return true;
                  }

                  logger.log(Level.INFO, "No SSL row found in XML");
               }
            }
         }
      } catch (Exception var16) {
         logger.log(Level.INFO, "Exception while deleting xml tag ", (Throwable)var16);
      }

      return check;
   }

   public boolean deleteAttribute(String matchAttribute, String matchValue, String removeAttribute) {
      boolean result = false;
      NodeList nlist = this.rootElement.getElementsByTagName("Service");

      for (int j = 0; j < nlist.getLength(); j++) {
         Node nl = nlist.item(j);
         NodeList clist = ((Element)nl).getElementsByTagName("Connector");

         for (int k = 0; k < clist.getLength(); k++) {
            Node cl = clist.item(k);
            String nodeName = ((Element)cl).getAttribute(matchAttribute);
            if (nodeName.equalsIgnoreCase(matchValue)) {
               ((Element)cl).removeAttribute(removeAttribute);
               result = true;
            }
         }
      }

      return result;
   }

   public boolean updateSessionSettings(HttpServletRequest request) {
      return this.updateSessionSettings(request.getParameter("SESSION_EXPIRY_TIME"));
   }

   public boolean updateSessionSettings(String sessionExpiryTime) {
      boolean check = false;

      try {
         this.rootElement.getElementsByTagName("session-timeout").item(0).getChildNodes().item(0).setNodeValue(sessionExpiryTime);
         check = true;
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception while updating session settings ", (Throwable)var4);
      }

      this.writeToFile();
      return check;
   }

   public boolean updatePFXCertificateSettings(String certName, String certPassword) {
      String https = this.getConnectionSettings("name", "ssl", "port");
      if (https != null) {
         try {
            JSONObject conRow = new JSONObject();
            conRow.put("port", https);
            conRow.put("name", "SSL");
            conRow.put("maxThreads", "150");
            conRow.put("minSpareThreads", "25");
            conRow.put("maxSpareThreads", "75");
            conRow.put("enableLookups", "false");
            conRow.put("disableUploadTimeout", "true");
            conRow.put("acceptCount", "100");
            conRow.put("debug", "0");
            conRow.put("scheme", "https");
            conRow.put("secure", "true");
            conRow.put("relaxedQueryChars", "\\");
            conRow.put("clientAuth", "false");
            conRow.put("sslProtocol", "TLS");
            conRow.put("keystoreFile", "./conf/" + certName);
            conRow.put("keystorePass", certPassword);
            conRow.put("keystoreType", SSLConstants.DEFAULT_KEYSTORE_TYPE);
            conRow.put("SSLEnabled", "true");
            conRow.put("connectionTimeout", "20000");
            if (System.getProperty("java.version").startsWith("1.8")) {
               conRow.put("sslEnabledProtocols", SSLConstants.isFIPSModeEnabled ? "TLSv1.2" : "TLSv1,TLSv1.1,TLSv1.2");
               conRow.put("ciphers", getProductCiphers());
            }

            this.deleteRow("Connector", "name", "SSL");
            this.createRow("Service", "Connector", conRow);
         } catch (Exception var5) {
            logger.log(Level.INFO, "Exception while updating pfx settings ", (Throwable)var5);
         }

         this.writeToFile();
         return true;
      } else {
         return false;
      }
   }

   public String getSessionSettings() {
      String timeOutValue = null;

      try {
         if (timeOutValue == null) {
            timeOutValue = this.rootElement.getElementsByTagName("session-timeout").item(0).getChildNodes().item(0).getNodeValue();
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception while fetching session settings ", (Throwable)var3);
      }

      return timeOutValue;
   }

   public void createSSLConnector(String httpsPort, String keystoreFile, String keystorePass, String keystoreType) {
      try {
         JSONObject conRow = new JSONObject();
         conRow.put("port", httpsPort);
         conRow.put("keystoreFile", keystoreFile);
         conRow.put("keystorePass", keystorePass);
         if (keystoreType != null) {
            conRow.put("keystoreType", keystoreType);
         }

         conRow.put("name", "SSL");
         conRow.put("maxThreads", "150");
         conRow.put("minSpareThreads", "25");
         conRow.put("maxSpareThreads", "75");
         conRow.put("enableLookups", "false");
         conRow.put("disableUploadTimeout", "true");
         conRow.put("acceptCount", "100");
         conRow.put("debug", "0");
         conRow.put("scheme", "https");
         conRow.put("secure", "true");
         conRow.put("relaxedQueryChars", "\\");
         conRow.put("clientAuth", SmartCardHandler.isSmartCardEnabled() ? "want" : "false");
         conRow.put("SSLEnabled", "true");
         conRow.put("sslProtocol", "TLS");
         conRow.put("sslEnabledProtocols", SSLConstants.isFIPSModeEnabled ? "TLSv1.2" : "TLSv1,TLSv1.1,TLSv1.2");
         conRow.put("ciphers", getProductCiphers());
         this.updateProductSpecificConnectionSettings(conRow);
         this.createRow("Service", "Connector", conRow);
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception while creating ssl connector ", (Throwable)var6);
      }

      this.writeToFile();
   }

   public static String getProductProtocols() {
      List<String> cipherList = ConnectionHandler.getProductProtocolNames();
      if (!cipherList.isEmpty()) {
         return String.join(",", cipherList);
      } else {
         return !CommonUtil.isFIPSModeEnabled() ? "TLSv1,TLSv1.1,TLSv1.2" : "TLSv1.2";
      }
   }

   public static String getProductCiphers() {
      Persistence persistence = DBHandler.getPersistenceObject(new boolean[0]);
      StringBuilder ciphers = new StringBuilder();

      try {
         Criteria criteria = null;
         if (CommonUtil.isFIPSModeEnabled()) {
            criteria = new Criteria(Column.getColumn("ADSCipherSuites", "IS_FIPS_COMPLIANT"), true, 0);
         }

         DataObject dataObject = persistence.get("ADSCipherSuites", criteria);
         Iterator it = dataObject.getRows("ADSCipherSuites");

         while (it.hasNext()) {
            ciphers.append(((Row)it.next()).get("CIPHER_NAME"));
            ciphers.append(",");
         }
      } catch (DataAccessException var5) {
         logger.log(Level.INFO, "Exception while getting cipher suites, returning default ciphers", (Throwable)var5);
      }

      if (ciphers.length() > 1) {
         ciphers.deleteCharAt(ciphers.length() - 1);
      } else if (CommonUtil.isFIPSModeEnabled()) {
         ciphers.append(
            "TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA256,TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA,TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA,TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256,TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256,TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384,TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384"
         );
      } else {
         ciphers.append(
            "TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA256,TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA,TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA384,TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA,TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256,TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256,TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384,TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384"
         );
      }

      return ciphers.toString();
   }

   public Element getRootElement() {
      return this.rootElement;
   }

   public void updateProductSpecificConnectionSettings(JSONObject conRow) {
      try {
         ProductDataProvider dataProvider = ADSObjectBuilder.getInstance().getProductDataProviderImpl();
         dataProvider.updateConnectionRow(conRow);
      } catch (Exception var3) {
         logger.info("Exception while setting product specific connection settings - " + var3);
      }
   }

   public HashMap<String, String> getSafeResponseHeaders(String parentElement, String matchAttribute, String matchValue) {
      HashMap<String, String> hMap = new HashMap<>();
      if (this.rootElement == null) {
         return hMap;
      } else {
         try {
            NodeList secureHeaders = this.rootElement.getElementsByTagName(parentElement);

            for (int i = 0; i < secureHeaders.getLength(); i++) {
               Node node = secureHeaders.item(i);
               NodeList headers = node.getChildNodes();

               for (int j = 0; j < headers.getLength(); j++) {
                  Node item = headers.item(j);
                  if (item.getNodeType() == 1) {
                     Element element = (Element)item;
                     String name = element.getAttribute(matchAttribute);
                     String value = element.getAttribute(matchValue);
                     hMap.put(name, value);
                  }
               }
            }
         } catch (Exception var14) {
            logger.info("Exception while fetching responseHeaders - " + var14);
         }

         return hMap;
      }
   }

   public boolean setSafeResponseHeaders(String parentElement, String matchHeaderName, String headerName, String matchHeaderValue, String headerValue) {
      boolean result = false;

      try {
         NodeList secureHeaders = this.rootElement.getElementsByTagName(parentElement);

         for (int i = 0; i < secureHeaders.getLength(); i++) {
            Node node = secureHeaders.item(i);
            NodeList headers = node.getChildNodes();

            for (int j = 0; j < headers.getLength(); j++) {
               Node item = headers.item(j);
               if (item.getNodeType() == 1) {
                  Element element = (Element)item;
                  String name = element.getAttribute(matchHeaderName);
                  if (name.equalsIgnoreCase(headerName)) {
                     element.setAttribute(matchHeaderValue, headerValue);
                     result = true;
                  }
               }
            }
         }
      } catch (Exception var15) {
         logger.info("Exception while updating responseHeaders - " + var15);
      }

      return result;
   }

   public List<String> getChangeDBClasspath() {
      List<String> classpath = new ArrayList<>();
      NodeList nlist = this.rootElement.getElementsByTagName("Process");

      for (int j = 0; j < nlist.getLength(); j++) {
         Node nl = nlist.item(j);
         if (((Element)nl).getAttribute("name").equals("Migration")) {
            NodeList clist = ((Element)nl).getElementsByTagName("classpath");

            for (int k = 0; k < clist.getLength(); k++) {
               Node cl = clist.item(k);
               classpath.add(cl.getTextContent());
            }
         }
      }

      return classpath;
   }
}
