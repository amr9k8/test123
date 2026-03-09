package com.manageengine.ads.fw.onpremise.loadbalancing;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.service.ServiceUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.ReadOnlyPersistence;
import com.adventnet.persistence.Row;
import com.adventnet.taskengine.internal.TaskEngineService;
import com.manageengine.ads.fw.authentication.ADSProductAuthenticator;
import com.manageengine.ads.fw.iprestriction.IPRestrictionFilter;
import com.manageengine.ads.fw.onpremise.loadbalancing.balancer.BalancerHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.FileUtil;
import com.manageengine.ads.fw.util.ProcessUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.transaction.Transaction;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ClusterUtil {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static Boolean isPrimary = null;
   private static Map<String, Object> primaryNodeDetails = null;
   private static Boolean isAllowedToServeRequests = true;
   private static Boolean isClusteringEnabled = null;

   public static Boolean isPrimaryNode() {
      try {
         if (isPrimary == null) {
            Map<String, Object> primaryNodeDetails = getPrimaryNodeDetails();
            Map<String, Object> currNodeDetails = getCurrentNodeDetails();
            int primaryNodePort = (Integer)primaryNodeDetails.get("NODE_PORT");
            int currentNodePort = (Integer)currNodeDetails.get("NODE_PORT");
            String primaryNodeHost = (String)primaryNodeDetails.get("NODE_IP");
            String currHost = (String)currNodeDetails.get("NODE_IP");
            isPrimary = primaryNodePort == currentNodePort && currHost.equalsIgnoreCase(primaryNodeHost);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error in ClusterUtil.isPrimaryNode ", (Throwable)var6);
         isPrimary = false;
      }

      return isPrimary;
   }

   public static Map<String, Object> getPrimaryNodeDetails() {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSClusterNodeDetails", "IS_PRIMARY"), Boolean.TRUE, 0);
         primaryNodeDetails = getNodeDetails(criteria).get(0);
      } catch (Exception var1) {
         logger.log(Level.INFO, "Exception in getPrimaryNodeDetails", (Throwable)var1);
      }

      return primaryNodeDetails;
   }

   public static Map<String, Object> getCurrentNodeDetails() {
      Map<String, Object> currNodeDetails = new HashMap<>();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSClusterNodeDetails", "NODE_NAME"), getCurrNodeName(), 0);
         currNodeDetails = getNodeDetails(criteria).get(0);
      } catch (Exception var2) {
         logger.log(Level.INFO, "Error in com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil.getCurrentNodeDetails", (Throwable)var2);
      }

      return currNodeDetails;
   }

   public static boolean isClusteringEnabled() {
      if (!isLoadBalancingFeatureEnabled()) {
         return false;
      } else {
         String isEnabled = getClusterParam("IS_CLUSTER_ENABLED");
         isClusteringEnabled = Objects.equals(isEnabled, "true");
         return isClusteringEnabled;
      }
   }

   public static boolean isLoadBalancingFeatureEnabled() {
      return FeatureUtil.getFeatureDetails("LOAD_BALANCING").optBoolean("IS_ENABLED");
   }

   public static boolean isClusteringEnabledAndActive() {
      return isClusteringEnabled() && ClusterManager.getInstance().isActive();
   }

   public static boolean isClusteringActive() {
      return ClusterManager.getInstance().isActive();
   }

   public static List<Map<String, Object>> getAllNodeDetails() {
      List<Map<String, Object>> allNodeDetails = new ArrayList<>();

      try {
         allNodeDetails = getNodeDetails((Criteria)null);
      } catch (Exception var2) {
         logger.log(Level.INFO, "Error in ClusterUtil.getAllNodeDetails", (Throwable)var2);
      }

      return allNodeDetails;
   }

   public static void removeCacheOnOtherNodes(Object data) {
      try {
         HashMap<String, Object> hashMap = new HashMap<>();
         hashMap.put("OPERATION", "REMOVE_CACHE");
         hashMap.put("DATA", data);
         ClusterManager.getInstance().sendMessageAsync(hashMap, null);
      } catch (Exception var2) {
         logger.log(Level.INFO, "Error while sending cache changes", (Throwable)var2);
      }
   }

   public static void clearCacheOnOtherNodes(Object data) {
      try {
         HashMap<String, Object> hashMap = new HashMap<>();
         hashMap.put("OPERATION", "CLEAR_CACHE");
         hashMap.put("DATA", data);
         ClusterManager.getInstance().sendMessageAsync(hashMap, null);
      } catch (Exception var2) {
         logger.log(Level.INFO, "Error while sending cache changes", (Throwable)var2);
      }
   }

   public static void reInitLogForwarderInCluster() {
      try {
         HashMap<String, Object> hashMap = new HashMap<>();
         hashMap.put("OPERATION", "REINIT_LOGFORWARDER");
         ClusterManager.getInstance().sendMessageAsync(hashMap, null);
      } catch (Exception var1) {
         logger.log(Level.INFO, "Exception while reinitializing log forwarder in cluster");
      }
   }

   public static void saveNodeDetails(JSONArray nodes) throws DataAccessException, JSONException {
      if (nodes == null) {
         throw new IllegalArgumentException("Invalid node details");
      } else {
         for (int i = 0; i < nodes.length(); i++) {
            JSONObject details = nodes.getJSONObject(i);
            addNode(details);
         }
      }
   }

   public static void addNode(JSONObject nodeDetails) throws DataAccessException, JSONException {
      Criteria criteria = new Criteria(Column.getColumn("ADSClusterNodeDetails", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
      criteria = criteria.and(new Criteria(Column.getColumn("ADSClusterNodeDetails", "NODE_NAME"), nodeDetails.optString("NODE_NAME", null), 0));
      DataObject clusterDetailsDO = CommonUtil.getPersistence(new boolean[0]).get("ADSClusterNodeDetails", criteria);
      if (clusterDetailsDO.isEmpty()) {
         Row row = new Row("ADSClusterNodeDetails");
         row.set("PRODUCT_ID", CommonUtil.getProductId());
         row.set("NODE_NAME", nodeDetails.optString("NODE_NAME", null));
         row.set("NODE_PORT", nodeDetails.getInt("NODE_PORT"));
         row.set("NODE_IP", nodeDetails.optString("NODE_IP", null));
         row.set("NODE_PROTOCOL", nodeDetails.optString("NODE_PROTOCOL", null));
         row.set("IS_PRIMARY", nodeDetails.getBoolean("IS_PRIMARY"));
         row.set("IS_SCHEDULER_NODE", nodeDetails.getBoolean("IS_SCHEDULER_NODE"));
         clusterDetailsDO.addRow(row);
         CommonUtil.getPersistence(new boolean[0]).add(clusterDetailsDO);
         updateStatus((String)nodeDetails.get("NODE_NAME"), "INACTIVE", "");
      }
   }

   public static void updateNodeDetails(Map<String, Object> nodeDetails) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("ADSClusterNodeDetails", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
      criteria = criteria.and(new Criteria(Column.getColumn("ADSClusterNodeDetails", "NODE_NAME"), nodeDetails.get("NODE_NAME"), 0));
      DataObject clusterDetailsDO = CommonUtil.getPersistence(new boolean[0]).get("ADSClusterNodeDetails", criteria);
      Row row = clusterDetailsDO.getRow("ADSClusterNodeDetails", criteria);
      row.set("NODE_PORT", nodeDetails.get("NODE_PORT"));
      row.set("NODE_IP", nodeDetails.get("NODE_IP"));
      row.set("NODE_PROTOCOL", nodeDetails.get("NODE_PROTOCOL"));
      row.set("IS_PRIMARY", nodeDetails.get("IS_PRIMARY"));
      row.set("IS_SCHEDULER_NODE", nodeDetails.get("IS_SCHEDULER_NODE"));
      clusterDetailsDO.updateRow(row);
      CommonUtil.getPersistence(new boolean[0]).update(clusterDetailsDO);
   }

   public static void updateStatus(String nodeName, String status, String description) throws DataAccessException {
      Long nodeId = getNodeId(nodeName);
      Criteria criteria = new Criteria(Column.getColumn("ADSClusterNodeStatus", "NODE_ID"), nodeId, 0);
      DataObject statusDO = CommonUtil.getPersistence(new boolean[0]).get("ADSClusterNodeStatus", criteria);
      if (statusDO.isEmpty()) {
         Row row = new Row("ADSClusterNodeStatus");
         row.set("NODE_ID", nodeId);
         row.set("STATUS", status);
         row.set("DESCRIPTION", description);
         statusDO.addRow(row);
         CommonUtil.getPersistence(new boolean[0]).add(statusDO);
      } else {
         Row row = statusDO.getRow("ADSClusterNodeStatus");
         row.set("STATUS", status);
         row.set("DESCRIPTION", description);
         statusDO.updateRow(row);
         CommonUtil.getPersistence(new boolean[0]).update(statusDO);
      }
   }

   public static String getStatus(String nodeName) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("ADSClusterNodeStatus", "NODE_ID"), getNodeId(nodeName), 0);
      DataObject statusDO = CommonUtil.getPersistence(new boolean[0]).get("ADSClusterNodeStatus", criteria);
      return !statusDO.isEmpty() ? (String)statusDO.getFirstValue("ADSClusterNodeStatus", "STATUS") : "INACTIVE";
   }

   private static long getNodeId(String nodeName) {
      return (Long)getNodeDetails(nodeName).get("NODE_ID");
   }

   public static List<Long> getNodeIds(List<String> nodeNames) {
      List<Long> nodeIds = new ArrayList<>();

      for (int i = 0; i < nodeNames.size(); i++) {
         nodeIds.add(getNodeId(nodeNames.get(i)));
      }

      return nodeIds;
   }

   public static String getNodename(Long nodeId) {
      Criteria criteria = new Criteria(Column.getColumn("ADSClusterNodeDetails", "NODE_ID"), nodeId, 0);
      return (String)getNodeDetails(criteria).get(0).get("NODE_NAME");
   }

   public static Map<String, Object> getNodeDetails(String nodeName) {
      return getNodeDetails(CommonUtil.getProductId().toString(), nodeName);
   }

   public static Map<String, Object> getNodeDetails(String productId, String nodeName) {
      Map<String, Object> map = new HashMap<>();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSClusterNodeDetails", "PRODUCT_ID"), productId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSClusterNodeDetails", "NODE_NAME"), nodeName, 0));
         DataObject clusterDetailsDO = CommonUtil.getPersistence(new boolean[0]).get("ADSClusterNodeDetails", criteria);
         Row row = clusterDetailsDO.getRow("ADSClusterNodeDetails", criteria);

         for (String key : row.getColumns()) {
            map.put(key, row.get(key));
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Exception in getNodeDetails", (Throwable)var9);
      }

      return map;
   }

   public static void removeNode(Map<String, Object> nodeToRemove) {
      if (nodeToRemove == null) {
         throw new IllegalArgumentException("nodeToRemove cannot be null");
      } else {
         try {
            Criteria criteria = new Criteria(Column.getColumn("ADSClusterNodeDetails", "PRODUCT_ID"), nodeToRemove.get("PRODUCT_ID"), 0);
            criteria = criteria.and(new Criteria(Column.getColumn("ADSClusterNodeDetails", "NODE_NAME"), nodeToRemove.get("NODE_NAME"), 0));
            CommonUtil.getPersistence(new boolean[0]).delete(criteria);
         } catch (Exception var2) {
            logger.log(Level.INFO, "Exception while deleting node details in ClusterUtil.removeNode ", (Throwable)var2);
         }
      }
   }

   public static String getCurrNodeName() {
      return StartupUtil.getProductDetails("NODE_NAME", null);
   }

   public static Long getCurrNodeID() {
      return getNodeId(getCurrNodeName());
   }

   public static void setClusterParam(String key, String value) {
      Criteria criteria = new Criteria(Column.getColumn("ADSClusterParams", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
      Criteria criteria1 = new Criteria(Column.getColumn("ADSClusterParams", "PARAM_NAME"), key, 0);

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSClusterParams", criteria.and(criteria1));
         Row row = null;
         if (dataObject.isEmpty()) {
            row = new Row("ADSClusterParams");
            row.set("PRODUCT_ID", CommonUtil.getProductId());
            row.set("PARAM_NAME", key);
            row.set("PARAM_VALUE", value);
            dataObject.addRow(row);
         } else {
            row = dataObject.getFirstRow("ADSClusterParams");
            row.set("PARAM_VALUE", value);
            dataObject.updateRow(row);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dataObject);
      } catch (DataAccessException var6) {
         logger.log(Level.INFO, "Exception in setClusterParam", (Throwable)var6);
      }
   }

   public static String getClusterParam(String key) {
      try {
         ReadOnlyPersistence pers = CommonUtil.getCachedPersistence();
         Criteria criteria = new Criteria(Column.getColumn("ADSClusterParams", "PRODUCT_ID"), CommonUtil.getProductId(), 0);
         Criteria criteria1 = new Criteria(Column.getColumn("ADSClusterParams", "PARAM_NAME"), key, 0);
         DataObject dataObject = pers.get("ADSClusterParams", criteria.and(criteria1));
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSClusterParams");
            return (String)row.get("PARAM_VALUE");
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error in ClusterUtil.getClusterParam", (Throwable)var6);
      }

      return null;
   }

   public static String getClusterParam(String key, String defaultValue) {
      String val = getClusterParam(key);
      return val != null ? val : defaultValue;
   }

   public static Long getClusterParam(String key, Long defaultValue) {
      Long val = null;

      try {
         String param = getClusterParam(key);
         if (param != null) {
            val = Long.parseLong(param);
         }
      } catch (Exception var4) {
         logger.info("Parsing exception while fetching cluster param" + var4.getMessage());
      }

      return val != null ? val : defaultValue;
   }

   public static Boolean getClusterParam(String key, Boolean defaultValue) {
      Boolean val = Boolean.parseBoolean(getClusterParam(key));
      return val != null ? val : defaultValue;
   }

   public static List<Map<String, Object>> getSecondaryNodeDetails() {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSClusterNodeDetails", "IS_PRIMARY"), Boolean.FALSE, 0);
         return getNodeDetails(criteria);
      } catch (Exception var1) {
         logger.log(Level.INFO, "Error in com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil.getSecondaryNodeDetails");
         return null;
      }
   }

   private static ArrayList<Map<String, Object>> getNodeDetails(Criteria criteria) {
      ArrayList<Map<String, Object>> nodeDetails = new ArrayList<>();
      Connection conn = null;
      DataSet ds = null;
      Transaction tx = null;

      try {
         tx = DataAccess.getTransactionManager().suspend();
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSClusterNodeDetails"));
         Join join = new Join("ADSClusterNodeDetails", "ADSClusterNodeStatus", new String[]{"NODE_ID"}, new String[]{"NODE_ID"}, 2);
         selectQuery.addSortColumn(new SortColumn("ADSClusterNodeDetails", "NODE_NAME", true));
         selectQuery.addJoin(join);
         selectQuery.addSelectColumn(Column.getColumn(null, "*"));
         if (criteria != null) {
            selectQuery.setCriteria(criteria);
         }

         RelationalAPI relAPI = RelationalAPI.getInstance();
         conn = relAPI.getConnection();
         ds = relAPI.executeQuery(selectQuery, conn);

         while (ds.next()) {
            HashMap<String, Object> node = new HashMap<>();
            node.put("NODE_NAME", ds.getValue("NODE_NAME"));
            node.put("NODE_PROTOCOL", ds.getValue("NODE_PROTOCOL"));
            node.put("NODE_IP", ds.getValue("NODE_IP"));
            node.put("NODE_PORT", ds.getValue("NODE_PORT"));
            node.put("IS_SCHEDULER_NODE", ds.getValue("IS_SCHEDULER_NODE"));
            node.put("IS_PRIMARY", ds.getValue("IS_PRIMARY"));
            node.put("STATUS", ds.getValue("STATUS"));
            node.put("DESCRIPTION", ds.getValue("DESCRIPTION"));
            node.put("PRODUCT_ID", ds.getValue("PRODUCT_ID"));
            nodeDetails.add(node);
         }
      } catch (Exception var17) {
         logger.log(Level.INFO, var17.getMessage());
      } finally {
         CommonUtil.closeSilently(new AutoCloseable[]{conn, ds});

         try {
            if (tx != null) {
               DataAccess.getTransactionManager().resume(tx);
            }
         } catch (Exception var16) {
         }
      }

      return nodeDetails;
   }

   public static List<String> getAllNodeHostNames() {
      List<Map<String, Object>> allNodeDetails = getAllNodeDetails();
      List<String> hostNames = new ArrayList<>();

      for (Map nodeData : allNodeDetails) {
         hostNames.add((String)nodeData.get("NODE_IP"));
      }

      return hostNames;
   }

   public static List<String> getAllNodeNames() {
      List<Map<String, Object>> allNodeDetails = getAllNodeDetails();
      List<String> hostNames = new ArrayList<>();

      for (Map nodeData : allNodeDetails) {
         hostNames.add((String)nodeData.get("NODE_NAME"));
      }

      return hostNames;
   }

   public static void updateBuildNumber() {
      String buildNo = CommonUtil.getBuildNumber();
      setClusterParam("PRIMARY_BUILD_NO", buildNo);
   }

   public static void allowToServeRequests(boolean allow) {
      isAllowedToServeRequests = allow;
   }

   public static boolean isIsAllowedToServeRequests() {
      return isAllowedToServeRequests;
   }

   public static JSONObject authenticate(String userName, String password) throws Exception {
      JSONObject status = new JSONObject();

      try {
         status.put("STATUS", "error");
         String authenticatorClass = CommonUtil.getProductParamValue("PRODUCT_AUTHENTICATION_CLASS");
         ADSProductAuthenticator authenticator = authenticatorClass == null
            ? new ADSProductAuthenticator()
            : (ADSProductAuthenticator)Class.forName(authenticatorClass).newInstance();
         if (authenticator.isProductSuperAdmin(userName, password)) {
            status.put("STATUS", "success");
         }
      } catch (Exception var5) {
         status.put("STATUS", "error");
         logger.log(Level.SEVERE, "Exception in ClusterUtil.authenticate() -> {0}", var5.getMessage());
      }

      return status;
   }

   public static Boolean isBundledDB() throws ClusterException {
      return "false".equals(getClusterParam("IS_EXTERNAL_DB", "false"));
   }

   public static boolean isSchedulerNode() {
      return (Boolean)getCurrentNodeDetails().get("IS_SCHEDULER_NODE");
   }

   public static String getPGSQLServiceName() {
      return getClusterParam("PGSQL_SERVICE_NAME", CommonUtil.getProductName().replace(" ", "") + "PostgresService");
   }

   public static void installPostgresAsService(String serviceName, String port) {
      try {
         removePostgresService(serviceName);
         logger.log(Level.INFO, "ClusterUtil.installPostgresService({0}) -> serviceName : {1}", new Object[]{port, serviceName});
         String path = new File(new File("").getAbsolutePath()).getParent();
         logger.log(Level.INFO, "ClusterUtil.installPostgresService(port) -> path : {0}", path);
         String pgServiceCmd = ".." + File.separator + "pgsql" + File.separator + "bin" + File.separator + "pg_ctl.exe";
         String pgServiceCmdParams = "register -N "
            + serviceName
            + " -D '"
            + path
            + ""
            + File.separator
            + "pgsql"
            + File.separator
            + "data' -o '-p"
            + port
            + "'";
         HashMap output = ProcessUtil.executeAndGetOutputAndExitCode(true, pgServiceCmd, pgServiceCmdParams);
         int errorCode = (Integer)output.get("exitCode");
         if (errorCode != 0) {
            logger.log(Level.SEVERE, "ClusterUtil.installPostgresService(port) -> errorCode : {0}", errorCode);
         }

         if (CommonUtil.getProductParamBooleanValue(CommonUtil.getProductId(), "SKIP_PGSERVICE_STARTUP_IN_WRAPPER")) {
            logger.log(Level.INFO, "Skipped postgres service startup in wrapper");
         } else {
            ArrayList<String> wrapperCommands = getPGServiceWrapperEntries(serviceName);
            FileUtil.writeLines(new File(ClusterConstants.WRAPPER_CONF_PATH), Charset.defaultCharset(), wrapperCommands, null, true);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Error in installPostgresAsService", (Throwable)var8);
      }
   }

   public static void removePostgresService(String serviceName) {
      try {
         logger.info("Trying to remove postgres service - " + serviceName);
         ArrayList<String> wrapperCommands = getPGServiceWrapperEntries(serviceName);
         FileUtil.removeLinesFromFile(new File(ClusterConstants.WRAPPER_CONF_PATH), wrapperCommands);
         ProcessUtil.execute(true, "net", " stop " + serviceName);
         HashMap output = ProcessUtil.executeAndGetOutputAndExitCode(true, "sc", " delete " + serviceName);
         int errorCode = (Integer)output.get("exitCode");
         if (errorCode != 0) {
            logger.log(Level.SEVERE, "ClusterUtil.removePostgresService() -> errorCode : {0}", errorCode);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in ClusterUtil.removePostgresService", (Throwable)var4);
      }
   }

   private static ArrayList<String> getPGServiceWrapperEntries(String serviceName) {
      String header = "# CLUSTER PGSQL SERVICE";
      ArrayList<String> wrapperCommands = new ArrayList<>();
      wrapperCommands.add(System.lineSeparator() + header);
      wrapperCommands.add("#properties.on_overwrite.loglevel=DEBUG");
      wrapperCommands.add("wrapper.event.jvm_prelaunch.command.argv.1=.." + File.separator + "bin" + File.separator + "RunAsAdmin.exe");
      wrapperCommands.add("wrapper.event.jvm_prelaunch.command.argv.2=\"net\"");
      wrapperCommands.add("wrapper.event.jvm_prelaunch.command.argv.3=\"start " + serviceName + "\"");
      wrapperCommands.add("wrapper.event.jvm_prelaunch.command.block=TRUE");
      wrapperCommands.add("wrapper.event.jvm_prelaunch.command.on_exit.0=CONTINUE");
      wrapperCommands.add("wrapper.event.jvm_prelaunch.command.on_exit.default=CONTINUE");
      wrapperCommands.add(System.lineSeparator() + header);
      return wrapperCommands;
   }

   public static boolean isPrimaryNodeAPI(String requestURI) {
      String primaryAPIPattern = getClusterParam("PRIMARY_NODE_API_PATTERN", "/servlet/UpdateProductDetails.*|/RestAPI/Synchronize.*|/RestAPI/FetchEvents/*");
      return requestURI.matches(primaryAPIPattern);
   }

   public static boolean isPrimaryNodeActive() {
      boolean result = false;

      try {
         String name = (String)getPrimaryNodeDetails().get("NODE_NAME");
         if (ClusterManager.getInstance().getAddress(name) != null) {
            result = true;
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }

      return result;
   }

   public static boolean isFileUpdateAllowed() {
      return !isClusteringEnabled() || isPrimaryNodeActive();
   }

   public static HashMap<String, Object> constructData(String operation) {
      HashMap<String, Object> data = new HashMap<>();
      data.put("OPERATION", operation);
      return data;
   }

   public static HashMap<String, Object> constructData(String operation, Object data) {
      HashMap<String, Object> map = new HashMap<>();
      map.put("OPERATION", operation);
      map.put("DATA", data);
      return map;
   }

   static void backupDBConfig() {
      try {
         File file = new File(getDBParamsConfPath());
         File bkpFile = new File(getDBParamsConfPath() + ".clusterbkp");
         bkpFile.getAbsoluteFile().createNewFile();
         Files.copy(file.toPath(), bkpFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }
   }

   static void revertDBConfig() {
      try {
         File file = new File(getDBParamsConfPath());
         File bkpFile = new File(getDBParamsConfPath() + ".clusterbkp");
         Files.copy(bkpFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
      } catch (Exception var2) {
         logger.log(Level.INFO, "Error logged in revertDBConfig()" + var2.getMessage(), (Throwable)var2);
      }
   }

   public static String getUpdatedDBConnUrl(String origUrl, String replaceHost, String replacePort) throws ClusterException {
      if (origUrl.contains("postgresql")) {
         return origUrl.replaceAll("://(.*):(\\d+)/", "://" + replaceHost + ":" + replacePort + "/");
      } else if (origUrl.contains("sqlserver")) {
         return origUrl.replaceAll("://(.*):(\\d+);", "://" + replaceHost + ":" + replacePort + ";");
      } else if (origUrl.contains("mysql")) {
         return origUrl.replaceAll("://(.*):(\\d+)/", "://" + replaceHost + ":" + replacePort + "/");
      } else {
         throw new ClusterException("ads.cluster.invalid_database_url");
      }
   }

   public static void updateCurrentNodeDetails() {
      try {
         Properties props = getIPPort();
         String port = props.getProperty("port");
         String ip = props.getProperty("host");
         String protocol = props.getProperty("protocol");
         Map<String, Object> currNodeDetails = getCurrentNodeDetails();
         currNodeDetails.put("NODE_IP", ip);
         currNodeDetails.put("NODE_PORT", port);
         currNodeDetails.put("NODE_PROTOCOL", protocol);
         updateNodeDetails(currNodeDetails);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Error in updateCurrentNodeDetails", (Throwable)var5);
      }
   }

   public static Properties getIPPort() {
      Properties props = new Properties();

      try {
         JSONObject connSettings = new XMLHandler("server.xml").getConnectionSettings();
         String hostName = StartupUtil.getProductDetails("HOST", null);
         if (hostName == null) {
            hostName = InetAddress.getLocalHost().getHostName();
         }

         String port = "";
         if (connSettings != null && connSettings.optString("SSL", "").equals("TRUE")) {
            port = connSettings.optString("HTTPS", "443");
            props.put("protocol", "https");
         } else {
            port = connSettings.optString("HTTP", "80");
            props.put("protocol", "http");
         }

         props.put("host", hostName);
         props.put("port", port);
      } catch (UnknownHostException var4) {
         logger.log(Level.INFO, "Error while getting hostname", (Throwable)var4);
      }

      return props;
   }

   public static void backupCustomerConfig() {
      try {
         createCustomerConfigIfNotFound();
         String filePath = System.getProperty("server.home") + File.separator + "conf" + File.separator + "customer-config.xml";
         File file = new File(filePath);
         File bkpFile = new File(filePath + ".clusterbkp");
         if (bkpFile.exists()) {
            bkpFile.delete();
         }

         bkpFile.getAbsoluteFile().createNewFile();
         Files.copy(file.toPath(), bkpFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public static void revertCustomerConfig() {
      try {
         String filePath = System.getProperty("server.home") + File.separator + "conf" + File.separator + "customer-config.xml";
         File file = new File(filePath);
         File bkpFile = new File(filePath + ".clusterbkp");
         Files.copy(bkpFile.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
      } catch (Exception var3) {
         logger.log(Level.INFO, "Error logged in revertCustomerConfig" + var3.getMessage(), (Throwable)var3);
      }
   }

   public static void writeToFile(String fullPath, byte[] fileContent, Long lastModified) throws IOException {
      File file = new File(fullPath);
      file.getParentFile().mkdirs();
      file.getAbsoluteFile().createNewFile();

      try (FileOutputStream fis = new FileOutputStream(file)) {
         fis.write(fileContent);
         if (lastModified != null) {
            file.setLastModified(lastModified);
         }
      } catch (Exception var17) {
         logger.log(Level.INFO, "", (Throwable)var17);
      }
   }

   public static String getPrimaryUrl() {
      try {
         Map<String, Object> primary = getPrimaryNodeDetails();
         return primary.get("NODE_PROTOCOL") + "://" + primary.get("NODE_IP") + ":" + primary.get("NODE_PORT") + "/";
      } catch (Exception var1) {
         logger.log(Level.INFO, "", (Throwable)var1);
         return "";
      }
   }

   public static String getPrimaryNodeName() {
      try {
         return (String)getPrimaryNodeDetails().get("NODE_NAME");
      } catch (Exception var1) {
         logger.log(Level.INFO, "", (Throwable)var1);
         return null;
      }
   }

   public static int getClusterSize() {
      try {
         return CommonUtil.getPersistence(new boolean[0]).get("ADSClusterNodeDetails", (Criteria)null).size("ADSClusterNodeDetails");
      } catch (DataAccessException var1) {
         logger.log(Level.INFO, "", (Throwable)var1);
         return -1;
      }
   }

   public static void setFileLastModifiedTime(String file, Long lastModTime) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSClusterFileHistory", "FILE_PATH"), file, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSClusterFileHistory", criteria);
         if (dataObject.isEmpty()) {
            Row row = new Row("ADSClusterFileHistory");
            row.set("FILE_PATH", file);
            row.set("LAST_MODIFIED_TIME", lastModTime);
            dataObject.addRow(row);
            CommonUtil.getPersistence(new boolean[0]).add(dataObject);
         } else {
            Row row = dataObject.getFirstRow("ADSClusterFileHistory");
            row.set("LAST_MODIFIED_TIME", lastModTime);
            dataObject.updateRow(row);
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }
   }

   public static Long getFileLastModified(String file) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSClusterFileHistory", "FILE_PATH"), file, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSClusterFileHistory", criteria);
         if (!dataObject.isEmpty()) {
            return (Long)dataObject.getFirstValue("ADSClusterFileHistory", "LAST_MODIFIED_TIME");
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }

      return null;
   }

   public static boolean isNodeActive(String nodeName) {
      return ClusterManager.getInstance().getAddress(nodeName) != null;
   }

   public static void resetClusterFileHistory() {
      try {
         DeleteQuery query = new DeleteQueryImpl("ADSClusterFileHistory");
         CommonUtil.getPersistence(new boolean[0]).delete(query);
      } catch (Exception var1) {
         logger.log(Level.INFO, "", (Throwable)var1);
      }
   }

   public static String getSchedulerNode() {
      Criteria criteria = new Criteria(Column.getColumn("ADSClusterNodeDetails", "IS_SCHEDULER_NODE"), Boolean.TRUE, 0);
      Map<String, Object> schedulerNode = getNodeDetails(criteria).get(0);
      return (String)schedulerNode.get("NODE_NAME");
   }

   public static void addFileVsNode(String filePath, String nodeName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSClusterFileHistory", "FILE_PATH"), filePath, 0);
         DataObject historyDO = CommonUtil.getPersistence(new boolean[0]).get("ADSClusterFileHistory", criteria);
         Long id = (Long)historyDO.getFirstValue("ADSClusterFileHistory", "ID");
         Criteria fileVsNode = new Criteria(Column.getColumn("ADSClusterFileVsNode", "FILE_HISTORY_ID"), id, 0);
         DataObject fileVsNodeDO = CommonUtil.getPersistence(new boolean[0]).get("ADSClusterFileVsNode", fileVsNode);
         if (fileVsNodeDO.isEmpty()) {
            Row row = new Row("ADSClusterFileVsNode");
            row.set("FILE_HISTORY_ID", id);
            row.set("NODE_ID", getNodeId(nodeName));
            fileVsNodeDO.addRow(row);
            CommonUtil.getPersistence(new boolean[0]).add(fileVsNodeDO);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in addFileVsNode --- Msg:{0}", var8.getMessage());
      }
   }

   public static void removeFileVsNode(String filePath, String nodeName) {
      try {
         List<String> tables = new ArrayList<>();
         tables.add("ADSClusterFileHistory");
         tables.add("ADSClusterFileVsNode");
         Criteria fileHistCriteria = new Criteria(Column.getColumn("ADSClusterFileHistory", "FILE_PATH"), filePath, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(tables, fileHistCriteria);
         dO.deleteRows("ADSClusterFileVsNode", new Criteria(Column.getColumn("ADSClusterFileVsNode", "NODE_ID"), getNodeId(nodeName), 0));
         CommonUtil.getPersistence(new boolean[0]).update(dO);
      } catch (Exception var5) {
         logger.log(Level.INFO, var5.getMessage());
      }
   }

   public static void stopAndIgnoreScheduler() throws Exception {
      logger.log(Level.INFO, "Inside stopAndIgnoreScheduler...");
      TaskEngineService service = (TaskEngineService)ServiceUtil.lookup("TaskEngineService");
      service.stop();
      System.setProperty("ignore.scheduler", "true");
   }

   public static String getMETrackAudit() {
      JSONObject data = new JSONObject();

      try {
         data.put("IS_LOADBALANCING_ENABLED", isClusteringEnabled());
         if (isClusteringEnabled()) {
            data.put("LOAD_BALANCING_NODES", getAllNodeDetails().size());
            data.put("DB_NAME", RelationalAPI.getInstance().getDBAdapter().getDBType());
            data.put("IS_BUNDLED_DB", isBundledDB());
            data.put("SCHEDULER_NODE_NAME", getSchedulerNode());
         } else {
            data.put("LOAD_BALANCING_NODES", "NA");
            data.put("DB_NAME", "NA");
            data.put("IS_BUNDLED_DB", "NA");
            data.put("SCHEDULER_NODE_NAME", "NA");
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }

      return data.toString();
   }

   public static List<? extends String> getAllNodeBindAddr() {
      List<String> addrs = new ArrayList<>();

      try {
         List<Map<String, Object>> allNodeDetails = getAllNodeDetails();

         for (int i = 0; i < allNodeDetails.size(); i++) {
            String nodeName = (String)allNodeDetails.get(i).get("NODE_NAME");
            String addr = getClusterParam("BIND_ADDR_" + nodeName);
            if (addr != null) {
               addrs.add(addr);
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return addrs;
   }

   public static synchronized boolean isFirstRestartAfterSetup() {
      String isFirstStartup = getClusterParam("IS_FIRST_RESTART_AFTER_SETUP", "false");
      return Objects.equals(isFirstStartup, "true");
   }

   public static void setFirstRestartAfterSetup(String value) {
      setClusterParam("IS_FIRST_RESTART_AFTER_SETUP", value);
   }

   public static synchronized boolean isFirstRestartAfterClusterRemoval() {
      String isFirstStartup = getClusterParam("IS_FIRST_RESTART_AFTER_REMOVAL", "false");
      return Objects.equals(isFirstStartup, "true");
   }

   public static void setFirstRestartAfterClusterRemoval(String value) {
      setClusterParam("IS_FIRST_RESTART_AFTER_REMOVAL", value);
   }

   static boolean createCustomerConfigIfNotFound() {
      FileWriter writer = null;
      boolean isCreated = false;

      try {
         String customerConfig = System.getProperty("server.home") + File.separator + "conf" + File.separator + "customer-config.xml";
         File customerConfigFile = new File(customerConfig);
         if (!customerConfigFile.getAbsoluteFile().exists()) {
            isCreated = customerConfigFile.getAbsoluteFile().createNewFile();
            writer = new FileWriter(customerConfigFile);
            writer.write("<?xml version=\"1.0\" encoding=\"UTF-8\"?><extended-configurations></extended-configurations>");
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "");
      } finally {
         CommonUtil.closeSilently(new AutoCloseable[]{writer});
      }

      return isCreated;
   }

   public static String getDBParamsConfPath() {
      return System.getProperty("databaseparams.file", System.getProperty("server.home") + File.separator + "conf" + File.separator + "database_params.conf");
   }

   public static boolean isAnyLoadBalancingNode(HttpServletRequest request) {
      boolean isMatches = false;
      if (!isClusteringEnabled()) {
         return isMatches;
      } else {
         String addr = IPRestrictionFilter.getProxyHeader(request);
         addr = addr != null ? addr : request.getRemoteAddr();
         return isAnyLoadBalancingNodeIp(addr);
      }
   }

   private static boolean isAnyLoadBalancingNodeIp(String addr) {
      boolean isAnyMatch = false;
      if (addr != null) {
         List<String> nodeHosts = getAllNodeHostNames();

         for (int i = 0; i < nodeHosts.size(); i++) {
            String nodeIp = nodeHosts.get(i);
            InetAddress[] addresses = null;

            try {
               addresses = InetAddress.getAllByName(nodeIp);
            } catch (UnknownHostException var8) {
               logger.log(Level.INFO, var8.getMessage());
            }

            if (addresses != null) {
               for (int j = 0; j < addresses.length; j++) {
                  InetAddress ip = addresses[j];
                  if (addr.equalsIgnoreCase(ip.getHostAddress())) {
                     isAnyMatch = true;
                     break;
                  }
               }
            }
         }
      }

      return isAnyMatch;
   }

   public static void setClusterPrimaryUpdatedBuildNo(int buildNo) throws DataAccessException {
      if ("true".equalsIgnoreCase(StartupUtil.getProductDetails("IS_CLUSTER_ENABLED", null))
         && "true".equalsIgnoreCase(StartupUtil.getProductDetails("IS_CLUSTER_PRIMARY", null))) {
         logger.log(Level.INFO, "Since this is a primary node, updating latest build number{0}", buildNo);
         DataObject dataObject = DataAccess.get(
            "ADSClusterParams", new Criteria(Column.getColumn("ADSClusterParams", "PARAM_NAME"), "CLUSTER_PRIMARY_UPDATED_BUILD_NO", 0)
         );
         if (dataObject.isEmpty()) {
            Row row = new Row("ADSClusterParams");
            row.set("PRODUCT_ID", CommonUtil.getProductId());
            row.set("PARAM_NAME", "CLUSTER_PRIMARY_UPDATED_BUILD_NO");
            row.set("PARAM_VALUE", String.valueOf(buildNo));
            dataObject.addRow(row);
         } else {
            Row row = dataObject.getRow("ADSClusterParams");
            row.set("PARAM_NAME", "CLUSTER_PRIMARY_UPDATED_BUILD_NO");
            row.set("PARAM_VALUE", String.valueOf(buildNo));
            dataObject.updateRow(row);
         }

         DataAccess.update(dataObject);
      }
   }

   public static int getClusterPrimaryUpdatedBuildNumber() {
      int buildNo = 0;

      try {
         DataObject dataObject = DataAccess.get(
            "ADSClusterParams", new Criteria(Column.getColumn("ADSClusterParams", "PARAM_NAME"), "CLUSTER_PRIMARY_UPDATED_BUILD_NO", 0)
         );
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getRow("ADSClusterParams");
            buildNo = Integer.valueOf((String)row.get("PARAM_VALUE"));
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "", (Throwable)var3);
      }

      return buildNo;
   }

   public static boolean isRequestFromLoadBalancer(HttpServletRequest request) {
      String headerValFromRequest = request == null ? null : request.getHeader("balancer");
      return BalancerHandler.getBalancerHeaderValue().equals(headerValFromRequest);
   }

   public static void setSchedulerStatus() {
      if (isClusteringEnabled()) {
         if (!isSchedulerNode()) {
            System.setProperty("ignore.scheduler", "true");
         } else {
            setClusterParam("SCHEDULER_STARTED_AFTER_NODE_CHANGE", getCurrNodeName());
         }
      }
   }

   public static String getSchedulerRunningNode() {
      return getClusterParam("SCHEDULER_STARTED_AFTER_NODE_CHANGE");
   }

   public static Boolean isSchedulerRunningNode() {
      String scheduler = getSchedulerRunningNode();
      return scheduler != null && scheduler.equals(getCurrNodeName()) ? true : false;
   }

   public static String getNodeName(String host, int port) {
      try {
         ReadOnlyPersistence pers = CommonUtil.getCachedPersistence();
         Criteria criteria = new Criteria(Column.getColumn("ADSClusterNodeDetails", "NODE_IP"), host, 0);
         Criteria criteria1 = new Criteria(Column.getColumn("ADSClusterNodeDetails", "NODE_PORT"), port, 0);
         DataObject dataObject = pers.get("ADSClusterNodeDetails", criteria.and(criteria1));
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSClusterNodeDetails");
            return (String)row.get("NODE_NAME");
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Error in getting node name for host:" + host + ", port:" + port, (Throwable)var7);
      }

      return "";
   }

   public static String getRemoteAddr(HttpServletRequest request) {
      if (isClusteringEnabled() && isRequestFromLoadBalancer(request)) {
         String forwardedIPsStr = request.getHeader("X-Forwarded-For");
         if (forwardedIPsStr == null) {
            return request.getRemoteAddr();
         } else {
            String[] forwardedIPs = forwardedIPsStr.split(",");
            return forwardedIPs[forwardedIPs.length - 1];
         }
      } else {
         return request.getRemoteAddr();
      }
   }
}
