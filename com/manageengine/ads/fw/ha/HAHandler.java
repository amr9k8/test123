package com.manageengine.ads.fw.ha;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.ConsoleOut;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.StandAlonePersistence;
import com.adventnet.tools.prevalent.Wield;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import com.manageengine.ads.fw.util.jumpto.JumpToHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.io.FileInputStream;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class HAHandler extends HAConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static Hashtable credentialHash = new Hashtable();
   public static ExecutorService hALicenseInvokeThread = Executors.newFixedThreadPool(1);

   public static boolean isHAEnabled() {
      try {
         File mssp = new File(getFilePath(HA_MSSP));
         if (mssp.exists()) {
            DocumentBuilderFactory docBF = DocumentBuilderFactory.newInstance();
            DocumentBuilder docB = docBF.newDocumentBuilder();
            Document doc = docB.parse(mssp);
            NodeList nodeList = doc.getElementsByTagName("ModuleStartStopProcessor");

            for (int i = 0; i < nodeList.getLength(); i++) {
               Node processNode = nodeList.item(i).getAttributes().getNamedItem("PROCESSOR_NAME");
               if (processNode != null && processNode.getNodeValue().equalsIgnoreCase("FOS")) {
                  return true;
               }
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in HAHandler.isHAEnabled() ->" + var7.getMessage());
      }

      return false;
   }

   public static boolean isHAEnabled(String productName) {
      boolean isEnabled = false;

      try {
         JSONObject settings = getSettings(productName);
         return Boolean.parseBoolean(settings.optString("STATUS", null));
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in HAHandler.isHAEnabled() ->" + var3.getMessage());
         return isEnabled;
      }
   }

   public static boolean isMasterServer() {
      return "MASTER".equalsIgnoreCase(getHAServerType());
   }

   public static String getHAServerType() {
      String haServer = "MASTER";
      if (isHAEnabled()) {
         FileInputStream fosFileStream = null;

         try {
            File fosFile = new File(getFilePath(HA_FOS));
            if (fosFile.exists()) {
               Properties fosConf = new Properties();
               fosFileStream = new FileInputStream(new File(getFilePath(HA_FOS)));
               fosConf.load(fosFileStream);
               haServer = fosConf.getProperty("ha.server");
            }
         } catch (Exception var12) {
            logger.log(Level.SEVERE, "Exception in HAHandler.getHAServerType() ->" + var12.getMessage());
         } finally {
            if (fosFileStream != null) {
               try {
                  fosFileStream.close();
               } catch (Exception var11) {
                  var11.printStackTrace();
               }
            }
         }
      }

      return haServer;
   }

   public static String getVirtualHostName(String productName) throws Exception {
      String publicIp = null;
      JSONObject settings = getSettings(productName);
      publicIp = settings.optString("VIRTUAL_HOST_NAME", null);
      if (publicIp == null || "".equalsIgnoreCase(publicIp.trim())) {
         publicIp = settings.optString("PUBLIC_IP", null);
      }

      return publicIp;
   }

   public static String getPublicIp(String productName) throws Exception {
      JSONObject settings = getSettings(productName);
      return settings.optString("PUBLIC_IP", null);
   }

   public static boolean isPublicIpUsed(String publicIp) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSHAConfiguration", "PUBLIC_IP"), publicIp, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSHAConfiguration", c);
         return !dataObject.isEmpty() ? true : ADSNativeHandler.pingIP(publicIp);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in HAHandler.isPublicIpUsed() -> " + var3);
         return false;
      }
   }

   public static JSONObject getSettings(String productName) throws Exception {
      JSONObject settings = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSHAConfiguration", "PRODUCT_ID"), CommonUtil.getProductId(productName), 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSHAConfiguration", c);
         settings.put("HA_PRODUCT", productName);
         settings.put("HA_MASTER_STATE", getMasterNodeStatus());
         settings.put("HA_SLAVE_STATE", getSlaveNodeStatus());
         if (dataObject.isEmpty()) {
            settings.put("STATUS", "false");
         } else {
            settings.put("STATUS", "true");
            Row r = dataObject.getFirstRow("ADSHAConfiguration");
            String userName = (String)r.get("USERNAME");
            settings.put("CONFIG_ID", (Long)r.get("CONFIG_ID"));
            settings.put("PRODUCT_ID", (Long)r.get("PRODUCT_ID"));
            settings.put("MASTER_SERVER_NAME", (String)r.get("MASTER_SERVER_NAME"));
            settings.put("SLAVE_SERVER_NAME", (String)r.get("SLAVE_SERVER_NAME"));
            settings.put("PUBLIC_IP", (String)r.get("PUBLIC_IP"));
            settings.put("VIRTUAL_HOST_NAME", (String)r.get("VIRTUAL_HOST_NAME"));
            settings.put("COMMON_DB_NAME", (String)r.get("COMMON_DB_NAME"));
            if (userName != null && !userName.equals("")) {
               settings.put("USERNAME", (String)r.get("USERNAME"));
               settings.put("PASSWORD", (String)r.get("PASSWORD"));
            } else {
               String username = (String)credentialHash.get("USERNAME");
               String password = (String)credentialHash.get("PASSWORD");
               if (!StringUtil.isNullOrEmpty(username)) {
                  settings.put("USERNAME", username);
               }

               if (!StringUtil.isNullOrEmpty(password)) {
                  settings.put("PASSWORD", password);
               }
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
         logger.log(Level.SEVERE, var8.getMessage());
      }

      return settings;
   }

   public static JSONObject saveSettings(JSONObject settings) {
      DataObject dataObject = null;
      JSONObject statusMsg = new JSONObject();

      try {
         if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
            statusMsg.put("eSTATUS", "ads.cluster.ha_not_supported");
            return statusMsg;
         }

         String productName = settings.optString("HA_PRODUCT", null);
         Long productId = CommonUtil.getProductId(productName);
         settings.put("PRODUCT_ID", productId);
         settings.put("USED_PUBLIC_IPS", getUsedPublicIps());
         Criteria c = new Criteria(Column.getColumn("ADSHAConfiguration", "PRODUCT_ID"), productId, 0);
         dataObject = CommonUtil.getPersistence().get("ADSHAConfiguration", c);
         String status = (String)settings.get("STATUS");
         if ("false".equalsIgnoreCase(status)) {
            if (!dataObject.isEmpty()) {
               statusMsg = HAClusterHandler.disableCluster(settings);
               if (statusMsg.optString("CLUSTER_STATUS").equalsIgnoreCase("success")) {
                  if (CommonUtil.isProductIntegrated() && !CommonUtil.isParentProduct()) {
                     HAClusterHandler.notifyParent(settings, false);
                  }

                  if (!productName.equalsIgnoreCase(CommonUtil.getProductName())) {
                     HAClusterHandler.removeHASettings(settings);
                  }

                  statusMsg = HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_settings_disabled");
                  removeHASettings(productName);
               } else {
                  statusMsg = HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_settings_not_disabled");
               }
            } else {
               statusMsg = HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_settings_already_disabled");
            }
         } else if (dataObject.isEmpty()) {
            statusMsg = HAClusterHandler.enableCluster(settings);
            if (!statusMsg.optString("CLUSTER_STATUS").equalsIgnoreCase("error")) {
               updateHASettings(settings);
               if (CommonUtil.isProductIntegrated() && !CommonUtil.isParentProduct() && isMasterServer()) {
                  HAClusterHandler.notifyParent(settings, true);
               }

               if (!productName.equalsIgnoreCase(CommonUtil.getProductName())) {
                  HAClusterHandler.updateHASettings(settings);
               }

               HAClusterHandler.storeAuthKey(settings);
               credentialHash.clear();
               statusMsg = HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_settings_configured");
            } else {
               statusMsg = HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_settings_not_configured");
            }
         } else {
            statusMsg = HAErrorHandler.getStatusMsg(statusMsg, "ads_admin_product_settings_ha_settings_already_configured");
         }
      } catch (Exception var7) {
         var7.printStackTrace();
         statusMsg = HAErrorHandler.getStatusMsg(null, "ads_admin_product_settings_ha_exception");
         logger.log(Level.SEVERE, var7.getMessage());
      }

      return statusMsg;
   }

   public static void updateHASettings(JSONObject settings) throws Exception {
      Row r = null;
      boolean isUpdate = false;
      DataObject dataObject = null;
      Long productId = CommonUtil.getProductId(settings.optString("HA_PRODUCT", null));
      Criteria c = new Criteria(Column.getColumn("ADSHAConfiguration", "PRODUCT_ID"), productId, 0);
      dataObject = CommonUtil.getPersistence().get("ADSHAConfiguration", c);
      if (dataObject.isEmpty()) {
         dataObject = CommonUtil.getPersistence().constructDataObject();
         r = new Row("ADSHAConfiguration");
      } else {
         isUpdate = true;
         r = dataObject.getFirstRow("ADSHAConfiguration");
      }

      r.set("PRODUCT_ID", productId);
      r.set("MASTER_SERVER_NAME", (String)settings.get("MASTER_SERVER_NAME"));
      r.set("SLAVE_SERVER_NAME", (String)settings.get("SLAVE_SERVER_NAME"));
      r.set("PUBLIC_IP", (String)settings.get("PUBLIC_IP"));
      if (!FeatureUtil.isFeatureEnabled(productId, "ENABLE_SECURE_HA")) {
         r.set("USERNAME", settings.optString("MASTER_ADMIN_NAME", settings.optString("USERNAME")));
         r.set("PASSWORD", settings.optString("MASTER_ADMIN_PASSWORD", settings.optString("PASSWORD")));
      } else {
         credentialHash.put("USERNAME", settings.optString("MASTER_ADMIN_NAME", settings.optString("USERNAME")));
         credentialHash.put("PASSWORD", settings.optString("MASTER_ADMIN_PASSWORD", settings.optString("PASSWORD")));
      }

      if (settings.has("VIRTUAL_HOST_NAME")) {
         r.set("VIRTUAL_HOST_NAME", (String)settings.get("VIRTUAL_HOST_NAME"));
      }

      if (settings.has("DB_CONF")) {
         JSONObject dbConf = settings.getJSONObject("DB_CONF");
         r.set("COMMON_DB_NAME", dbConf.optString("DB_TYPE", null));
      }

      if (isUpdate) {
         dataObject.updateRow(r);
         CommonUtil.getPersistence().update(dataObject);
      } else {
         dataObject.addRow(r);
         CommonUtil.getPersistence().add(dataObject);
      }
   }

   public static void removeHASettings(String productName) throws Exception {
      Long productId = CommonUtil.getProductId(productName);
      Criteria c = new Criteria(Column.getColumn("ADSHAConfiguration", "PRODUCT_ID"), productId, 0);
      DataObject dataObject = CommonUtil.getPersistence().get("ADSHAConfiguration", c);
      if (!dataObject.isEmpty()) {
         dataObject.deleteRows("ADSHAConfiguration", c);
         CommonUtil.getPersistence().update(dataObject);
      }
   }

   public static void flushFOSNodeDetails() {
      try {
         DataObject dataObject = CommonUtil.getPersistence().get("FOSNodeDetails", (Criteria)null);
         dataObject.deleteRows("FOSNodeDetails", (Criteria)null);
         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var1) {
         logger.log(Level.SEVERE, var1.getMessage());
      }
   }

   public static void restoreHASetup() {
      try {
         stopDBChange();
         String productName = CommonUtil.getProductName();
         JSONObject settings = getSettings(productName);
         if (isHAEnabled()) {
            XMLHandler serverXml = new XMLHandler("server.xml");
            JSONObject serverSettings = serverXml.getConnectionSettings();
            String protocol = "TRUE".equalsIgnoreCase(serverSettings.optString("SSL", null)) ? "https" : "http";
            int port = Integer.parseInt(
               "TRUE".equalsIgnoreCase(serverSettings.optString("SSL", null))
                  ? serverSettings.optString("HTTPS", null)
                  : serverSettings.optString("HTTP", null)
            );
            settings.put("MASTER_SERVER_PROTOCOL", protocol);
            settings.put("MASTER_SERVER_PORT", port);
            settings.put("SLAVE_SERVER_PROTOCOL", protocol);
            settings.put("SLAVE_SERVER_PORT", port);
            settings.put("SERVER_CONTEXT_PATH", getContextPathValue(null));
            String haServer = getHAServerType();
            if (settings.optString("STATUS").equalsIgnoreCase("false")) {
               HAClusterUtil.deleteCluster(haServer, settings);
               flushFOSNodeDetails();
            } else if (haServer.equalsIgnoreCase("MASTER") && HAClusterHandler.isServerUp("SLAVE", settings)) {
               HAClusterHandler.isServerUp("MASTER", settings);
               settings.put("RESTART_SLAVE", true);
               HAClusterHandler.restartServer(settings);
            }

            hALicenseInvokeThread.execute(new Runnable() {
               @Override
               public void run() {
                  try {
                     Wield wield = Wield.getInstance();
                     wield.reloadXmlFile();
                     wield.validateInvoke(wield.getProductName());
                  } catch (Exception var2) {
                     var2.printStackTrace();
                  }
               }
            });
            JSONObject fosDetails = new JSONObject();
            fosDetails.put("http.poll.protocol", protocol.toUpperCase());
            fosDetails.put("http.poll.connectorport", port);
            CommonUtil.updateProperties(getFilePath(HA_FOS), fosDetails);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in HAHandler.restoreHASetup() -> " + var8);
      }
   }

   public static JSONArray getIntegratedProducts() throws Exception {
      JSONArray haProducts = new JSONArray();
      JSONObject productDetails = JumpToHandler.getProductSettingsWOP();
      Iterator it = productDetails.keys();
      ArrayList<Long> priority = new ArrayList<>();

      while (it.hasNext()) {
         String key = (String)it.next();
         JSONObject product = productDetails.getJSONObject(key);
         if (product.has("IS_INTEGRATED") && product.getBoolean("IS_INTEGRATED")) {
            priority.add(Long.parseLong(key));
         }
      }

      if (priority.size() > 0) {
         Collections.sort(priority);

         for (Long pId : priority) {
            haProducts.put(productDetails.getJSONObject(pId.toString()));
         }
      }

      return haProducts;
   }

   public static JSONObject getFileReplicationSettings() {
      JSONObject fileRep = new JSONObject();

      try {
         DataObject dataObject = CommonUtil.getPersistence().get("ADSHAFileReplication", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("ADSHAFileReplication");

            for (String col : r.getColumns()) {
               fileRep.put(col, r.get(col));
            }
         } else {
            fileRep.put("IS_REPLICATION_ENABLED", false);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in HAHandler.getFileReplicationSettings() -> " + var6);
      }

      return fileRep;
   }

   public static JSONArray getUsedPublicIps() {
      JSONArray publicIpList = new JSONArray();

      try {
         DataObject dataObject = CommonUtil.getPersistence().get("ADSHAConfiguration", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("ADSHAConfiguration");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               publicIpList.put((String)r.get("PUBLIC_IP"));
            }
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in HAHandler.getUsedPublicIps() -> " + var4);
      }

      return publicIpList;
   }

   public static Long getProductId() {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSProducts", "PRODUCT_NAME"), CommonUtil.getProductName(), 0);
         DataObject dataObject = DataAccess.get("ADSProducts", c);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("ADSProducts");
            return (Long)r.get("PRODUCT_ID");
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return 0L;
   }

   public static void startDBChange() {
      try {
         DataObject dataObject = DataAccess.constructDataObject();
         Row r = new Row("ADSProductParams");
         r.set("PRODUCT_ID", getProductId());
         r.set("PARAM_NAME", "HA_DB_CHANGE_OWNER");
         r.set("PARAM_VALUE", getHAServerType());
         dataObject.addRow(r);
         DataAccess.update(dataObject);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static void stopDBChange() {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSProductParams", "PARAM_NAME"), "HA_DB_CHANGE_OWNER", 0);
         c = c.and(new Criteria(Column.getColumn("ADSProductParams", "PRODUCT_ID"), getProductId(), 0));
         DataAccess.delete(c);
      } catch (Exception var1) {
         logger.log(Level.INFO, "Unable to delete the HA_DB_CHANGE_OWNER Param : " + var1.getMessage());
      }
   }

   public static boolean canMakeDBChange() {
      String dbChangeOwner = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSProductParams", "PARAM_NAME"), "HA_DB_CHANGE_OWNER", 0);
         c = c.and(new Criteria(Column.getColumn("ADSProductParams", "PRODUCT_ID"), getProductId(), 0));
         DataObject dataObject = DataAccess.get("ADSProductParams", c);
         if (!dataObject.isEmpty()) {
            dbChangeOwner = (String)dataObject.getRow("ADSProductParams").get("PARAM_VALUE");
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      if (dbChangeOwner == null) {
         Properties otherNodeDetails = getOtherNodeDetails();
         if (otherNodeDetails != null) {
            int buildNumber = Integer.parseInt(CommonUtil.getBuildNumber());
            int otherNodeBuildNumber = Integer.parseInt(otherNodeDetails.getProperty("NODE_BUILD_NUMBER"));
            if (otherNodeBuildNumber > buildNumber) {
               return false;
            }
         }

         return true;
      } else {
         return getHAServerType().equalsIgnoreCase(dbChangeOwner);
      }
   }

   public static Properties getOtherNodeDetails() {
      Properties otherNode = null;

      try {
         DataObject nodeDetails = DataAccess.get("FOSNodeDetails", (Criteria)null);
         if (!nodeDetails.isEmpty()) {
            Iterator it = nodeDetails.getRows("FOSNodeDetails");

            while (it.hasNext()) {
               Row node = (Row)it.next();
               String nodeIp = (String)node.get("IP");
               String nodeStatus = (String)node.get("STATUS");
               if (!CommonUtil.isSameHost(nodeIp)) {
                  otherNode = new Properties();
                  otherNode.setProperty("NODE_IP", nodeIp);
                  otherNode.setProperty("NODE_STATUS", nodeStatus);
                  otherNode.setProperty("NODE_BUILD_NUMBER", node.get("BUILD_NUMBER").toString());
                  return otherNode;
               }
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return otherNode;
   }

   public static String getServerURL(String productName, String server) {
      StringBuilder serverURL = null;

      try {
         JSONObject HASettings = getSettings(productName);
         if (server.equals("MASTER_SERVER")) {
            if (CommonUtil.isSameProduct(productName)) {
               JSONObject serverDetails = CommonUtil.getServerDetails();
               String hostName = HASettings.has("MASTER_SERVER_NAME") ? HASettings.getString("MASTER_SERVER_NAME") : serverDetails.getString("HOST_NAME");
               serverURL = CommonUtil.constructURL(serverDetails.getString("PROTOCOL"), hostName, Integer.parseInt(serverDetails.getString("PORT")));
            } else {
               JSONObject integratedProductDetail = CommonUtil.getADSProductDetails(productName);
               String hostName = HASettings.has("MASTER_SERVER_NAME") ? HASettings.getString("MASTER_SERVER_NAME") : integratedProductDetail.getString("HOST");
               serverURL = CommonUtil.constructURL(integratedProductDetail.getString("PROTOCOL"), hostName, integratedProductDetail.getInt("PORT"));
            }
         } else if (server.equals("SLAVE_SERVER")) {
            if (CommonUtil.isSameProduct(productName)) {
               JSONObject serverDetails = CommonUtil.getServerDetails();
               serverURL = CommonUtil.constructURL(
                  serverDetails.getString("PROTOCOL"), HASettings.getString("SLAVE_SERVER_NAME"), Integer.parseInt(serverDetails.getString("PORT"))
               );
            } else {
               JSONObject integratedProductDetail = CommonUtil.getADSProductDetails(productName);
               serverURL = CommonUtil.constructURL(
                  integratedProductDetail.getString("PROTOCOL"), HASettings.getString("SLAVE_SERVER_NAME"), integratedProductDetail.getInt("PORT")
               );
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return serverURL.toString();
   }

   public static void updateBuildNumber(int buildNumber) {
      try {
         boolean update = false;
         DataObject dataObject = DataAccess.get("FOSNodeDetails", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("FOSNodeDetails");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String nodeIp = (String)r.get("IP");
               if (CommonUtil.isSameHost(nodeIp)) {
                  r.set("BUILD_NUMBER", buildNumber);
                  dataObject.updateRow(r);
                  update = true;
               }
            }

            if (update) {
               DataAccess.update(dataObject);
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static void preventNodeStartup(boolean otherNode) {
      try {
         boolean update = false;
         DataObject dataObject = DataAccess.get("ServerStatus", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("ServerStatus");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String node = (String)r.get("SERVERNAME");
               if (otherNode && !CommonUtil.isSameHost(node)) {
                  r.set("STATUS", 6);
                  dataObject.updateRow(r);
                  update = true;
               } else if (!otherNode && CommonUtil.isSameHost(node)) {
                  r.set("STATUS", 6);
                  dataObject.updateRow(r);
                  update = true;
               }
            }

            if (update) {
               DataAccess.update(dataObject);
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static JSONObject installService(JSONObject settings) {
      JSONObject installStatus = new JSONObject();

      try {
         String serverType = settings.optString("SERVER_TYPE", null);
         if (serverType.equalsIgnoreCase("BOTH")) {
            boolean masterStatus = HAClusterHandler.installService("MASTER", settings);
            boolean slaveStatus = HAClusterHandler.installService("SLAVE", settings);
            installStatus.put("HA_MASTER_INSTALL_STATUS", masterStatus);
            installStatus.put("HA_SLAVE_INSTALL_STATUS", slaveStatus);
            if (masterStatus && slaveStatus) {
               installStatus.put("sSTATUS", "ads_admin_product_settings_ha_service_success");
            } else if (!masterStatus && !slaveStatus) {
               installStatus.put("eSTATUS", "ads_admin_product_settings_ha_service_failure");
            } else {
               installStatus.put(
                  "eSTATUS", !masterStatus ? "ads_admin_product_settings_ha_master_service_failure" : "ads_admin_product_settings_ha_slave_service_failure"
               );
            }
         } else if (serverType.equalsIgnoreCase("MASTER")) {
            if (HAClusterHandler.installService("MASTER", settings)) {
               installStatus.put("sSTATUS", "ads_admin_product_settings_ha_master_service_success");
            } else {
               installStatus.put("eSTATUS", "ads_admin_product_settings_ha_master_service_failure");
            }
         } else if (HAClusterHandler.installService("SLAVE", settings)) {
            installStatus.put("sSTATUS", "ads_admin_product_settings_ha_slave_service_success");
         } else {
            installStatus.put("eSTATUS", "ads_admin_product_settings_ha_slave_service_failure");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Unable to Install Service" + var5.getMessage());
      }

      return installStatus;
   }

   public static JSONObject updateServiceCredentials(JSONObject settings) {
      JSONObject installStatus = new JSONObject();

      try {
         String serverType = settings.optString("SERVER_TYPE", null);
         if (serverType.equalsIgnoreCase("BOTH")) {
            boolean masterStatus = HAClusterHandler.updateServiceCredentials("MASTER", settings);
            boolean slaveStatus = HAClusterHandler.updateServiceCredentials("SLAVE", settings);
            if (masterStatus && slaveStatus) {
               installStatus.put("sSTATUS", "ads_admin_product_settings_ha_service_privilege_success");
            } else if (!masterStatus && !slaveStatus) {
               installStatus.put("eSTATUS", "ads_admin_product_settings_ha_service_privilege_failure");
            } else {
               installStatus.put(
                  "eSTATUS",
                  !masterStatus
                     ? "ads_admin_product_settings_ha_master_service_privilege_failure"
                     : "ads_admin_product_settings_ha_slave_service_privilege_failure"
               );
            }
         } else if (serverType.equalsIgnoreCase("MASTER")) {
            if (HAClusterHandler.updateServiceCredentials("MASTER", settings)) {
               installStatus.put("sSTATUS", "ads_admin_product_settings_ha_master_service_privilege_success");
            } else {
               installStatus.put("eSTATUS", "ads_admin_product_settings_ha_master_service_privilege_failure");
            }
         } else if (HAClusterHandler.updateServiceCredentials("SLAVE", settings)) {
            installStatus.put("sSTATUS", "ads_admin_product_settings_ha_slave_service_privilege_success");
         } else {
            installStatus.put("eSTATUS", "ads_admin_product_settings_ha_slave_service_privilege_failure");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Unable to updateServiceCredentials - >" + var5.getMessage());
      }

      return installStatus;
   }

   public static void getIntegratedProductSettings(String productName) {
      try {
         RestAPI api = new RestAPI();
         Properties params = new Properties();
         params.put("HA_PRODUCT", productName);
         params.put("ACTION", "notifyParentProduct");
         api.execute(CommonUtil.getProductId(productName), "HA_UPDATE_PRODUCT_DETAILS", params);
         JSONObject response = api.getResponseJSON();
         JSONObject clusterSettings = response.has("CLUSTER_SETTINGS")
            ? new JSONObject(HAClusterUtil.decodeBase64Param(response.optString("CLUSTER_SETTINGS", null)))
            : null;
         if (response.optString("STATUS").equalsIgnoreCase("success")) {
            updateHASettings(clusterSettings);
            logger.log(Level.SEVERE, "Point product notified success");
         } else {
            logger.log(Level.SEVERE, "Parent Product Not updated");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Unable to fetch details from point product", (Throwable)var5);
      }
   }

   public static boolean getIntegratedProductHAStatus(String productName) {
      boolean status = false;

      try {
         RestAPI api = new RestAPI();
         Properties params = new Properties();
         params.put("HA_PRODUCT", productName);
         params.put("ACTION", "exists");
         api.execute(CommonUtil.getProductId(productName), "HA_UPDATE_PRODUCT_DETAILS", params);
         JSONObject response = api.getResponseJSON();
         if (response.optString("STATUS").equalsIgnoreCase("success")) {
            status = true;
            logger.log(Level.SEVERE, "Point product notified success");
         } else {
            logger.log(Level.SEVERE, "Parent Product Not updated");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Unable to fetch details from point product");
      }

      return status;
   }

   public static void main(String[] args) {
      HAConstants.setProductHome(System.getProperty("server.home"));
      if (!isHAEnabled()) {
         logger.log(Level.INFO, "HA setup is not installed.");
         ConsoleOut.println("HA setup is not installed.");
         System.exit(0);
      }

      logger.log(Level.INFO, "Starting to remove HA Setup");
      StandAlonePersistence standAlonePersistence = new StandAlonePersistence();

      try {
         standAlonePersistence.startServer();
      } catch (Exception var15) {
         logger.log(Level.INFO, " Cannot start the server");
      }

      try {
         logger.log(Level.INFO, " Reverting file changes");
         Properties props = new Properties();
         XMLHandler serverXml = new XMLHandler("server.xml");
         JSONObject serverSettings = serverXml.getConnectionSettings();
         String protocol = "TRUE".equalsIgnoreCase(serverSettings.optString("SSL", null)) ? "https" : "http";
         int port = Integer.parseInt(
            "TRUE".equalsIgnoreCase(serverSettings.optString("SSL", null)) ? serverSettings.optString("HTTPS", null) : serverSettings.optString("HTTP", null)
         );
         String productName = CommonUtil.getProductName();
         JSONObject settings = getSettings(productName);
         settings.put("STATUS", "false");
         settings.put("MASTER_SERVER_PROTOCOL", protocol);
         settings.put("MASTER_SERVER_PORT", port);
         settings.put("SLAVE_SERVER_PROTOCOL", protocol);
         settings.put("SLAVE_SERVER_PORT", port);
         settings.put("SERVER_CONTEXT_PATH", getContextPathValue(null));
         String server = getHAServerType();
         HAClusterUtil.deleteCluster(server, settings);
         flushFOSNodeDetails();
         if (CommonUtil.isProductIntegrated() && HAClusterHandler.isServerUp(server, settings)) {
            HAClusterHandler.notifyChildProducts(server, "ads_admin_product_settings_ha_disabled", settings);
            if (!CommonUtil.isParentProduct()) {
               HAClusterHandler.notifyParent(settings, false);
            }
         }

         removeHASettings(productName);
         String homeDir = System.getProperty("server.home");
         logger.log(Level.INFO, homeDir);
         String confFileName = homeDir + File.separator + "conf" + File.separator + "product_detail.conf";
         props.setProperty("HOST", InetAddress.getLocalHost().getHostName());
         props.setProperty("IS_HA_ENABLED", Boolean.toString(isHAEnabled()));
         StartupUtil.storeProperties(props, confFileName);
         HAClusterUtil.updateLineInFile(
            getFilePath(HA_PERSIST_CONF), "<configuration name=\"StartDBServer\" value=\"true\"/>", "<configuration name=\"StartDBServer\" value=\"false\"/>"
         );
         if (server.equalsIgnoreCase("MASTER")) {
            String shareName = CommonUtil.getProductName().replace(" ", "");
            HAClusterUtil.disableFileSharing(shareName);
         }

         String publicIp = HAClusterUtil.getPublicIpFromWrapper();
         HAClusterUtil.editPublicIpInWrapper(false, publicIp);
         File fosConfFile = new File(getFilePath(HA_FOS));
         if (fosConfFile.exists()) {
            fosConfFile.delete();
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, " Reverting File changes partially completed" + var14.getMessage());
      }

      logger.log(Level.INFO, "HA Setup removal completed");
      ConsoleOut.println("HA Setup removal completed");
      System.exit(0);
   }

   public static String getContextPathValue(HttpServletRequest request) {
      String contextPath = null;

      try {
         if (request != null) {
            contextPath = request.getContextPath();
         } else {
            String productDocBase = CommonUtil.getProductParamValue("PRODUCT_DEFAULT_DOCBASE_VALUE");
            if (productDocBase != null) {
               XMLHandler serverXML = new XMLHandler("server.xml");
               contextPath = serverXML.getContextPath("docBase", productDocBase, "path");
            }
         }

         contextPath = "".equalsIgnoreCase(contextPath) ? null : contextPath;
         contextPath = contextPath != null ? contextPath.replace("/", "") : contextPath;
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return contextPath;
   }

   public static JSONObject getCredentials(String productName) {
      JSONObject credentials = null;

      try {
         Long prodID = CommonUtil.getProductId(productName);
         Row r = null;
         Criteria cr = new Criteria(Column.getColumn("ADSHAConfiguration", "PRODUCT_ID"), prodID, 0, false);
         DataObject dObj = CommonUtil.getPersistence().get("ADSHAConfiguration", cr);
         if (!dObj.isEmpty()) {
            credentials = new JSONObject();
            r = dObj.getFirstRow("ADSHAConfiguration");
            String userName = (String)r.get("USERNAME");
            String password = (String)r.get("PASSWORD");
            credentials.put("TECHNICIAN_NAME", userName);
            credentials.put("TECHNICIAN_PASSWORD", password);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Error in getting Credentials Values");
      }

      return credentials;
   }

   public static JSONObject updateCredentials(JSONObject credentials) throws JSONException {
      JSONObject status = new JSONObject();

      try {
         String userName = credentials.optString("USERNAME", null);
         String password = credentials.optString("PASSWORD", null);
         String productName = credentials.optString("PRODUCT_NAME", null);
         Row r = null;
         Criteria cr = new Criteria(Column.getColumn("ADSHAConfiguration", "PRODUCT_ID"), CommonUtil.getProductId(productName), 0, false);
         DataObject dObj = CommonUtil.getPersistence().get("ADSHAConfiguration", cr);
         if (!dObj.isEmpty()) {
            new JSONObject();
            r = dObj.getFirstRow("ADSHAConfiguration");
            r.set("USERNAME", userName);
            r.set("PASSWORD", password);
            dObj.updateRow(r);
            CommonUtil.getPersistence().update(dObj);
            status.put("sSTATUS", "ads_admin_product_settings_ha_settings_update_credentials_success");
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Error in updating credentails");
         status.put("eSTATUS", "ads_admin_product_settings_ha_settings_update_credentials_failed");
      }

      return status;
   }

   public static JSONObject getHASettings(String productName) {
      JSONObject settings = null;

      try {
         settings = getSettings(productName);
         if (settings.has("USERNAME")) {
            settings.remove("USERNAME");
         }

         if (settings.has("PASSWORD")) {
            settings.remove("PASSWORD");
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return settings;
   }

   public static String getMasterNodeStatus() {
      String masterStatus = "down";

      try {
         DataObject obj = CommonUtil.getPersistence().get("FOSNodeDetails", (Criteria)null);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("FOSNodeDetails");

            while (it.hasNext()) {
               Row node = (Row)it.next();
               String nodeIp = (String)node.get("IP");
               String nodeStatus = (String)node.get("STATUS");
               if (CommonUtil.isSameHost(nodeIp)) {
                  masterStatus = nodeStatus;
               }
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return masterStatus;
   }

   public static String getSlaveNodeStatus() {
      String slaveStatus = "down";

      try {
         DataObject obj = CommonUtil.getPersistence().get("FOSNodeDetails", (Criteria)null);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("FOSNodeDetails");

            while (it.hasNext()) {
               Row node = (Row)it.next();
               String nodeIp = (String)node.get("IP");
               String nodeStatus = (String)node.get("STATUS");
               if (!CommonUtil.isSameHost(nodeIp)) {
                  slaveStatus = nodeStatus;
               }
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return slaveStatus;
   }
}
