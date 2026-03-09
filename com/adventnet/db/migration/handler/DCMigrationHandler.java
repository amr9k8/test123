package com.adventnet.db.migration.handler;

import com.adventnet.db.adapter.DBAdapter;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public interface DCMigrationHandler {
   void preInvokeForDynamicColumns(DBAdapter var1, Connection var2, List<Long> var3) throws SQLException;

   void postInvokeForDynamicColumns(DBAdapter var1, Connection var2, List<Long> var3) throws SQLException;
}
