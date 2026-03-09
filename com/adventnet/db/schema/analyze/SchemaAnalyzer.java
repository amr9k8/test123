package com.adventnet.db.schema.analyze;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.db.adapter.postgres.PostgresDBAdapter;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.db.schema.analyze.notifier.SchemaAnalyzerProgressNotifier;
import com.zoho.db.model.DataBase;
import com.zoho.db.model.DataBaseBuilder;
import com.zoho.db.model.Table;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.sql.DataSource;
import org.json.JSONArray;
import org.json.JSONException;

public class SchemaAnalyzer {
   private static final Logger LOGGER = Logger.getLogger(SchemaAnalyzer.class.getName());
   private static Map<String, JSONArray> tableVsdiff = null;
   private static SchemaAnalyzerProgressNotifier notifier = null;

   public Map<String, JSONArray> analyzeSchema(SchemaComparatorObject compObj) throws Exception {
      return compObj.getComparatorType() == SchemaComparator.ComparatorType.DATABASE_VS_DATABASE
         ? this.compareDatabaseSchemas(compObj)
         : this.compareTableVsTableDefinition(compObj);
   }

   public Map<String, JSONArray> compareDatabaseSchemas(SchemaComparatorObject compObj) throws Exception {
      LOGGER.info("\nAnalysing source database.....");
      String srcSchema = null;
      tableVsdiff = new ConcurrentHashMap<>();
      compObj.setTableVsDiffMap(tableVsdiff);
      DataSource srcDataSource = compObj.getSrcDataSource();
      DBAdapter srcDBAdapter = compObj.getSrcDBAdapter();
      DataSource destDataSource = compObj.getDestDataSource();
      DBAdapter destDBAdapter = compObj.getDestDBAdapter();
      SchemaAnalyzerUtil.DBType srcDBType = compObj.getSrcDBType();
      SchemaAnalyzerUtil.DBType destDBType = compObj.getDestDBType();
      notifier = SchemaAnalyzerUtil.getConfiguration().getProgressNotifier();

      try (Connection srcConnection = srcDataSource.getConnection()) {
         srcSchema = SchemaAnalyzerUtil.getSchema(srcDBAdapter.getSQLGenerator().getSchemaQuery(), srcConnection);
      }

      SchemaAnalyzerUtil.setSrcDB(
         ((DataBaseBuilder)((DataBaseBuilder)((DataBaseBuilder)DataBaseBuilder.dataBase().withSchema(srcSchema)).usingDataSource(srcDataSource))
               .withWorkerPoolSize(SchemaAnalyzerUtil.getConfiguration().getWorkerPoolSize()))
            .scan()
      );

      try (Connection srcConnection = srcDataSource.getConnection()) {
         this.handleDBSpecificChanges(srcDBType, srcDBAdapter, srcConnection, SchemaAnalyzerUtil.getSrcDB());
         SchemaAnalyzerUtil.getSrcDB().setSchema(SchemaAnalyzerUtil.getSchema(srcDBAdapter.getSQLGenerator().getSchemaQuery(), srcConnection));
         LOGGER.info("No of tables in " + srcDBType + " database ::: " + SchemaAnalyzerUtil.getSrcDB().getAllTables().size());
      }

      String destSchema = null;

      try (Connection destConnection = destDataSource.getConnection()) {
         destSchema = SchemaAnalyzerUtil.getSchema(destDBAdapter.getSQLGenerator().getSchemaQuery(), destConnection);
      }

      SchemaAnalyzerUtil.setDestDB(
         ((DataBaseBuilder)((DataBaseBuilder)((DataBaseBuilder)DataBaseBuilder.dataBase().withSchema(destSchema)).usingDataSource(destDataSource))
               .withWorkerPoolSize(SchemaAnalyzerUtil.getConfiguration().getWorkerPoolSize()))
            .scan()
      );

      try (Connection destConnection = destDataSource.getConnection()) {
         LOGGER.info("\nAnalysing destination database.");
         this.handleDBSpecificChanges(destDBType, destDBAdapter, destConnection, SchemaAnalyzerUtil.getDestDB());
         SchemaAnalyzerUtil.getDestDB().setSchema(SchemaAnalyzerUtil.getSchema(destDBAdapter.getSQLGenerator().getSchemaQuery(), destConnection));
         LOGGER.info("No of tables in " + destDBType + " database ::: " + SchemaAnalyzerUtil.getDestDB().getAllTables().size());
      }

      SchemaComparator comparator = new SchemaComparator(
         compObj, SchemaAnalyzerUtil.getSrcDB(), SchemaAnalyzerUtil.getDestDB(), this.getComparatorPoolSize(srcDBType, destDBType), tableVsdiff, notifier
      );
      LOGGER.info("Validating schemas");
      LOGGER.info("\nValidating destination database schema");
      comparator.validateSchemas();
      this.printDiffInLog(tableVsdiff);
      return tableVsdiff;
   }

