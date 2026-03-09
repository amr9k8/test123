package com.manageengine.ads.fw.adsync;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ldap.ad.ADSADException;
import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.naming.InvalidNameException;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;

public class ADSyncUtil implements ADSyncConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static final List CURRENT_DOMAINS_LIST = Collections.synchronizedList(new ArrayList());
   private static final List DOMAINS_LIST_FULL_SYNC = Collections.synchronizedList(new ArrayList());
   private static final List DOMAINS_LIST_DELTA_SYNC = Collections.synchronizedList(new ArrayList());
   private static HashMap<String, String> objectTypeTableMap = new HashMap<>();
   private static HashMap<String, HashMap> tablecolumnMap = new HashMap<>();
   private static HashMap<String, ArrayList<String>> tableUniqueColumns = new HashMap<>();
   private static HashMap<String, Long> domainIdMap = new HashMap<>();
   private static Map<String, String> reportSyncDomainVsNode = null;

   private static void init() {
      try {
         List<String> tables = Arrays.asList("ADSADSyncTables", "ADSADSyncTableColumns");
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(tables, (Criteria)null);
         if (!dO.isEmpty()) {
            Iterator<Row> tableRowIterator = dO.getRows("ADSADSyncTables");

            while (tableRowIterator.hasNext()) {
               Row row = tableRowIterator.next();
               objectTypeTableMap.put((String)row.get("OBJECT_TYPE"), (String)row.get("TABLE_NAME"));
            }

            for (String objectType : objectTypeTableMap.keySet()) {
               Criteria crit = new Criteria(Column.getColumn("ADSADSyncTables", "OBJECT_TYPE"), objectType, 0);
               Iterator<Row> columnRowIterator = dO.getRows("ADSADSyncTableColumns", crit);
               HashMap<String, String> columnMap = new HashMap<>();
               ArrayList<String> uniqueColumns = new ArrayList<>();

               while (columnRowIterator.hasNext()) {
                  Row columnRow = columnRowIterator.next();
                  String columnName = (String)columnRow.get("COLUMN_NAME");
                  columnMap.put(columnName, (String)columnRow.get("LDAP_NAME"));
                  if ((Boolean)columnRow.get("IS_UNIQUE")) {
                     uniqueColumns.add(columnName);
                  }
               }

               tablecolumnMap.put(objectTypeTableMap.get(objectType), columnMap);
               tableUniqueColumns.put(objectTypeTableMap.get(objectType), uniqueColumns);
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:init():" + var11);
      }
   }

   public static String getTableNameForObjectType(String objectType) {
      try {
         objectType = getDefaultObjectType(objectType);
         if (objectTypeTableMap.containsKey(objectType)) {
            return objectTypeTableMap.get(objectType);
         }

         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncTables", (Criteria)null);
         if (!dO.isEmpty()) {
            Iterator<Row> rowIterator = dO.getRows("ADSADSyncTables");

            while (rowIterator.hasNext()) {
               Row row = rowIterator.next();
               objectTypeTableMap.put((String)row.get("OBJECT_TYPE"), (String)row.get("TABLE_NAME"));
            }

            return objectTypeTableMap.get(objectType);
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:getTableNameForObjectType():" + var4);
      }

      return null;
   }

   public static void updateRow(String tableName, Properties ldapData) {
      try {
         HashMap<String, String> columnMap = tablecolumnMap.get(tableName);
         ArrayList<String> uniqueColumns = tableUniqueColumns.get(tableName);
         Criteria criteria = null;
         DataObject dO = null;
         Row row = null;
         Boolean isNewRow = true;
         if (columnMap == null) {
            return;
         }

         for (String column : uniqueColumns) {
            String ldapColumn = columnMap.get(column);
            if (ldapData.containsKey(ldapColumn)) {
               Object ldapValue = getLdapValue(ldapData, ldapColumn);
               Criteria crit = null;
               if (ldapColumn.equals("domainName") && com.manageengine.ads.fw.common.adsync.ADSyncHandler.useDomainIdForMapping()) {
                  Long domainId = getDomainId(String.valueOf(ldapValue));
                  crit = new Criteria(Column.getColumn(tableName, "DOMAIN_ID"), domainId, 0);
               } else {
                  crit = new Criteria(Column.getColumn(tableName, column), ldapValue, 0);
               }

               criteria = criteria == null ? crit : criteria.and(crit);
            }
         }

         if (criteria != null) {
            dO = CommonUtil.getPersistence(new boolean[0]).get(tableName, criteria);
            if (!dO.isEmpty()) {
               row = dO.getFirstRow(tableName);
               isNewRow = false;
            }
         }

         dO = (DataObject)(dO == null ? new WritableDataObject() : dO);
         row = isNewRow ? new Row(tableName) : row;

         for (String columnName : columnMap.keySet()) {
            String ldapColumn = columnMap.get(columnName);
            if (ldapData.containsKey(ldapColumn)) {
               String ldapValue = (String)getLdapValue(ldapData, ldapColumn);
               if (ldapColumn.equals("domainName") && com.manageengine.ads.fw.common.adsync.ADSyncHandler.useDomainIdForMapping()) {
                  Long domainId = getDomainId(String.valueOf(ldapValue));
                  row.set("DOMAIN_ID", domainId);
               } else {
                  row.set(columnName, MetaDataUtil.convert(ldapValue, row.getColumnType(columnName)));
               }
            }
         }

         if (isNewRow) {
            dO.addRow(row);
         } else {
            dO.updateRow(row);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dO);
      } catch (Exception var14) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:updateRow():" + var14);
      }
   }

   private static Object getLdapValue(Properties ldapData, String ldapColumn) {
      try {
         if (ldapData.containsKey(ldapColumn)) {
            List<String> dataList = (List<String>)ldapData.get(ldapColumn);
            if (dataList.isEmpty()) {
               if (ldapColumn.equalsIgnoreCase("isDeleted")) {
                  return ADSyncConstants.NOT_DELETED.toString();
               }

               return "";
            }

            if (ldapColumn.equalsIgnoreCase("objectClass")) {
               return dataList.get(dataList.size() - 1);
            }

            String value = null;

            for (int i = 0; i < dataList.size(); i++) {
               value = value == null ? dataList.get(i) : value + "," + dataList.get(i);
            }

            return value;
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:getLdapValue():" + var5);
      }

      return null;
   }

   public static void clearTableDataForDomain(String tableName, String domainName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(criteria);
      } catch (Exception var3) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:clearTableDataForDomain():" + var3);
      }
   }

   public static void updateIsDeleted(String tableName, String domainName, Integer fromStatus, Integer toStatus, Criteria specificCriteria) {
      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
         criteria = criteria.and(Column.getColumn(tableName, "IS_DELETED"), fromStatus, 0);
         if (specificCriteria != null) {
            criteria = criteria.and(specificCriteria);
         }

         UpdateQuery updateQuery = new UpdateQueryImpl(tableName);
         updateQuery.setUpdateColumn("IS_DELETED", toStatus);
         updateQuery.setCriteria(criteria);
         CommonUtil.getPersistence(new boolean[0]).update(updateQuery);
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in ADSyncUtil.updateIsDeleted():" + var7);
      }
   }

   public static void synchronizeDomains() {
      synchronizeDomains(false);
   }

   public static void synchronizeDomains(Boolean isFullSync) {
      synchronizeDomains(isFullSync, null);
   }

   public static void synchronizeDomains(Boolean isFullSync, String[] objectTypes) {
      try {
         if (isFullSync) {
            logger.log(Level.INFO, "Full Sync, check and wait for delta sync");
            waitForDeltaSyncCompletion();
         }

         for (Properties domainProp : ADSDomainHandler.getList("ADSDomainConfiguration", (Criteria)null)) {
            synchronizeDomain((String)domainProp.get("DOMAIN_NAME"), isFullSync, objectTypes);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:synchronizeDomains:" + var5);
      }
   }

   public static void synchronizeDomain(String domainName) {
      synchronizeDomain(domainName, false);
   }

   public static void synchronizeDomain(String domainName, Boolean isFullSync) {
      synchronizeDomain(domainName, isFullSync, null);
   }

   public static void synchronizeDomain(final String domainName, final Boolean isFullSync, final String[] objectTypes) {
      try {
         final Properties domainProp = ADSDomainHandler.getDomainCredentialValues(domainName);
         Long domainId = (Long)domainProp.get("DOMAIN_ID");
         String photoPath = CommonUtil.getProductParamValue("ADSYNC_PHOTO_PATH");
         if (photoPath != null) {
            domainProp.put("PHOTO_PATH", photoPath);
         }

         if (isSyncConfigured(domainId, objectTypes)) {
            domainProp.put("DOMAIN_ID", domainProp.get("DOMAIN_ID").toString());
            domainProp.put("PERFORM_FULL_SYNC", "true");
         } else {
            domainProp.remove("DOMAIN_ID");
         }

         if (!CURRENT_DOMAINS_LIST.contains(domainName)) {
            CURRENT_DOMAINS_LIST.add(domainName);
            if (isFullSync) {
               DOMAINS_LIST_FULL_SYNC.add(domainName);
            } else {
               DOMAINS_LIST_DELTA_SYNC.add(domainName);
            }

            (new Thread() {
                  @Override
                  public void run() {
                     if (isFullSync) {
                        ADSyncUtil.logger
                           .log(
                              Level.INFO,
                              "Starting Full Sync DomainId = "
                                 + ADSyncUtil.getDomainId(domainName)
                                 + " DomainName = "
                                 + StringUtil.maskExceptFirstAndLast(domainName)
                           );
                        ADSyncHandler.synchronizeData(domainProp, objectTypes, false, true);
                        ADSyncUtil.logger
                           .log(
                              Level.INFO,
                              "Full Sync Completed for DomainId = "
                                 + ADSyncUtil.getDomainId(domainName)
                                 + " DomainName = "
                                 + StringUtil.maskExceptFirstAndLast(domainName)
                           );
                        ADSyncUtil.DOMAINS_LIST_FULL_SYNC.remove(domainName);
                     } else {
                        ADSyncUtil.logger
                           .log(
                              Level.INFO,
                              "Starting Delta Sync DomainId = "
                                 + ADSyncUtil.getDomainId(domainName)
                                 + " DomainName = "
                                 + StringUtil.maskExceptFirstAndLast(domainName)
                           );
                        ADSyncHandler.synchronizeData(domainProp, objectTypes);
                        ADSyncUtil.logger
                           .log(
                              Level.INFO,
                              "Delta Sync Completed for DomainId = "
                                 + ADSyncUtil.getDomainId(domainName)
                                 + " DomainName = "
                                 + StringUtil.maskExceptFirstAndLast(domainName)
                           );
                        ADSyncUtil.DOMAINS_LIST_DELTA_SYNC.remove(domainName);
                     }

                     ADSyncUtil.CURRENT_DOMAINS_LIST.remove(domainName);
                  }
               })
               .start();
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:synchronizeDomain:" + var8);
      }
   }

   public static void waitForFullSyncCompletion() {
      try {
         while (true) {
            if (!DOMAINS_LIST_FULL_SYNC.isEmpty()) {
               logger.log(Level.INFO, "ADSyncUtil :: Waiting for full sync to complete");
               Thread.sleep(4000L);
            } else {
               logger.log(Level.INFO, "ADSyncUtil :: Full Sync Completed");
               break;
            }
         }
      } catch (Exception var1) {
         logger.log(Level.INFO, "ADSyncUtil.waitForProcessCompletion", (Throwable)var1);
      }
   }

   public static void waitForDeltaSyncCompletion() {
      try {
         while (true) {
            if (!DOMAINS_LIST_DELTA_SYNC.isEmpty()) {
               logger.log(Level.INFO, "ADSyncUtil :: Waiting delta for sync to complete");
               Thread.sleep(4000L);
            } else {
               logger.log(Level.INFO, "ADSyncUtil :: Delta Sync Completed");
               break;
            }
         }
      } catch (Exception var1) {
         logger.log(Level.INFO, "ADSyncUtil.waitForProcessCompletion", (Throwable)var1);
      }
   }

   public static ArrayList<String> getAttributeList(String objectType) {
      ArrayList<String> result = new ArrayList<>();

      try {
         String[] tables = new String[]{"ADSADSyncObjects", "ADSADSyncObjAttributes"};
         Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), objectType, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(Arrays.asList(tables), criteria);
         if (dO.containsTable("ADSADSyncObjAttributes")) {
            Iterator<Row> rows = dO.getRows("ADSADSyncObjAttributes");

            while (rows.hasNext()) {
               Row row = rows.next();
               result.add((String)row.get("ATTRIB_LDAP_NAME"));
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:getAttributeList:", (Throwable)var7);
      }

      return result;
   }

   public static Properties synchronizeDomain(String domainName, String objectType, String searchString, boolean excludeSubTreeSearch) {
      return synchronizeDomain(domainName, objectType, searchString, null, null, excludeSubTreeSearch);
   }

   public static Properties synchronizeDomain(String domainName, String objectType, String searchString, String baseDN, boolean excludeSubTreeSearch) {
      return synchronizeDomain(domainName, objectType, searchString, baseDN, null, excludeSubTreeSearch);
   }

   public static Properties synchronizeDomain(
      String domainName, String objectType, String searchString, ArrayList<String> attributeList, boolean excludeSubTreeSearch
   ) {
      return synchronizeDomain(domainName, objectType, searchString, null, attributeList, excludeSubTreeSearch);
   }

   public static Properties synchronizeDomain(
      String domainName, String objectType, String searchString, String baseDN, ArrayList<String> attributeList, boolean excludeSubTreeSearch
   ) {
      Properties resultProp = new Properties();

      try {
         Properties domainProp = ADSDomainHandler.getDomainCredentialValues(domainName);
         baseDN = baseDN == null ? (String)domainProp.get("DEFAULT_NAMING_CONTEXT") : baseDN;
         attributeList = attributeList == null ? getAttributeList(objectType) : attributeList;
         ArrayList objectTypes = new ArrayList();
         objectTypes.add(objectType);
         ADSyncInterface adsyncImpl = getADSyncImplObject();
         adsyncImpl.initialize(domainName, objectTypes, false);
         ADSyncListener listener = new ADSyncListener();
         resultProp = listener.updateObjects(
            domainProp, objectType, null, null, searchString, attributeList, 0L, null, null, true, adsyncImpl, baseDN, 0L, excludeSubTreeSearch
         );
      } catch (ADSADException var11) {
         resultProp.put("ERR_MSG", "false");
         resultProp.put("IS_FULL_SYNC", "true");
         resultProp.put("ERROR_SEVERITY", var11.getExceptionSeverity());
         resultProp.put("ERROR_CODE", var11.getExceptionCode());
         resultProp.put("ERROR_MESSAGE", var11.getExceptionMsg());
         resultProp.put("ERROR_KEY", var11.getExceptionKey());
      } catch (Exception var12) {
         var12.printStackTrace();
         resultProp.put("ERR_MSG", "false");
         resultProp.put("IS_FULL_SYNC", "true");
         logger.log(Level.INFO, "Exception in ADSyncUtil:synchronizeDomain:" + var12);
      }

      return resultProp;
   }

   public static void updateADSyncObjects(Properties adsyncObject, List<String> attributes) {
      try {
         Long objectId = adsyncObject.containsKey("OBJECT_ID") ? (Long)adsyncObject.get("OBJECT_ID") : null;
         Long domainId = adsyncObject.containsKey("DOMAIN_ID") ? (Long)adsyncObject.get("DOMAIN_ID") : null;
         String objectType = adsyncObject.containsKey("OBJECT_TYPE") ? (String)adsyncObject.get("OBJECT_TYPE") : null;
         String baseDN = adsyncObject.containsKey("BASE_DN") ? (String)adsyncObject.get("BASE_DN") : null;
         Criteria criteria = null;
         if (objectId != null) {
            criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "OBJECT_ID"), objectId, 0);
         } else {
            criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "DOMAIN_ID"), domainId, 0);
            criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), objectType, 0);
            criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "BASE_DN"), baseDN, 0);
         }

         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncObjects", criteria);
         Row row = dO.isEmpty() ? new Row("ADSADSyncObjects") : dO.getFirstRow("ADSADSyncObjects");

         for (String columnName : row.getColumns()) {
            if (adsyncObject.containsKey(columnName)) {
               row.set(columnName, adsyncObject.get(columnName));
            }
         }

         if (dO.isEmpty()) {
            dO.addRow(row);
            CommonUtil.getPersistence(new boolean[0]).add(dO);
         } else {
            dO.updateRow(row);
            CommonUtil.getPersistence(new boolean[0]).update(dO);
         }

         objectId = (Long)row.get("OBJECT_ID");
         if (attributes != null) {
            updateObjectAttributes(objectId, attributes);
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:updateADSyncSettings:" + var12);
      }
   }

   public static boolean isSyncConfigured(Long domainId, String[] objectTypes) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "DOMAIN_ID"), domainId, 0);
         criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "IS_ENABLED"), true, 0);
         if (objectTypes != null) {
            criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), objectTypes, 8);
         }

         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncObjects", criteria);
         return !dO.isEmpty();
      } catch (Exception var4) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:isSyncConfigured:" + var4);
         return false;
      }
   }

   public static Properties getObjectSettings(Long domainId, String objectType, String baseDN) {
      Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "BASE_DN"), baseDN, 0);
      criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), objectType, 0);
      criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "DOMAIN_ID"), domainId, 0);
      return getObjectSettings(criteria);
   }

   public static Properties getDefaultObjectSettings(String objectType) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "BASE_DN"), null, 0);
         criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), objectType, 0);
         return getObjectSettings(criteria);
      } catch (Exception var2) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:getDefaultAtributes:" + var2);
         return null;
      }
   }

   private static Properties getObjectSettings(Criteria criteria) {
      Properties result = new Properties();

      try {
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncObjects", criteria);
         if (dO.containsTable("ADSADSyncObjects")) {
            Row row = dO.getFirstRow("ADSADSyncObjects");

            for (String columnName : row.getColumns()) {
               Object value = row.get(columnName);
               if (value != null) {
                  result.put(columnName, value);
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:getObjectSettings:" + var8);
      }

      return result;
   }

   public static List<String> getDefaultAttributes(String objectType) {
      List<String> result = new ArrayList<>();

      try {
         String[] tables = new String[]{"ADSADSyncObjects", "ADSADSyncObjAttributes"};
         Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "BASE_DN"), null, 0);
         criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), objectType, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(Arrays.asList(tables), criteria);
         if (dO.containsTable("ADSADSyncObjAttributes")) {
            Iterator<Row> rows = dO.getRows("ADSADSyncObjAttributes");

            while (rows.hasNext()) {
               Row row = rows.next();
               result.add((String)row.get("ATTRIB_LDAP_NAME"));
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:getDefaultAtributes:" + var7);
      }

      return result;
   }

   public static void updateObjectAttributes(String objectType, List<String> attributes) {
      updateObjectAttributes(null, objectType, null, attributes);
   }

   public static void updateObjectAttributes(String domainId, String objectType, String baseDN, List<String> attributes) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), objectType, 0);
         if (domainId != null) {
            criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "DOMAIN_ID"), domainId, 0);
         }

         if (baseDN != null) {
            criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "BASE_DN"), baseDN, 0);
         }

         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncObjects", criteria);
         Iterator<Row> rows = dO.getRows("ADSADSyncObjects");

         while (rows.hasNext()) {
            Row row = rows.next();
            updateObjectAttributes((Long)row.get("OBJECT_ID"), attributes);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:updateObjectAttributes:" + var8);
      }
   }

   public static void updateObjectAttributes(Long objectId, List<String> attributes) {
      try {
         Criteria objectIdCriteria = new Criteria(Column.getColumn("ADSADSyncObjAttributes", "OBJECT_ID"), objectId, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(objectIdCriteria);
         if (!attributes.isEmpty()) {
            DataObject dO = new WritableDataObject();

            for (String attribName : attributes) {
               Row row = new Row("ADSADSyncObjAttributes");
               row.set("OBJECT_ID", objectId);
               row.set("ATTRIB_LDAP_NAME", attribName);
               dO.addRow(row);
            }

            CommonUtil.getPersistence(new boolean[0]).add(dO);
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:updateObjectAttributes:" + var7);
      }
   }

   public static void updateObjectAttributes(List<Long> objectId, List<String> attributes) {
      try {
         Criteria objectIdCriteria = new Criteria(Column.getColumn("ADSADSyncObjAttributes", "OBJECT_ID"), objectId.toArray(), 8);
         CommonUtil.getPersistence(new boolean[0]).delete(objectIdCriteria);
         DataObject dO = new WritableDataObject();

         for (int i = 0; i < objectId.size(); i++) {
            if (!attributes.isEmpty()) {
               for (String attribName : attributes) {
                  Row row = new Row("ADSADSyncObjAttributes");
                  row.set("OBJECT_ID", objectId.get(i));
                  row.set("ATTRIB_LDAP_NAME", attribName);
                  dO.addRow(row);
               }
            }
         }

         CommonUtil.getPersistence(new boolean[0]).add(dO);
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:updateObjectAttributes:" + var8);
      }
   }

   public static void updateSearchString(Long objectId, String searchString) {
      updateSearchString("OBJECT_ID", objectId, searchString);
   }

   public static void updateSearchString(String objectType, String searchString) {
      updateSearchString("OBJECT_TYPE", objectType, searchString);
   }

   public static void updateSearchString(String criteriaColumn, Object criteriaValue, String searchString) {
      try {
         Criteria objectIdCriteria = new Criteria(Column.getColumn("ADSADSyncObjects", criteriaColumn), criteriaValue, 0);
         UpdateQuery updateQuery = new UpdateQueryImpl("ADSADSyncObjects");
         updateQuery.setUpdateColumn("SEARCH_STRING", searchString);
         updateQuery.setCriteria(objectIdCriteria);
         CommonUtil.getPersistence(new boolean[0]).update(updateQuery);
         enableFullSync();
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:updateObjectAttributes:" + var5);
      }
   }

   public static void enableFullSync() {
      try {
         CommonUtil.getPersistence(new boolean[0]).delete(new DeleteQueryImpl("ADSADSynchronization"));
      } catch (Exception var1) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:resetSync:" + var1);
      }
   }

   public static void enableDisableSync(Long domainId, String objectType, List<String> baseDNList) {
      enableDisableSync(domainId, objectType, baseDNList, null, null, null);
   }

   public static void enableDisableSync(Long domainId, String objectType, List<String> baseDNList, String searchString) {
      enableDisableSync(domainId, objectType, baseDNList, searchString, null, null);
   }

   public static void enableDisableSync(
      Long domainId, String objectType, List<String> baseDNList, String searchString, List<String> attributes, Boolean excludeSubTreeSearch
   ) {
      disableSync(domainId, objectType, null);

      for (String baseDN : baseDNList) {
         enableSync(domainId, objectType, baseDN, searchString, attributes, excludeSubTreeSearch);
      }
   }

   public static void enableSync(Long domainId, String objectType, String baseDN) {
      enableSync(domainId, objectType, baseDN, null, null, null);
   }

   public static void enableSync(Long domainId, String objectType, String baseDN, String searchString) {
      enableSync(domainId, objectType, baseDN, searchString, null, null);
   }

   public static void enableSync(Long domainId, String objectType, String baseDN, String searchString, List<String> attributes, Boolean excludeSubTreeSearch) {
      try {
         Properties objectSettings = getObjectSettings(domainId, objectType, baseDN);
         if (objectSettings == null || objectSettings.isEmpty()) {
            objectSettings = getDefaultObjectSettings(objectType);
            objectSettings.remove("OBJECT_ID");
            objectSettings.put("OBJECT_TYPE", objectType);
         }

         objectSettings.put("DOMAIN_ID", domainId);
         objectSettings.put("BASE_DN", baseDN);
         objectSettings.put("IS_ENABLED", true);
         objectSettings.put("IS_FULL_REFRESEH_ENABLED", true);
         if (searchString != null) {
            objectSettings.put("SEARCH_STRING", searchString);
         }

         if (attributes == null || attributes.isEmpty()) {
            attributes = getDefaultAttributes(objectType);
         }

         if (excludeSubTreeSearch != null) {
            objectSettings.put("EXCLUDE_SUBTREE_SEARCH", excludeSubTreeSearch);
         }

         updateADSyncObjects(objectSettings, attributes);
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:enableSync:" + var7);
      }
   }

   public static void disableSync(Long domainId, String objectType, String baseDN) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), objectType, 0);
         criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "DOMAIN_ID"), domainId, 0);
         if (baseDN != null) {
            criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "BASE_DN"), baseDN, 0);
         }

         UpdateQuery updateQuery = new UpdateQueryImpl("ADSADSyncObjects");
         updateQuery.setUpdateColumn("IS_ENABLED", false);
         updateQuery.setUpdateColumn("IS_FULL_REFRESEH_ENABLED", false);
         updateQuery.setCriteria(criteria);
         CommonUtil.getPersistence(new boolean[0]).update(updateQuery);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:disableSync:" + var5);
      }
   }

   public static List<String> getUnknownObjectsBaseDN(String tableName, String dnColumnName, String baseDN) {
      ArrayList<String> result = new ArrayList<>();

      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, dnColumnName), baseDN, 12);
         criteria = criteria.and(Column.getColumn(tableName, "IS_DELETED"), ADSyncConstants.UNKNOWN, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get(tableName, criteria);
         if (!dO.isEmpty()) {
            Iterator<Row> rows = dO.getRows(tableName);

            while (rows.hasNext()) {
               Row row = rows.next();
               String dN = (String)row.get(dnColumnName);
               String ou = dN.substring(dN.indexOf(",") + 1);
               if (!result.contains(ou)) {
                  result.add(ou);
               }
            }
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:getUnknownObjectsBaseDN:" + var10);
      }

      return result;
   }

   public static List<String> getDeletedObjectsGUIDs(String domainName, List<String> baseDNList) {
      ArrayList<String> result = new ArrayList<>();

      try {
         String searchColumn = "lastKnownParent";
         String searchString = "";
         ArrayList<String> attributesList = new ArrayList<>();
         attributesList.add("objectGUID");
         if (baseDNList.size() <= 1) {
            searchString = searchColumn + "=" + baseDNList.get(0);
         } else {
            searchString = "(|";

            for (String baseDN : baseDNList) {
               searchString = searchString + "(" + searchColumn + "=" + baseDN + ")";
            }

            searchString = searchString + ")";
         }

         Properties domainProp = ADSDomainHandler.getDomainCredentialValues(domainName);

         for (Properties deletedObject : ADSNativeHandler.GetDeletedObjectsWithOutListener(domainProp, attributesList, searchString)) {
            List<String> objectGUID = (List<String>)deletedObject.get("objectGUID");
            result.add(objectGUID.get(0));
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:getDeletedObjectsGUIDs:" + var11);
      }

      return result;
   }

   public static Boolean isUserDeleted(String domainName, String samAccountName) {
      try {
         String searchColumn = "sAMAccountName";
         String searchString = "";
         ArrayList<String> attributesList = new ArrayList<>();
         attributesList.add("objectGUID");
         searchString = searchColumn + "=" + samAccountName;
         Properties domainProp = ADSDomainHandler.getDomainCredentialValues(domainName);
         ArrayList<Properties> deletedObjects = ADSNativeHandler.GetDeletedObjectsWithOutListener(domainProp, attributesList, searchString);
         return deletedObjects != null && !deletedObjects.isEmpty() ? true : false;
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:isDeletedObjectsGUIDs:" + var7);
         return false;
      }
   }

   public static Properties getObjectWithDN(String domainName, String objectDN, ArrayList attributesList) {
      try {
         String searchColumn = "distinguishedName";
         String searchString = searchColumn + "=" + objectDN;
         return getObjectUsingSearchString(domainName, searchString, attributesList);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:getObjectWithDN:" + var5);
         return null;
      }
   }

   public static Properties getObjectUsingSearchString(String domainName, String searchString, ArrayList attributesList) {
      try {
         Properties domainProp = ADSDomainHandler.getDomainCredentialValues(domainName);
         ArrayList<Properties> usersList = ADSNativeHandler.getObjectsWithOutListener(
            domainProp, (String)domainProp.get("DEFAULT_NAMING_CONTEXT"), attributesList, searchString
         );
         return usersList != null && !usersList.isEmpty() ? usersList.get(0) : null;
      } catch (Exception var5) {
         Properties error = new Properties();
         error.put("ERROR_MESSAGE", var5.getMessage());
         logger.log(Level.INFO, "Exception in ADSyncUtil:getObjectWithDN:" + var5);
         return error;
      }
   }

   private static ADSyncInterface getADSyncImplObject() {
      try {
         String implClass = JSONUtil.getTableFirstRowASJSON("ADSADSyncSettings", (Criteria)null).getString("LISTENER_IMPL_CLASS_NAME");
         return (ADSyncInterface)Class.forName(implClass).newInstance();
      } catch (Exception var1) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:getADSyncImplObject:" + var1);
         return null;
      }
   }

   public static void enableSyncBasedOnSearchString(Long domainId, HashMap<String, HashMap<String, Object>> objectTypeVsProps) {
      disableSyncBasedOnSearchString(domainId, objectTypeVsProps);

      for (String objectType : objectTypeVsProps.keySet()) {
         HashMap<String, Object> props = objectTypeVsProps.get(objectType);
         String searchStr = (String)props.get("SEARCH_STRING");
         List<String> attributes = (List<String>)props.get("ATTRIBUTES");
         Boolean excludeSubTreeSearch = (Boolean)props.get("EXCLUDE_SUBTREE_SEARCH");
         enableSync(domainId, objectType, searchStr, attributes, excludeSubTreeSearch);
      }
   }

   public static void disableSyncBasedOnSearchString(Long domainId, HashMap<String, HashMap<String, Object>> objectTypeVsProps) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), objectTypeVsProps.keySet().toArray(), 8);
         criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "DOMAIN_ID"), domainId, 0);
         criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "BASE_DN"), null, 0);
         criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "SEARCH_STRING"), null, 1);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncObjects", criteria);
         Iterator<Row> rowIterator = dataObject.getRows("ADSADSyncObjects");

         while (rowIterator.hasNext()) {
            Row row = rowIterator.next();
            row.set("IS_ENABLED", false);
            row.set("IS_FULL_REFRESEH_ENABLED", false);
            dataObject.updateRow(row);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dataObject);
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }
   }

   public static void enableSync(Long domainId, String objectType, String searchString, List<String> attributes, Boolean excludeSubTreeSearch) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), objectType, 0);
         criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "DOMAIN_ID"), domainId, 0);
         criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "SEARCH_STRING"), searchString, 0);
         criteria = criteria.and(Column.getColumn("ADSADSyncObjects", "BASE_DN"), null, 0);
         Properties objectSettings = getObjectSettings(criteria);
         String defaultObjType = getDefaultObjectType(objectType);
         if (objectSettings.isEmpty()) {
            objectSettings = getDefaultObjectSettings(defaultObjType);
            objectSettings.remove("OBJECT_ID");
            objectSettings.put("OBJECT_TYPE", objectType);
         }

         objectSettings.put("DOMAIN_ID", domainId);
         objectSettings.put("IS_ENABLED", true);
         objectSettings.put("IS_FULL_REFRESEH_ENABLED", true);
         if (searchString != null) {
            objectSettings.put("SEARCH_STRING", searchString);
         }

         if (attributes == null || attributes.isEmpty()) {
            attributes = getDefaultAttributes(defaultObjType);
         }

         if (excludeSubTreeSearch != null) {
            objectSettings.put("EXCLUDE_SUBTREE_SEARCH", excludeSubTreeSearch);
         }

         updateADSyncObjects(objectSettings, attributes);
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }
   }

   private static String getDefaultObjectType(String objectType) {
      String obj = objectType;
      if (objectType != null && objectType.contains("_")) {
         obj = objectType.split("_")[0];
      }

      return obj;
   }

   public static List<String> getDeletedObjectsGUIDsWithSearchString(String domainName, List<String> searchStrings) {
      ArrayList<String> result = new ArrayList<>();

      try {
         ArrayList<String> attributesList = new ArrayList<>();
         attributesList.add("objectGUID");
         Properties domainProp = ADSDomainHandler.getDomainCredentialValues(domainName);

         for (String searchStr : searchStrings) {
            for (Properties deletedObject : ADSNativeHandler.GetDeletedObjectsWithOutListener(domainProp, attributesList, searchStr)) {
               List<String> objectGUID = (List<String>)deletedObject.get("objectGUID");
               result.add(objectGUID.get(0));
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:getDeletedObjectsGUIDs:" + var11);
      }

      return result;
   }

   public static void updateDomainNameInADSyncTables(String domainId, String oldName, String newDomainName) {
      try {
         Criteria criteria = DBUtil.orCriteria(
            new Criteria[]{
               new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_NAME"), oldName, 0),
               new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_ID"), domainId, 0)
            }
         );
         UpdateQuery updateQuery = new UpdateQueryImpl("ADSADSynchronization");
         updateQuery.setCriteria(criteria);
         updateQuery.setUpdateColumn("DOMAIN_NAME", newDomainName);
         CommonUtil.getPersistence(new boolean[0]).update(updateQuery);
         criteria = DBUtil.orCriteria(
            new Criteria[]{
               new Criteria(Column.getColumn("ADSADSyncAudit", "DOMAIN_NAME"), oldName, 0),
               new Criteria(Column.getColumn("ADSADSyncAudit", "DOMAIN_ID"), domainId, 0)
            }
         );
         updateQuery = new UpdateQueryImpl("ADSADSyncAudit");
         updateQuery.setCriteria(criteria);
         updateQuery.setUpdateColumn("DOMAIN_NAME", newDomainName);
         CommonUtil.getPersistence(new boolean[0]).update(updateQuery);
      } catch (Exception var5) {
         logger.log(Level.INFO, "Exception in ADSyncUtil:updateDomainNameInADSyncTables", (Throwable)var5);
      }
   }

   public static long getDomainId(String domainName) {
      if (domainIdMap.containsKey(domainName)) {
         return domainIdMap.get(domainName);
      } else {
         Long domainId = ADSDomainHandler.getDomainDetails(String.valueOf(domainName)).getLong("DOMAIN_ID");
         domainIdMap.put(domainName, domainId);
         return domainId;
      }
   }

   public static void clearDomainIdCache() {
      domainIdMap.clear();
   }

   public static void updateBaseDN(String domainId, String oldNamingContext, String newNamingContext) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "DOMAIN_ID"), domainId, 0);
      DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncObjects", criteria);
      Iterator<Row> rowIterator = dataObject.getRows("ADSADSyncObjects");

      while (rowIterator.hasNext()) {
         Row row = rowIterator.next();
         String baseDN = (String)row.get("BASE_DN");
         if (baseDN != null) {
            baseDN = baseDN.replace(oldNamingContext, newNamingContext);
         }

         row.set("BASE_DN", baseDN);
         dataObject.updateRow(row);
      }

      CommonUtil.getPersistence(new boolean[0]).update(dataObject);
      List<String> tables = new ArrayList<>();
      tables.add("ADSADSynchronization");
      tables.add("ADSADSyncResults");
      Criteria syncTableCriteria = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_ID"), domainId, 0);
      DataObject syncDO = CommonUtil.getPersistence(new boolean[0]).get(tables, syncTableCriteria);
      syncDO.deleteRows("ADSADSyncResults", (Criteria)null);
      CommonUtil.getPersistence(new boolean[0]).update(syncDO);
   }

   public static void deleteADSyncResult(Long domainId, String objectType, String baseDN) throws DataAccessException {
      Criteria domainIdCriteria = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_ID"), domainId, 0);
      List<String> tableList = new ArrayList<>();
      tableList.add("ADSADSynchronization");
      tableList.add("ADSADSyncResults");
      boolean[] isLeftJoins = new boolean[tableList.size()];
      Arrays.fill(isLeftJoins, true);
      DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get(QueryConstructor.get(tableList, isLeftJoins, domainIdCriteria));
      if (!dataObj.isEmpty() && dataObj.containsTable("ADSADSyncResults")) {
         Criteria resultsDeleteCriteria = new Criteria(Column.getColumn("ADSADSyncResults", "OBJECT_TYPE"), objectType, 0);
         resultsDeleteCriteria = resultsDeleteCriteria.and(new Criteria(Column.getColumn("ADSADSyncResults", "BASE_DN"), baseDN, 0));
         dataObj.deleteRows("ADSADSyncResults", resultsDeleteCriteria);
         CommonUtil.getPersistence(new boolean[0]).update(dataObj);
      }
   }

   public static String getDomainDN(String distinguishedName) {
      String domainDN = "";

      try {
         LdapName dn = new LdapName(distinguishedName);

         for (Rdn rdn : dn.getRdns()) {
            if (rdn.getType().equalsIgnoreCase("DC")) {
               if (domainDN.equalsIgnoreCase("")) {
                  domainDN = rdn.toString();
               } else {
                  domainDN = rdn.toString() + "," + domainDN;
               }
            }
         }
      } catch (InvalidNameException var5) {
         logger.log(Level.INFO, "Invalid LDAP name : " + distinguishedName);
      } catch (Exception var6) {
         logger.log(Level.INFO, var6.getMessage());
      }

      return domainDN;
   }

   public static HashMap getSynchronizationDetails() {
      HashMap syncDetails = new HashMap();

      try {
         String tableName = "ADSADSynchronization";
         SelectQuery sq = new SelectQueryImpl(new Table(tableName));
         sq.addSelectColumn(Column.getColumn(tableName, "*"));
         SortColumn sortColumn = new SortColumn(tableName, "FULL_REFRESHED_TIME", false);
         sq.addSortColumn(sortColumn);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get(sq);
         if (dataObj != null && !dataObj.isEmpty()) {
            Iterator itr = dataObj.getRows(tableName);

            while (itr.hasNext()) {
               Row r = (Row)itr.next();
               ArrayList list = new ArrayList();
               String domainName = (String)r.get("DOMAIN_NAME");
               if (syncDetails.get(domainName) != null) {
                  list = (ArrayList)syncDetails.get(domainName);
               } else {
                  syncDetails.put(domainName, list);
               }

               HashMap h = new HashMap();
               h.put("OBJECT_ID", (Long)r.get("OBJECT_ID"));
               h.put("FULL_REFRESHED_TIME", (Long)r.get("FULL_REFRESHED_TIME"));
               h.put("DATA_SYNC_ID", (Integer)r.get("DATA_SYNC_ID"));
               list.add(h);
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return syncDetails;
   }

   public static HashMap getSyncSettings(ArrayList<Integer> dataSyncId) {
      HashMap h = new HashMap();

      try {
         String tableName = "ADSADSyncSettings";
         String columnName = "DATA_SYNC_ID";
         Criteria dataSyncIdCriteria = new Criteria(Column.getColumn(tableName, columnName), dataSyncId.toArray(), 8);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get(tableName, dataSyncIdCriteria);
         Iterator itr = obj.getRows(tableName);

         while (itr.hasNext()) {
            Row r = (Row)itr.next();
            Integer datasyncId = (Integer)r.get(columnName);
            Long fullSyncInterval = (Long)r.get("FULL_REFRESH_INTERVAL");
            if (fullSyncInterval == 0L) {
               fullSyncInterval = 30L;
            }

            fullSyncInterval = ADSyncHandler.getTimeIntervalInMillis(fullSyncInterval, (String)r.get("FULL_REFRESH_UNIT_OF_TIME"));
            h.put(datasyncId, fullSyncInterval);
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return h;
   }

   public static HashMap getSyncObjectDetails() {
      HashMap syncObjectDetails = new HashMap();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSADSyncObjects"));
         query.addSelectColumn(Column.getColumn("ADSADSyncObjects", "*"));
         SortColumn sortColumn = new SortColumn("ADSADSyncObjects", "PRIORITY_ID", true);
         query.addSortColumn(sortColumn);
         DataObject obj = CommonUtil.getCachedPersistence().get(query);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("ADSADSyncObjects");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long objectId = (Long)r.get("OBJECT_ID");
               Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjAttributes", "OBJECT_ID"), objectId, 0);
               obj = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncObjAttributes", criteria);
               ArrayList objectAttrib = new ArrayList();
               ArrayList reportTypes = new ArrayList();
               if (!obj.isEmpty()) {
                  Iterator it1 = obj.getRows("ADSADSyncObjAttributes");

                  while (it1.hasNext()) {
                     Row r1 = (Row)it1.next();
                     objectAttrib.add((String)r1.get("ATTRIB_LDAP_NAME"));
                  }
               }

               criteria = new Criteria(Column.getColumn("ADSADSyncObjVsReportTypes", "OBJECT_ID"), objectId, 0);
               obj = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncObjVsReportTypes", criteria);
               if (!obj.isEmpty()) {
                  Iterator it1 = obj.getRows("ADSADSyncObjVsReportTypes");

                  while (it1.hasNext()) {
                     Row r1 = (Row)it1.next();
                     reportTypes.add((String)r1.get("REPORT_TYPE"));
                  }
               }

               HashMap m = new HashMap();
               m.put("ATTRIB_LIST", objectAttrib);
               m.put("REPORT_TYPE", reportTypes);
               syncObjectDetails.put(objectId, m);
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return syncObjectDetails;
   }

   public static Boolean isReportSyncNode(String baseDN) {
      Boolean isSyncNode = Boolean.FALSE;
      String synNodeName = getReportSyncNodeName(baseDN);
      if (synNodeName.equals(ClusterUtil.getCurrNodeName())) {
         isSyncNode = Boolean.TRUE;
      }

      return isSyncNode;
   }

   public static String getReportSyncNodeName(String baseDN) {
      if (reportSyncDomainVsNode == null) {
         reportSyncDomainVsNode = new HashMap<>();
      }

      if (!reportSyncDomainVsNode.containsKey(baseDN)) {
         String primaryNode = ClusterUtil.getPrimaryNodeName();

         try {
            SelectQuery query = new SelectQueryImpl(Table.getTable("ADSDomainConfiguration"));
            query.addJoin(new Join("ADSDomainConfiguration", "ADSReportSyncDomainVsNode", new String[]{"DOMAIN_ID"}, new String[]{"DOMAIN_ID"}, 1));
            query.addJoin(new Join("ADSReportSyncDomainVsNode", "ADSClusterNodeDetails", new String[]{"NODE_ID"}, new String[]{"NODE_ID"}, 2));
            query.addSelectColumn(Column.getColumn(null, "*"));
            DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get(query);
            if (!dataObj.isEmpty()) {
               Iterator<?> rows = dataObj.getRows("ADSDomainConfiguration");

               while (rows.hasNext()) {
                  Row row = (Row)rows.next();
                  String domainDN = (String)row.get("DEFAULT_NAMING_CONTEXT");
                  String syncNode = primaryNode;
                  Row nodeRow = dataObj.getRow("ADSClusterNodeDetails", row);
                  if (nodeRow != null) {
                     syncNode = (String)row.get("NODE_NAME");
                  }

                  reportSyncDomainVsNode.put(domainDN, syncNode);
               }
            }
         } catch (DataAccessException var9) {
            var9.printStackTrace();
         }

         if (!reportSyncDomainVsNode.containsKey(baseDN)) {
            reportSyncDomainVsNode.put(baseDN, primaryNode);
         }
      }

      return reportSyncDomainVsNode.get(baseDN);
   }

   public static void deleteSyncDetails(String baseDN, ArrayList dcList) {
      try {
         Criteria baseDNCriteria = new Criteria(Column.getColumn("ADSADSyncResults", "BASE_DN"), baseDN, 0, false);
         Criteria cookieCriteria = new Criteria(Column.getColumn("ADSADSyncResults", "COOKIE_DC_NAME"), dcList.toArray(), 9, false);
         Criteria dcNameCriteria = cookieCriteria.or(new Criteria(Column.getColumn("ADSADSyncResults", "USN_DC_NAME"), dcList.toArray(), 9, false));
         Criteria c = baseDNCriteria.and(dcNameCriteria);
         CommonUtil.getPersistence(new boolean[0]).delete(c);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   static {
      init();
   }
}
