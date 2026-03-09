package com.adventnet.db.migration.handler;

import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.Row;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

public abstract class AbstractDBMigrationHandler implements DBMigrationHandler {
   private static final Logger LOGGER = Logger.getLogger(AbstractDBMigrationHandler.class.getName());
   private String handlerName = null;

   @Override
   public final void setHandlerName(String name) {
      this.handlerName = name;
   }

   @Override
   public final String getHandlerName() {
      return this.handlerName;
   }

   @Override
   public boolean processTable(String tableName) {
      return true;
   }

   @Override
   public void preInvokeForCreateTable(String tableName) throws Exception {
   }

   @Override
   public void preInvokeForFetchdata(SelectQuery sQuery) throws Exception {
   }

   @Override
   public List<String> getSelectColumns(SelectQuery sQuery) throws Exception {
      List<String> colNames = new ArrayList<>();
      List<Column> cols = sQuery.getSelectColumns();

      for (int i = 0; i < cols.size(); i++) {
         colNames.add(cols.get(i).getColumnName());
      }

      return colNames;
   }

   @Override
   public Row preInvokeForInsert(Row row) throws Exception {
      return row;
   }

   @Override
   public void postInvokeForCreateTable(String tableName) throws Exception {
   }

   @Override
   public DBMigrationHandler.Operation handleException(AlterTableQuery alterQuery, SQLException sqle, Connection dstConnection) throws Exception {
      return DBMigrationHandler.Operation.STOP_MIGRATION;
   }

   protected int cleanupAbandonedChilds(ForeignKeyDefinition fkDef) throws MetaDataException, QueryConstructionException, SQLException {
      int var4;
      try (Connection con = DBMigrationUtil.getDestConnection()) {
         var4 = PersistenceUtil.removeOrphanRows(DBMigrationUtil.getDestDBAdapter(), con, fkDef);
      }

      return var4;
   }
}
