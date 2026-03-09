package com.manageengine.ads.fw.onpremise.adsync.dbhandler;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.adsync.dbhandler.ADSyncDBDump;
import com.manageengine.ads.fw.common.adsync.dbhandler.AttributeChangesHandler;
import com.manageengine.ads.fw.common.adsync.querygenerator.QueryOptimizer;
import com.manageengine.ads.fw.common.adsync.util.DomainCache;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.onpremise.adsync.handler.ObjectUVHCache;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import org.json.JSONObject;

public class RangedAttributeChangesHandler extends AttributeChangesHandler {
   private static final Logger LOGGER = Logger.getLogger(RangedAttributeChangesHandler.class.getName());
   private static final String ADDED_RANGE = ";range=1-1";
   private static final String REMOVED_RANGE = ";range=0-0";
   public Hashtable<String, Integer> objectClassVsId = new Hashtable<>();
   public Hashtable<Integer, String> iDVsobjectClass = new Hashtable<>();
   public Hashtable<Integer, String> idVsBSTable = new Hashtable<>();
   protected DataObject discoveryChangesDo = new WritableDataObject();
   protected String domainName = null;
   protected Integer addedRowCount = 0;
   private String syncProfile;
   protected Boolean isSyncUSNType = false;
   protected String linkedAttrUpdationTempTableName = null;
   protected String linkedAttrDeletionTempTableName = null;
   protected String[] memberTableColumnList = new String[]{
      "UNIQUE_ID", "FRONTLINK_OBJECT_ID", "BACKLINK_OBJECT_ID", "BACKLINK_OBJECT_TYPE_ID", "IS_PRIMARY_GROUP_LINK"
   };
   protected String[] crossDomainMemberColumnList = new String[]{"UNIQUE_ID", "FRONTLINK_OBJECT_ID", "BACKLINK_OBJECT_DN"};
   protected String tempTable = null;
   protected String crossDomaintempTable = null;
   protected String crossDomainAttrDeletionTempTableName = null;
   protected RangedAttributeSyncUtil.LinkTypes linkedAttributeType = null;
   protected RangedAttributeSyncUtil.LinkTypes crossDomainlinkedAttrType = null;
   protected Integer frontLinkObjectTypeID = null;
   private String addRangeName = null;
   private String removeRangeName = null;
   protected Integer additionCount = 0;
   protected DataObject addtionRows = new WritableDataObject();
   protected Long domainId;
   protected Integer batchSize = 200;

   public RangedAttributeChangesHandler(String tableName, String syncProfile, Long domainID, HashMap othDet) throws Exception {
      super(tableName);
      if (othDet.containsKey("isUsnSync")) {
         this.isSyncUSNType = (Boolean)othDet.get("isUsnSync");
      }

      if (othDet.containsKey("isFullSync")) {
         this.isFullSync = (Boolean)othDet.get("isFullSync");
      }

      this.syncProfile = syncProfile;
      this.domainId = domainID;
      this.getAllObjectClass();
      this.getObjectClass(syncProfile);
      this.initLinkedAttrProperties(syncProfile);
      this.getTempTable();
      this.fullSyncUpdation();
   }

   public RangedAttributeChangesHandler(String syncProfile, Long domainID, HashMap othDet) throws DataAccessException {
      super("");
      if (othDet.containsKey("isUsnSync")) {
         this.isSyncUSNType = (Boolean)othDet.get("isUsnSync");
      }

      if (othDet.containsKey("isFullSync")) {
         this.isFullSync = (Boolean)othDet.get("isFullSync");
      }

      this.syncProfile = syncProfile;
      this.domainId = domainID;
      this.getAllObjectClass();
      this.getObjectClass(syncProfile);
   }

   @Override
   public void addToTempTable(String guid, JSONObject changesRow, boolean isDeleted) {
      try {
         changesRow.put("isDeleted", isDeleted ? "1" : "0");
         this.upsertRow(guid, changesRow);
         if (this.addedRowCount >= this.batchSize) {
            this.addedRowCount = 0;
            this.flushDiscoveryChanges();
         }

         if (this.additionCount > this.batchSize) {
            this.flushAdditionChanges();
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var5);
      }
   }

   @Override
   public Boolean needTempTable() {
      return Boolean.FALSE;
   }

