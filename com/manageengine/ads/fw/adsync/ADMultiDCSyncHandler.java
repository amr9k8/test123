package com.manageengine.ads.fw.adsync;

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
import com.manageengine.ads.fw.adsync.syncstatusupdater.ADSyncStatusObject;
import com.manageengine.ads.fw.adsync.syncstatusupdater.ADSyncStatusUpdater;
import com.manageengine.ads.fw.ldap.ad.ADSADException;
import com.manageengine.ads.fw.util.CommonUtil;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.TimeZone;
import java.util.logging.Logger;

public class ADMultiDCSyncHandler {
   private static Logger logger = Logger.getLogger(ADMultiDCSyncHandler.class.getName());
   protected static Logger adSyncLogger = Logger.getLogger("ADSyncLogger");

   public static void synchronizeData(Properties prop, Long objectID, Integer dataSyncId, Long regID, String dcName, Hashtable otherPropertiesHash) {
      try {
         ADSyncStatusUpdater.getInstance().updateStatus(regID, objectID, dcName, 1);
         String domainName = (String)prop.get("DOMAIN_NAME");
         Hashtable hash = new Hashtable();
         Boolean isNewlyAddedDomain = false;
         Boolean isSuccessful = true;
         String className = null;
         String syncRetrievalMethod = null;
         String method = "cookie";
         Long adSyncId = 0L;
         Boolean isFullSync = Boolean.FALSE;
         Properties resultprop = null;
         Criteria dataSyncIdCriteria = new Criteria(Column.getColumn("ADSADSyncSettings", "DATA_SYNC_ID"), dataSyncId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncSettings", dataSyncIdCriteria);
         Row row = obj.getFirstRow("ADSADSyncSettings");
         syncRetrievalMethod = (String)row.get("SYNC_RETRIEVAL_METHOD");
         className = (String)row.get("LISTENER_IMPL_CLASS_NAME");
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
         } else {
            isFullSync = true;
            isNewlyAddedDomain = true;
         }

         hash.put("IS_FULL_SYNC", isFullSync);
         hash.put("CLASS_NAME", className);
         Class classToInvoke = Class.forName(className.trim());
         ADSyncListener listener = new ADSyncListener();
         ADSyncInterface adsync = (ADSyncInterface)classToInvoke.newInstance();
         className = (String)row.get("LISTENER_IMPL_CLASS_NAME");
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
            ADSyncStatusUpdater.getInstance().updateStatus(regID, objectID, dcName, 2);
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
            baseDNList.add((String)prop.get("DEFAULT_NAMING_CONTEXT"));
            searchPref.add((Long)r.get("SEARCH_PREFERENCE"));
            isFunctionalLevelBasedList.add((Boolean)r.get("IS_FUNCTIONAL_LEVEL_BASED"));
            attributeList.add(objectAttrib);
         }

         Hashtable otherPropertiesHashClone = (Hashtable)otherPropertiesHash.clone();
         otherPropertiesHashClone.put("DC_STATUS_OBJECT", ADSyncStatusUpdater.getInstance().getDCStatusHash(regID, objectID, dcName));
         otherPropertiesHashClone.put("DC_NAME", dcName);
         adsync.setAttributeList((ArrayList)attributeList.get(0));
         adsync.setOtherProperties(otherPropertiesHashClone);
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
                     dcName,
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
                     dcName,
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

         if (isSuccessful) {
            ADReportSyncHandler.updateADSyncDetails(domainName, isFullSync, Boolean.FALSE, dataSyncId, objectID);
         }

         Hashtable updateDetails = new Hashtable();
         updateDetails.put("OBJECTS", objectList);
         adsync.postNativeUpdation(updateDetails);
         updateAuditDetails(dcName, isSuccessful, resultprop, regID);
         String fullSync = (String)resultprop.get("IS_FULL_SYNC");
         isFullSync = fullSync.equalsIgnoreCase("true");
         String isValid = (String)resultprop.get("ERR_MSG");
         isSuccessful = isValid.equalsIgnoreCase("true");
         if (isSuccessful) {
            ADSyncStatusUpdater.getInstance().updateStatus(regID, objectID, dcName, 3, resultprop);
         } else {
            ADSyncStatusUpdater.getInstance().updateStatus(regID, objectID, dcName, 2, resultprop);
         }
      } catch (Exception var41) {
         var41.printStackTrace();
         ADSyncStatusUpdater.getInstance().updateStatus(regID, objectID, dcName, 2);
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
      String dcName,
      Long regID
   ) {
      boolean isFullSync = false;
      String method = "cookie";
      String tableName = null;
      boolean isNewTableCreated = false;

      try {
         Properties resultProp = null;
         String domainName = (String)prop.get("DOMAIN_NAME");
         Long adSyncId = 0L;
         Long highestUSN = 0L;
         Long lastRefreshTime = 0L;
         int[] cookie = null;
         String dcNameCookie = null;
         String invocationId = null;
         String isValid = "false";
         Long syncTime = 0L;
         if (syncDetails.get("AD_SYNC_ID") != null) {
            adSyncId = (Long)syncDetails.get("AD_SYNC_ID");
         }

         if (syncDetails.get("LAST_REFRESH_TIME") != null) {
            lastRefreshTime = (Long)syncDetails.get("LAST_REFRESH_TIME");
         }

         isFullSync = (Boolean)syncDetails.get("IS_FULL_SYNC");
         if (!isFullSync) {
            Hashtable dirSyncDetails = getADSyncResults(adSyncId, objectClass, baseDn, dcName);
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

            if (dirSyncDetails.get("TABLE_NAME") != null) {
               tableName = (String)dirSyncDetails.get("TABLE_NAME");
            }

            if (dirSyncDetails.get("SYNC_TIME") != null) {
               syncTime = (Long)dirSyncDetails.get("SYNC_TIME");
            }

            isFullSync = (Boolean)dirSyncDetails.get("IS_FULL_SYNC");
         } else {
            Hashtable dirSyncDetailsx = getADSyncResults(adSyncId, objectClass, baseDn, dcName);
            if (dirSyncDetailsx.get("TABLE_NAME") != null) {
               String prevtableName = (String)dirSyncDetailsx.get("TABLE_NAME");

               try {
                  CommonUtil.getPersistence(new boolean[0]).dropTable(prevtableName);
               } catch (Exception var34) {
                  var34.printStackTrace();
               }
            }
         }

         if (tableName == null) {
            tableName = adsync.createMultiDCTable(dcName);
            isNewTableCreated = true;
         }

         adsync.setMultiDCTableName(tableName);
         Long startsTime = System.currentTimeMillis();
         if (isValid.equalsIgnoreCase("false") && !syncRetrievalMethod.equalsIgnoreCase("COOKIE")) {
            Long syncFileTime = getFileTime(syncTime);
            if (highestUSN == 0L) {
               isFullSync = true;
               syncTime = 0L;
               syncFileTime = 0L;
            }

            searchString = searchString.replaceAll("%syncTime%", syncFileTime.toString());
            searchString = searchString.replaceAll("%highestUSN%", highestUSN.toString());
            adSyncLogger.info(
               "Sync started - regid :: " + regID + " , MDC Objectid :: " + objectID + " , dc name :: " + dcName + " , full sync :: " + isFullSync
            );
            resultProp = listener.updateObjects(
               prop,
               objectClass,
               objectTypesDomainDetail,
               null,
               searchString,
               objectAttrib,
               highestUSN,
               dcName,
               invocationId,
               isFullSync,
               adsync,
               baseDn,
               searchPref,
               Boolean.FALSE,
               Boolean.TRUE
            );
            isValid = (String)resultProp.get("ERR_MSG");
            if (isValid.equalsIgnoreCase("false")) {
               resultProp = listener.updateObjects(
                  prop,
                  objectClass,
                  objectTypesDomainDetail,
                  null,
                  searchString,
                  objectAttrib,
                  0L,
                  dcName,
                  null,
                  isFullSync,
                  adsync,
                  baseDn,
                  searchPref,
                  Boolean.FALSE,
                  Boolean.TRUE
               );
               isValid = (String)resultProp.get("ERR_MSG");
            }
         }

         boolean isSyncSuccess = (Boolean)resultProp.get("IS_SYNC_SUCCESS") && adsync.isSyncSuccess();
         if (isValid.equalsIgnoreCase("true") && isSyncSuccess) {
            updateADSyncResults(domainName, objectClass, baseDn, resultProp, isFullSync, dataSyncId, objectID, dcName, adsync.getTableName(), regID, startsTime);
         } else if (isNewTableCreated) {
            CommonUtil.getPersistence(new boolean[0]).dropTable(tableName);
         }

         resultProp.put("IS_FULL_SYNC", isFullSync ? "true" : "false");
         if (resultProp.get("METHOD") == null) {
            resultProp.put("METHOD", method);
         }

         adSyncLogger.info(
            "Sync Completed - MDC objectId :: "
               + objectID
               + " DCName :: "
               + dcName
               + " isSyncSuccess ::"
               + isSyncSuccess
               + " is Valid :: "
               + isValid
               + " Time Taken :: "
               + (System.currentTimeMillis() - startsTime)
         );
         return resultProp;
      } catch (ADSADException var35) {
         var35.printStackTrace();
         adSyncLogger.info("Sync Error - objectId " + objectID + " DC Name :: " + dcName + " isSyncSuccess ::false");
         Properties resultPropx = new Properties();
         resultPropx.put("ERR_MSG", "false");
         resultPropx.put("IS_FULL_SYNC", isFullSync ? "true" : "false");
         if (resultPropx.get("METHOD") == null) {
            resultPropx.put("METHOD", method);
         }

         resultPropx.put("ERROR_SEVERITY", var35.getExceptionSeverity());
         resultPropx.put("ERROR_CODE", var35.getExceptionCode());
         resultPropx.put("ERROR_MESSAGE", var35.getExceptionMsg());
         resultPropx.put("ERROR_KEY", var35.getExceptionKey());

         try {
            if (isNewTableCreated) {
               CommonUtil.getPersistence(new boolean[0]).dropTable(tableName);
            }
         } catch (Exception var33) {
            var33.printStackTrace();
         }

         return resultPropx;
      } catch (Exception var36) {
         var36.printStackTrace();
         Properties resultPropx = new Properties();
         resultPropx.put("ERR_MSG", "false");
         resultPropx.put("ERROR_MESSAGE", "ads.admin.autobackup.error.connectionfailed");
         resultPropx.put("IS_FULL_SYNC", isFullSync ? "true" : "false");
         if (resultPropx.get("METHOD") == null) {
            resultPropx.put("METHOD", method);
         }

         return resultPropx;
      }
   }

