package com.adventnet.db.migration.handler;

import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.Row;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public interface DBMigrationHandler {
   void setHandlerName(String var1);

   String getHandlerName();

   boolean processTable(String var1);

   void preInvokeForCreateTable(String var1) throws Exception;

   void preInvokeForFetchdata(SelectQuery var1) throws Exception;

   List<String> getSelectColumns(SelectQuery var1) throws Exception;

   Row preInvokeForInsert(Row var1) throws Exception;

   void postInvokeForCreateTable(String var1) throws Exception;

   DBMigrationHandler.Operation handleException(AlterTableQuery var1, SQLException var2, Connection var3) throws Exception;

   public static enum Operation {
      RETRY,
      STOP_MIGRATION;
   }
}
