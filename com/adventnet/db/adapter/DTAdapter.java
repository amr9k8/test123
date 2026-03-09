package com.adventnet.db.adapter;

import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.QueryConstructionException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;
import java.util.Set;

public interface DTAdapter {
   int getJavaSQLType();

   default int getJavaSQLTypeForCriteriaValue() {
      return this.getJavaSQLType();
   }

   default void validateVersion(Connection c) {
   }

   default byte[] getBytes(Object value) {
      return (byte[])value;
   }

   default void validateAlterOperation(Connection conn, AlterOperation ao) throws QueryConstructionException, SQLException {
   }

   default Map<String, Set<String>> getConvertibleTypes() {
      return null;
   }
}
