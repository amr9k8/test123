package com.adventnet.db.adapter.mysql;

import com.adventnet.db.adapter.Ansi92SQLGenerator;
import com.adventnet.db.adapter.DTSQLGenerator;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.ds.query.Column;
import java.util.Properties;

public class MysqlSerialDTSQLGenerator implements DTSQLGenerator {
   @Override
   public String getDefaultValue(Object defVal) {
      throw new IllegalArgumentException("Default value for SERIAL column is not supported.");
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
      return value == null ? null : value.toString();
   }

   @Override
   public String handleCaseSensitive(String retVal, boolean isCaseSensitive, boolean isEncrypted, Ansi92SQLGenerator.Clause columnBelongsToClause) {
      return retVal;
   }

   @Override
   public String getDBDataType(ColumnDefinition colDef) {
      return "BIGINT AUTO_INCREMENT";
   }

   @Override
   public void initialize(Properties properties) throws Exception {
   }
}
