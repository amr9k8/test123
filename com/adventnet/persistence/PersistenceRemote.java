package com.adventnet.persistence;

import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.UpdateQuery;
import java.rmi.RemoteException;
import java.sql.SQLException;
import java.util.List;

public interface PersistenceRemote {
   DataObject add(DataObject var1) throws DataAccessException, RemoteException;

   DataObject constructDataObject() throws DataAccessException, RemoteException;

   void delete(Criteria var1) throws DataAccessException, RemoteException;

   void delete(Row var1) throws DataAccessException, RemoteException;

   DataObject get(String var1, Row var2) throws DataAccessException, RemoteException;

   DataObject get(String var1, List var2) throws DataAccessException, RemoteException;

   DataObject get(String var1, Criteria var2) throws DataAccessException, RemoteException;

   DataObject get(List var1, Criteria var2) throws DataAccessException, RemoteException;

   DataObject get(List var1, List var2) throws DataAccessException, RemoteException;

   DataObject get(List var1, Row var2) throws DataAccessException, RemoteException;

   DataObject get(List var1, List var2, Criteria var3) throws DataAccessException, RemoteException;

   DataObject get(SelectQuery var1) throws DataAccessException, RemoteException;

   DataObject getForPersonalities(List var1, Criteria var2) throws DataAccessException, RemoteException;

   DataObject getForPersonalities(List var1, List var2) throws DataAccessException, RemoteException;

   DataObject getForPersonalities(List var1, Row var2) throws DataAccessException, RemoteException;

   DataObject getForPersonalities(List var1, List var2, Row var3) throws DataAccessException, RemoteException;

   DataObject getForPersonalities(List var1, List var2, List var3) throws DataAccessException, RemoteException;

   DataObject getForPersonalities(List var1, List var2, Criteria var3) throws DataAccessException, RemoteException;

   DataObject getForPersonality(String var1, Criteria var2) throws DataAccessException, RemoteException;

   DataObject getForPersonality(String var1, List var2) throws DataAccessException, RemoteException;

   DataObject getForPersonality(String var1, Row var2) throws DataAccessException, RemoteException;

   List getPersonalities(Row var1) throws DataAccessException, RemoteException;

   DataObject getCompleteData(Row var1) throws DataAccessException, RemoteException;

   DataObject getPrimaryKeys(String var1, Criteria var2) throws DataAccessException, RemoteException;

   boolean isInstanceOf(Row var1, List var2) throws DataAccessException, RemoteException;

   boolean isInstanceOf(Row var1, String var2) throws DataAccessException, RemoteException;

   DataObject update(DataObject var1) throws DataAccessException, RemoteException;

   void update(UpdateQuery var1) throws DataAccessException, RemoteException;

   List getDominantPersonalities(Row var1) throws DataAccessException, RemoteException;

   DataObject fillGeneratedValues(DataObject var1) throws DataAccessException, RemoteException;

   void dropTables(String var1) throws DataAccessException, SQLException, RemoteException;

   void createTables(String var1) throws DataAccessException, SQLException, RemoteException;

   void createTables(List var1) throws DataAccessException, SQLException, RemoteException;

   void createTable(String var1, TableDefinition var2) throws DataAccessException, SQLException, RemoteException;

   void alterTable(AlterTableQuery var1) throws DataAccessException, SQLException, RemoteException;

   void dropTable(String var1) throws DataAccessException, SQLException, RemoteException;
}
