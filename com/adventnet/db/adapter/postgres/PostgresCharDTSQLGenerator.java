package com.adventnet.db.adapter.postgres;

import com.adventnet.db.adapter.Ansi92SQLGenerator;
import com.adventnet.db.adapter.DTSQLGenerator;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexColumnDefinition;
import com.adventnet.ds.query.Column;

public class PostgresCharDTSQLGenerator implements DTSQLGenerator {
   @Override
   public String getDefaultValue(Object defVal) {
      return "'" + defVal + "'";
   }

   @Override
   public String getDBDataType(ColumnDefinition colDef) {
      return "CITEXT";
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
      return String.valueOf(value);
   }

   @Override
   public String handleCaseSensitive(String value, boolean isCaseSensitive, boolean isEncrypted, Ansi92SQLGenerator.Clause columnBelongsToClause) {
      return columnBelongsToClause == Ansi92SQLGenerator.Clause.WHERE && isCaseSensitive ? value + "::TEXT" : value;
   }

   @Override
   public String getSQLForIndexColumn(IndexColumnDefinition icd) {
      return null;
   }
}
