package com.adventnet.db.adapter;

import java.sql.SQLException;

public interface DTResultSetAdapter {
   Object getValue(ResultSetAdapter var1, int var2, String var3) throws SQLException;

   Object getValue(ResultSetAdapter var1, String var2, String var3) throws SQLException;
}
