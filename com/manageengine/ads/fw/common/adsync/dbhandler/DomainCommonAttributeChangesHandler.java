package com.manageengine.ads.fw.common.adsync.dbhandler;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.adsync.handler.ADSyncDBDumpInterface;
import com.manageengine.ads.fw.common.adsync.querygenerator.QueryOptimizer;
import com.manageengine.ads.fw.common.adsync.util.ADSyncUtil;
import com.manageengine.ads.fw.common.adsync.util.DomainCache;
import com.manageengine.ads.fw.common.adsync.util.RowUtil;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.util.DBUtilAdapter;
import com.manageengine.ads.fw.common.domain.ADSDomainHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class DomainCommonAttributeChangesHandler extends AttributeChangesHandler {
   private static final Logger LOGGER = Logger.getLogger(DomainCommonAttributeChangesHandler.class.getName());
   public static final int MULTI_VALUED_BATCH_SIZE = 150;
   private String domainName = null;
   public ArrayList<String> attrList = new ArrayList<>();
   private ADSyncDBDumpInterface dbHandler = null;
   private String fieldSeperator = null;
   private ArrayList<Properties> attributeList = new ArrayList<>();
   private Boolean isSyncUSNType = false;
   private Boolean hasIsDeleted = false;
   private Boolean hasCN = false;
   private String domainDN = null;
   public ArrayList tableNames = new ArrayList();
   private Hashtable<String, ArrayList<String>> colList = new Hashtable<>();
   private Hashtable multiValuedColList = new Hashtable();
   protected Integer addedCount = 0;
   protected String nullValue = null;
   protected String loadDataSQL = null;
   protected DBUtilAdapter dbAdapter;
   protected DataObject multiValuedRows = new WritableDataObject();
   protected Hashtable<String, ArrayList<String>> guidList = new Hashtable<>();
   private ArrayList<String> multiValueTables = new ArrayList<>();
   protected Integer multiValuedRowCount = 0;

   public DomainCommonAttributeChangesHandler(String tableName, String syncProfile, Long domainID, HashMap othDet) throws Exception {
      super(tableName);
      this.domainId = domainID;
      if (othDet.containsKey("isUsnSync")) {
         this.isSyncUSNType = (Boolean)othDet.get("isUsnSync");
      }

      if (othDet.containsKey("isFullSync")) {
         this.isFullSync = (Boolean)othDet.get("isFullSync");
      }

      this.getDomainName();
      this.getObjectClass(syncProfile);
      this.getMultivaluedTable();
      this.getAttributesListFromObjectType(syncProfile, othDet);
      this.getAttributesDetailsFromAttrList();
      this.checkForCNandDeletedAttributes();
      this.getFileInfo(syncProfile);
      this.getDBrelatedValues();
      this.getDBHandler();
   }

   private void getDomainName() throws Exception {
      JSONObject domainDetails = ADSDomainHandler.getDomainDetailsFromID(this.domainId);
      this.domainName = domainDetails.getString("DOMAIN_NAME");
      this.domainDN = DomainCache.getDomainNameVsDomainDNSName().get(this.domainName);
   }

   @Override
   public void addToTempTable(String guid, JSONObject changesRow, boolean isDeleted) {
      try {
         changesRow.put("isDeleted", isDeleted ? "0" : "1");
         this.upsertRow(guid, changesRow);
         if (this.addedCount >= 2000) {
            this.flushChanges();
            this.addedCount = 0;
         }

         if (this.multiValuedRowCount >= 150) {
            this.flushMultiValuedData();
            this.multiValuedRowCount = 0;
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured for the property : " + changesRow.toString() + " with exception : ", (Throwable)var5);
      }
   }

   public void getMultivaluedTable() throws DataAccessException {
      LOGGER.log(Level.INFO, "getting multi valued table");
      Criteria crit = new Criteria(Column.getColumn("ADSADObjectMultiValueTables", "OBJECT_ID"), this.objTypeId, 0);
      DataObject dataObject = CommonUtil.getCachedPersistence().get("ADSADObjectMultiValueTables", crit);
      Iterator it = dataObject.getRows("ADSADObjectMultiValueTables", crit);

      while (it.hasNext()) {
         Row row = (Row)it.next();
         this.multiValueTables.add((String)row.get("TABLE_NAME"));
      }
   }

   private void flushMultiValuedData() throws Exception {
      if (!this.multiValuedRows.isEmpty()) {
         this.cleanMultiValuedRows();
         ADSyncDBDump.dbDumpForBaseTable(this.multiValuedRows, this.baseTableName, this.tableNames, this.domainId, this.guidList, "UNIQUE_ID");
         CommonUtil.getPersistence().add(this.multiValuedRows);
         this.multiValuedRows = new WritableDataObject();
      }
   }

   private void cleanMultiValuedRows() throws DataAccessException {
      for (Object name : this.tableNames) {
         String tb = (String)name;
         if (this.multiValueTables.contains(tb)) {
            CommonUtil.getPersistence().delete(new Criteria(Column.getColumn(tb, "OBJECT_GUID"), this.guidList.get(tb).toArray(), 8));
         }
      }
   }

   private void getDBHandler() throws Exception {
      Class newClass = ObjectFactory.getClassImpl("ADSYNC_DBHANDLER");
      if (newClass == null) {
         throw new RuntimeException("DB handler is not configured");
      } else {
         this.dbHandler = (ADSyncDBDumpInterface)ObjectFactory.getInstance().getImpl("ADSYNC_DBHANDLER", true);
      }
   }

   private void flushChanges() throws Exception {
      this.fileWriter.flush();
      this.fileWriter.close();
      this.queryGenerator.dumpDatainTable(this.loadDataSQL, this.filePath);
      OutputStreamWriter oStreamWriter = new OutputStreamWriter(new FileOutputStream(this.filePath, false), this.queryGenerator.getFileEncoding());
      this.fileWriter = new PrintWriter(oStreamWriter, false);
   }

   private void getDBrelatedValues() throws Exception {
      this.nullValue = this.queryGenerator.getDBNullValue();
      this.fieldSeperator = this.queryGenerator.getFieldDelimiter();
      this.dbAdapter = (DBUtilAdapter)ObjectFactory.getInstance().getInstance("DBUTIL_IMPL_CLASS");
      StringBuilder sb = new StringBuilder();

      for (Properties properties : this.attributeList) {
         String column = (String)properties.get("ATTRIB_COLUMN_NAME");
         sb.append(column);
         sb.append(",");
      }

      sb.append("UNIQUE_ID,OBJECT_GUID,DOMAIN_ID");
      this.loadDataSQL = this.queryGenerator
         .loadDataQuery(this.tableName, sb.toString(), this.filePath, "\\t", System.getProperty("line.separator"), "\"", null);
   }

   private void checkForCNandDeletedAttributes() {
      for (Properties prop : this.attributeList) {
         String ldapName = (String)prop.get("ATTRIB_LDAP_NAME");
         if (ldapName.equals("isDeleted")) {
            this.hasIsDeleted = Boolean.TRUE;
         } else if (ldapName.equals("cn")) {
            this.hasCN = Boolean.TRUE;
         }
      }
   }

   protected void getAttributesListFromObjectType(String objType, HashMap otherDetails) throws DataAccessException {
      if (!otherDetails.containsKey("attrList")) {
         this.attrList = ADSyncUtil.getAttributeListFromObjectType(objType);
      } else {
         this.attrList = (ArrayList<String>)otherDetails.get("attrList");
      }
   }

   @Override
   public Hashtable getColList() {
      return this.colList;
   }

   public void getAttributesDetailsFromAttrList() {
      try {
         ArrayList list = ADSyncUtil.getAttributesDetailsFromDB(this.syncObjectType, this.attrList);
         this.tableNames = ADSyncUtil.getTableNamesFromAttrList(list);

         for (Object name : this.tableNames) {
            String tablename = (String)name;
            ArrayList<String> columns = new ArrayList<>();
            ArrayList multiValuedColumns = new ArrayList();

            for (Object object : list) {
               Properties prop = (Properties)object;
               String tb = (String)prop.get("TABLE_NAME");
               String columnName = (String)prop.get("ATTRIB_COLUMN_NAME");
               Boolean isMultiSync = (Boolean)prop.get("SYNC_IN_MULTI_DC");
               if (tablename.equalsIgnoreCase(tb) && !columns.contains(columnName)) {
                  if (this.multiValueTables.contains(tablename) && !columnName.equalsIgnoreCase("OBJECT_GUID")) {
                     multiValuedColumns.add(prop);
                  } else if (!columnName.equalsIgnoreCase("OBJECT_GUID") && !isMultiSync) {
                     this.attributeList.add(prop);
                     columns.add(columnName);
                  }
               }
            }

            if (this.multiValueTables.contains(tablename)) {
               this.multiValuedColList.put(tablename, multiValuedColumns);
            } else {
               this.colList.put(tablename, columns);
            }
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var13);
      }
   }

   @Override
   public void handleChanges() throws Exception {
      this.flushChanges();
      this.handleUpdates();
      this.flushMultiValuedData();
      this.cleanUp();
   }

   private void cleanUp() {
      this.fileWriter.close();
      if (this.filePath != null) {
         File file = new File(this.filePath);
         boolean del = file.delete();
         if (!del) {
            LOGGER.log(Level.INFO, "unable to delete file:: " + this.filePath);
         }
      }
   }

   private void upsertRow(String guid, JSONObject changesRow) {
      try {
         String objectGuid = "{" + guid + "}";
         if (this.hasCN && changesRow.has("name") && !changesRow.has("cn")) {
            changesRow.put("cn", changesRow.get("name"));
         }

         if (this.hasIsDeleted && changesRow.get("distinguishedName") != null) {
            String DN_STRING = ((JSONArray)changesRow.get("distinguishedName")).get(0).toString();
            if (DN_STRING.endsWith("CN=Deleted Objects," + this.domainDN)) {
               changesRow.put("isDeleted", 1);
            }
         }

         StringBuffer buffer = new StringBuffer();
         Long uvhId = Long.valueOf(this.getUniqueId(changesRow, objectGuid));
         TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(this.tableName);
         this.createRows(buffer, changesRow, tableDef, this.attributeList);
         if (buffer.length() > 1) {
            buffer.append(this.queryGenerator.getEscapedString(uvhId));
            buffer.append(this.fieldSeperator);
            buffer.append(this.queryGenerator.getEscapedString(objectGuid));
            buffer.append(this.fieldSeperator);
            buffer.append(this.queryGenerator.getEscapedString(this.domainId));
            this.fileWriter.println(buffer.toString().replaceAll("\\u000A", " "));
            Integer var7 = this.addedCount;
            Integer name = this.addedCount = this.addedCount + 1;
         }

         for (Object name : this.tableNames) {
            String tb = (String)name;
            if (this.multiValueTables.contains(tb)) {
               this.createMultiValueRows(tb, (ArrayList)this.multiValuedColList.get(tb), JSONUtil.getPropFromJson(changesRow), objectGuid, uvhId.toString());
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var10);
      }
   }

   protected String getUniqueId(JSONObject attributesValue, String guid) throws Exception {
      Properties propertiesForUvh = new Properties();
      propertiesForUvh.put("objectGUID", guid);
      propertiesForUvh.put("tableName", this.baseTableName);
      propertiesForUvh.put("objectType", this.objTypeId);
      return this.dbHandler.getUniqueId(attributesValue, propertiesForUvh);
   }

   public void createRows(StringBuffer buff, JSONObject changesRow, TableDefinition tableDef, ArrayList<Properties> atrList) throws Exception {
      if (!atrList.isEmpty()) {
         for (Properties prop : atrList) {
            String ldapName = (String)prop.get("ATTRIB_LDAP_NAME");
            String columnName = prop.getProperty("ATTRIB_COLUMN_NAME");
            ArrayList values = RowUtil.getDBCustomizedValues(this.domainName, columnName, ldapName, changesRow);
            ColumnDefinition colDef = tableDef.getColumnDefinitionByName(columnName);
            if (colDef.getDataType().equals("BOOLEAN")) {
               values = RowUtil.getBooleanFieldValues(values);
            }

            if (values != null) {
               buff.append(this.queryGenerator.getEscapedString(values.get(0).toString()));
               buff.append(this.fieldSeperator);
            } else if (!this.isSyncUSNType && !changesRow.has(ldapName)) {
               buff.append(this.nullValue);
               buff.append(this.fieldSeperator);
            } else {
               String dataType = colDef.getDataType();
               if (!dataType.equals("CHAR")) {
                  buff.append(this.queryGenerator.getEscapedString(MetaDataUtil.convert("0", dataType).toString()));
                  buff.append(this.fieldSeperator);
               } else {
                  buff.append(this.nullValue);
                  buff.append(this.fieldSeperator);
               }
            }
         }
      }
   }

   protected void createMultiValueRows(String tableName, ArrayList attributeList, Properties prop, String guid, String uvhId) {
      try {
         ArrayList<Row> multipleTableRowList = new ArrayList<>();
         ArrayList<String> guids = new ArrayList<>();
         TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tableName);
         List<ColumnDefinition> columns = tableDef.getColumnList();
         String attribLdapName = (String)((Hashtable)attributeList.get(0)).get("ATTRIB_LDAP_NAME");
         ArrayList dbValues = (ArrayList)prop.get(attribLdapName);
         if (dbValues == null) {
            if (this.isSyncUSNType) {
               guids.add(guid);
            }
         } else {
            guids.add(guid);

            for (ColumnDefinition colDef : columns) {
               String columnName = colDef.getColumnName();
               if (dbValues.size() != 0) {
                  for (int k = 0; k < dbValues.size(); k++) {
                     Row sb;
                     if (multipleTableRowList.size() > k) {
                        sb = multipleTableRowList.get(k);
                     } else {
                        sb = new Row(tableName);
                        multipleTableRowList.add(k, sb);
                     }

                     if (colDef.getUniqueValueGeneration() != null) {
                        String uniqueId = this.dbAdapter.generateUniqueId(tableName, columnName).toString();
                        if (uniqueId != null) {
                           sb.set(columnName, uniqueId);
                        }
                     } else if (!colDef.isChildOf(this.baseTableName) && !columnName.equalsIgnoreCase("UNIQUE_ID")) {
                        if (columnName.equalsIgnoreCase("OBJECT_GUID")) {
                           sb.set("OBJECT_GUID", guid);
                        } else {
                           String value = dbValues.get(k).toString();
                           sb.set(columnName, value);
                        }
                     } else if (!columnName.equalsIgnoreCase("UNIQUE_ID")) {
                        sb.set("OBJECT_GUID", guid);
                     } else {
                        sb.set("UNIQUE_ID", Long.valueOf(uvhId));
                     }
                  }
               }
            }
         }

         for (Row row : multipleTableRowList) {
            Integer var22 = this.multiValuedRowCount;
            Integer var23 = this.multiValuedRowCount = this.multiValuedRowCount + 1;
            this.multiValuedRows.addRow(row);
         }

         ArrayList existingGuid = this.guidList.get(tableName);
         if (existingGuid == null) {
            existingGuid = new ArrayList();
            this.guidList.put(tableName, existingGuid);
         }

         existingGuid.addAll(guids);
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var18);
      }
   }

   public void handleUpdates() {
      try {
         this.upsertBaseTable();
         this.tableNames.remove(this.baseTableName);

         for (Object name : this.tableNames) {
            List<String> sqlList = new ArrayList<>();
            String tb = (String)name;
            String key = this.domainId + "_" + tb;
            Join join = new Join(this.tableName, tb, new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 2);
            ArrayList<Join> joinList = new ArrayList<>();
            joinList.add(join);
            QueryOptimizer queryOptimizer = new QueryOptimizer(
               this.tableName, joinList, Arrays.asList("UNIQUE_ID"), null, DBHandler.getPersistence(), QueryOptimizer.UPSERT_LIMIT, true
            );

            while (queryOptimizer.hasNext()) {
               Criteria criteria = queryOptimizer.next();
               String updateSql = this.queryGenerator.getUpdateQuery(tb, this.tableName, this.colList.get(tb), Arrays.asList("UNIQUE_ID"), null, criteria);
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

            if (!this.colList.get(tb).contains("UNIQUE_ID")) {
               this.colList.get(tb).add("UNIQUE_ID");
            }

            if (!this.colList.get(tb).contains("OBJECT_GUID")) {
               this.colList.get(tb).add("OBJECT_GUID");
            }

            joinList = new ArrayList<>();
            join = new Join(this.tableName, tb, new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 1);
            joinList.add(join);
            queryOptimizer = new QueryOptimizer(
               this.tableName,
               joinList,
               Arrays.asList("UNIQUE_ID"),
               new Criteria(Column.getColumn(tb, "UNIQUE_ID"), null, 0),
               DBHandler.getPersistence(),
               QueryOptimizer.UPSERT_LIMIT,
               true
            );

            while (queryOptimizer.hasNext()) {
               Criteria criteria = queryOptimizer.next();
               String insertSql = this.queryGenerator.getInsertQuery(tb, this.tableName, this.colList.get(tb), "UNIQUE_ID", criteria);
               sqlList.add(insertSql);
               if (sqlList.size() == QueryOptimizer.QUERY_BATCH_LIMIT) {
                  ADSyncDBDump.dbDump(key, sqlList);
                  sqlList = new ArrayList<>();
               }
            }

            if (sqlList.size() > 0) {
               ADSyncDBDump.dbDump(key, sqlList);
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var12);
      }
   }

   private void upsertBaseTable() throws Exception {
      List<String> sqlList = new ArrayList<>();
      String key = this.domainId + "_" + this.baseTableName;
      if (!this.colList.get(this.baseTableName).contains("DOMAIN_ID")) {
         this.colList.get(this.baseTableName).add("DOMAIN_ID");
      }

      Join join = new Join(this.tableName, this.baseTableName, new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 2);
      ArrayList<Join> joinList = new ArrayList<>();
      joinList.add(join);
      QueryOptimizer queryOptimizer = new QueryOptimizer(
         this.tableName, joinList, Arrays.asList("UNIQUE_ID"), null, DBHandler.getPersistence(), QueryOptimizer.UPSERT_LIMIT, true
      );

      while (queryOptimizer.hasNext()) {
         Criteria criteria = queryOptimizer.next();
         String updateSql = this.queryGenerator
            .getUpdateQuery(this.baseTableName, this.tableName, this.colList.get(this.baseTableName), Arrays.asList("UNIQUE_ID"), null, criteria);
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

      if (!this.colList.get(this.baseTableName).contains("UNIQUE_ID")) {
         this.colList.get(this.baseTableName).add("UNIQUE_ID");
      }

      if (!this.colList.get(this.baseTableName).contains("OBJECT_GUID")) {
         this.colList.get(this.baseTableName).add("OBJECT_GUID");
      }

      joinList = new ArrayList<>();
      join = new Join(this.tableName, this.baseTableName, new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 1);
      joinList.add(join);
      queryOptimizer = new QueryOptimizer(
         this.tableName,
         joinList,
         Arrays.asList("UNIQUE_ID"),
         new Criteria(Column.getColumn(this.baseTableName, "UNIQUE_ID"), null, 0),
         DBHandler.getPersistence(),
         QueryOptimizer.UPSERT_LIMIT,
         true
      );

      while (queryOptimizer.hasNext()) {
         Criteria criteria = queryOptimizer.next();
         String insertSql = this.queryGenerator.getInsertQuery(this.baseTableName, this.tableName, this.colList.get(this.baseTableName), "UNIQUE_ID", criteria);
         sqlList.add(insertSql);
         if (sqlList.size() == QueryOptimizer.QUERY_BATCH_LIMIT) {
            ADSyncDBDump.dbDump(key, sqlList);
            sqlList = new ArrayList<>();
         }
      }

      if (sqlList.size() > 0) {
         ADSyncDBDump.dbDump(key, sqlList);
      }
   }
}
