package com.manageengine.ads.fw.adsync;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.adsync.syncstatusupdater.ADSyncStatusUpdater;
import com.manageengine.ads.fw.ldap.ad.ADSADException;
import com.manageengine.ads.fw.util.CommonUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Logger;

public class ADReportSyncHandler {
   private static Logger logger = Logger.getLogger(ADReportSyncHandler.class.getName());
   protected static Logger adSyncLogger = Logger.getLogger("ADSyncLogger");

   public static void synchronizeData(Properties prop, Long objectID, Integer dataSyncId, Long regID, Hashtable otherPropertiesHash) {
      String domainName = null;

      try {
         domainName = (String)prop.get("DOMAIN_NAME");
         ADSyncStatusUpdater.getInstance().updateStatus(regID, objectID, domainName, 1);
         if (prop.get("DOMAIN_ID") == null) {
            Object var10000 = null;
         } else {
            Long.valueOf((String)prop.get("DOMAIN_ID"));
         }

         Hashtable hash = new Hashtable();
         Boolean isNewlyAddedDomain = false;
         Boolean isSuccessful = true;
         String className = null;
         String syncRetrievalMethod = null;
         Boolean fullSyncOnDcChange = false;
         Boolean fullSyncInNonBusinessHour = false;
         String method = "cookie";
         Long adSyncId = 0L;
         Long currentTime = System.currentTimeMillis();
         Boolean isFullSync = Boolean.FALSE;
         Properties resultprop = null;
         Criteria dataSyncIdCriteria = new Criteria(Column.getColumn("ADSADSyncSettings", "DATA_SYNC_ID"), dataSyncId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncSettings", dataSyncIdCriteria);
         Row row = obj.getFirstRow("ADSADSyncSettings");
         syncRetrievalMethod = (String)row.get("SYNC_RETRIEVAL_METHOD");
         fullSyncOnDcChange = (Boolean)row.get("FULL_SYNC_ON_DC_CHANGE");
         fullSyncInNonBusinessHour = (Boolean)row.get("FULL_SYNC_IN_NON_BUSINESS_HOUR");
         className = (String)row.get("LISTENER_IMPL_CLASS_NAME");
         hash.put("FULL_SYNC_ON_DC_CHANGE", fullSyncOnDcChange);
         hash.put("FULL_SYNC_IN_NON_BUSINESS_HOUR", fullSyncInNonBusinessHour);
         hash.put("CLASS_NAME", className);
         Long fullSyncInterval = (Long)row.get("FULL_REFRESH_INTERVAL");
         if (fullSyncInterval == 0L) {
            fullSyncInterval = 30L;
         }

         fullSyncInterval = ADSyncHandler.getTimeIntervalInMillis(fullSyncInterval, (String)row.get("FULL_REFRESH_UNIT_OF_TIME"));
         hash.put("FULL_REFRESH_INTERVAL", fullSyncInterval);
         Criteria c = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_NAME"), domainName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSADSynchronization", "OBJECT_ID"), objectID, 0));
         c = c.and(new Criteria(Column.getColumn("ADSADSynchronization", "DATA_SYNC_ID"), dataSyncId, 0));
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSADSynchronization", c);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getFirstRow("ADSADSynchronization");
            adSyncId = (Long)r.get("AD_SYNC_ID");
            Long lastRefreshTime = (Long)r.get("DEFAULT_OBJS_REFRESHED_TIME");
            hash.put("AD_SYNC_ID", adSyncId);
            hash.put("LAST_REFRESH_TIME", lastRefreshTime);
            hash.put("LAST_FULL_REFRESH_TIME", (Long)r.get("FULL_REFRESHED_TIME"));
         } else {
            isFullSync = true;
            isNewlyAddedDomain = true;
         }

         hash.put("IS_FULL_SYNC", isFullSync);
         hash.put("CLASS_NAME", className);
         Class classToInvoke = Class.forName(className.trim());
         ADSyncListener listener = new ADSyncListener();
         ADSyncInterface adsync = (ADSyncInterface)classToInvoke.newInstance();
         ArrayList objectList = new ArrayList();
         ArrayList searchStrings = new ArrayList();
         ArrayList attributeList = new ArrayList();
         ArrayList baseDNList = new ArrayList();
         ArrayList searchPref = new ArrayList();
         ArrayList isFunctionalLevelBasedList = new ArrayList();
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSADSyncObjects"));
         query.addSelectColumn(Column.getColumn("ADSADSyncObjects", "*"));
         SortColumn sortColumn = new SortColumn("ADSADSyncObjects", "PRIORITY_ID", true);
         query.addSortColumn(sortColumn);
         Criteria crit = new Criteria(Column.getColumn("ADSADSyncObjects", "OBJECT_ID"), objectID, 0);
         query.setCriteria(crit);
         obj = CommonUtil.getCachedPersistence().get(query);
         if (obj.isEmpty()) {
            ADSyncStatusUpdater.getInstance().updateStatus(regID, objectID, domainName, 2);
            return;
         }

         Iterator it = obj.getRows("ADSADSyncObjects");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Long objectId = (Long)r.get("OBJECT_ID");
            String syncObjectRetrievalMethod = (String)r.get("SYNC_RETRIEVAL_METHOD");
            if (syncObjectRetrievalMethod != null) {
               syncRetrievalMethod = syncObjectRetrievalMethod;
            }

            Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjAttributes", "OBJECT_ID"), objectId, 0);
            obj = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncObjAttributes", criteria);
            ArrayList objectAttrib = new ArrayList();
            if (!obj.isEmpty()) {
               Iterator it1 = obj.getRows("ADSADSyncObjAttributes");

               while (it1.hasNext()) {
                  Row r1 = (Row)it1.next();
                  objectAttrib.add((String)r1.get("ATTRIB_LDAP_NAME"));
               }
            }

            objectList.add((String)r.get("OBJECT_TYPE"));
            searchStrings.add((String)r.get("SEARCH_STRING"));
            Object baseDN = r.get("BASE_DN");
            if (baseDN == null) {
               baseDNList.add((String)prop.get("DEFAULT_NAMING_CONTEXT"));
            } else {
               baseDNList.add((String)baseDN);
            }

            searchPref.add((Long)r.get("SEARCH_PREFERENCE"));
            isFunctionalLevelBasedList.add((Boolean)r.get("IS_FUNCTIONAL_LEVEL_BASED"));
            attributeList.add(objectAttrib);
         }

         Hashtable otherPropertiesHashClone = (Hashtable)otherPropertiesHash.clone();
         otherPropertiesHashClone.put("DC_STATUS_OBJECT", ADSyncStatusUpdater.getInstance().getDCStatusHash(regID, objectID, domainName));
         adsync.setOtherProperties(otherPropertiesHashClone);
         adsync.setAttributeList((ArrayList)attributeList.get(0));
         adsync.initialize(domainName, objectList, isNewlyAddedDomain);

         for (int i = 0; i < objectList.size(); i++) {
            if (isSuccessful) {
               if (syncRetrievalMethod.equalsIgnoreCase("BOTH") && (Boolean)isFunctionalLevelBasedList.get(i) && ADSyncHandler.isForestFuntionLevel2000(prop)) {
                  resultprop = fetchData(
                     prop,
                     hash,
                     (String)objectList.get(i),
                     null,
                     (String)searchStrings.get(i),
                     (ArrayList)attributeList.get(i),
                     "USN",
                     listener,
                     adsync,
                     (String)baseDNList.get(i),
                     (Long)searchPref.get(i),
                     dataSyncId,
                     objectID,
                     regID
                  );
               } else {
                  resultprop = fetchData(
                     prop,
                     hash,
                     (String)objectList.get(i),
                     null,
                     (String)searchStrings.get(i),
                     (ArrayList)attributeList.get(i),
                     syncRetrievalMethod,
                     listener,
                     adsync,
                     (String)baseDNList.get(i),
                     (Long)searchPref.get(i),
                     dataSyncId,
                     objectID,
                     regID
                  );
               }

               String isValid = (String)resultprop.get("ERR_MSG");
               isSuccessful = isValid.equalsIgnoreCase("true");
               if (!isSuccessful) {
                  isSuccessful = adsync.handleError(resultprop);
               }

               method = (String)resultprop.get("METHOD");
            }
         }

         String fullSync = (String)resultprop.get("IS_FULL_SYNC");
         isFullSync = fullSync.equalsIgnoreCase("true");
         if (isSuccessful) {
            updateADSyncDetails(domainName, isFullSync, Boolean.FALSE, dataSyncId, objectID);
         }

         adsync.waitForCompletion();
         Hashtable updateDetails = new Hashtable();
         updateDetails.put("OBJECTS", objectList);
         adsync.postNativeUpdation(updateDetails);
         ADSyncStatusUpdater.getInstance().updateStatus(regID, objectID, domainName, 3, resultprop);
      } catch (Exception var45) {
         var45.printStackTrace();
         ADSyncStatusUpdater.getInstance().updateStatus(regID, objectID, domainName, 2);
      }
   }

   private static Properties fetchData(
      Properties prop,
      Hashtable syncDetails,
      String objectClass,
      HashMap<String, Properties> objectTypesDomainDetail,
      String searchString,
      ArrayList objectAttrib,
      String syncRetrievalMethod,
      ADSyncListener listener,
      ADSyncInterface adsync,
      String baseDn,
      long searchPref,
      int dataSyncId,
      Long objectID,
      Long regID
   ) {
      Long startTime = System.currentTimeMillis();
      boolean isFullSync = false;
      String method = "cookie";

      try {
         Properties resultProp = null;
         String domainName = (String)prop.get("DOMAIN_NAME");
         Long adSyncId = 0L;
         Long highestUSN = 0L;
         Long lastRefreshTime = 0L;
         Long lastFullRefreshTime = 0L;
         Long fullSyncInterval = 0L;
         int[] cookie = null;
         String dcNameCookie = null;
         String dcNameUSN = null;
         String invocationId = null;
         String isValid = "false";
         boolean isSyncSuccess = false;
         boolean skipFullSyncOnDCChange = false;
         boolean fullSyncInNonBusinessHour = false;
         if (syncDetails.get("AD_SYNC_ID") != null) {
            adSyncId = (Long)syncDetails.get("AD_SYNC_ID");
         }

         if (syncDetails.get("LAST_REFRESH_TIME") != null) {
            lastRefreshTime = (Long)syncDetails.get("LAST_REFRESH_TIME");
         }

         if (syncDetails.get("LAST_FULL_REFRESH_TIME") != null) {
            lastFullRefreshTime = (Long)syncDetails.get("LAST_FULL_REFRESH_TIME");
         }

         if (syncDetails.get("FULL_SYNC_ON_DC_CHANGE") != null) {
            skipFullSyncOnDCChange = !(Boolean)syncDetails.get("FULL_SYNC_ON_DC_CHANGE");
         }

         if (syncDetails.get("FULL_SYNC_IN_NON_BUSINESS_HOUR") != null) {
            fullSyncInNonBusinessHour = (Boolean)syncDetails.get("FULL_SYNC_IN_NON_BUSINESS_HOUR");
         }

         fullSyncInterval = (Long)syncDetails.get("FULL_REFRESH_INTERVAL");
         isFullSync = (Boolean)syncDetails.get("IS_FULL_SYNC");
         if (!isFullSync) {
            ArrayList prevSyncResults = getADSyncResults(objectID, baseDn);

            for (int i = 0; i < prevSyncResults.size(); i++) {
               Hashtable dirSyncDetails = (Hashtable)prevSyncResults.get(i);
               if (dirSyncDetails.get("COOKIE") != null) {
                  cookie = (int[])dirSyncDetails.get("COOKIE");
               }

               if (dirSyncDetails.get("INVOCATION_ID") != null) {
                  invocationId = (String)dirSyncDetails.get("INVOCATION_ID");
               }

               if (dirSyncDetails.get("USN_VALUE") != null) {
                  highestUSN = (Long)dirSyncDetails.get("USN_VALUE");
               }

               if (dirSyncDetails.get("LAST_METHOD_USED") != null) {
                  method = (String)dirSyncDetails.get("LAST_METHOD_USED");
               }

               if (dirSyncDetails.get("COOKIE_DC_NAME") != null) {
                  dcNameCookie = (String)dirSyncDetails.get("COOKIE_DC_NAME");
               }

               if (dirSyncDetails.get("USN_DC_NAME") != null) {
                  dcNameUSN = (String)dirSyncDetails.get("USN_DC_NAME");
               }

               isFullSync = (Boolean)dirSyncDetails.get("IS_FULL_SYNC");
               if (lastFullRefreshTime > 0L && System.currentTimeMillis() - lastFullRefreshTime > fullSyncInterval && !fullSyncInNonBusinessHour) {
                  isFullSync = true;
               }

               resultProp = doSync(
                  prop,
                  objectID,
                  objectClass,
                  searchString,
                  objectAttrib,
                  domainName,
                  objectTypesDomainDetail,
                  syncRetrievalMethod,
                  invocationId,
                  dcNameUSN,
                  highestUSN,
                  dcNameCookie,
                  cookie,
                  isFullSync,
                  listener,
                  adsync,
                  baseDn,
                  searchPref,
                  lastRefreshTime,
                  regID,
                  skipFullSyncOnDCChange
               );
               isValid = (String)resultProp.get("ERR_MSG");
               isSyncSuccess = (Boolean)resultProp.get("IS_SYNC_SUCCESS");
               if (isValid.equalsIgnoreCase("true") && isSyncSuccess) {
                  break;
               }
            }

            if (!isValid.equalsIgnoreCase("true") || !isSyncSuccess) {
               isFullSync = true;
            }
         }

         if (isFullSync) {
            resultProp = doSync(
               prop,
               objectID,
               objectClass,
               searchString,
               objectAttrib,
               domainName,
               objectTypesDomainDetail,
               syncRetrievalMethod,
               invocationId,
               dcNameUSN,
               highestUSN,
               dcNameCookie,
               cookie,
               isFullSync,
               listener,
               adsync,
               baseDn,
               searchPref,
               lastRefreshTime,
               regID,
               skipFullSyncOnDCChange
            );
         }

         isValid = (String)resultProp.get("ERR_MSG");
         isSyncSuccess = (Boolean)resultProp.get("IS_SYNC_SUCCESS") && listener.isSyncSuccess();
         if (isValid.equalsIgnoreCase("true") && isSyncSuccess) {
            updateADSyncResults(domainName, objectClass, baseDn, resultProp, isFullSync, dataSyncId, objectID, skipFullSyncOnDCChange);
         }

         adSyncLogger.info(
            "Sync Completed - objectId :: "
               + objectID
               + " DCName :: "
               + resultProp.get("DC_NAME")
               + " isSyncSuccess ::"
               + isSyncSuccess
               + " is Valid :: "
               + isValid
               + " Time Taken :: "
               + (System.currentTimeMillis() - startTime)
         );
         resultProp.put("IS_FULL_SYNC", isFullSync ? "true" : "false");
         if (resultProp.get("METHOD") == null) {
            resultProp.put("METHOD", method);
         }

         return resultProp;
      } catch (ADSADException var36) {
         adSyncLogger.info("Sync Error - objectId " + objectID + " for domainName " + (String)prop.get("DOMAIN_NAME") + " isSyncSuccess ::false");
         Properties resultPropx = new Properties();
         resultPropx.put("ERR_MSG", "false");
         resultPropx.put("IS_FULL_SYNC", isFullSync ? "true" : "false");
         if (resultPropx.get("METHOD") == null) {
            resultPropx.put("METHOD", method);
         }

         resultPropx.put("ERROR_SEVERITY", var36.getExceptionSeverity());
         resultPropx.put("ERROR_CODE", var36.getExceptionCode());
         resultPropx.put("ERROR_MESSAGE", var36.getExceptionMsg());
         resultPropx.put("ERROR_KEY", var36.getExceptionKey());
         return resultPropx;
      } catch (Exception var37) {
         var37.printStackTrace();
         Properties resultPropx = new Properties();
         resultPropx.put("ERR_MSG", "false");
         resultPropx.put("IS_FULL_SYNC", isFullSync ? "true" : "false");
         if (resultPropx.get("METHOD") == null) {
            resultPropx.put("METHOD", method);
         }

         return resultPropx;
      }
   }

   private static Properties doSync(
      Properties prop,
      Long objectID,
      String objectClass,
      String searchString,
      ArrayList objectAttrib,
      String domainName,
      HashMap<String, Properties> objectTypesDomainDetail,
      String syncRetrievalMethod,
      String invocationId,
      String dcNameUSN,
      Long highestUSN,
      String dcNameCookie,
      int[] cookie,
      Boolean isFullSync,
      ADSyncListener listener,
      ADSyncInterface adsync,
      String baseDn,
      long searchPref,
      Long lastRefreshTime,
      Long regID,
      boolean skipFullSyncOnDCChange
   ) throws Exception {
      Properties resultProp = null;
      String isValid = "false";
      ArrayList dcList = (ArrayList)prop.get("DOMAIN_CONTROLLER_LIST");
      if (!syncRetrievalMethod.equalsIgnoreCase("USN")) {
         if (syncRetrievalMethod.equalsIgnoreCase("COOKIE") && cookie == null) {
            isFullSync = true;
         }

         if (dcNameCookie != null && !isFullSync) {
            ArrayList prevSyncDCList = new ArrayList();
            prevSyncDCList.add(dcNameCookie);
            prop.put("DOMAIN_CONTROLLER_LIST", prevSyncDCList);
         }

         adSyncLogger.info(
            "Sync started - regid :: "
               + regID
               + " , objectid :: "
               + objectID
               + " objectClass  :: "
               + objectClass
               + " , prev dc name :: "
               + dcNameCookie
               + " , sync method ::  cookie , full sync :: "
               + isFullSync
         );
         if (isFullSync) {
            resultProp = listener.updateObjects(
               prop, objectClass, objectTypesDomainDetail, null, searchString, objectAttrib, null, null, null, isFullSync, adsync, baseDn, searchPref, true
            );
         } else {
            try {
               resultProp = listener.updateObjects(
                  prop,
                  objectClass,
                  objectTypesDomainDetail,
                  cookie,
                  searchString,
                  objectAttrib,
                  null,
                  dcNameCookie,
                  invocationId,
                  isFullSync,
                  adsync,
                  baseDn,
                  searchPref,
                  true
               );
            } catch (ADSADException var28) {
               String errMsg = var28.getExceptionMsg();
               if (resultProp == null) {
                  resultProp = new Properties();
               }

               if (errMsg == null || !errMsg.equalsIgnoreCase("ads.domain_confg.native.failure.given_servers_not_opertional")) {
                  adSyncLogger.info("Sync Error in cookie method for objectId :: " + objectID + ", DC :: " + dcNameCookie + " , Native Err :: " + errMsg);
                  throw var28;
               }

               adSyncLogger.info("Sync Error in cookie method for objectId :: " + objectID + ", DC :: " + dcNameCookie + " is not operational.");
               prop.put("DOMAIN_CONTROLLER_LIST", dcList);
               resultProp.put("ERR_MSG", "dcChanges");
               resultProp.put("IS_SYNC_SUCCESS", false);
               if (skipFullSyncOnDCChange) {
                  return resultProp;
               }
            }
         }

         isValid = (String)resultProp.get("ERR_MSG");
         if (!isFullSync && isValid.equalsIgnoreCase("dcChanges")) {
            if (skipFullSyncOnDCChange) {
               return resultProp;
            }

            isFullSync = true;
            adSyncLogger.info(
               "regId: "
                  + regID
                  + " - doSync of objectId "
                  + objectID
                  + " for domain Name "
                  + domainName
                  + " triggering full Sync due to DC Change and Sync Method is COOKIE"
            );
            resultProp = listener.updateObjects(
               prop, objectClass, objectTypesDomainDetail, null, searchString, objectAttrib, null, null, null, isFullSync, adsync, baseDn, searchPref, true
            );
            isValid = (String)resultProp.get("ERR_MSG");
            if (isValid.equalsIgnoreCase("false")) {
               isFullSync = false;
            }
         }

         if (resultProp.containsKey("ERROR_MESSAGE")) {
            resultProp.put("OBJECT_TYPE", objectClass);
         }
      }

      if (isValid.equalsIgnoreCase("false") && !syncRetrievalMethod.equalsIgnoreCase("COOKIE")) {
         if (highestUSN == 0L) {
            isFullSync = true;
         }

         if (dcNameUSN != null && !isFullSync) {
            ArrayList prevSyncDCList = new ArrayList();
            prevSyncDCList.add(dcNameUSN);
            prop.put("DOMAIN_CONTROLLER_LIST", prevSyncDCList);
         }

         adSyncLogger.info(
            "Sync started - regid :: "
               + regID
               + " , objectid :: "
               + objectID
               + " objectClass  :: "
               + objectClass
               + " , prev dc name :: "
               + dcNameUSN
               + " , sync method ::  usn , full sync :: "
               + isFullSync
         );
         if (isFullSync) {
            resultProp = listener.updateObjects(
               prop, objectClass, objectTypesDomainDetail, null, searchString, objectAttrib, 0L, null, null, isFullSync, adsync, baseDn, searchPref, true
            );
         } else {
            try {
               resultProp = listener.updateObjects(
                  prop,
                  objectClass,
                  objectTypesDomainDetail,
                  null,
                  searchString,
                  objectAttrib,
                  highestUSN,
                  dcNameUSN,
                  invocationId,
                  isFullSync,
                  adsync,
                  baseDn,
                  searchPref,
                  true
               );
            } catch (ADSADException var27) {
               String errMsgx = var27.getExceptionMsg();
               if (resultProp == null) {
                  resultProp = new Properties();
               }

               if (errMsgx == null || !errMsgx.equalsIgnoreCase("ads.domain_confg.native.failure.given_servers_not_opertional")) {
                  adSyncLogger.info("Sync Error in usn method for objectId :: " + objectID + ", DC :: " + dcNameUSN + " , Native Err :: " + errMsgx);
                  throw var27;
               }

               adSyncLogger.info("Sync Error in usn method for objectId :: " + objectID + ", DC :: " + dcNameUSN + " is not operational.");
               prop.put("DOMAIN_CONTROLLER_LIST", dcList);
               resultProp.put("ERR_MSG", "false");
               resultProp.put("IS_SYNC_SUCCESS", false);
               if (skipFullSyncOnDCChange) {
                  return resultProp;
               }
            }
         }

         isValid = (String)resultProp.get("ERR_MSG");
         if (!isFullSync && isValid.equalsIgnoreCase("false")) {
            if (skipFullSyncOnDCChange) {
               return resultProp;
            }

            adSyncLogger.info(
               "regId: "
                  + regID
                  + " - doSync of objectId "
                  + objectID
                  + " from dcName : "
                  + dcNameUSN
                  + " started as USN Method and lastRefreshTime ::"
                  + lastRefreshTime
            );
            searchString = "(&" + searchString + "(whenChanged>=" + getLastRefreshTime(lastRefreshTime) + "))";
            resultProp = listener.updateObjects(
               prop, objectClass, objectTypesDomainDetail, null, searchString, objectAttrib, 0L, null, null, isFullSync, adsync, baseDn, searchPref, true
            );
         }
      }

      return resultProp;
   }

   private static String getLastRefreshTime(Long lastRefreshTime) {
      String time = "";
      SimpleDateFormat formatter = new SimpleDateFormat("yyyyMMddHHmmss", Locale.US);
      Date date = new Date(lastRefreshTime);
      return formatter.format(date) + ".0Z";
   }

   public static synchronized void updateADSyncResults(
      String domainName, String type, String baseDn, Properties prop, boolean isFullSync, int dataSyncId, Long objectId, boolean skipFullSyncOnDCChange
   ) throws Exception {
      synchronized (ADSyncHandler.obj) {
         Long currentTime = System.currentTimeMillis();
         String method = (String)prop.get("METHOD");
         Long usnValue = 0L;
         Long adSyncId = 0L;
         boolean isUpdate = true;
         if (prop.get("HIGHTEST_USN") != null) {
            usnValue = Long.parseLong((String)prop.get("HIGHTEST_USN"));
         }

         Criteria c = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_NAME"), domainName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSADSynchronization", "OBJECT_ID"), objectId, 0));
         c = c.and(new Criteria(Column.getColumn("ADSADSynchronization", "DATA_SYNC_ID"), dataSyncId, 0));
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSADSynchronization");
         tableList.add("ADSADSyncResults");
         boolean[] isLeftJoins = new boolean[tableList.size()];
         Arrays.fill(isLeftJoins, true);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get(QueryConstructor.get(tableList, isLeftJoins, c));
         Row row = null;
         if (dataObj.isEmpty()) {
            row = new Row("ADSADSynchronization");
            row.set("DOMAIN_NAME", domainName);
            row.set("OBJECT_ID", objectId);
            row.set("DEFAULT_OBJS_REFRESHED_TIME", currentTime);
            row.set("FULL_REFRESHED_TIME", currentTime);
            row.set("DATA_SYNC_ID", dataSyncId);
            row.set("OTHER_OBJS_REFRESHED_TIME", currentTime);
            dataObj.addRow(row);
         } else {
            row = dataObj.getFirstRow("ADSADSynchronization");
            adSyncId = (Long)row.get("AD_SYNC_ID");
         }

         Criteria crit = new Criteria(Column.getColumn("ADSADSyncResults", "OBJECT_TYPE"), type, 0);
         if (baseDn != null) {
            crit = crit.and(new Criteria(Column.getColumn("ADSADSyncResults", "BASE_DN"), baseDn, 0));
         }

         if (skipFullSyncOnDCChange) {
            Criteria dcCrit = new Criteria(Column.getColumn("ADSADSyncResults", "COOKIE_DC_NAME"), prop.get("DC_NAME"), 0);
            dcCrit = dcCrit.or(new Criteria(Column.getColumn("ADSADSyncResults", "USN_DC_NAME"), prop.get("DC_NAME"), 0));
            crit = crit.and(dcCrit);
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
         r.set("OBJECT_ID", objectId);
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

         if (isFullSync) {
            r.set("FULL_REFRESHED_TIME", currentTime);
         }

         if (skipFullSyncOnDCChange) {
            r.set("SYNC_TIME", currentTime);
         }

         if (isUpdate) {
            dataObj.updateRow(r);
         } else {
            dataObj.addRow(r);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dataObj);
      }
   }

   public static void updateADSyncDetails(String domainName, boolean isFullSync, Boolean isOthersSync, int dataSyncId, Long objectId) throws Exception {
      synchronized (ADSyncHandler.obj) {
         try {
            Long currentTime = System.currentTimeMillis();
            Criteria c = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_NAME"), domainName, 0);
            c = c.and(new Criteria(Column.getColumn("ADSADSynchronization", "OBJECT_ID"), objectId, 0));
            c = c.and(new Criteria(Column.getColumn("ADSADSynchronization", "DATA_SYNC_ID"), dataSyncId, 0));
            DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSADSynchronization", c);
            if (dataObj.isEmpty()) {
               Row row = new Row("ADSADSynchronization");
               row.set("DOMAIN_NAME", domainName);
               row.set("OBJECT_ID", objectId);
               row.set("DEFAULT_OBJS_REFRESHED_TIME", currentTime);
               row.set("FULL_REFRESHED_TIME", currentTime);
               if (isOthersSync) {
                  row.set("OTHER_OBJS_REFRESHED_TIME", currentTime);
               } else {
                  row.set("OTHER_OBJS_REFRESHED_TIME", 0L);
               }

               row.set("DATA_SYNC_ID", dataSyncId);
               dataObj.addRow(row);
               CommonUtil.getPersistence(new boolean[0]).add(dataObj);
            } else {
               Row row = dataObj.getFirstRow("ADSADSynchronization");
               row.set("DEFAULT_OBJS_REFRESHED_TIME", currentTime);
               if (isFullSync) {
                  row.set("FULL_REFRESHED_TIME", currentTime);
               }

               dataObj.updateRow(row);
               CommonUtil.getPersistence(new boolean[0]).update(dataObj);
            }
         } catch (Exception var11) {
            var11.printStackTrace();
         }
      }
   }

   public static ArrayList getADSyncResults(Long objectID, String baseDN) {
      ArrayList<Hashtable> prevSyncResults = new ArrayList<>();

      try {
         boolean isFullSync = false;
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSADSyncResults"));
         query.addSelectColumn(Column.getColumn("ADSADSyncResults", "*"));
         Criteria crit = new Criteria(Column.getColumn("ADSADSyncResults", "OBJECT_ID"), objectID, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSADSyncResults", "BASE_DN"), baseDN, 0));
         query.setCriteria(crit);
         SortColumn sortColumn = new SortColumn(Column.getColumn("ADSADSyncResults", "SYNC_TIME"), false);
         query.addSortColumn(sortColumn);
         DataObject obj = com.manageengine.ads.fw.common.util.CommonUtil.getPersistence(new boolean[0]).get(query);
         if (!obj.isEmpty()) {
            Iterator itr = obj.getRows("ADSADSyncResults");

            while (itr.hasNext()) {
               Hashtable hash = new Hashtable();
               Row row = (Row)itr.next();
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

               hash.put("IS_FULL_SYNC", isFullSync);
               prevSyncResults.add(hash);
            }
         } else {
            Hashtable hashx = new Hashtable();
            isFullSync = true;
            hashx.put("IS_FULL_SYNC", isFullSync);
            prevSyncResults.add(hashx);
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return prevSyncResults;
   }

   static {
      try {
         ADSyncHandler.checkCookieSupportable();
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }
}
