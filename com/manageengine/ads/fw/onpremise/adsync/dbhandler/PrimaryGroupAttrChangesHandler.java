package com.manageengine.ads.fw.onpremise.adsync.dbhandler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.adsync.dbhandler.ADSyncDBDump;
import com.manageengine.ads.fw.common.adsync.querygenerator.QueryOptimizer;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.onpremise.adsync.handler.ObjectUVHCache;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class PrimaryGroupAttrChangesHandler extends RangedAttributeChangesHandler {
   private static final Logger LOGGER = Logger.getLogger(PrimaryGroupAttrChangesHandler.class.getName());
   private HashMap<Integer, HashMap<String, String>> ridVsObjectId = new HashMap<>();
   protected ArrayList updateRows = new ArrayList();
   protected Integer updateCount = 0;

   public PrimaryGroupAttrChangesHandler(String tableName, String syncProfile, Long domainID, HashMap<String, Boolean> othDet) throws Exception {
      super(syncProfile, domainID, othDet);
      this.getOtherInfo();
   }

   @Override
   public void addToTempTable(String guid, JSONObject changesRow, boolean isDeleted) {
      try {
         this.upsertRow(guid, changesRow);
         if (this.addedRowCount >= 2000) {
            this.flushDiscoveryChanges();
            this.addedRowCount = 0;
         }

         if (this.additionCount > 2000) {
            this.flushAdditionChanges();
         }

         if (this.updateCount > 2000) {
            ADSyncDBDump.update(this.updateRows);
            this.updateRows = new ArrayList();
            this.updateCount = 0;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var5);
      }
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

   @Override
   protected void cleanUp() throws SQLException, DataAccessException {
      DataAccess.dropTable(this.tempTable);
   }

   private void processAdditions() throws Exception {
      this.flushDiscoveryChanges();
      ADSyncDBDump.update(this.updateRows);
      CommonUtil.getPersistence().add(this.addtionRows);
   }

   private void handleUpdates() throws Exception {
      this.moveDataToRangedTableFromTempTable();
      this.processMarkedAsDeletedRows(
         this.linkedAttrDeletionTempTableName, RangedAttributeSyncUtil.LinkTypes.MEMBER.linkedAttrTableName, "FRONTLINK_OBJECT_ID", "BACKLINK_OBJECT_ID"
      );
   }

   private void getOtherInfo() throws Exception {
      this.linkedAttributeType = RangedAttributeSyncUtil.LinkTypes.PRIMARY_GROUP;
      this.linkedAttrDeletionTempTableName = this.createTempTable("ADSADLinkedAttributesDeleteInfo");
      this.tempTable = this.createTempTable(this.linkedAttributeType.linkedAttrTableName);

      try {
         this.fillRidVsObjectIds();
      } catch (Exception var2) {
         LOGGER.severe("Exception in PrimaryGroupRangedAttrImpl - setProperties()");
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var2);
      }
   }

   private void fillRidVsObjectIds() throws Exception {
      Table table = Table.getTable("ADSADGroupGeneralDetails");
      SelectQuery selectQuery = new SelectQueryImpl(table);
      selectQuery.addSelectColumn(Column.getColumn("ADSADGroupGeneralDetails", "SID_STRING"));
      selectQuery.addSelectColumn(Column.getColumn("ADSADGroupGeneralDetails", "OBJECT_GUID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSADGroupGeneralDetails", "GROUP_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSADGroupGeneralDetails", "UNIQUE_ID"));
      QueryOptimizer queryOptimizer = new QueryOptimizer(
         "ADSADGroupGeneralDetails", null, Arrays.asList("UNIQUE_ID"), null, DBHandler.getPersistence(), QueryOptimizer.READ_LIMIT, true
      );

      while (queryOptimizer.hasNext()) {
         Criteria criteria = queryOptimizer.next();
         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         Iterator iterator = dataObject.getRows("ADSADGroupGeneralDetails");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String groupUVHId = row.get("UNIQUE_ID").toString();
            if (groupUVHId != null && row.get("GROUP_NAME") != null && row.get("SID_STRING") != null) {
               HashMap<String, String> hash = new HashMap<>();
               hash.put("UNIQUE_ID", groupUVHId);
               hash.put("GROUP_NAME", (String)row.get("GROUP_NAME"));
               String rid = (String)row.get("SID_STRING");
               int index = rid.lastIndexOf("-");
               rid = rid.substring(index + 1);
               this.ridVsObjectId.put(Integer.valueOf(rid), hash);
            }
         }
      }
   }

   private void upsertRow(String guid, JSONObject changesRow) {
      String backLinkObjectGUID = "{" + guid + "}";
      backLinkObjectGUID = backLinkObjectGUID.toUpperCase();
      Properties prop = JSONUtil.getPropFromJson(changesRow);
      RangedAttributeSyncUtil.addOrUpdateSyncProperty(prop, "objectGUID", backLinkObjectGUID);
      String backLinkDn = RangedAttributeSyncUtil.getSyncProperty(prop, "distinguishedName");
      String objDomainName = this.getDomainNamefromDN(backLinkDn);

      try {
         BackLinkObject backLinkObject = RangedAttributeSyncUtil.getBackLinkObjectInfoFromGUID(
            this.linkedAttributeType, backLinkObjectGUID, this.objectClassVsId
         );
         if (backLinkObject.backLinkObjectID == null) {
            this.processBackLinkObjectFromAD(backLinkObject, backLinkDn, objDomainName);
         }

         if (backLinkObject.backLinkObjectID != null && RangedAttributeSyncUtil.getSyncProperty(prop, "isDeleted").equalsIgnoreCase("1")) {
            this.addRowForDeletionQueue(null, backLinkObject.backLinkObjectID, backLinkObject.backLinkObjectTypeID);
            return;
         }

         Integer primaryGroupId = RangedAttributeSyncUtil.getSyncIntegerProperty(prop, "primaryGroupID");
         if (primaryGroupId == null) {
            LOGGER.severe("Received empty Primary group ID.. so can not proceed...:" + prop);
            return;
         }

         HashMap<String, String> hash = this.ridVsObjectId.get(primaryGroupId);
         if (hash == null) {
            LOGGER.severe("Group uvhID for corresponding rid_string is not found :: " + prop);
            return;
         }

         Long frontLinkObjectId = Long.valueOf(hash.get("UNIQUE_ID"));
         if (backLinkObject.backLinkObjectID != null) {
            this.addRowForAdditionQueue(
               this.linkedAttributeType.linkedAttrTableName,
               this.tempTable,
               frontLinkObjectId,
               backLinkObject.backLinkObjectID,
               backLinkObject.backLinkObjectTypeID,
               true
            );
            this.updateBaseTableDetails(hash.get("GROUP_NAME"), backLinkObject);
            ObjectUVHCache.getInstance().setObjectUVHVsPrimaryGroupUVH(backLinkObject.backLinkObjectID, frontLinkObjectId);
         }
      } catch (Exception var11) {
         LOGGER.severe("Exception in PrimaryGroupRangedAttrImpl - addRow() for :: " + prop);
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var11);
      }
   }

   private void updateBaseTableDetails(String primaryGroup, BackLinkObject backLinkObject) {
      try {
         String objectSpecificTableName = this.idVsBSTable.get(backLinkObject.backLinkObjectTypeID);
         if (objectSpecificTableName != null) {
            String objectType = this.iDVsobjectClass.get(backLinkObject.backLinkObjectTypeID);
            if (objectType == null || !objectType.equalsIgnoreCase("user") && !objectType.equalsIgnoreCase("computer")) {
               return;
            }
         }

         if (objectSpecificTableName != null) {
            UpdateQuery updateQuery = new UpdateQueryImpl(objectSpecificTableName);
            Criteria criteria = new Criteria(Column.getColumn(objectSpecificTableName, "UNIQUE_ID"), backLinkObject.backLinkObjectID, 0);
            updateQuery.setCriteria(criteria);
            if (primaryGroup != null) {
               updateQuery.setUpdateColumn("PRIMARY_GROUP_ID", primaryGroup);
            }

            this.updateRows.add(updateQuery);
            Integer var6 = this.updateCount;
            Integer var7 = this.updateCount = this.updateCount + 1;
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var8);
      }
   }

   @Override
   protected void moveDataToRangedTableFromTempTable() throws Exception {
      if (!this.isFullSync) {
         if (this.isSyncUSNType) {
            Criteria criteria = new Criteria(Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "IS_PRIMARY_GROUP_LINK"), 1, 0);
            criteria = criteria.or(
               new Criteria(
                  Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "FRONTLINK_OBJECT_ID"),
                  Column.getColumn(this.tempTable, "FRONTLINK_OBJECT_ID"),
                  0
               )
            );
            criteria = criteria.and(
               new Criteria(
                  Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "BACKLINK_OBJECT_TYPE_ID"),
                  Column.getColumn(this.tempTable, "BACKLINK_OBJECT_TYPE_ID"),
                  0
               )
            );
            this.deleteFromRangedAttrBaseTable(this.linkedAttributeType.linkedAttrTableName, this.tempTable, "BACKLINK_OBJECT_ID", criteria);
         } else {
            Criteria criteria = new Criteria(
               Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "FRONTLINK_OBJECT_ID"),
               Column.getColumn(this.tempTable, "FRONTLINK_OBJECT_ID"),
               0
            );
            criteria = criteria.and(
               new Criteria(
                  Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "BACKLINK_OBJECT_TYPE_ID"),
                  Column.getColumn(this.tempTable, "BACKLINK_OBJECT_TYPE_ID"),
                  0
               )
            );
            this.deleteFromRangedAttrBaseTable(this.linkedAttributeType.linkedAttrTableName, this.tempTable, "BACKLINK_OBJECT_ID", criteria);
         }
      }

      this.insertIntoRangedAttrBaseTable(this.linkedAttributeType.linkedAttrTableName, this.tempTable, Arrays.asList(this.memberTableColumnList), null);
   }
}
