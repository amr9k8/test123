package com.manageengine.ads.fw.onpremise.adsync.dbhandler;

import com.adventnet.db.persistence.SequenceGenerator;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.internal.SequenceGeneratorRepository;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.onpremise.adsync.handler.ObjectUVHCache;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RangedAttributeSyncUtil {
   private static final Logger LOGGER = Logger.getLogger(RangedAttributeSyncUtil.class.getName());
   public static final String RANGED_ATTR_DELETION_TABLE = "ADSADLinkedAttributesDeleteInfo";
   public static final String CROSS_DOMAIN_ATTR_DELETION_TABLE = "ADSADCrossDomainAttrsDeleteInfo";

   private static void loadLinkedAttrTablesInfo() {
      try {
         DataObject linkedAttrDataObj = CommonUtil.getPersistence().get("ADSADLinkTypeVsLinkTableName", (Criteria)null);
         if (!linkedAttrDataObj.isEmpty()) {
            Iterator rows = linkedAttrDataObj.getRows("ADSADLinkTypeVsLinkTableName");

            while (rows.hasNext()) {
               Row row = (Row)rows.next();
               RangedAttributeSyncUtil.LinkTypes currentLinkType = RangedAttributeSyncUtil.LinkTypes.getLinkType((Integer)row.get("FORWARD_LINK_ID"));
               currentLinkType.setLinkName((String)row.get("FORWARD_LINK_TYPE"));
               currentLinkType.setLinkedAttrTableName((String)row.get("LINKED_ATTR_TABLE_NAME"));
            }
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var4);
      }
   }

   public static String getSyncProperty(Properties properties, String propertyName) {
      if (properties.containsKey(propertyName)) {
         ArrayList<String> list = (ArrayList<String>)properties.get(propertyName);
         if (list.size() > 0) {
            return list.get(0);
         }
      }

      return "";
   }

   public static void addRowForObjectSpeicifcTable(DataObject dataObject, Long uniqueId, String objectGUID, String dn, String baseTable, Long domainID) throws DataAccessException {
      Row row = new Row(baseTable);
      row.set("UNIQUE_ID", uniqueId);
      row.set("OBJECT_GUID", objectGUID);
      row.set("DOMAIN_ID", domainID);
      row.set("DISTINGUISHED_NAME", dn);
      dataObject.addRow(row);
   }

   public static Integer getSyncIntegerProperty(Properties properties, String propertyName) {
      Object propObject = getSingleValue(properties, propertyName);
      return propObject != null ? Integer.parseInt((String)propObject) : null;
   }

   public static Object getSingleValue(Properties properties, String propertyName) {
      ArrayList value = (ArrayList)properties.get(propertyName);
      return value != null && value.size() > 0 ? value.get(0) : null;
   }

   public static void addOrUpdateSyncProperty(Properties properties, String propertyName, String propertyValue) {
      ArrayList property = new ArrayList();
      property.add(propertyValue);
      properties.put(propertyName, property);
   }

   public static String formLinkedAttributeTableRow(
      Row row,
      String linkedAttributeTableName,
      Long frontLinkObjectID,
      Long backLinkObjectID,
      Integer backLinkObjectTypeID,
      boolean isPrimaryGroupSync,
      String backLinkObjectDN
   ) throws MetaDataException, DataAccessException {
      TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(linkedAttributeTableName);
      List<ColumnDefinition> columns = tableDef.getColumnList();
      String uniqueId = null;

      for (ColumnDefinition colDef : columns) {
         String columnName = colDef.getColumnName();
         if (colDef.getUniqueValueGeneration() != null) {
            uniqueId = generateUVHValue(colDef.getUniqueValueGeneration().getGeneratorName(), tableDef);
            if (uniqueId != null) {
               row.set(columnName, Long.valueOf(uniqueId));
            }
         } else if (columnName.equalsIgnoreCase("FRONTLINK_OBJECT_ID")) {
            row.set(columnName, frontLinkObjectID);
         } else if (columnName.equalsIgnoreCase("BACKLINK_OBJECT_ID")) {
            row.set(columnName, backLinkObjectID);
         } else if (columnName.equalsIgnoreCase("BACKLINK_OBJECT_DN")) {
            row.set(columnName, backLinkObjectDN);
         } else if (columnName.equalsIgnoreCase("BACKLINK_OBJECT_TYPE_ID")) {
            row.set(columnName, backLinkObjectTypeID);
         } else if (columnName.equalsIgnoreCase("IS_PRIMARY_GROUP_LINK")) {
            Integer primaryGroupLinkValue = isPrimaryGroupSync ? 1 : 0;
            row.set(columnName, primaryGroupLinkValue);
         }
      }

      return uniqueId;
   }

   public static String formCrossDomainAttrDeletionTableRow(Row row, Long frontLinkObjectID, String backLinkDN) throws MetaDataException, DataAccessException {
      TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName("ADSADCrossDomainAttrsDeleteInfo");
      List<ColumnDefinition> columns = tableDef.getColumnList();
      String uniqueId = null;

      for (ColumnDefinition colDef : columns) {
         String columnName = colDef.getColumnName();
         if (colDef.getUniqueValueGeneration() != null) {
            uniqueId = generateUVHValue(colDef.getUniqueValueGeneration().getGeneratorName(), tableDef);
            if (uniqueId != null) {
               row.set(columnName, Long.valueOf(uniqueId));
            }
         } else if (columnName.equalsIgnoreCase("FRONTLINK_OBJECT_ID")) {
            row.set(columnName, frontLinkObjectID);
         } else if (columnName.equalsIgnoreCase("BACKLINK_OBJECT_ID")) {
            row.set(columnName, backLinkDN);
         }
      }

      return uniqueId;
   }

   public static String formLinkedAttributeDeletionTableRow(Row row, Long frontLinkObjectID, Long backLinkObjectID, Integer backLinkObjectTypeId) throws MetaDataException, DataAccessException {
      TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName("ADSADLinkedAttributesDeleteInfo");
      List<ColumnDefinition> columns = tableDef.getColumnList();
      String uniqueId = null;

      for (ColumnDefinition colDef : columns) {
         String columnName = colDef.getColumnName();
         if (colDef.getUniqueValueGeneration() != null) {
            uniqueId = generateUVHValue(colDef.getUniqueValueGeneration().getGeneratorName(), tableDef);
            if (uniqueId != null) {
               row.set(columnName, Long.valueOf(uniqueId));
            }
         } else if (columnName.equalsIgnoreCase("FRONTLINK_OBJECT_ID")) {
            row.set(columnName, frontLinkObjectID);
         } else if (columnName.equalsIgnoreCase("BACKLINK_OBJECT_ID")) {
            row.set(columnName, backLinkObjectID);
         } else if (columnName.equalsIgnoreCase("BACKLINK_OBJECT_TYPE_ID")) {
            row.set(columnName, backLinkObjectTypeId);
         }
      }

      return uniqueId;
   }

   public static String generateUVHValue(String generatorName, TableDefinition tabDefn) throws DataAccessException {
      SequenceGenerator gen = SequenceGeneratorRepository.get(generatorName);
      if (gen == null) {
         try {
            SequenceGeneratorRepository.initGeneratorValues(tabDefn);
            gen = SequenceGeneratorRepository.get(generatorName);
         } catch (Exception var4) {
            throw new DataAccessException("Initializing the SequenceGenerator failed with exception ", var4);
         }
      }

      return gen.nextValue().toString();
   }

   public static Long getFrontLinkObjectIDFromGUID(
      RangedAttributeSyncUtil.LinkTypes linkType, Integer frontLinkObjectType, String frontLinkObjectGUID, Hashtable objectClass
   ) throws SQLException {
      Long frontLinkObjectID = null;
      switch (linkType) {
         case MEMBER:
            if (frontLinkObjectType.equals(objectClass.get("group"))) {
               Long uvhId = ObjectUVHCache.getInstance().getGroupGuidVsUVH().get(frontLinkObjectGUID);
               if (uvhId != null) {
                  frontLinkObjectID = uvhId;
               }
            }
            break;
         case MANAGER:
            if (frontLinkObjectType.equals(objectClass.get("user"))) {
               Long uvhId = ObjectUVHCache.getInstance().getUserGuidVsUVH().get(frontLinkObjectGUID);
               if (uvhId != null) {
                  frontLinkObjectID = uvhId;
               }
            } else if (frontLinkObjectType.equals(objectClass.get("contact"))) {
               Long uvhId = ObjectUVHCache.getInstance().getContactGuidVsUVH().get(frontLinkObjectGUID);
               if (uvhId != null) {
                  frontLinkObjectID = uvhId;
               }
            }
      }

      return frontLinkObjectID;
   }

   public static BackLinkObject getBackLinkObjectInfoFromGUID(RangedAttributeSyncUtil.LinkTypes linkType, String backLinkObjectGUID, Hashtable objectClass) throws SQLException {
      BackLinkObject backLinkObject = new BackLinkObject();
      if (linkType == RangedAttributeSyncUtil.LinkTypes.PRIMARY_GROUP) {
         backLinkObject.backLinkObjectID = ObjectUVHCache.getInstance().getUserGuidVsUVH().get(backLinkObjectGUID);
         backLinkObject.backLinkObjectTypeID = backLinkObject.backLinkObjectID != null ? (Integer)objectClass.get("user") : null;
         if (backLinkObject.backLinkObjectID == null) {
            backLinkObject.backLinkObjectID = ObjectUVHCache.getInstance().getComputerGuidVsUVH().get(backLinkObjectGUID);
            backLinkObject.backLinkObjectTypeID = backLinkObject.backLinkObjectID != null ? (Integer)objectClass.get("computer") : null;
         }

         if (backLinkObject.backLinkObjectID == null) {
            backLinkObject.backLinkObjectID = ObjectUVHCache.getInstance().getContactGuidVsUVH().get(backLinkObjectGUID);
            backLinkObject.backLinkObjectTypeID = backLinkObject.backLinkObjectID != null ? (Integer)objectClass.get("contact") : null;
         }
      }

      return backLinkObject;
   }

   public static BackLinkObject getBackLinkObjectInfoFromDn(RangedAttributeSyncUtil.LinkTypes linkType, String backLinkDn, Hashtable objectClass) throws SQLException {
      BackLinkObject backLinkObject = new BackLinkObject();
      switch (linkType) {
         case MEMBER:
            backLinkObject.backLinkObjectID = ObjectUVHCache.getInstance().getUserDNVsUVH().get(backLinkDn);
            backLinkObject.backLinkObjectTypeID = backLinkObject.backLinkObjectID != null ? (Integer)objectClass.get("user") : null;
            if (backLinkObject.backLinkObjectID == null) {
               backLinkObject.backLinkObjectID = ObjectUVHCache.getInstance().getComputerDNVsUVH().get(backLinkDn);
               backLinkObject.backLinkObjectTypeID = backLinkObject.backLinkObjectID != null ? (Integer)objectClass.get("computer") : null;
            }

            if (backLinkObject.backLinkObjectID == null) {
               backLinkObject.backLinkObjectID = ObjectUVHCache.getInstance().getGroupDNVsUVH().get(backLinkDn);
               backLinkObject.backLinkObjectTypeID = backLinkObject.backLinkObjectID != null ? (Integer)objectClass.get("group") : null;
            }

            if (backLinkObject.backLinkObjectID == null) {
               backLinkObject.backLinkObjectID = ObjectUVHCache.getInstance().getContactDNVsUVH().get(backLinkDn);
               backLinkObject.backLinkObjectTypeID = backLinkObject.backLinkObjectID != null ? (Integer)objectClass.get("contact") : null;
            }

            if (backLinkObject.backLinkObjectID == null) {
               backLinkObject.backLinkObjectID = ObjectUVHCache.getInstance().getOuDNVsUVH().get(backLinkDn);
               backLinkObject.backLinkObjectTypeID = backLinkObject.backLinkObjectID != null ? (Integer)objectClass.get("organizationalUnit") : null;
            }

            if (backLinkObject.backLinkObjectID == null) {
               backLinkObject.backLinkObjectID = ObjectUVHCache.getInstance().getOtherObjDNVsUVH().get(backLinkDn);
               backLinkObject.backLinkObjectTypeID = backLinkObject.backLinkObjectID != null ? (Integer)objectClass.get("other") : null;
            }
            break;
         case PRIMARY_GROUP:
            backLinkObject.backLinkObjectID = ObjectUVHCache.getInstance().getUserDNVsUVH().get(backLinkDn);
            backLinkObject.backLinkObjectTypeID = backLinkObject.backLinkObjectID != null ? (Integer)objectClass.get("user") : null;
            if (backLinkObject.backLinkObjectID == null) {
               backLinkObject.backLinkObjectID = ObjectUVHCache.getInstance().getComputerDNVsUVH().get(backLinkDn);
               backLinkObject.backLinkObjectTypeID = backLinkObject.backLinkObjectID != null ? (Integer)objectClass.get("computer") : null;
            }
            break;
         default:
            backLinkObject.backLinkObjectID = ObjectUVHCache.getInstance().getUserDNVsUVH().get(backLinkDn);
            backLinkObject.backLinkObjectTypeID = backLinkObject.backLinkObjectID != null ? (Integer)objectClass.get("user") : null;
            if (backLinkObject.backLinkObjectID == null) {
               backLinkObject.backLinkObjectID = ObjectUVHCache.getInstance().getContactDNVsUVH().get(backLinkDn);
               backLinkObject.backLinkObjectTypeID = backLinkObject.backLinkObjectID != null ? (Integer)objectClass.get("contact") : null;
            }
      }

      return backLinkObject;
   }

   public static boolean addRowForAdditionQueue(
      DataObject addtionRow,
      String linkedAttrTableName,
      String linkedAttrTempTable,
      Long frontLinkId,
      Long backLinkId,
      Integer backLinkTypeId,
      boolean isPrimaryGroupSync,
      String backLinkDN
   ) {
      try {
         Row row = new Row(linkedAttrTempTable);
         String uniqueId = formLinkedAttributeTableRow(row, linkedAttrTableName, frontLinkId, backLinkId, backLinkTypeId, isPrimaryGroupSync, backLinkDN);
         if (uniqueId != null) {
            addtionRow.addRow(row);
            return true;
         }
      } catch (DataAccessException | MetaDataException var10) {
         LOGGER.info("Exception occured in addRowForAdditionQueue()");
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var10);
      }

      return false;
   }

   public static enum LinkTypes {
      MEMBER(101),
      PRIMARY_GROUP(201),
      MANAGER(301),
      CROSS_DOMAIN_MEMBER(401);

      public int linkId;
      public String linkName;
      public String linkedAttrTableName;
      private static HashMap<Integer, RangedAttributeSyncUtil.LinkTypes> linkIdToLinkType = new HashMap<>();

      private LinkTypes(int linkId) {
         this.linkId = linkId;
      }

      public void setLinkName(String linkName) {
         this.linkName = linkName;
      }

      public void setLinkedAttrTableName(String linkedAttrTableName) {
         this.linkedAttrTableName = linkedAttrTableName;
      }

      public static RangedAttributeSyncUtil.LinkTypes getLinkType(Integer linkId) {
         return linkIdToLinkType.get(linkId);
      }

      static {
         for (RangedAttributeSyncUtil.LinkTypes linkType : values()) {
            linkIdToLinkType.put(linkType.linkId, linkType);
         }

         RangedAttributeSyncUtil.loadLinkedAttrTablesInfo();
      }
   }
}
