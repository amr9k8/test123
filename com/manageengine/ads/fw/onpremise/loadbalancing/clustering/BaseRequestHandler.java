package com.manageengine.ads.fw.onpremise.loadbalancing.clustering;

import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.AlterTableQuery;
import com.manageengine.ads.fw.adsync.ADSyncLoadBalancer;
import com.manageengine.ads.fw.adsync.ADSyncSequenceThreadHandler;
import com.manageengine.ads.fw.adsync.syncstatusupdater.ADSyncStatusUpdater;
import com.manageengine.ads.fw.api.RestAPIKey;
import com.manageengine.ads.fw.db.backup.BackupAPI;
import com.manageengine.ads.fw.dbsync.DBSyncLogHandler;
import com.manageengine.ads.fw.i18n.I18N;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPUtil;
import com.manageengine.ads.fw.iprestriction.IPRestrictionHandler;
import com.manageengine.ads.fw.logforward.LogForwardHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterHandler;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterPreChecks;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.persistence.ADSClusterMetaDataListener;
import com.manageengine.ads.fw.sso.cookie.TicketHandler;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.wrapper.WrapperHandler;
import com.manageengine.ads.startup.util.StartupUtil;
import java.io.File;
import java.io.FileOutputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jgroups.Message;
import org.jgroups.blocks.RequestHandler;
import org.json.JSONObject;

public class BaseRequestHandler implements RequestHandler {
   public static final String UNDO_ADD_NODE = "UNDO_ADD_NODE";
   public static final String UNDO_CREATE_CLUSTER = "UNDO_CREATE_CLUSTER";
   public static final String UPDATE_SAML_CERTS = "UPDATE_SAML_CERTS";
   public static final String REMOVE_CACHE = "REMOVE_CACHE";
   public static final String CLEAR_CACHE = "CLEAR_CACHE";
   public static final String REINIT_LOGFORWARDER = "REINIT_LOGFORWARDER";
   public static final String CONFIGURE_SECONDARY = "CONFIGURE_SECONDARY";
   public static final String RESTART = "RESTART";
   public static final String DB_SYNC_ADD_EVENT = "DB_SYNC_ADD_EVENT";
   public static final String SHUTDOWN = "SHUTDOWN";
   public static final String IP_RESTRICT_CONFIG_UPDATE = "IP_RESTRICT_CONFIG_UPDATE";
   public static final String RESET_PRODUCT_PARAMS = "RESET_PRODUCT_PARAMS";
   public static final String RESET_PRODUCT_CENT_SETTINGS = "RESET_PRODUCT_CENT_SETTINGS";
   public static final String UPDATE_ANY_PDT_INTEGRATED = "UPDATE_ANY_PDT_INTEGRATED";
   public static final String RESET_PRODUCT_FEATURES = "RESET_PRODUCT_FEATURES";
   public static final String BACKUP_DB_NOW = "BACKUP_DB_NOW";
   public static final String COPY_BCP_FILES = "COPY_BCP_FILES";
   public static final String SET_PRODUCT_DETAILS = "SET_PRODUCT_DETAILS";
   public static final String UPDATE_FILES = "UPDATE_FILES";
   public static final String CLUSTER_PRE_CONDITIONS = "CLUSTER_PRE_CONDITIONS";
   public static final String DELETE_FILES = "DELETE_FILES";
   public static final String RESPONSE_DATA = "RESPONSE_DATA";
   public static final String REMOVE_CLUSTERING = "REMOVE_CLUSTERING";
   public static final String ADD_TABLE_DEF = "ADD_TABLE_DEF";
   public static final String ALTER_TABLE_DEF = "ALTER_TABLE_DEF";
   public static final String REMOVE_TABLE_DEF = "REMOVE_TABLE_DEF";
   public static final String ADD_TABLE_DEFS = "ADD_TABLE_DEFS";
   public static final String REMOVE_TABLE_DEFS = "REMOVE_TABLE_DEFS";
   public static final String STOP_SCHEDULER = "STOP_SCHEDULER";
   public static final String VERIFY_HS_KEY = "VERIFY_HS_KEY";
   public static final String REPORT_SYNC_STATUS_OBJ_CREATE = "REPORT_SYNC_STATUS_OBJ_CREATE";
   public static final String REPORT_SYNC_STATUS_OBJ_UPDATE = "REPORT_SYNC_STATUS_OBJ_UPDATE";
   public static final String REPORT_SYNC_INITIATE = "REPORT_SYNC_INITIATE";
   public static final String REPORT_SYNC_STATUS_OBJ_UPDATE_VIEW_COLUMN = "REPORT_SYNC_STATUS_OBJ_UPDATE_VIEW_COLUMN";
   public static final String REPORT_SYNC_STATUS_OBJ_STATUS = "REPORT_SYNC_STATUS_OBJ_STATUS";
   private static Logger logger = Logger.getLogger("ADSLogger");

