package com.manageengine.ads.fw.onpremise.adsync;

import com.manageengine.ads.fw.adsync.ADSyncInterface;
import com.manageengine.ads.fw.adsync.ADSyncNativeHandler;
import com.manageengine.ads.fw.common.adsync.ADSyncHandler;
import com.manageengine.ads.fw.common.adsync.ADSyncListener;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.ldap.ad.ADSADException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class OnPremADSyncHandler extends ADSyncHandler {
   private static Logger logger = Logger.getLogger(OnPremADSyncHandler.class.getName());
   public ADSyncInterface adSyncCallback = null;
   public Boolean isSuccessful = true;
   public Properties resultProp = null;

   public OnPremADSyncHandler(
      Properties prop,
      String[] objectClass,
      boolean isForcefully,
      boolean isFullSync,
      boolean areObjectsDomainSpecific,
      int dataSyncId,
      HashMap<String, Properties> objectTypesDomainDetail
   ) {
      this(prop, objectClass, isForcefully, isFullSync, areObjectsDomainSpecific, null, dataSyncId, objectTypesDomainDetail);
   }

   public OnPremADSyncHandler(
      Properties prop,
      String[] objectClass,
      boolean isForcefully,
      boolean isFullSync,
      boolean areObjectsDomainSpecific,
      ADSyncInterface adsync,
      int dataSyncId,
      HashMap<String, Properties> objectTypesDomainDetail
   ) {
      super(prop, objectClass, isForcefully, isFullSync, areObjectsDomainSpecific, dataSyncId, objectTypesDomainDetail);
      this.adSyncCallback = adsync;
   }

   @Override
   public void processSyncSettings() {
      try {
         super.processSyncSettings();
         if (this.adSyncCallback == null) {
            Class classToInvoke = Class.forName(this.listenerImplClass.trim());
            this.adSyncCallback = (ADSyncInterface)classToInvoke.newInstance();
         }

         this.listener = new ADSyncListener();
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   @Override
   public void domainLevelInitialize() {
      this.adSyncCallback.initialize(this.domainName, this.objectList, this.isNewlyAddedDomain);
   }

   public String objectLevelInitialize(int objectIndex, Boolean isFullSync) {
      return this.adSyncCallback
         .initialize(
            (String)this.objectList.get(objectIndex),
            isFullSync,
            (String)this.searchStrings.get(objectIndex),
            (ArrayList)this.attributeList.get(objectIndex),
            (String)this.baseDNList.get(objectIndex)
         );
   }

   @Override
   public void startADSync() throws Exception {
      for (int eachObjectIndex = 0; eachObjectIndex < this.objectList.size(); eachObjectIndex++) {
         if (this.isSuccessful) {
            this.fetchData(eachObjectIndex);
            String isValid = (String)this.resultProp.get("ERR_MSG");
            this.isSuccessful = isValid.equalsIgnoreCase("true");
            if (!this.isSuccessful) {
               this.isSuccessful = this.adSyncCallback.handleError(this.resultProp);
            }

            this.method = (String)this.resultProp.get("METHOD");
            logger.log(
               Level.INFO, " Sync for object " + this.objectList.get(eachObjectIndex) + " of domain " + this.domainName + " is successful(t or f) : " + isValid
            );
         }
      }
   }

   @Override
   public void fetchData(
      int objectIndex,
      String syncRetrievalMethod,
      Boolean isFullSync,
      int[] cookie,
      String dcNameCookie,
      String invocationId,
      String method,
      Long highestUSN,
      String dcNameUSN
   ) throws Exception {
      try {
         String isValid = "false";
         if (!syncRetrievalMethod.equalsIgnoreCase("USN")) {
            if (syncRetrievalMethod.equalsIgnoreCase("COOKIE") && cookie == null) {
               isFullSync = true;
            }

            this.updateObjects(objectIndex, cookie, null, dcNameCookie, invocationId, isFullSync);
            isValid = (String)this.resultProp.get("ERR_MSG");
            if (!isFullSync && isValid.equalsIgnoreCase("dcChanges")) {
               logger.log(Level.INFO, "The last cookie sync DC is not available");
               isFullSync = true;
               this.updateObjects(objectIndex, null, null, null, null, isFullSync);
               isValid = (String)this.resultProp.get("ERR_MSG");
               if (isValid.equalsIgnoreCase("false")) {
                  isFullSync = false;
               }
            }

            if (this.resultProp.containsKey("ERROR_MESSAGE")) {
               this.resultProp.put("OBJECT_TYPE", (String)this.objectList.get(objectIndex));
            }
         }

         if (isValid.equalsIgnoreCase("false") && !syncRetrievalMethod.equalsIgnoreCase("COOKIE")) {
            if (method.equalsIgnoreCase("cookie") && !isFullSync && syncRetrievalMethod.equalsIgnoreCase("BOTH")) {
               logger.log(Level.INFO, " Changing the method from cookie to usn");
            }

            if (highestUSN == 0L) {
               isFullSync = true;
            }

            this.updateObjects(objectIndex, null, highestUSN, dcNameUSN, invocationId, isFullSync);
            isValid = (String)this.resultProp.get("ERR_MSG");
            if (isValid.equalsIgnoreCase("false")) {
               logger.log(Level.INFO, "The last usn sync DC is not available");
               this.listener.setLastRefreshTime(this.lastRefreshTime);
               this.updateObjects(objectIndex, null, 0L, null, null, isFullSync);
               isValid = (String)this.resultProp.get("ERR_MSG");
            }
         }

         boolean isSyncSuccess = (Boolean)this.resultProp.get("IS_SYNC_SUCCESS");
         if (isValid.equalsIgnoreCase("true") && isSyncSuccess) {
            updateADSyncResults(
               this.domainName,
               (String)this.objectList.get(objectIndex),
               (String)this.baseDNList.get(objectIndex),
               this.resultProp,
               isFullSync,
               this.dataSyncId
            );
         }

         this.resultProp.put("IS_FULL_SYNC", isFullSync ? "true" : "false");
         if (this.resultProp.get("METHOD") == null) {
            this.resultProp.put("METHOD", method);
         }
      } catch (ADSADException var12) {
         this.resultProp = new Properties();
         this.resultProp.put("ERR_MSG", "false");
         this.resultProp.put("IS_FULL_SYNC", isFullSync ? "true" : "false");
         if (this.resultProp.get("METHOD") == null) {
            this.resultProp.put("METHOD", method);
         }

         this.resultProp.put("ERROR_SEVERITY", var12.getExceptionSeverity());
         this.resultProp.put("ERROR_CODE", var12.getExceptionCode());
         this.resultProp.put("ERROR_MESSAGE", var12.getExceptionMsg());
         this.resultProp.put("ERROR_KEY", var12.getExceptionKey());
      } catch (Exception var13) {
         var13.printStackTrace();
         this.resultProp = new Properties();
         this.resultProp.put("ERR_MSG", "false");
         this.resultProp.put("IS_FULL_SYNC", isFullSync ? "true" : "false");
         if (this.resultProp.get("METHOD") == null) {
            this.resultProp.put("METHOD", method);
         }
      }
   }

   private void updateObjects(int objectIndex, int[] cookie, Long prevHighestUSN, String dcName, String invocationId, boolean isFullSync) throws Exception {
      if (prevHighestUSN != null) {
         this.adSyncCallback.setSyncType("usn");
      } else {
         this.adSyncCallback.setSyncType("cookie");
      }

      this.listener.setAdSync(this.adSyncCallback);
      String objectTypeClass = (String)this.objectList.get(objectIndex);
      String searchString = this.objectLevelInitialize(objectIndex, isFullSync);
      if (prevHighestUSN == null) {
         this.getModifiedObjectsByCookie(
            objectIndex,
            this.objectVsDomainDetails != null ? this.objectVsDomainDetails.get(objectTypeClass) : this.domainDetails,
            searchString,
            cookie,
            dcName
         );
      } else {
         this.getModifiedOjectsByUSN(objectIndex, this.domainDetails, searchString, Long.toString(prevHighestUSN), dcName, invocationId);
      }
   }

   private void getModifiedObjectsByCookie(int objectIndex, Properties domainDetails, String searchString, int[] cookie, String dcName) throws Exception {
      this.resultProp = ADSyncNativeHandler.getModifiedObjects(
         domainDetails,
         searchString,
         (ArrayList)this.attributeList.get(objectIndex),
         cookie,
         dcName,
         (String)this.baseDNList.get(objectIndex),
         (Long)this.searchPref.get(objectIndex),
         this.listener,
         (Boolean)this.excludeSubTreeSearch.get(objectIndex)
      );
      String result = (String)this.resultProp.get("ERR_MSG");
      if (!result.equalsIgnoreCase("false") && !result.equalsIgnoreCase("dcChanges")) {
         boolean isSyncSuccess = this.adSyncCallback.waitForCompletion((String)this.objectList.get(objectIndex));
         this.resultProp.put("METHOD", "cookie");
         this.resultProp.put("IS_SYNC_SUCCESS", isSyncSuccess);
      } else {
         this.resultProp.put("IS_SYNC_SUCCESS", false);
      }
   }

   private void getModifiedOjectsByUSN(
      int objectIndex, Properties domainDetails, String searchString, String prevHighestUSN, String dcName, String invocationId
   ) throws Exception {
      this.adSyncCallback.handleDeletedObjects("initial");
      this.resultProp = ADSyncNativeHandler.getModifiedObjects(
         domainDetails,
         searchString,
         (ArrayList)this.attributeList.get(objectIndex),
         prevHighestUSN,
         dcName,
         invocationId,
         (String)this.baseDNList.get(objectIndex),
         this.listener,
         (Boolean)this.excludeSubTreeSearch.get(objectIndex)
      );
      String result = (String)this.resultProp.get("ERR_MSG");
      if (result.equalsIgnoreCase("false")) {
         this.resultProp.put("IS_SYNC_SUCCESS", false);
         this.adSyncCallback.handleDeletedObjects("error");
      } else {
         this.adSyncCallback.handleDeletedObjects("completed");
         boolean isSyncSuccess = this.adSyncCallback.waitForCompletion((String)this.objectList.get(objectIndex));
         this.resultProp.put("METHOD", "usn");
         this.resultProp.put("IS_SYNC_SUCCESS", isSyncSuccess);
      }
   }

   @Override
   public void startADSyncOtherObjects() throws Exception {
      boolean performFullSync = "true".equalsIgnoreCase((String)this.domainDetails.get("PERFORM_FULL_SYNC"));
      if (this.objectClass == null && (this.domainId == null || performFullSync)) {
         if (this.isOthersSync) {
            logger.log(Level.INFO, " Sync for others object of domain  DomainName = " + StringUtil.maskExceptFirstAndLast(this.domainName) + " is started");
            this.adSyncCallback.updateOtherObjects(this.domainDetails);
            logger.log(Level.INFO, " Sync for others object of domain  DomainName = " + StringUtil.maskExceptFirstAndLast(this.domainName) + " is finished");
         }

         if (this.isSuccessful) {
            updateADSyncDetails(this.domainName, this.isFullSync, this.isOthersSync, this.dataSyncId);
         }
      }
   }

   @Override
   public void postADSyncProcessor() throws Exception {
      this.adSyncCallback.waitForCompletion();
      Hashtable updateDetails = new Hashtable();
      updateDetails.put("OBJECTS", this.objectList);
      updateDetails.put("IS_OTHERS_SYNC", this.isOthersSync);
      updateDetails.put("IS_FULL_SYNC_ATTEMPT", this.isFullSync);
      String errorMessage = (String)this.resultProp.get("ERROR_MESSAGE");
      if (errorMessage != null) {
         updateDetails.put("ERROR_MESSAGE", errorMessage);
      }

      this.adSyncCallback.postNativeUpdation(updateDetails);
      String fullSync = (String)this.resultProp.get("IS_FULL_SYNC");
      this.isFullSync = fullSync.equalsIgnoreCase("true");
      if (this.isAuditEnabled) {
         updateAuditDetails(this.domainName, this.syncStartTime, this.isFullSync, this.isOthersSync, this.method, this.isSuccessful, errorMessage);
      }
   }
}
