package com.adventnet.db.adapter;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.BulkLoad;
import com.adventnet.ds.query.UpdateQuery;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

public interface DCAdapter {
   void setValue(PreparedStatement var1, int var2, Map<String, Integer> var3, Map<String, Object> var4) throws SQLException;

   UpdateQuery getModifiedUpdateQuery(UpdateQuery var1) throws MetaDataException;

   void addDynamicColumn(Connection var1, AlterTableQuery var2) throws SQLException;

   void deleteDynamicColumn(Connection var1, AlterTableQuery var2) throws SQLException;

   void validateVersion(Connection var1);

   void modifyDynamicColumn(Connection var1, AlterTableQuery var2) throws SQLException;

   void renameDynamicColumn(Connection var1, AlterTableQuery var2) throws SQLException;

   String getDataType(String var1, String var2) throws MetaDataException;

   void deleteAllDynamicColumns(Connection var1, String var2) throws SQLException;

   void preAlterTable(Connection var1, AlterTableQuery var2) throws SQLException;

   void initDBAdapter(DBAdapter var1);

   void loadDynamicColumnDetails(BulkInsertObject var1, BulkLoad var2, List<String> var3, int[] var4, int var5) throws MetaDataException;

   Object getModifiedObjectForDynamicColumn(Object var1, String var2, Object var3) throws Exception;
}
