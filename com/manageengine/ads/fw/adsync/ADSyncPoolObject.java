package com.manageengine.ads.fw.adsync;

import com.manageengine.ads.fw.adsync.syncstatusupdater.ADSyncStatusUpdater;
import com.manageengine.ads.fw.adsync.syncthreadpool.ADSyncThreadPoolExecutor;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.logging.Logger;

public class ADSyncPoolObject {
   protected static Logger adSyncLogger = Logger.getLogger("ADSyncLogger");
   protected ArrayList<Hashtable> syncThreads = null;
   private ADSyncPoolObject.Action action;

   public ADSyncPoolObject() {
      this.syncThreads = new ArrayList<>();
   }

   public void addToPool(Long regID, String domainName, Long objectId, AsynchronousADSyncThreadHandler asyncThread, Integer threadPoolExecutorType) {
      ArrayList<Long> dependentObjectIds = new ArrayList<>();
      dependentObjectIds.add(objectId);
      this.addToPool(regID, domainName, objectId, asyncThread, threadPoolExecutorType, dependentObjectIds);
   }

   public void addToPool(
      Long regID,
      String domainName,
      Long objectId,
      AsynchronousADSyncThreadHandler asyncThread,
      Integer threadPoolExecutorType,
      ArrayList<Long> dependentObjectIds
   ) {
      Hashtable hash = new Hashtable();
      hash.put("regID", regID);
      hash.put("domainName", domainName);
      hash.put("objectId", objectId);
      hash.put("asyncThread", asyncThread);
      hash.put("threadPoolExecutorType", threadPoolExecutorType);
      hash.put("dependentObjectIds", dependentObjectIds);
      this.syncThreads.add(hash);
      if (this.action == null) {
         ADSyncPoolObject.Action action = new ADSyncPoolObject.Action();
         action.start();
      }
   }

   class Action extends Thread {
      public Action() {
      }

      @Override
      public void run() {
         try {
            while (Boolean.TRUE && !ADSyncPoolObject.this.syncThreads.isEmpty()) {
               Hashtable hash = ADSyncPoolObject.this.syncThreads.get(0);
               Long regID = (Long)hash.get("regID");
               String domainName = (String)hash.get("domainName");
               Long objectId = (Long)hash.get("objectId");
               AsynchronousADSyncThreadHandler asyncThread = (AsynchronousADSyncThreadHandler)hash.get("asyncThread");
               Integer threadPoolExecutorType = (Integer)hash.get("threadPoolExecutorType");
               ArrayList<Long> dependentObjectIds = (ArrayList<Long>)hash.get("dependentObjectIds");
               if (ADSyncStatusUpdater.getInstance().isObjectIdInPool(domainName, dependentObjectIds)) {
                  Thread.sleep(500L);
               } else {
                  ADSyncStatusUpdater.getInstance().addToPool(domainName, objectId);
                  if (threadPoolExecutorType == ADSyncThreadPoolExecutor.VIEW_ATTR_THREAD_POOL_EXECUTOR) {
                     ADSyncPoolObject.adSyncLogger
                        .info("regId: " + regID + " - add to viewThreadPool of objectId " + objectId + " for domainName " + domainName);
                     ADSyncThreadPoolExecutor.getInstance().submit(asyncThread);
                  } else if (threadPoolExecutorType == ADSyncThreadPoolExecutor.RANGED_ATTR_THREAD_POOL_EXECUTOR) {
                     ADSyncPoolObject.adSyncLogger
                        .info("regId: " + regID + " - add to rangedAttrThreadPool of objectId " + objectId + " for domainName " + domainName);
                     ADSyncThreadPoolExecutor.getRangedAttrSyncInstance().submit(asyncThread);
                  } else {
                     ADSyncPoolObject.adSyncLogger
                        .info("regId: " + regID + " - add to totalThreadPool of objectId " + objectId + " for domainName " + domainName);
                     ADSyncThreadPoolExecutor.getTotalSyncInstance().submit(asyncThread);
                  }

                  ADSyncPoolObject.this.syncThreads.remove(0);
               }
            }
         } catch (Exception var8) {
            var8.printStackTrace();
         }
      }
   }
}
