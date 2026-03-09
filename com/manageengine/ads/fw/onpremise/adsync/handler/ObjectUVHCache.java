package com.manageengine.ads.fw.onpremise.adsync.handler;

import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.adsync.querygenerator.QueryOptimizer;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.util.DBUtilAdapter;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ObjectUVHCache {
   private static final Logger LOGGER = Logger.getLogger(ObjectUVHCache.class.getName());
   private static ObjectUVHCache handler = null;
   private final Object syncObj;
   protected DBUtilAdapter dbAdapter;
   private final Object syncDN;
   private HashMap<String, Long> userGuidVsUVH;
   private HashMap<String, Long> groupGuidVsUVH;
   private HashMap<String, Long> computerGuidVsUVH;
   private HashMap<String, Long> contactGuidVsUVH;
   public Hashtable<Integer, String> iDVsobjectClass = new Hashtable<>();
   private HashMap<String, Long> ouGuidVsUVH;
   private HashMap<String, Long> otherObjGuidVsUVH;
   private HashMap<String, Long> userDNVsUVH;
   private HashMap<String, Long> groupDNVsUVH;
   private HashMap<String, Long> computerDNVsUVH;
   private HashMap<String, Long> contactDNVsUVH;
   private HashMap<String, Long> ouDNVsUVH;
   private HashMap<String, Long> otherObjDNVsUVH;
   private HashMap<Long, Long> objectUVHVsPrimaryGroupUVH;

   public static ObjectUVHCache getInstance() throws SQLException {
      if (handler == null) {
         synchronized (ObjectUVHCache.class) {
            if (handler == null) {
               handler = new ObjectUVHCache();
            }
         }
      }

      return handler;
   }

   public static void reInitObjectCache() throws SQLException {
      handler = new ObjectUVHCache();
   }

   private ObjectUVHCache() throws SQLException {
      this.userGuidVsUVH = new HashMap<>();
      this.groupGuidVsUVH = new HashMap<>();
      this.computerGuidVsUVH = new HashMap<>();
      this.contactGuidVsUVH = new HashMap<>();
      this.ouGuidVsUVH = new HashMap<>();
      this.otherObjGuidVsUVH = new HashMap<>();
      this.userDNVsUVH = new HashMap<>();
      this.groupDNVsUVH = new HashMap<>();
      this.computerDNVsUVH = new HashMap<>();
      this.contactDNVsUVH = new HashMap<>();
      this.ouDNVsUVH = new HashMap<>();
      this.otherObjDNVsUVH = new HashMap<>();
      this.objectUVHVsPrimaryGroupUVH = new HashMap<>();
      this.syncObj = new Object();
      this.syncDN = new Object();

      try {
         this.dbAdapter = (DBUtilAdapter)ObjectFactory.getInstance().getInstance("DBUTIL_IMPL_CLASS");
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var4);
      }

      synchronized (this.syncObj) {
         this.init();
      }
   }

   public void init() throws SQLException {
      try {
         this.getADObjectDetails("ADSADUserGeneralDetails", this.userGuidVsUVH, this.userDNVsUVH);
         this.getADObjectDetails("ADSADComputerGeneralDetails", this.computerGuidVsUVH, this.computerDNVsUVH);
         this.getADObjectDetails("ADSADGroupGeneralDetails", this.groupGuidVsUVH, this.groupDNVsUVH);
         this.getADObjectDetails("ADSADContactGeneralDetails", this.contactGuidVsUVH, this.contactDNVsUVH);
         this.getADObjectDetails("ADSADOUGeneralDetails", this.ouGuidVsUVH, this.ouDNVsUVH);
         this.getADObjectDetails("ADSADOtherObjectGeneralDetails", this.otherObjGuidVsUVH, this.otherObjDNVsUVH);
         this.getADSObjects();
         this.getObjectUVHvsPrimaryGroupUVHfromDB();
         this.getADDetailsFromNonAdsTable();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var2);
      }
   }

   private void getADDetailsFromNonAdsTable() {
      try {
         Table table = Table.getTable("ADSADObjects");
         SelectQuery selectQuery = new SelectQueryImpl(table);
         selectQuery.addSelectColumn(Column.getColumn("ADSADObjects", "*"));
         Criteria c = new Criteria(
            Column.getColumn("ADSADObjects", "BASE_TABLE_NAME"),
            new String[]{
               "ADSADUserGeneralDetails",
               "ADSADComputerGeneralDetails",
               "ADSADOUGeneralDetails",
               "ADSADGroupGeneralDetails",
               "ADSADContactGeneralDetails",
               "ADSADOtherObjectGeneralDetails"
            },
            9
         );
         selectQuery.setCriteria(c);
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         Iterator iterator = dataObject.getRows("ADSADObjects");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String baseTable = row.get("BASE_TABLE_NAME").toString();
            SelectQuery query = new SelectQueryImpl(Table.getTable(baseTable));
            query.addSelectColumn(Column.getColumn(baseTable, "OBJECT_GUID"));
            TableDefinition tb = MetaDataUtil.getTableDefinitionByName(baseTable);
            if (tb.hasColumn("UNIQUE_ID")) {
               query.addSelectColumn(Column.getColumn(baseTable, "UNIQUE_ID"));
               if (tb.hasColumn("DISTINGUISHED_NAME")) {
                  query.addSelectColumn(Column.getColumn(baseTable, "DISTINGUISHED_NAME"));
               }

               QueryOptimizer queryOptimizer = new QueryOptimizer(
                  baseTable, null, Arrays.asList("UNIQUE_ID"), null, DBHandler.getPersistence(), QueryOptimizer.READ_LIMIT, true
               );

               while (queryOptimizer.hasNext()) {
                  Criteria rangeCrit = queryOptimizer.next();
                  query.setCriteria(rangeCrit);
                  DataObject tableObject = CommonUtil.getPersistence().get(query);
                  Iterator tableRows = tableObject.getRows(baseTable);

                  while (tableRows.hasNext()) {
                     Row tableRow = (Row)tableRows.next();
                     Long uniqueId = Long.valueOf(tableRow.get("UNIQUE_ID").toString());
                     String objectGuid = tableRow.get("OBJECT_GUID").toString();
                     if (tb.hasColumn("DISTINGUISHED_NAME")) {
                        String distinguishName = (String)row.get("DISTINGUISHED_NAME");
                        if (distinguishName != null) {
                           this.otherObjDNVsUVH.put(distinguishName, uniqueId);
                        }
                     }

                     this.otherObjGuidVsUVH.put(objectGuid, uniqueId);
                  }
               }
            }
         }
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var18);
      }
   }

   private void getADSObjects() {
      try {
         DataObject obj = CommonUtil.getPersistence().get("ADSADObjects", new Criteria(Column.getColumn("ADSADObjects", "OBJECT_CLASS"), "", 1));
         Iterator iterator = obj.getRows("ADSADObjects");

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String objectClass = (String)row.get("OBJECT_CLASS");
            Integer objectId = (Integer)row.get("OBJECT_ID");
            this.iDVsobjectClass.put(objectId, objectClass);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var6);
      }
   }

   private void getObjectUVHvsPrimaryGroupUVHfromDB() {
      try {
         Table table = Table.getTable("ADSADLinkedAttrMemberDetails");
         SelectQuery selectQuery = new SelectQueryImpl(table);
         selectQuery.addSelectColumn(Column.getColumn("ADSADLinkedAttrMemberDetails", "FRONTLINK_OBJECT_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSADLinkedAttrMemberDetails", "UNIQUE_ID"));
         selectQuery.addSelectColumn(Column.getColumn("ADSADLinkedAttrMemberDetails", "BACKLINK_OBJECT_ID"));
         Criteria primarGroupCrit = new Criteria(Column.getColumn("ADSADLinkedAttrMemberDetails", "IS_PRIMARY_GROUP_LINK"), 1, 0);
         QueryOptimizer queryOptimizer = new QueryOptimizer(
            "ADSADLinkedAttrMemberDetails", null, Arrays.asList("UNIQUE_ID"), primarGroupCrit, DBHandler.getPersistence(), QueryOptimizer.READ_LIMIT, true
         );

         while (queryOptimizer.hasNext()) {
            Criteria criteria = queryOptimizer.next();
            criteria = criteria.and(primarGroupCrit);
            selectQuery.setCriteria(criteria);
            DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
            Iterator it = dataObject.getRows("ADSADLinkedAttrMemberDetails");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Long primaryGroupUVHId = Long.getLong(row.get("FRONTLINK_OBJECT_ID").toString());
               Long objectUVHId = Long.getLong(row.get("BACKLINK_OBJECT_ID").toString());
               this.objectUVHVsPrimaryGroupUVH.put(objectUVHId, primaryGroupUVHId);
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var11);
      }
   }

   private void getADObjectDetails(String tableName, HashMap<String, Long> guidVsUVH, HashMap<String, Long> dnVsUVH) throws Exception {
      Table table = Table.getTable(tableName);
      SelectQuery selectQuery = new SelectQueryImpl(table);
      selectQuery.addSelectColumn(Column.getColumn(tableName, "OBJECT_GUID"));
      selectQuery.addSelectColumn(Column.getColumn(tableName, "UNIQUE_ID"));
      selectQuery.addSelectColumn(Column.getColumn(tableName, "DISTINGUISHED_NAME"));
      QueryOptimizer queryOptimizer = new QueryOptimizer(
         tableName, null, Arrays.asList("UNIQUE_ID"), null, DBHandler.getPersistence(), QueryOptimizer.READ_LIMIT, true
      );

      while (queryOptimizer.hasNext()) {
         Criteria criteria = queryOptimizer.next();
         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         Iterator iterator = dataObject.getRows(tableName);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            Long uniqueId = Long.valueOf(row.get("UNIQUE_ID").toString());
            String objectGuid = row.get("OBJECT_GUID").toString();
            String distinguishName = (String)row.get("DISTINGUISHED_NAME");
            guidVsUVH.put(objectGuid, uniqueId);
            if (distinguishName != null) {
               dnVsUVH.put(distinguishName, uniqueId);
            }
         }
      }
   }

   public HashMap<Long, Long> getObjectUVHVsPrimaryGroupUVH() {
      return this.objectUVHVsPrimaryGroupUVH;
   }

   public HashMap<String, Long> getUserGuidVsUVH() {
      return this.userGuidVsUVH;
   }

   public HashMap<String, Long> getGroupGuidVsUVH() {
      return this.groupGuidVsUVH;
   }

   public HashMap<String, Long> getComputerGuidVsUVH() {
      return this.computerGuidVsUVH;
   }

   public HashMap<String, Long> getContactGuidVsUVH() {
      return this.contactGuidVsUVH;
   }

   public HashMap<String, Long> getOUGuidVsUVH() {
      return this.ouGuidVsUVH;
   }

   public HashMap<String, Long> getOtherObjGuidVsUVH() {
      return this.otherObjGuidVsUVH;
   }

   public HashMap<String, Long> getUserDNVsUVH() {
      return this.userDNVsUVH;
   }

   public HashMap<String, Long> getGroupDNVsUVH() {
      return this.groupDNVsUVH;
   }

   public HashMap<String, Long> getComputerDNVsUVH() {
      return this.computerDNVsUVH;
   }

   public HashMap<String, Long> getContactDNVsUVH() {
      return this.contactDNVsUVH;
   }

   public HashMap<String, Long> getOuDNVsUVH() {
      return this.ouDNVsUVH;
   }

   public HashMap<String, Long> getOtherObjDNVsUVH() {
      return this.otherObjDNVsUVH;
   }

   public HashMap<String, Long> getGuidVsUVH(Integer objectTypeId) {
      String obj = this.iDVsobjectClass.get(objectTypeId);
      switch (obj) {
         case "user":
            return this.userGuidVsUVH;
         case "group":
            return this.groupGuidVsUVH;
         case "computer":
            return this.computerGuidVsUVH;
         case "contact":
            return this.contactGuidVsUVH;
         case "organizationalUnit":
            return this.ouGuidVsUVH;
         default:
            return this.otherObjGuidVsUVH;
      }
   }

   public String getNewUniqueId(String guid, Integer objectTypeID, String table) throws Exception {
      synchronized (this.syncObj) {
         HashMap<String, Long> guidVsUVH = this.getGuidVsUVH(objectTypeID);
         Long currentUniqueId = guidVsUVH.get(guid);
         String uniqueId;
         if (currentUniqueId == null) {
            uniqueId = this.dbAdapter.generateUniqueId(table, "UNIQUE_ID").toString();
            this.addGuidToHash(uniqueId, guid, objectTypeID);
         } else {
            uniqueId = currentUniqueId.toString();
         }

         return uniqueId;
      }
   }

   private void addGuidToHash(String uniqueId, String guid, Integer objectTypeId) {
      String obj = this.iDVsobjectClass.get(objectTypeId);
      synchronized (this.syncObj) {
         switch (obj) {
            case "user":
               this.userGuidVsUVH.put(guid, Long.valueOf(uniqueId));
               break;
            case "group":
               this.groupGuidVsUVH.put(guid, Long.valueOf(uniqueId));
               break;
            case "computer":
               this.computerGuidVsUVH.put(guid, Long.valueOf(uniqueId));
               break;
            case "contact":
               this.contactGuidVsUVH.put(guid, Long.valueOf(uniqueId));
               break;
            case "organizationalUnit":
               this.ouGuidVsUVH.put(guid, Long.valueOf(uniqueId));
               break;
            default:
               this.otherObjGuidVsUVH.put(guid, Long.valueOf(uniqueId));
         }
      }
   }

   public void addDnToHash(String dn, Long uvhId, Integer objectTypeId) {
      String obj = this.iDVsobjectClass.get(objectTypeId);
      synchronized (this.syncDN) {
         switch (obj) {
            case "user":
               this.userDNVsUVH.put(dn, uvhId);
               break;
            case "group":
               this.groupDNVsUVH.put(dn, uvhId);
               break;
            case "computer":
               this.computerDNVsUVH.put(dn, uvhId);
               break;
            case "contact":
               this.contactDNVsUVH.put(dn, uvhId);
               break;
            case "organizationalUnit":
               this.ouDNVsUVH.put(dn, uvhId);
               break;
            default:
               this.otherObjDNVsUVH.put(dn, uvhId);
         }
      }
   }

   public void setObjectUVHVsPrimaryGroupUVH(Long objectUVHId, Long primaryGroupUVHId) {
      this.objectUVHVsPrimaryGroupUVH.put(objectUVHId, primaryGroupUVHId);
   }

   public Long getUniqueId(String guid) {
      if (this.userGuidVsUVH.get(guid) != null) {
         return this.userGuidVsUVH.get(guid);
      } else if (this.groupGuidVsUVH.get(guid) != null) {
         return this.groupGuidVsUVH.get(guid);
      } else if (this.computerGuidVsUVH.get(guid) != null) {
         return this.computerGuidVsUVH.get(guid);
      } else if (this.contactGuidVsUVH.get(guid) != null) {
         return this.contactGuidVsUVH.get(guid);
      } else if (this.ouGuidVsUVH.get(guid) != null) {
         return this.ouGuidVsUVH.get(guid);
      } else {
         return this.otherObjGuidVsUVH.get(guid) != null ? this.otherObjGuidVsUVH.get(guid) : null;
      }
   }

   public Long getUniqueId(String guid, Integer objectTypeId) {
      String obj = this.iDVsobjectClass.get(objectTypeId);
      switch (obj) {
         case "user":
            return this.userGuidVsUVH.get(guid);
         case "group":
            return this.groupGuidVsUVH.get(guid);
         case "computer":
            return this.computerGuidVsUVH.get(guid);
         case "contact":
            return this.contactGuidVsUVH.get(guid);
         case "organizationalUnit":
            return this.ouGuidVsUVH.get(guid);
         default:
            return this.otherObjGuidVsUVH.get(guid);
      }
   }

   public Long getUniqueIdForDN(String dn, Integer objectTypeId) {
      String obj = this.iDVsobjectClass.get(objectTypeId);
      switch (obj) {
         case "user":
            return this.userDNVsUVH.get(dn);
         case "group":
            return this.groupDNVsUVH.get(dn);
         case "computer":
            return this.computerDNVsUVH.get(dn);
         case "contact":
            return this.contactDNVsUVH.get(dn);
         case "organizationalUnit":
            return this.ouDNVsUVH.get(dn);
         default:
            return this.otherObjDNVsUVH.get(dn);
      }
   }

   public Boolean removeDN(Integer objectTypeId, Long uvh) {
      synchronized (this.syncDN) {
         String obj = this.iDVsobjectClass.get(objectTypeId);
         switch (obj) {
            case "user":
               return this.userDNVsUVH.values().remove(uvh);
            case "group":
               return this.groupDNVsUVH.values().remove(uvh);
            case "computer":
               return this.computerDNVsUVH.values().remove(uvh);
            case "contact":
               return this.contactDNVsUVH.values().remove(uvh);
            case "organizationalUnit":
               return this.ouDNVsUVH.values().remove(uvh);
            default:
               return this.otherObjDNVsUVH.values().remove(uvh);
         }
      }
   }

   public Boolean hasDN(Integer objectTypeId, Long uvh) {
      String obj = this.iDVsobjectClass.get(objectTypeId);
      switch (obj) {
         case "user":
            return this.userDNVsUVH.containsValue(uvh);
         case "group":
            return this.groupDNVsUVH.containsValue(uvh);
         case "computer":
            return this.computerDNVsUVH.containsValue(uvh);
         case "contact":
            return this.contactDNVsUVH.containsValue(uvh);
         case "organizationalUnit":
            return this.ouDNVsUVH.containsValue(uvh);
         default:
            return this.otherObjDNVsUVH.containsValue(uvh);
      }
   }
}
