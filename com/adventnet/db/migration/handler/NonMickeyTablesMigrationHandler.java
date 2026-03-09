package com.adventnet.db.migration.handler;

import com.adventnet.ds.query.QueryConstructionException;
import java.io.IOException;
import java.sql.PreparedStatement;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

public interface NonMickeyTablesMigrationHandler {
   void setHandlerName(String var1);

   String getHandlerName();

   void initialize() throws IOException;

   boolean processTable(String var1);

   String getSQLForCreateTable(String var1);

   void preInvokeForCreateTable(String var1, String var2);

   List<String> getSelectColumns(String var1) throws SQLException;

   String getSQLForSelect(String var1, List<String> var2, boolean var3) throws QueryConstructionException, SQLException;

   String getSQLForInsertQuery(String var1, List<String> var2) throws QueryConstructionException;

   Map<String, Integer> getSQLTypesForInsert(String var1, ResultSetMetaData var2) throws SQLException;

   void setValueForInsert(String var1, PreparedStatement var2, String var3, int var4, int var5, Map<String, Object> var6) throws SQLException;

   String getSQLForCreateIndex(String var1);

   void preInvokeForCreateIndex(String var1, String var2);

   void postInvokeForCreateIndex(String var1, String var2);

   String getSQLForCreatePrimaryKey(String var1);

   void preInvokeForCreatePK(String var1, String var2);

   void postInvokeForCreatePK(String var1, String var2);

   String getSQLForCreateUniqueKey(String var1);

   void preInvokeForCreateUK(String var1, String var2);

   void postInvokeForCreateUK(String var1, String var2);

   String getSQLForCreateForeignKey(String var1);

   void preInvokeForCreateFK(String var1, String var2);

   void postInvokeForCreateFK(String var1, String var2);

   void postInvokeForCreateTable(String var1);

   @Deprecated
   boolean revertOnFailure();
}