   public Map<String, JSONArray> compareTableVsTableDefinition(SchemaComparatorObject compObj) throws Exception {
      Connection srcConnection = null;
      DataSource srcDataSource = compObj.getSrcDataSource();
      DBAdapter srcDBAdapter = compObj.getSrcDBAdapter();
      tableVsdiff = new ConcurrentHashMap<>();
      compObj.setTableVsDiffMap(tableVsdiff);
      notifier = SchemaAnalyzerUtil.getConfiguration().getProgressNotifier();
      List<String> tableNames = compObj.getTableNames();
      List<TableDefinition> tds = new ArrayList<>();

      Map var20;
      try {
         srcConnection = srcDataSource.getConnection();
         String srcSchema = SchemaAnalyzerUtil.getSchema(srcDBAdapter.getSQLGenerator().getSchemaQuery(), srcConnection);
         DataBaseBuilder builder = (DataBaseBuilder)((DataBaseBuilder)((DataBaseBuilder)DataBaseBuilder.dataBase().withSchema(srcSchema))
               .usingDataSource(srcDataSource))
            .withWorkerPoolSize(SchemaAnalyzerUtil.getConfiguration().getWorkerPoolSize());
         if (tableNames.size() > 0) {
            builder.forTables(compObj.getTableNames());
         }

         DataBase srcDB = builder.scan();
         this.handleDBSpecificChanges(compObj.getSrcDBType(), compObj.getSrcDBAdapter(), srcConnection, srcDB);
         TableDefinition td = null;
         if (tableNames.size() > 0) {
            for (String tableName : tableNames) {
               td = MetaDataUtil.getTableDefinitionByName(tableName);
               if (td != null) {
                  tds.add(td);
               }
            }
         } else {
            tds = MetaDataUtil.getTableDefinitions();
         }

         SchemaComparator comparator = new SchemaComparator(compObj, tds, srcDB, tableVsdiff, notifier);
         comparator.validateTableDefinitions();
         this.printDiffInLog(tableVsdiff);
         var20 = tableVsdiff;
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Error occured while analysing database..");
         var16.printStackTrace();
         throw var16;
      } finally {
         if (srcConnection != null) {
            srcConnection.close();
         }
      }

      return var20;
   }

   public static Map<String, JSONArray> getTableNameVsDiffMap() {
      return tableVsdiff;
   }

   private void handleDBSpecificChanges(SchemaAnalyzerUtil.DBType dbType, DBAdapter dbAdapter, Connection connection, DataBase database) throws SQLException {
      if (dbType == SchemaAnalyzerUtil.DBType.POSTGRES) {
         for (Table table : database.getAllTables()) {
            Map<String, String> citextColumnVsMaxSize = ((PostgresDBAdapter)dbAdapter).getCitextColumnVsMaxSize(table.getName(), connection);
            if (!citextColumnVsMaxSize.isEmpty()) {
               for (String columnName : citextColumnVsMaxSize.keySet()) {
                  String string = citextColumnVsMaxSize.get(columnName);
                  if (string != null) {
                     LOGGER.fine("Updating max length of the citext column " + table.getName() + "." + columnName + ". max size:: " + string);
                     table.getColumn(columnName).setMaxSize(Integer.parseInt(string));
                  }
               }
            }
         }
      }
   }

   protected int getAnalyzerPoolSize(SchemaAnalyzerUtil.DBType dbType) throws Exception {
      return !SchemaAnalyzerUtil.DBType.FIREBIRD.equals(dbType) ? SchemaAnalyzerUtil.getConfiguration().getWorkerPoolSize() : 1;
   }

   protected int getComparatorPoolSize(SchemaAnalyzerUtil.DBType src, SchemaAnalyzerUtil.DBType dest) throws Exception {
      int s = this.getAnalyzerPoolSize(src);
      int d = this.getAnalyzerPoolSize(dest);
      return s < d ? s : d;
   }

   private void printDiffInLog(Map<String, JSONArray> tableVsdiff) throws JSONException {
      if (tableVsdiff.size() > 0) {
         LOGGER.info("DDL sanity test :: DIFF IDENTIFIED");
         LOGGER.info("Diff identified tables :: " + tableVsdiff.size());
         LOGGER.info("DataBase schemas has some diff. Kindly refer logs for more details...");

         for (String tableName : tableVsdiff.keySet()) {
            LOGGER.info("Table [" + tableName + "] has following diff ::\n" + tableVsdiff.get(tableName).toString(4));
         }

         if (notifier != null) {
            notifier.printMessage("Diff exists.. please refer logs!!");
         }
      } else {
         LOGGER.info("DDL sanity test :: PASSED");
         if (notifier != null) {
            notifier.printMessage("DDL sanity test :: PASSED");
         }
      }
   }
}
