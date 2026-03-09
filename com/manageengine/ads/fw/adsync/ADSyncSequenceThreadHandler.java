package com.manageengine.ads.fw.adsync;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.adsync.syncstatusupdater.ADSyncStatusObject;
import com.manageengine.ads.fw.adsync.syncstatusupdater.ADSyncStatusUpdater;
import com.manageengine.ads.fw.adsync.syncthreadpool.ADSyncThreadPoolExecutor;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSyncSequenceThreadHandler {
   private static Logger logger = Logger.getLogger(ADSyncSequenceThreadHandler.class.getName());
   protected static Logger adSyncLogger = Logger.getLogger("ADSyncLogger");
   private Object syncObj = null;
   private Hashtable<String, ADSyncPoolObject> domainObjIdVsObject = new Hashtable<>();
   private static ADSyncSequenceThreadHandler instance = null;

   public static ADSyncSequenceThreadHandler getInstance() {
      if (instance == null) {
         synchronized (ADSyncSequenceThreadHandler.class) {
            if (instance == null) {
               instance = new ADSyncSequenceThreadHandler();
            }
         }
      }

      return instance;
   }

   public ADSyncSequenceThreadHandler() {
      this.domainObjIdVsObject = new Hashtable<>();
      this.syncObj = new Object();
   }

   public ADSyncPoolObject getSyncPoolObject(String domainName, Long objectId) {
      ADSyncPoolObject syncPoolObject = null;
      synchronized (this.syncObj) {
         syncPoolObject = this.domainObjIdVsObject.get(domainName + "_" + objectId.toString());
         if (syncPoolObject == null) {
            syncPoolObject = new ADSyncPoolObject();
         }

         return syncPoolObject;
      }
   }

   public void initiateSyncThreads(
      Properties domainProp,
      HashMap<Long, Long> nonRangedViewSyncIDList,
      HashMap<Long, Long> aSyncIDList,
      HashMap<Long, Long> rangedAttrSyncIDList,
      HashMap<Long, Long> totalSyncIDList,
      ArrayList<Long> rangedAttrList,
      ArrayList<String> objectTypes,
      Long loginId,
      Long regID,
      ArrayList<String> dcList,
      Hashtable otherPropertiesHash,
      Integer dataSyncId
   ) {
      if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
         String baseDN = (String)domainProp.get("DEFAULT_NAMING_CONTEXT");
         if (!ADSyncUtil.isReportSyncNode(baseDN)) {
            String syncNode = ADSyncUtil.getReportSyncNodeName(baseDN);
            Boolean status = this.initiateSyncThreadsInSyncNode(
               syncNode,
               domainProp,
               nonRangedViewSyncIDList,
               aSyncIDList,
               rangedAttrSyncIDList,
               totalSyncIDList,
               rangedAttrList,
               objectTypes,
               loginId,
               regID,
               dcList,
               otherPropertiesHash,
               dataSyncId
            );
            if (status) {
               return;
            }
         }
      }

      ADSyncSequenceThreadHandler.Action action = new ADSyncSequenceThreadHandler.Action(
         domainProp,
         nonRangedViewSyncIDList,
         aSyncIDList,
         rangedAttrSyncIDList,
         totalSyncIDList,
         rangedAttrList,
         objectTypes,
         loginId,
         regID,
         dcList,
         otherPropertiesHash,
         dataSyncId
      );
      action.start();
   }

   private Boolean initiateSyncThreadsInSyncNode(
      String syncNode,
      Properties domainProp,
      HashMap<Long, Long> nonRangedViewSyncIDList,
      HashMap<Long, Long> aSyncIDList,
      HashMap<Long, Long> rangedAttrSyncIDList,
      HashMap<Long, Long> totalSyncIDList,
      ArrayList<Long> rangedAttrList,
      ArrayList<String> objectTypes,
      Long loginId,
      Long regID,
      ArrayList<String> dcList,
      Hashtable otherPropertiesHash,
      Integer dataSyncId
   ) {
      Boolean status = Boolean.FALSE;

      try {
         adSyncLogger.info("Initaitng sync : " + regID + " for domain " + domainProp.get("DOMAIN_NAME") + " in node : " + syncNode);
         HashMap params = new HashMap();
         params.put("REG_ID", regID);
         params.put("DOMAIN_PROPS", domainProp);
         params.put("VIEW_SYNC_NON_RANGED", nonRangedViewSyncIDList);
         params.put("VIEW_SYNC_ASYNC", aSyncIDList);
         params.put("VIEW_SYNC_RANGED", rangedAttrSyncIDList);
         params.put("TOTAL_SYNC", totalSyncIDList);
         params.put("RANGED_ATTRS", rangedAttrList);
         params.put("OBJECT_TYPES", objectTypes);
         params.put("LOGIN_ID", loginId);
         params.put("DC_LIST", dcList);
         params.put("OTHER_PROPERTIES_HASH", otherPropertiesHash);
         params.put("DATA_SYNC_ID", dataSyncId);
         params.put("OWNER_NODE", ClusterUtil.getCurrNodeName());
         status = (Boolean)ClusterManager.getInstance().sendMessage(syncNode, "REPORT_SYNC_INITIATE", params);
         adSyncLogger.info("Initaited sync in node : " + syncNode);
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      if (!status) {
         logger.log(Level.SEVERE, "Failed to initate syncin node" + syncNode);
      }

      return status;
   }

   public Boolean IsFirstTimeSync(String domainName, Long objectId, Integer dataSyncId) throws DataAccessException {
      Criteria c = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_NAME"), domainName, 0);
      c = c.and(new Criteria(Column.getColumn("ADSADSynchronization", "OBJECT_ID"), objectId, 0));
      c = c.and(new Criteria(Column.getColumn("ADSADSynchronization", "DATA_SYNC_ID"), dataSyncId, 0));
      DataObject dataObj = CommonUtil.getCachedPersistence().get("ADSADSynchronization", (Criteria)null);
      Row row = dataObj.getRow("ADSADSynchronization", c);
      return row == null ? Boolean.TRUE : Boolean.FALSE;
   }

   public void initiateSyncThreadsFromNode(HashMap<?, ?> params) throws Exception {
      Long regId = (Long)params.get("REG_ID");
      if (!ADSyncStatusUpdater.getInstance().isSyncStatusObjectExists(regId)) {
         throw new Exception("ADSyncStatusObject not initialized!!");
      } else {
         Properties domainProp = (Properties)params.get("DOMAIN_PROPS");
         HashMap<Long, Long> nonRangedViewSyncIDList = (HashMap<Long, Long>)params.get("VIEW_SYNC_NON_RANGED");
         HashMap<Long, Long> asyncIDList = (HashMap<Long, Long>)params.get("VIEW_SYNC_ASYNC");
         HashMap<Long, Long> rangedAttrSyncIDList = (HashMap<Long, Long>)params.get("VIEW_SYNC_RANGED");
         HashMap<Long, Long> totalSyncIDList = (HashMap<Long, Long>)params.get("TOTAL_SYNC");
         ArrayList<Long> rangedAttrList = (ArrayList<Long>)params.get("RANGED_ATTRS");
         ArrayList<String> reportTypes = (ArrayList<String>)params.get("OBJECT_TYPES");
         Long loginId = (Long)params.get("LOGIN_ID");
         ArrayList<String> dcList = (ArrayList<String>)params.get("DC_LIST");
         Hashtable<?, ?> otherPropertiesHash = (Hashtable<?, ?>)params.get("OTHER_PROPERTIES_HASH");
         Integer dataSyncId = (Integer)params.get("DATA_SYNC_ID");
         this.initiateSyncThreads(
            domainProp,
            nonRangedViewSyncIDList,
            asyncIDList,
            rangedAttrSyncIDList,
            totalSyncIDList,
            rangedAttrList,
            reportTypes,
            loginId,
            regId,
            dcList,
            otherPropertiesHash,
            dataSyncId
         );
      }
   }

   class Action extends Thread {
      Properties domainProp = null;
      HashMap<Long, Long> nonRangedViewSyncIDList = null;
      HashMap<Long, Long> aSyncIDList = null;
      HashMap<Long, Long> rangedAttrSyncIDList = null;
      HashMap<Long, Long> totalSyncIDList = null;
      ArrayList<Long> rangedAttrList = null;
      ArrayList<String> objectTypes = null;
      Long loginId = 0L;
      Long regID = 0L;
      ArrayList<String> dcList = null;
      Hashtable otherPropertiesHash = null;
      Integer dataSyncId = 0;
      ADSyncStatusObject statusObj = null;

      public Action(
         Properties domainProp,
         HashMap<Long, Long> nonRangedViewSyncIDList,
         HashMap<Long, Long> aSyncIDList,
         HashMap<Long, Long> rangedAttrSyncIDList,
         HashMap<Long, Long> totalSyncIDList,
         ArrayList<Long> rangedAttrList,
         ArrayList<String> objectTypes,
         Long loginId,
         Long regID,
         ArrayList<String> dcList,
         Hashtable otherPropertiesHash,
         Integer dataSyncId
      ) {
         this.domainProp = domainProp;
         this.nonRangedViewSyncIDList = nonRangedViewSyncIDList;
         this.aSyncIDList = aSyncIDList;
         this.rangedAttrSyncIDList = rangedAttrSyncIDList;
         this.dataSyncId = dataSyncId;
         this.objectTypes = objectTypes;
         this.loginId = loginId;
         this.totalSyncIDList = totalSyncIDList;
         this.rangedAttrList = rangedAttrList;
         this.regID = regID;
         this.otherPropertiesHash = otherPropertiesHash;
         this.statusObj = ADSyncStatusUpdater.getInstance().getSyncStatusObject(regID);
         this.dcList = dcList;
      }

      @Override
      public void run() {
         boolean isMultiDCSync = Boolean.FALSE;
         if (this.dcList != null) {
            isMultiDCSync = Boolean.TRUE;
         }

         String domainName = (String)this.domainProp.get("DOMAIN_NAME");

         try {
            if (isMultiDCSync) {
               for (Long objectID : this.nonRangedViewSyncIDList.keySet()) {
                  for (String dcName : this.dcList) {
                     ArrayList list = new ArrayList();
                     list.add(dcName);
                     Properties prop = (Properties)this.domainProp.clone();
                     prop.put("DOMAIN_CONTROLLER_LIST", list);
                     AsynchronousADSyncThreadHandler aSyncThread = new AsynchronousADSyncThreadHandler(
                        prop,
                        objectID,
                        this.dataSyncId,
                        this.regID,
                        dcName,
                        this.otherPropertiesHash,
                        Boolean.TRUE,
                        this.nonRangedViewSyncIDList.get(objectID).intValue()
                     );
                     ADSyncSequenceThreadHandler.this.getSyncPoolObject(dcName, objectID)
                        .addToPool(this.regID, dcName, objectID, aSyncThread, ADSyncThreadPoolExecutor.VIEW_ATTR_THREAD_POOL_EXECUTOR);
                     this.statusObj.addTotalSyncThread(objectID, aSyncThread);
                  }
               }
            } else {
               for (Entry eachEntry : this.nonRangedViewSyncIDList.entrySet()) {
                  Long objectID = (Long)eachEntry.getKey();
                  Long value = (Long)eachEntry.getValue();
                  AsynchronousADSyncThreadHandler aSyncThread = new AsynchronousADSyncThreadHandler(
                     this.domainProp, objectID, this.dataSyncId, this.regID, null, this.otherPropertiesHash, Boolean.FALSE, value.intValue()
                  );
                  ADSyncSequenceThreadHandler.this.getSyncPoolObject(domainName, objectID)
                     .addToPool(this.regID, domainName, objectID, aSyncThread, ADSyncThreadPoolExecutor.VIEW_ATTR_THREAD_POOL_EXECUTOR);
                  this.statusObj.addTotalSyncThread(objectID, aSyncThread);
               }

               while (this.statusObj != null && !this.statusObj.isNonRangedSyncCompleted && !this.nonRangedViewSyncIDList.isEmpty()) {
                  Thread.sleep(100L);
               }

               if (this.aSyncIDList != null) {
                  for (Entry eachEntry : this.aSyncIDList.entrySet()) {
                     Long objectID = (Long)eachEntry.getKey();
                     Long value = (Long)eachEntry.getValue();
                     AsynchronousADSyncThreadHandler aSyncThread = new AsynchronousADSyncThreadHandler(
                        this.domainProp, objectID, this.dataSyncId, this.regID, null, this.otherPropertiesHash, Boolean.FALSE, value.intValue()
                     );
                     ADSyncSequenceThreadHandler.this.getSyncPoolObject(domainName, objectID)
                        .addToPool(this.regID, domainName, objectID, aSyncThread, ADSyncThreadPoolExecutor.VIEW_ATTR_THREAD_POOL_EXECUTOR);
                     this.statusObj.addTotalSyncThread(objectID, aSyncThread);
                  }

                  while (this.statusObj != null && !this.statusObj.isASyncCompleted && !this.aSyncIDList.isEmpty()) {
                     Thread.sleep(100L);
                  }
               }

               if (this.rangedAttrSyncIDList != null) {
                  List<Entry<Long, Long>> rangedAttrSyncIDEntryList = new ArrayList<>(this.rangedAttrSyncIDList.entrySet());
                  rangedAttrSyncIDEntryList.sort(Entry.comparingByValue());

                  for (Entry<Long, Long> entry : rangedAttrSyncIDEntryList) {
                     Long objectID = entry.getKey();
                     ADSyncSequenceThreadHandler.logger.info("printing ranged object list:" + objectID);
                     AsynchronousADSyncThreadHandler aSyncThread = new AsynchronousADSyncThreadHandler(
                        this.domainProp,
                        objectID,
                        this.dataSyncId,
                        this.regID,
                        null,
                        this.otherPropertiesHash,
                        Boolean.FALSE,
                        this.rangedAttrSyncIDList.get(objectID).intValue()
                     );
                     ADSyncSequenceThreadHandler.this.getSyncPoolObject(domainName, objectID)
                        .addToPool(
                           this.regID, domainName, objectID, aSyncThread, ADSyncThreadPoolExecutor.RANGED_ATTR_THREAD_POOL_EXECUTOR, this.rangedAttrList
                        );
                     this.statusObj.addTotalSyncThread(objectID, aSyncThread);
                  }
               }

               while (this.statusObj != null && !this.statusObj.isRangedSyncCompleted && !this.rangedAttrSyncIDList.isEmpty()) {
                  Thread.sleep(100L);
               }

               for (Long objectID : this.totalSyncIDList.keySet()) {
                  AsynchronousADSyncThreadHandler aSyncThread = new AsynchronousADSyncThreadHandler(
                     this.domainProp,
                     objectID,
                     this.dataSyncId,
                     this.regID,
                     null,
                     this.otherPropertiesHash,
                     Boolean.FALSE,
                     this.totalSyncIDList.get(objectID).intValue()
                  );
                  if (this.rangedAttrList.contains(objectID)) {
                     ADSyncSequenceThreadHandler.this.getSyncPoolObject(domainName, objectID)
                        .addToPool(
                           this.regID, domainName, objectID, aSyncThread, ADSyncThreadPoolExecutor.RANGED_ATTR_THREAD_POOL_EXECUTOR, this.rangedAttrList
                        );
                  } else {
                     ADSyncSequenceThreadHandler.this.getSyncPoolObject(domainName, objectID)
                        .addToPool(this.regID, domainName, objectID, aSyncThread, ADSyncThreadPoolExecutor.TOTAL_ATTR_THREAD_POOL_EXECUTOR);
                  }

                  this.statusObj.addTotalSyncThread(objectID, aSyncThread);
               }
            }
         } catch (Exception var10) {
            var10.printStackTrace();
         }
      }
   }
}
