package com.manageengine.ads.fw.onpremise.adsync.dbhandler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.adsync.dbhandler.ADSyncDBDump;
import com.manageengine.ads.fw.common.adsync.querygenerator.QueryOptimizer;
import com.manageengine.ads.fw.common.adsync.util.AttributeChangesUtil;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.onpremise.adsync.handler.ObjectUVHCache;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ManagerAttrChangesHandler extends RangedAttributeChangesHandler {
   private static final Logger LOGGER = Logger.getLogger(ManagerAttrChangesHandler.class.getName());
   private String baseTableNameStr;
   protected ArrayList updateRows = new ArrayList();
   protected Integer updateCount = 0;
   protected String[] managerTableColList = new String[]{
      "UNIQUE_ID", "FRONTLINK_OBJECT_ID", "BACKLINK_OBJECT_ID", "BACKLINK_OBJECT_TYPE_ID", "FRONTLINK_OBJECT_TYPE_ID"
   };

   public ManagerAttrChangesHandler(String tableName, String syncProfile, Long domainID, HashMap<String, Boolean> othDet) throws Exception {
      super(tableName, syncProfile, domainID, othDet);
      this.getOtherInfo();
   }

   private void getOtherInfo() throws DataAccessException {
      this.baseTableNameStr = this.getBaseTableNameFromObjectId(this.frontLinkObjectTypeID);
   }

   @Override
   public void handleChanges() {
      try {
         this.processAdditions();
         this.moveDataToRangedTableFromTempTable();
         this.handleUpdates();
         this.cleanUp();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var2);
      }
   }

   private void processAdditions() throws Exception {
      this.flushDiscoveryChanges();
      ADSyncDBDump.update(this.updateRows);
      CommonUtil.getPersistence().add(this.addtionRows);
      this.updateFrontLinkType();
   }

   private void updateFrontLinkType() throws Exception {
      QueryOptimizer queryOptimizer = new QueryOptimizer(
         this.tempTable, null, Arrays.asList("UNIQUE_ID"), null, DBHandler.getPersistence(), QueryOptimizer.UPSERT_LIMIT, true
      );

      while (queryOptimizer.hasNext()) {
         Criteria criteria = queryOptimizer.next();
         UpdateQuery updateQuery = new UpdateQueryImpl(this.tempTable);
         updateQuery.setCriteria(criteria);
         updateQuery.setUpdateColumn("FRONTLINK_OBJECT_TYPE_ID", this.frontLinkObjectTypeID);
         CommonUtil.getPersistence().update(updateQuery);
      }
   }

   @Override
   protected void cleanUp() throws SQLException, DataAccessException {
      DataAccess.dropTable(this.tempTable);
   }

   private void handleUpdates() {
      this.processMarkedAsDeletedRows(
         this.linkedAttrDeletionTempTableName, this.linkedAttributeType.linkedAttrTableName, "FRONTLINK_OBJECT_ID", "BACKLINK_OBJECT_ID"
      );
   }

   @Override
   public void addToTempTable(String guid, JSONObject changesRow, boolean isDeleted) {
      try {
         this.upsertRow(guid, changesRow);
         if (this.addedRowCount >= this.batchSize) {
            this.flushDiscoveryChanges();
            this.addedRowCount = 0;
         }

         if (this.additionCount > this.batchSize) {
            this.flushAdditionChanges();
            this.additionCount = 0;
         }

         if (this.updateCount > this.batchSize) {
            ADSyncDBDump.update(this.updateRows);
            this.updateRows = new ArrayList();
            this.updateCount = 0;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var5);
      }
   }

   private Row upsertRow(String guid, JSONObject changesRow) {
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

         this.updateBaseTableDetails(prop);
         if (RangedAttributeSyncUtil.getSyncProperty(prop, "isDeleted").equalsIgnoreCase("1")) {
            this.processFrontLinkDeletion(frontLinkObjectID);
            this.addRowForDeletionQueue(null, frontLinkObjectID, this.frontLinkObjectTypeID);
         } else if (prop.containsKey(this.linkedAttributeType.linkName)) {
            ArrayList<String> managerDN = (ArrayList<String>)prop.get(this.linkedAttributeType.linkName);
            if (managerDN.size() == 0) {
               this.processFrontLinkDeletion(frontLinkObjectID);
            } else {
               this.processLinksForAddition(frontLinkObjectID, managerDN);
            }
         } else if (this.isSyncUSNType) {
            this.processFrontLinkDeletion(frontLinkObjectID);
         }
      } catch (Exception var10) {
         LOGGER.severe("Exception in RangedAttributeSyncImpl - addRow() for :: " + prop);
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var10);
      }

      return null;
   }

   private void updateBaseTableDetails(Properties prop) {
      try {
         String objectGUID = RangedAttributeSyncUtil.getSyncProperty(prop, "objectGUID");
         Long uvhID = RangedAttributeSyncUtil.getFrontLinkObjectIDFromGUID(
            this.linkedAttributeType, this.frontLinkObjectTypeID, objectGUID, this.objectClassVsId
         );
         String managerDN = null;
         String manager = null;
         if (prop.containsKey(this.linkedAttributeType.linkName)) {
            ArrayList<String> managerDNList = (ArrayList<String>)prop.get(this.linkedAttributeType.linkName);
            if (managerDNList.size() > 0) {
               managerDN = managerDNList.get(0);
               manager = AttributeChangesUtil.getNameFromDN(managerDNList.get(0));
            } else {
               managerDN = "-";
               manager = "-";
            }
         }

         if (managerDN != null) {
            UpdateQuery updateQuery = new UpdateQueryImpl(this.baseTableNameStr);
            Criteria criteria = new Criteria(Column.getColumn(this.baseTableNameStr, "UNIQUE_ID"), uvhID, 0);
            updateQuery.setCriteria(criteria);
            updateQuery.setUpdateColumn("MANAGER", manager);
            updateQuery.setUpdateColumn("MANAGER_DN", managerDN);
            this.updateRows.add(updateQuery);
            Integer var8 = this.updateCount;
            Integer var9 = this.updateCount = this.updateCount + 1;
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var10);
      }
   }

   @Override
   protected void moveDataToRangedTableFromTempTable() throws Exception {
      if (!this.isFullSync) {
         Criteria criteria = new Criteria(
            Column.getColumn(this.tempTable, "BACKLINK_OBJECT_ID"), Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "BACKLINK_OBJECT_ID"), 1
         );
         criteria = criteria.and(
            new Criteria(
               Column.getColumn(this.tempTable, "FRONTLINK_OBJECT_TYPE_ID"),
               Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "FRONTLINK_OBJECT_TYPE_ID"),
               0
            )
         );
         this.deleteFromRangedAttrBaseTable(this.linkedAttributeType.linkedAttrTableName, this.tempTable, "FRONTLINK_OBJECT_ID", criteria);
      }

      Criteria criteria = new Criteria(
         Column.getColumn(this.tempTable, "BACKLINK_OBJECT_ID"), Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "BACKLINK_OBJECT_ID"), 1
      );
      criteria = criteria.or(Column.getColumn(this.linkedAttributeType.linkedAttrTableName, "BACKLINK_OBJECT_ID"), null, 0);
      this.insertIntoRangedAttrBaseTable(
         this.linkedAttributeType.linkedAttrTableName, this.tempTable, Arrays.asList(this.managerTableColList), criteria, "FRONTLINK_OBJECT_ID"
      );
   }
}
