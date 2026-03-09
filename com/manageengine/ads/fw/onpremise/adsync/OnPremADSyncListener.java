package com.manageengine.ads.fw.onpremise.adsync;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.adsync.ADSyncInterface;
import com.manageengine.ads.fw.common.adsync.dbhandler.AttributeChangesHandler;
import com.manageengine.ads.fw.common.adsync.util.ADSyncUtil;
import com.manageengine.ads.fw.common.domain.ADSDomainHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class OnPremADSyncListener implements ADSyncInterface {
   private static final Logger LOGGER = Logger.getLogger(OnPremADSyncListener.class.getName());
   private AttributeChangesHandler dbhandler = null;
   private Hashtable otherDetails = new Hashtable();
   protected Long domainID = null;
   protected String tempTable = null;
   protected Boolean isFullSync;
   protected String syncMethod = null;

   public String getTableName() {
      return null;
   }

   public void setMultiDCTableName(String tableName) {
   }

   public void createtempTable(String tempTableName) throws MetaDataException, SQLException, DataAccessException {
      TableDefinition tempTableDef = new TableDefinition();
      tempTableDef.setTableName(tempTableName);
      Hashtable colList = this.dbhandler.getColList();

      for (Object object : colList.keySet()) {
         String tb = (String)object;
         TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tb);

         for (Object column : (ArrayList)colList.get(tb)) {
            ColumnDefinition colDef = tableDef.getColumnDefinitionByName((String)column);
            String columnName = colDef.getColumnName();
            if (!columnName.equalsIgnoreCase("DOMAIN_ID") && !columnName.equalsIgnoreCase("OBJECT_GUID")) {
               ColumnDefinition tempColDef = new ColumnDefinition();
               tempColDef.setColumnName(colDef.getColumnName());
               tempColDef.setDescription(colDef.getDescription());
               tempColDef.setDataType(colDef.getDataType());
               tempColDef.setMaxLength(colDef.getMaxLength());
               tempColDef.setNullable(colDef.isNullable());
               tempTableDef.addColumnDefinition(tempColDef);
            }
         }
      }

      ColumnDefinition tempColDef1 = new ColumnDefinition();
      tempColDef1.setColumnName("UNIQUE_ID");
      tempColDef1.setDataType("BIGINT");
      tempTableDef.addColumnDefinition(tempColDef1);
      ColumnDefinition tempColDef2 = new ColumnDefinition();
      tempColDef2.setColumnName("DOMAIN_ID");
      tempColDef2.setDataType("BIGINT");
      ColumnDefinition tempColDef3 = new ColumnDefinition();
      tempColDef3.setColumnName("OBJECT_GUID");
      tempColDef3.setDataType("CHAR");
      tempColDef3.setMaxLength(50);
      tempTableDef.addColumnDefinition(tempColDef3);
      tempTableDef.addColumnDefinition(tempColDef2);
      PrimaryKeyDefinition pkDef = new PrimaryKeyDefinition();
      pkDef.setName(tempTableName + "_pk");
      pkDef.addColumnName("UNIQUE_ID");
      pkDef.setTableName(tempTableName);
      tempTableDef.setPrimaryKey(pkDef);
      tempTableDef.setModuleName("adsf");
      DataAccess.createTable("adsf", tempTableDef, "TYPE=MyISAM");
   }

   public String getTempTableName(String syncType) {
      Random rn = new Random();
      return syncType + "_" + Math.abs(rn.nextInt());
   }

   public void setAttributeList(ArrayList attrList) {
   }

   public void setSyncType(String syncType) {
      this.syncMethod = syncType;
   }

   public String createMultiDCTable(String dcName) {
      return null;
   }

   public void setOtherProperties(Hashtable otherPropertiesHash) {
      this.otherDetails = otherPropertiesHash;
   }

   public void addRow(Properties prop) {
      JSONObject property = ADSyncUtil.getJSON(prop);
      property.put("DOMAIN_ID", this.domainID);
      this.dbhandler.addToTempTable(ADSyncUtil.getGuid(prop, "objectGUID").toString(), property, this.checkForDeletedObj(prop));
   }

   public Boolean checkForDeletedObj(Properties properties) {
      return properties.containsKey("isDeleted") && properties.get("isDeleted").toString().contains("1");
   }

   public boolean isCompleted() {
      return false;
   }

   public void initialize(String domainName, ArrayList objects, boolean isNewlyAddedDomain) {
      this.domainID = ADSDomainHandler.getDomainDetails(String.valueOf(domainName)).getLong("DOMAIN_ID");
   }

   private void getSyncDetails(String syncType, ArrayList attrList) throws DataAccessException, ClassNotFoundException, NoSuchMethodException, InvocationTargetException, InstantiationException, IllegalAccessException {
      SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("ADSADSyncObjects"));
      selectQuery.addSelectColumn(Column.getColumn("ADSADSyncObjects", "*"));
      Criteria criteria = new Criteria(Column.getColumn("ADSADSyncObjects", "OBJECT_TYPE"), syncType, 0);
      selectQuery.setCriteria(criteria);
      DataObject dob = CommonUtil.getPersistence().get(selectQuery);
      Row row = dob.getFirstRow("ADSADSyncObjects");
      String handler = (String)row.get("HANDLER");
      Class syncClass = Class.forName(handler);
      this.tempTable = row.get("TABLE_NAME") != null ? (String)row.get("TABLE_NAME") : this.getTempTableName(syncType);
      HashMap<String, Object> otherdet = new HashMap<>();
      otherdet.put("isUsnSync", this.syncMethod.equalsIgnoreCase("usn"));
      otherdet.put("isFullSync", this.isFullSync);
      otherdet.put("attrList", attrList);
      Constructor constructor = syncClass.getConstructor(String.class, String.class, Long.class, HashMap.class);
      this.dbhandler = (AttributeChangesHandler)constructor.newInstance(this.tempTable, syncType, this.domainID, otherdet);
      if (this.dbhandler.needTempTable() && row.get("TABLE_NAME") == null) {
         try {
            this.createtempTable(this.tempTable);
         } catch (Exception var12) {
            LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var12);
         }
      }
   }

   public String initialize(String objectType, boolean isFullSync, String searchString, ArrayList objectAttrib, String baseDN) {
      this.isFullSync = isFullSync;
      String syncType = objectType;

      try {
         this.getSyncDetails(syncType, objectAttrib);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occured with e:", (Throwable)var8);
      }

      return searchString;
   }

   public void waitForCompletion() {
   }

   public boolean waitForCompletion(String type) {
      try {
         this.dbhandler.handleChanges();
         if (this.dbhandler.needTempTable()) {
            DataAccess.dropTable(this.tempTable);
         }

         return true;
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occured with e:", (Throwable)var3);
         return false;
      }
   }

   public void postNativeUpdation(Hashtable prop) {
   }

   public void handleDeletedObjects(String stage) throws Exception {
   }

   public void updateOtherObjects(Properties domainDetails) throws Exception {
   }

   public boolean handleError(Properties properties) {
      return false;
   }

   public boolean isSyncSuccess() {
      return false;
   }
}
