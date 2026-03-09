package com.manageengine.ads.fw.common.adsync;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.domain.ADSDomainHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSyncHandler {
   private static final Logger LOGGER = Logger.getLogger(ADSyncHandler.class.getName());
   public Properties domainDetails;
   public String[] objectClass;
   public Boolean isForceFully;
   public Boolean areObjectsDomainSpecific = true;
   public Boolean isFullSync;
   public int dataSyncId;
   public HashMap<String, Properties> objectVsDomainDetails;
   public Long syncStartTime;
   public String method = "cookie";
   public String domainName = null;
   public Long domainId = -1L;
   public String syncRetrievalMethod = null;
   public Long fullSyncInterval = 0L;
   public Long othersSyncInterval = 0L;
   public Boolean isFullSyncIntervalConfigured = true;
   public Boolean isOthersSyncIntervalConfigured = true;
   public Boolean isAuditEnabled = false;
   public String listenerImplClass = null;
   public ADSyncListener listener;
   public Long adSyncId = 0L;
   public Long lastRefreshTime = 0L;
   public Boolean isOthersSync = false;
   public Boolean isNewlyAddedDomain = false;
   public ArrayList objectList;
   public ArrayList searchStrings;
   public ArrayList attributeList;
   public ArrayList baseDNList;
   public ArrayList searchPref;
   public ArrayList excludeSubTreeSearch;
   public ArrayList isFunctionalLevelBasedList;
   public Hashtable dirSyncDetails;

   public ADSyncHandler() {
   }

   public ADSyncHandler(
      Properties prop,
      String[] objectClass,
      boolean isForcefully,
      boolean isFullSync,
      boolean areObjectsDomainSpecific,
      int dataSyncId,
      HashMap<String, Properties> objectTypesDomainDetail
   ) {
      this.domainDetails = prop;
      this.objectClass = objectClass;
      this.isForceFully = isForcefully;
      this.isFullSync = isFullSync;
      this.areObjectsDomainSpecific = areObjectsDomainSpecific;
      this.dataSyncId = dataSyncId;
      this.objectVsDomainDetails = objectTypesDomainDetail;
      this.syncStartTime = System.currentTimeMillis();
   }

   public void synchronizeData() {
      try {
         this.domainName = (String)this.domainDetails.get("DOMAIN_NAME");
         this.domainId = this.domainDetails.get("DOMAIN_ID") == null ? null : Long.valueOf(this.domainDetails.get("DOMAIN_ID").toString());
         this.processSyncSettings();
         this.processDomainLevelInfo();
         this.processObjectLevelInfo();
         this.domainLevelInitialize();
         this.startADSync();
         this.startADSyncOtherObjects();
         this.postADSyncProcessor();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occured in synchronizeData() with exception:", (Throwable)var2);
      }
   }

   public void processSyncSettings() {
      LOGGER.info("Entered into processSyncSettings()...");
      Long fullSyncInterval = 0L;
      Long othersSyncInterval = 0L;

      try {
         Criteria dataSyncIdCriteria = new Criteria(Column.getColumn("ADSADSyncSettings", "DATA_SYNC_ID"), this.dataSyncId, 0);
         DataObject syncSettingsDataObject = CommonUtil.getPersistence().get("ADSADSyncSettings", dataSyncIdCriteria);
         Row row = syncSettingsDataObject.getFirstRow("ADSADSyncSettings");
         this.syncRetrievalMethod = (String)row.get("SYNC_RETRIEVAL_METHOD");
         LOGGER.log(Level.FINER, "syncRetrievalMethod:{0}", this.syncRetrievalMethod);
         fullSyncInterval = (Long)row.get("FULL_REFRESH_INTERVAL");
         if (fullSyncInterval == 0L) {
            fullSyncInterval = 7L;
            this.isFullSyncIntervalConfigured = false;
         }

         if (fullSyncInterval != -1L) {
            fullSyncInterval = getTimeIntervalInMillis(fullSyncInterval, (String)row.get("FULL_REFRESH_UNIT_OF_TIME"));
         }

         LOGGER.log(Level.FINER, "fullSyncInterval:{0}", fullSyncInterval);
         this.fullSyncInterval = fullSyncInterval;
         othersSyncInterval = (Long)row.get("OTHER_OBJ_REFRESH_INTERVAL");
         if (othersSyncInterval == 0L) {
            othersSyncInterval = 1L;
            this.isOthersSyncIntervalConfigured = false;
         }

         if (othersSyncInterval != -1L) {
            othersSyncInterval = getTimeIntervalInMillis(othersSyncInterval, (String)row.get("OTHER_OBJ_UNIT_OF_TIME"));
         }

         LOGGER.log(Level.FINER, "othersSyncInterval:{0}", othersSyncInterval);
         this.othersSyncInterval = othersSyncInterval;
         this.isAuditEnabled = (Boolean)row.get("ENABLE_AUDIT");
         LOGGER.log(Level.FINER, "isAuditEnabled:{0}", this.isAuditEnabled);
         if (this.objectClass != null) {
            this.isAuditEnabled = false;
         }

         this.listenerImplClass = (String)row.get("LISTENER_IMPL_CLASS_NAME");
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occured in processSyncSettings() with Exception :", (Throwable)var6);
      }

      LOGGER.info("Finished processSyncSettings()...");
   }

   public void processDomainLevelInfo() {
      LOGGER.info("Entered into processDomainLevelInfo()...");

      try {
         boolean performFullSync = "true".equalsIgnoreCase((String)this.domainDetails.get("PERFORM_FULL_SYNC"));
         Criteria criteria = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_NAME"), this.domainName, 0);
         if (useDomainIdForMapping()) {
            if (this.domainId != null) {
               criteria = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_ID"), this.domainId, 0);
            } else {
               criteria = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_ID"), getDomainId(this.domainName), 0);
            }
         }

         criteria = criteria.and(new Criteria(Column.getColumn("ADSADSynchronization", "DATA_SYNC_ID"), this.dataSyncId, 0));
         DataObject synchronizationDataObject = CommonUtil.getPersistence().get("ADSADSynchronization", criteria);
         if (!synchronizationDataObject.isEmpty()) {
            LOGGER.log(Level.FINER, "Syncronization table is not empty...");
            Row row = synchronizationDataObject.getFirstRow("ADSADSynchronization");
            this.adSyncId = (Long)row.get("AD_SYNC_ID");
            LOGGER.log(Level.FINER, "adSyncId:{0}", this.adSyncId);
            this.lastRefreshTime = (Long)row.get("DEFAULT_OBJS_REFRESHED_TIME");
            LOGGER.log(Level.FINER, "lastRefreshTime:{0}" + this.lastRefreshTime);
            if (this.objectClass == null && (this.domainId == null || performFullSync)) {
               Long othersSyncTime = (Long)row.get("OTHER_OBJS_REFRESHED_TIME");
               Long fullSyncTime = (Long)row.get("FULL_REFRESHED_TIME");
               if (this.fullSyncInterval != -1L
                  && this.syncStartTime - fullSyncTime > this.fullSyncInterval
                  && (
                     this.isFullSyncIntervalConfigured
                        || !this.isFullSyncIntervalConfigured
                           && (isOneOClock(this.syncStartTime) || isOneOClockSkipped(fullSyncTime, this.fullSyncInterval, this.syncStartTime))
                  )) {
                  LOGGER.log(Level.INFO, " Last updation time of deleted objects is more than a given interval");
                  this.isFullSync = true;
               }

               if (this.othersSyncInterval != -1L
                  && this.syncStartTime - othersSyncTime > this.othersSyncInterval
                  && (
                     this.isOthersSyncIntervalConfigured
                        || !this.isOthersSyncIntervalConfigured
                           && (isOneOClock(this.syncStartTime) || isOneOClockSkipped(othersSyncTime, this.othersSyncInterval, this.syncStartTime))
                  )) {
                  LOGGER.log(Level.INFO, " Last updation time of other objects is more than a given interval");
                  this.isOthersSync = true;
               }
            }
         } else {
            LOGGER.log(Level.INFO, " Full Sync of domain  {0} objects for the first time", new Object[]{this.domainId});
            this.isFullSync = true;
            this.isNewlyAddedDomain = true;
         }
      } catch (DataAccessException var7) {
         LOGGER.log(Level.SEVERE, "Exception occured in processDomainLevelInfo() with Exception :", (Throwable)var7);
      }

      LOGGER.info("Finished processDomainLevelInfo()...");
   }

   public void processObjectLevelInfo() {
      LOGGER.info("Entered into processObjectLevelInfo()...");

      try {
         this.objectList = new ArrayList();
         this.searchStrings = new ArrayList();
         this.attributeList = new ArrayList();
         this.baseDNList = new ArrayList();
         this.searchPref = new ArrayList();
         this.excludeSubTreeSearch = new ArrayList();
         this.isFunctionalLevelBasedList = new ArrayList();
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSADSyncObjects"));
         query.addSelectColumn(Column.getColumn("ADSADSyncObjects", "*"));
         SortColumn sortColumn = new SortColumn("ADSADSyncObjects", "PRIORITY_ID", true);
         query.addSortColumn(sortColumn);
         Criteria crit = null;
         if (this.isFullSync && !this.isForceFully && !this.isNewlyAddedDomain) {
            crit = new Criteria(Column.getColumn("ADSADSyncObjects", "IS_FULL_REFRESEH_ENABLED"), true, 0);
         } else if (!this.isForceFully) {
            crit = new Criteria(Column.getColumn("ADSADSyncObjects", "IS_ENABLED"), true, 0);
         }

         if (this.objectClass != null) {
            if (crit == null) {
               crit = new Criteria(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), this.objectClass, 8);
            } else {
               crit = crit.and(new Criteria(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), this.objectClass, 8));
            }
         }

         if (this.areObjectsDomainSpecific) {
            if (crit == null) {
               crit = new Criteria(Column.getColumn("ADSADSyncObjects", "DOMAIN_ID"), this.domainId, 0);
            } else {
               crit = crit.and(new Criteria(Column.getColumn("ADSADSyncObjects", "DOMAIN_ID"), this.domainId, 0));
            }
         }

         query.setCriteria(crit);
         DataObject dataObject = CommonUtil.getPersistence().get(query);
         if (dataObject.isEmpty()) {
            LOGGER.log(Level.INFO, " ADSADSyncObjects entries are missing");
            return;
         }

         Iterator iterator = dataObject.getRows("ADSADSyncObjects");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Long objectId = (Long)row.get("OBJECT_ID");
            Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjAttributes", "OBJECT_ID"), objectId, 0);
            DataObject attributesDataObject = CommonUtil.getPersistence().get("ADSADSyncObjAttributes", criteria);
            ArrayList objectAttrib = new ArrayList();
            if (!attributesDataObject.isEmpty()) {
               Iterator attributesIterator = attributesDataObject.getRows("ADSADSyncObjAttributes");

               while (attributesIterator.hasNext()) {
                  Row attributeRow = (Row)attributesIterator.next();
                  objectAttrib.add((String)attributeRow.get("ATTRIB_LDAP_NAME"));
               }
            }

            String objType = (String)row.get("OBJECT_TYPE");
            this.objectList.add(objType);
            String searchString = (String)row.get("SEARCH_STRING");
            if (objType.startsWith("custom_")) {
               this.searchStrings.add(formCustomSearchString(searchString, objectId));
            } else {
               this.searchStrings.add(searchString);
            }

            Object baseDN = row.get("BASE_DN");
            if (baseDN != null) {
               this.baseDNList.add((String)baseDN);
            } else {
               this.baseDNList.add((String)this.domainDetails.get("DEFAULT_NAMING_CONTEXT"));
            }

            this.searchPref.add((Long)row.get("SEARCH_PREFERENCE"));
            this.excludeSubTreeSearch.add((Boolean)row.get("EXCLUDE_SUBTREE_SEARCH"));
            this.isFunctionalLevelBasedList.add((Boolean)row.get("IS_FUNCTIONAL_LEVEL_BASED"));
            this.attributeList.add(objectAttrib);
         }

         LOGGER.log(
            Level.FINER,
            "objectList:{0}, searchStrings:{1}, attributeList:{2}, baseDNList:{3}, searchPref:{4}, isFunctionalLevelBasedList:{5}",
            new Object[]{this.objectList, this.searchStrings, this.attributeList, this.baseDNList, this.searchPref, this.isFunctionalLevelBasedList}
         );
      } catch (DataAccessException var14) {
         LOGGER.log(Level.SEVERE, "Exception occured in processObjectLevelInfo() with Exception :", (Throwable)var14);
      }

      LOGGER.info("Finished processObjectLevelInfo()...");
   }

   public void domainLevelInitialize() {
   }

   public void startADSync() throws Exception {
   }

   public void startADSyncOtherObjects() throws Exception {
   }

   public void postADSyncProcessor() throws Exception {
   }

   public String getSyncMethod(int objectIndex) {
      return this.syncRetrievalMethod.equalsIgnoreCase("BOTH")
            && this.isFunctionalLevelBasedList.get(objectIndex)
            && isForestFuntionLevel2000(this.domainDetails)
         ? "USN"
         : this.syncRetrievalMethod;
   }

   public void fetchData(int objectIndex) throws Exception {
      this.dirSyncDetails = getADSyncResults(this.adSyncId, (String)this.objectList.get(objectIndex), (String)this.baseDNList.get(objectIndex));
      LOGGER.log(Level.FINER, "dirSyncDetails:{0}", this.dirSyncDetails);
      this.fetchData(objectIndex, this.getSyncMethod(objectIndex));
   }

   public static Hashtable getADSyncResults(Long adSyncId, String objectType, String baseDN) {
      Hashtable hash = new Hashtable();

      try {
         boolean isFullSync = false;
         Criteria crit = new Criteria(Column.getColumn("ADSADSyncResults", "AD_SYNC_ID"), adSyncId, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSADSyncResults", "OBJECT_TYPE"), objectType, 0));
         crit = crit.and(new Criteria(Column.getColumn("ADSADSyncResults", "BASE_DN"), baseDN, 0));
         DataObject obj = CommonUtil.getPersistence().get("ADSADSyncResults", crit);
         if (obj.isEmpty()) {
            isFullSync = true;
         } else {
            Row row = obj.getFirstRow("ADSADSyncResults");
            if (row.get("COOKIE_VALUE") != null) {
               String cookieStr = (String)row.get("COOKIE_VALUE");
               String[] cookieItems = cookieStr.replaceAll("\\[", "").replaceAll("\\ ", "").replaceAll("\\]", "").split(",");
               int[] tempCookie = new int[cookieItems.length];

               for (int i = 0; i < cookieItems.length; i++) {
                  tempCookie[i] = Integer.parseInt(cookieItems[i]);
               }

               hash.put("COOKIE", tempCookie);
            }

            if (row.get("COOKIE_DC_NAME") != null) {
               hash.put("COOKIE_DC_NAME", row.get("COOKIE_DC_NAME"));
            }

            if (row.get("USN_DC_NAME") != null) {
               hash.put("USN_DC_NAME", row.get("USN_DC_NAME"));
            }

            hash.put("USN_VALUE", row.get("USN_VALUE"));
            hash.put("LAST_METHOD_USED", row.get("LAST_METHOD_USED"));
            if (row.get("INVOCATION_ID") != null) {
               hash.put("INVOCATION_ID", row.get("INVOCATION_ID"));
            }
         }

         hash.put("IS_FULL_SYNC", isFullSync);
      } catch (DataAccessException var12) {
         LOGGER.log(Level.SEVERE, "Exception occured in getADSyncResults() with Exception :", (Throwable)var12);
      }

      return hash;
   }

   public void fetchData(int objectIndex, String syncMethod) throws Exception {
      boolean isFullSync = this.isFullSync;
      String method = "cookie";
      Long highestUSN = 0L;
      int[] cookie = null;
      String dcNameCookie = null;
      String dcNameUSN = null;
      String invocationId = null;
      if (!isFullSync) {
         LOGGER.log(Level.FINER, "Going to be delta sync...");
         if (this.dirSyncDetails.get("COOKIE") != null) {
            cookie = (int[])this.dirSyncDetails.get("COOKIE");
            LOGGER.log(Level.FINER, "cookie:{0}", cookie);
         }

         if (this.dirSyncDetails.get("INVOCATION_ID") != null) {
            invocationId = (String)this.dirSyncDetails.get("INVOCATION_ID");
            LOGGER.log(Level.FINER, "invocationId:{0}", invocationId);
         }

         if (this.dirSyncDetails.get("USN_VALUE") != null) {
            highestUSN = (Long)this.dirSyncDetails.get("USN_VALUE");
            LOGGER.log(Level.FINER, "highestUSN:{0}", highestUSN);
         }

         if (this.dirSyncDetails.get("LAST_METHOD_USED") != null) {
            method = (String)this.dirSyncDetails.get("LAST_METHOD_USED");
            LOGGER.log(Level.FINER, "method:{0}", method);
         }

         if (this.dirSyncDetails.get("COOKIE_DC_NAME") != null) {
            dcNameCookie = (String)this.dirSyncDetails.get("COOKIE_DC_NAME");
            LOGGER.log(Level.FINER, "dcNameCookie:{0}", dcNameCookie);
         }

         if (this.dirSyncDetails.get("USN_DC_NAME") != null) {
            dcNameUSN = (String)this.dirSyncDetails.get("USN_DC_NAME");
            LOGGER.log(Level.FINER, "dcNameUSN:{0}", dcNameUSN);
         }

         isFullSync = (Boolean)this.dirSyncDetails.get("IS_FULL_SYNC");
      }

      this.fetchData(objectIndex, syncMethod, isFullSync, cookie, dcNameCookie, invocationId, method, highestUSN, dcNameUSN);
   }

   public void fetchData(
      int objectIndex,
      String syncMethod,
      Boolean isFullSync,
      int[] cookie,
      String dcNameCookie,
      String invocationId,
      String method,
      Long highestUSN,
      String dcNameUSN
   ) throws Exception {
   }

   public static void updateADSyncResults(String domainName, String type, String baseDn, Properties prop, boolean isFullSync, int dataSyncId) throws Exception {
      updateADSyncResults(null, domainName, type, baseDn, prop, isFullSync, dataSyncId);
   }

   public static void updateADSyncResults(Long domainId, String domainName, String type, String baseDn, Properties prop, boolean isFullSync, int dataSyncId) throws Exception {
      Long currentTime = System.currentTimeMillis();
      String method = (String)prop.get("METHOD");
      Long usnValue = 0L;
      Long adSyncId = 0L;
      Long lastFullRefreshTime = 0L;
      boolean isUpdate = true;
      if (prop.get("HIGHTEST_USN") != null) {
         usnValue = Long.parseLong((String)prop.get("HIGHTEST_USN"));
      }

      Criteria c = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_NAME"), domainName, 0);
      if (useDomainIdForMapping()) {
         if (domainId != null) {
            c = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_ID"), domainId, 0);
         } else {
            c = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_ID"), getDomainId(domainName), 0);
         }
      }

      c = c.and(new Criteria(Column.getColumn("ADSADSynchronization", "DATA_SYNC_ID"), dataSyncId, 0));
      List<String> tableList = new ArrayList<>();
      tableList.add("ADSADSynchronization");
      tableList.add("ADSADSyncResults");
      boolean[] isLeftJoins = new boolean[tableList.size()];
      Arrays.fill(isLeftJoins, true);
      DataObject dataObj = CommonUtil.getPersistence().get(QueryConstructor.get(tableList, isLeftJoins, c));
      Row row = null;
      if (dataObj.isEmpty()) {
         row = new Row("ADSADSynchronization");
         if (useDomainIdForMapping()) {
            if (domainId != null) {
               row.set("DOMAIN_ID", domainId);
            } else {
               row.set("DOMAIN_ID", getDomainId(domainName));
            }
         }

         row.set("DOMAIN_NAME", domainName);
         row.set("DEFAULT_OBJS_REFRESHED_TIME", currentTime);
         row.set("FULL_REFRESHED_TIME", currentTime);
         row.set("DATA_SYNC_ID", dataSyncId);
         row.set("OTHER_OBJS_REFRESHED_TIME", currentTime);
         dataObj.addRow(row);
      } else {
         row = dataObj.getFirstRow("ADSADSynchronization");
         adSyncId = (Long)row.get("AD_SYNC_ID");
         lastFullRefreshTime = (Long)row.get("FULL_REFRESHED_TIME");
      }

      Criteria crit = new Criteria(Column.getColumn("ADSADSyncResults", "OBJECT_TYPE"), type, 0);
      if (baseDn != null) {
         crit = crit.and(new Criteria(Column.getColumn("ADSADSyncResults", "BASE_DN"), baseDn, 0));
      }

      Iterator it = dataObj.getRows("ADSADSyncResults", crit);
      Row r = null;
      if (!it.hasNext()) {
         r = new Row("ADSADSyncResults");
         isUpdate = false;
      } else {
         r = (Row)it.next();
      }

      if (adSyncId == 0L) {
         r.set("AD_SYNC_ID", row.get("AD_SYNC_ID"));
      } else {
         r.set("AD_SYNC_ID", adSyncId);
      }

      r.set("OBJECT_TYPE", type);
      r.set("LAST_METHOD_USED", method);
      if (method.equalsIgnoreCase("cookie")) {
         r.set("COOKIE_DC_NAME", prop.get("DC_NAME"));
      } else {
         r.set("USN_DC_NAME", prop.get("DC_NAME"));
      }

      if (usnValue != 0L) {
         r.set("USN_VALUE", usnValue);
      }

      if (baseDn != null) {
         r.set("BASE_DN", baseDn);
      }

      if (prop.get("COOKIE") != null) {
         int[] temp = (int[])prop.get("COOKIE");
         String resultCookie = Arrays.toString(temp);
         r.set("COOKIE_VALUE", resultCookie);
      }

      if (prop.get("INVOCATION_ID") != null) {
         r.set("INVOCATION_ID", (String)prop.get("INVOCATION_ID"));
      }

      r.set("FULL_REFRESHED_TIME", isFullSync ? currentTime : lastFullRefreshTime);
      if (isUpdate) {
         dataObj.updateRow(r);
      } else {
         dataObj.addRow(r);
      }

      CommonUtil.getPersistence().update(dataObj);
   }

   public static void updateADSyncDetails(String domainName, boolean isFullSync, boolean isOthersSync, int dataSyncId) throws Exception {
      Long currentTime = System.currentTimeMillis();
      Criteria c = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_NAME"), domainName, 0);
      if (useDomainIdForMapping()) {
         Long domainId = getDomainId(domainName);
         c = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_ID"), domainId, 0);
      }

      c = c.and(new Criteria(Column.getColumn("ADSADSynchronization", "DATA_SYNC_ID"), dataSyncId, 0));
      DataObject dataObj = CommonUtil.getPersistence().get("ADSADSynchronization", c);
      if (dataObj.isEmpty()) {
         Row row = new Row("ADSADSynchronization");
         row.set("DOMAIN_NAME", domainName);
         if (useDomainIdForMapping()) {
            row.set("DOMAIN_ID", getDomainId(domainName));
         }

         row.set("DEFAULT_OBJS_REFRESHED_TIME", currentTime);
         row.set("FULL_REFRESHED_TIME", currentTime);
         row.set("OTHER_OBJS_REFRESHED_TIME", currentTime);
         row.set("DATA_SYNC_ID", dataSyncId);
         dataObj.addRow(row);
         CommonUtil.getPersistence().add(dataObj);
      } else {
         Row row = dataObj.getFirstRow("ADSADSynchronization");
         Long lastFullRefreshTime = (Long)row.get("FULL_REFRESHED_TIME");
         row.set("DEFAULT_OBJS_REFRESHED_TIME", currentTime);
         if (isFullSync) {
            row.set("FULL_REFRESHED_TIME", currentTime);
         }

         if (isOthersSync) {
            row.set("OTHER_OBJS_REFRESHED_TIME", currentTime);
         }

         dataObj.updateRow(row);
         CommonUtil.getPersistence().update(dataObj);
      }
   }

   public static void updateAuditDetails(
      String domainName, Long startTime, boolean isFullSync, boolean isOthersSync, String method, boolean isSuccessful, String errorMessage
   ) throws Exception {
      DataObject dataObj = CommonUtil.getPersistence().constructDataObject();
      Row r = new Row("ADSADSyncAudit");
      if (useDomainIdForMapping()) {
         r.set("DOMAIN_ID", getDomainId(domainName));
      }

      r.set("DOMAIN_NAME", domainName);
      r.set("SYNC_START_TIME", new Timestamp(startTime));
      r.set("SYNC_END_TIME", new Timestamp(System.currentTimeMillis()));
      r.set("LAST_METHOD_USED", method);
      r.set("IS_FULL_SYNC", isFullSync);
      r.set("IS_OTHER_OBJS_SYNC", isOthersSync);
      if (isSuccessful) {
         r.set("STATUS_MESSAGE", "SUCCESS");
      } else {
         r.set("STATUS_MESSAGE", "FAILURE");
      }

      if (errorMessage != null) {
         r.set("ERROR_MESSAGE", errorMessage);
      }

      dataObj.addRow(r);
      Timestamp limit = new Timestamp(System.currentTimeMillis() - 2592000000L);
      Criteria c = new Criteria(Column.getColumn("ADSADSyncAudit", "SYNC_END_TIME"), limit, 0);
      dataObj.deleteRows("ADSADSyncAudit", c);
      CommonUtil.getPersistence().update(dataObj);
   }

   public static Long getTimeIntervalInMillis(Long interval, String unit) {
      if (unit.equalsIgnoreCase("DAYS")) {
         interval = interval * 24L * 60L * 60L * 1000L;
      } else if (unit.equalsIgnoreCase("HOURS")) {
         interval = interval * 60L * 60L * 1000L;
      } else if (unit.equalsIgnoreCase("MINUTES")) {
         interval = interval * 60L * 1000L;
      } else if (unit.equalsIgnoreCase("SECONDS")) {
         interval = interval * 1000L;
      }

      return interval;
   }

   public static boolean isOneOClock(Long currentTime) {
      boolean isOneOClock = false;
      Calendar c = Calendar.getInstance();
      c.set(11, 1);
      c.set(12, 0);
      c.set(13, 0);
      c.set(14, 0);
      long diff = currentTime - c.getTimeInMillis();
      if (Math.abs(diff) < 600000L) {
         isOneOClock = true;
      }

      return isOneOClock;
   }

   public static boolean isOneOClockSkipped(Long lastTime, Long interval, Long currentTime) {
      boolean isOneOClockSkipped = false;
      Calendar c = Calendar.getInstance();
      c.setTimeInMillis(lastTime + interval + 86400000L);
      c.set(11, 1);
      c.set(12, 0);
      c.set(13, 0);
      c.set(14, 0);
      if (currentTime > c.getTimeInMillis()) {
         LOGGER.log(Level.INFO, "One o'clock sync is skipped");
         isOneOClockSkipped = true;
      }

      return isOneOClockSkipped;
   }

   public static String formCustomSearchString(String searchString, Long objectId) throws DataAccessException {
      StringBuffer stringBuffer = new StringBuffer(searchString);
      ArrayList<String> list = new ArrayList<>();
      list.add("isRecycled");
      list.add("distinguishedName");
      list.add("objectGUID");
      list.add("isDeleted");
      list.add("countryCode");
      list.add("name");
      list.add("lDAPDisplayName");
      list.add("parentGUID");
      list.add("ou");
      list.add("objectSid");
      list.add("lastKnownParent");
      Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjAttributes", "OBJECT_ID"), objectId, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("ADSADSyncObjAttributes", "ATTRIB_LDAP_NAME"), list.toArray(), 9));
      DataObject obj = CommonUtil.getPersistence().get("ADSADSyncObjAttributes", criteria);
      if (!obj.isEmpty()) {
         for (Iterator iterator = obj.getRows("ADSADSyncObjAttributes"); iterator.hasNext(); searchString = stringBuffer.toString()) {
            Row row = (Row)iterator.next();
            String ldapName = (String)row.get("ATTRIB_LDAP_NAME");
            String attrQueryString = String.format("(%s=*)", ldapName);
            stringBuffer.insert(searchString.length() - 2, attrQueryString);
         }
      }

      return searchString;
   }

   public static boolean isForestFuntionLevel2000(Properties prop) {
      try {
         String forestFunctionalLevel = (String)prop.get("FOREST_FUNCTIONAL_LEVEL");
         if (forestFunctionalLevel.equalsIgnoreCase("Windows 2000")) {
            return true;
         }
      } catch (Exception var2) {
         LOGGER.log(Level.FINE, "while forest functional level exception occured {0}", var2.getMessage());
      }

      return false;
   }

   public static void deleteDomainData(String domainName) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_NAME"), domainName, 0);
         CommonUtil.getPersistence().delete(c);
         c = new Criteria(Column.getColumn("ADSADSyncAudit", "DOMAIN_NAME"), domainName, 0);
         CommonUtil.getPersistence().delete(c);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occured in deleteDomainData with exception:", (Throwable)var2);
      }
   }

   public static boolean useDomainIdForMapping() {
      try {
         return ObjectFactory.getInstance().getProductAdapter().useDomainIdForMappingADSyncTables();
      } catch (Exception var1) {
         LOGGER.log(Level.SEVERE, "Exception while getting details from ADSyncTables", (Throwable)var1);
         return false;
      }
   }

   public static long getDomainId(String domainName) {
      Long domainId = ADSDomainHandler.getDomainDetails(String.valueOf(domainName)).getLong("DOMAIN_ID");
      return domainId;
   }
}
