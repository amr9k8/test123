package com.manageengine.adssp.server.admin;

import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.start.StartupUtil;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.common.ssl.ADSURLConnection;
import com.manageengine.ads.fw.proxy.ProxyHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import java.io.BufferedReader;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.DocumentType;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class ConnectionHandler {
   private static Logger logger = Logger.getLogger(ConnectionHandler.class.getName());
   private static final String[] PROXY_PARAMS = new String[]{"SERVER_NAME", "PORT", "USER_NAME", "PASSWORD"};
   public static final String HOST = "HOST";
   public static final String PORT = "PORT";
   public static final String PROTOCOL = "PROTOCOL";
   public static final String CONTEXT = "CONTEXT";
   public static final String PRODUCT_NAME = "PRODUCT_NAME";

   public static JSONObject getProxySettings() {
      JSONObject json = new JSONObject();

      try {
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSProxySettings", (Criteria)null);
         if (!obj.isEmpty()) {
            Row r = obj.getRow("ADSProxySettings");

            for (String key : PROXY_PARAMS) {
               String rowValue = (String)r.get(key);
               json.put(key, rowValue != null ? rowValue : "");
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception while getting proxy details from DB");
      }

      return json;
   }

   public static void updateProxySettings(JSONObject proxySettings) throws Exception {
      if (proxySettings.getBoolean("IS_ENABLED")) {
         ProxyHandler.testConnection(proxySettings);
      }

      ProxyHandler.setProxySettings(proxySettings, new boolean[0]);
   }

   public static Boolean getDefaultClientSettings() {
      Properties props = StartupUtil.getProperties("../conf/client_params.conf");
      String launchBrowser = props.getProperty("LAUNCH_BROWSER_CLIENT");
      return launchBrowser == null || !launchBrowser.equalsIgnoreCase("false");
   }

   public static void setDefaultClientSettings(Boolean launchDefaultBrowser) {
      Properties props = new Properties();
      props.setProperty("LAUNCH_BROWSER_CLIENT", launchDefaultBrowser.toString());
      StartupUtil.storeProperties(props, "../conf/client_params.conf");
   }

   public static Boolean isStartServerOnBootup() throws Exception {
      String startServerOnBootup = null;

      try {
         try {
            String startupType = ADHandler.getServiceStartupType("ADSelfServicePlus");
            logger.log(Level.INFO, "Service startup type retrieved using native call is: " + startupType);
            startServerOnBootup = startupType != null && startupType.equalsIgnoreCase("Manual") ? "false" : "true";
         } catch (Exception var2) {
            logger.log(Level.WARNING, "Caught exception while getting service startup type from the native.", (Throwable)var2);
         }

         String startUpTypeFromDB = ADSMPersUtil.getSyMParameter("START_SERVER_ON_BOOTUP");
         if (startServerOnBootup == null && startUpTypeFromDB != null) {
            startServerOnBootup = startUpTypeFromDB;
         }

         if (startServerOnBootup == null) {
            startServerOnBootup = "true";
         }

         if (startUpTypeFromDB == null || !startUpTypeFromDB.equalsIgnoreCase(startServerOnBootup)) {
            ADSMPersUtil.updateSyMParameter("START_SERVER_ON_BOOTUP", startServerOnBootup);
         }
      } catch (Exception var3) {
         throw var3;
      }

      return Boolean.parseBoolean(startServerOnBootup);
   }

   public static void setServerStartOnBoot(boolean bool) throws Exception {
      String startupType = bool ? "Automatic" : "Manual";
      logger.log(Level.INFO, "Going to change the startup type of service: ADSelfServicePlus to: " + startupType);
      ADHandler.setServiceStartupType("ADSelfServicePlus", bool);
      ADSMPersUtil.updateSyMParameter("START_SERVER_ON_BOOTUP", String.valueOf(bool));
   }

   public static Properties getAddOnRow(String productName) {
      Properties p = null;

      try {
         JSONObject integratedProducts = JumpToHandler.getProductSettings(productName);
         Iterator it = integratedProducts.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            JSONObject settings = integratedProducts.getJSONObject(key);
            if (settings.has("IS_INTEGRATED")) {
               p = new Properties();
               p.put("HOST", settings.optString("HOST", null));
               p.put("PORT", settings.getInt("PORT"));
               p.put("PROTOCOL", settings.optString("PROTOCOL", null));
               p.put("productName", settings.optString("PRODUCT_NAME", null));
               p.put("CONTEXT", settings.optString("CONTEXT", null));
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return p;
   }

   public static boolean addProductDetails(String productName, Properties prop) throws Exception {
      boolean status = false;

      try {
         Long productId = productName != null ? CommonUtil.getProductId(productName) : null;
         if (productId != null) {
            JSONObject productSettings = new JSONObject();
            productSettings.put("PRODUCT_ID", productId);
            productSettings.put("PROTOCOL", prop.getProperty("PROTOCOL").toLowerCase());
            productSettings.put("HOST", prop.getProperty("HOST"));
            productSettings.put("PORT", (Integer)prop.get("PORT"));
            if (prop.get("CONTEXT") != null) {
               productSettings.put("CONTEXT", prop.get("CONTEXT"));
            }

            productSettings.put("INTEGRATED_PRODUCT_NAME", CommonUtil.getProductName());
            Boolean isAccessUrl = (Boolean)(prop.containsKey("IS_ACCESS_URL") ? prop.get("IS_ACCESS_URL") : false);
            if ("ManageEngine ADSelfService Plus".equalsIgnoreCase(productName) || JumpToHandler.testConnection(productSettings, false)) {
               if (productName.equalsIgnoreCase("ManageEngine ServiceDesk Plus")) {
                  if (!prop.getProperty("TECHNICIAN_KEY").equalsIgnoreCase("") && !testSDPConnection(productSettings, prop.getProperty("TECHNICIAN_KEY"))) {
                     status = false;
                  } else {
                     JumpToHandler.removeSettings(productName);
                     JumpToHandler.addSettings(productSettings);
                     if (!prop.getProperty("TECHNICIAN_KEY").equalsIgnoreCase("")) {
                        CommonUtil.setProductParamValue(productId.toString(), "TECHNICIAN_KEY", prop.getProperty("TECHNICIAN_KEY"));
                     }

                     status = true;
                  }
               } else {
                  JSONObject versionDetails = new JSONObject();

                  try {
                     if (!isAccessUrl) {
                        StringBuilder url = new StringBuilder(productSettings.optString("PROTOCOL", null))
                           .append("://")
                           .append(productSettings.optString("HOST", null))
                           .append(":")
                           .append(productSettings.optString("PORT", null))
                           .append(productSettings.optString("CONTEXT") + "/servlet/GetProductVersion");
                        versionDetails = new JSONObject(RestAPIUtil.getConnectionResult(url.toString(), ""));
                     }
                  } catch (Exception var8) {
                     var8.printStackTrace();
                  }

                  if (isAccessUrl || versionDetails.has("PRODUCT_NAME") && versionDetails.optString("PRODUCT_NAME", null).equalsIgnoreCase(productName)) {
                     JumpToHandler.updateSettings(productSettings);
                     status = true;
                  }
               }
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
         if (var9.getMessage().toLowerCase().contains("key_not_found")) {
            throw new Exception(var9.getMessage());
         }

         if (var9.getMessage().toLowerCase().contains("access_denied")) {
            throw new Exception(var9.getMessage());
         }

         if (var9.getMessage().toLowerCase().contains("connect_refused")) {
            throw new Exception("adssp.admin.connection.conenction_refused");
         }
      }

      return status;
   }

   public static boolean testSDPConnection(JSONObject productSettings, String technicianKey) throws Exception {
      try {
         Properties prop = new Properties();
         String url = CommonUtil.constructURL(productSettings).toString();
         prop.setProperty("URLSTRING", url);
         prop.setProperty("TECHNICIAN_KEY", technicianKey);
         prop.setProperty("REQUEST_METHOD", "GET");
         Properties resultProp = callSDPAPI(prop);
         if (resultProp.getProperty("MESSAGE").equalsIgnoreCase("failed") && resultProp.getProperty("MESSAGE").equals("")) {
            return false;
         } else {
            String status = resultProp.getProperty("STATUS");
            if (status.equalsIgnoreCase("success")) {
               String result = resultProp.getProperty("MESSAGE");
               JSONObject jsonResult = new JSONObject(result);
               jsonResult = jsonResult.getJSONArray("response_status").getJSONObject(0);
               if (jsonResult.optString("status", null).equalsIgnoreCase("success")) {
                  return true;
               } else {
                  throw new Exception(jsonResult.optString("message", null));
               }
            } else {
               return false;
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
         if (var8.getMessage().toLowerCase().contains("authentication failed")) {
            throw new Exception("adssp.admin.connection.api_key_not_found");
         } else if (var8.getMessage().contains("Technician does not have permissions to view requests")) {
            throw new Exception("adssp.admin.connection.api_key_access_denied");
         } else {
            return false;
         }
      }
   }

   public static Properties callSDPAPI(Properties prop) {
      Properties resultProp = new Properties();
      HttpURLConnection conn = null;
      BufferedReader rd = null;
      OutputStreamWriter wr = null;

      Properties var18;
      try {
         Long productId = CommonUtil.getProductId("ManageEngine ServiceDesk Plus");
         JSONObject productJSON = JumpToHandler.getProductSettings("ManageEngine ServiceDesk Plus");
         Iterator<?> keys = productJSON.keys();
         String prorityId = "";

         while (keys.hasNext()) {
            prorityId = (String)keys.next();
         }

         String technicianKey = CommonUtil.getProductParamValue(productId, "TECHNICIAN_KEY");
         if (prop.get("TECHNICIAN_KEY") != null) {
            technicianKey = prop.getProperty("TECHNICIAN_KEY");
         }

         if (productJSON.length() == 0 && prop.get("URLSTRING") == null || technicianKey == null) {
            logger.log(Level.INFO, "Service Desk Plus not configured");
            resultProp.setProperty("STATUS", "failed");
            resultProp.setProperty("MESSAGE", "adssp.reports.sdp_not_configured");
            return resultProp;
         }

         String sdpUrl = prop.getProperty("URL");
         if (sdpUrl == null) {
            sdpUrl = "/api/v3/requests";
         }

         String urlString = "";
         if (prop.get("URLSTRING") != null) {
            urlString = prop.getProperty("URLSTRING") + "/api/v3/requests";
         } else {
            JSONObject productSettings = productJSON.getJSONObject(prorityId);
            urlString = productSettings.get("PROTOCOL") + "://" + productSettings.get("HOST") + ":" + productSettings.get("PORT") + sdpUrl;
         }

         URL url = new URL(
            urlString + (prop.getProperty("mailText") != null ? "?input_data=+" + URLEncoder.encode(String.valueOf(prop.getProperty("mailText"))) : "")
         );

         try {
            conn = ADSURLConnection.openADSURLGetConnection(url);
            conn.setRequestMethod(prop.getProperty("REQUEST_METHOD"));
            conn.setRequestProperty("TECHNICIAN_KEY", technicianKey);
            conn.setDoInput(true);
            conn.setUseCaches(false);
         } catch (Exception var23) {
            var23.printStackTrace();
            resultProp.setProperty("STATUS", "failed");
            resultProp.setProperty("MESSAGE", "adssp.reports.unable_to_connect_sdp");
            return resultProp;
         }

         int responseCode = conn.getResponseCode();
         logger.log(Level.INFO, "response code:" + responseCode);
         InputStream isr = responseCode >= 200 && responseCode < 300 ? conn.getInputStream() : conn.getErrorStream();
         rd = new BufferedReader(new InputStreamReader(isr));
         StringBuilder result = new StringBuilder("");

         String line;
         while ((line = rd.readLine()) != null) {
            result.append(line);
         }

         String response = result.toString();
         logger.log(Level.INFO, "response:" + response);
         if (responseCode != 200 && responseCode != 201) {
            resultProp.setProperty("STATUS", "failed");
            resultProp.setProperty("MESSAGE", result.toString());
            return resultProp;
         }

         resultProp.setProperty("STATUS", "success");
         resultProp.setProperty("MESSAGE", result.toString());
         var18 = resultProp;
      } catch (Exception var24) {
         var24.printStackTrace();
         resultProp.setProperty("STATUS", "failed");
         resultProp.setProperty("MESSAGE", "");
         return resultProp;
      } finally {
         com.manageengine.adssp.server.util.CommonUtil.closeResources(rd, wr);
      }

      return var18;
   }

   public static void updateConcurrentLogin(boolean status) {
      ADSMPersUtil.updateSyMParameter("DENY_CONCURRENT_LOGIN", status ? "true" : "false");
   }

   public static void closeAllSession() {
      try {
         UpdateQuery s = new UpdateQueryImpl("AaaAccSession");
         s.setUpdateColumn("STATUS", "CLOSED");
         CommonUtil.getPersistence(new boolean[0]).update(s);
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }

   public static void addDiscardFacades(String file) {
      try {
         logger.log(Level.INFO, "::addDiscardFacades() - going to add DiscardFacades ::");
         DocumentBuilderFactory documentFactory = DocumentBuilderFactory.newInstance();
         DocumentBuilder documentBuilder = documentFactory.newDocumentBuilder();
         Document document = documentBuilder.parse(file);
         NodeList connectors = document.getElementsByTagName("Connector");

         for (int i = 0; i < connectors.getLength(); i++) {
            Element connector = (Element)connectors.item(i);
            if (!connector.hasAttribute("discardFacades")) {
               connector.setAttribute("discardFacades", "false");
            }
         }

         TransformerFactory fac = TransformerFactory.newInstance();
         fac.setAttribute("indent-number", 4);
         Transformer trans = fac.newTransformer();
         fac.setAttribute("indent-number", 4);
         trans.setOutputProperty("indent", "yes");
         trans.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");
         DocumentType documentType = document.getDoctype();
         if (documentType != null) {
            trans.setOutputProperty("doctype-public", documentType.getPublicId());
            trans.setOutputProperty("doctype-system", documentType.getSystemId());
         }

         DOMSource domSource = new DOMSource(document.getDocumentElement());
         FileWriter writer = new FileWriter(file);
         StreamResult streamResult = new StreamResult(writer);
         trans.transform(domSource, streamResult);
         writer.flush();
         writer.close();
         logger.log(Level.INFO, "::addDiscardFacades() - DiscardFacades added successfully::");
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception updatePolicyNotificationsProps error..." + var11.getMessage());
      }
   }
}
