package com.manageengine.ads.fw.onpremise.adsync.dbhandler;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.adsync.ADMultiDCSyncHandler;
import com.manageengine.ads.fw.common.adsync.dbhandler.ADSyncDBDump;
import com.manageengine.ads.fw.common.adsync.querygenerator.QueryGenerator;
import com.manageengine.ads.fw.common.adsync.querygenerator.QueryOptimizer;
import com.manageengine.ads.fw.common.adsync.util.ADSyncUtil;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSyncMultiDCResultProcessor {
   private static final Logger LOGGER = Logger.getLogger(ADSyncMultiDCResultProcessor.class.getName());
   String tempTableName = null;
   String intialZero = "0";
   String intialMinusOne = "-1";
   String objType;
   Long zeroValue = 0L;
   private ArrayList attributeList = new ArrayList();
   private ArrayList<Properties> domainListProp;
   private Hashtable uvhIDvsObjMultiDCprop;
   private String fileName = null;
   private Hashtable<String, ArrayList<String>> colList = new Hashtable<>();
   private ArrayList columnOrder = new ArrayList();
   private String baseTable;
   private QueryGenerator queryGenerator = ADSyncUtil.getQueryGeneratorClass();

   public ADSyncMultiDCResultProcessor(ArrayList<Properties> domainListProp, String syncProfile, String baseTable) {
      this.domainListProp = domainListProp;
      this.uvhIDvsObjMultiDCprop = new Hashtable();
      this.baseTable = baseTable;
      if (baseTable.equals("ADSADComputerGeneralDetails")) {
         this.objType = "computer";
      } else {
         this.objType = "user";
      }

      this.getAttributesListFromObjectType(syncProfile);
      this.getFileInfo();
   }

   public void getAttributesListFromObjectType(String objectType) {
      try {
         new ArrayList();
         ArrayList<String> attrList = ADSyncUtil.getAttributeListFromObjectType(objectType);
         attrList.add("distinguishedName");
         ArrayList e = ADSyncUtil.getAttributesDetailsFromDB(this.objType, attrList);

         for (Object tableName : ADSyncUtil.getTableNamesFromAttrList(e)) {
            String tablename = (String)tableName;
            ArrayList columns = new ArrayList();

            for (Object o : e) {
               Properties prop = (Properties)o;
               String tb = (String)prop.get("TABLE_NAME");
               String columnName = (String)prop.get("ATTRIB_COLUMN_NAME");
               Boolean isMultiSync = (Boolean)prop.get("SYNC_IN_MULTI_DC");
               if (!columns.contains(columnName) && isMultiSync && !columnName.equalsIgnoreCase("OBJECT_GUID") && tb.equalsIgnoreCase(tablename)) {
                  columns.add(columnName);
                  this.attributeList.add(prop);
               }
            }

            if (columns.size() > 0) {
               this.colList.put(tablename, columns);
            }
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var15);
      }
   }

   private void getFileInfo() {
      SimpleDateFormat date = new SimpleDateFormat("yyyy-MM-dd");
      String formattedDate = date.format(System.currentTimeMillis());
      String tempFilePath = System.getProperty("user.dir").replace("bin", "") + "domainContent" + File.separator + formattedDate + File.separator;
      File dir = new File(tempFilePath);
      if (!dir.exists() && !dir.mkdirs()) {
         throw new RuntimeException("not able to create directory");
      } else {
         this.fileName = tempFilePath + "MULTIDC_SYNC_RESULT_" + System.currentTimeMillis() + ".txt";
      }
   }

   public void processDCDataFromSyncResult(Long resultRegID) throws DataAccessException, SQLException {
      Hashtable multiDCStatus = ADMultiDCSyncHandler.getAuditDetails(resultRegID);
      String resultTableName = "MultiDC_" + resultRegID;

      for (Properties domainProp : this.domainListProp) {
         for (String dcName : (ArrayList)domainProp.get("DOMAIN_CONTROLLER_LIST")) {
            String baseTable = ADMultiDCSyncHandler.getDCTableName(dcName, this.objType);
            Properties dcprop = (Properties)multiDCStatus.get(dcName);
            if (dcprop != null) {
               Boolean isSuccess = (Boolean)dcprop.get("IS_SUCCESS");
               if (baseTable != null && isSuccess) {
                  try {
                     Table table = Table.getTable(baseTable);
                     Table joinTable = Table.getTable(resultTableName);
                     Join join = new Join(table, joinTable, new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 2);
                     SelectQuery query = new SelectQueryImpl(table);
                     query.addJoin(join);
                     query.addSelectColumn(Column.getColumn(baseTable, "UNIQUE_ID"));
                     query.addSelectColumn(Column.getColumn(resultTableName, "UNIQUE_ID"));

                     for (Object object : this.attributeList) {
                        Properties prop = (Properties)object;
                        String columnName = (String)prop.get("ATTRIB_COLUMN_NAME");
                        if (!columnName.equalsIgnoreCase("DOMAIN_CONTROLLER_NAME")) {
                           query.addSelectColumn(Column.getColumn(baseTable, columnName));
                        }
                     }

                     ArrayList<Join> joinList = new ArrayList<>();
                     joinList.add(join);
                     QueryOptimizer queryOptimizer = new QueryOptimizer(
                        baseTable, joinList, Arrays.asList("UNIQUE_ID"), null, DBHandler.getPersistence(), QueryOptimizer.READ_LIMIT, true
                     );

                     while (queryOptimizer.hasNext()) {
                        Criteria criteria = queryOptimizer.next();
                        query.setCriteria(criteria);
                        DataObject dataObject = CommonUtil.getPersistence().get(query);
                        Iterator iterator = dataObject.getRows(baseTable);

                        while (iterator.hasNext()) {
                           Row row = (Row)iterator.next();
                           Properties properties = new Properties();
                           Object obj = row.get("UNIQUE_ID");
                           properties.put("unique_id", obj.toString());

                           for (Object objectx : this.attributeList) {
                              Properties prop = (Properties)objectx;
                              String ldapName = (String)prop.get("ATTRIB_LDAP_NAME");
                              String columnName = (String)prop.get("ATTRIB_COLUMN_NAME");
                              if (!columnName.equalsIgnoreCase("DOMAIN_CONTROLLER_NAME")) {
                                 obj = row.get(columnName);
                                 if (obj != null) {
                                    properties.put(ldapName, obj.toString());
                                 }
                              }
                           }

                           this.addRow(properties, dcName);
                        }
                     }
                  } catch (Exception var29) {
                     LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var29);
                  }
               }
            }
         }
      }
   }

   public void processDCData(Long resultRegID) throws DataAccessException, SQLException {
      this.processDCDataFromSyncResult(resultRegID);
      String resultTableName = "MultiDC_" + resultRegID;

      try {
         ArrayList tableNameList = new ArrayList();
         tableNameList.add(this.baseTable);
         tableNameList.add(resultTableName);
         Table table = Table.getTable(this.baseTable);
         SelectQuery query = new SelectQueryImpl(table);
         Table joinTable = Table.getTable(resultTableName);
         Join join = new Join(table, joinTable, new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 2);
         Column idColumn = Column.getColumn(this.baseTable, "UNIQUE_ID");
         query.addJoin(join);
         query.addSelectColumn(idColumn);
         query.addSelectColumn(Column.getColumn(resultTableName, "UNIQUE_ID"));
         ArrayList<String> syncColumns = new ArrayList<>();
         ArrayList<Join> joinList = new ArrayList<>();
         joinList.add(join);
         QueryOptimizer queryOptimizer = new QueryOptimizer(
            this.baseTable, joinList, Arrays.asList("UNIQUE_ID"), null, DBHandler.getPersistence(), QueryOptimizer.READ_LIMIT, true
         );

         for (Object object : this.attributeList) {
            Properties prop = (Properties)object;
            String tableName = (String)prop.get("TABLE_NAME");
            String columnName = (String)prop.get("ATTRIB_COLUMN_NAME");
            if (!tableNameList.contains(tableName)) {
               Table joinTable1 = Table.getTable(tableName);
               Join join1 = new Join(table, joinTable1, new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 2);
               query.addJoin(join1);
               query.addSelectColumn(Column.getColumn(tableName, "UNIQUE_ID"));
               tableNameList.add(tableName);
            }

            query.addSelectColumn(Column.getColumn(tableName, columnName));
            syncColumns.add(columnName);
         }

         while (queryOptimizer.hasNext()) {
            Criteria criteria = queryOptimizer.next();
            query.setCriteria(criteria);
            RelationalAPI relationalAPI = RelationalAPI.getInstance();
            Connection connection = null;
            DataSet dataSet = null;

            try {
               connection = relationalAPI.getConnection();
               dataSet = relationalAPI.executeQuery(query, connection);
               String dcName = null;

               while (dataSet.next()) {
                  Properties properties = new Properties();
                  Object obj = dataSet.getValue("UNIQUE_ID");
                  properties.put("unique_id", obj.toString());
                  if (syncColumns.contains("LAST_LOGON_TIME")) {
                     obj = dataSet.getValue("LAST_LOGON_TIME");
                     if (obj != null) {
                        properties.put("lastLogon", obj.toString());
                     }
                  }

                  if (syncColumns.contains("LAST_LOGON_TIMESTAMP")) {
                     obj = dataSet.getValue("LAST_LOGON_TIMESTAMP");
                     if (obj != null) {
                        properties.put("lastLogonTimestamp", obj.toString());
                     }
                  }

                  obj = dataSet.getValue("DOMAIN_CONTROLLER_NAME");
                  if (obj != null) {
                     dcName = obj.toString();
                  }

                  if (syncColumns.contains("BAD_PASSWORD_TIME")) {
                     obj = dataSet.getValue("BAD_PASSWORD_TIME");
                     if (obj != null) {
                        properties.put("badPasswordTime", obj.toString());
                     }
                  }

                  this.addRow(properties, dcName);
               }
            } finally {
               if (dataSet != null) {
                  dataSet.close();
               }

               if (connection != null) {
                  connection.close();
               }
            }
         }
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var23);
      }

      this.processData();
      this.upsertMultiDCProcessedData();
      if (this.tempTableName != null) {
         DataAccess.dropTable(this.tempTableName);
         DataAccess.dropTable(resultTableName);
      }
   }

   public void upsertMultiDCProcessedData() {
      try {
         ArrayList columns = this.colList.get(this.baseTable);
         Properties domainProperties = this.domainListProp.get(0);
         String domainId = domainProperties.get("DOMAIN_ID").toString();
         ArrayList<String> sql = new ArrayList<>();
         Join join = new Join(this.baseTable, this.tempTableName, new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 2);
         ArrayList<Join> joinList = new ArrayList<>();
         joinList.add(join);
         String key = domainId + "_" + this.baseTable;
         QueryOptimizer queryOptimizer = new QueryOptimizer(
            this.baseTable, joinList, Arrays.asList("UNIQUE_ID"), null, DBHandler.getPersistence(), QueryOptimizer.UPSERT_LIMIT, true
         );

         while (queryOptimizer.hasNext()) {
            Criteria criteria = queryOptimizer.next();
            String updateSql = this.queryGenerator.getUpdateQuery(this.baseTable, this.tempTableName, columns, Arrays.asList("UNIQUE_ID"), null, criteria);
            sql.add(updateSql);
            if (sql.size() == QueryOptimizer.QUERY_BATCH_LIMIT) {
               ADSyncDBDump.dbDump(key, sql);
               sql = new ArrayList<>();
            }
         }

         if (sql.size() > 0) {
            ADSyncDBDump.dbDump(key, sql);
            sql = new ArrayList<>();
         }

         this.colList.remove(this.baseTable);

         for (String tb : this.colList.keySet()) {
            key = domainId + "_" + tb;
            columns = this.colList.get(tb);
            join = new Join(tb, this.tempTableName, new String[]{"UNIQUE_ID"}, new String[]{"UNIQUE_ID"}, 2);
            joinList = new ArrayList<>();
            joinList.add(join);
            queryOptimizer = new QueryOptimizer(tb, joinList, Arrays.asList("UNIQUE_ID"), null, DBHandler.getPersistence(), QueryOptimizer.UPSERT_LIMIT, true);

            while (queryOptimizer.hasNext()) {
               Criteria criteria = queryOptimizer.next();
               String updateSql = this.queryGenerator.getUpdateQuery(tb, this.tempTableName, columns, Arrays.asList("UNIQUE_ID"), null, criteria);
               sql.add(updateSql);
               if (sql.size() == QueryOptimizer.QUERY_BATCH_LIMIT) {
                  ADSyncDBDump.dbDump(key, sql);
                  sql = new ArrayList<>();
               }
            }

            if (sql.size() > 0) {
               ADSyncDBDump.dbDump(key, sql);
               sql = new ArrayList<>();
            }

            if (!columns.contains("UNIQUE_ID")) {
               columns.add("UNIQUE_ID");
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
               String insertSql = this.queryGenerator.getInsertQuery(tb, this.tempTableName, columns, "UNIQUE_ID", criteria);
               sql.add(insertSql);
               if (sql.size() == QueryOptimizer.QUERY_BATCH_LIMIT) {
                  ADSyncDBDump.dbDump(key, sql);
                  sql = new ArrayList<>();
               }
            }

            if (sql.size() > 0) {
               ADSyncDBDump.dbDump(key, sql);
            }
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var13);
      }
   }

   private void processData() {
      try {
         this.tempTableName = "MultiDCResultTemp_" + System.currentTimeMillis();
         LOGGER.log(Level.INFO, "Starting processData");
         this.writeToFile();
         this.uvhIDvsObjMultiDCprop = new Hashtable();
         createMDCTempTable(this.tempTableName, getMultiDCTableColumns(this.attributeList));
         this.dumpToTable(this.tempTableName);
         this.deleteFile();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var2);
      }
   }

   private void deleteFile() {
      try {
         if (this.fileName != null) {
            File file = new File(this.fileName);
            boolean del = file.delete();
            if (!del) {
               LOGGER.log(Level.INFO, "unable to delete file:: " + this.fileName);
            }
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var3);
      }
   }

   private void dumpToTable(String tableName) throws SQLException {
      String sql = null;
      if (this.fileName != null) {
         try {
            File file = new File(this.fileName);
            if (file.length() != 0L) {
               String columns = getColumnOrder(this.columnOrder);
               String filePath = file.getCanonicalPath();
               filePath = filePath.replace('\\', '/');
               sql = this.queryGenerator.loadDataQuery(tableName, columns, filePath, "\t", "\n", "\"", null);
               this.queryGenerator.dumpDatainTable(sql, filePath);
            }
         } catch (Exception var6) {
            LOGGER.log(Level.INFO, "Exception while Dumping the file with sql : " + sql + " with exception: " + var6);
         }
      }
   }

   public static String getColumnOrder(ArrayList columnOrder) {
      StringBuilder sb = new StringBuilder();

      try {
         for (int i = 0; i < columnOrder.size(); i++) {
            if (i != 0) {
               sb.append(",");
            }

            sb.append(columnOrder.get(i));
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var3);
      }

      return sb.toString();
   }

   public static void createMDCTempTable(String tableName, Hashtable columns) throws Exception {
      TableDefinition tempTableDef = new TableDefinition();
      tempTableDef.setTableName(tableName);
      ColumnDefinition tempColDef = new ColumnDefinition();
      tempColDef.setColumnName("UNIQUE_ID");
      tempColDef.setDataType("BIGINT");
      tempColDef.setMaxLength(50);
      tempColDef.setNullable(true);
      tempTableDef.addColumnDefinition(tempColDef);
      Enumeration e = columns.keys();

      while (e.hasMoreElements()) {
         String tn = (String)e.nextElement();
         ArrayList cols = (ArrayList)columns.get(tn);
         TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tn);

         for (int i = 0; cols != null && i < cols.size(); i++) {
            String colName = (String)cols.get(i);
            List existCol = tempTableDef.getColumnNames();
            if (existCol == null) {
               existCol = new ArrayList();
            }

            if (!existCol.contains(colName)) {
               ColumnDefinition colDef = tableDef.getColumnDefinitionByName(colName);
               tempColDef = new ColumnDefinition();
               tempColDef.setColumnName(colDef.getColumnName());
               tempColDef.setDescription(colDef.getDescription());
               tempColDef.setDataType(colDef.getDataType());
               tempColDef.setMaxLength(colDef.getMaxLength());
               tempColDef.setNullable(colDef.isNullable());
               tempTableDef.addColumnDefinition(tempColDef);
            }
         }
      }

      PrimaryKeyDefinition pkDef = new PrimaryKeyDefinition();
      pkDef.setName(tableName + "_pk");
      pkDef.addColumnName("UNIQUE_ID");
      pkDef.setTableName(tableName);
      tempTableDef.setPrimaryKey(pkDef);
      tempTableDef.setModuleName("adsf");
      DataAccess.createTable("adsf", tempTableDef, "TYPE=MyISAM");
   }

   public static Hashtable getMultiDCTableColumns(ArrayList attributeList) {
      Hashtable hash = new Hashtable();

      for (Object object : attributeList) {
         Properties attributeProp = (Properties)object;
         String tableName = attributeProp.getProperty("TABLE_NAME");
         String columnName = attributeProp.getProperty("ATTRIB_COLUMN_NAME");
         ArrayList columns = (ArrayList)hash.get(tableName);
         if (columns == null) {
            columns = new ArrayList();
            columns.add("UNIQUE_ID");
            hash.put(tableName, columns);
         }

         columns.add(columnName);
      }

      return hash;
   }

   private void writeToFile() throws IOException {
      PrintWriter writer = null;
      OutputStreamWriter oStreamWriter = null;
      FileOutputStream fStream = null;

      try {
         fStream = new FileOutputStream(this.fileName, false);
         oStreamWriter = new OutputStreamWriter(fStream, this.queryGenerator.getFileEncoding());
         writer = new PrintWriter(oStreamWriter, false);
         Hashtable attributeProps = getMultiDCTableAttribProps(this.attributeList);
         Enumeration enumeration = this.uvhIDvsObjMultiDCprop.keys();

         while (enumeration.hasMoreElements()) {
            String uniqueId = (String)enumeration.nextElement();
            Hashtable values = (Hashtable)this.uvhIDvsObjMultiDCprop.get(uniqueId);
            String rowString = this.getRowString(uniqueId, values, attributeProps, this.queryGenerator.getFieldDelimiter());
            writer.println(rowString);
         }

         writer.flush();
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var12);
      } finally {
         if (writer != null) {
            fStream.close();
            oStreamWriter.close();
            writer.close();
         }
      }
   }

   private String getRowString(String guid, Hashtable attributeValues, Hashtable attributeProps, String fieldSeperator) {
      this.columnOrder.clear();
      this.columnOrder.add("UNIQUE_ID");
      StringBuilder rowString = new StringBuilder(guid);
      QueryGenerator queryGenerator = ADSyncUtil.getQueryGeneratorClass();
      String nullValue = queryGenerator.getDBNullValue();
      Enumeration e = attributeProps.keys();

      while (e.hasMoreElements()) {
         String tableName = (String)e.nextElement();

         for (Object object : (ArrayList)attributeProps.get(tableName)) {
            Properties p = (Properties)object;
            String ldapName = p.getProperty("ATTRIB_LDAP_NAME");
            String colName = p.getProperty("ATTRIB_COLUMN_NAME");
            if (ldapName.equalsIgnoreCase("DAYS_SINCE_LAST_LOGON")) {
               Long value = (Long)attributeValues.get("lastLogon");

               try {
                  if (value == null) {
                     value = this.zeroValue;
                  }
               } catch (Exception var18) {
                  LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var18);
                  value = this.zeroValue;
               }

               rowString.append(fieldSeperator).append(value);
               this.columnOrder.add(colName);
            } else if (!ldapName.equalsIgnoreCase("UNIQUE_ID")) {
               String values = (String)attributeValues.get(ldapName);
               if (values != null && values.length() != 0) {
                  values = queryGenerator.getEscapedString(values);
               } else {
                  values = nullValue;
               }

               if (!this.columnOrder.contains(p.getProperty("ATTRIB_COLUMN_NAME"))) {
                  rowString.append(fieldSeperator).append(values);
                  this.columnOrder.add(colName);
               }
            }
         }
      }

      return rowString.toString();
   }

   public static Hashtable getMultiDCTableAttribProps(ArrayList attributeList) {
      Hashtable hash = new Hashtable();

      for (Object object : attributeList) {
         Properties attributeProp = (Properties)object;
         String tableName = attributeProp.getProperty("TABLE_NAME");
         ArrayList columns = (ArrayList)hash.get(tableName);
         if (columns == null) {
            columns = new ArrayList();
            hash.put(tableName, columns);
         }

         columns.add(attributeProp);
      }

      return hash;
   }

   public synchronized void addRow(Properties prop, String dcName) {
      try {
         String uniqueId = getUniqueId(prop);
         if (uniqueId == null) {
            return;
         }

         Hashtable attributeValues = (Hashtable)this.uvhIDvsObjMultiDCprop.get(uniqueId);
         if (attributeValues == null) {
            attributeValues = new Hashtable();
            attributeValues.put("unique_id", uniqueId);
         }

         for (Object object : this.attributeList) {
            Properties properties = (Properties)object;
            String ldapName = properties.getProperty("ATTRIB_LDAP_NAME");
            String currentVal = (String)attributeValues.get(ldapName);
            if (currentVal == null) {
               currentVal = (String)this.getInitialValue(ldapName);
               attributeValues.put(ldapName, currentVal);
            }

            String nativeValues = (String)prop.get(ldapName);
            if (nativeValues == null) {
               nativeValues = this.intialZero;
            }

            if (ldapName.equalsIgnoreCase("logonCount") || ldapName.equalsIgnoreCase("badPwdCount")) {
               long curVal = Long.parseLong(currentVal);
               long nativeVal = Long.parseLong(nativeValues);
               curVal += nativeVal;
               currentVal = String.valueOf(curVal);
            } else if (ldapName.equalsIgnoreCase("lastLogon") || ldapName.equalsIgnoreCase("lastLogonTimestamp")) {
               long curVal = Long.parseLong(currentVal);
               long nativeLLT = Long.parseLong(nativeValues);
               if (curVal < nativeLLT) {
                  curVal = nativeLLT;
                  if (dcName != null && !dcName.isEmpty()) {
                     attributeValues.put("distinguishedName", dcName);
                  }
               }

               currentVal = String.valueOf(curVal);
            } else if (ldapName.equalsIgnoreCase("badPasswordTime") || ldapName.equalsIgnoreCase("pwdLastSet")) {
               long curVal = Long.parseLong(currentVal);
               long nativeBPT = Long.parseLong(nativeValues);
               if (curVal < nativeBPT) {
                  curVal = nativeBPT;
               }

               currentVal = String.valueOf(curVal);
            }

            attributeValues.put(ldapName, currentVal);
         }

         this.uvhIDvsObjMultiDCprop.put(uniqueId, attributeValues);
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var15);
      }
   }

   private Object getInitialValue(String ldapName) {
      if (ldapName.equalsIgnoreCase("lastLogon") || ldapName.equalsIgnoreCase("lastLogonTimestamp") || ldapName.equalsIgnoreCase("badPasswordTime")) {
         return this.intialMinusOne;
      } else {
         return ldapName.equalsIgnoreCase("distinguishedName") ? "" : this.intialZero;
      }
   }

   public static String getUniqueId(Properties prop) {
      return (String)prop.get("unique_id");
   }
}
