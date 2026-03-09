package com.adventnet.db.adapter.mysql;

import com.adventnet.db.adapter.Ansi92SQLGenerator;
import com.adventnet.db.adapter.DTSQLGenerator;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexColumnDefinition;
import com.adventnet.ds.query.Column;
import java.util.Properties;
import java.util.UUID;

public class MysqlUuidDTSQLGenerator implements DTSQLGenerator {
   @Override
   public String getDefaultValue(Object defVal) {
      throw new IllegalArgumentException("Default value for UUID column is not supported in Mysql.");
   }

   @Override
   public String getDBDataType(ColumnDefinition colDef) {
      return "BINARY(16)";
   }

   @Override
   public String getDTSpecificEncryptionString(Column column, String value) {
      if (value.equals("?") || value.startsWith("@")) {
         return "UNHEX(REPLACE(" + value + ",'-' ,''))";
      } else {
         return value.startsWith("'") ? "UNHEX(REPLACE(" + value + ",'-' ,''))" : "UNHEX(REPLACE('" + value + "','-' ,''))";
      }
   }

   @Override
   public String getDTSpecificDecryptionString(Column column, String value) {
      return "HEX(" + value + ")";
   }

   @Override
   public String getValue(Object value, int comparator, boolean isCaseSensitive) {
      String valueStr = null;
      if (value instanceof UUID) {
         valueStr = ((UUID)value).toString().replace("-", "");
      } else {
         valueStr = String.valueOf(value).replace("-", "");
      }

      return valueStr;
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
