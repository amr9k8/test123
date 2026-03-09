package com.adventnet.persistence;

import com.adventnet.db.persistence.metadata.DataTypeDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.AlterTableQuery;
import com.zoho.mickey.persistence.bean.WriteOnlyPersistence;
import java.sql.SQLException;
import java.util.List;

public interface Persistence extends ReadOnlyPersistence, WriteOnlyPersistence {
   void dropTables(String var1) throws DataAccessException, SQLException;

   void createTables(String var1) throws DataAccessException, SQLException;

   void createTables(List var1) throws DataAccessException, SQLException;

   void createTable(String var1, TableDefinition var2) throws DataAccessException, SQLException;

   void createTable(String var1, TableDefinition var2, String var3) throws DataAccessException, SQLException;

   void alterTable(AlterTableQuery var1) throws DataAccessException, SQLException;

   void dropTable(String var1) throws DataAccessException, SQLException;

   void addDataType(DataTypeDefinition var1) throws DataAccessException;
}
