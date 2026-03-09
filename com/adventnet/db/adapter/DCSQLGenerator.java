package com.adventnet.db.adapter;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.QueryConstructionException;
import java.util.List;
import java.util.Map;

public interface DCSQLGenerator {
   void getColumnsBufferForInsert(String var1, Map<Column, Object> var2, StringBuilder var3) throws QueryConstructionException;

   void getValueBufferForInsert(String var1, Map<Column, Object> var2, StringBuilder var3) throws QueryConstructionException;

   String getDCSpecificColumnName(String var1, String var2);

   String getDCSpecificColumnName(String var1);

   String getSQLForCast(String var1, Column var2);

   String getDCDataType(String var1);

   int getDCSQLType(String var1);

   boolean isUniqueKeySupported();

   void initSQLGenerator(SQLGenerator var1);

   Map getModifiedValueForUpdate(String var1, Map<Column, Object> var2) throws MetaDataException;

   String getSQLForArchiveTableCheckConstraint(String var1, List<ColumnDefinition> var2);

   List<String> getDCColumnNames(Map<Column, Object> var1) throws QueryConstructionException;
}