   private static Hashtable getADSyncResults(Long adSyncId, String objectClass, String baseDn, String dcName) throws DataAccessException {
      Hashtable hash = new Hashtable();
      boolean isFullSync = false;
      Criteria crit = new Criteria(Column.getColumn("ADSADSyncMultiDCResults", "AD_SYNC_ID"), adSyncId, 0);
      crit = crit.and(new Criteria(Column.getColumn("ADSADSyncMultiDCResults", "OBJECT_TYPE"), objectClass, 0));
      crit = crit.and(new Criteria(Column.getColumn("ADSADSyncMultiDCResults", "BASE_DN"), baseDn, 0));
      crit = crit.and(new Criteria(Column.getColumn("ADSADSyncMultiDCResults", "DC_NAME"), dcName, 0));
      DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncMultiDCResults", crit);
      if (!obj.isEmpty()) {
         Row row = obj.getFirstRow("ADSADSyncMultiDCResults");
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

         if (row.get("TABLE_NAME") != null) {
            hash.put("TABLE_NAME", row.get("TABLE_NAME"));
         }

         if (row.get("SYNC_TIME") != null) {
            hash.put("SYNC_TIME", row.get("SYNC_TIME"));
         }
      } else {
         isFullSync = true;
      }

      hash.put("IS_FULL_SYNC", isFullSync);
      return hash;
   }

