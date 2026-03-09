package com.zoho.mickey.server.readonly.bean;

import com.adventnet.db.persistence.metadata.DataTypeDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.mfw.bean.Initializable;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.ReadOnlyPersistence;
import com.adventnet.persistence.Row;
import com.zoho.mickey.persistence.bean.WriteOnlyPersistence;
import java.sql.SQLException;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ReadOnlyServerBean implements Initializable, Persistence {
   private static final Logger LOGGER = Logger.getLogger(ReadOnlyServerBean.class.getName());
   private static ReadOnlyPersistence readOnlyBean = null;
   private static WriteOnlyPersistence writeOnlyBean = null;

   public void initialize(DataObject beanDO) throws Exception {
      Iterator itr = beanDO.getRows("BeanProperties");
      Row row = null;

      while (itr.hasNext()) {
         row = (Row)itr.next();
         String beanName = (String)row.get("PROPERTY");
         if (beanName.equals("ROBean")) {
            readOnlyBean = (ReadOnlyPersistence)BeanUtil.lookup((String)row.get("VALUE"));
         }

         if (beanName.equals("WOBean")) {
            writeOnlyBean = (WriteOnlyPersistence)BeanUtil.lookup((String)row.get("VALUE"));
         }
      }

      if (readOnlyBean == null) {
         readOnlyBean = (ReadOnlyPersistence)BeanUtil.lookup("PureReadOnlyPersistence");
      }

      if (writeOnlyBean == null) {
         writeOnlyBean = (WriteOnlyPersistence)BeanUtil.lookup("ChronicleQueueBean");
      }

      LOGGER.log(Level.FINE, "readOnlyBean is initialized with {0}", readOnlyBean.getClass().getName());
      LOGGER.log(Level.FINE, "writeOnlyBean is initialized with {0}", writeOnlyBean.getClass().getName());
   }

   @Override
   public DataObject update(DataObject dataObject) throws DataAccessException {
      return writeOnlyBean.update(dataObject);
   }

   @Override
   public int update(UpdateQuery updateQuery) throws DataAccessException {
      return writeOnlyBean.update(updateQuery);
   }

   @Override
   public int delete(DeleteQuery deleteQuery) throws DataAccessException {
      return writeOnlyBean.delete(deleteQuery);
   }

   @Override
   public DataObject add(DataObject dobj) throws DataAccessException {
      return writeOnlyBean.add(dobj);
   }

   @Override
   public DataObject get(String tableName, Row instance) throws DataAccessException {
      return readOnlyBean.get(tableName, instance);
   }

   @Override
   public DataObject get(String tableName, List instances) throws DataAccessException {
      return readOnlyBean.get(tableName, instances);
   }

   @Override
   public DataObject get(String tableName, Criteria condition) throws DataAccessException {
      return readOnlyBean.get(tableName, condition);
   }

   @Override
   public DataObject get(List tableNames, Criteria condition) throws DataAccessException {
      return readOnlyBean.get(tableNames, condition);
   }

   @Override
   public DataObject get(List tableNames, List instances) throws DataAccessException {
      return readOnlyBean.get(tableNames, instances);
   }

   @Override
   public DataObject get(List tableNames, Row instance) throws DataAccessException {
      return readOnlyBean.get(tableNames, instance);
   }

   @Override
   public DataObject get(List tableNames, List optionalTableNames, Criteria condition) throws DataAccessException {
      return readOnlyBean.get(tableNames, optionalTableNames, condition);
   }

   @Override
   public DataObject get(SelectQuery condition) throws DataAccessException {
      return readOnlyBean.get(condition);
   }

   @Override
   public DataObject getForPersonalities(List personalities, Criteria condition) throws DataAccessException {
      return readOnlyBean.get(personalities, condition);
   }

   @Override
   public DataObject getForPersonalities(List personalities, List instances) throws DataAccessException {
      return readOnlyBean.getForPersonalities(personalities, instances);
   }

   @Override
   public DataObject getForPersonalities(List personalities, Row instance) throws DataAccessException {
      return readOnlyBean.getForPersonalities(personalities, instance);
   }

   @Override
   public DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, Row instance) throws DataAccessException {
      return readOnlyBean.getForPersonalities(personalities, deepRetrievedPersonalities, instance);
   }

   @Override
   public DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, List instances) throws DataAccessException {
      return readOnlyBean.getForPersonalities(personalities, deepRetrievedPersonalities, instances);
   }

   @Override
   public DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, Criteria condition) throws DataAccessException {
      return readOnlyBean.getForPersonalities(personalities, deepRetrievedPersonalities, condition);
   }

   @Override
   public DataObject getForPersonality(String personalyName, Criteria condition) throws DataAccessException {
      return readOnlyBean.getForPersonality(personalyName, condition);
   }

   @Override
   public DataObject getForPersonality(String personalityName, List instances) throws DataAccessException {
      return readOnlyBean.getForPersonality(personalityName, instances);
   }

   @Override
   public DataObject getForPersonality(String personalityName, Row instance) throws DataAccessException {
      return readOnlyBean.getForPersonality(personalityName, instance);
   }

   @Override
   public List getPersonalities(Row instance) throws DataAccessException {
      return readOnlyBean.getPersonalities(instance);
   }

   @Override
   public DataObject getCompleteData(Row row) throws DataAccessException {
      return readOnlyBean.getCompleteData(row);
   }

   @Override
   public DataObject getPrimaryKeys(String tableName, Criteria condition) throws DataAccessException {
      return readOnlyBean.getPrimaryKeys(tableName, condition);
   }

   @Override
   public boolean isInstanceOf(Row instance, List personalities) throws DataAccessException {
      return readOnlyBean.isInstanceOf(instance, personalities);
   }

   @Override
   public boolean isInstanceOf(Row instance, String personalityName) throws DataAccessException {
      return readOnlyBean.isInstanceOf(instance, personalityName);
   }

   @Override
   public List getDominantPersonalities(Row instance) throws DataAccessException {
      return readOnlyBean.getDominantPersonalities(instance);
   }

   @Override
   public DataObject constructDataObject() throws DataAccessException {
      return DataAccess.constructDataObject();
   }

   @Override
   public void delete(Criteria condition) throws DataAccessException {
      throw new UnsupportedOperationException("This operation is not supported");
   }

   @Override
   public void delete(Row row) throws DataAccessException {
      throw new UnsupportedOperationException("This operation is not supported");
   }

   @Override
   public DataObject fillGeneratedValues(DataObject dataObject) throws DataAccessException {
      throw new UnsupportedOperationException("This operation is not supported");
   }

   @Override
   public void dropTables(String moduleName) throws DataAccessException, SQLException {
      throw new UnsupportedOperationException("This operation is not supported");
   }

   @Override
   public void createTables(String moduleName) throws DataAccessException, SQLException {
      throw new UnsupportedOperationException("This operation is not supported");
   }

   @Override
   public void createTables(List tables) throws DataAccessException, SQLException {
      throw new UnsupportedOperationException("This operation is not supported");
   }

   @Override
   public void createTable(String moduleName, TableDefinition tableDefinition) throws DataAccessException, SQLException {
      throw new UnsupportedOperationException("This operation is not supported");
   }

   @Override
   public void createTable(String moduleName, TableDefinition tableDefinition, String createTableOption) throws DataAccessException, SQLException {
      throw new UnsupportedOperationException("This operation is not supported");
   }

   @Override
   public void alterTable(AlterTableQuery alterTableQuery) throws DataAccessException, SQLException {
      throw new UnsupportedOperationException("This operation is not supported");
   }

   @Override
   public void dropTable(String tableName) throws DataAccessException, SQLException {
      throw new UnsupportedOperationException("This operation is not supported");
   }

   @Override
   public void addDataType(DataTypeDefinition udtDefinition) throws DataAccessException {
      throw new UnsupportedOperationException("This operation is not supported");
   }

   @Override
   public DataObject get(SelectQuery query, Object[] values) throws DataAccessException {
      return readOnlyBean.get(query, values);
   }

   @Override
   public void add(InsertQueryImpl insertQuery) throws DataAccessException {
      throw new UnsupportedOperationException("ROServer is not yet supported for InsertQueryImpl.");
   }
}
