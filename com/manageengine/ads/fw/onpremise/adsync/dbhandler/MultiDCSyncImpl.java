package com.manageengine.ads.fw.onpremise.adsync.dbhandler;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.adsync.dbhandler.ADSyncDBDump;
import com.manageengine.ads.fw.common.adsync.dbhandler.AttributeChangesHandler;
import com.manageengine.ads.fw.common.adsync.querygenerator.QueryOptimizer;
import com.manageengine.ads.fw.common.adsync.util.ADSyncUtil;
import com.manageengine.ads.fw.common.adsync.util.RowUtil;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.util.DBUtilAdapter;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.onpremise.adsync.handler.ObjectUVHCache;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class MultiDCSyncImpl extends AttributeChangesHandler {
   protected DataObject discoveryChangesDo = new WritableDataObject();
   protected Integer addedCount = 0;
   protected ArrayList<String> colList = new ArrayList<>();
   protected String tempTableName = null;
   protected String nullValue = null;
   protected Long regID;
   protected String loadDataSQL = null;
   private ArrayList attributeList = new ArrayList();
   public ArrayList<String> attrList = new ArrayList<>();
   protected DBUtilAdapter dbAdapter;
   protected String uvhTable = null;
   private int upsertRowCount = 0;
   private static final Logger LOGGER = Logger.getLogger(MultiDCSyncImpl.class.getName());

   public MultiDCSyncImpl(String tableName, String objectClass, Long domainID, Long regId) throws Exception {
      super(tableName);
      this.regID = regId;
      this.domainId = domainID;
      this.getObjectClass(objectClass);
      this.getAttributesListFromObjectType(objectClass);
      this.getAttributesDetailsFromAttrList();
      this.createTempTable();
      this.getUVHTableName();
      this.getFileInfo(objectClass);
      this.getDBrelatedValues();
   }

   @Override
   public void addToTempTable(String guid, JSONObject changesRow, boolean isDeleted) {
      try {
         this.upsertRow(guid, changesRow);
         if (this.upsertRowCount > 1000) {
            this.flushDiscoveryChanges();
            this.upsertRowCount = 0;
         }

         if (this.addedCount >= 2000) {
            this.flushChanges();
            this.addedCount = 0;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var5);
      }
   }

   public void getUVHTableName() throws Exception {
      this.uvhTable = "MultiDC_" + this.regID;
      if (MetaDataUtil.getTableDefinitionByName(this.uvhTable) == null) {
         throw new Exception("not able to find uvh table");
      }
   }

   public void createTempTable() throws MetaDataException, SQLException, DataAccessException {
      this.tempTableName = "MDC_" + Math.abs(new Random().nextLong());
      TableDefinition tableDefinition = MetaDataUtil.getTableDefinitionByName(this.tableName);
      TableDefinition tempTableDef = new TableDefinition();
      tempTableDef.setTableName(this.tempTableName);
      PrimaryKeyDefinition pkDef = new PrimaryKeyDefinition();
      pkDef.setName(this.tempTableName + "_pk");
      pkDef.addColumnName("UNIQUE_ID");
      pkDef.setTableName(this.tempTableName);
      tempTableDef.setModuleName("adsf");
      ColumnDefinition tempColDef1 = new ColumnDefinition();
      tempColDef1.setColumnName("UNIQUE_ID");
      tempColDef1.setDataType("BIGINT");
      tempTableDef.addColumnDefinition(tempColDef1);

      for (Object object : tableDefinition.getColumnList()) {
         ColumnDefinition colDef = (ColumnDefinition)object;
         if (!colDef.getColumnName().equalsIgnoreCase("UNIQUE_ID")) {
            ColumnDefinition tempColDef = new ColumnDefinition();
            tempColDef.setColumnName(colDef.getColumnName());
            tempColDef.setDescription(colDef.getDescription());
            tempColDef.setDataType(colDef.getDataType());
            tempColDef.setMaxLength(colDef.getMaxLength());
            tempColDef.setNullable(colDef.isNullable());
            tempTableDef.addColumnDefinition(tempColDef);
         }
      }

      tempTableDef.setPrimaryKey(pkDef);
      DataAccess.createTable("adsf", tempTableDef, "TYPE=MyISAM");
   }

   private void flushChanges() throws Exception {
      this.fileWriter.flush();
      this.fileWriter.close();
      this.queryGenerator.dumpDatainTable(this.loadDataSQL, this.filePath);
      OutputStreamWriter oStreamWriter = new OutputStreamWriter(new FileOutputStream(this.filePath, false), this.queryGenerator.getFileEncoding());
      this.fileWriter = new PrintWriter(oStreamWriter, false);
   }

   private void flushDiscoveryChanges() throws Exception {
      ADSyncDBDump.dbDumpForBaseTable(this.discoveryChangesDo, this.domainId, "UNIQUE_ID");
      this.discoveryChangesDo = new WritableDataObject();
   }

   @Override
   public void handleChanges() throws Exception {
      this.flushDiscoveryChanges();
      this.flushChanges();
      this.handleUpdates();
      this.dropTable();
   }

   public void dropTable() throws SQLException, DataAccessException {
      DataAccess.dropTable(this.tempTableName);
      this.fileWriter.close();
      if (this.filePath != null) {
         File file = new File(this.filePath);
         boolean del = file.delete();
         if (!del) {
            LOGGER.log(Level.INFO, "unable to delete file:: " + this.filePath);
         }
      }
   }

   public void handleUpdates() {
      try {
         List<String> sqlList = new ArrayList<>();
         String tb = this.tableName;
         String key = this.domainId + "_" + tb;
         Join join = new Join(this.tempTableName, tb, new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 2);
         ArrayList<Join> joinList = new ArrayList<>();
         joinList.add(join);
         QueryOptimizer queryOptimizer = new QueryOptimizer(
            this.tempTableName, joinList, Arrays.asList("UNIQUE_ID"), null, DBHandler.getPersistence(), QueryOptimizer.UPSERT_LIMIT, true
         );

         while (queryOptimizer.hasNext()) {
            Criteria criteria = queryOptimizer.next();
            String updateSql = this.queryGenerator.getMDCUpdateQuery(tb, this.tempTableName, this.colList, "UNIQUE_ID", criteria);
            sqlList.add(updateSql);
            if (sqlList.size() == QueryOptimizer.QUERY_BATCH_LIMIT) {
               ADSyncDBDump.dbDump(key, sqlList);
               sqlList = new ArrayList<>();
            }
         }

         if (sqlList.size() > 0) {
            ADSyncDBDump.dbDump(key, sqlList);
            sqlList = new ArrayList<>();
         }

         if (!this.colList.contains("UNIQUE_ID")) {
            this.colList.add("UNIQUE_ID");
         }

         joinList = new ArrayList<>();
         join = new Join(this.tempTableName, tb, new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 1);
         joinList.add(join);
         queryOptimizer = new QueryOptimizer(
            this.tempTableName,
            joinList,
            Arrays.asList("UNIQUE_ID"),
            new Criteria(Column.getColumn(tb, "UNIQUE_ID"), null, 0),
            DBHandler.getPersistence(),
            QueryOptimizer.UPSERT_LIMIT,
            true
         );

         while (queryOptimizer.hasNext()) {
            Criteria criteria = queryOptimizer.next();
            String insertSql = this.queryGenerator.getInsertQuery(tb, this.tempTableName, this.colList, "UNIQUE_ID", criteria);
            sqlList.add(insertSql);
            if (sqlList.size() == QueryOptimizer.QUERY_BATCH_LIMIT) {
               ADSyncDBDump.dbDump(key, sqlList);
               sqlList = new ArrayList<>();
            }
         }

         if (sqlList.size() > 0) {
            ADSyncDBDump.dbDump(key, sqlList);
         }

         key = this.domainId + "_" + this.uvhTable;
         joinList = new ArrayList<>();
         join = new Join(this.tempTableName, this.uvhTable, new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 1);
         joinList.add(join);
         queryOptimizer = new QueryOptimizer(
            this.tempTableName,
            joinList,
            Arrays.asList("UNIQUE_ID"),
            new Criteria(Column.getColumn(this.uvhTable, "UNIQUE_ID"), null, 0),
            DBHandler.getPersistence(),
            QueryOptimizer.UPSERT_LIMIT,
            true
         );

         while (queryOptimizer.hasNext()) {
            Criteria criteria = queryOptimizer.next();
            String insertSql = this.queryGenerator
               .getInsertQuery(this.uvhTable, this.tempTableName, new ArrayList<>(Arrays.asList("UNIQUE_ID")), "UNIQUE_ID", criteria);
            sqlList.add(insertSql);
            if (sqlList.size() == QueryOptimizer.QUERY_BATCH_LIMIT) {
               ADSyncDBDump.dbDump(key, sqlList);
               sqlList = new ArrayList<>();
            }
         }

         if (sqlList.size() > 0) {
            ADSyncDBDump.dbDump(key, sqlList);
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var10);
      }
   }

   protected void createRows(StringBuffer buff, Properties prop, ArrayList attributeList, String uniqueId) throws Exception {
      if (uniqueId != null) {
         buff.append(this.queryGenerator.getEscapedString(uniqueId));
      }

      for (Object object : attributeList) {
         Properties p = (Properties)object;
         String ldapName = (String)p.get("ATTRIB_LDAP_NAME");
         String columnName = (String)p.get("ATTRIB_COLUMN_NAME");
         ArrayList values = RowUtil.getDBCustomizedValues(null, columnName, ldapName, prop);
         String value;
         if (values != null && !values.isEmpty()) {
            value = values.get(0).toString();
            value = this.queryGenerator.getEscapedString(value);
         } else {
            value = this.queryGenerator.getDBNullValue();
         }

         buff.append(this.queryGenerator.getFieldDelimiter()).append(value);
      }
   }

   private void upsertRow(String guid, JSONObject changesRow) throws Exception {
      guid = "{" + guid + "}";
      Properties prop = JSONUtil.getPropFromJson(changesRow);
      prop.put("objectGUID", guid);
      Long uvhObj = ObjectUVHCache.getInstance().getUniqueId(guid);
      String uniqueId;
      if (uvhObj == null) {
         uniqueId = ObjectUVHCache.getInstance().getNewUniqueId(guid, this.objTypeId, this.baseTableName);
         uvhObj = Long.valueOf(uniqueId);
         this.addDBRowValue(uvhObj, guid, this.domainId);
      } else {
         uniqueId = uvhObj.toString();
      }

      StringBuffer buff = new StringBuffer();
      this.createRows(buff, prop, this.attributeList, uniqueId);
      this.fileWriter.println(buff.toString().replaceAll("\\u000A", " "));
      Integer var7 = this.addedCount;
      Integer var8 = this.addedCount = this.addedCount + 1;
   }

   private void addDBRowValue(Long uvh, String guid, Long domainId) throws DataAccessException {
      Row row = new Row(this.baseTableName);
      row.set("OBJECT_GUID", guid);
      row.set("UNIQUE_ID", uvh);
      row.set("DOMAIN_ID", domainId);
      this.discoveryChangesDo.addRow(row);
      this.upsertRowCount++;
   }

   private void getDBrelatedValues() throws Exception {
      this.nullValue = this.queryGenerator.getDBNullValue();
      this.dbAdapter = (DBUtilAdapter)ObjectFactory.getInstance().getInstance("DBUTIL_IMPL_CLASS");
      StringBuilder sb = new StringBuilder();
      sb.append("UNIQUE_ID,");

      for (int i = 0; i < this.attributeList.size(); i++) {
         Properties p = (Properties)this.attributeList.get(i);
         String column = (String)p.get("ATTRIB_COLUMN_NAME");
         sb.append(column);
         if (i < this.attributeList.size() - 1) {
            sb.append(",");
         }
      }

      this.loadDataSQL = this.queryGenerator
         .loadDataQuery(this.tempTableName, sb.toString(), this.filePath, "\\t", System.getProperty("line.separator"), "\"", null);
   }

   protected void getAttributesListFromObjectType(String objType) throws DataAccessException {
      this.attrList = ADSyncUtil.getAttributeListFromObjectType(objType);
   }

   public void getAttributesDetailsFromAttrList() {
      try {
         ArrayList list = ADSyncUtil.getAttributesDetailsFromDB(this.syncObjectType, this.attrList);
         ArrayList<String> columns = new ArrayList<>();

         for (Object object : list) {
            Properties prop = (Properties)object;
            String columnName = (String)prop.get("ATTRIB_COLUMN_NAME");
            Boolean isMultiSync = (Boolean)prop.get("SYNC_IN_MULTI_DC");
            if (!columns.contains(columnName) && isMultiSync && !columnName.equalsIgnoreCase("OBJECT_GUID")) {
               columns.add(columnName);
               this.attributeList.add(prop);
            }
         }

         this.colList = columns;
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var8);
      }
   }
}
