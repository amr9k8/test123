package com.adventnet.db.adapter.mysql;

import com.adventnet.db.adapter.Ansi92SQLGenerator;
import com.adventnet.db.adapter.DTSQLGenerator;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexColumnDefinition;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.QueryConstructionException;
import java.util.logging.Logger;

public class MysqlCharDTSQLGenerator implements DTSQLGenerator {
   private static final Logger OUT = Logger.getLogger(MysqlCharDTSQLGenerator.class.getName());

   @Override
   public String getDefaultValue(Object defVal) {
      String value = String.valueOf(defVal).replaceAll("'", "''");
      return "'" + value + "'";
   }

   @Override
   public String getDBDataType(ColumnDefinition colDef) throws QueryConstructionException {
      int maxLength = colDef.getMaxLength();
      boolean keyOrUnique = colDef.isKey() || colDef.isUnique();
      if (maxLength == 0) {
         maxLength = 50;
      }

      if (maxLength <= 255 && maxLength != -1) {
         return "VARCHAR(" + maxLength + ")";
      } else if (keyOrUnique) {
         throw new QueryConstructionException("Key or Unique Column size can not be more than 255 characters");
      } else {
         return maxLength > 65535 ? "LONGTEXT" : "TEXT";
      }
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
      return (columnBelongsToClause == Ansi92SQLGenerator.Clause.WHERE || columnBelongsToClause == Ansi92SQLGenerator.Clause.GROUPBY) && isCaseSensitive
         ? " BINARY " + value
         : value;
   }

   @Override
   public String getSQLForIndexColumn(IndexColumnDefinition icd) {
      String size = "";
      if (icd.getSize() != -1) {
         size = String.join("", "(", String.valueOf(icd.getSize()), ")");
      }

      String columnName = icd.getColumnName();
      columnName = columnName.replaceAll("`", "``");
      return "`" + columnName + "`" + size;
   }
}
