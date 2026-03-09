package com.manageengine.ads.fw.adsync;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.adsync.syncstatusupdater.ADSyncStatusObject;
import com.manageengine.ads.fw.adsync.syncstatusupdater.ADSyncStatusUpdater;
import com.manageengine.ads.fw.onpremise.loadbalancing.clustering.ClusterManager;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSyncLoadBalancer {
   private static Logger logger = Logger.getLogger(ADSyncLoadBalancer.class.getName());
   protected static Logger adSyncLogger = Logger.getLogger("ADSyncLogger");
   private static ADSyncLoadBalancer instance = null;

   public static ADSyncLoadBalancer getInstance() {
      if (instance == null) {
         synchronized (ADSyncLoadBalancer.class) {
            if (instance == null) {
               instance = new ADSyncLoadBalancer();
            }
         }
      }

      return instance;
   }

   private ADSyncLoadBalancer() {
   }

   public ADSyncStatusObject synchronizeData(
      ArrayList<String> viewAttrList,
      ArrayList<String> totalAttrList,
      ArrayList<Properties> domainListProp,
      ArrayList<String> reportTypes,
      Long loginId,
      Boolean isMultiDC,
      Hashtable otherPropertiesHash,
      Integer dataSyncId,
      Long regID
   ) throws Exception {
      return this.synchronizeData(
         viewAttrList, totalAttrList, domainListProp, reportTypes, loginId, isMultiDC, otherPropertiesHash, dataSyncId, regID, Boolean.FALSE
      );
   }

   public ADSyncStatusObject synchronizeData(
      ArrayList<String> viewAttrList,
      ArrayList<String> totalAttrList,
      ArrayList<Properties> domainListProp,
      ArrayList<String> reportTypes,
      Long loginId,
      Boolean isMultiDC,
      Hashtable otherPropertiesHash,
      Integer dataSyncId,
      Long regID,
      Boolean isFullSync
   ) throws Exception {
      return this.synchronizeData(
         viewAttrList, totalAttrList, domainListProp, reportTypes, loginId, isMultiDC, otherPropertiesHash, dataSyncId, regID, isFullSync, false
      );
   }

   public ADSyncStatusObject synchronizeData(
      ArrayList<String> viewAttrList,
      ArrayList<String> totalAttrList,
      ArrayList<Properties> domainListProp,
      ArrayList<String> reportTypes,
      Long loginId,
      Boolean isMultiDC,
      Hashtable otherPropertiesHash,
      Integer dataSyncId,
      Long regID,
      Boolean isFullSync,
      boolean domainBasedObjectSync
   ) throws Exception {
      HashMap<String, HashMap<Long, Long>> viewSyncIDList = this.getViewColumnSyncList(
         reportTypes, viewAttrList, isMultiDC, domainListProp, domainBasedObjectSync
      );
      HashMap<Long, Long> totalSyncIDList = this.getTotalColumnSyncList(reportTypes, totalAttrList, isMultiDC, domainListProp, domainBasedObjectSync);
      this.removeOverLappingIds(viewSyncIDList.get("NON_RANGED"), viewSyncIDList.get("RANGED"), totalSyncIDList);
      this.removeOverLappingIds(viewSyncIDList.get("ASYNC"), viewSyncIDList.get("RANGED"), totalSyncIDList);
      adSyncLogger.info("RegId :: " + regID + "MultiDC Sync :: " + isMultiDC);
      adSyncLogger.info("View AttrList :: " + viewAttrList + " viewSyncIDList: " + viewSyncIDList.toString());
      adSyncLogger.info("Total AttrList :: " + totalAttrList + "TotalSyncIDList: " + totalSyncIDList.toString());
      if (isFullSync) {
         this.deletePreviousSyncDetails(viewSyncIDList, totalSyncIDList, domainListProp);
      }

      ArrayList<Long> rangedAttrList = this.getRangedAttrObjectIds(reportTypes);
      ADSyncStatusObject statusObj = ADSyncStatusUpdater.getInstance()
         .addToRegister(
            regID,
            domainListProp,
            viewSyncIDList.get("NON_RANGED"),
            viewSyncIDList.get("ASYNC"),
            viewSyncIDList.get("RANGED"),
            totalSyncIDList,
            isMultiDC,
            reportTypes
         );
      if (isMultiDC) {
         viewSyncIDList = this.getViewColumnSyncList(reportTypes, viewAttrList, Boolean.TRUE, null, false);

         for (Properties domainProp : domainListProp) {
            String domainName = (String)domainProp.get("DOMAIN_NAME");
            ArrayList<String> dcList = (ArrayList<String>)domainProp.get("DOMAIN_CONTROLLER_LIST");
            ADSyncSequenceThreadHandler.getInstance()
               .initiateSyncThreads(
                  domainProp,
                  viewSyncIDList.get("NON_RANGED"),
                  null,
                  null,
                  new HashMap<>(),
                  rangedAttrList,
                  reportTypes,
                  loginId,
                  regID,
                  dcList,
                  otherPropertiesHash,
                  dataSyncId
               );
         }
      } else {
         for (Properties domainProp : domainListProp) {
            ADSyncSequenceThreadHandler.getInstance()
               .initiateSyncThreads(
                  domainProp,
                  viewSyncIDList.get("NON_RANGED"),
                  viewSyncIDList.get("ASYNC"),
                  viewSyncIDList.get("RANGED"),
                  totalSyncIDList,
                  rangedAttrList,
                  reportTypes,
                  loginId,
                  regID,
                  null,
                  otherPropertiesHash,
                  dataSyncId
               );
         }
      }

      return statusObj;
   }

   private void deletePreviousSyncDetails(
      HashMap<String, HashMap<Long, Long>> viewSyncIDList, HashMap<Long, Long> totalSyncIDList, ArrayList<Properties> domainListProp
   ) {
      ArrayList<Long> syncList = new ArrayList<>();
      HashMap<Long, Long> nonRangedList = viewSyncIDList.get("NON_RANGED");
      HashMap<Long, Long> rangedList = viewSyncIDList.get("RANGED");
      HashMap<Long, Long> asyncList = viewSyncIDList.get("ASYNC");

      for (Long key : totalSyncIDList.keySet()) {
         syncList.add(key);
      }

      for (Long key : nonRangedList.keySet()) {
         syncList.add(key);
      }

      for (Long key : rangedList.keySet()) {
         syncList.add(key);
      }

      for (Long key : asyncList.keySet()) {
         syncList.add(key);
      }

      new ArrayList();

      try {
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Criteria c = new Criteria(Column.getColumn("ADSADSynchronization", "OBJECT_ID"), StrUtil.getLongArray(syncList), 8);
         Criteria crit = null;

         for (Properties domainProp : domainListProp) {
            String domainName = (String)domainProp.get("DOMAIN_NAME");
            if (crit == null) {
               crit = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_NAME"), domainName, 0);
            } else {
               crit = crit.or(new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_NAME"), domainName, 0));
            }
         }

         if (crit != null) {
            c = c.and(crit);
            CommonUtil.getPersistence(new boolean[0]).delete(c);
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }
   }

   private void removeOverLappingIds(HashMap<Long, Long> nonRangedViewSyncIDList, HashMap<Long, Long> rangedAttrSyncIDList, HashMap<Long, Long> totalSyncIDList) {
      for (Entry eachEntry : nonRangedViewSyncIDList.entrySet()) {
         totalSyncIDList.remove(eachEntry.getKey());
      }

      for (Entry eachEntry : rangedAttrSyncIDList.entrySet()) {
         totalSyncIDList.remove(eachEntry.getKey());
      }
   }

   public boolean isDomainBasedSyncObject(String domainDN, ArrayList<Properties> domainListProp) {
      for (int i = 0; i < domainListProp.size(); i++) {
         if (domainDN.equalsIgnoreCase(domainListProp.get(i).getProperty("ROOT_DOMAIN_NAMING_CONTEXT"))) {
            return Boolean.TRUE;
         }
      }

      return Boolean.FALSE;
   }

   public HashMap<Long, Long> getTotalColumnSyncList(
      ArrayList<String> reportTypes, ArrayList<String> attributeList, Boolean isMultiDC, ArrayList<Properties> domainListProp, boolean domainBasedObjectSync
   ) {
      HashMap<Long, Long> list = new HashMap<>();
      ArrayList<Long> manadatoryList = new ArrayList<>();
      DataObject dataObject = this.getAttributesDataObjectFromList(reportTypes, attributeList, isMultiDC);
      if (dataObject == null) {
         return list;
      } else {
         try {
            String parentTable = "ADSADSyncObjects";
            String childTable = "ADSADSyncObjAttributes";
            String objectID = "OBJECT_ID";
            String priorityID = "PRIORITY_ID";
            String baseDN = "BASE_DN";
            Iterator it = dataObject.getRows(childTable);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long objectId = (Long)r.get(objectID);
               Row tempRow = dataObject.getRow(parentTable, new Criteria(Column.getColumn(parentTable, objectID), objectId, 0));
               String distinguishedName = (String)tempRow.get(baseDN);
               String domainDN = null;
               if (distinguishedName != null) {
                  domainDN = ADSyncUtil.getDomainDN(distinguishedName);
               }

               if (!list.containsKey(objectId)
                  && (
                     domainBasedObjectSync && domainDN != null && this.isDomainBasedSyncObject(domainDN, domainListProp)
                        || !domainBasedObjectSync
                        || domainDN == null
                  )) {
                  Long priorityId = (Long)tempRow.get(priorityID);
                  this.getManadatorySyncId(objectId, manadatoryList);
                  list.put(objectId, priorityId);
               }
            }

            if (domainListProp != null) {
               for (int i = 0; i < manadatoryList.size(); i++) {
                  Long objId = manadatoryList.get(i);
                  if (!list.containsKey(objId)) {
                     list.put(objId, 1L);
                  }
               }
            }
         } catch (Exception var21) {
            var21.printStackTrace();
         }

         return list;
      }
   }

   private ArrayList<Long> getRangedAttrObjectIds(ArrayList<String> reportTypes) {
      ArrayList<Long> rangedAttrObjectsList = new ArrayList<>();
      String parentTable = "ADSADSyncObjects";
      String childTable = "ADSADSyncObjVsReportTypes";

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(parentTable));
         selectQuery.addSelectColumn(Column.getColumn(parentTable, "OBJECT_ID"));
         selectQuery.addSelectColumn(Column.getColumn(childTable, "OBJECT_ID"));
         selectQuery.addSelectColumn(Column.getColumn(parentTable, "OBJECT_TYPE"));
         selectQuery.addJoin(new Join(Table.getTable(parentTable), Table.getTable(childTable), new String[]{"OBJECT_ID"}, new String[]{"OBJECT_ID"}, 2));
         selectQuery.setCriteria(new Criteria(Column.getColumn(childTable, "REPORT_TYPE"), reportTypes.toArray(), 8));
         DataObject dataObject = CommonUtil.getCachedPersistence().get(selectQuery);
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows(parentTable);

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               String objectType = (String)row.get("OBJECT_TYPE");
               Long objectID = (Long)row.get("OBJECT_ID");
               if (objectType.endsWith("rangedAttr") && !rangedAttrObjectsList.contains(objectID)) {
                  rangedAttrObjectsList.add(objectID);
               }
            }
         }
      } catch (DataAccessException var11) {
         var11.printStackTrace();
      }

      return rangedAttrObjectsList;
   }

   private boolean hasRangedAttributes(ArrayList<String> attributeList) {
      boolean hasRangedAttr = Boolean.FALSE;

      for (String attribute : attributeList) {
         if (attribute.startsWith("member") || attribute.startsWith("manager") || attribute.startsWith("primaryGroupID")) {
            hasRangedAttr = Boolean.TRUE;
            break;
         }
      }

      return hasRangedAttr;
   }

   public HashMap<String, HashMap<Long, Long>> getViewColumnSyncList(
      ArrayList<String> reportTypes, ArrayList<String> attributeList, Boolean isMultiDC, ArrayList<Properties> domainListProp, boolean domainBasedObjectSync
   ) {
      HashMap<String, HashMap<Long, Long>> viewSyncMap = new HashMap<>();
      HashMap<Long, Long> nonRangedList = new HashMap<>();
      HashMap<Long, Long> aSyncList = new HashMap<>();
      HashMap<Long, Long> rangedList = new HashMap<>();
      DataObject dataObject = this.getAttributesDataObjectFromList(reportTypes, attributeList, isMultiDC);
      boolean hasRangedAttributes = this.hasRangedAttributes(attributeList);
      ArrayList<Long> rangedAttrObjectIds = this.getRangedAttrObjectIds(reportTypes);
      ArrayList<Long> manadatoryList = new ArrayList<>();
      if (dataObject != null) {
         try {
            String parentTable = "ADSADSyncObjects";
            String childTable = "ADSADSyncObjAttributes";
            String objectID = "OBJECT_ID";
            String priorityID = "PRIORITY_ID";
            String baseDN = "BASE_DN";
            Iterator it = dataObject.getRows(childTable);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Long objectId = (Long)r.get(objectID);
               Row tempRow = dataObject.getRow(parentTable, new Criteria(Column.getColumn(parentTable, objectID), objectId, 0));
               String distinguishedName = (String)tempRow.get(baseDN);
               String domainDN = null;
               if (distinguishedName != null) {
                  domainDN = ADSyncUtil.getDomainDN(distinguishedName);
               }

               this.getManadatorySyncId(objectId, manadatoryList);
               if (rangedAttrObjectIds.contains(objectId)) {
                  if (!rangedList.containsKey(objectId)
                     && hasRangedAttributes
                     && (
                        domainBasedObjectSync && domainDN != null && this.isDomainBasedSyncObject(domainDN, domainListProp)
                           || !domainBasedObjectSync
                           || domainDN == null
                     )) {
                     Long priorityId = (Long)tempRow.get(priorityID);
                     rangedList.put(objectId, priorityId);
                  }
               } else if (!nonRangedList.containsKey(objectId)
                  && (
                     domainBasedObjectSync && domainDN != null && this.isDomainBasedSyncObject(domainDN, domainListProp)
                        || !domainBasedObjectSync
                        || domainDN == null
                  )) {
                  Long priorityId = (Long)tempRow.get(priorityID);
                  if (this.doParallelSync(objectId)) {
                     nonRangedList.put(objectId, priorityId);
                  } else {
                     aSyncList.put(objectId, priorityId);
                  }
               }
            }
         } catch (Exception var26) {
            var26.printStackTrace();
         }
      }

      if (domainListProp != null) {
         for (int i = 0; i < manadatoryList.size(); i++) {
            Long objId = manadatoryList.get(i);
            if (!aSyncList.containsKey(objId) && !nonRangedList.containsKey(objId) && !rangedList.containsKey(objId)) {
               nonRangedList.put(objId, 1L);
            }
         }
      }

      viewSyncMap.put("ASYNC", aSyncList);
      viewSyncMap.put("NON_RANGED", nonRangedList);
      viewSyncMap.put("RANGED", rangedList);
      return viewSyncMap;
   }

   private void getManadatorySyncId(Long objectId, ArrayList<Long> manadatoryList) {
      Criteria c = new Criteria(Column.getColumn("ADSADSyncObjVsManadatorySync", "OBJECT_ID"), objectId, 0);
      SelectQuery sq = new SelectQueryImpl(Table.getTable("ADSADSyncObjVsManadatorySync"));
      sq.setCriteria(c);
      sq.addSelectColumn(new Column("ADSADSyncObjVsManadatorySync", "*"));

      try {
         DataObject dataObj = CommonUtil.getCachedPersistence().get(sq);
         Iterator it = dataObj.getRows("ADSADSyncObjVsManadatorySync");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Long prtSyncId = (Long)r.get("MANADATORY_PARENT_SYNC");
            if (!manadatoryList.contains(prtSyncId)) {
               manadatoryList.add(prtSyncId);
            }
         }
      } catch (DataAccessException var9) {
         var9.printStackTrace();
      }
   }

   public Boolean doParallelSync(Long objectId) throws DataAccessException {
      Criteria c = new Criteria(Column.getColumn("ADSADSyncObjects", "OBJECT_ID"), objectId, 0);
      DataObject dataObj = CommonUtil.getCachedPersistence().get("ADSADSyncObjects", (Criteria)null);
      Row row = dataObj.getRow("ADSADSyncObjects", c);
      if (row == null) {
         return Boolean.TRUE;
      } else {
         Boolean isPallallelFullSyncAllowed = (Boolean)row.get("IS_PARALLEL_SYNC_ALLOWED");
         return isPallallelFullSyncAllowed ? Boolean.TRUE : Boolean.FALSE;
      }
   }

   private Boolean isFullSync(String domainName, Long objectId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSADSynchronization", "DOMAIN_NAME"), domainName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSADSynchronization", "OBJECT_ID"), objectId, 0));
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSADSynchronization", c);
         if (dataObj.isEmpty()) {
            return Boolean.TRUE;
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return Boolean.FALSE;
   }

   private DataObject getAttributesDataObjectFromList(ArrayList<String> reportTypes, ArrayList<String> attributeList, Boolean isMultiDC) {
      DataObject dataObject = null;

      try {
         if (attributeList == null || attributeList.size() == 0 || reportTypes.size() == 0) {
            return null;
         }

         ArrayList<String> AttrList = (ArrayList<String>)attributeList.clone();
         AttrList.remove("objectGUID");
         AttrList.remove("distinguishedName");
         String[] attributeArray = StrUtil.getStringArray(AttrList);
         String baseTable = "ADSADSyncObjects";
         String childTable1 = "ADSADSyncObjVsReportTypes";
         String childTable = "ADSADSyncObjAttributes";
         String objectID = "OBJECT_ID";
         String objectType = "REPORT_TYPE";
         String attrLdapName = "ATTRIB_LDAP_NAME";
         String priorityId = "PRIORITY_ID";
         String baseDN = "BASE_DN";
         SelectQuery sq = new SelectQueryImpl(new Table(baseTable));
         Criteria crit = null;

         for (String objType : reportTypes) {
            if (crit == null) {
               crit = new Criteria(new Column(childTable1, objectType), objType, 0);
            } else {
               crit = crit.or(new Criteria(new Column(childTable1, objectType), objType, 0));
            }
         }

         crit = crit.and(new Criteria(new Column(childTable, attrLdapName), attributeArray, 8));
         crit = crit.and(new Criteria(new Column(baseTable, "IS_MULTI_DC_SYNC"), isMultiDC, 0));
         SortColumn sort = new SortColumn(Column.getColumn(baseTable, priorityId), true);
         Join join = new Join(new Table(baseTable), new Table(childTable), new String[]{objectID}, new String[]{objectID}, 2);
         Join join1 = new Join(new Table(baseTable), new Table(childTable1), new String[]{objectID}, new String[]{objectID}, 2);
         sq.addJoin(join1);
         sq.addJoin(join);
         sq.setCriteria(crit);
         sq.addSortColumn(sort);
         sq.addSelectColumn(new Column(baseTable, objectID));
         sq.addSelectColumn(new Column(baseTable, priorityId));
         sq.addSelectColumn(new Column(baseTable, baseDN));
         sq.addSelectColumn(new Column(childTable, objectID));
         sq.addSelectColumn(new Column(childTable, attrLdapName));
         dataObject = CommonUtil.getCachedPersistence().get(sq);
      } catch (Exception var20) {
         var20.printStackTrace();
      }

      return dataObject;
   }

   public void getNonSupportedAttrList() {
   }

   public void updateMultiDCStatus(ADSyncStatusObject syncObj) {
      try {
         ADMultiDCSyncHandler.updateFinalUSNValue(syncObj);
      } catch (DataAccessException var3) {
         var3.printStackTrace();
      }
   }

   public void updateCurrentStatus(Long regId, ArrayList<String> viewAttrList, ArrayList<String> reportTypes) {
      ADSyncStatusObject synObj = ADSyncStatusUpdater.getInstance().getSyncStatusObject(regId);
      if (synObj != null) {
         HashMap<String, HashMap<Long, Long>> viewSyncIDList = this.getViewColumnSyncList(reportTypes, viewAttrList, Boolean.FALSE, null, false);
         adSyncLogger.info("calling updateViewColumnID() with viewSyncIDList as: " + viewSyncIDList + " for regId :: " + regId);
         synObj.updateViewColumnID(viewSyncIDList.get("NON_RANGED"));
      }

      if (FeatureUtil.isFeatureConfigured("LOAD_BALANCING")) {
         this.updateCurrentStatusInNodes(regId, viewAttrList, reportTypes);
      }
   }

   private void updateCurrentStatusInNodes(Long regId, ArrayList<String> viewAttrList, ArrayList<String> reportTypes) {
      ArrayList<String> nodesList = ADSyncStatusUpdater.getInstance().getNodeList(regId);
      if (nodesList != null && !nodesList.isEmpty()) {
         try {
            logger.log(Level.FINE, "update sync currentStatys status object in nodes : " + nodesList.toString());
            HashMap params = new HashMap();
            params.put("REG_ID", regId);
            params.put("VIEW_ATTR_LIST", viewAttrList);
            params.put("REPORT_TYPES", reportTypes);
            ClusterManager.getInstance().sendMessage(nodesList, "REPORT_SYNC_STATUS_OBJ_UPDATE_VIEW_COLUMN", params);
         } catch (Exception var6) {
            var6.printStackTrace();
         }
      }
   }

   public void updateCurrentStatusFromNode(HashMap syncParamsMap) {
      Long regId = (Long)syncParamsMap.get("REG_ID");
      ArrayList<String> viewAttrList = (ArrayList<String>)syncParamsMap.get("VIEW_ATTR_LIST");
      ArrayList<String> reportTypes = (ArrayList<String>)syncParamsMap.get("REPORT_TYPES");
      if (ADSyncStatusUpdater.getInstance().isSyncStatusObjectExists(regId)) {
         HashMap<String, HashMap<Long, Long>> viewSyncIDList = this.getViewColumnSyncList(reportTypes, viewAttrList, Boolean.FALSE, null, false);
         adSyncLogger.info("calling updateViewColumnID() with viewSyncIDList as: " + viewSyncIDList + " for regId : " + regId);
         ADSyncStatusUpdater.getInstance().updateSyncObjViewColumnID(regId, viewSyncIDList.get("NON_RANGED"));
      }
   }

   public void addNewCustomAttrToSync(String objType, String ldapName) {
      this.addNewCustomAttrToSync(objType, ldapName, null);
   }

   public void addNewCustomAttrToSync(String objType, String ldapName, String searchString) {
      this.addNewCustomAttrToSync(objType, ldapName, searchString, null);
   }

   public void addNewCustomAttrToSync(String objType, String ldapName, String searchString, String objectTypeName) {
      try {
         ArrayList customAttrList = this.getCustomAttrSyncList(objType);
         if (!customAttrList.contains(ldapName)) {
            Properties prop = this.getLastCustomSyncIdCount(objType);
            Long objectId = (Long)prop.get("firstAvailableObjectId");
            Integer count = (Integer)prop.get("count");
            if (count != 0 && count <= 10) {
               this.addNewSyncObjCustomAttributes(objType, ldapName, objectId);
            } else {
               this.addNewSyncCustomObject(objType, ldapName, searchString, objectTypeName);
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   private void addNewSyncCustomObject(String objType, String ldapName) throws DataAccessException {
      this.addNewSyncCustomObject(objType, ldapName, null);
   }

   private void addNewSyncCustomObject(String objType, String ldapName, String searchString) throws DataAccessException {
      this.addNewSyncCustomObject(objType, ldapName, searchString, null);
   }

   private void addNewSyncCustomObject(String objType, String ldapName, String searchString, String objectTypeName) throws DataAccessException {
      Properties prop = this.getSyncObjectInfo(objType);
      DataObject dObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
      if (objectTypeName == null) {
         objectTypeName = (String)prop.get("OBJECT_TYPE") + "_CUSTOM_" + ((Long)prop.get("higheshPriorityId") + 1L);
      } else {
         objectTypeName = objectTypeName + ((Long)prop.get("higheshPriorityId") + 1L);
      }

      Row r = new Row("ADSADSyncObjects");
      r.set("OBJECT_TYPE", objectTypeName);
      if (searchString == null) {
         r.set("SEARCH_STRING", (String)prop.get("SEARCH_STRING"));
      } else {
         r.set("SEARCH_STRING", searchString);
      }

      r.set("IS_FULL_REFRESEH_ENABLED", Boolean.TRUE);
      r.set("IS_CUSTOM_SYNC", Boolean.TRUE);
      r.set("IS_ENABLED", Boolean.FALSE);
      r.set("PRIORITY_ID", (Long)prop.get("higheshPriorityId") + 1L);
      dObj.addRow(r);
      Row attrRow = new Row("ADSADSyncObjAttributes");
      attrRow.set("OBJECT_ID", r.get("OBJECT_ID"));
      attrRow.set("ATTRIB_LDAP_NAME", ldapName);
      dObj.addRow(attrRow);
      Row attrRow1 = new Row("ADSADSyncObjAttributes");
      attrRow1.set("OBJECT_ID", r.get("OBJECT_ID"));
      attrRow1.set("ATTRIB_LDAP_NAME", "objectGUID");
      dObj.addRow(attrRow1);
      Row reportTypeRow = new Row("ADSADSyncObjVsReportTypes");
      reportTypeRow.set("OBJECT_ID", r.get("OBJECT_ID"));
      reportTypeRow.set("REPORT_TYPE", objType);
      dObj.addRow(reportTypeRow);
      CommonUtil.getPersistence(new boolean[0]).add(dObj);
   }

   private void addNewSyncObjCustomAttributes(String objType, String ldapName, Long objectId) {
      try {
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row r = new Row("ADSADSyncObjAttributes");
         r.set("OBJECT_ID", objectId);
         r.set("ATTRIB_LDAP_NAME", ldapName);
         dataObj.addRow(r);
         CommonUtil.getPersistence(new boolean[0]).update(dataObj);
         Criteria c = new Criteria(Column.getColumn("ADSADSynchronization", "OBJECT_ID"), objectId, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(c);
      } catch (DataAccessException var7) {
         var7.printStackTrace();
      }
   }

   public Properties getSyncObjectInfo(String objType) {
      Properties prop = new Properties();

      try {
         String baseTable = "ADSADSyncObjects";
         String childTable = "ADSADSyncObjVsReportTypes";
         String objectType = "REPORT_TYPE";
         String priorityId = "PRIORITY_ID";
         String objectID = "OBJECT_ID";
         String attrLdapName = "ATTRIB_LDAP_NAME";
         String isMultiDCSync = "IS_MULTI_DC_SYNC";
         SelectQuery sq = new SelectQueryImpl(Table.getTable(baseTable));
         Join join = new Join(new Table(baseTable), new Table(childTable), new String[]{objectID}, new String[]{objectID}, 2);
         sq.addJoin(join);
         sq.addSelectColumn(new Column(baseTable, "*"));
         sq.addSelectColumn(new Column(childTable, "*"));
         Criteria sqCrit = new Criteria(new Column(baseTable, isMultiDCSync), "false", 0);
         sq.setCriteria(sqCrit);
         DataObject dataObj = CommonUtil.getCachedPersistence().get(sq);
         Iterator it = dataObj.getRows(baseTable);
         Long higheshPriorityId = 0L;

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Long prtyId = (Long)r.get(priorityId);
            if (higheshPriorityId < prtyId) {
               higheshPriorityId = prtyId;
            }
         }

         prop.put("higheshPriorityId", higheshPriorityId);
         Criteria crit = new Criteria(new Column(childTable, objectType), objType, 0);
         Row firstRow = dataObj.getRow(baseTable, crit);
         prop.put("SEARCH_STRING", firstRow.get("SEARCH_STRING"));
         prop.put("OBJECT_TYPE", firstRow.get("OBJECT_TYPE"));
      } catch (Exception var18) {
         var18.printStackTrace();
      }

      return prop;
   }

   public Properties getSyncObjectInfo(String objType, String ldapName) {
      Properties prop = new Properties();

      try {
         String baseTable = "ADSADSyncObjects";
         String childTable1 = "ADSADSyncObjVsReportTypes";
         String childTable = "ADSADSyncObjAttributes";
         String objectType = "REPORT_TYPE";
         String objectID = "OBJECT_ID";
         String attrLdapName = "ATTRIB_LDAP_NAME";
         SelectQuery sq = new SelectQueryImpl(Table.getTable(baseTable));
         Criteria crit = new Criteria(Column.getColumn(baseTable, "IS_CUSTOM_SYNC"), Boolean.TRUE, 0);
         crit = crit.and(new Criteria(Column.getColumn(childTable1, objectType), objType, 0));
         crit = crit.and(new Criteria(Column.getColumn(childTable, attrLdapName), ldapName, 0));
         Join join = new Join(new Table(baseTable), new Table(childTable), new String[]{objectID}, new String[]{objectID}, 2);
         Join join1 = new Join(new Table(baseTable), new Table(childTable1), new String[]{objectID}, new String[]{objectID}, 2);
         sq.addJoin(join1);
         sq.addJoin(join);
         sq.setCriteria(crit);
         sq.addSelectColumn(Column.getColumn(baseTable, "*"));
         DataObject dataObj = CommonUtil.getCachedPersistence().get(sq);
         if (dataObj != null && !dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow(baseTable);
            prop.put("OBJECT_TYPE", row.get("OBJECT_TYPE"));
            prop.put("OBJECT_ID", row.get("OBJECT_ID"));
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      return prop;
   }

   public ArrayList<String> getCustomAttrSyncList(String objType) {
      ArrayList<String> list = new ArrayList<>();

      try {
         String baseTable = "ADSADSyncObjects";
         String childTable = "ADSADSyncObjAttributes";
         String childTable1 = "ADSADSyncObjVsReportTypes";
         String objectID = "OBJECT_ID";
         String objectType = "REPORT_TYPE";
         String attrLdapName = "ATTRIB_LDAP_NAME";
         String priorityId = "PRIORITY_ID";
         SelectQuery sq = new SelectQueryImpl(new Table(baseTable));
         Criteria crit = new Criteria(new Column(baseTable, "IS_CUSTOM_SYNC"), Boolean.TRUE, 0);
         crit = crit.and(new Criteria(new Column(childTable1, objectType), objType, 0));
         SortColumn sort = new SortColumn(Column.getColumn(baseTable, priorityId), true);
         Join join = new Join(new Table(baseTable), new Table(childTable), new String[]{objectID}, new String[]{objectID}, 2);
         Join join1 = new Join(new Table(baseTable), new Table(childTable1), new String[]{objectID}, new String[]{objectID}, 2);
         sq.addJoin(join1);
         sq.addJoin(join);
         sq.setCriteria(crit);
         sq.addSortColumn(sort);
         sq.addSelectColumn(new Column(baseTable, objectID));
         sq.addSelectColumn(new Column(baseTable, priorityId));
         sq.addSelectColumn(new Column(childTable, objectID));
         sq.addSelectColumn(new Column(childTable, attrLdapName));
         sq.addSelectColumn(new Column(childTable1, objectID));
         sq.addSelectColumn(new Column(childTable1, objectType));
         DataObject dataObj = CommonUtil.getCachedPersistence().get(sq);
         Iterator it = dataObj.getRows(childTable);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Long objectId = (Long)r.get(objectID);
            String ldapName = (String)r.get(attrLdapName);
            list.add(ldapName);
         }
      } catch (Exception var20) {
         var20.printStackTrace();
      }

      return list;
   }

   public Properties getLastCustomSyncIdCount(String objType) {
      Properties prop = new Properties();

      try {
         Integer count = 0;
         String baseTable = "ADSADSyncObjects";
         String childTable = "ADSADSyncObjAttributes";
         String childTable1 = "ADSADSyncObjVsReportTypes";
         String objectID = "OBJECT_ID";
         String objectType = "REPORT_TYPE";
         String priorityId = "PRIORITY_ID";
         String attrLdapName = "ATTRIB_LDAP_NAME";
         SelectQuery sq = new SelectQueryImpl(new Table(baseTable));
         Criteria crit = new Criteria(new Column(baseTable, "IS_CUSTOM_SYNC"), Boolean.TRUE, 0);
         crit = crit.and(new Criteria(new Column(childTable1, objectType), objType, 0));
         SortColumn sort = new SortColumn(Column.getColumn(baseTable, priorityId), false);
         Join join = new Join(new Table(baseTable), new Table(childTable), new String[]{objectID}, new String[]{objectID}, 2);
         Join join1 = new Join(new Table(baseTable), new Table(childTable1), new String[]{objectID}, new String[]{objectID}, 2);
         sq.addJoin(join1);
         sq.addJoin(join);
         sq.setCriteria(crit);
         sq.addSortColumn(sort);
         sq.addSelectColumn(new Column(baseTable, objectID));
         sq.addSelectColumn(new Column(baseTable, priorityId));
         sq.addSelectColumn(new Column(childTable, objectID));
         sq.addSelectColumn(new Column(childTable, attrLdapName));
         DataObject dataObj = CommonUtil.getCachedPersistence().get(sq);
         Iterator it = dataObj.getRows(childTable);
         Long firstAvailableObjectId = 0L;

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Long objectId = (Long)r.get(objectID);
            if (firstAvailableObjectId == 0L) {
               firstAvailableObjectId = objectId;
            }

            if (objectId.equals(firstAvailableObjectId)) {
               count = count + 1;
            }
         }

         prop.put("firstAvailableObjectId", firstAvailableObjectId);
         prop.put("count", count);
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      return prop;
   }

   public void removeCustomAttrFromSync(String objType, String ldapName) {
      try {
         Properties attrProp = this.getSyncObjectInfo(objType, ldapName);
         if (!attrProp.isEmpty()) {
            String objectID = "OBJECT_ID";
            String baseTable = "ADSADSyncObjects";
            String childTable = "ADSADSyncObjAttributes";
            String attrLdapName = "ATTRIB_LDAP_NAME";
            Long objectId = Long.valueOf(attrProp.get(objectID).toString());
            Criteria deleteCrit = new Criteria(Column.getColumn(childTable, objectID), objectId, 0);
            deleteCrit = deleteCrit.and(new Criteria(Column.getColumn(childTable, attrLdapName), ldapName, 0));
            CommonUtil.getPersistence(new boolean[0]).delete(deleteCrit);
            int count = this.getAttrCount(objectId);
            if (count == 1) {
               deleteCrit = new Criteria(Column.getColumn(baseTable, objectID), objectId, 0);
               CommonUtil.getPersistence(new boolean[0]).delete(deleteCrit);
               deleteCrit = new Criteria(Column.getColumn("ADSADSynchronization", objectID), objectId, 0);
               CommonUtil.getPersistence(new boolean[0]).delete(deleteCrit);
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }

   public int getAttrCount(Long objectId) {
      int count = 0;

      try {
         String tableName = "ADSADSyncObjAttributes";
         String objectID = "OBJECT_ID";
         SelectQuery sq = new SelectQueryImpl(new Table(tableName));
         Criteria crit = new Criteria(Column.getColumn(tableName, objectID), objectId, 0);
         sq.setCriteria(crit);
         sq.addSelectColumn(new Column(tableName, "*"));
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get(sq);
         if (dataObj != null) {
            count = dataObj.size(tableName);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return count;
   }
}
