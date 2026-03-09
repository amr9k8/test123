package com.adventnet.db.adapter;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.IndexDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.BulkLoad;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.CommonTableExpression;
import com.adventnet.ds.query.CreateTableLike;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.GroupByClause;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Properties;

public interface SQLGenerator {
   String getSQLForInsert(String var1, Map var2) throws QueryConstructionException;

   String getSQLForInsert(String var1, String[] var2, List<Map<Column, Object>> var3, int var4, InsertQueryImpl.Condition var5, boolean var6) throws QueryConstructionException;

   String getSQLForInsert(String var1, String[] var2, SelectQuery var3, InsertQueryImpl.Condition var4, TableDefinition var5) throws QueryConstructionException;

   String getSQLForOnDuplicateCondition(String var1, String[] var2, InsertQueryImpl.Condition var3) throws QueryConstructionException;

   String getSQLForAlterTable(AlterTableQuery var1) throws QueryConstructionException;

   String getSQLForDelete(String var1, Criteria var2) throws QueryConstructionException;

   String getSQLForDelete(DeleteQuery var1) throws QueryConstructionException;

   String getSQLForUpdate(String var1, Map var2, Criteria var3) throws QueryConstructionException;

   /** @deprecated */
   String getSQLForUpdate(String var1, Map var2, Criteria var3, List var4) throws QueryConstructionException;

   /** @deprecated */
   String getSQLForUpdate(List var1, Map var2, Criteria var3, List var4) throws QueryConstructionException;

   String getSQLforUpdate(UpdateQuery var1) throws QueryConstructionException;

   String getSQLforUpdate(UpdateQuery var1, Map var2) throws QueryConstructionException;

   String getSQLForSelect(Query var1) throws QueryConstructionException;

   String getSQLForPreparedStmtSelect(Query var1, Query var2) throws QueryConstructionException;

   String getSQLForDrop(String var1, boolean var2) throws QueryConstructionException;

   String getSQLForTruncate(String var1) throws QueryConstructionException;

   String getSQLForDrop(String var1, boolean var2, boolean var3) throws QueryConstructionException;

   String getSQLForLock(List var1) throws QueryConstructionException;

   String getSQLForLock(String var1) throws QueryConstructionException;

   String getSQLForCreateTable(TableDefinition var1) throws QueryConstructionException;

   String getSQLForCreateTable(TableDefinition var1, String var2) throws QueryConstructionException;

   String getDBSpecificColumnName(String var1);

   String getDBSpecificTableName(String var1);

   String getSQLForIndex(String var1, IndexDefinition var2) throws QueryConstructionException;

   String getSQLForDropIndex(String var1, String var2) throws QueryConstructionException;

   void setKey(String var1);

   String getKey();

   String formGroupByString(String[] var1, Criteria var2) throws QueryConstructionException;

   String formOrderByString(String[] var1, boolean[] var2) throws QueryConstructionException;

   String formWhereClause(Criteria var1) throws QueryConstructionException;

   String formJoinString(List var1, List<Table> var2) throws QueryConstructionException;

   String getGroupByClause(GroupByClause var1, List<Table> var2) throws QueryConstructionException;

   String formSelectClause(List var1) throws QueryConstructionException;

   void fillUserDataRange(Map var1) throws QueryConstructionException;

   List<String> getUpdateSQLForModifyColumnDataEncryption(AlterTableQuery var1) throws QueryConstructionException;

   String getDBDataType(ColumnDefinition var1) throws QueryConstructionException;

   String getSQLForCreateArchiveTable(CreateTableLike var1, String var2, boolean var3) throws QueryConstructionException;

   String getIndexName(String var1);

   void setFunctionTemplates(Properties var1) throws Exception;

   String getBulkSql(BulkLoad var1, BulkInsertObject var2) throws MetaDataException, SQLException, QueryConstructionException;

   String formBulkUpdateSql(BulkLoad var1) throws MetaDataException;

   String createTempTableSQL(String var1);

   String insertSQLForTemp(String var1);

   String getSQLForDelete(String var1, Join var2, Criteria var3) throws QueryConstructionException;

   String formCountSQL(String var1, boolean var2) throws Exception;

   String getSchemaQuery();

   String getSQLForBatchInsert(String var1) throws MetaDataException, QueryConstructionException;

   String getSQLForBatchUpdate(String var1, int[] var2, List<Object> var3) throws MetaDataException, QueryConstructionException;

   String getSQLForBatchUpdate(UpdateQuery var1) throws MetaDataException, QueryConstructionException;

   String escapeSpecialCharacters(String var1, int var2);

   String getSQLWithHiddenEncryptionKey(String var1);

   void initDCSQLGenerators();

   String getDBSpecificEncryptionString(Column var1, String var2);

   String getDBSpecificDecryptionString(Column var1, String var2);

   String getDBType();

   String getSQLForCount(String var1, Criteria var2) throws QueryConstructionException;

   DCSQLGenerator getDCSQLGeneratorForTable(String var1);

   DCSQLGenerator getDCSQLGenerator(String var1);

   String getDecryptSQL(String var1, String var2);

   String processDeleteSQLString(String var1) throws QueryConstructionException;

   Map postamble(List<String> var1) throws QueryConstructionException;

   String getSQLForIndex(String var1, IndexDefinition var2, boolean var3) throws QueryConstructionException;

   default String getToggleCollation() {
      return "";
   }

   default boolean isDBCS() {
      return true;
   }

   String getSQLForCTE(List<CommonTableExpression> var1) throws QueryConstructionException;

   String getValueString(Object var1, Column var2, int var3, boolean var4, boolean var5) throws QueryConstructionException;
}