   public void getAllObjectClass() throws DataAccessException {
      DataObject obj = CommonUtil.getCachedPersistence().get("ADSADObjects", new Criteria(Column.getColumn("ADSADObjects", "OBJECT_CLASS"), "", 1));
      if (obj.isEmpty()) {
         throw new RuntimeException("something went wrong , object received from table is empty");
      } else {
         Iterator iterator = obj.getRows("ADSADObjects");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String objectClass = (String)row.get("OBJECT_CLASS");
            Integer objectId = (Integer)row.get("OBJECT_ID");
            this.objectClassVsId.put(objectClass, objectId);
            this.iDVsobjectClass.put(objectId, objectClass);
            this.idVsBSTable.put(objectId, (String)row.get("BASE_TABLE_NAME"));
         }
      }
   }

   protected void flushDiscoveryChanges() throws Exception {
      ADSyncDBDump.dbDumpForBaseTable(this.discoveryChangesDo, this.domainId, "UNIQUE_ID");
      this.discoveryChangesDo = new WritableDataObject();
   }

   protected void flushAdditionChanges() throws DataAccessException {
      CommonUtil.getPersistence().add(this.addtionRows);
      this.addtionRows = new WritableDataObject();
      this.additionCount = 0;
   }

   @Override
   public void handleChanges() {
      try {
         this.processAdditions();
         this.handleUpdates();
         this.cleanUp();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var2);
      }
   }

   private void cleanUp() throws SQLException, DataAccessException {
      DataAccess.dropTable(this.tempTable);
      DataAccess.dropTable(this.crossDomaintempTable);
   }

   private void processAdditions() throws Exception {
      this.flushDiscoveryChanges();
      this.flushAdditionChanges();
   }

   private void handleUpdates() throws Exception {
      this.moveDataToRangedTableFromTempTable();
      if (this.isSyncUSNType) {
         this.processUpdatedRows(this.linkedAttrUpdationTempTableName, this.linkedAttributeType.linkedAttrTableName);
      }

      this.processMarkedAsDeletedRows(
         this.linkedAttrDeletionTempTableName, this.linkedAttributeType.linkedAttrTableName, "FRONTLINK_OBJECT_ID", "BACKLINK_OBJECT_ID", this.isSyncUSNType
      );
      if (this.crossDomainlinkedAttrType != null && this.crossDomainAttrDeletionTempTableName != null) {
         this.processMarkedAsDeletedRows(
            this.crossDomainAttrDeletionTempTableName, this.crossDomainlinkedAttrType.linkedAttrTableName, "FRONTLINK_OBJECT_ID", "BACKLINK_OBJECT_DN"
         );
      }
   }

   private void getTempTable() throws SQLException, DataAccessException, MetaDataException {
      this.linkedAttrDeletionTempTableName = this.createTempTable("ADSADLinkedAttributesDeleteInfo");
      this.linkedAttrUpdationTempTableName = this.createTempTable("ADSADLinkedAttrUpdateInfo");
      this.tempTable = this.createTempTable(this.linkedAttributeType.linkedAttrTableName);
      if (this.syncProfile.endsWith("member_rangedAttr")) {
         this.crossDomainAttrDeletionTempTableName = this.createTempTable("ADSADCrossDomainAttrsDeleteInfo");
         this.crossDomaintempTable = this.createTempTable(this.crossDomainlinkedAttrType.linkedAttrTableName);
      }

      this.addRangeName = this.linkedAttributeType.linkName + ";range=1-1";
      this.removeRangeName = this.linkedAttributeType.linkName + ";range=0-0";
   }

   protected String createTempTable(String tableName) throws SQLException, DataAccessException, MetaDataException {
      String tempTable = tableName + "_" + System.currentTimeMillis();
      LOGGER.info("Entered into createLinkedAttrDeletionTable() with deletion  table name: " + tempTable);
      TableDefinition originalTableDef = MetaDataUtil.getTableDefinitionByName(tableName);
      List<String> originalColumns = originalTableDef.getColumnNames();
      PrimaryKeyDefinition originalPkDef = originalTableDef.getPrimaryKey();
      List<String> originalPkColumns = originalPkDef.getColumnList();
      String tempID = tempTable.substring(tableName.length() + 1);
      TableDefinition newTableDef = new TableDefinition();
      newTableDef.setTableName(tempTable);
      PrimaryKeyDefinition newPkDef = new PrimaryKeyDefinition();
      newPkDef.setName(tempTable + tempID);

      for (String originalColumn : originalColumns) {
         ColumnDefinition originalColDef = originalTableDef.getColumnDefinitionByName(originalColumn);
         ColumnDefinition newColDef = new ColumnDefinition();
         newColDef.setColumnName(originalColDef.getColumnName());
         newColDef.setDescription(originalColDef.getDescription());
         newColDef.setDataType(originalColDef.getDataType());
         newColDef.setMaxLength(originalColDef.getMaxLength());
         newColDef.setNullable(originalColDef.isNullable());
         if (originalColDef.getUniqueValueGeneration() != null) {
            UniqueValueGeneration uvg = new UniqueValueGeneration();
            uvg.setGeneratorName(originalColDef.getUniqueValueGeneration().getGeneratorName() + tempID);
            uvg.setNameColumn(originalColDef.getColumnName());
            newColDef.setUniqueValueGeneration(uvg);
         }

         newTableDef.addColumnDefinition(newColDef);
         String columnName = originalColDef.getColumnName();
         if (originalPkColumns.contains(columnName)) {
            newPkDef.addColumnName(columnName);
         }
      }

      newPkDef.setTableName(tempTable);
      newTableDef.setPrimaryKey(newPkDef);
      if (originalTableDef.getIndexes() != null) {
         for (IndexDefinition indexDef : originalTableDef.getIndexes()) {
            IndexDefinition newIndexDef = new IndexDefinition();
            newIndexDef.setName(indexDef.getName() + tempID);

            for (String colName : indexDef.getColumns()) {
               newIndexDef.addColumn(colName);
            }

            newTableDef.addIndex(newIndexDef);
         }
      }

      newTableDef.setModuleName("adsf");
      DataAccess.createTable("adsf", newTableDef);
      return tempTable;
   }

   private void initLinkedAttrProperties(String objectType) throws DataAccessException {
      if (objectType.contains("member")) {
         this.linkedAttributeType = RangedAttributeSyncUtil.LinkTypes.MEMBER;
         this.crossDomainlinkedAttrType = RangedAttributeSyncUtil.LinkTypes.CROSS_DOMAIN_MEMBER;
      } else if (objectType.contains("manager")) {
         this.linkedAttributeType = RangedAttributeSyncUtil.LinkTypes.MANAGER;
      }

      this.frontLinkObjectTypeID = this.objectClassVsId.get(this.syncObjectType);
   }

   private void fullSyncUpdation() throws Exception {
      if (this.isFullSync) {
         if (DomainCache.getDefaultNamingContextVsDomainName().size() == 1) {
            Criteria crit = new Criteria(Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "UNIQUE_ID"), null, 1);
            CommonUtil.getPersistence().delete(crit);
            if (this.syncProfile.contains("member")) {
               crit = new Criteria(Column.getColumn(this.crossDomainlinkedAttrType.linkedAttrTableName, "UNIQUE_ID"), null, 1);
               CommonUtil.getPersistence().delete(crit);
            }
         } else {
            SelectQuery frontLinkSelectQuery = new SelectQueryImpl(Table.getTable(this.baseTableName));
            frontLinkSelectQuery.addSelectColumn(Column.getColumn(this.baseTableName, "UNIQUE_ID"));
            Criteria deleteCriteria = new Criteria(Column.getColumn(this.baseTableName, "DOMAIN_ID"), this.domainId, 0);
            frontLinkSelectQuery.setCriteria(deleteCriteria);
            DerivedColumn frontLinkDerivedColumn = new DerivedColumn(this.baseTableName, frontLinkSelectQuery);
            DeleteQuery deleteQuery = new DeleteQueryImpl(this.linkedAttributeType.linkedAttrTableName);
            deleteQuery.setCriteria(
               new Criteria(Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "FRONTLINK_OBJECT_ID"), frontLinkDerivedColumn, 8)
            );
            CommonUtil.getPersistence().delete(deleteQuery);
            if (this.syncProfile.contains("member")) {
               deleteQuery = new DeleteQueryImpl(this.crossDomainlinkedAttrType.linkedAttrTableName);
               deleteQuery.setCriteria(
                  new Criteria(Column.getColumn(this.crossDomainlinkedAttrType.linkedAttrTableName, "FRONTLINK_OBJECT_ID"), frontLinkDerivedColumn, 8)
               );
               CommonUtil.getPersistence().delete(deleteQuery);
            }
         }
      }
   }

   private void upsertRow(String guid, JSONObject changesRow) {
      String frontLinkObjectGUID = "{" + guid + "}";
      frontLinkObjectGUID = frontLinkObjectGUID.toUpperCase();
      Properties prop = JSONUtil.getPropFromJson(changesRow);
      RangedAttributeSyncUtil.addOrUpdateSyncProperty(prop, "objectGUID", frontLinkObjectGUID);
      String frontLinkObjectDN = RangedAttributeSyncUtil.getSyncProperty(prop, "distinguishedName");

      try {
         Long frontLinkObjectID = RangedAttributeSyncUtil.getFrontLinkObjectIDFromGUID(
            this.linkedAttributeType, this.frontLinkObjectTypeID, frontLinkObjectGUID, this.objectClassVsId
         );
         if (frontLinkObjectID == null) {
            String uniqueId = ObjectUVHCache.getInstance().getNewUniqueId(frontLinkObjectGUID, this.frontLinkObjectTypeID, this.baseTableName);
            frontLinkObjectID = Long.valueOf(uniqueId);
            Integer var8 = this.addedRowCount;
            Integer var9 = this.addedRowCount = this.addedRowCount + 1;
            RangedAttributeSyncUtil.addRowForObjectSpeicifcTable(
               this.discoveryChangesDo, frontLinkObjectID, frontLinkObjectGUID, frontLinkObjectDN, this.baseTableName, this.domainId
            );
         }

         if (this.isSyncUSNType) {
            ArrayList<String> DNsList = (ArrayList<String>)prop.get(this.linkedAttributeType.linkName);
            this.processLinksForUSNSyncType(frontLinkObjectID, DNsList);
         } else if (RangedAttributeSyncUtil.getSyncProperty(prop, "isDeleted").equalsIgnoreCase("1") && !this.isFullSync) {
            this.processFrontLinkDeletion(frontLinkObjectID);
            this.addRowForDeletionQueue(null, frontLinkObjectID, this.frontLinkObjectTypeID);
         } else if (prop.containsKey(this.addRangeName)) {
            ArrayList<String> addedMembersDN = (ArrayList<String>)prop.get(this.addRangeName);
            this.processLinksForAddition(frontLinkObjectID, addedMembersDN);
         } else if (prop.containsKey(this.removeRangeName) && !this.isFullSync) {
            ArrayList<String> removedMembersDN = (ArrayList<String>)prop.get(this.removeRangeName);
            this.processBackLinksDeletion(frontLinkObjectID, removedMembersDN);
         }
      } catch (Exception var10) {
         LOGGER.severe("Exception in RangedAttributeSyncImpl - addRow() for :: " + prop);
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var10);
      }
   }

   protected void processLinksForUSNSyncType(Long frontLinkObjectID, ArrayList<String> backLinksDn) throws DataAccessException, SQLException {
      if (backLinksDn != null && backLinksDn.size() != 0) {
         for (int eachDnIndex = 0; eachDnIndex < backLinksDn.size(); eachDnIndex++) {
            String backLinkDn = backLinksDn.set(eachDnIndex, null);
            BackLinkObject backLinkObject = this.getBackLinkObjectFromDn(backLinkDn);
            if (backLinkObject == null && this.crossDomainlinkedAttrType != null) {
               this.addRowForCrossDomainAdditionQueue(
                  this.crossDomainlinkedAttrType.linkedAttrTableName, this.crossDomaintempTable, frontLinkObjectID, backLinkDn
               );
            } else if (backLinkObject != null && backLinkObject.backLinkObjectID != null) {
               Long primaryGroupUVHId = ObjectUVHCache.getInstance().getObjectUVHVsPrimaryGroupUVH().get(backLinkObject.backLinkObjectID);
               if (!this.isFullSync && primaryGroupUVHId != null && primaryGroupUVHId.equals(frontLinkObjectID)) {
                  this.addRowForAdditionQueue(
                     this.linkedAttrUpdationTempTableName,
                     this.linkedAttrUpdationTempTableName,
                     frontLinkObjectID,
                     backLinkObject.backLinkObjectID,
                     backLinkObject.backLinkObjectTypeID,
                     false
                  );
               } else {
                  this.addRowForAdditionQueue(
                     this.linkedAttributeType.linkedAttrTableName,
                     this.tempTable,
                     frontLinkObjectID,
                     backLinkObject.backLinkObjectID,
                     backLinkObject.backLinkObjectTypeID,
                     false
                  );
               }
            }
         }
      } else {
         this.processFrontLinkDeletion(frontLinkObjectID);
      }
   }

   protected void processLinksForAddition(Long frontLinkObjectID, ArrayList<String> backLinksDn) throws DataAccessException, SQLException {
      for (int eachDnIndex = 0; eachDnIndex < backLinksDn.size(); eachDnIndex++) {
         String backLinkDn = backLinksDn.set(eachDnIndex, null);
         BackLinkObject backLinkObject = this.getBackLinkObjectFromDn(backLinkDn);
         if (backLinkObject == null && this.crossDomainlinkedAttrType != null) {
            this.addRowForCrossDomainAdditionQueue(this.crossDomainlinkedAttrType.linkedAttrTableName, this.crossDomaintempTable, frontLinkObjectID, backLinkDn);
         } else {
            assert backLinkObject != null;

            if (backLinkObject.backLinkObjectID != null && frontLinkObjectID != null) {
               this.addRowForAdditionQueue(
                  this.linkedAttributeType.linkedAttrTableName,
                  this.tempTable,
                  frontLinkObjectID,
                  backLinkObject.backLinkObjectID,
                  backLinkObject.backLinkObjectTypeID,
                  false
               );
            }
         }
      }
   }

   protected void addRowForAdditionQueue(
      String tableName, String tempTable, Long frontLinkId, Long backLinkId, Integer backLinkTypeId, boolean isPrimaryGroupSync
   ) {
      Integer var7 = this.additionCount;
      Integer var8 = this.additionCount = this.additionCount + 1;
      RangedAttributeSyncUtil.addRowForAdditionQueue(this.addtionRows, tableName, tempTable, frontLinkId, backLinkId, backLinkTypeId, isPrimaryGroupSync, null);
   }

   protected void addRowForCrossDomainAdditionQueue(String tableName, String tempTable, Long frontLinkId, String backLinkDN) {
      Integer var5 = this.additionCount;
      Integer var6 = this.additionCount = this.additionCount + 1;
      RangedAttributeSyncUtil.addRowForAdditionQueue(this.addtionRows, tableName, tempTable, frontLinkId, null, null, false, backLinkDN);
   }

   protected void processFrontLinkDeletion(Long frontLinkObjectID) {
      this.addRowForDeletionQueue(frontLinkObjectID, null, null);
      if (this.crossDomainlinkedAttrType != null) {
         this.addRowForCrossDomainDeletionQueue(frontLinkObjectID, null);
      }
   }

   protected void addRowForCrossDomainDeletionQueue(Long frontLinkObjectId, String backLinkObjectDN) {
      try {
         Row row = new Row(this.crossDomainAttrDeletionTempTableName);
         String uniqueId = RangedAttributeSyncUtil.formCrossDomainAttrDeletionTableRow(row, frontLinkObjectId, backLinkObjectDN);
         if (uniqueId != null) {
            Integer var5 = this.additionCount;
            Integer var6 = this.additionCount = this.additionCount + 1;
            this.addtionRows.addRow(row);
         }
      } catch (Exception var7) {
         LOGGER.info("Exception occured in addRowForDeletionQueue()");
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var7);
      }
   }

   protected void addRowForDeletionQueue(Long frontLinkObjectId, Long backLinkObjectId, Integer backLinkObjectTypeId) {
      try {
         Row row = new Row(this.linkedAttrDeletionTempTableName);
         String uniqueId = RangedAttributeSyncUtil.formLinkedAttributeDeletionTableRow(row, frontLinkObjectId, backLinkObjectId, backLinkObjectTypeId);
         if (uniqueId != null) {
            Integer var6 = this.additionCount;
            Integer var7 = this.additionCount = this.additionCount + 1;
            this.addtionRows.addRow(row);
         }
      } catch (Exception var8) {
         LOGGER.info("Exception occured in addRowForDeletionQueue()");
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var8);
      }
   }

   protected void processBackLinksDeletion(Long frontLinkObjectID, ArrayList<String> backLinksDn) throws DataAccessException, SQLException {
      for (int eachDnIndex = 0; eachDnIndex < backLinksDn.size(); eachDnIndex++) {
         String backLinkDn = backLinksDn.set(eachDnIndex, null);
         BackLinkObject backLinkObject = this.getBackLinkObjectFromDn(backLinkDn);
         if (backLinkObject == null && this.crossDomainlinkedAttrType != null) {
            this.addRowForCrossDomainDeletionQueue(frontLinkObjectID, backLinkDn);
         } else {
            assert backLinkObject != null;

            if (backLinkObject.backLinkObjectID != null) {
               this.addRowForDeletionQueue(frontLinkObjectID, backLinkObject.backLinkObjectID, backLinkObject.backLinkObjectTypeID);
            }
         }
      }
   }

   private BackLinkObject getBackLinkObjectFromDn(String backLinkDn) throws DataAccessException, SQLException {
      BackLinkObject backLinkObject = RangedAttributeSyncUtil.getBackLinkObjectInfoFromDn(this.linkedAttributeType, backLinkDn, this.objectClassVsId);
      if (backLinkObject.backLinkObjectID == null) {
         String objDomainName = this.getDomainNamefromDN(backLinkDn);
         if (objDomainName == null || objDomainName.equalsIgnoreCase("")) {
            LOGGER.fine("Cross Domain Link from unconfigured domain :::" + backLinkDn);
            return null;
         }

         this.processBackLinkObjectFromAD(backLinkObject, backLinkDn, objDomainName);
      }

      return backLinkObject;
   }

   public String getDomainNamefromDN(String distinguishedName) {
      String domainName = "";

      try {
         LdapName ldapDn = new LdapName(distinguishedName);
         List rdnslist = ldapDn.getRdns();

         int ind;
         for (ind = rdnslist.size() - 1; ind >= 0; ind--) {
            Rdn rdn = (Rdn)rdnslist.get(ind);
            if (rdn.getType().equalsIgnoreCase("dc")) {
               break;
            }
         }

         String defaultNC = ldapDn.getPrefix(ind + 1).toString();
         Hashtable domainList = DomainCache.getDefaultNamingContextVsDomainName();

         for (Object object : domainList.keySet()) {
            String defNC = (String)object;
            if (defNC.equalsIgnoreCase(defaultNC)) {
               return (String)domainList.get(defNC);
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var11);
      }

      return domainName;
   }

   protected void processBackLinkObjectFromAD(BackLinkObject backLinkObject, String backLinkDn, String domainName) throws DataAccessException, SQLException {
      backLinkObject.setGUIDAndTypeFromDn(domainName, backLinkDn);
      if (backLinkObject.backLinkObjectGUID != null) {
         boolean isNewlyAdded = Boolean.FALSE;
         Long uniqueId = ObjectUVHCache.getInstance().getUniqueId(backLinkObject.backLinkObjectGUID, backLinkObject.backLinkObjectTypeID);
         Long uniqueIdForDN = ObjectUVHCache.getInstance().getUniqueIdForDN(backLinkDn, backLinkObject.backLinkObjectTypeID);
         String tableName = this.getBaseTableNameFromObjectId(backLinkObject.backLinkObjectTypeID);
         if (uniqueId == null) {
            try {
               String uniqId = ObjectUVHCache.getInstance().getNewUniqueId(backLinkObject.backLinkObjectGUID, backLinkObject.backLinkObjectTypeID, tableName);
               uniqueId = Long.valueOf(uniqId);
               isNewlyAdded = Boolean.TRUE;
            } catch (Exception var10) {
               LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var10);
            }

            Integer var11 = this.addedRowCount;
            Integer var9 = this.addedRowCount = this.addedRowCount + 1;
            RangedAttributeSyncUtil.addRowForObjectSpeicifcTable(
               this.discoveryChangesDo, uniqueId, backLinkObject.backLinkObjectGUID, backLinkDn, tableName, this.domainId
            );
         }

         if (uniqueId != null) {
            backLinkObject.backLinkObjectID = uniqueId;
            if (uniqueIdForDN == null && isNewlyAdded) {
               ObjectUVHCache.getInstance().addDnToHash(backLinkDn, uniqueId, backLinkObject.backLinkObjectTypeID);
            }
         }
      }
   }

   protected String getBaseTableNameFromObjectId(Integer id) {
      return this.idVsBSTable.get(id);
   }

   protected void processMarkedAsDeletedRows(String deletionTempTableName, String tableName, String frontLinkColumnName, String backLinkColumnName) {
      this.processMarkedAsDeletedRows(deletionTempTableName, tableName, frontLinkColumnName, backLinkColumnName, false);
   }

   protected void processMarkedAsDeletedRows(
      String deletionTempTableName, String tableName, String frontLinkColumnName, String backLinkColumnName, boolean isPrimaryGroupLinkExists
   ) {
      try {
         String[] criteriaColumns = new String[]{frontLinkColumnName, backLinkColumnName};
         Join join = new Join(tableName, deletionTempTableName, criteriaColumns, criteriaColumns, 2);
         ArrayList<Join> joinArrayList = new ArrayList<>();
         joinArrayList.add(join);
         Criteria backLinkCriteria = null;
         if (backLinkColumnName.equalsIgnoreCase("BACKLINK_OBJECT_ID")) {
            backLinkCriteria = new Criteria(
               Column.getColumn(tableName, "BACKLINK_OBJECT_TYPE_ID"), Column.getColumn(deletionTempTableName, "BACKLINK_OBJECT_TYPE_ID"), 0
            );
         }

         QueryOptimizer queryOptimizer = new QueryOptimizer(
            tableName, joinArrayList, Arrays.asList("UNIQUE_ID"), backLinkCriteria, DBHandler.getPersistence(), QueryOptimizer.DELETE_LIMIT, true
         );

         while (queryOptimizer.hasNext()) {
            Criteria batchCrit = queryOptimizer.next();
            if (backLinkCriteria != null) {
               batchCrit = batchCrit.and(backLinkCriteria);
            }

            DeleteQuery deleteQuery = new DeleteQueryImpl(tableName);
            deleteQuery.setCriteria(batchCrit);
            deleteQuery.addJoin(join);
            DataAccess.delete(deleteQuery);
         }

         SelectQuery frontLinkSelectQuery = new SelectQueryImpl(Table.getTable(deletionTempTableName));
         frontLinkSelectQuery.addSelectColumn(Column.getColumn(deletionTempTableName, frontLinkColumnName));
         frontLinkSelectQuery.setCriteria(new Criteria(Column.getColumn(deletionTempTableName, backLinkColumnName), null, 0));
         DerivedColumn frontLinkDerivedColumn = new DerivedColumn(deletionTempTableName, frontLinkSelectQuery);
         DeleteQuery deleteQuery = new DeleteQueryImpl(tableName);
         Criteria frontLinkCriteria = new Criteria(Column.getColumn(tableName, frontLinkColumnName), frontLinkDerivedColumn, 8);
         if (isPrimaryGroupLinkExists) {
            frontLinkCriteria = frontLinkCriteria.and(new Criteria(Column.getColumn(tableName, "IS_PRIMARY_GROUP_LINK"), 0, 0));
         }

         deleteQuery.setCriteria(frontLinkCriteria);
         DataAccess.delete(deleteQuery);
         join = new Join(tableName, deletionTempTableName, new String[]{backLinkColumnName}, new String[]{backLinkColumnName}, 2);
         joinArrayList = new ArrayList<>();
         joinArrayList.add(join);
         backLinkCriteria = new Criteria(Column.getColumn(deletionTempTableName, frontLinkColumnName), null, 0);
         if (backLinkColumnName.equalsIgnoreCase("BACKLINK_OBJECT_ID")) {
            backLinkCriteria = backLinkCriteria.and(
               new Criteria(Column.getColumn(tableName, "BACKLINK_OBJECT_TYPE_ID"), Column.getColumn(deletionTempTableName, "BACKLINK_OBJECT_TYPE_ID"), 0)
            );
         }

         queryOptimizer = new QueryOptimizer(
            tableName, joinArrayList, Arrays.asList("UNIQUE_ID"), backLinkCriteria, DBHandler.getPersistence(), QueryOptimizer.DELETE_LIMIT, true
         );

         while (queryOptimizer.hasNext()) {
            Criteria batchCrit = queryOptimizer.next();
            batchCrit = batchCrit.and(backLinkCriteria);
            deleteQuery = new DeleteQueryImpl(tableName);
            deleteQuery.addJoin(join);
            deleteQuery.setCriteria(batchCrit);
            DataAccess.delete(deleteQuery);
         }

         DataAccess.dropTable(deletionTempTableName);
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var16);
      }
   }

   protected void processUpdatedRows(String tempTableName, String tableName) throws Exception {
      String[] criteriaColumns = new String[]{"FRONTLINK_OBJECT_ID", "BACKLINK_OBJECT_ID"};
      Join join = new Join(tableName, tempTableName, criteriaColumns, criteriaColumns, 2);
      Criteria criteria = new Criteria(Column.getColumn(tableName, "BACKLINK_OBJECT_TYPE_ID"), Column.getColumn(tempTableName, "BACKLINK_OBJECT_TYPE_ID"), 0);
      ArrayList<Join> joinArrayList = new ArrayList<>();
      joinArrayList.add(join);
      QueryOptimizer queryOptimizer = new QueryOptimizer(
         tableName, joinArrayList, Arrays.asList("UNIQUE_ID"), criteria, DBHandler.getPersistence(), QueryOptimizer.UPSERT_LIMIT, true
      );

      while (queryOptimizer.hasNext()) {
         Criteria batchCrit = queryOptimizer.next();
         batchCrit = batchCrit.and(criteria);
         UpdateQuery updateQuery = new UpdateQueryImpl(tableName);
         updateQuery.addJoin(join);
         updateQuery.setCriteria(batchCrit);
         updateQuery.setUpdateColumn("IS_PRIMARY_GROUP_LINK", new Column(tempTableName, "IS_PRIMARY_GROUP_LINK"));
         CommonUtil.getPersistence().update(updateQuery);
      }

      DataAccess.dropTable(tempTableName);
   }

   protected void moveDataToRangedTableFromTempTable() throws Exception {
      if (!this.isFullSync) {
         if (this.isSyncUSNType) {
            Criteria criteria = new Criteria(
               Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "BACKLINK_OBJECT_ID"), Column.getColumn(this.tempTable, "BACKLINK_OBJECT_ID"), 0
            );
            criteria = criteria.and(
               new Criteria(
                  Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "BACKLINK_OBJECT_TYPE_ID"),
                  Column.getColumn(this.tempTable, "BACKLINK_OBJECT_TYPE_ID"),
                  0
               )
            );
            criteria = criteria.or(new Criteria(Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "IS_PRIMARY_GROUP_LINK"), 0, 0));
            this.deleteFromRangedAttrBaseTable(this.linkedAttributeType.linkedAttrTableName, this.tempTable, "FRONTLINK_OBJECT_ID", criteria);
            this.deleteFromRangedAttrBaseTable(this.crossDomainlinkedAttrType.linkedAttrTableName, this.crossDomaintempTable, "FRONTLINK_OBJECT_ID", null);
         } else {
            Criteria criteria = new Criteria(
               Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "BACKLINK_OBJECT_ID"), Column.getColumn(this.tempTable, "BACKLINK_OBJECT_ID"), 0
            );
            criteria = criteria.and(
               new Criteria(
                  Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "BACKLINK_OBJECT_TYPE_ID"),
                  Column.getColumn(this.tempTable, "BACKLINK_OBJECT_TYPE_ID"),
                  0
               )
            );
            this.deleteFromRangedAttrBaseTable(this.linkedAttributeType.linkedAttrTableName, this.tempTable, "FRONTLINK_OBJECT_ID", criteria);
         }
      }

      this.insertIntoRangedAttrBaseTable(this.linkedAttributeType.linkedAttrTableName, this.tempTable, Arrays.asList(this.memberTableColumnList), null);
      this.insertIntoRangedAttrBaseTable(
         this.crossDomainlinkedAttrType.linkedAttrTableName, this.crossDomaintempTable, Arrays.asList(this.crossDomainMemberColumnList), null
      );
   }

   protected void deleteFromRangedAttrBaseTable(String tableName, String tempTable, String joinColumn, Criteria criteria) throws Exception {
      if (tableName != null && tempTable != null && joinColumn != null) {
         Join join = new Join(tableName, tempTable, new String[]{joinColumn}, new String[]{joinColumn}, 2);
         ArrayList<Join> joinList = new ArrayList<>();
         joinList.add(join);
         QueryOptimizer queryOptimizer = new QueryOptimizer(
            tableName, joinList, Arrays.asList("UNIQUE_ID"), criteria, DBHandler.getPersistence(), QueryOptimizer.DELETE_LIMIT, true
         );

         while (queryOptimizer.hasNext()) {
            DeleteQuery deleteQuery = new DeleteQueryImpl(tableName);
            deleteQuery.addJoin(join);
            Criteria batchCrit = queryOptimizer.next();
            if (criteria != null) {
               batchCrit = batchCrit.and(criteria);
            }

            deleteQuery.setCriteria(batchCrit);
            CommonUtil.getPersistence().delete(deleteQuery);
         }
      } else {
         LOGGER.log(Level.SEVERE, "table name or join column is null");
         throw new Exception("need non nullable parameter top process delete opertaiom");
      }
   }

   protected void insertIntoRangedAttrBaseTable(String tableName, String tempTable, List<String> columns, Criteria criteria) throws Exception {
      StringBuilder stringBuilder = new StringBuilder();
      stringBuilder.append("INSERT INTO ").append(tableName).append("(");
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(tempTable));
      if (criteria != null) {
         selectQuery.setCriteria(criteria);
      }

      for (int i = 0; i < columns.size(); i++) {
         if (i != 0) {
            stringBuilder.append(",");
         }

         stringBuilder.append(columns.get(i));
         selectQuery.addSelectColumn(Column.getColumn(tempTable, columns.get(i)));
      }

      String key = this.domainId + "_" + tableName;
      stringBuilder.append(" )");
      ArrayList sqlList = new ArrayList();
      QueryOptimizer queryOptimizer = new QueryOptimizer(
         tempTable, null, Arrays.asList("UNIQUE_ID"), criteria, DBHandler.getPersistence(), QueryOptimizer.UPSERT_LIMIT, true
      );

      while (queryOptimizer.hasNext()) {
         Criteria rangeCriteria = queryOptimizer.next();
         if (criteria != null) {
            rangeCriteria = rangeCriteria.and(criteria);
         }

         selectQuery.setCriteria(rangeCriteria);
         String selectSql = ObjectFactory.getInstance().getDBAdapter().getRelationalApi().getSelectSQL(selectQuery);
         StringBuilder insertStringClone = new StringBuilder(stringBuilder.toString());
         insertStringClone.append(" ").append(selectSql);
         sqlList.add(insertStringClone.toString());
         if (sqlList.size() == 4) {
            ADSyncDBDump.dbDump(key, sqlList);
            sqlList = new ArrayList();
         }
      }

      if (sqlList.size() > 0) {
         ADSyncDBDump.dbDump(key, sqlList);
      }
   }

   protected void insertIntoRangedAttrBaseTable(String tableName, String tempTable, List<String> columns, Criteria criteria, String joinColumn) throws Exception {
      StringBuilder stringBuilder = new StringBuilder();
      stringBuilder.append("INSERT INTO ").append(tableName).append("(");
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(tempTable));
      if (criteria != null) {
         selectQuery.setCriteria(criteria);
      }

      for (int i = 0; i < columns.size(); i++) {
         if (i != 0) {
            stringBuilder.append(",");
         }

         stringBuilder.append(columns.get(i));
         selectQuery.addSelectColumn(Column.getColumn(tempTable, columns.get(i)));
      }

      String key = this.domainId + "_" + tableName;
      stringBuilder.append(" )");
      Join join = new Join(tempTable, tableName, new String[]{joinColumn}, new String[]{joinColumn}, 1);
      selectQuery.addJoin(join);
      ArrayList<Join> joinList = new ArrayList<>();
      joinList.add(join);
      ArrayList sqlList = new ArrayList();
      QueryOptimizer queryOptimizer = new QueryOptimizer(
         tempTable, joinList, Arrays.asList("UNIQUE_ID"), criteria, DBHandler.getPersistence(), QueryOptimizer.UPSERT_LIMIT, true
      );

      while (queryOptimizer.hasNext()) {
         Criteria rangeCriteria = queryOptimizer.next();
         if (criteria != null) {
            rangeCriteria = rangeCriteria.and(criteria);
         }

         selectQuery.setCriteria(rangeCriteria);
         String selectSql = ObjectFactory.getInstance().getDBAdapter().getRelationalApi().getSelectSQL(selectQuery);
         StringBuilder insertStringClone = new StringBuilder(stringBuilder.toString());
         insertStringClone.append(" ").append(selectSql);
         sqlList.add(insertStringClone.toString());
         if (sqlList.size() == 4) {
            ADSyncDBDump.dbDump(key, sqlList);
            sqlList = new ArrayList();
         }
      }

      if (sqlList.size() > 0) {
         ADSyncDBDump.dbDump(key, sqlList);
      }
   }
}
