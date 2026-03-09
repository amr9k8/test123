package com.adventnet.db.adapter;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexColumnDefinition;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.QueryConstructionException;
import com.zoho.mickey.Initializable;
import java.util.List;
import java.util.Properties;

public interface DTSQLGenerator extends Initializable {
   String getDefaultValue(Object var1);

   String getDBDataType(ColumnDefinition var1) throws QueryConstructionException;

   String getDTSpecificEncryptionString(Column var1, String var2);

   String getDTSpecificDecryptionString(Column var1, String var2);

   String getValue(Object var1, int var2, boolean var3);

   String handleCaseSensitive(String var1, boolean var2, boolean var3, Ansi92SQLGenerator.Clause var4);

   default String getSQLForIndexColumn(IndexColumnDefinition icd) {
      return null;
   }

   default void initialize(Properties properties) throws Exception {
   }

   default String getUsingSQLforModifyColumn(ColumnDefinition oldColumnDefinition, ColumnDefinition newColumnDefinition) throws QueryConstructionException {
      return null;
   }

   default List<String> getSQLForPreExecuteModifyColumn(ColumnDefinition oldColumnDefinition, ColumnDefinition newColumnDefinition, boolean isForRevert) throws QueryConstructionException {
      return null;
   }

   default List<String> getSQLForPostExecuteModifyColumn(ColumnDefinition oldColumnDefinition, ColumnDefinition newColumnDefinition, boolean isForRevert) throws QueryConstructionException {
      return null;
   }

   default String getAlterSQLforModifyColumn(String formedAlterSQL, ColumnDefinition oldColumnDefinition, ColumnDefinition newColumnDefinition) throws QueryConstructionException {
      return formedAlterSQL;
   }

   default String getComparatorString(int comparator) {
      return null;
   }
}