   public Object handle(Message message) throws Exception {
      Map<String, Object> data = SerializationUtil.deserailize(message.getBuffer());
      String operation = (String)data.get("OPERATION");
      Object result = null;
      switch (operation) {
         case "REMOVE_CACHE":
            Object obj = data.get("DATA");
            if (obj instanceof List) {
               List listObj = (List)obj;
               ClusterHandler.getAdsCacheRepoImpl().removeCacheDataWOCluster(listObj);
            } else {
               ClusterHandler.getAdsCacheRepoImpl().removeCacheDataWOCluster(obj);
            }
            break;
         case "CLEAR_CACHE":
            String dbId = (String)data.get("DATA");
            if (dbId != null) {
               ClusterHandler.getAdsCacheRepoImpl().clearCachedDataWOCluster(dbId);
            } else {
               ClusterHandler.getAdsCacheRepoImpl().clearCachedDataWOCLuster();
            }
            break;
         case "REINIT_LOGFORWARDER":
            LogForwardHandler.getInstance().reInitConfig();
            break;
         case "CONFIGURE_SECONDARY":
            Properties dbProps = (Properties)data.get("ALL_DB_CONFIG_DATA");
            String dbType = (String)data.get("DB_TYPE");
            String isExternalDB = (String)data.get("IS_EXTERNAL_DB");
            Properties customerConfigProperties = (Properties)data.get("ALL_CUST_CONFIG_DATA");
            result = ClusterHandler.configureSecondary(dbProps, dbType, isExternalDB, customerConfigProperties);
            break;
         case "RESTART":
            WrapperHandler.restartAndReturn();
            break;
         case "DB_SYNC_ADD_EVENT":
            JSONObject event = (JSONObject)data.get("EVENT");
            Long eventTime = (Long)data.get("EVENT_TIME");
            result = new JSONObject();
            if (event != null && eventTime != null) {
               Boolean isSuccess = DBSyncLogHandler.addEvent(event);
               if (isSuccess) {
                  ((JSONObject)result).put("Success", "Event added successfully");
               } else {
                  ((JSONObject)result).put("Error", "Error while adding event to dbsync log");
               }
            } else {
               ((JSONObject)result).put("Error", "Invalid parameters");
            }
            break;
         case "SHUTDOWN":
            WrapperHandler.stop();
            break;
         case "IP_RESTRICT_CONFIG_UPDATE":
            Long lastUpdateTimeStamp = (Long)data.get("IP_RESTRICT_CONFIG_UPDATE");
            IPRestrictionHandler.resetConfig(lastUpdateTimeStamp);
            break;
         case "RESET_PRODUCT_PARAMS":
            CommonUtil.resetProductParams();
            break;
         case "RESET_PRODUCT_CENT_SETTINGS":
            CommonUtil.resetProductCentralizedSettings();
            break;
         case "UPDATE_ANY_PDT_INTEGRATED":
            CommonUtil.isAnyProductIntegrated();
            break;
         case "RESET_PRODUCT_FEATURES":
            FeatureUtil.resetProductFeatures();
            break;
         case "BACKUP_DB_NOW":
            JSONObject params = (JSONObject)data.get("PARAMS");
            BackupAPI.backupDB(params);
            break;
         case "COPY_BCP_FILES":
            FileOutputStream fos = null;
            FileOutputStream fos1 = null;

            try {
               try {
                  File bcpExeFile = new File(System.getProperty("server.home") + File.separator + "bin" + File.separator + "BCP.EXE");
                  File bcpRllFile = new File(System.getProperty("server.home") + File.separator + "bin" + File.separator + "BCP.RLL");
                  bcpExeFile.getAbsoluteFile().createNewFile();
                  bcpRllFile.getAbsoluteFile().createNewFile();
                  byte[] bcpExe = (byte[])data.get("BCP_EXE");
                  byte[] bcpRll = (byte[])data.get("BCP_RLL");
                  fos = new FileOutputStream(bcpExeFile);
                  fos.write(bcpExe);
                  fos1 = new FileOutputStream(bcpRllFile);
                  fos1.write(bcpRll);
               } catch (Exception var31) {
                  logger.log(Level.INFO, "Error in BaseRequestHandler - COPY_BCP_FILES", (Throwable)var31);
               }
               break;
            } finally {
               CommonUtil.closeSilently(new AutoCloseable[]{fos});
               CommonUtil.closeSilently(new AutoCloseable[]{fos1});
            }
         case "SET_PRODUCT_DETAILS":
            try {
               String key = (String)data.get("KEY");
               String value = (String)data.get("VALUE");
               StartupUtil.setProductDetails(key, value);
            } catch (Exception var30) {
               logger.log(Level.INFO, "Error in BaseRequestHandler - SET_PRODUCT_DETAILS", (Throwable)var30);
            }
            break;
         case "UPDATE_FILES":
            this.handleFileUpdate(data);
            break;
         case "DELETE_FILES":
            this.handleFileDelete(data);
            break;
         case "UPDATE_SAML_CERTS":
            HashMap<String, byte[]> samlCerts = (HashMap<String, byte[]>)data.get("FILES");
            SAMLIDPUtil.updateSAMLCerts(samlCerts);
            break;
         case "UNDO_ADD_NODE":
            ClusterHandler.undoAddNewNodeInSecondary();
            break;
         case "UNDO_CREATE_CLUSTER":
            ClusterHandler.undoCreateClusterInSecondary();
            break;
         case "CLUSTER_PRE_CONDITIONS":
            result = ClusterPreChecks.clusterStartupChecks();
            break;
         case "REMOVE_CLUSTERING":
            ClusterHandler.removeClusterSecondary();
            break;
         case "ADD_TABLE_DEF":
            ADSClusterMetaDataListener.addTableDefinition((TableDefinition)data.get("TABLE_DEF"));
            break;
         case "ALTER_TABLE_DEF":
            ADSClusterMetaDataListener.alterTableDef((AlterTableQuery)data.get("ALTER_QUERY"));
            break;
         case "REMOVE_TABLE_DEF":
            ADSClusterMetaDataListener.removeTableDef((String)data.get("TABLE_NAME"));
            break;
         case "ADD_TABLE_DEFS":
            ADSClusterMetaDataListener.addTableDefs((List<TableDefinition>)data.get("TABLE_DEFS"));
            break;
         case "REMOVE_TABLE_DEFS":
            ADSClusterMetaDataListener.removeTableDefs((List<String>)data.get("TABLE_NAMES"));
            break;
         case "GET_SSO_TICKET":
            String ticketId = (String)data.get("TICKET_ID");
            result = TicketHandler.init().getTicketFrmCache(ticketId);
            break;
         case "STOP_SCHEDULER":
            ClusterUtil.stopAndIgnoreScheduler();
            break;
         case "VERIFY_HS_KEY":
            String hsKey = (String)data.get("HS_KEY");
            result = RestAPIKey.getKey().equalsIgnoreCase(hsKey) ? "SUCCESS" : "FAILED";
            break;
         case "VERIFY_SEC_DETAILS":
            JSONObject sec = (JSONObject)data.get("NODE_DETAILS");
            result = this.verifySecDetails(sec);
            break;
         case "REPORT_SYNC_STATUS_OBJ_CREATE": {
            HashMap syncParamsMap = (HashMap)data.get("DATA");
            ADSyncStatusUpdater.getInstance().addToRegisterForNode(syncParamsMap);
            result = Boolean.TRUE;
            break;
         }
         case "REPORT_SYNC_STATUS_OBJ_UPDATE":
            JSONObject syncParams = (JSONObject)data.get("DATA");
            ADSyncStatusUpdater.getInstance()
               .updateStatus(syncParams.getLong("REG_ID"), syncParams.getLong("SYNC_ID"), syncParams.getString("NAME"), syncParams.getInt("STATUS"));
            result = Boolean.TRUE;
            break;
         case "REPORT_SYNC_INITIATE": {
            HashMap syncParamsMap = (HashMap)data.get("DATA");
            ADSyncSequenceThreadHandler.getInstance().initiateSyncThreadsFromNode(syncParamsMap);
            result = Boolean.TRUE;
            break;
         }
         case "REPORT_SYNC_STATUS_OBJ_UPDATE_VIEW_COLUMN": {
            HashMap syncParamsMap = (HashMap)data.get("DATA");
            ADSyncLoadBalancer.getInstance().updateCurrentStatusFromNode(syncParamsMap);
            result = Boolean.TRUE;
            break;
         }
         case "REPORT_SYNC_STATUS_OBJ_STATUS":
            Long reg_ID = (Long)data.get("DATA");
            result = ADSyncStatusUpdater.getInstance().getStatusUpdateStatusForNode(reg_ID);
            break;
         default:
            ClusterMessageListener listener = ADSObjectBuilder.getInstance().getClusterMessageListenerImpl();
            result = listener.onMessage(operation, data);
      }

      Message retMessage = new Message();
      HashMap hashMap = new HashMap();
      hashMap.put("RESPONSE_DATA", result);
      retMessage.setBuffer(SerializationUtil.serialize(hashMap).toByteArray());
      return retMessage;
   }

