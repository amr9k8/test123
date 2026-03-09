package com.manageengine.ads.fw.adsync;

import com.manageengine.ads.fw.adsync.syncstatusupdater.ADSyncStatusUpdater;
import com.manageengine.ads.fw.adsync.syncthreadpool.PriorityCallable;
import java.util.Hashtable;
import java.util.Properties;

public class AsynchronousADSyncThreadHandler implements PriorityCallable<Long> {
   private Properties domainProp;
   private Long regID;
   private Long objectID;
   private Hashtable otherPropertiesHash;
   private String dcName;
   private Boolean multiDC;
   private Integer dataSyncId;
   private int priority;

   @Override
   public int getPriority() {
      return this.priority;
   }

   public void setPriority(int priority) {
      this.priority = priority;
   }

   public AsynchronousADSyncThreadHandler(
      Properties domainProp, Long objectID, Integer dataSyncId, Long regID, String dcName, Hashtable otherPropertiesHash, Boolean multiDC, int priority
   ) {
      this.domainProp = domainProp;
      this.dataSyncId = dataSyncId;
      this.objectID = objectID;
      this.regID = regID;
      this.otherPropertiesHash = otherPropertiesHash;
      this.dcName = dcName;
      this.multiDC = multiDC;
      this.priority = priority;
   }

   public Long call() throws Exception {
      try {
         if (this.multiDC) {
            ADMultiDCSyncHandler.synchronizeData(this.domainProp, this.objectID, this.dataSyncId, this.regID, this.dcName, this.otherPropertiesHash);
            ADSyncStatusUpdater.getInstance().removeFromPool(this.dcName, this.objectID);
         } else {
            ADReportSyncHandler.synchronizeData(this.domainProp, this.objectID, this.dataSyncId, this.regID, this.otherPropertiesHash);
            ADSyncStatusUpdater.getInstance().removeFromPool((String)this.domainProp.get("DOMAIN_NAME"), this.objectID);
         }
      } catch (Exception var2) {
         if (this.multiDC) {
            ADSyncStatusUpdater.getInstance().removeFromPool(this.dcName, this.objectID);
         } else {
            ADSyncStatusUpdater.getInstance().removeFromPool((String)this.domainProp.get("DOMAIN_NAME"), this.objectID);
         }

         var2.printStackTrace();
      }

      return 0L;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object call() throws Exception {
      return this.call();
   }
}
