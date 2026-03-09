package com.manageengine.ads.fw.onpremise.loadbalancing;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.persistence.ConfigurationParser;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.api.RestAPIUtil;
import com.manageengine.ads.fw.authentication.smartcard.SmartCardHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.db.changedb.ChangeDBHandler;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.diskspace.DiskSpaceHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.balancer.BalancerHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.JGEncrypt;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.SerializationUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.file.FileWatcher;
import com.manageengine.ads.fw.onpremise.loadbalancing.persistence.ADSCacheRepoImpl;
import com.manageengine.ads.fw.onpremise.loadbalancing.persistence.ADSClusterMetaDataListener;
import com.manageengine.ads.fw.onpremise.loadbalancing.persistence.IntegerSequenceGenerator;
import com.manageengine.ads.fw.onpremise.loadbalancing.persistence.LongSequenceGenerator;
import com.manageengine.ads.fw.onpremise.util.ThreadUtil;
import com.manageengine.ads.fw.ssl.SSLInterface;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.ads.fw.wrapper.WrapperHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import com.zoho.framework.utils.crypto.CryptoUtil;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.net.InetAddress;
import java.net.URLEncoder;
import java.net.UnknownHostException;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jgroups.Address;
import org.jgroups.Message;
import org.jgroups.SuspectedException;
import org.jgroups.util.Rsp;
import org.jgroups.util.RspList;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ClusterHandler {
   private static final String ENABLE_CLUSTER_API_ENDPOINT = "/RestAPI/Clustering/startClusterInSecondary";
   private static ADSCacheRepoImpl adsCacheRepository = null;
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static ADSResourceBundle adsResourceBundle;

   public static synchronized JSONObject createCluster(JSONObject request) {
      JSONObject response = new JSONObject();
      JSONArray secNodes = new JSONArray();
      boolean isExternalDB = false;

      try {
         ClusterPreChecks.preCheckForCreateCluster(request);
         JSONObject additionalDetails = new JSONObject();
         additionalDetails.put("CONTEXT", request.optString("CONTEXT"));
         JSONObject config = new JSONObject(request.optString("CONFIG", new JSONObject().toString()));
         secNodes = config.getJSONArray("SECONDARIES");
         isExternalDB = !RelationalAPI.getInstance().getDBAdapter().isBundledDB();
         JSONObject primary = getCurrNodeDetails(config.getJSONObject("PRIMARY"));
         generateAuthKey(false);
         List<String> allNodeHostNames = getValues(secNodes, "NODE_IP");
         List<String> nodeNames = getValues(secNodes, "NODE_NAME");
         allNodeHostNames.add(primary.optString("NODE_IP", null));
         StartupUtil.setProductDetails("NODE_NAME", primary.optString("NODE_NAME", null));
         ClusterUtil.updateBuildNumber();
         ClusterManager.getInstance().startCluster(allNodeHostNames, primary.optString("NODE_IP", null), primary.optString("NODE_NAME", null));
         startClusteringInNodes(allNodeHostNames, secNodes, additionalDetails);
         ClusterUtil.saveNodeDetails(secNodes);
         ClusterUtil.addNode(primary);
         Properties dbProps = new Properties();
         String startDBServer = null;
         String dbType = null;
         dbType = RelationalAPI.getInstance().getDBAdapter().getDBType();
         if (!isExternalDB) {
            dbProps.putAll(BundledDBHandler.prepareConfig());
            if ("postgres".equalsIgnoreCase(dbType)) {
               BundledDBHandler.setPostgresConfValue("listen_addresses", "'*'");
               BundledDBHandler.grantPostgresAccessForHosts(allNodeHostNames);
               String dbPort = String.valueOf(RelationalAPI.getInstance().getDBAdapter().getDBProps().get("Port"));
               if (ClusterUtil.getClusterParam("INSTALL_PGSQL_AS_SERVICE", "true").equalsIgnoreCase("true")) {
                  String serviceName = ClusterUtil.getPGSQLServiceName();
                  ClusterUtil.installPostgresAsService(serviceName, dbPort);
                  startDBServer = "false";
               }
            }
         } else {
            if (DBUtil.isMSSQL()) {
               ExternalDBHandler.copyBcpFilesToSecondaries(getValues(secNodes, "NODE_NAME"));
            }

            dbProps.putAll(ExternalDBHandler.prepareConfigurationForExternalDB());
            startDBServer = "false";
         }

         ClusterUtil.setClusterParam("IS_EXTERNAL_DB", String.valueOf(isExternalDB));
         Properties customerConfigData = getCustomerConfigData();
         configureSecondaries(ClusterManager.getInstance().getAddrOfNodes(nodeNames), dbProps, String.valueOf(isExternalDB), customerConfigData);
         updateCustomerConfig(customerConfigData, dbType, dbType, startDBServer, true);
         ClusterUtil.setClusterParam("IS_EXTERNAL_DB", String.valueOf(isExternalDB));
         ClusterUtil.setClusterParam("IS_CLUSTER_ENABLED", "true");
         StartupUtil.setProductDetails("IS_CLUSTER_ENABLED", "true");
         setProductDetailsInOtherNodes("IS_CLUSTER_ENABLED", "true");
         StartupUtil.setProductDetails("IS_CLUSTER_PRIMARY", "true");
         ClusterUtil.setFirstRestartAfterSetup("true");
         disableUnsupportedFeatures();
         JSONObject balancer = config.optJSONObject("BALANCER")
            .put("IP", primary.optString("NODE_IP", null))
            .put("PROTOCOL", primary.optString("NODE_PROTOCOL", null));
         BalancerHandler.updateConfig(balancer, true);
         BalancerHandler.setBalancerHeaderValue();
         restart();
         response.put("sSTATUS", adsResourceBundle.getString("ads.cluster.create_setup_success"));
      } catch (Exception var15) {
         String message = resolveException(var15, adsResourceBundle.getString("ads.cluster.externaldb.error_fetching_db_config"));

         try {
            response.put("eSTATUS", adsResourceBundle.getString("ads.cluster.common.create_failed") + message);
            undoCreateCluster(secNodes, isExternalDB);
         } catch (Exception var14) {
            logger.log(Level.INFO, "Error in createCluster .." + var14.getMessage(), (Throwable)var14);
         }
      }

      return response;
   }

   private static void addServerStatus(String serverName) {
      try {
         Persistence pers = CommonUtil.getPersistence(new boolean[0]);
         DataObject dO = pers.get("ServerStatus", new Criteria(Column.getColumn("ServerStatus", "SERVERNAME"), serverName, 0));
         if (dO.isEmpty()) {
            Row row = new Row("ServerStatus");
            row.set("SERVERNAME", serverName);
            row.set("STATUS", 2);
            dO.addRow(row);
         }

         pers.add(dO);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Error in addServerStatus", var4.getMessage());
      }
   }

   private static void disableUnsupportedFeatures() {
      try {
         FeatureUtil.disableFeature("HIGH_AVAILABILITY");
         FeatureUtil.disableFeature("CENTRALIZED_SCA");
         if (SmartCardHandler.isAnySmartCardConfigEnabled()) {
            SmartCardHandler.disableSmartCard();
         }
      } catch (Exception var1) {
         logger.log(Level.INFO, "", (Throwable)var1);
      }
   }

   private static void enableUnsupportedFeatures() {
      try {
         FeatureUtil.enableFeature("HIGH_AVAILABILITY");
         FeatureUtil.enableFeature("CENTRALIZED_SCA");
      } catch (Exception var1) {
         logger.log(Level.INFO, "", (Throwable)var1);
      }
   }

   private static void undoCreateCluster(JSONArray nodeDetails, boolean isExternalDB) throws JSONException {
      if (ClusterManager.getInstance().isActive()) {
         List<String> nodeNames = getValues(nodeDetails, "NODE_NAME");
         List<Address> addresses = ClusterManager.getInstance().getAddrOfNodes(nodeNames);
         HashMap<String, Object> data = new HashMap<>();
         data.put("OPERATION", "UNDO_CREATE_CLUSTER");

         try {
            ClusterManager.getInstance().sendMessage(data, addresses, 10000L);
         } catch (Exception var7) {
            logger.log(Level.INFO, "", (Throwable)var7);
         }

         if (!isExternalDB) {
            BundledDBHandler.purgePGSQLExtConfig();
            ClusterUtil.removePostgresService(ClusterUtil.getPGSQLServiceName());
            ClusterUtil.revertDBConfig();
         }

         ClusterUtil.revertCustomerConfig();

         for (int i = 0; i < nodeDetails.length(); i++) {
            Map<String, Object> temp = new HashMap<>();
            temp.put("PRODUCT_ID", CommonUtil.getProductId());
            temp.put("NODE_NAME", nodeDetails.getJSONObject(i).get("NODE_NAME"));
            ClusterUtil.removeNode(temp);
         }

         ClusterUtil.setClusterParam("IS_CLUSTER_ENABLED", "false");
         ClusterUtil.setClusterParam("IS_EXTERNAL_DB", null);
         StartupUtil.setProductDetails("IS_CLUSTER_PRIMARY", "false");
         StartupUtil.setProductDetails("IS_CLUSTER_ENABLED", "false");
         setProductDetailsInOtherNodes("IS_CLUSTER_ENABLED", "false");
         enableUnsupportedFeatures();
         ClusterManager.getInstance().stop();
      }
   }

   public static void undoCreateClusterInSecondary() {
      BundledDBHandler.purgePGSQLExtConfig();
      ClusterUtil.revertDBConfig();
      ClusterUtil.revertCustomerConfig();
      StartupUtil.setProductDetails("IS_CLUSTER_ENABLED", "false");
   }

   private static void setProductDetailsInOtherNodes(String key, String value) {
      try {
         HashMap<String, Object> data = new HashMap<>();
         data.put("OPERATION", "SET_PRODUCT_DETAILS");
         data.put("KEY", key);
         data.put("VALUE", value);
         ClusterManager.getInstance().sendMessage(data, (List<Address>)null, 5000L);
      } catch (Exception var3) {
         logger.log(Level.INFO, "Error in ClusterHandler.setProductDetailsInOtherNodes", (Throwable)var3);
      }
   }

   static JSONObject getCurrNodeDetails(JSONObject primary) throws Exception {
      String host = primary.optString("NODE_IP", null);
      String port = primary.optString("NODE_PORT", null);
      Properties props = ClusterUtil.getIPPort();
      if (props.get("host").equals(host) && port.equals(props.get("port"))) {
         return primary;
      } else {
         logger.log(Level.INFO, "", props.toString());
         throw new IllegalArgumentException("Primary node details not found");
      }
   }

   static void getNodeDetails(List<Map> nodeDetails, JSONArray jsonArray) throws JSONException {
      for (int i = 0; i < jsonArray.length(); i++) {
         JSONObject jsonObject = jsonArray.getJSONObject(i);
         Iterator<String> iterator = jsonObject.keys();
         Map map = new HashMap();

         while (iterator.hasNext()) {
            String key = iterator.next();
            map.put(key, jsonObject.get(key));
         }

         nodeDetails.add(map);
      }
   }

   public static synchronized JSONObject updateNodeDetails(JSONObject updatedNodeDetails) {
      JSONObject response = new JSONObject();

      try {
         ClusterPreChecks.updatePreCheck(updatedNodeDetails);
         String nodeName = updatedNodeDetails.optString("NODE_NAME", null);
         Map<String, Object> nodeDetails = ClusterUtil.getNodeDetails(String.valueOf(CommonUtil.getProductId()), nodeName);
         nodeDetails.put("NODE_IP", updatedNodeDetails.optString("NODE_IP", null));
         nodeDetails.put("NODE_PROTOCOL", updatedNodeDetails.optString("NODE_PROTOCOL", null));
         nodeDetails.put("NODE_PORT", updatedNodeDetails.optString("NODE_PORT", null));
         ClusterUtil.updateNodeDetails(nodeDetails);
         BalancerHandler.getBalancer().reload();
         response.put("sSTATUS", adsResourceBundle.getString("ads.cluster.update_node_details.success"));
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error in ClusterHandler.updatedNodeDetails", (Throwable)var6);
         String message = resolveException(var6, adsResourceBundle.getString("ads.cluster.update_node_details.error"));

         try {
            response.put("eSTATUS", message);
         } catch (JSONException var5) {
         }
      }

      return response;
   }

   public static synchronized JSONObject addNewNodes(JSONArray newNodes, JSONObject additionalDetails) {
      JSONObject response = new JSONObject();
      List<Map> newNodeDetails = new ArrayList<>();

      try {
         ClusterPreChecks.addNewNodesPreCheck(newNodes);
         Boolean isExternalDB = ClusterUtil.getClusterParam("IS_EXTERNAL_DB", (Boolean)null);
         getNodeDetails(newNodeDetails, newNodes);
         Properties dbProps = new Properties();
         startClusteringInNodes(ClusterUtil.getAllNodeHostNames(), newNodes, additionalDetails);
         ClusterUtil.saveNodeDetails(newNodes);
         if (!isExternalDB) {
            dbProps.putAll(BundledDBHandler.prepareConfig());
            BundledDBHandler.grantPostgresAccessForHosts(getValues(newNodes, "NODE_IP"));
         } else if (isExternalDB) {
            if (DBUtil.isMSSQL()) {
               ExternalDBHandler.copyBcpFilesToSecondaries(getValues(newNodes, "NODE_NAME"));
            }

            dbProps.putAll(ExternalDBHandler.prepareConfigurationForExternalDB());
         }

         Properties customerConfigData = getCustomerConfigData();
         configureSecondaries(
            ClusterManager.getInstance().getAddrOfNodes(getValues(newNodes, "NODE_NAME")), dbProps, String.valueOf(isExternalDB), customerConfigData
         );
         setProductDetailsInOtherNodes("IS_CLUSTER_ENABLED", "true");
         if (BalancerHandler.getBalancer().isRunning()) {
            BalancerHandler.getBalancer().reload();
         }

         restartSecondaries(ClusterManager.getInstance().getAddrOfNodes(getValues(newNodes, "NODE_NAME")));
         response.put("sSTATUS", adsResourceBundle.getString("ads.cluster.add_new_node.success_restarting"));
      } catch (Exception var8) {
         Exception e = var8;
         logger.log(Level.INFO, "Exception in com.manageengine.ads.fw.onpremise.loadbalancing.ClusterHandler.addNewNodes", (Throwable)var8);

         try {
            String message = resolveException(e, "Problem while adding new nodes.Please try again");
            response.put("eSTATUS", message);
            undoAddNewNode(newNodeDetails);
         } catch (JSONException var7) {
            logger.log(Level.INFO, "Error in addNewNodes .." + var8.getMessage(), (Throwable)var8);
         }
      }

      return response;
   }

   private static void undoAddNewNode(List<Map> newNodeDetails) {
      try {
         if (ClusterManager.getInstance().isActive()) {
            List<String> nodeNames = getNodeNames(newNodeDetails);
            List<Address> addresses = ClusterManager.getInstance().getAddrOfNodes(nodeNames);
            HashMap<String, Object> data = ClusterUtil.constructData("UNDO_ADD_NODE");
            ClusterManager.getInstance().sendMessage(data, addresses, 10000L);

            for (int i = 0; i < newNodeDetails.size(); i++) {
               Map<String, Object> temp = new HashMap<>();
               temp.put("PRODUCT_ID", CommonUtil.getProductId());
               temp.put("NODE_NAME", newNodeDetails.get(i).get("NODE_NAME"));
               ClusterUtil.removeNode(temp);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }
   }

   public static void undoAddNewNodeInSecondary() {
      try {
         BundledDBHandler.purgePGSQLExtConfig();
         ClusterUtil.revertDBConfig();
         ClusterUtil.revertCustomerConfig();
         StartupUtil.setProductDetails("IS_CLUSTER_ENABLED", "false");
      } catch (Exception var1) {
         logger.log(Level.INFO, "", (Throwable)var1);
      }
   }

   public static synchronized JSONObject removeNode(String nodeName) {
      JSONObject response = new JSONObject();

      try {
         ClusterPreChecks.preRemoveCheck(nodeName);
         Map<String, Object> nodeDetails = ClusterUtil.getNodeDetails(nodeName);
         logger.log(Level.INFO, "Removing Node : ", nodeName);
         if (ClusterUtil.isBundledDB()) {
            BundledDBHandler.removeAccessToDB(nodeDetails);
            BundledDBHandler.cleanUpHostAccess();
         }

         try {
            removeClusteringInSecondary((String)nodeDetails.get("NODE_NAME"));
            List<Address> nodeAddresses = new ArrayList<>();
            nodeAddresses.add(ClusterManager.getInstance().getAddress((String)nodeDetails.get("NODE_NAME")));
            restartSecondaries(nodeAddresses);
         } catch (SuspectedException var5) {
         } catch (Exception var6) {
            logger.log(Level.INFO, "" + var6.getMessage(), (Throwable)var6);
         }

         removeClusterParams(nodeName);
         ClusterUtil.removeNode(nodeDetails);
         DiskSpaceHandler.removeClusterNode((Long)nodeDetails.get("NODE_ID"));
         if (ClusterUtil.getAllNodeDetails().size() <= 1) {
            DiskSpaceHandler.resetClusterNodeID(ClusterUtil.getCurrNodeID());
            ClusterUtil.removeNode(ClusterUtil.getCurrentNodeDetails());
            disableCluster();
         }

         if (BalancerHandler.getBalancer().isRunning()) {
            BalancerHandler.getBalancer().reload();
         }

         response.put("sSTATUS", adsResourceBundle.getString("ads.cluster.remove_node.success"));
      } catch (Exception var7) {
         Exception e = var7;

         try {
            String message = resolveException(e, adsResourceBundle.getString("ads.cluster.remove_node.error"));
            response.put("eSTATUS", message);
         } catch (JSONException var4) {
            logger.log(Level.INFO, "Error in addNewNodes .." + var7.getMessage(), (Throwable)var7);
         }
      }

      return response;
   }

   private static void removeClusterParams(String nodeName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSClusterParams", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
         Criteria paramCriteria = new Criteria(Column.getColumn("ADSClusterParams", "PARAM_NAME"), "_" + nodeName, 11);
         CommonUtil.getPersistence(new boolean[0]).delete(criteria.and(paramCriteria));
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }
   }

   private static void removeClusteringInSecondary(String nodeName) throws Exception {
      HashMap<String, Object> data = new HashMap<>();
      data.put("OPERATION", "REMOVE_CLUSTERING");
      ClusterManager.getInstance().sendMessage(data, ClusterManager.getInstance().getAddress(nodeName), 10000L);
   }

   static void disableCluster() {
      updateParentProductWithProductHost();
      if (BalancerHandler.getConfig().length() > 0) {
         try {
            BalancerHandler.getBalancer().stop();
            BalancerHandler.deleteConfig();
         } catch (Exception var3) {
            logger.log(Level.INFO, "Error in disable cluster", (Throwable)var3);
         }
      }

      ClusterUtil.setClusterParam("IS_CLUSTER_ENABLED", "false");
      StartupUtil.setProductDetails("IS_CLUSTER_ENABLED", "false");
      StartupUtil.setProductDetails("IS_CLUSTER_PRIMARY", "false");
      StartupUtil.setProductDetails("BALANCER_PORT", "0");
      ClusterUtil.setFirstRestartAfterClusterRemoval("true");
      ClusterUtil.resetClusterFileHistory();
      enableUnsupportedFeatures();

      try {
         ClusterUtil.revertCustomerConfig();
         if (ClusterUtil.isBundledDB()) {
            ClusterUtil.removePostgresService(ClusterUtil.getPGSQLServiceName());
         }

         restart();
      } catch (ClusterException var1) {
         logger.log(Level.INFO, "", (Throwable)var1);
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }
   }

   private static void startClusteringInNodes(final List<String> allNodeHostNames, JSONArray nodeDetails, final JSONObject additionalDetails) throws ClusterException, Exception {
      if (nodeDetails != null && additionalDetails != null) {
         List<Callable<JSONObject>> callables = new ArrayList<>();

         for (int i = 0; i < nodeDetails.length(); i++) {
            final JSONObject node = nodeDetails.getJSONObject(i);
            callables.add(new Callable<JSONObject>() {
               public JSONObject call() throws Exception {
                  String host = node.optString("NODE_IP", null);
                  String port = node.optString("NODE_PORT", null);
                  String nodeName = node.optString("NODE_NAME", null);
                  String username = node.optString("USERNAME", "");
                  String password = node.optString("PASSWORD", "");
                  String context = additionalDetails.optString("CONTEXT");
                  context = !StrUtil.isEmpty(context) ? "/" + context : "";
                  String url = node.optString("NODE_PROTOCOL", null) + "://" + host + ":" + port + context + "/RestAPI/Clustering/startClusterInSecondary";
                  StringBuilder params = new StringBuilder();
                  params.append("mTCall=startClusterInSecondary");
                  params.append("&NODE_NAME=").append(URLEncoder.encode(nodeName));
                  params.append("&ClusterInitialAuthKey=").append(URLEncoder.encode(ClusterHandler.generateAuthKey(false)));
                  params.append("&ClusterEncryptionKey=").append(URLEncoder.encode(ClusterHandler.generateEncryptionKey()));
                  JGEncrypt.getSecretKey();
                  params.append("&JGRP_SECRET_KEY=").append(URLEncoder.encode(ClusterUtil.getClusterParam("JGRP_SECRET_KEY")));
                  params.append("&").append("NODE_IP").append("=").append(URLEncoder.encode(host));
                  params.append("&MEMBER_HOST_NAMES=").append(URLEncoder.encode(JSONUtil.convertListToJSONArray(allNodeHostNames).toString()));
                  params.append("&PRODUCT_VERSION=").append(URLEncoder.encode(CommonUtil.getBuildNumber()));
                  params.append("&USERNAME=").append(URLEncoder.encode(username));
                  params.append("&PASSWORD=").append(URLEncoder.encode(password));
                  JSONObject respJsonObj = new JSONObject();

                  try {
                     respJsonObj.put("NODE_NAME", nodeName);
                     JSONObject connData = RestAPIUtil.getConnectionData(url, params.toString(), false, 65000);
                     byte[] temp = (byte[])connData.opt("data");
                     respJsonObj = JSONUtil.appendJSON(respJsonObj, new JSONObject(new String(temp)));
                  } catch (Exception var12) {
                     ClusterHandler.logger.log(Level.INFO, "Error in startClusteringInSecondaryNodes .." + var12.getMessage(), (Throwable)var12);
                     respJsonObj.put("Error", ClusterHandler.adsResourceBundle.getString("ads.cluster.clustering.cannot_start_cluster"));
                  }

                  return respJsonObj;
               }

               // $VF: synthetic method
               // $VF: bridge method
               @Override
               public Object call() throws Exception {
                  return this.call();
               }
            });
         }

         List<Future<JSONObject>> futures = ThreadUtil.executeTask(callables);
         int joinedCount = 0;
         StringBuffer errorMsg = new StringBuffer();

         for (int i = 0; i < futures.size(); i++) {
            Future<JSONObject> future = futures.get(i);
            JSONObject resp = future.get();
            Long timeout = Long.valueOf(ClusterUtil.getClusterParam("JOIN_TIMEOUT", "20000"));
            String nodeName = resp.optString("NODE_NAME", null);
            if (!resp.has("Success")) {
               if (resp.has("ERROR_CODE")) {
                  errorMsg.append("<li style=\"style=\"margin-left: 10px;\"\">")
                     .append(nodeName)
                     .append(" : ")
                     .append(adsResourceBundle.getString("ads.cluster.common.problem_in_restapi"))
                     .append("</li>");
               } else {
                  errorMsg.append("<li style=\"margin-left: 10px;\">").append(nodeName).append(" : ").append(resp.optString("Error", null)).append("</li>");
               }
            } else {
               int bindPort = resp.optInt("BIND_PORT", 7800);
               int tries = 0;

               while (true) {
                  boolean isJoined = ClusterManager.getInstance().getAddress(nodeName) != null;
                  if (!isJoined && tries > 1) {
                     errorMsg.append("<li style=\"margin-left: 10px;\">")
                        .append(nodeName)
                        .append(" : ")
                        .append(
                           MessageFormat.format(
                              adsResourceBundle.getString("ads.cluster.common.check_comm_btn_nodes"),
                              bindPort,
                              ClusterManager.getInstance().getTransportBindPort()
                           )
                        )
                        .append("</li>");
                     break;
                  }

                  if (isJoined) {
                     joinedCount++;
                     break;
                  }

                  Thread.sleep(timeout);
                  tries++;
               }

               timeout = timeout / 2L;
            }
         }

         if (nodeDetails.length() != joinedCount) {
            throw new ClusterException(errorMsg.toString());
         }
      } else {
         throw new IllegalArgumentException("Node details or additionalDetails are null");
      }
   }

   private static String generateEncryptionKey() {
      String value = ClusterUtil.getClusterParam("CLUSTER_EC_KEY");

      try {
         if (value == null) {
            value = UUID.randomUUID().toString();
            ClusterUtil.setClusterParam("CLUSTER_EC_KEY", value);
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "Error while generating Initial Auth Key for cluster");
      }

      return value;
   }

   public static String generateAuthKey(boolean regenerate) {
      String value = ClusterUtil.getClusterParam("CLUSTER_AUTH_VALUE");

      try {
         if (value == null || regenerate) {
            value = UUID.randomUUID().toString();
            ClusterUtil.setClusterParam("CLUSTER_AUTH_VALUE", value);
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Error while generating Initial Auth Key for cluster");
      }

      return value;
   }

   private static List<Map<String, Object>> getSecondaryNodes(List<Map> allNodeDetails) {
      List<Map<String, Object>> secNodes = new ArrayList<>();

      for (Map<String, Object> temp : allNodeDetails) {
         boolean isPrimary = (Boolean)temp.get("IS_PRIMARY");
         if (!isPrimary) {
            secNodes.add(temp);
         }
      }

      return secNodes;
   }

   private static void configureSecondaries(
      List<Address> nodesToBeConfigured, Properties dbProperties, String isExternalDB, Properties customerConfigProperties
   ) throws ClusterException, Exception {
      HashMap<String, Object> dbPropsData = new HashMap<>();
      dbPropsData.put("OPERATION", "CONFIGURE_SECONDARY");
      dbPropsData.put("ALL_DB_CONFIG_DATA", encryptDBPassword(dbProperties));
      dbPropsData.put("DB_TYPE", RelationalAPI.getInstance().getDBAdapter().getDBType());
      dbPropsData.put("IS_EXTERNAL_DB", isExternalDB);
      dbPropsData.put("ALL_CUST_CONFIG_DATA", customerConfigProperties);
      RspList<Object> rspList = ClusterManager.getInstance().sendMessage(dbPropsData, nodesToBeConfigured, 30000L);
      Iterator<Rsp<Object>> configDBResultIter = rspList.iterator();
      StringBuffer errMsg = new StringBuffer();

      while (configDBResultIter.hasNext()) {
         Rsp<Object> response = configDBResultIter.next();
         String nodeName = ClusterManager.getInstance().getName(response.getSender());
         if (!response.hasException()) {
            Message retMsg = (Message)response.getValue();
            Map<String, Object> result = SerializationUtil.deserailize(retMsg.getBuffer());
            JSONObject jsonObject = (JSONObject)result.get("RESPONSE_DATA");
            if (jsonObject.has("Success")) {
               addServerStatus(jsonObject.optString("HOST_NAME"));
               addKeyStorePassDetails(jsonObject, nodeName);
            } else {
               errMsg.append("<li style=\"margin-left: 10px;\">")
                  .append(nodeName)
                  .append(": ")
                  .append(adsResourceBundle.getString(jsonObject.optString("Error", "ads.cluster.externaldb.error_fetching_db_config")))
                  .append("</li>");
            }
         } else {
            errMsg.append("<li style=\"margin-left: 10px;\">")
               .append(nodeName)
               .append(": ")
               .append(adsResourceBundle.getString("ads.cluster.externaldb.error_fetching_db_config"))
               .append("</li>");
         }
      }

      if (!errMsg.toString().isEmpty()) {
         throw new ClusterException(errMsg.toString());
      }
   }

   private static Properties encryptDBPassword(Properties dbProperties) {
      dbProperties.setProperty("password", ChangeDBHandler.getEncryptedPassword(dbProperties.getProperty("password")));
      return dbProperties;
   }

   private static void addKeyStorePassDetails(JSONObject jsonObject, String nodeName) {
      try {
         boolean isEnabled = jsonObject.optBoolean("IS_KEYSTORE_ENCRYPTION_ENABLED");
         if (isEnabled) {
            ClusterUtil.setClusterParam("KEYSTORE_PASSWORD_" + nodeName, jsonObject.optString("KEYSTORE_PASSWORD"));
            ClusterUtil.setClusterParam("IS_KEYSTORE_ENCRYPTION_ENABLED_" + nodeName, "true");
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public static JSONObject startClusterInSecondary(JSONObject data) {
      JSONObject response = new JSONObject();
      String name = null;

      try {
         String productVersion = data.optString("PRODUCT_VERSION", "");
         if (!productVersion.equals(CommonUtil.getBuildNumber())) {
            response.put("Error", adsResourceBundle.getString("ads.cluster.version_check.not_same"));
            return response;
         }

         if (ClusterUtil.isClusteringEnabled()) {
            response.put("Error", "Node already involved in cluster");
            return response;
         }

         name = data.optString("NODE_NAME", null);
         JSONArray memberHostNames = new JSONArray(data.optString("MEMBER_HOST_NAMES", new JSONArray().toString()));
         String clusterInitialAuthKey = data.optString("ClusterInitialAuthKey", null);
         String clusterECKey = data.optString("ClusterEncryptionKey", null);
         String jgrpEncKey = data.optString("JGRP_SECRET_KEY", null);
         if (clusterInitialAuthKey != null) {
            ClusterUtil.setClusterParam("CLUSTER_AUTH_VALUE", clusterInitialAuthKey);
            ClusterUtil.setClusterParam("CLUSTER_EC_KEY", clusterECKey);
            ClusterUtil.setClusterParam("JGRP_SECRET_KEY", jgrpEncKey);
         }

         ClusterManager.getInstance().startCluster(JSONUtil.convertJSONArrayToList(memberHostNames), data.optString("NODE_IP", null), name);
         StartupUtil.setProductDetails("NODE_NAME", name);
         response.put("Success", "Clustering started successfully");
         response.put("BIND_PORT", ClusterManager.getInstance().getTransportBindPort());
      } catch (Exception var9) {
         logger.log(Level.INFO, "", (Throwable)var9);
         String message = "Error while joining cluster";
         if (var9 instanceof ClusterException) {
            message = var9.getLocalizedMessage();
         }

         try {
            response.put("Error", message);
         } catch (JSONException var8) {
            logger.log(Level.INFO, "", var9.getMessage());
         }
      }

      return response;
   }

   public static void storeDBConfig(Properties dbProps) throws IOException {
      File confFile = new File(ClusterUtil.getDBParamsConfPath());
      confFile.getAbsoluteFile().createNewFile();

      try (FileWriter writer = new FileWriter(confFile)) {
         Enumeration<Object> keys = dbProps.keys();

         while (keys.hasMoreElements()) {
            String key = (String)keys.nextElement();
            String val = dbProps.getProperty(key);
            writer.write(key + "=" + val + "\n");
         }
      }
   }

   static void restart() throws Exception {
      WrapperHandler.restartAndReturn();
   }

   public static JSONObject configureSecondary(Properties dbProps, String dbName, String isExternalDB, Properties customerConfigProperties) {
      JSONObject response = new JSONObject();
      if (dbProps == null || dbProps.size() == 0) {
         try {
            response.put("Error", "Illegal properties");
         } catch (JSONException var13) {
            logger.log(Level.INFO, "", (Throwable)var13);
         }
      }

      try {
         if ("true".equalsIgnoreCase(isExternalDB)) {
            String unencryptedPassword = CryptoUtil.decrypt(
               dbProps.getProperty("password"), (String)((HashMap)customerConfigProperties.get("CONFIG_VALUES")).get("CryptTag")
            );
            ExternalDBHandler.doPreCheck(dbName, dbProps, unencryptedPassword);
         }

         ClusterUtil.backupDBConfig();
         String productHost = StartupUtil.getProductDetails("HOST", null);
         if (productHost == null) {
            try {
               productHost = InetAddress.getLocalHost().getHostName();
            } catch (UnknownHostException var11) {
               logger.log(Level.INFO, "Error while fetching product host name", var11.getMessage());
            }
         }

         String startDBServer = null;
         startDBServer = "false";
         updateCustomerConfig(customerConfigProperties, dbName, dbName, startDBServer, true);
         storeDBConfig(dbProps);
         SSLInterface ssl = ADSObjectBuilder.getInstance().getSSLImpl();
         response.put("Success", "Secondary configuration successfull.");

         try {
            response.put("HOST_NAME", InetAddress.getLocalHost().getHostName());
         } catch (UnknownHostException var10) {
            logger.log(Level.INFO, "", (Throwable)var10);
         }

         response.put("KEYSTORE_PASSWORD", ssl.getEncryptedKeystorePass());
         response.put("IS_KEYSTORE_ENCRYPTION_ENABLED", ssl.isKeystoreEncryptionEnabled());
      } catch (Exception var12) {
         Exception e = var12;
         logger.log(Level.INFO, "Error in configureSecondary .." + var12.getMessage(), (Throwable)var12);

         try {
            String error = resolveException(e, "Unknown error occurred");
            response.put("Error", error);
         } catch (JSONException var9) {
            logger.log(Level.INFO, "", (Throwable)var12);
         }
      }

      return response;
   }

   static void updateCustomerConfig(Properties defaultConfigs, String dbType, String dbName, String startDBServer, boolean backupConfig) throws Exception {
      try {
         if (backupConfig) {
            ClusterUtil.backupCustomerConfig();
         }

         HashMap<String, String> nameVsValue = (HashMap<String, String>)defaultConfigs.get("CONFIG_VALUES");
         HashMap<String, Properties> nameVProps = (HashMap<String, Properties>)defaultConfigs.get("CONFIG_PROPS");
         if (dbType != null) {
            nameVsValue.put("DSAdapter", dbType);
         }

         if (dbName != null) {
            nameVsValue.put("DBName", dbName);
         }

         if (startDBServer != null) {
            nameVsValue.put("StartDBServer", startDBServer);
         }

         nameVsValue.put("CacheRepository", ClusterUtil.getClusterParam("CACHE_REPO_IMPL", ADSCacheRepoImpl.class.getName()));
         nameVsValue.put("SeqGenTypeVsClass", "");
         Properties props = new Properties();
         props.setProperty("INTEGER", ClusterUtil.getClusterParam("INTEGER_SEQGEN", IntegerSequenceGenerator.class.getName()));
         props.setProperty("BIGINT", ClusterUtil.getClusterParam("BIGINT_SEQGEN", LongSequenceGenerator.class.getName()));
         nameVProps.put("SeqGenTypeVsClass", props);
         ConfigurationParser.writeExtendedPersistenceConfFile(nameVsValue, nameVProps, null, null);
      } catch (Exception var8) {
         throw var8;
      }
   }

   public static void restartSecondaries(List<Address> addresses) {
      HashMap<String, Object> hashMap = new HashMap<>();
      hashMap.put("OPERATION", "RESTART");

      try {
         ClusterManager.getInstance().sendMessage(hashMap, addresses, 15000L);
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception in restartSecondaries", (Throwable)var3);
      }
   }

   public static JSONObject getClusterDetails() {
      JSONObject config = new JSONObject();

      try {
         config.put("IS_ENABLED", ClusterUtil.isClusteringEnabled());
         config.put("BALANCER", BalancerHandler.getConfig());
         config.put("IS_PRIMARY", ClusterUtil.isPrimaryNode());
         if (!ClusterUtil.isClusteringEnabled()) {
            JSONObject currNodeData = new JSONObject();
            currNodeData.put("NODE_IP", CommonUtil.getServerDetails().optString("HOST_NAME", null));
            currNodeData.put("NODE_PORT", ClusterUtil.getIPPort().getProperty("port"));
            currNodeData.put("NODE_PROTOCOL", ClusterUtil.getIPPort().getProperty("protocol"));
            currNodeData.put("NODE_NAME", "Node1");
            currNodeData.put("IS_PRIMARY", true);
            currNodeData.put("IS_SCHEDULER_NODE", true);
            config.put("PRIMARY", currNodeData);
            config.put("NODE_NUMBER", 1);
            config.put("IS_MYSQL", DBUtil.isMySQL());
         } else {
            JSONArray allNodeDetails = new JSONArray(ClusterUtil.getSecondaryNodeDetails());
            Map<String, Object> primaryDetails = ClusterUtil.getPrimaryNodeDetails();
            config.put("SECONDARIES", allNodeDetails);
            config.putOpt("PRIMARY", primaryDetails);
            config.put("SCHEDULER_CONFIG", getSchedulerConfig());
            config.put("NODE_NUMBER", getLastNodeNumber());
         }
      } catch (JSONException var3) {
         logger.log(Level.INFO, "Exception in getClusterDetails", (Throwable)var3);
      }

      return config;
   }

   private static long getLastNodeNumber() {
      List<Map<String, Object>> secs = ClusterUtil.getSecondaryNodeDetails();
      String nodeName = (String)secs.get(secs.size() - 1).get("NODE_NAME");
      return Long.parseLong(nodeName.replaceFirst("Node", ""));
   }

   private static List<String> getValues(JSONArray nodeDetails, String key) throws JSONException {
      List<String> nodeNames = new ArrayList<>();

      for (int i = 0; i < nodeDetails.length(); i++) {
         JSONObject node = nodeDetails.getJSONObject(i);
         nodeNames.add(node.optString(key, null));
      }

      return nodeNames;
   }

   private static List<String> getNodeNames(List<Map> nodeDetails) {
      Iterator<Map> iterator = nodeDetails.iterator();
      List<String> nodeNames = new ArrayList<>();

      while (iterator.hasNext()) {
         Map map = iterator.next();
         nodeNames.add((String)map.get("NODE_NAME"));
      }

      return nodeNames;
   }

   private static String resolveException(Exception e, String defaultMessage) {
      String message;
      if (e instanceof ClusterException) {
         message = e.getLocalizedMessage();
         Throwable exc = (Throwable)(e.getCause() == null ? e : e.getCause());
         logger.log(Level.INFO, exc.getMessage(), exc);
      } else {
         message = defaultMessage;
         logger.log(Level.INFO, e.getMessage(), (Throwable)e);
      }

      return message;
   }

   public static void checkAndUpdateNodeStatus() {
      try {
         if (ClusterManager.getInstance().isActive()) {
            for (Map node : ClusterUtil.getAllNodeDetails()) {
               String nodeName = (String)node.get("NODE_NAME");
               boolean isPrimary = (Boolean)node.get("IS_PRIMARY");
               Address address = ClusterManager.getInstance().getAddress(nodeName);
               boolean isActive = address != null;
               boolean currentStatus = "ACTIVE".equals(ClusterUtil.getStatus(nodeName));
               if (!isActive) {
                  ClusterUtil.updateStatus(nodeName, "INACTIVE", "");
               } else if (isActive) {
                  JSONArray errors = new JSONArray();
                  if (!isPrimary) {
                     errors = checkPreConditions(address);
                  } else if (ClusterPreChecks.checkScheduler()) {
                     errors.put(adsResourceBundle.getString("ads.cluster.cluster_status.scheduler_not_running_restart_needed"));
                  }

                  if (errors.length() <= 0) {
                     ClusterUtil.updateStatus(nodeName, "ACTIVE", adsResourceBundle.getString("ads.cluster.status.server_is_up"));
                  } else {
                     StringBuffer buffer = new StringBuffer(adsResourceBundle.getString("ads.cluster.status.the_foll_errors"));

                     for (int i = 0; i < errors.length(); i++) {
                        buffer.append(errors.get(i)).append(System.lineSeparator());
                     }

                     ClusterUtil.updateStatus(nodeName, "INACTIVE", buffer.toString());
                  }
               }
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "Error in checkAndUpdateNodeStatus", (Throwable)var11);
      }
   }

   private static JSONArray checkPreConditions(Address address) {
      JSONArray errors = null;

      try {
         HashMap<String, Object> data = new HashMap<>();
         data.put("OPERATION", "CLUSTER_PRE_CONDITIONS");
         Message message = ClusterManager.getInstance().sendMessage(data, address, -1L);
         byte[] bytes = message.getBuffer();
         Map<String, Object> map = SerializationUtil.deserailize(bytes);
         errors = (JSONArray)map.get("RESPONSE_DATA");
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }

      return errors;
   }

   public static void registerPersistenceCacheRepo(ADSCacheRepoImpl adsCacheRepo) {
      adsCacheRepository = adsCacheRepo;
   }

   public static ADSCacheRepoImpl getAdsCacheRepoImpl() {
      return adsCacheRepository;
   }

   public static void removeClusterSecondary() {
      try {
         if (!ClusterUtil.isPrimaryNode()) {
            ClusterUtil.revertDBConfig();
            ClusterUtil.revertCustomerConfig();
            System.setProperty("skipDownTimeAlarm", "true");
            StartupUtil.setProductDetails("IS_CLUSTER_ENABLED", "false");
         }
      } catch (Exception var1) {
         logger.log(Level.INFO, "Exception in ClusterHandler.removeClusterSecondary", (Throwable)var1);
      }
   }

   public static void markNodesInactive(List<Address> addresses, String reason) {
      try {
         if (ClusterManager.getInstance().isActive()) {
            for (Map node : ClusterUtil.getAllNodeDetails()) {
               ClusterUtil.updateStatus((String)node.get("NODE_NAME"), "INACTIVE", reason);
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Error in checkAndUpdateNodeStatus", (Throwable)var5);
      }
   }

   public static JSONObject modifyCluster(JSONObject request) {
      JSONObject status = new JSONObject();

      try {
         if (request.optString("balancer", null) != null) {
            status.put("eSTATUS", adsResourceBundle.getString("ads.cluster.precheck.cluster_modify_only_primary"));
            return status;
         }

         JSONObject config = new JSONObject(request.optString("CONFIG", new JSONObject().toString()));
         JSONObject additionalDetails = new JSONObject();
         additionalDetails.put("CONTEXT", request.optString("CONTEXT"));
         ClusterPreChecks.modifyPreCheck(config);
         JSONArray newNodes = JSONUtil.getMatchingJSON(config.getJSONArray("SECONDARIES"), "STATE", "NEW");
         if (!JSONUtil.isNullOrEmpty(newNodes)) {
            JSONObject addStatus = addNewNodes(newNodes, additionalDetails);
            if (addStatus.has("eSTATUS")) {
               throw new ClusterException(addStatus.optString("eSTATUS", null));
            }
         }

         JSONArray updatedNodes = JSONUtil.getMatchingJSON(config.getJSONArray("SECONDARIES"), "STATE", "UPDATED");
         if (!JSONUtil.isNullOrEmpty(updatedNodes)) {
            JSONArray errors = new JSONArray();

            for (int i = 0; i < updatedNodes.length(); i++) {
               JSONObject updateStatus = updateNodeDetails(updatedNodes.getJSONObject(i));
               if (updateStatus.has("eSTATUS")) {
                  errors.put(updateStatus.optString("eSTATUS", null));
                  status.put("UPDATE", errors);
               }
            }
         }

         JSONObject balancerConfig = config.optJSONObject("BALANCER");
         BalancerHandler.updateConfig(balancerConfig, true);
         JSONArray deletedNodes = JSONUtil.getMatchingJSON(config.getJSONArray("SECONDARIES"), "STATE", "REMOVED");
         if (!JSONUtil.isNullOrEmpty(deletedNodes)) {
            JSONArray errors = new JSONArray();

            for (int ix = 0; ix < deletedNodes.length(); ix++) {
               String nodeName = deletedNodes.getJSONObject(ix).optString("NODE_NAME", null);
               JSONObject removeStatus = removeNode(nodeName);
               if (removeStatus.has("eSTATUS")) {
                  errors.put(removeStatus.optString("eSTATUS", null));
                  status.put("REMOVE", errors);
               }
            }
         }

         if (status.length() == 0) {
            status.put("sSTATUS", adsResourceBundle.getString("ads.cluster.modify_successfull"));
         }
      } catch (Exception var13) {
         String message = resolveException(var13, adsResourceBundle.getString("ads.cluster.modify.error"));

         try {
            status.put("eSTATUS", adsResourceBundle.getString("ads.cluster.common.modify_failed") + message);
         } catch (JSONException var12) {
         }

         logger.log(Level.INFO, "", (Throwable)var13);
      }

      return status;
   }

   public static synchronized JSONObject updateSchedulerNode(JSONObject request) {
      JSONObject resp = new JSONObject();

      try {
         JSONObject config = new JSONObject(request.optString("SCHEDULER_CONFIG", new JSONObject().toString()));
         String currSchedulerNode = ClusterUtil.getSchedulerNode();
         String newSchedulerNode = config.optString("SCHEDULER_NODE", null);
         if (!currSchedulerNode.equalsIgnoreCase(newSchedulerNode)) {
            if (ClusterUtil.isNodeActive(newSchedulerNode)) {
               Map<String, Object> nodeDetails = ClusterUtil.getNodeDetails(currSchedulerNode);
               nodeDetails.put("IS_SCHEDULER_NODE", false);
               ClusterUtil.updateNodeDetails(nodeDetails);
               nodeDetails = ClusterUtil.getNodeDetails(newSchedulerNode);
               nodeDetails.put("IS_SCHEDULER_NODE", true);
               ClusterUtil.updateNodeDetails(nodeDetails);
               resp.put("sSTATUS", adsResourceBundle.getString("ads.cluster.scheduler.update_sucess"));
               resp.put("RESTART_NEEDED", true);
            } else {
               resp.put("eSTATUS", adsResourceBundle.getString("ads.cluster.scheduler.node_down"));
            }
         } else {
            resp.put("sSTATUS", adsResourceBundle.getString("ads.cluster.scheduler.update_sucess"));
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }

      return resp;
   }

   public static JSONObject getSchedulerConfig() {
      JSONObject schedulerConfig = new JSONObject();

      try {
         JSONArray nodeNames = new JSONArray(getValues(JSONUtil.convertToJSONArray(ClusterUtil.getAllNodeDetails()), "NODE_NAME"));
         schedulerConfig.put("NODE_NAMES", nodeNames);
         schedulerConfig.put("SCHEDULER_NODE", ClusterUtil.getSchedulerNode());
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }

      return schedulerConfig;
   }

   public static void startClustering() {
      ClusterUtil.updateCurrentNodeDetails();
      if (ClusterUtil.isPrimaryNode()) {
         BalancerHandler.updateBalancerDetails();
         StartupUtil.setProductDetails("BALANCER_PORT", BalancerHandler.getConfig().optString("PORT"));
      }

      DataAccess.registerForMetaDataChanges(new ADSClusterMetaDataListener());

      try {
         Messenger.subscribe("SERVER_SHUTDOWN_NOTIFICATION", new ServerShutdownListener(), true, null);
      } catch (Exception var1) {
         logger.log(Level.INFO, "Cannot register server shutdown listener", var1.getMessage());
      }

      ThreadUtil.executeTask(
         new Runnable() {
            @Override
            public void run() {
               try {
                  List<String> initialHosts = ClusterUtil.getAllNodeHostNames();
                  initialHosts.addAll(ClusterUtil.getAllNodeBindAddr());
                  ClusterManager.getInstance()
                     .startCluster(initialHosts, (String)ClusterUtil.getCurrentNodeDetails().get("NODE_IP"), ClusterUtil.getCurrNodeName());
                  if (ClusterUtil.isPrimaryNode()) {
                     ClusterUtil.updateBuildNumber();
                     if (BalancerHandler.isBalancerEnabled() && !BalancerHandler.getBalancer().isRunning()) {
                        try {
                           BalancerHandler.getBalancer().start();
                        } catch (Exception var3) {
                           ClusterHandler.logger.log(Level.INFO, var3.getMessage());
                        }
                     } else {
                        ClusterHandler.logger.log(Level.INFO, "Balancer is not enabled.Hence not started");
                     }

                     ClusterUtil.setClusterParam("SHUTDOWN_DB", "false");
                     if (ClusterUtil.isFirstRestartAfterSetup()) {
                        ClusterHandler.checkAndUpdateNodeStatus();
                        ClusterHandler.restartSecondaries(null);
                        DBSynchronizer.syncWithSubscribers();
                        ClusterHandler.updateParentProduct();
                        ClusterUtil.setFirstRestartAfterSetup("false");
                     }
                  }
               } catch (Exception var4) {
                  ClusterHandler.logger.log(Level.INFO, "Error in setting up clustering - ADSFService", (Throwable)var4);
               }
            }
         }
      );
      ThreadUtil.executeTask(new Runnable() {
         @Override
         public void run() {
            FileWatcher.startWatchingFiles();
         }
      });
   }

   public static void updateParentProduct() {
      if (CommonUtil.isProductIntegrated()) {
         try {
            RestAPI restAPI = new RestAPI();
            Properties param = new Properties();
            JSONObject balancer = BalancerHandler.getConfig();
            param.put("HOST", balancer.get("IP"));
            param.put("PORT", balancer.get("PORT"));
            restAPI.execute(CommonUtil.getParentProductId(), "CLUSTER_UPDATE_PARENT_PRODUCT", param);
         } catch (Exception var3) {
            logger.log(Level.INFO, "", (Throwable)var3);
         }
      }
   }

   private static void updateParentProductWithProductHost() {
      try {
         RestAPI restAPI = new RestAPI();
         Properties param = new Properties();
         Properties props = ClusterUtil.getIPPort();
         param.put("HOST", props.getProperty("host"));
         param.put("PORT", props.getProperty("port"));
         restAPI.execute(CommonUtil.getParentProductId(), "CLUSTER_UPDATE_PARENT_PRODUCT", param);
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public static void stopClustering() {
      if (ClusterUtil.isClusteringEnabled()) {
         ClusterManager.getInstance().stop();
      }
   }

   public static JSONObject restartSchedulerNode(JSONObject reqJSON) {
      JSONObject response = new JSONObject();

      try {
         if (ClusterUtil.isSchedulerNode()) {
            restart();
         } else {
            String nodeName = ClusterUtil.getSchedulerNode();
            List<Address> addr = new ArrayList<>();
            addr.add(ClusterManager.getInstance().getAddress(nodeName));
            restartSecondaries(addr);
         }

         response.put("sSTATUS", adsResourceBundle.getString("ads.cluster.scheduler.restarting_sch_node"));
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);

         try {
            response.put("eSTATUS", adsResourceBundle.getString("ads.cluster.scheduler.error_restarting"));
         } catch (JSONException var4) {
            logger.log(Level.INFO, "", (Throwable)var5);
         }
      }

      return response;
   }

   private static Properties getCustomerConfigData() {
      Properties conf = new Properties();

      try {
         String customerConfig = System.getProperty("server.home") + File.separator + "conf" + File.separator + "customer-config.xml";
         ConfigurationParser configParser = new ConfigurationParser(customerConfig);
         HashMap<String, String> configValues = configParser.getConfigurationValues();
         HashMap<String, Properties> configProps = configParser.getConfigurationProps();
         conf.put("CONFIG_VALUES", configValues);
         conf.put("CONFIG_PROPS", configProps);
      } catch (Exception var5) {
         logger.log(Level.INFO, "");
      }

      return conf;
   }

   static {
      try {
         adsResourceBundle = I18N.getInstance().getBundle();
      } catch (Exception var1) {
         logger.log(Level.INFO, "{0}", var1.getMessage());
      }
   }
}
