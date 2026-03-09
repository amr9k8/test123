package com.manageengine.ads.fw.adsync.syncstatusupdater;

import com.manageengine.ads.fw.adsync.ADSyncUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.onpremise.util.ThreadUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ADSyncStatusUpdater {
   private static Logger logger = Logger.getLogger(ADSyncStatusUpdater.class.getName());
   private static Logger adSyncLogger = Logger.getLogger("ADSyncLogger");
   public Hashtable<String, ArrayList<Long>> domainVsSyncObjectIds = null;
   public Hashtable<Long, ADSyncStatusObject> regIDVSStatusObjectHash = null;
   private HashMap<Long, ArrayList<String>> regIDVSNodeListHash = null;
   private HashMap<Long, String> regIDVSOwnerNodeHash = null;
   private HashMap<Long, HashMap<String, Object>> regIDVSNodePropsHash = null;
   private static ADSyncStatusUpdater instance = null;
   private static Object syncPoolObject;

   private ADSyncStatusUpdater() {
      this.regIDVSStatusObjectHash = new Hashtable<>();
      this.domainVsSyncObjectIds = new Hashtable<>();
      this.regIDVSNodeListHash = new HashMap<>();
      this.regIDVSOwnerNodeHash = new HashMap<>();
      this.regIDVSNodePropsHash = new HashMap<>();
      syncPoolObject = new Object();
   }

   private void deRegister(Long regId) {
      this.regIDVSStatusObjectHash.remove(regId);
   }

   public static ADSyncStatusUpdater getInstance() {
      if (instance == null) {
         synchronized (ADSyncStatusUpdater.class) {
            if (instance == null) {
               instance = new ADSyncStatusUpdater();
            }
         }
      }

      return instance;
   }

   public void addToPool(String domainName, Long objectId) {
      synchronized (syncPoolObject) {
         ArrayList<Long> objectIds = this.domainVsSyncObjectIds.get(domainName);
         if (objectIds == null) {
            objectIds = new ArrayList<>();
            this.domainVsSyncObjectIds.put(domainName, objectIds);
         }

         objectIds.add(objectId);
      }
   }

   public boolean isObjectIdInPool(String domainName, ArrayList<Long> objIds) {
      boolean isExists = false;
      synchronized (syncPoolObject) {
         ArrayList<Long> objectIds = this.domainVsSyncObjectIds.get(domainName);
         if (objectIds == null) {
            isExists = false;
         } else {
            for (int i = 0; i < objIds.size(); i++) {
               if (objectIds.contains(objIds.get(i))) {
                  isExists = true;
               }
            }
         }

         return isExists;
      }
   }

   public void removeFromPool(String domainName, Long objectId) {
      synchronized (syncPoolObject) {
         ArrayList<Long> objectIds = this.domainVsSyncObjectIds.get(domainName);
         if (objectIds != null) {
            objectIds.remove(objectId);
         }
      }
   }

   public ADSyncStatusObject addToRegister(
      Long regId,
      ArrayList<Properties> domainListProp,
      HashMap<Long, Long> nonRangedViewSyncIDList,
      HashMap<Long, Long> asyncIDList,
      HashMap<Long, Long> rangedAttrSyncIDList,
      HashMap<Long, Long> totalSyncIdList,
      Boolean isMultiDc,
      ArrayList<String> reportTypes
   ) {
      ADSyncStatusObject obj = new ADSyncStatusObject(
         regId, domainListProp, nonRangedViewSyncIDList, asyncIDList, rangedAttrSyncIDList, totalSyncIdList, isMultiDc, reportTypes
      );
      this.regIDVSStatusObjectHash.put(regId, obj);
      HashMap<String, Object> nodeVsProps = new HashMap<>();
      if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
         logger.log(Level.FINE, "Setting to create sync objects in nodes");
         HashMap<String, ArrayList<Properties>> nodeVsSyncDomain = new HashMap<>();

         for (Properties domainProp : domainListProp) {
            String baseDN = domainProp.getProperty("DEFAULT_NAMING_CONTEXT");
            if (!ADSyncUtil.isReportSyncNode(baseDN)) {
               String nodeName = ADSyncUtil.getReportSyncNodeName(baseDN);
               ArrayList<Properties> domainPropForNode = nodeVsSyncDomain.get(nodeName);
               if (domainPropForNode == null) {
                  domainPropForNode = new ArrayList<>();
               }

               domainPropForNode.add(domainProp);
               nodeVsSyncDomain.put(nodeName, domainPropForNode);
            }
         }

         Iterator<Entry<String, ArrayList<Properties>>> hmIterator = nodeVsSyncDomain.entrySet().iterator();

         ArrayList<String> nodeNames;
         for (nodeNames = new ArrayList<>(); hmIterator.hasNext(); nodeVsProps.put("IS_STAUS_UPDATING", Boolean.FALSE)) {
            Entry<String, ArrayList<Properties>> mapElement = hmIterator.next();
            String nodeName = mapElement.getKey();
            ArrayList<Properties> domainPropForNode = mapElement.getValue();
            Boolean status = this.createSyncStatusObjectInNode(
               regId, nodeName, domainPropForNode, nonRangedViewSyncIDList, asyncIDList, rangedAttrSyncIDList, totalSyncIdList, isMultiDc, reportTypes
            );
            if (status) {
               nodeNames.add(nodeName);
               Properties prop = new Properties();
               prop.put("ERROR_COUNT", 0);
               prop.put("DOMAIN_PROP_LIST", domainPropForNode);
               nodeVsProps.put(nodeName, prop);
            }
         }

         this.regIDVSNodeListHash.put(regId, nodeNames);
         this.regIDVSNodePropsHash.put(regId, nodeVsProps);
         adSyncLogger.info("Status updated initiated in nodes : " + nodeNames.toString());
      }

      return obj;
   }

   private Boolean createSyncStatusObjectInNode(
      Long regId,
      String nodeName,
      ArrayList<Properties> domainPropForNode,
      HashMap<Long, Long> nonRangedViewSyncIDList,
      HashMap<Long, Long> asyncIDList,
      HashMap<Long, Long> rangedAttrSyncIDList,
      HashMap<Long, Long> totalSyncIdList,
      Boolean isMultiDC,
      ArrayList<String> reportTypes
   ) {
      Boolean status = Boolean.FALSE;

      try {
         adSyncLogger.info("Creating status object");
         logger.log(Level.FINE, "Create sync status object in node : " + nodeName);
         HashMap params = new HashMap();
         params.put("REG_ID", regId);
         params.put("DOMAIN_PROPS", domainPropForNode);
         params.put("VIEW_SYNC_NON_RANGED", nonRangedViewSyncIDList);
         params.put("VIEW_SYNC_ASYNC", asyncIDList);
         params.put("VIEW_SYNC_RANGED", rangedAttrSyncIDList);
         params.put("TOTAL_SYNC", totalSyncIdList);
         params.put("IS_MULTI_DC", isMultiDC);
         params.put("REPORT_TYPES", reportTypes);
         params.put("OWNER_NODE", ClusterUtil.getCurrNodeName());
         status = (Boolean)ClusterManager.getInstance().sendMessage(nodeName, "REPORT_SYNC_STATUS_OBJ_CREATE", params);
         adSyncLogger.info("status in crating regId : " + regId + " status" + status);
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      if (!status) {
         logger.log(Level.SEVERE, "Failed to create sync status object in node" + nodeName);
      }

      return status;
   }

   public void updateStatus(Long regId, Long syncId, String name, Integer status) {
      this.updateStatus(regId, syncId, name, status, null);
   }

   public void updateStatus(Long regId, Long syncId, String name, Integer status, Properties resultprop) {
      ADSyncStatusObject obj = this.regIDVSStatusObjectHash.get(regId);
      if (obj == null) {
         logger.log(Level.SEVERE, "ADSyncStatusObject for regId " + regId + " is missing in hash regIDVSStatusObjectHash");
      } else {
         if (resultprop != null) {
            String errMsg = (String)resultprop.get("ERR_MSG");
            String statusMessage;
            if (errMsg.equals("true")) {
               statusMessage = "SUCCESS";
            } else {
               statusMessage = (String)resultprop.get("ERROR_MESSAGE");
            }

            obj.setSyncIdVSSyncStatusMsg(syncId, statusMessage);
         } else if (status == 2) {
            obj.setSyncIdVSSyncStatusMsg(syncId, "ads.common.text.alert_unexpected_error");
         }

         obj.updateStatus(syncId, name, status);
         if (obj.isTotalSyncCompleted) {
            this.deRegister(regId);
         }

         if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
            String ownerNodeName = this.regIDVSOwnerNodeHash.get(regId);
            if (ownerNodeName != null) {
               this.updateStatusToOwnerNode(ownerNodeName, regId, syncId, name, status);
            }
         }
      }
   }

   private void updateStatusToOwnerNode(String ownerNodeName, Long regId, Long syncId, String name, Integer status) {
      try {
         logger.log(Level.FINE, "update sync status object in node : " + ownerNodeName);
         if (!ClusterUtil.isNodeActive(ownerNodeName)) {
            logger.log(Level.SEVERE, "update sync status object in node - " + ownerNodeName + " failed. Node is not connected!!!");
            return;
         }

         JSONObject params = new JSONObject();
         params.put("REG_ID", regId);
         params.put("SYNC_ID", syncId);
         params.put("NAME", name);
         params.put("STATUS", status);
         ClusterManager.getInstance().sendMessage(ownerNodeName, "REPORT_SYNC_STATUS_OBJ_UPDATE", params);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public void addDCStatus(Long regId, String type, String dcName, Long usnValue, String invocationId, Long startsTime) {
      ADSyncStatusObject obj = this.regIDVSStatusObjectHash.get(regId);
      obj.addDCStatus(type, dcName, usnValue, invocationId, startsTime);
   }

   @Deprecated
   public ADSyncStatusObject getSyncStatusObject(Long regId) {
      return this.regIDVSStatusObjectHash.get(regId);
   }

   public Hashtable getDCStatusHash(Long regId, Long syncId, String name) {
      ADSyncStatusObject obj = this.regIDVSStatusObjectHash.get(regId);
      return obj.getDCStatusHash(syncId, name);
   }

   public void addToRegisterForNode(HashMap<?, ?> syncParams) {
      Long regId = (Long)syncParams.get("REG_ID");
      String ownerNode = (String)syncParams.get("OWNER_NODE");
      ArrayList<Properties> domainListProp = (ArrayList<Properties>)syncParams.get("DOMAIN_PROPS");
      HashMap<Long, Long> nonRangedViewSyncIDList = (HashMap<Long, Long>)syncParams.get("VIEW_SYNC_NON_RANGED");
      HashMap<Long, Long> asyncIDList = (HashMap<Long, Long>)syncParams.get("VIEW_SYNC_ASYNC");
      HashMap<Long, Long> rangedAttrSyncIDList = (HashMap<Long, Long>)syncParams.get("VIEW_SYNC_RANGED");
      HashMap<Long, Long> totalSyncIdList = (HashMap<Long, Long>)syncParams.get("TOTAL_SYNC");
      Boolean isMultiDc = (Boolean)syncParams.get("IS_MULTI_DC");
      ArrayList<String> reportTypes = (ArrayList<String>)syncParams.get("REPORT_TYPES");
      ADSyncStatusObject obj = new ADSyncStatusObject(
         regId, domainListProp, nonRangedViewSyncIDList, asyncIDList, rangedAttrSyncIDList, totalSyncIdList, isMultiDc, reportTypes
      );
      this.regIDVSStatusObjectHash.put(regId, obj);
      this.regIDVSOwnerNodeHash.put(regId, ownerNode);
   }

   public ArrayList<String> getNodeList(Long regId) {
      return this.regIDVSNodeListHash.get(regId);
   }

   public void updateStatusObjectFromNodes(Long regId) {
      ADSyncStatusObject obj = this.regIDVSStatusObjectHash.get(regId);
      if (obj != null) {
         HashMap<String, Object> nodeProps = this.regIDVSNodePropsHash.get(regId);
         if (!Boolean.TRUE.equals((Boolean)nodeProps.get("IS_STAUS_UPDATING"))) {
            final Long regIdFinal = regId;
            ThreadUtil.executeTask(new Runnable() {
               @Override
               public void run() {
                  ADSyncStatusUpdater.updateStatusObjectFromNodesThread(regIdFinal);
               }
            });
         }
      }
   }

   private static void updateStatusObjectFromNodesThread(Long regId) {
      ADSyncStatusUpdater thisObj = getInstance();
      HashMap<String, Object> nodeProps = thisObj.regIDVSNodePropsHash.get(regId);

      try {
         synchronized (thisObj.regIDVSNodePropsHash) {
            if (Boolean.TRUE.equals((Boolean)nodeProps.get("IS_STAUS_UPDATING"))) {
               return;
            }

            nodeProps.put("IS_STAUS_UPDATING", Boolean.TRUE);
         }

         adSyncLogger.info("Reg ID : " + regId + " Updating status object from nodes!!");

         for (String node : thisObj.regIDVSNodeListHash.get(regId)) {
            if (!thisObj.nodeErrorLimitExceeded(regId, node)) {
               HashMap data = thisObj.getStatusUpdaterStatusFromNode(regId, node);
               thisObj.updateStatusUpdater(regId, node, data);
            }
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      } finally {
         synchronized (thisObj.regIDVSNodePropsHash) {
            if (nodeProps != null) {
               nodeProps.put("IS_STAUS_UPDATING", Boolean.FALSE);
            }
         }
      }
   }

   private boolean nodeErrorLimitExceeded(Long regId, String node) {
      HashMap<String, Object> nodePropsHash = this.regIDVSNodePropsHash.get(regId);
      Properties nodeProps = (Properties)nodePropsHash.get(node);
      Integer errorCount = (Integer)nodeProps.get("ERROR_COUNT");
      if (errorCount < 0) {
         return true;
      } else if (errorCount > 5) {
         ArrayList<Properties> domainPropForNode = (ArrayList<Properties>)nodeProps.get("DOMAIN_PROP_LIST");
         this.stopSyncAndUpdateError(regId, domainPropForNode);
         nodeProps.put("ERROR_COUNT", -1);
         return true;
      } else {
         return false;
      }
   }

   private void updateStatusUpdater(Long regId, String node, HashMap data) {
      ADSyncStatusObject obj = this.regIDVSStatusObjectHash.get(regId);
      if (obj != null) {
         HashMap<String, Object> nodePropsHash = this.regIDVSNodePropsHash.get(regId);
         Properties nodeProps = (Properties)nodePropsHash.get(node);
         if (data == null) {
            Integer errorCount = (Integer)nodeProps.get("ERROR_COUNT");
            adSyncLogger.info("Data recieved from node : " + node + " for reg Id : " + regId + " is NULL !!! error Count : " + errorCount);
            nodeProps.put("ERROR_COUNT", errorCount + 1);
         } else {
            nodeProps.put("ERROR_COUNT", 0);
            adSyncLogger.info("Data recieved from node : " + node + " for reg Id : " + regId + " is " + data.toString());
            Hashtable syncIdVSDomainStatusList = (Hashtable)data.get("STATUS_LIST");
            if (syncIdVSDomainStatusList == null) {
               logger.log(Level.SEVERE, "StatusList from node is NULL !! Should Not happen..");
            } else {
               for (Long syncID : syncIdVSDomainStatusList.keySet()) {
                  ArrayList list = (ArrayList)syncIdVSDomainStatusList.get(syncID);

                  for (int i = 0; i < list.size(); i++) {
                     Hashtable hashtable = (Hashtable)list.get(i);
                     obj.updateStatus(syncID, hashtable);
                  }
               }
            }
         }
      }
   }

   private void stopSyncAndUpdateError(Long regId, ArrayList<Properties> domainPropForNode) {
      ADSyncStatusObject obj = this.regIDVSStatusObjectHash.get(regId);

      for (int i = 0; i < domainPropForNode.size(); i++) {
         Properties domainProps = domainPropForNode.get(i);
         if (obj.isMultiDC) {
            for (String dc : (ArrayList)domainProps.get("DOMAIN_CONTROLLER_LIST")) {
               obj.updateFailedStatus(dc);
            }
         } else {
            String domainName = domainProps.getProperty("DOMAIN_NAME");
            obj.updateFailedStatus(domainName);
         }
      }
   }

   private HashMap getStatusUpdaterStatusFromNode(Long regId, String node) {
      try {
         logger.log(Level.FINE, "Sending message to " + node + " to get status Updated Status ");
         HashMap statusMap = (HashMap)ClusterManager.getInstance().sendMessage(node, "REPORT_SYNC_STATUS_OBJ_STATUS", regId);
         logger.log(Level.FINE, "Received status update : " + statusMap.toString());
         return statusMap;
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception Occurs while in ADSyncStatusUpdater getStatusUpdaterStatusFromNode");
         var4.printStackTrace();
         return null;
      }
   }

   public HashMap getStatusUpdateStatusForNode(Long regId) {
      ADSyncStatusObject obj = this.regIDVSStatusObjectHash.get(regId);
      if (obj == null) {
         logger.log(Level.SEVERE, "ADSyncStatusObject not found for reg ID : " + regId);
         adSyncLogger.info("ADSyncStatusObject not found for reg ID : " + regId);
         return null;
      } else {
         return obj.getDCStatusHash();
      }
   }

   public boolean isSyncStatusObjectExists(Long regId) {
      return this.regIDVSStatusObjectHash.containsKey(regId);
   }

   public void updateSyncObjViewColumnID(Long regId, HashMap<Long, Long> viewSyncIDList) {
      ADSyncStatusObject obj = this.regIDVSStatusObjectHash.get(regId);
      if (obj != null) {
         obj.updateViewColumnID(viewSyncIDList);
      }
   }
}
