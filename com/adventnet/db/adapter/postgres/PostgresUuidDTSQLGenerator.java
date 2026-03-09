package com.adventnet.db.adapter.postgres;

import com.adventnet.db.adapter.Ansi92SQLGenerator;
import com.adventnet.db.adapter.DTSQLGenerator;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexColumnDefinition;
import com.adventnet.ds.query.Column;
import java.util.Properties;

public class PostgresUuidDTSQLGenerator implements DTSQLGenerator {
   @Override
   public String getDefaultValue(Object defVal) {
      throw new IllegalArgumentException("Default value for UUID column is not supported in Postgres.");
   }

   @Override
   public String getDBDataType(ColumnDefinition colDef) {
      return "UUID";
   }

   @Override
   public String getDTSpecificEncryptionString(Column column, String value) {
      return value;
   }

   @Override
   public String getDTSpecificDecryptionString(Column column, String value) {
      return value;
   }

   @Override
   public String getValue(Object value, int comparator, boolean isCaseSensitive) {
      return value.toString();
   }

   @Override
   public String handleCaseSensitive(String retVal, boolean isCaseSensitive, boolean isEncrypted, Ansi92SQLGenerator.Clause columnBelongsToClause) {
      return retVal;
   }

   @Override
   public String getSQLForIndexColumn(IndexColumnDefinition icd) {
      return null;
   }

   @Override
   public void initialize(Properties properties) throws Exception {
   }
}
