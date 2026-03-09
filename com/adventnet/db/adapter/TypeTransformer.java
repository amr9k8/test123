package com.adventnet.db.adapter;

import java.sql.ResultSetMetaData;
import java.sql.SQLException;

@FunctionalInterface
public interface TypeTransformer {
   TypeTransformer DEFAULT = (orginalType, alteredType, column, rsmd) -> {
      return alteredType;
   };

   int getColumnType(int var1, int var2, int var3, ResultSetMetaData var4) throws SQLException;
}