   private JSONObject verifySecDetails(JSONObject sec) {
      JSONObject res = new JSONObject();

      try {
         JSONObject authStatus = ClusterUtil.authenticate(sec.optString("USERNAME"), sec.optString("PASSWORD"));
         if (!"success".equals(authStatus.optString("STATUS"))) {
            res = new JSONObject();
            res.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.error.auth_error"));
            return res;
         }

         String nodeIp = sec.optString("NODE_IP", null);
         String nodePort = sec.optString("NODE_PORT", null);
         Properties props = ClusterUtil.getIPPort();
         if (nodeIp.equalsIgnoreCase(props.getProperty("host")) && nodePort.equalsIgnoreCase(props.getProperty("port"))) {
            res.put("sSTATUS", "");
         } else {
            res.put("eSTATUS", I18N.getInstance().getBundle().getString("ads.cluster.update_node_details.incorrect_node_details"));
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
      }

      return res;
   }

   private void handleFileDelete(Map<String, Object> data) {
      try {
         List<String> files = (List<String>)data.get("FILES");

         for (int i = 0; i < files.size(); i++) {
            File file = new File(System.getProperty("server.home") + files.get(i));
            if (file.exists()) {
               file.delete();
            }
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Error in handleFileDelete", (Throwable)var5);
      }
   }

   protected void handleFileUpdate(Map<String, Object> data) {
      try {
         HashMap<String, byte[]> files = (HashMap<String, byte[]>)data.get("FILES");
         HashMap<String, Long> lastModAllFiles = (HashMap<String, Long>)data.get("LAST_MODIFIED");

         for (String relativePath : files.keySet()) {
            byte[] bytes = files.get(relativePath);
            Long lastModified = null;
            if (lastModAllFiles != null) {
               lastModified = lastModAllFiles.get(relativePath);
            }

            ClusterUtil.writeToFile(System.getProperty("server.home") + relativePath, bytes, lastModified);
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "Error in handle file update", (Throwable)var9);
      }
   }
}
