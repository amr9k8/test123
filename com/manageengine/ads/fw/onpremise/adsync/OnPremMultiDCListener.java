package com.manageengine.ads.fw.onpremise.adsync;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.adsync.ADSyncInterface;
import com.manageengine.ads.fw.common.adsync.util.ADSyncUtil;
import com.manageengine.ads.fw.common.domain.ADSDomainHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.onpremise.adsync.dbhandler.ADSyncMultiDCResultProcessor;
import com.manageengine.ads.fw.onpremise.adsync.dbhandler.MultiDCSyncImpl;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class OnPremMultiDCListener implements ADSyncInterface {
   protected static Logger logger = Logger.getLogger(OnPremMultiDCListener.class.getName());
   protected String domainName = null;
   protected Long domainId;
   protected String baseTableName = null;
   protected String syncType = null;
   protected String objectType = null;
   protected Hashtable otherPropertiesHash = null;
   protected ArrayList adAttributeList = null;
   protected boolean isFullSync = false;
   protected boolean isCompleted = false;
   protected MultiDCSyncImpl adsync = null;
   private String tableName = null;

   public void addRow(Properties prop) {
      JSONObject property = ADSyncUtil.getJSON(prop);
      this.adsync.addToTempTable(ADSyncUtil.getGuid(prop, "objectGUID").toString(), property, prop.containsKey("isDeleted"));
   }

   public String getTableName() {
      return this.tableName;
   }

   public void setOtherProperties(Hashtable otherPropertiesHash) {
      this.otherPropertiesHash = otherPropertiesHash;
   }

   public String createMultiDCTable(String dcName) {
      try {
         if (this.tableName == null) {
            DataObject dataObject = CommonUtil.getPersistence()
               .get(ADSDomainHandler.tableDCName, new Criteria(new Column(ADSDomainHandler.tableDCName, "DOMAIN_CONTROLLER_NAME"), dcName, 0));
            Row row = dataObject.getFirstRow(ADSDomainHandler.tableDCName);
            Long dcID = (Long)row.get("DOMAIN_CONTROLLER_ID");
            this.tableName = "MULTI_DC_" + this.objectType + "_" + this.domainId + "_" + dcID + "_" + Math.abs(new Random().nextLong());
            Hashtable hash = this.getCreateTableColumns();
            if (MetaDataUtil.getTableDefinitionByName(this.tableName) != null) {
               DataAccess.dropTable(this.tableName);
            }

            ADSyncMultiDCResultProcessor.createMDCTempTable(this.tableName, hash);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception has occured during initiation of listener class ", (Throwable)var6);
         throw new RuntimeException(var6);
      }

      return this.tableName;
   }

   protected Hashtable getCreateTableColumns() {
      Hashtable hash = new Hashtable();
      ArrayList attributeList = new ArrayList();

      try {
         ArrayList attrList = ADSyncUtil.getAttributeListFromObjectType(this.syncType);
         ArrayList list = ADSyncUtil.getAttributesDetailsFromDB(this.objectType, attrList);
         ArrayList<String> columns = new ArrayList<>();

         for (Object o : list) {
            Properties prop = (Properties)o;
            String columnName = (String)prop.get("ATTRIB_COLUMN_NAME");
            Boolean isMultiSync = (Boolean)prop.get("SYNC_IN_MULTI_DC");
            if (!columns.contains(columnName) && isMultiSync) {
               columns.add(columnName);
               attributeList.add(prop);
            }
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, "Exception has occured during initiation of listener class ", (Throwable)var16);
         throw new RuntimeException(var16);
      }

      for (Object name : ADSyncUtil.getTableNamesFromAttrList(attributeList)) {
         String table = (String)name;
         ArrayList attributes = new ArrayList();
         ArrayList columns = new ArrayList();

         for (Object object : attributeList) {
            Properties p = (Properties)object;
            Boolean isMultiSyncAttr = (Boolean)p.get("SYNC_IN_MULTI_DC");
            String columnName = p.getProperty("ATTRIB_COLUMN_NAME");
            String tbName = p.getProperty("TABLE_NAME");
            if (isMultiSyncAttr && tbName.equalsIgnoreCase(table)) {
               columns.add(columnName);
               attributes.add(p);
            }
         }

         columns.remove("UNIQUE_ID");
         columns.remove("OBJECT_GUID");
         if (table.equalsIgnoreCase("ADSADUserGeneralDetails") || table.equalsIgnoreCase("ADSADComputerGeneralDetails")) {
            columns.add(0, "UNIQUE_ID");
         }

         hash.put(table, columns);
      }

      return hash;
   }

   public void setSyncType(String syncType) {
   }

   public String initialize(String type, boolean isFullSync, String searchString) throws Exception {
      return searchString;
   }

   public String initialize(String objectType, boolean isFullSync, String searchString, ArrayList objectAttrib, String baseDN) {
      try {
         this.adsync = new MultiDCSyncImpl(
            this.tableName, objectType, this.domainId, Long.parseLong(this.otherPropertiesHash.get("RESULT_REGISTER_ID").toString())
         );
         return searchString;
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception has occured during initiation of listener class ", (Throwable)var7);
         throw new RuntimeException(var7);
      }
   }

   public void initialize(String domainName, ArrayList objectList, boolean updateBaseTable) {
      this.domainName = domainName;
      this.getDomainId();
      this.syncType = (String)objectList.get(0);

      try {
         this.getObjectClass();
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception has occured during initiation of listener class ", (Throwable)var5);
         throw new RuntimeException(var5);
      }
   }

   protected void getObjectClass() throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), this.syncType, 0);
      DataObject dataObject = CommonUtil.getPersistence().get("ADSADSyncObjects", criteria);
      if (!dataObject.isEmpty()) {
         Row row = dataObject.getFirstRow("ADSADSyncObjects");
         this.objectType = (String)row.get("OBJECT_CLASS");
         dataObject = CommonUtil.getPersistence().get("ADSADObjects", new Criteria(Column.getColumn("ADSADObjects", "OBJECT_CLASS"), this.objectType, 0));
         row = dataObject.getFirstRow("ADSADObjects");
         this.baseTableName = (String)row.get("BASE_TABLE_NAME");
      }
   }

   public void getDomainId() {
      try {
         DataObject dataObject = CommonUtil.getPersistence()
            .get(ADSDomainHandler.tableName, new Criteria(new Column(ADSDomainHandler.tableName, "DOMAIN_NAME"), this.domainName, 0));
         Row row = dataObject.getFirstRow(ADSDomainHandler.tableName);
         this.domainId = (Long)row.get("DOMAIN_ID");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception has occured during initiation of listener class ", (Throwable)var3);
         throw new RuntimeException(var3);
      }
   }

   public boolean waitForCompletion(String type) {
      this.waitForCompletion();
      return true;
   }

   public void waitForCompletion() {
      try {
         this.adsync.handleChanges();
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception has occured during initiation of listener class ", (Throwable)var2);
         throw new RuntimeException(var2);
      }
   }

   public void setAttributeList(ArrayList list) {
      this.adAttributeList = list;
   }

   public void setMultiDCTableName(String tableName) {
      this.tableName = tableName;
   }

   public boolean isCompleted() {
      return this.isCompleted;
   }

   public boolean isFullSync() {
      return false;
   }

   public boolean handleError(Properties properties) {
      return true;
   }

   public boolean isSyncSuccess() {
      return true;
   }

   public void postNativeUpdation(Hashtable updateDetails) {
   }

   public void updateOtherObjects(Properties prop) throws Exception {
   }

   public void handleDeletedObjects(String arg0) throws Exception {
   }
}