   public static void updateADSyncResults(
      String domainName,
      String type,
      String baseDn,
      Properties prop,
      boolean isFullSync,
      int dataSyncId,
      Long objectId,
      String dcName,
      String tableName,
      Long regID,
      Long startsTime
   ) throws Exception {
      synchronized (ADSyncHandler.obj) {
         Long currentTime = System.currentTimeMillis();
         String method = (String)prop.get("METHOD");
         Long usnValue = 0L;
         Long adSyncId = 0L;
         String invocationId = null;
         boolean isUpdate = true;
         if (prop.get("HIGHTEST_USN") != null) {
            usnValue = Long.parseLong((String)prop.get("HIGHTEST_USN"));
         }

         Criteria c = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_NAME"), domainName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSADSynchronization", "OBJECT_ID"), objectId, 0));
         c = c.and(new Criteria(Column.getColumn("ADSADSynchronization", "DATA_SYNC_ID"), dataSyncId, 0));
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSADSynchronization");
         tableList.add("ADSADSyncMultiDCResults");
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

         Criteria crit = new Criteria(Column.getColumn("ADSADSyncMultiDCResults", "OBJECT_TYPE"), type, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSADSyncMultiDCResults", "DC_NAME"), dcName, 0));
         if (baseDn != null) {
            crit = crit.and(new Criteria(Column.getColumn("ADSADSyncMultiDCResults", "BASE_DN"), baseDn, 0));
         }

         Iterator it = dataObj.getRows("ADSADSyncMultiDCResults", crit);
         Row r = null;
         if (!it.hasNext()) {
            r = new Row("ADSADSyncMultiDCResults");
            isUpdate = false;
         } else {
            r = (Row)it.next();
         }

         if (adSyncId == 0L) {
            r.set("AD_SYNC_ID", row.get("AD_SYNC_ID"));
         } else {
            r.set("AD_SYNC_ID", adSyncId);
         }

         r.set("OBJECT_ID", objectId);
         r.set("OBJECT_TYPE", type);
         r.set("LAST_METHOD_USED", method);
         r.set("DC_NAME", dcName);
         r.set("TABLE_NAME", tableName);
         if (method.equalsIgnoreCase("cookie")) {
            r.set("COOKIE_DC_NAME", prop.get("DC_NAME"));
         } else {
            r.set("USN_DC_NAME", prop.get("DC_NAME"));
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
            invocationId = (String)prop.get("INVOCATION_ID");
         }

         if (isFullSync) {
            r.set("FULL_REFRESHED_TIME", currentTime);
         }

         if (isUpdate) {
            dataObj.updateRow(r);
         } else {
            dataObj.addRow(r);
         }

         ADSyncStatusUpdater.getInstance().addDCStatus(regID, type, dcName, usnValue, invocationId, startsTime);
         CommonUtil.getPersistence(new boolean[0]).update(dataObj);
      }
   }

   public static void updateFinalUSNValue(ADSyncStatusObject syncObj) throws DataAccessException {
      synchronized (ADSyncHandler.obj) {
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncMultiDCResults", (Criteria)null);
         ArrayList list = syncObj.dcDBStatusList;
         if (list != null) {
            for (int i = 0; i < list.size(); i++) {
               Properties prop = (Properties)list.get(i);
               Criteria crit = new Criteria(Column.getColumn("ADSADSyncMultiDCResults", "OBJECT_TYPE"), prop.get("OBJECT_TYPE"), 0);
               crit = crit.and(new Criteria(Column.getColumn("ADSADSyncMultiDCResults", "DC_NAME"), prop.get("DC_NAME"), 0));
               Row row = obj.getRow("ADSADSyncMultiDCResults", crit);
               row.set("USN_VALUE", prop.get("USN_VALUE"));
               row.set("INVOCATION_ID", prop.get("INVOCATION_ID"));
               row.set("SYNC_TIME", prop.get("START_TIME"));
               obj.updateRow(row);
            }

            CommonUtil.getPersistence(new boolean[0]).update(obj);
         }
      }
   }

   public static String getDCTableName(String dcName, String objType) throws DataAccessException {
      String tableName = null;
      Criteria crit = new Criteria(Column.getColumn("ADSADSyncMultiDCResults", "DC_NAME"), dcName, 0);
      crit = crit.and(new Criteria(Column.getColumn("ADSADSyncMultiDCResults", "OBJECT_TYPE"), objType, 10));
      DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncMultiDCResults", crit);
      if (!obj.isEmpty()) {
         Row row = obj.getFirstRow("ADSADSyncMultiDCResults");
         if (row.get("TABLE_NAME") != null) {
            tableName = (String)row.get("TABLE_NAME");
         }
      }

      return tableName;
   }

   private static void updateAuditDetails(String dcName, Boolean isSuccessful, Properties resultprop, Long regID) throws DataAccessException {
      DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
      Row r = new Row("ADSADSyncMultiDCResultsAudit");
      r.set("DC_NAME", dcName);
      r.set("REG_ID", regID);
      r.set("SYNC_END_TIME", new Timestamp(System.currentTimeMillis()));
      String errMsg = (String)resultprop.get("ERR_MSG");
      if (errMsg.equals("true")) {
         r.set("IS_SUCCESS", Boolean.TRUE);
         r.set("STATUS_MESSAGE", "SUCCESS");
      } else {
         r.set("IS_SUCCESS", Boolean.FALSE);
         r.set("STATUS_MESSAGE", (String)resultprop.get("ERROR_MESSAGE"));
      }

      dataObj.addRow(r);
      Timestamp limit = new Timestamp(System.currentTimeMillis() - 2592000000L);
      Criteria c = new Criteria(Column.getColumn("ADSADSyncMultiDCResultsAudit", "SYNC_END_TIME"), limit, 6);
      dataObj.deleteRows("ADSADSyncMultiDCResultsAudit", c);
      CommonUtil.getPersistence(new boolean[0]).update(dataObj);
   }

   public static Hashtable getAuditDetails(Long regID) throws DataAccessException {
      Hashtable hash = new Hashtable();
      Criteria crit = new Criteria(Column.getColumn("ADSADSyncMultiDCResultsAudit", "REG_ID"), regID, 0);
      DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncMultiDCResultsAudit", crit);
      Iterator it = dataObj.getRows("ADSADSyncMultiDCResultsAudit");

      while (it.hasNext()) {
         Row row = (Row)it.next();
         Properties prop = new Properties();
         prop.put("REG_ID", (Long)row.get("REG_ID"));
         prop.put("DC_NAME", (String)row.get("DC_NAME"));
         prop.put("IS_SUCCESS", (Boolean)row.get("IS_SUCCESS"));
         prop.put("STATUS_MESSAGE", (String)row.get("STATUS_MESSAGE"));
         hash.put((String)row.get("DC_NAME"), prop);
      }

      return hash;
   }

   public static Long getFileTime(Long systemTime) {
      Calendar calendar = Calendar.getInstance();
      calendar.set(1601, 0, 1, 0, 0, 0);
      calendar.set(14, 0);
      calendar.setTimeZone(TimeZone.getTimeZone("GMT"));
      Long millis = calendar.getTimeInMillis();
      return (systemTime - millis) * 10000L;
   }

   public static void deleteMultiDCSyncDetails(String baseDN, ArrayList dcList) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSADSyncMultiDCResults", "BASE_DN"), baseDN, 0, false);
         c = c.and(new Criteria(Column.getColumn("ADSADSyncMultiDCResults", "DC_NAME"), dcList.toArray(), 9, false));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncMultiDCResults", c);
         if (!dataObject.isEmpty()) {
            Iterator<Row> itr = dataObject.getRows("ADSADSyncMultiDCResults");

            while (itr.hasNext()) {
               Row r = itr.next();
               String multiDCTempTable = (String)r.get("TABLE_NAME");
               CommonUtil.getPersistence(new boolean[0]).dropTable(multiDCTempTable);
            }
         }

         CommonUtil.getPersistence(new boolean[0]).delete(c);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   static {
      try {
         ADSyncHandler.checkCookieSupportable();
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }
}
