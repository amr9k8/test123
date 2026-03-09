package com.adventnet.db.migration.handler;

import com.adventnet.db.adapter.DBAdapter;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

public class DefaultDCMigrationHandler implements DCMigrationHandler {
   @Override
   public void preInvokeForDynamicColumns(DBAdapter destDBAdapter, Connection connection, List<Long> tableIds) throws SQLException {
   }

   @Override
   public void postInvokeForDynamicColumns(DBAdapter destDBAdapter, Connection connection, List<Long> tableIds) throws SQLException {
      try {
         if (!tableIds.isEmpty()) {
            UpdateQuery uq = new UpdateQueryImpl("ColumnDetails");
            uq.setUpdateColumn("PHYSICAL_COLUMN", null);
            Criteria c1 = new Criteria(Column.getColumn("ColumnDetails", "TABLE_ID"), tableIds.toArray(), 8);
            Criteria c2 = new Criteria(Column.getColumn("ColumnDetails", "IS_DYNAMIC"), true, 0);
            uq.setCriteria(c1.and(c2));
            String updateSQL = destDBAdapter.getSQLGenerator().getSQLforUpdate(uq);

            try (Statement s = connection.createStatement()) {
               destDBAdapter.execute(s, updateSQL);
            }
         }
      } catch (QueryConstructionException var21) {
         throw new SQLException(var21.getMessage(), var21);
      }
   }
}
