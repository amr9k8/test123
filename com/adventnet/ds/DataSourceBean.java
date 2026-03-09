package com.adventnet.ds;

import com.adventnet.ds.query.QueryConstructionException;
import java.sql.SQLException;
import java.util.Collection;

public interface DataSourceBean {
   <T extends ResultSetHandler> T executeQuery(Class<T> var1, String var2, Object... var3) throws SQLException;

   int executeUpdate(String var1, Object... var2) throws SQLException;

   int[] executeBatch(String var1, Collection<Object[]> var2) throws SQLException;

   int executeDeleteSQL(String var1, Object... var2) throws SQLException, QueryConstructionException;
}
