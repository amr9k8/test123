package com.adventnet.db.schema.analyze;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.postgres.PostgresDBAdapter;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.db.schema.analyze.notifier.SchemaAnalyzerProgressNotifier;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.template.TemplateUtil;
import com.zoho.db.model.DataBase;
import com.zoho.db.model.ForeignKey;
import com.zoho.db.model.Index;
import com.zoho.db.model.Table;
import com.zoho.db.model.UniqueKey;
import com.zoho.db.model.ForeignKey.ForeignKeyColumn;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class SchemaComparator {
   private DataBase srcDatabase;
   private DataBase destDatabase;
   private static final Logger LOGGER = Logger.getLogger(SchemaComparator.class.getName());
   private Map<String, JSONArray> diffStrings = null;
   private DBAdapter srcDBAdapter;
   private DBAdapter dstDBAdapter;
   private DataSource srcDS;
   private DataSource dstDS;
   private SchemaComparatorHandler handler = null;
   private SchemaComparator.ComparatorType type = SchemaComparator.ComparatorType.METADATA_VS_DATABASE;
   private static final int TINYINT_MAXVALUE = 120;
   private List<TableDefinition> tableDefinitionList = new ArrayList<>();
   private SchemaAnalyzerProgressNotifier notifier = null;
   private SchemaAnalyzerUtil.DBType sourceType;
   private SchemaAnalyzerUtil.DBType dstType;
   private boolean exitOnFirstDiff = false;
   private boolean isModified = false;

   public SchemaComparator(
      SchemaComparatorObject compObj,
      DataBase srcDB,
      DataBase dstDB,
      int comparatorPoolSize,
      Map<String, JSONArray> diffStrings,
      SchemaAnalyzerProgressNotifier notifier
   ) {
      this.srcDBAdapter = compObj.getSrcDBAdapter();
      this.srcDS = compObj.getSrcDataSource();
      this.srcDatabase = srcDB;
      this.dstDBAdapter = compObj.getDestDBAdapter();
      this.dstDS = compObj.getDestDataSource();
      this.destDatabase = dstDB;
      this.handler = compObj.getComparatorHandler();
      if (this.handler != null) {
         this.handler.setComparatorType(SchemaComparator.ComparatorType.DATABASE_VS_DATABASE);
      }

      this.diffStrings = diffStrings;
      this.type = compObj.getComparatorType();
      this.notifier = notifier;
      this.sourceType = compObj.getSrcDBType();
      this.dstType = compObj.getDestDBType();
      this.exitOnFirstDiff = compObj.whetherToexitOnFirstDiff();
   }

   public SchemaComparator(
      SchemaComparatorObject compObj, List<TableDefinition> tds, DataBase srcDB, Map<String, JSONArray> diffStrings, SchemaAnalyzerProgressNotifier notifier
   ) {
      this.srcDBAdapter = compObj.getSrcDBAdapter();
      this.srcDS = compObj.getSrcDataSource();
      this.srcDatabase = srcDB;
      this.dstDBAdapter = compObj.getSrcDBAdapter();
      this.dstDS = compObj.getSrcDataSource();
      this.destDatabase = srcDB;
      this.handler = compObj.getComparatorHandler();
      if (this.handler != null) {
         this.handler.setComparatorType(SchemaComparator.ComparatorType.METADATA_VS_DATABASE);
      }

      this.diffStrings = diffStrings;
      this.type = compObj.getComparatorType();
      this.notifier = notifier;
      this.sourceType = compObj.getSrcDBType();
      this.dstType = compObj.getSrcDBType();
      this.tableDefinitionList = tds;
      this.exitOnFirstDiff = compObj.whetherToexitOnFirstDiff();
   }

   public boolean isHandlerExists() {
      return this.handler != null;
   }

   private boolean isNotifierExists() {
      return this.notifier != null;
   }

   public boolean validateTableDefinitions() throws Exception {
      List<String> tableNames = new ArrayList<>(this.getAllTableNames());
      if (this.isNotifierExists()) {
         this.notifier.initialize(tableNames.size(), tableNames);
      }

      Set<String> comparedTables = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
      boolean isDiffExists = false;

      for (TableDefinition sourceTd : this.tableDefinitionList) {
         if (!sourceTd.isTemplate() && sourceTd.creatable() && (!this.isHandlerExists() || this.handler.compareTableSchema(sourceTd.getTableName()))) {
            comparedTables.add(sourceTd.getTableName());
            isDiffExists = this.compareTableVsTableDefinition(sourceTd, this.sourceType, sourceTd.getTableName(), this.dstType);
            if (isDiffExists && this.exitOnFirstDiff) {
               return isDiffExists;
            }
         } else {
            LOGGER.log(
               Level.INFO,
               "Skipped tableVsTableDefinition for the table ["
                  + sourceTd.getTableName()
                  + " since it is "
                  + (sourceTd.isTemplate() ? "a template-table" : "non-creatable")
            );
         }

         if (this.isNotifierExists()) {
            this.notifier.updateProgress(sourceTd.getTableName());
         }
      }

      for (String tableName : this.destDatabase.getAllTableNames()) {
         if (!comparedTables.contains(tableName)) {
            TableDefinition tabDef = MetaDataUtil.getTableDefinitionByName(tableName);
            if (tabDef != null && tabDef.isTemplate() && !tabDef.getTableName().equalsIgnoreCase(tableName)) {
               tabDef = TemplateUtil.createTableDefnForTemplateInstance(tabDef, tableName.substring(tabDef.getTableName().length() + 1));
            }

            isDiffExists = this.compareTableVsTableDefinition(tabDef, this.sourceType, tableName, this.dstType);
            if (isDiffExists && this.exitOnFirstDiff) {
               return isDiffExists;
            }

            if (this.isNotifierExists()) {
               this.notifier.updateProgress(tableName);
            }
         }
      }

      LOGGER.log(Level.INFO, "FINAL DIFF strings :: " + this.diffStrings);
      if (this.isNotifierExists()) {
         this.notifier.printMessage("Schema Analysis completed successfully!!");
      }

      return this.isModified;
   }

   protected void addToTableVsDiffMap(String tabName, JSONObject obj) {
      if (!this.isHandlerExists() || !this.handler.isDiffIgnorable(tabName, obj)) {
         if (this.diffStrings.get(tabName) == null) {
            this.diffStrings.put(tabName, new JSONArray());
         }

         JSONArray arr = this.diffStrings.get(tabName);
         arr.put(obj);
         this.diffStrings.put(tabName, arr);
      }
   }

   private Set<String> getAllTableNames() {
      Set<String> tableNames = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
      if (this.type == SchemaComparator.ComparatorType.DATABASE_VS_DATABASE) {
         tableNames.addAll(this.srcDatabase.getAllTableNames());
      } else {
         for (TableDefinition td : this.tableDefinitionList) {
            tableNames.add(td.getTableName());
         }
      }

      for (String tableName : this.destDatabase.getAllTableNames()) {
         if (!tableNames.contains(tableName)) {
            tableNames.add(tableName);
         }
      }

      return tableNames;
   }

   public boolean validateSchemas() throws Exception {
      Set<String> comparedTables = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
      List<String> tableNames = new ArrayList<>(this.getAllTableNames());
      if (this.isNotifierExists()) {
         this.notifier.initialize(tableNames.size(), tableNames);
      }

      boolean isDiffExists = false;

      for (String tableName : this.srcDatabase.getAllTableNames()) {
         if (this.isHandlerExists() && !this.handler.compareTableSchema(tableName)) {
            LOGGER.info("Skipping table name [" + tableName + "] for validating.");
         } else {
            comparedTables.add(tableName);
            LOGGER.info("Submitting table name [" + tableName + "] for validating.");
            SchemaComparator.DiffGenerator diffGenerator = new SchemaComparator.DiffGenerator(
               this.srcDatabase.getTable(tableName), this.sourceType, this.destDatabase.getTable(tableName), this.dstType
            );
            isDiffExists = diffGenerator.compare();
            if (isDiffExists && this.exitOnFirstDiff) {
               return isDiffExists;
            }
         }

         if (this.isNotifierExists()) {
            this.notifier.updateProgress(tableName);
         }
      }

      for (String tableName : this.destDatabase.getAllTableNames()) {
         if (!comparedTables.contains(tableName)
            && !tableName.equalsIgnoreCase("DBMProcessStats")
            && (!this.isHandlerExists() || this.handler.compareTableSchema(tableName))) {
            LOGGER.info("Submitting table name [" + tableName + "] for validating..");
            SchemaComparator.DiffGenerator diffGenerator = new SchemaComparator.DiffGenerator(
               this.srcDatabase.getTable(tableName), this.sourceType, this.destDatabase.getTable(tableName), this.dstType
            );
            isDiffExists = diffGenerator.compare();
            if (isDiffExists && this.exitOnFirstDiff) {
               return isDiffExists;
            }

            if (this.isNotifierExists()) {
               this.notifier.updateProgress(tableName);
            }
         }
      }

      if (this.isNotifierExists()) {
         this.notifier.printMessage("Schema Comparison completed successfully!!");
      }

      return this.isModified;
   }

   protected boolean compareTableVsTableDefinition(
      TableDefinition sourceTd, SchemaAnalyzerUtil.DBType sourceType, String dstTableName, SchemaAnalyzerUtil.DBType dstType
   ) throws Exception {
      Table dstTable = this.destDatabase.getTable(dstTableName.toLowerCase(Locale.ENGLISH));
      if (dstTable == null && sourceTd == null) {
         LOGGER.severe("Table & Table Definition provided for schema comparator is null.");
         throw new IllegalArgumentException("Table & Table Definition provided for schema comparator is null.");
      } else {
         SchemaComparator.DiffGenerator diffGenerator = new SchemaComparator.DiffGenerator(sourceTd, sourceType, dstTable, dstType);
         return diffGenerator.compare();
      }
   }

   public static enum ComparatorType {
      DATABASE_VS_DATABASE,
      METADATA_VS_DATABASE;
   }

   protected class DiffGenerator {
      private final Table srcTable;
      private final Table destTable;
      private TableDefinition sourceTd;
      private String tableName;
      private final SchemaAnalyzerUtil.DBType srcDBType;
      private final SchemaAnalyzerUtil.DBType dstDBType;
      private Map<String, String> fkIdxVsMap = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
      private List<String> srcPKColumns = new ArrayList<>();
      private List<String> destPKColumns = new ArrayList<>();

      public DiffGenerator(Table srcTable, SchemaAnalyzerUtil.DBType srcType, Table destTable, SchemaAnalyzerUtil.DBType dstType) {
         this.tableName = srcTable != null ? srcTable.getName() : destTable.getName();
         this.srcTable = srcTable;
         this.destTable = destTable;
         this.srcDBType = srcType;
         this.dstDBType = dstType;
      }

      public DiffGenerator(TableDefinition td, SchemaAnalyzerUtil.DBType srcType, Table dstTable, SchemaAnalyzerUtil.DBType dstType) {
         this.tableName = td != null ? td.getTableName() : dstTable.getName();
         this.srcTable = null;
         this.sourceTd = td;
         this.destTable = dstTable;
         this.srcDBType = srcType;
         this.dstDBType = dstType;
      }

      public boolean compare() throws Exception {
         try {
            if (this.sourceTd != null) {
               this.compareTableVsTableDefinition();
            } else {
               this.compareTables();
            }

            return this.isModified();
         } catch (Throwable var2) {
            var2.printStackTrace();
            throw new Exception(var2);
         }
      }

      private void checkForAbandonedChild() throws Exception {
         if (!SchemaAnalyzerUtil.getConfiguration().isAbandonedRowsCheckEnabled()) {
            SchemaComparator.LOGGER.fine("Abandoned row checking is skipped due to configuration given in schema_analyzer.conf");
         } else {
            List<ForeignKeyDefinition> fkDefs = MetaDataUtil.getTableDefinitionByName(this.tableName).getForeignKeyList();

            for (int i = 0; i < fkDefs.size(); i++) {
               boolean isParentExists = true;
               Set<String> colSet = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
               colSet.addAll(fkDefs.get(i).getFkColumns());

               try (Connection conn = SchemaComparator.this.dstDS.getConnection()) {
                  isParentExists = SchemaComparator.this.dstDBAdapter
                     .isTablePresentInDB(
                        conn,
                        SchemaAnalyzerUtil.getSchema(SchemaComparator.this.dstDBAdapter.getSQLGenerator().getSchemaQuery(), conn),
                        fkDefs.get(i).getMasterTableName()
                     );
                  List<String> colListFromDB = SchemaComparator.this.dstDBAdapter.getColumnNamesFromDB(this.tableName, null, conn.getMetaData());
                  Set<String> colSetFromDB = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                  colSetFromDB.addAll(colListFromDB);
                  if (!isParentExists) {
                     SchemaComparator.LOGGER
                        .warning("Skipping checkForAbandonedChild for the Foreignkey definition because parent table is not present:: " + fkDefs.get(i));
                  } else if (!colSetFromDB.containsAll(colSet)) {
                     SchemaComparator.LOGGER
                        .warning(
                           "Skipping checkForAbandonedChild for the Foreignkey definition because the following columns does not exists:: "
                              + fkDefs.get(i)
                              + " The columns are:: "
                              + colSet
                        );
                  } else if (fkDefs.get(i).getMasterTableName().equalsIgnoreCase(fkDefs.get(i).getSlaveTableName())) {
                     SchemaComparator.LOGGER
                        .warning(
                           "Skipping checkForAbandonedChild for the Foreignkey definition because both parent and child tables are same:: " + fkDefs.get(i)
                        );
                  } else {
                     List<String> tableNames = new ArrayList<>();
                     tableNames.add(fkDefs.get(i).getSlaveTableName());
                     tableNames.add(fkDefs.get(i).getMasterTableName());
                     SelectQuery sq = new SelectQueryImpl(
                        com.adventnet.ds.query.Table.getTable(fkDefs.get(i).getSlaveTableName(), fkDefs.get(i).getSlaveTableName())
                     );
                     List<String> pkColumns = MetaDataUtil.getTableDefinitionByName(fkDefs.get(i).getSlaveTableName()).getPrimaryKey().getColumnList();

                     for (String columnName : pkColumns) {
                        Column column = Column.getColumn(fkDefs.get(i).getSlaveTableName(), columnName);
                        sq.addSelectColumn(column);
                     }

                     Join join = new Join(
                        fkDefs.get(i).getSlaveTableName(),
                        fkDefs.get(i).getMasterTableName(),
                        fkDefs.get(i).getFkColumns().toArray(new String[fkDefs.get(i).getFkColumns().size()]),
                        fkDefs.get(i).getFkRefColumns().toArray(new String[fkDefs.get(i).getFkRefColumns().size()]),
                        fkDefs.get(i).getSlaveTableName(),
                        fkDefs.get(i).getMasterTableName(),
                        1
                     );
                     sq.addJoin(join);
                     Criteria criteria = null;

                     for (String columnName : fkDefs.get(i).getFkRefColumns()) {
                        Column column = Column.getColumn(fkDefs.get(i).getMasterTableName(), columnName);
                        criteria = criteria == null ? new Criteria(column, null, 0) : criteria.and(column, null, 0);
                     }

                     if (criteria != null) {
                        for (String columnName : fkDefs.get(i).getFkColumns()) {
                           Column column = Column.getColumn(fkDefs.get(i).getSlaveTableName(), columnName);
                           criteria = criteria.and(column, null, 1);
                        }
                     }

                     sq.setCriteria(criteria);
                     sq = (SelectQuery)RelationalAPI.getInstance().getModifiedQuery((Query)sq.clone());
                     RelationalAPI.getInstance().setDataType(sq);
                     DataSet ds = null;

                     try {
                        ds = RelationalAPI.getInstance().executeQuery(sq, conn);
                        DataObject dobj = new WritableDataObject(ds);
                        if (!dobj.isEmpty()) {
                           Iterator itr = dobj.getRows(fkDefs.get(i).getSlaveTableName());
                           JSONArray jsonArr = new JSONArray();

                           while (itr.hasNext()) {
                              Row row = (Row)itr.next();
                              JSONObject pkJsonObj = new JSONObject();

                              for (String pkCol : pkColumns) {
                                 pkJsonObj.put(pkCol, row.get(pkCol));
                              }

                              jsonArr.put(pkJsonObj);
                           }

                           this.addDiff(
                              this.sourceTd.getModuleName(), this.sourceTd.getTableName(), "abandoned_childrows", fkDefs.get(i).getName(), "", jsonArr
                           );
                        }
                     } finally {
                        if (ds != null) {
                           ds.close();
                        }
                     }
                  }
               }
            }
         }
      }

      private JSONObject getDiffObject(String modName, String tabName, String diffType, String name, Object source, Object dest) throws JSONException {
         JSONObject obj = new JSONObject();
         obj.put("modulename", modName);
         obj.put("tablename", tabName);
         obj.put("difftype", diffType);
         obj.put("name", name);
         this.appendDiff(obj, source, dest);
         return obj;
      }

      private void addDiff(String modName, String tabName, String diffType, String name, Object source, Object dest) throws JSONException {
         JSONObject obj = this.getDiffObject(modName, tabName, diffType, name, source, dest);
         SchemaComparator.this.addToTableVsDiffMap(tabName, obj);
         this.setModified(true);
      }

      private void compareTableVsTableDefinition() throws Exception {
         SchemaComparator.LOGGER.info("Started validating table definition " + this.tableName);
         if (SchemaComparator.this.isHandlerExists()) {
            SchemaComparator.this.handler.preInvoke(this.tableName);
         }

         if (this.compareTableVsTableDefintionAttributes()) {
            SchemaComparator.LOGGER.fine("Started validating PK columns of the table " + this.tableName);
            if ((!SchemaComparator.this.isHandlerExists() || SchemaComparator.this.handler.comparePKColumns(this.tableName))
               && !this.comparePKColumns(this.destTable.getPrimaryKey().getPkColumnNames(), this.sourceTd.getPrimaryKey().getColumnList())) {
               this.addDiff(
                  this.sourceTd.getModuleName(),
                  this.sourceTd.getTableName(),
                  "primary_key_columns",
                  this.sourceTd.getPrimaryKey().getName(),
                  this.sourceTd.getPrimaryKey().getColumnList(),
                  this.destTable.getPrimaryKey().getPkColumnNames()
               );
            }

            if (!SchemaComparator.this.isHandlerExists() || SchemaComparator.this.handler.compareColumns(this.tableName)) {
               this.compareDbVsMetadata_Columns();
            }

            if (!SchemaComparator.this.isHandlerExists() || SchemaComparator.this.handler.compareFKConstrains(this.tableName)) {
               this.compareTableVsTableDefinition_ForeignKeys(this.destTable, this.sourceTd);
            }

            if (!SchemaComparator.this.isHandlerExists() || SchemaComparator.this.handler.compareIndexes(this.tableName)) {
               this.compareTableVsTableDefinition_Index();
            }

            if (!SchemaComparator.this.isHandlerExists() || SchemaComparator.this.handler.compareUniqueConstraints(this.tableName)) {
               this.compareTableVsTableDefinition_Unique();
            }

            this.checkForAbandonedChild();
         }

         if (SchemaComparator.this.isHandlerExists()) {
            SchemaComparator.this.handler.postInvoke(this.tableName, SchemaComparator.this.diffStrings.get(this.tableName));
         }
      }

      private void compareTables() throws Exception {
         SchemaComparator.LOGGER.info("Started validating table " + this.tableName);
         if (SchemaComparator.this.isHandlerExists()) {
            SchemaComparator.this.handler.preInvoke(this.tableName);
         }

         if (this.compareTableAttributes()) {
            SchemaComparator.LOGGER.fine("Started validating PK columns of the table " + this.tableName);
            if ((!SchemaComparator.this.isHandlerExists() || SchemaComparator.this.handler.comparePKColumns(this.tableName))
               && !this.comparePKColumns(this.srcTable.getPrimaryKey().getPkColumnNames(), this.destTable.getPrimaryKey().getPkColumnNames())) {
               this.addDiff(
                  "",
                  this.tableName,
                  "primary_key_columns",
                  this.tableName,
                  this.srcTable.getPrimaryKey().getPkColumnNames(),
                  this.destTable.getPrimaryKey().getPkColumnNames()
               );
            }

            if (!SchemaComparator.this.isHandlerExists() || SchemaComparator.this.handler.compareColumns(this.tableName)) {
               this.compareColumns();
            }

            if (!SchemaComparator.this.isHandlerExists() || SchemaComparator.this.handler.compareFKConstrains(this.tableName)) {
               this.compareForeignKeys(this.srcTable, this.destTable);
            }

            if (!SchemaComparator.this.isHandlerExists() || SchemaComparator.this.handler.compareIndexes(this.tableName)) {
               this.compareIndex();
            }

            if (!SchemaComparator.this.isHandlerExists() || SchemaComparator.this.handler.compareUniqueConstraints(this.tableName)) {
               this.compareUnique();
            }
         }

         if (SchemaComparator.this.isHandlerExists()) {
            SchemaComparator.this.handler.postInvoke(this.tableName, SchemaComparator.this.diffStrings.get(this.tableName));
         }
      }

      private void compareColumns() throws Exception {
         SchemaComparator.LOGGER.fine("Started validating table columns " + this.tableName);
         List<String> comparedColumnNames = new ArrayList<>();

         for (com.zoho.db.model.Column srcColumn : this.srcTable.getColumns()) {
            com.zoho.db.model.Column destCol = null;
            comparedColumnNames.add(srcColumn.getName());

            try {
               destCol = this.destTable.getColumn(srcColumn.getName());
            } catch (IllegalArgumentException var7) {
            }

            this.compareColumns(srcColumn, destCol);
         }

         for (com.zoho.db.model.Column destColumn : this.destTable.getColumns()) {
            if (!comparedColumnNames.contains(destColumn.getName())) {
               com.zoho.db.model.Column srcCol = null;

               try {
                  srcCol = this.srcTable.getColumn(destColumn.getName());
               } catch (IllegalArgumentException var6) {
               }

               this.compareColumns(srcCol, destColumn);
            }
         }
      }

      private void compareDbVsMetadata_Columns() throws Exception {
         SchemaComparator.LOGGER.fine("Started validating table columns " + this.tableName);
         Set<String> comparedColumnNames = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
         String sourceColName = null;
         List<ColumnDefinition> colDefList = this.sourceTd.getColumnList();
         Map<String, String> options = null;
         Connection conn = null;

         try {
            if (this.srcDBType == SchemaAnalyzerUtil.DBType.POSTGRES) {
               conn = SchemaComparator.this.srcDS.getConnection();

               for (ColumnDefinition sourceColumn : colDefList) {
                  if (sourceColumn.getDataType().equalsIgnoreCase("CHAR") || sourceColumn.getDataType().equalsIgnoreCase("NCHAR")) {
                     options = new HashMap<>(this.getMaxSizeForCiText(this.sourceTd.getTableName(), SchemaComparator.this.srcDBAdapter, conn));
                  }
               }
            }
         } finally {
            if (conn != null) {
               conn.close();
            }
         }

         for (ColumnDefinition sourceColumnx : colDefList) {
            com.zoho.db.model.Column dstCol = null;

            try {
               sourceColName = this.srcDBType == SchemaAnalyzerUtil.DBType.POSTGRES
                  ? sourceColumnx.getColumnName().toLowerCase(Locale.ENGLISH)
                  : sourceColumnx.getColumnName();
               comparedColumnNames.add(sourceColName);
               dstCol = this.destTable.getColumn(sourceColName);
            } catch (IllegalArgumentException var12) {
            }

            this.compareColumns(dstCol, sourceColumnx, options);
         }

         for (com.zoho.db.model.Column destColumn : this.destTable.getColumns()) {
            if (!comparedColumnNames.contains(destColumn.getName())) {
               ColumnDefinition destCol = null;
               comparedColumnNames.add(destColumn.getName());
               this.compareColumns(destColumn, destCol, options);
            }
         }
      }

      private boolean isMaxLengthComparable(String dataType, ColumnDefinition colDef, SchemaAnalyzerUtil.DBType dbType) {
         int maxLength = colDef.getMaxLength();
         String var5 = dataType.toUpperCase(Locale.ENGLISH);
         switch (var5) {
            case "CHAR":
            case "NCHAR":
            case "VARCHAR":
            case "NVARCHAR":
            case "CITEXT":
               return (dbType == SchemaAnalyzerUtil.DBType.POSTGRES || dbType == SchemaAnalyzerUtil.DBType.MYSQL) && maxLength < 256
                  || dbType == SchemaAnalyzerUtil.DBType.MSSQL && maxLength <= 4000 && maxLength != -1;
            case "DECIMAL":
            case "NUMERIC":
               return true;
            default:
               return false;
         }
      }

      private boolean isMaxLengthComparable(String dataType) {
         String var2 = dataType.toUpperCase(Locale.ENGLISH);
         switch (var2) {
            case "CHAR":
               return true;
            case "NCHAR":
               return true;
            case "DECIMAL":
               return true;
            case "VARCHAR":
               return true;
            case "NVARCHAR":
               return true;
            case "CITEXT":
               return true;
            case "NUMERIC":
               return true;
            default:
               return false;
         }
      }

      private Object getMaxValue(String tabName, String colName) throws SQLException, QueryConstructionException {
         RelationalAPI relapi = RelationalAPI.getInstance();
         com.adventnet.ds.query.Table table = com.adventnet.ds.query.Table.getTable(tabName);
         SelectQuery sq = new SelectQueryImpl(table);
         sq.addSelectColumn(Column.getColumn(table.getTableName(), colName).maximum());
         Connection c = null;
         DataSet ds = null;
         Object maxVal = 0;

         try {
            c = SchemaComparator.this.dstDS.getConnection();
            ds = relapi.executeQuery(sq, c);

            while (ds.next()) {
               maxVal = ds.getValue(1);
            }
         } finally {
            if (ds != null) {
               ds.close();
            }

            if (c != null) {
               c.close();
            }
         }

         return maxVal;
      }

      private String getColumnInformationAsString(ColumnDefinition col) {
         if (col == null) {
            return null;
         } else {
            StringBuffer sb = new StringBuffer("\ncolumn name :: " + col.getColumnName());
            sb.append("\n data type :: " + col.getDataType());
            sb.append("\n max size :: " + col.getMaxLength());
            sb.append("\n nullable :: " + col.isNullable());
            sb.append("\n default value :: " + (col.getDefaultValue() == null ? "" : col.getDefaultValue()));
            sb.append("\n unique :: " + col.isUnique());
            return sb.toString();
         }
      }

      private String getColumnInformationAsString(com.zoho.db.model.Column col) {
         if (col == null) {
            return null;
         } else {
            StringBuffer sb = new StringBuffer("\ncolumn name :: " + col.getName());
            sb.append("\n data type :: " + col.getType());
            sb.append("\n max size :: " + col.getMaxSize());
            sb.append("\n nullable :: " + col.isNullable());
            sb.append("\n default value :: " + (col.getDefaultValue() == null ? "" : col.getDefaultValue()));
            sb.append("\n unique :: " + col.isUnique());
            return sb.toString();
         }
      }

      private void compareColumns(com.zoho.db.model.Column destColumn, ColumnDefinition sourceCol, Map<String, String> options) throws Exception {
         boolean proceed = true;
         String columnName = destColumn != null
            ? destColumn.getName()
            : (this.srcDBType == SchemaAnalyzerUtil.DBType.POSTGRES ? sourceCol.getColumnName().toLowerCase(Locale.ENGLISH) : sourceCol.getColumnName());
         if (destColumn == null || sourceCol == null) {
            proceed = false;
            if (SchemaAnalyzerUtil.getConfiguration().getConfigurationValueAsBoolean("include.column.information")) {
               this.addDiff(
                  this.sourceTd.getModuleName(),
                  this.tableName,
                  "is_column_exists",
                  columnName,
                  this.getColumnInformationAsString(sourceCol),
                  this.getColumnInformationAsString(destColumn)
               );
            } else {
               this.addDiff(this.sourceTd.getModuleName(), this.tableName, "is_column_exists", columnName, sourceCol != null, destColumn != null);
            }
         }

         if (proceed) {
            String sourceDataType = SchemaComparator.this.srcDBAdapter.getSQLGenerator().getDBDataType(sourceCol).split("\\(")[0];
            DataTypeAliases.AliasesType dstDataTypeAlias = DataTypeAliases.getDataTypeAliases(this.dstDBType, sourceDataType.replace(" ", ""));
            String dstDataType = dstDataTypeAlias != null && dstDataTypeAlias.contains(destColumn.getType())
               ? dstDataTypeAlias.getName()
               : destColumn.getType();
            if (!this.isEquals(dstDataType, sourceDataType.replace(" ", ""))) {
               this.addDiff(this.sourceTd.getModuleName(), this.tableName, "column_data_type", columnName, sourceDataType, dstDataType);
            }

            int sourceMaxSize = sourceCol.getMaxLength();
            if (this.isMaxLengthComparable(sourceDataType, sourceCol, this.srcDBType) && this.isMaxLengthComparable(dstDataType)) {
               int dstMaxSize = this.dstDBType == SchemaAnalyzerUtil.DBType.POSTGRES && dstDataType.equalsIgnoreCase("citext")
                  ? Integer.valueOf(options.get(destColumn.getName()) != null ? options.get(destColumn.getName()) : "-1")
                  : destColumn.getMaxSize();
               if (!this.isEquals(dstMaxSize, sourceMaxSize)) {
                  this.addDiff(this.sourceTd.getModuleName(), this.tableName, "column_max_size", columnName, sourceMaxSize, dstMaxSize);
               }

               if (!this.isEquals(destColumn.getPrecision(), sourceCol.getPrecision())) {
                  this.addDiff(
                     this.sourceTd.getModuleName(), this.tableName, "column_precision", columnName, sourceCol.getPrecision(), destColumn.getPrecision()
                  );
               }
            }

            if (sourceCol.getDataType().equalsIgnoreCase("TINYINT") && this.dstDBType == SchemaAnalyzerUtil.DBType.MYSQL) {
               if (!SchemaAnalyzerUtil.getConfiguration().getConfigurationValueAsBoolean("check.tinyint.column.maxvalue")) {
                  SchemaComparator.LOGGER.info("Skipping maxvalue validation for tinyint column " + columnName + " for the table " + this.tableName);
               } else {
                  Integer maxVal = (Integer)this.getMaxValue(this.tableName, columnName);
                  SchemaComparator.LOGGER.info("max value returned for the column " + columnName + "in the table " + this.tableName + " is " + maxVal);
                  if (maxVal != null && maxVal > 120) {
                     this.addDiff(this.sourceTd.getModuleName(), this.tableName, "tinyintcolumn_maxvalue", columnName, "", maxVal);
                  }
               }
            }

            if (!this.srcPKColumns.contains(columnName.toUpperCase(Locale.ENGLISH))
               && !this.destPKColumns.contains(columnName.toUpperCase(Locale.ENGLISH))
               && (destColumn.getDefaultValue() != null && !destColumn.getDefaultValue().isEmpty() || sourceCol.getDefaultValue() != null)) {
               DataType.Type dstDataTypeIns = DataType.getDBSpecificDataType(this.dstDBType, destColumn.getType());
               String dstDefVal = dstDataTypeIns.getDefaultValueFromMetaDataString(destColumn.getDefaultValue(), dstDataTypeIns.toString());
               Object convertedDstVal = dstDataTypeIns.getDefaultValue(dstDefVal);
               Object convertedSourceVal = sourceCol.getDefaultValue();
               if (convertedSourceVal instanceof Boolean && convertedDstVal instanceof String) {
                  convertedDstVal = ((String)convertedDstVal).equalsIgnoreCase("1")
                     ? true
                     : (((String)convertedDstVal).equalsIgnoreCase("0") ? false : !((String)convertedDstVal).equalsIgnoreCase("false"));
               }

               if (convertedSourceVal instanceof Long && !(convertedDstVal instanceof Long)) {
                  if (convertedDstVal instanceof String) {
                     convertedDstVal = Long.valueOf((String)convertedDstVal);
                  }

                  if (convertedDstVal instanceof Integer) {
                     convertedDstVal = (long)((Integer)convertedDstVal).intValue();
                  }
               }

               if (convertedSourceVal instanceof Integer && !(convertedDstVal instanceof Integer) && convertedDstVal instanceof String) {
                  convertedDstVal = Integer.valueOf((String)convertedDstVal);
               }

               if (convertedSourceVal instanceof BigDecimal && !(convertedDstVal instanceof BigDecimal)) {
                  if (convertedDstVal instanceof String) {
                     convertedDstVal = Long.valueOf((String)convertedDstVal);
                     convertedDstVal = BigDecimal.valueOf((Long)convertedDstVal);
                  }

                  if (convertedDstVal instanceof Integer) {
                     convertedDstVal = BigDecimal.valueOf((long)((Integer)convertedDstVal).intValue());
                  }

                  if (convertedDstVal instanceof Long) {
                     convertedDstVal = BigDecimal.valueOf((Long)convertedDstVal);
                  }

                  if (convertedDstVal instanceof Double) {
                     convertedDstVal = BigDecimal.valueOf((Double)convertedDstVal);
                  }
               }

               if (!this.isEquals(convertedDstVal, convertedSourceVal)) {
                  this.addDiff(this.sourceTd.getModuleName(), this.tableName, "column_default_value", columnName, convertedSourceVal, convertedDstVal);
               }
            }

            if (!this.srcPKColumns.contains(columnName.toUpperCase(Locale.ENGLISH))
               && !this.destPKColumns.contains(columnName.toUpperCase(Locale.ENGLISH))
               && !this.isEquals(destColumn.isNullable(), sourceCol.isNullable())) {
               this.addDiff(this.sourceTd.getModuleName(), this.tableName, "column_nullable", columnName, sourceCol.isNullable(), destColumn.isNullable());
            }
         }
      }

      private Map<String, String> getMaxSizeForCiText(String tableName, DBAdapter dbAdapter, Connection conn) throws SQLException {
         if (this.dstDBType == SchemaAnalyzerUtil.DBType.POSTGRES) {
            PostgresDBAdapter pgDbAdapter = (PostgresDBAdapter)dbAdapter;
            return pgDbAdapter.getCitextColumnVsMaxSize(tableName.toLowerCase(Locale.ENGLISH), conn);
         } else {
            return null;
         }
      }

      private void compareTableVsTableDefinition_Index() throws JSONException, SQLException {
         SchemaComparator.LOGGER.fine("Started validating Indexes table " + this.tableName);
         List<String> comparedIndexNames = new ArrayList<>();
         if (this.sourceTd.getIndexes() != null) {
            for (IndexDefinition sourceIndex : this.sourceTd.getIndexes()) {
               String destIndexName = this.srcDBType == SchemaAnalyzerUtil.DBType.POSTGRES
                  ? sourceIndex.getName().toLowerCase(Locale.ENGLISH)
                  : sourceIndex.getName();
               comparedIndexNames.add(destIndexName);
               Index dstIndex = this.destTable.getIndex(destIndexName);
               if (this.srcDBType != SchemaAnalyzerUtil.DBType.MSSQL || dstIndex != null || this.destTable.getUniqueKey(destIndexName) == null) {
                  this.compareIndex(dstIndex, sourceIndex);
               }
            }
         }

         for (Index dstIndex : this.destTable.getIndexes()) {
            if (!comparedIndexNames.contains(dstIndex.getName())) {
               comparedIndexNames.add(dstIndex.getName());
               if (!this.fkIdxVsMap.containsKey(dstIndex.getName())
                  && (this.srcDBType != SchemaAnalyzerUtil.DBType.MSSQL || this.sourceTd.getUniqueKeyDefinitionByName(dstIndex.getName()) == null)) {
                  this.compareIndex((Index)null, dstIndex);
               }
            }
         }
      }

      private void compareIndex() throws JSONException, SQLException {
         SchemaComparator.LOGGER.fine("Started validating Indexes table " + this.tableName);
         List<String> comparedIndexNames = new ArrayList<>();

         for (Index srcIndex : this.srcTable.getIndexes()) {
            comparedIndexNames.add(srcIndex.getName());
            Index destIndex = this.destTable.getIndex(srcIndex.getName());
            if (this.srcDBType != SchemaAnalyzerUtil.DBType.MSSQL || destIndex != null || this.destTable.getUniqueKey(srcIndex.getName()) == null) {
               if (destIndex == null) {
                  String idxName = this.fkIdxVsMap.get(srcIndex.getName().toUpperCase(Locale.ENGLISH));
                  if (idxName != null) {
                     destIndex = this.destTable.getIndex(idxName);
                  }
               }

               this.compareIndex(srcIndex, destIndex);
            }
         }

         for (Index destIndex : this.destTable.getIndexes()) {
            if (!comparedIndexNames.contains(destIndex.getName())) {
               Index srcIndexx = this.srcTable.getIndex(destIndex.getName());
               if (this.dstDBType != SchemaAnalyzerUtil.DBType.MSSQL || srcIndexx != null || this.srcTable.getUniqueKey(destIndex.getName()) == null) {
                  if (srcIndexx == null) {
                     String idxName = this.fkIdxVsMap.get(destIndex.getName().toUpperCase(Locale.ENGLISH));
                     if (idxName != null) {
                        srcIndexx = this.srcTable.getIndex(idxName);
                     }
                  }

                  this.compareIndex(srcIndexx, destIndex);
               }
            }
         }
      }

      private void compareTableVsTableDefinition_Unique() throws JSONException, SQLException {
         SchemaComparator.LOGGER.fine("Started validating Indexes table " + this.tableName);
         List<String> comparedUKNames = new ArrayList<>();
         if (this.sourceTd.getUniqueKeys() != null) {
            for (UniqueKeyDefinition sourceUK : this.sourceTd.getUniqueKeys()) {
               String sourceUKName = this.srcDBType == SchemaAnalyzerUtil.DBType.POSTGRES ? sourceUK.getName().toLowerCase(Locale.ENGLISH) : sourceUK.getName();
               comparedUKNames.add(sourceUKName);
               UniqueKey dstUk = this.destTable.getUniqueKey(sourceUKName);
               if (this.srcDBType == SchemaAnalyzerUtil.DBType.MSSQL && dstUk == null && this.destTable.getIndex(sourceUKName) != null) {
                  Index dstIdx = this.destTable.getIndex(sourceUKName);
                  this.compareUK(sourceUKName, dstIdx.getName(), sourceUK.getColumns(), dstIdx.getIndexColumnNames());
               } else {
                  this.compareUK(sourceUK, dstUk);
               }
            }
         }

         for (UniqueKey destUk : this.destTable.getUniqueKeys()) {
            if (!comparedUKNames.contains(destUk.getName())) {
               this.compareUK(destUk.getName(), null, destUk.getUkColumns(), null);
            }
         }
      }

      private void compareUnique() throws JSONException, SQLException {
         SchemaComparator.LOGGER.fine("Started validating Indexes table " + this.tableName);
         List<String> comparedUKNames = new ArrayList<>();

         for (UniqueKey srcUk : this.srcTable.getUniqueKeys()) {
            comparedUKNames.add(srcUk.getName());
            UniqueKey destUk = this.destTable.getUniqueKey(srcUk.getName());
            if (this.dstDBType == SchemaAnalyzerUtil.DBType.MSSQL && destUk == null && this.destTable.getIndex(srcUk.getName()) != null) {
               Index index = this.destTable.getIndex(srcUk.getName());
               this.compareUK(srcUk.getName(), index.getName(), srcUk.getUkColumns(), index.getIndexColumnNames());
            } else {
               this.compareUK(srcUk, destUk);
            }
         }

         for (UniqueKey destUK : this.destTable.getUniqueKeys()) {
            if (!comparedUKNames.contains(destUK.getName())) {
               UniqueKey srcUkx = this.srcTable.getUniqueKey(destUK.getName());
               if (this.srcDBType == SchemaAnalyzerUtil.DBType.MSSQL && srcUkx == null && this.srcTable.getIndex(destUK.getName()) != null) {
                  Index srcIdx = this.srcTable.getIndex(destUK.getName());
                  this.compareUK(srcIdx.getName(), destUK.getName(), srcIdx.getIndexColumnNames(), destUK.getUkColumns());
               } else {
                  this.compareUK(srcUkx, destUK);
               }
            }
         }
      }

      private void compareUK(UniqueKey srcUk, UniqueKey destUk) throws JSONException {
         this.compareUK(
            srcUk != null ? srcUk.getName() : null,
            destUk != null ? destUk.getName() : null,
            srcUk != null ? srcUk.getUkColumns() : null,
            destUk != null ? destUk.getUkColumns() : null
         );
      }

      private void compareUK(UniqueKeyDefinition sourceUk, UniqueKey dstUk) throws JSONException {
         this.compareUK(
            sourceUk != null ? sourceUk.getName() : null,
            dstUk != null ? dstUk.getName() : null,
            sourceUk != null ? sourceUk.getColumns() : null,
            dstUk != null ? dstUk.getUkColumns() : null
         );
      }

      private void compareUK(String srcUKName, String destUKName, List<String> srcUKColumns, List<String> destUKColumns) throws JSONException {
         String ukName = srcUKColumns != null ? srcUKName : destUKName;
         boolean proceed = true;
         if (srcUKColumns == null || destUKColumns == null) {
            proceed = false;
            this.addDiff(
               this.sourceTd != null ? this.sourceTd.getModuleName() : "",
               this.tableName,
               "is_unique_key_exists",
               ukName,
               srcUKColumns != null ? String.join(",", srcUKColumns) : null,
               destUKColumns != null ? String.join(",", destUKColumns) : null
            );
         }

         if (proceed && !this.isEquals(srcUKColumns, destUKColumns)) {
            this.addDiff(this.sourceTd != null ? this.sourceTd.getModuleName() : "", this.tableName, "uk_columns", ukName, srcUKColumns, destUKColumns);
         }
      }

      private String getType(JSONObject obj) throws JSONException {
         String type = (String)obj.get("difftype");
         if (type.contains("column")) {
            return "column";
         } else if (type.contains("table")) {
            return "table";
         } else if (type.contains("index")) {
            return "indexkey";
         } else if (type.contains("unique")) {
            return "uniquekey";
         } else {
            return type.contains("fk") ? "foreignkey" : type;
         }
      }

      private void changeDiffTypeForIsExists(JSONObject obj, Object srcValue, Object destValue) throws JSONException {
         if (SchemaComparator.this.type.equals(SchemaComparator.ComparatorType.METADATA_VS_DATABASE)) {
            String type = this.getType(obj);
            if (srcValue != null && destValue != null) {
               if (srcValue.toString().equals("false") && destValue.toString().equals("true")) {
                  obj.put("difftype", obj.get("difftype") + "(extra_" + type + ")");
               } else if (destValue.toString().equals("false") && srcValue.toString().equals("true")) {
                  obj.put("difftype", obj.get("difftype") + "(missing_" + type + ")");
               }
            } else if (srcValue == null && destValue != null) {
               obj.put("difftype", obj.get("difftype") + "(extra_" + type + ")");
            } else if (destValue == null && srcValue != null) {
               obj.put("difftype", obj.get("difftype") + "(missing_" + type + ")");
            }
         }
      }

      private void appendDiff(JSONObject obj, Object srcValue, Object destValue) throws JSONException {
         if (((String)obj.get("difftype")).contains("exists")) {
            this.changeDiffTypeForIsExists(obj, srcValue, destValue);
         }

         obj.put("source", srcValue != null ? srcValue.toString() : JSONObject.NULL);
         obj.put("destination", destValue != null ? destValue.toString() : JSONObject.NULL);
      }

      private boolean compareTableVsTableDefintionAttributes() throws Exception {
         SchemaComparator.LOGGER.fine("Started validating table attributes " + this.tableName);
         if (this.destTable != null && this.sourceTd != null) {
            if (!this.isEquals(this.destTable.getName(), this.sourceTd.getTableName())) {
               this.addDiff(this.sourceTd.getModuleName(), this.tableName, "table_name", this.tableName, this.sourceTd.getTableName(), this.destTable.getName());
            }

            return true;
         } else {
            this.addDiff(this.sourceTd.getModuleName(), this.tableName, "is_table_exists", this.tableName, this.sourceTd != null, this.destTable != null);
            return false;
         }
      }

      private Set<String> getParentTableNames(TableDefinition td) {
         List<ForeignKeyDefinition> cdList = td.getForeignKeyList();
         Set<String> parentTableNames = new HashSet<>();

         for (ForeignKeyDefinition cd : cdList) {
            parentTableNames.add(cd.getMasterTableName());
         }

         return parentTableNames;
      }

      private Set<String> getChildTableNames(TableDefinition td) throws Exception {
         Set<String> childTableNames = new HashSet<>();
         List<TableDefinition> tdList = MetaDataUtil.getAllRelatedTableDefinitions(td.getTableName());
         if (tdList != null) {
            for (TableDefinition td1 : tdList) {
               childTableNames.add(td1.getTableName());
            }
         }

         return childTableNames;
      }

      private boolean compareTableAttributes() throws JSONException {
         SchemaComparator.LOGGER.fine("Started validating table attributes" + this.tableName);
         if (this.srcTable != null && this.destTable != null) {
            if (!this.isEquals(this.srcTable.getName(), this.destTable.getName())) {
               this.addDiff("", this.tableName, "tableName", this.tableName, this.srcTable.getName(), this.destTable.getName());
            }

            try {
               if ((!SchemaComparator.this.isHandlerExists() || !SchemaComparator.this.handler.ignoreTableRowCount(this.tableName))
                  && !this.isEquals(this.srcTable.getPrimaryKey().getCordinality(), this.destTable.getPrimaryKey().getCordinality())) {
                  this.addDiff(
                     "",
                     this.tableName,
                     "no_of_rows",
                     this.tableName,
                     this.srcTable.getPrimaryKey().getCordinality(),
                     this.destTable.getPrimaryKey().getCordinality()
                  );
               }
            } catch (Exception var2) {
               this.addDiff(
                  "",
                  this.tableName,
                  "no_of_rows",
                  this.tableName,
                  this.srcTable.getPrimaryKey().getCordinality(),
                  this.destTable.getPrimaryKey().getCordinality()
               );
               var2.printStackTrace();
            }

            return true;
         } else {
            this.addDiff("", this.tableName, "is_table_exists", this.tableName, this.srcTable != null, this.destTable != null);
            return false;
         }
      }

      private void compareColumns(com.zoho.db.model.Column srcColumn, com.zoho.db.model.Column destColumn) throws Exception {
         boolean proceed = true;
         String columnName = srcColumn != null ? srcColumn.getName() : destColumn.getName();
         if (srcColumn == null || destColumn == null) {
            proceed = false;
            if (SchemaAnalyzerUtil.getConfiguration().getConfigurationValueAsBoolean("include.column.information")) {
               this.addDiff(
                  "",
                  this.tableName,
                  "is_column_exists",
                  columnName,
                  this.getColumnInformationAsString(srcColumn),
                  this.getColumnInformationAsString(destColumn)
               );
            } else {
               this.addDiff("", this.tableName, "is_column_exists", columnName, srcColumn != null, destColumn != null);
            }
         }

         if (proceed) {
            DataType.Type srcDataType = DataType.getDBSpecificDataType(this.srcDBType, srcColumn.getType());
            DataType.Type dstDataType = DataType.getDBSpecificDataType(this.dstDBType, destColumn.getType());
            if (!srcDataType.contains(this.dstDBType, dstDataType) && !srcDataType.toString().equalsIgnoreCase(dstDataType.toString())) {
               this.addDiff("", this.tableName, "column_data_type", columnName, srcColumn.getType(), destColumn.getType());
            }

            if (SchemaComparator.this.srcDBAdapter.isMaxLengthComparable(srcColumn.getType())
               && SchemaComparator.this.dstDBAdapter.isMaxLengthComparable(destColumn.getType())) {
               if (!this.isEquals(srcColumn.getMaxSize(), destColumn.getMaxSize())) {
                  this.addDiff("", this.tableName, "column_max_size", columnName, srcColumn.getMaxSize(), destColumn.getMaxSize());
               }

               if (!this.isEquals(srcColumn.getPrecision(), destColumn.getPrecision())) {
                  this.addDiff("", this.tableName, "column_precision", columnName, srcColumn.getPrecision(), destColumn.getPrecision());
               }
            }

            String srcDefVal = srcDataType.getDefaultValueFromMetaDataString(srcColumn.getDefaultValue(), srcDataType.toString());
            String destDefVal = dstDataType.getDefaultValueFromMetaDataString(destColumn.getDefaultValue(), dstDataType.toString());
            if (!this.srcPKColumns.contains(columnName.toUpperCase(Locale.ENGLISH)) && !this.destPKColumns.contains(columnName.toUpperCase(Locale.ENGLISH))) {
               Object convertedSrcVal = srcDataType.getDefaultValue(srcDefVal);
               Object convertedDestVal = dstDataType.getDefaultValue(destDefVal);
               if (!this.isEquals(convertedDestVal, convertedSrcVal)) {
                  this.addDiff("", this.tableName, "column_default_value", columnName, convertedSrcVal, convertedDestVal);
               }
            }

            if (!this.isEquals(srcColumn.getOrdinalPosition(), destColumn.getOrdinalPosition())) {
               this.addDiff("", this.tableName, "column_position", columnName, srcColumn.getOrdinalPosition(), destColumn.getOrdinalPosition());
            }
         }
      }

      private void compareIndex(Index srcIndex, Index destIndex) throws JSONException {
         String indexName = srcIndex != null ? srcIndex.getName() : destIndex.getName();
         boolean proceed = true;
         if (srcIndex == null || destIndex == null) {
            proceed = false;
            this.addDiff(
               this.sourceTd != null ? this.sourceTd.getModuleName() : "",
               this.tableName,
               "is_index_exists",
               indexName,
               srcIndex != null ? String.join(",", srcIndex.getIndexColumnNames()) : null,
               destIndex != null ? String.join(",", destIndex.getIndexColumnNames()) : null
            );
         }

         if (proceed && !this.isEquals(srcIndex.getIndexColumnNames(), destIndex.getIndexColumnNames())) {
            this.addDiff(
               this.sourceTd != null ? this.sourceTd.getModuleName() : "",
               this.tableName,
               "index_columns",
               indexName,
               srcIndex.getIndexColumnNames(),
               destIndex.getIndexColumnNames()
            );
         }
      }

      private void compareIndex(Index dstIndex, IndexDefinition sourceIndex) throws JSONException {
         String indexName = dstIndex != null ? dstIndex.getName() : sourceIndex.getName();
         boolean proceed = true;
         if (dstIndex == null || sourceIndex == null) {
            proceed = false;
            this.addDiff(
               this.sourceTd != null ? this.sourceTd.getModuleName() : "",
               this.tableName,
               "is_index_exists",
               indexName,
               sourceIndex != null ? sourceIndex.getColumnDefnitions().stream().map(fkc -> {
                  return fkc.getColumnName();
               }).collect(Collectors.joining(",")) : null,
               dstIndex != null ? String.join(",", dstIndex.getIndexColumnNames()) : null
            );
         }

         if (proceed && !this.isEqualsNotInOrder(dstIndex.getIndexColumnNames(), new ArrayList<>(sourceIndex.getColumns()))) {
            this.addDiff(this.sourceTd.getModuleName(), this.tableName, "index_columns", indexName, sourceIndex.getColumns(), dstIndex.getIndexColumnNames());
         }
      }

      private void compareTableVsTableDefinition_ForeignKeys(Table dstTable, TableDefinition sourceTd) throws JSONException, SQLException {
         SchemaComparator.LOGGER.fine("Started validating FKeys of the table " + this.tableName);
         List<String> comparedFKs = new ArrayList<>();
         List<String> pkList = sourceTd.getPrimaryKey().getColumnList();

         for (ForeignKeyDefinition srcFK : sourceTd.getForeignKeyList()) {
            boolean isFKIdxExists = true;
            List<String> fkList = srcFK.getFkColumns();
            if (fkList.equals(pkList)) {
               isFKIdxExists = false;
            }

            String sourceFKName = srcFK.getName().toLowerCase(Locale.ENGLISH);
            comparedFKs.add(sourceFKName);
            this.compareTableVsTableDefinition_ForeignKey(dstTable.getForeignKey(sourceFKName), srcFK, isFKIdxExists);
         }

         for (ForeignKey dstFK : dstTable.getForeignKeys()) {
            String dstFKName = dstFK.getName().toLowerCase(Locale.ENGLISH);
            if (!comparedFKs.contains(dstFKName)) {
               boolean isFKIdxExists = true;
               List<String> fkList = new ArrayList<>();

               for (ForeignKeyColumn fkCol : dstFK.getFkColumns()) {
                  fkList.add(fkCol.getColumnName());
               }

               if (fkList.equals(pkList)) {
                  isFKIdxExists = false;
               }

               this.compareTableVsTableDefinition_ForeignKey(dstFK, sourceTd.getForeignKeyDefinitionByName(dstFK.getName()), isFKIdxExists);
            }
         }
      }

      private void compareForeignKeys(Table srcTable, Table destTable) throws JSONException {
         SchemaComparator.LOGGER.fine("Started validating FKeys of the table " + this.tableName);
         List<String> comparedFKs = new ArrayList<>();

         for (ForeignKey srcFK : srcTable.getForeignKeys()) {
            String srcFKName = srcFK.getName().toLowerCase(Locale.ENGLISH);
            comparedFKs.add(srcFKName);
            this.compareForeignKey(srcFK, destTable.getForeignKey(srcFK.getName()));
         }

         for (ForeignKey dstFK : destTable.getForeignKeys()) {
            String destFKName = dstFK.getName().toLowerCase(Locale.ENGLISH);
            if (!comparedFKs.contains(destFKName)) {
               this.compareForeignKey(srcTable.getForeignKey(destFKName), dstFK);
            }
         }
      }

      private void compareForeignKey(ForeignKey srcFK, ForeignKey destFK) throws JSONException {
         String fkName = srcFK != null ? srcFK.getName() : destFK.getName();
         String srcFKColumns = srcFK != null ? srcFK.getFkColumns().stream().map(fkc -> {
            return fkc.getColumnName();
         }).collect(Collectors.joining(",")) : null;
         String destFKColumns = destFK != null ? destFK.getFkColumns().stream().map(fkc -> {
            return fkc.getColumnName();
         }).collect(Collectors.joining(",")) : null;
         boolean proceed = true;
         if (srcFK == null || destFK == null) {
            proceed = false;
            this.addDiff("", this.tableName, "is_fk_exists", fkName, srcFKColumns, destFKColumns);
         }

         if (proceed) {
            String srcFKIDX = SchemaComparator.this.srcDBAdapter.getSQLGenerator().getIndexName(srcFK.getName()).toUpperCase(Locale.ENGLISH);
            String destFKIDX = SchemaComparator.this.dstDBAdapter.getSQLGenerator().getIndexName(destFK.getName()).toUpperCase(Locale.ENGLISH);
            this.fkIdxVsMap.put(srcFKIDX, destFKIDX);
            if (!this.fkIdxVsMap.containsKey(destFKIDX)) {
               this.fkIdxVsMap.put(destFKIDX, srcFKIDX);
            }

            if (!this.isEquals(srcFK.getConstraint(), destFK.getConstraint())
               && !this.isEquals(
                  DataType.getFKConstraintString(srcFK.getConstraint(), this.srcDBType), DataType.getFKConstraintString(destFK.getConstraint(), this.dstDBType)
               )
               && (
                  this.srcDBType != SchemaAnalyzerUtil.DBType.MSSQL
                     || !"".equals(srcFK.getConstraint())
                     || !"ON DELETE SET NULL".equalsIgnoreCase(destFK.getConstraint())
               )
               && (
                  this.dstDBType != SchemaAnalyzerUtil.DBType.MSSQL
                     || !"ON DELETE SET NULL".equalsIgnoreCase(srcFK.getConstraint())
                     || !"".equals(destFK.getConstraint())
               )) {
               this.addDiff("", this.tableName, "fk_delete_rule_name", fkName, srcFK.getConstraint(), destFK.getConstraint());
            }

            this.compareFKColumns(fkName, srcFK.getFkColumns(), destFK.getFkColumns());
            if (!this.isFKTablesEquals(srcFK.getParentTableName(), destFK.getParentTableName())) {
               this.addDiff("", this.tableName, "fk_parent_tablename", fkName, srcFK.getParentTableName(), destFK.getParentTableName());
            }

            if (!this.isFKTablesEquals(srcFK.getTableName(), destFK.getTableName())) {
               this.addDiff("", this.tableName, "fk_child_tablename", fkName, srcFK.getTableName(), destFK.getTableName());
            }
         }
      }

      private void compareTableVsTableDefinition_ForeignKey(ForeignKey dstFK, ForeignKeyDefinition sourceFK, boolean isFKIdxExists) throws JSONException, SQLException {
         String fkName = dstFK != null ? dstFK.getName() : sourceFK.getName();
         String sourceFKColumns = sourceFK != null ? sourceFK.getForeignKeyColumns().stream().map(fkc -> {
            return fkc.getLocalColumnDefinition().getColumnName();
         }).collect(Collectors.joining(",")) : null;
         String destFKColumns = dstFK != null ? dstFK.getFkColumns().stream().map(fkc -> {
            return fkc.getColumnName();
         }).collect(Collectors.joining(",")) : null;
         boolean proceed = true;
         if (dstFK == null || sourceFK == null) {
            proceed = false;
            this.addDiff(this.sourceTd.getModuleName(), this.tableName, "is_fk_exists", fkName, sourceFKColumns, destFKColumns);
         }

         String sourceFKIDX = SchemaComparator.this.srcDBAdapter.getSQLGenerator().getIndexName(fkName);
         if (!this.fkIdxVsMap.containsKey(sourceFKIDX)) {
            this.fkIdxVsMap.put(this.srcDBType == SchemaAnalyzerUtil.DBType.POSTGRES ? sourceFKIDX.toLowerCase(Locale.ENGLISH) : sourceFKIDX, fkName);
         }

         if (isFKIdxExists && dstFK != null && sourceFK != null) {
            String destFKName = this.dstDBType == SchemaAnalyzerUtil.DBType.POSTGRES ? dstFK.getName().toLowerCase(Locale.ENGLISH) : dstFK.getName();
            String sourceFKName = this.dstDBType == SchemaAnalyzerUtil.DBType.POSTGRES ? sourceFK.getName().toLowerCase(Locale.ENGLISH) : sourceFK.getName();
            String destFKIndex = SchemaComparator.this.dstDBAdapter.getSQLGenerator().getIndexName(destFKName);
            Index destFKInternalIndex = this.destTable.getIndex(destFKIndex);
            if (destFKInternalIndex == null && sourceFKName.equals(destFKName)) {
               this.addDiff(
                  this.sourceTd != null ? this.sourceTd.getModuleName() : "",
                  this.tableName,
                  "fk_internal_index_exists",
                  destFKIndex,
                  sourceFKColumns,
                  destFKInternalIndex != null ? destFKColumns : null
               );
            }
         }

         if (proceed) {
            if ((!StringUtils.isEmpty(dstFK.getConstraint()) || !sourceFK.getConstraintsAsString().equalsIgnoreCase("ON-DELETE-RESTRICT"))
               && (
                  this.srcDBType != SchemaAnalyzerUtil.DBType.MSSQL
                     || !sourceFK.getConstraintsAsString().equalsIgnoreCase("ON-DELETE-CASCADE")
                        && !sourceFK.getConstraintsAsString().equalsIgnoreCase("ON-DELETE-SET-NULL")
               )
               && !this.isEquals(dstFK.getConstraint(), sourceFK.getConstraintsAsString().replace("-", " "))
               && !this.isEquals(
                  DataType.getFKConstraintString(dstFK.getConstraint(), this.dstDBType),
                  DataType.getFKConstraintString(sourceFK.getConstraintsAsString(), this.srcDBType)
               )
               && (
                  this.dstDBType != SchemaAnalyzerUtil.DBType.MSSQL
                     || !"".equals(dstFK.getConstraint())
                     || !"ON DELETE SET NULL".equalsIgnoreCase(sourceFK.getConstraintsAsString())
               )
               && (
                  this.dstDBType != SchemaAnalyzerUtil.DBType.MSSQL
                     || !"ON DELETE SET NULL".equalsIgnoreCase(dstFK.getConstraint())
                     || !"".equals(sourceFK.getConstraintsAsString())
               )) {
               this.addDiff(
                  this.sourceTd.getModuleName(), this.tableName, "fk_delete_rule_name", fkName, sourceFK.getConstraintsAsString(), dstFK.getConstraint()
               );
            }

            this.compareTableVsTableDefinition_FKColumns(fkName, dstFK.getFkColumns(), sourceFK.getForeignKeyColumns());
            if (!this.isFKTablesEquals(sourceFK.getMasterTableName(), dstFK.getParentTableName())) {
               this.addDiff(
                  this.sourceTd.getModuleName(), this.tableName, "fk_parent_tablename", fkName, sourceFK.getMasterTableName(), dstFK.getParentTableName()
               );
            }

            if (!this.isFKTablesEquals(sourceFK.getSlaveTableName(), dstFK.getTableName())) {
               this.addDiff(this.sourceTd.getModuleName(), this.tableName, "fk_child_tablename", fkName, sourceFK.getSlaveTableName(), dstFK.getTableName());
            }
         }
      }

      private JSONObject appendElement(String key, Object srcValue, Object destValue) throws JSONException {
         this.setModified(true);
         JSONObject newElement = new JSONObject();
         newElement.put("src_" + key, srcValue != null ? srcValue.toString() : JSONObject.NULL);
         newElement.put("dst_" + key, destValue != null ? destValue.toString() : JSONObject.NULL);
         return newElement;
      }

      private boolean isFKTablesEquals(String lhsTable, String rhsTable) throws JSONException {
         return this.isEquals(lhsTable, rhsTable);
      }

      private void compareFKColumns(String fkName, List<ForeignKeyColumn> lhsColumns, List<ForeignKeyColumn> rhsColumns) throws JSONException {
         boolean proceed = true;
         if (lhsColumns == null || rhsColumns == null) {
            proceed = false;
            this.addDiff("", this.tableName, "fk_column_isnull", fkName, lhsColumns == null, rhsColumns == null);
         }

         if (proceed) {
            if (lhsColumns.size() != rhsColumns.size()) {
               this.addDiff("", this.tableName, "fk_column_size", fkName, lhsColumns.size(), rhsColumns.size());
            }

            for (int i = 0; i < lhsColumns.size(); i++) {
               ForeignKeyColumn lhsCol = lhsColumns.get(i);
               ForeignKeyColumn rhsCol = rhsColumns.get(i);
               if (!this.isEquals(lhsCol.getColumnName(), rhsCol.getColumnName()) || !this.isEquals(lhsCol.getParentColumnName(), rhsCol.getParentColumnName())
                  )
                {
                  this.setModified(true);
                  this.addDiff("", this.tableName, "fk_column_index" + i, fkName, lhsCol.getColumnName(), rhsCol.getColumnName());
               }
            }
         }
      }

      private void compareTableVsTableDefinition_FKColumns(String fkName, List<ForeignKeyColumn> lhsColumns, List<ForeignKeyColumnDefinition> rhsColumns) throws JSONException {
         boolean proceed = true;
         if (lhsColumns == null || rhsColumns == null) {
            proceed = false;
            this.addDiff(this.sourceTd.getModuleName(), this.tableName, "fk_column_isnull", fkName, rhsColumns == null, lhsColumns == null);
         }

         if (proceed) {
            for (int i = 0; i < lhsColumns.size(); i++) {
               ForeignKeyColumn lhsCol = lhsColumns.get(i);
               ForeignKeyColumnDefinition rhsCol = rhsColumns.get(i);
               boolean isLocalColumnNotEqual = !this.isEquals(lhsCol.getColumnName(), rhsCol.getLocalColumnDefinition().getColumnName());
               boolean isRefColumnNotEqual = !this.isEquals(lhsCol.getParentColumnName(), rhsCol.getReferencedColumnDefinition().getColumnName());
               if (isLocalColumnNotEqual || isRefColumnNotEqual) {
                  this.setModified(true);
                  this.addDiff(
                     this.sourceTd.getModuleName(),
                     this.tableName,
                     "fk_column_index" + i,
                     fkName,
                     rhsCol.getReferencedColumnDefinition().getColumnName(),
                     lhsCol.getColumnName()
                  );
                  if (isLocalColumnNotEqual && fkName != null) {
                     String destFKName = this.dstDBType == SchemaAnalyzerUtil.DBType.POSTGRES ? fkName.toLowerCase(Locale.ENGLISH) : fkName;
                     String destFKIndex = SchemaComparator.this.dstDBAdapter.getSQLGenerator().getIndexName(destFKName);
                     Index destFKInternalIndex = this.destTable.getIndex(destFKIndex);
                     if (destFKInternalIndex != null && !this.isEquals(lhsCol.getColumnName(), (String)destFKInternalIndex.getIndexColumnNames().get(i))) {
                        this.addDiff(
                           this.sourceTd.getModuleName(),
                           this.tableName,
                           "fk_internalindex_column_index" + i,
                           fkName,
                           destFKInternalIndex.getIndexColumnNames().get(i),
                           lhsCol.getColumnName()
                        );
                     }
                  }
               }
            }
         }
      }

      private boolean isModified() {
         return SchemaComparator.this.isModified;
      }

      private void setModified(boolean ismodified) {
         if (!SchemaComparator.this.isModified && ismodified) {
            SchemaComparator.this.isModified = ismodified;
         }
      }

      private boolean isEquals(String string1, String string2) {
         return string1 == null
            ? string2 == null
            : (string2 == null ? string1 == null : string1.toUpperCase(Locale.ENGLISH).equals(string2.toUpperCase(Locale.ENGLISH)));
      }

      private boolean isEquals(int num1, int num2) {
         return num1 == num2;
      }

      private boolean isEquals(Object obj1, Object obj2) {
         if (this.dstDBType == SchemaAnalyzerUtil.DBType.MSSQL && obj2 instanceof Float && obj1 instanceof Double) {
            obj1 = ((Double)obj1).floatValue();
         }

         return obj1 == null
            ? obj2 == null
            : (
               obj1 instanceof String && obj2 instanceof String
                  ? ((String)obj1).toUpperCase(Locale.ENGLISH).equals(((String)obj2).toUpperCase(Locale.ENGLISH))
                  : obj1.equals(obj2)
            );
      }

      private boolean isEquals(List<String> obj1, List<String> obj2) {
         return obj1 == null && obj2 == null || obj1.toString().toUpperCase(Locale.ENGLISH).equals(obj2.toString().toUpperCase(Locale.ENGLISH));
      }

      private boolean isEqualsNotInOrder(List<String> obj1, List<String> obj2) {
         if (obj1 != null && obj2 != null) {
            Collections.sort(obj1);
            Collections.sort(obj2);
         }

         return obj1 == null && obj2 == null || obj1.toString().toUpperCase(Locale.ENGLISH).equals(obj2.toString().toUpperCase(Locale.ENGLISH));
      }

      private boolean comparePKColumns(List<String> srcColumns, List<String> dstColumns) {
         if ((srcColumns != null || dstColumns != null)
            && (srcColumns == null || dstColumns != null)
            && (srcColumns != null || dstColumns == null)
            && srcColumns.size() == dstColumns.size()) {
            this.srcPKColumns.addAll(srcColumns);
            this.destPKColumns.addAll(dstColumns);
            return this.isEquals(this.srcPKColumns.toString(), this.destPKColumns.toString());
         } else {
            return false;
         }
      }
   }
}
