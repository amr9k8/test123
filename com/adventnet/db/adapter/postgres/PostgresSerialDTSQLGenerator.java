package com.adventnet.db.adapter.postgres;

import com.adventnet.db.adapter.Ansi92SQLGenerator;
import com.adventnet.db.adapter.DTSQLGenerator;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.ds.query.Column;
import java.util.ArrayList;
import java.util.List;

public class PostgresSerialDTSQLGenerator implements DTSQLGenerator {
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
      return "BIGSERIAL";
   }

   @Override
   public List<String> getSQLForPreExecuteModifyColumn(ColumnDefinition oldColumnDefinition, ColumnDefinition newColumnDefinition, boolean isForRevert) {
      List<String> sqls = new ArrayList<>();
      String oldDatatype = oldColumnDefinition.getDataType();
      String newDatatype = newColumnDefinition.getDataType();
      String newTableName = newColumnDefinition.getTableName();
      String newColumnName = newColumnDefinition.getColumnName();
      if (oldDatatype.equals("BIGINT") && newDatatype.equals("SERIAL")) {
         if (!isForRevert) {
            sqls.add("CREATE SEQUENCE " + newTableName.toLowerCase() + "_" + newColumnName.toLowerCase() + "_seq");
         } else {
            sqls.add("DROP SEQUENCE " + newTableName.toLowerCase() + "_" + newColumnName.toLowerCase() + "_seq");
         }
      }

      if (oldDatatype.equals("SERIAL") && newDatatype.equals("BIGINT") && isForRevert) {
         sqls.add(
            "SELECT setval('"
               + newTableName.toLowerCase()
               + "_"
               + newColumnName.toLowerCase()
               + "_seq', COALESCE(max("
               + newColumnName
               + "),0)) FROM "
               + newTableName
         );
         sqls.add("ALTER SEQUENCE " + newTableName.toLowerCase() + "_" + newColumnName.toLowerCase() + "_seq OWNED BY " + newTableName + "." + newColumnName);
      }

      return sqls;
   }

   @Override
   public List<String> getSQLForPostExecuteModifyColumn(ColumnDefinition oldColumnDefinition, ColumnDefinition newColumnDefinition, boolean isForRevert) {
      List<String> sqls = new ArrayList<>();
      String oldDatatype = oldColumnDefinition.getDataType();
      String newDatatype = newColumnDefinition.getDataType();
      String newTableName = newColumnDefinition.getTableName();
      String newColumnName = newColumnDefinition.getColumnName();
      if (oldDatatype.equals("BIGINT") && newDatatype.equals("SERIAL") && !isForRevert) {
         sqls.add("ALTER SEQUENCE " + newTableName.toLowerCase() + "_" + newColumnName.toLowerCase() + "_seq OWNED BY " + newTableName + "." + newColumnName);
         sqls.add(
            "SELECT setval('"
               + newTableName.toLowerCase()
               + "_"
               + newColumnName.toLowerCase()
               + "_seq', COALESCE(max("
               + newColumnName
               + "),0)) FROM "
               + newTableName
         );
      }

      if (oldDatatype.equals("SERIAL") && newDatatype.equals("BIGINT")) {
         if (!isForRevert) {
            sqls.add("DROP SEQUENCE " + newTableName.toLowerCase() + "_" + newColumnName.toLowerCase() + "_seq");
         } else {
            sqls.add("CREATE SEQUENCE " + newTableName.toLowerCase() + "_" + newColumnName.toLowerCase() + "_seq");
         }
      }

      return sqls;
   }

   @Override
   public String getAlterSQLforModifyColumn(String formedAlterSQL, ColumnDefinition oldColumnDefinition, ColumnDefinition newColumnDefinition) {
      if (oldColumnDefinition.getDataType().equals("BIGINT") && newColumnDefinition.getDataType().equals("SERIAL")) {
         String newColumnName = newColumnDefinition.getColumnName();
         String newTableName = newColumnDefinition.getTableName();
         return " ALTER "
            + newColumnName
            + " TYPE BIGINT , ALTER "
            + newColumnName
            + " SET DEFAULT nextval('"
            + newTableName.toLowerCase()
            + "_"
            + newColumnName.toLowerCase()
            + "_seq'), ALTER "
            + newColumnName
            + " SET NOT NULL";
      } else {
         return formedAlterSQL;
      }
   }
}
