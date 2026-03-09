package com.manageengine.ads.fw.adsync;

import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.ldap.ad.ADSADListener;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Properties;

public class ADSyncListener implements ADSADListener {
   private ADSyncInterface adsync = null;
   private Long lastRefreshTime = 0L;
   protected boolean isCompleted = true;
   protected ArrayList<String> ouDNList = new ArrayList<>();

   public void addRow(Properties prop) {
      if (this.lastRefreshTime != 0L) {
         ArrayList whenChanged = (ArrayList)prop.get("whenChanged");
         Long modifiedTimeInGMT = new Long((String)whenChanged.get(whenChanged.size() - 1));
         Long modifiedTime = TimeUtil.getSystemTime(modifiedTimeInGMT);
         if (modifiedTime > this.lastRefreshTime - 1L) {
            this.adsync.addRow(prop);
         }
      } else {
         this.adsync.addRow(prop);
      }
   }

   public void setLastRefreshTime(Long t) {
      this.lastRefreshTime = t;
   }

   public boolean isCompleted() {
      return false;
   }

   public Properties updateObjects(
      Properties domainDetails,
      String type,
      HashMap<String, Properties> objectTypesDomainDetail,
      int[] cookie,
      String searchString,
      ArrayList objectAttrib,
      Long prevHighestUSN,
      String dcName,
      String invocationId,
      boolean isFullSync,
      ADSyncInterface adsync,
      String baseDN,
      long searchPref
   ) throws Exception {
      return this.updateObjects(
         domainDetails,
         type,
         objectTypesDomainDetail,
         cookie,
         searchString,
         objectAttrib,
         prevHighestUSN,
         dcName,
         invocationId,
         isFullSync,
         adsync,
         baseDN,
         searchPref,
         false,
         false,
         false
      );
   }

   public Properties updateObjects(
      Properties domainDetails,
      String type,
      HashMap<String, Properties> objectTypesDomainDetail,
      int[] cookie,
      String searchString,
      ArrayList objectAttrib,
      Long prevHighestUSN,
      String dcName,
      String invocationId,
      boolean isFullSync,
      ADSyncInterface adsync,
      String baseDN,
      long searchPref,
      boolean managedByAsDN
   ) throws Exception {
      return this.updateObjects(
         domainDetails,
         type,
         objectTypesDomainDetail,
         cookie,
         searchString,
         objectAttrib,
         prevHighestUSN,
         dcName,
         invocationId,
         isFullSync,
         adsync,
         baseDN,
         searchPref,
         managedByAsDN,
         false,
         false
      );
   }

   public Properties updateObjects(
      Properties domainDetails,
      String type,
      HashMap<String, Properties> objectTypesDomainDetail,
      int[] cookie,
      String searchString,
      ArrayList objectAttrib,
      Long prevHighestUSN,
      String dcName,
      String invocationId,
      boolean isFullSync,
      ADSyncInterface adsync,
      String baseDN,
      long searchPref,
      boolean managedByAsDN,
      boolean isMultiDc
   ) throws Exception {
      return this.updateObjects(
         domainDetails,
         type,
         objectTypesDomainDetail,
         cookie,
         searchString,
         objectAttrib,
         prevHighestUSN,
         dcName,
         invocationId,
         isFullSync,
         adsync,
         baseDN,
         searchPref,
         managedByAsDN,
         isMultiDc,
         false
      );
   }

   public Properties updateObjects(
      Properties domainDetails,
      String type,
      HashMap<String, Properties> objectTypesDomainDetail,
      int[] cookie,
      String searchString,
      ArrayList objectAttrib,
      Long prevHighestUSN,
      String dcName,
      String invocationId,
      boolean isFullSync,
      ADSyncInterface adsync,
      String baseDN,
      long searchPref,
      boolean managedByAsDN,
      boolean isMultiDc,
      boolean excludeSubTreeSearch
   ) throws Exception {
      Properties prop = null;
      boolean isSyncSuccess = true;
      this.adsync = adsync;
      String domainName = (String)domainDetails.get("DOMAIN_NAME");
      String syncType = prevHighestUSN == null ? "COOKIE" : "USN";
      adsync.setSyncType(syncType);
      adsync.setADSyncListener(this);
      searchString = adsync.initialize(type, isFullSync, searchString, objectAttrib, baseDN);
      Properties objectwisedomainDetails = domainDetails;
      if (objectTypesDomainDetail != null) {
         objectwisedomainDetails = objectTypesDomainDetail.get(type);
      }

      if (isMultiDc) {
         adsync.handleDeletedObjects("initial");
         prop = ADSyncNativeHandler.getQueryedObjects(
            domainDetails, searchString, objectAttrib, Long.toString(prevHighestUSN), dcName, invocationId, baseDN, this, managedByAsDN
         );
         isSyncSuccess = adsync.waitForCompletion(type);
         String result = (String)prop.get("ERR_MSG");
         if (result.equalsIgnoreCase("false")) {
            prop.put("IS_SYNC_SUCCESS", false);
            adsync.handleDeletedObjects("error");
            return prop;
         }

         adsync.handleDeletedObjects("completed");
         prop.put("METHOD", "usn");
         if (adsync.getTableName() != null) {
            prop.put("TABLE_NAME", adsync.getTableName());
         }
      } else if (prevHighestUSN == null) {
         prop = ADSyncNativeHandler.getModifiedObjects(
            objectwisedomainDetails, searchString, objectAttrib, cookie, dcName, baseDN, searchPref, this, managedByAsDN, excludeSubTreeSearch
         );
         isSyncSuccess = adsync.waitForCompletion(type);
         String resultx = (String)prop.get("ERR_MSG");
         if (resultx.equalsIgnoreCase("false") || resultx.equalsIgnoreCase("dcChanges")) {
            prop.put("IS_SYNC_SUCCESS", false);
            return prop;
         }

         prop.put("METHOD", "cookie");
         if (adsync.getTableName() != null) {
            prop.put("TABLE_NAME", adsync.getTableName());
         }
      } else {
         adsync.handleDeletedObjects("initial");
         prop = ADSyncNativeHandler.getModifiedObjects(
            domainDetails, searchString, objectAttrib, Long.toString(prevHighestUSN), dcName, invocationId, baseDN, this, managedByAsDN, excludeSubTreeSearch
         );
         isSyncSuccess = adsync.waitForCompletion(type);
         String resultxx = (String)prop.get("ERR_MSG");
         if (resultxx.equalsIgnoreCase("false")) {
            prop.put("IS_SYNC_SUCCESS", false);
            adsync.handleDeletedObjects("error");
            return prop;
         }

         adsync.handleDeletedObjects("completed");
         prop.put("METHOD", "usn");
         if (adsync.getTableName() != null) {
            prop.put("TABLE_NAME", adsync.getTableName());
         }
      }

      prop.put("IS_SYNC_SUCCESS", isSyncSuccess);
      return prop;
   }

   public boolean isSyncSuccess() {
      return this.adsync.isSyncSuccess();
   }

   public ArrayList<String> getOUToTriggerFullSync() {
      return this.ouDNList;
   }

   public void addOUToTriggerFullSync(String ouDN) {
      this.ouDNList.add(ouDN);
   }
}
