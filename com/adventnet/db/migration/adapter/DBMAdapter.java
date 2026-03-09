package com.adventnet.db.migration.adapter;

import com.adventnet.db.migration.handler.DBMigrationHandlerFactory;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.util.CreateSchema;
import java.util.List;
import javax.sql.DataSource;

public interface DBMAdapter {
   void initialize(DBMigrationHandlerFactory var1) throws Exception;

   void migrateTablesExcept(List<String> var1) throws Exception;

   void migrateTables(List<String> var1) throws Exception;

   void migrateDataBase(DataSource var1, DataSource var2) throws Exception;

   void createMickeyTable(String var1, TableDefinition var2) throws Exception;

   void createMickeyTableConstraints(String var1, TableDefinition var2) throws Exception;

   void createNonMickeyTable(String var1);

   void createNonMickeyTableConstraints(String var1);

   List<String> createSchemaConfTable(CreateSchema var1) throws Exception;

   void createSchemaConfTableConstraints(String var1, CreateSchema var2);

   void createSchemaConfTableConstraints(CreateSchema var1) throws Exception;

   boolean isSkippedTable(String var1);

   void waitForTaskCompletion() throws InterruptedException;

   void shutdownWorkerPool(boolean var1) throws Exception;
}
