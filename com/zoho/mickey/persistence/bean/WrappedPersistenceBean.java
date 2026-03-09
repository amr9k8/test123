package com.zoho.mickey.persistence.bean;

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
import com.adventnet.persistence.Row;
import com.zoho.mickey.MEHelper;
import java.sql.SQLException;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WrappedPersistenceBean implements Initializable, Persistence {
   private static final Logger LOGGER = Logger.getLogger(WrappedPersistenceBean.class.getName());
   private static Persistence readOnlyServerBean = null;
   private static Persistence persistenceBean = null;

   public void initialize(DataObject beanDO) throws Exception {
      Iterator itr = beanDO.getRows("BeanProperties");
      Row row = null;

      while (itr.hasNext()) {
         row = (Row)itr.next();
         String beanName = (String)row.get("PROPERTY");
         if (beanName.equals("ROServerBean")) {
            readOnlyServerBean = (Persistence)BeanUtil.lookup((String)row.get("VALUE"));
         }

         if (beanName.equals("ServerBean")) {
            persistenceBean = (Persistence)BeanUtil.lookup((String)row.get("VALUE"));
         }
      }

      if (readOnlyServerBean == null) {
         readOnlyServerBean = (Persistence)BeanUtil.lookup("ReadOnlyServerBean");
      }

      if (persistenceBean == null) {
         persistenceBean = (Persistence)BeanUtil.lookup("PersistenceBean");
      }

      LOGGER.log(Level.FINE, "Persistence bean for RO Server is initialized with {0}", readOnlyServerBean.getClass().getName());
      LOGGER.log(Level.FINE, "Persistence bean for Server is is initialized with {0}", persistenceBean.getClass().getName());
   }

   @Override
   public DataObject update(DataObject dataObject) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.update(dataObject) : persistenceBean.update(dataObject);
   }

   @Override
   public int update(UpdateQuery updateQuery) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.update(updateQuery) : persistenceBean.update(updateQuery);
   }

   @Override
   public int delete(DeleteQuery deleteQuery) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.delete(deleteQuery) : persistenceBean.delete(deleteQuery);
   }

   @Override
   public DataObject add(DataObject dobj) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.add(dobj) : persistenceBean.add(dobj);
   }

   @Override
   public DataObject get(String tableName, Row instance) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.get(tableName, instance) : persistenceBean.get(tableName, instance);
   }

   @Override
   public DataObject get(String tableName, List instances) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.get(tableName, instances) : persistenceBean.get(tableName, instances);
   }

   @Override
   public DataObject get(String tableName, Criteria condition) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.get(tableName, condition) : persistenceBean.get(tableName, condition);
   }

   @Override
   public DataObject get(List tableNames, Criteria condition) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.get(tableNames, condition) : persistenceBean.get(tableNames, condition);
   }

   @Override
   public DataObject get(List tableNames, List instances) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.get(tableNames, instances) : persistenceBean.get(tableNames, instances);
   }

   @Override
   public DataObject get(List tableNames, Row instance) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.get(tableNames, instance) : persistenceBean.get(tableNames, instance);
   }

   @Override
   public DataObject get(List tableNames, List optionalTableNames, Criteria condition) throws DataAccessException {
      return MEHelper.isServerReadOnly()
         ? readOnlyServerBean.get(tableNames, optionalTableNames, condition)
         : persistenceBean.get(tableNames, optionalTableNames, condition);
   }

   @Override
   public DataObject get(SelectQuery condition) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.get(condition) : persistenceBean.get(condition);
   }

   @Override
   public DataObject getForPersonalities(List personalities, Criteria condition) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.get(personalities, condition) : persistenceBean.get(personalities, condition);
   }

   @Override
   public DataObject getForPersonalities(List personalities, List instances) throws DataAccessException {
      return MEHelper.isServerReadOnly()
         ? readOnlyServerBean.getForPersonalities(personalities, instances)
         : persistenceBean.getForPersonalities(personalities, instances);
   }

   @Override
   public DataObject getForPersonalities(List personalities, Row instance) throws DataAccessException {
      return MEHelper.isServerReadOnly()
         ? readOnlyServerBean.getForPersonalities(personalities, instance)
         : persistenceBean.getForPersonalities(personalities, instance);
   }

   @Override
   public DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, Row instance) throws DataAccessException {
      return MEHelper.isServerReadOnly()
         ? readOnlyServerBean.getForPersonalities(personalities, deepRetrievedPersonalities, instance)
         : persistenceBean.getForPersonalities(personalities, deepRetrievedPersonalities, instance);
   }

   @Override
   public DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, List instances) throws DataAccessException {
      return MEHelper.isServerReadOnly()
         ? readOnlyServerBean.getForPersonalities(personalities, deepRetrievedPersonalities, instances)
         : persistenceBean.getForPersonalities(personalities, deepRetrievedPersonalities, instances);
   }

   @Override
   public DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, Criteria condition) throws DataAccessException {
      return MEHelper.isServerReadOnly()
         ? readOnlyServerBean.getForPersonalities(personalities, deepRetrievedPersonalities, condition)
         : persistenceBean.getForPersonalities(personalities, deepRetrievedPersonalities, condition);
   }

   @Override
   public DataObject getForPersonality(String personalyName, Criteria condition) throws DataAccessException {
      return MEHelper.isServerReadOnly()
         ? readOnlyServerBean.getForPersonality(personalyName, condition)
         : persistenceBean.getForPersonality(personalyName, condition);
   }

   @Override
   public DataObject getForPersonality(String personalityName, List instances) throws DataAccessException {
      return MEHelper.isServerReadOnly()
         ? readOnlyServerBean.getForPersonality(personalityName, instances)
         : persistenceBean.getForPersonality(personalityName, instances);
   }

   @Override
   public DataObject getForPersonality(String personalityName, Row instance) throws DataAccessException {
      return MEHelper.isServerReadOnly()
         ? readOnlyServerBean.getForPersonality(personalityName, instance)
         : persistenceBean.getForPersonality(personalityName, instance);
   }

   @Override
   public List getPersonalities(Row instance) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.getPersonalities(instance) : persistenceBean.getPersonalities(instance);
   }

   @Override
   public DataObject getCompleteData(Row row) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.getCompleteData(row) : persistenceBean.getCompleteData(row);
   }

   @Override
   public DataObject getPrimaryKeys(String tableName, Criteria condition) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.getPrimaryKeys(tableName, condition) : persistenceBean.getPrimaryKeys(tableName, condition);
   }

   @Override
   public boolean isInstanceOf(Row instance, List personalities) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.isInstanceOf(instance, personalities) : persistenceBean.isInstanceOf(instance, personalities);
   }

   @Override
   public boolean isInstanceOf(Row instance, String personalityName) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.isInstanceOf(instance, personalityName) : persistenceBean.isInstanceOf(instance, personalityName);
   }

   @Override
   public List getDominantPersonalities(Row instance) throws DataAccessException {
      return MEHelper.isServerReadOnly() ? readOnlyServerBean.getDominantPersonalities(instance) : persistenceBean.getDominantPersonalities(instance);
   }

   @Override
   public DataObject constructDataObject() throws DataAccessException {
      return DataAccess.constructDataObject();
   }

   @Override
   public void delete(Criteria condition) throws DataAccessException {
      if (MEHelper.isServerReadOnly()) {
         throw new UnsupportedOperationException("This operation is not supported in RO Server");
      } else {
         persistenceBean.delete(condition);
      }
   }

   @Override
   public void delete(Row row) throws DataAccessException {
      if (MEHelper.isServerReadOnly()) {
         throw new UnsupportedOperationException("This operation is not supported in RO Server");
      } else {
         persistenceBean.delete(row);
      }
   }

   @Override
   public DataObject fillGeneratedValues(DataObject dataObject) throws DataAccessException {
      if (MEHelper.isServerReadOnly()) {
         throw new UnsupportedOperationException("This operation is not supported in RO Server");
      } else {
         return persistenceBean.fillGeneratedValues(dataObject);
      }
   }

   @Override
   public void dropTables(String moduleName) throws DataAccessException, SQLException {
      if (MEHelper.isServerReadOnly()) {
         throw new UnsupportedOperationException("This operation is not supported in RO Server");
      } else {
         persistenceBean.dropTables(moduleName);
      }
   }

   @Override
   public void createTables(String moduleName) throws DataAccessException, SQLException {
      if (MEHelper.isServerReadOnly()) {
         throw new UnsupportedOperationException("This operation is not supported in RO Server");
      } else {
         persistenceBean.createTables(moduleName);
      }
   }

   @Override
   public void createTables(List tables) throws DataAccessException, SQLException {
      if (MEHelper.isServerReadOnly()) {
         throw new UnsupportedOperationException("This operation is not supported in RO Server");
      } else {
         persistenceBean.createTables(tables);
      }
   }

   @Override
   public void createTable(String moduleName, TableDefinition tableDefinition) throws DataAccessException, SQLException {
      if (MEHelper.isServerReadOnly()) {
         throw new UnsupportedOperationException("This operation is not supported in RO Server");
      } else {
         persistenceBean.createTable(moduleName, tableDefinition);
      }
   }

   @Override
   public void createTable(String moduleName, TableDefinition tableDefinition, String createTableOption) throws DataAccessException, SQLException {
      if (MEHelper.isServerReadOnly()) {
         throw new UnsupportedOperationException("This operation is not supported in RO Server");
      } else {
         persistenceBean.createTable(moduleName, tableDefinition, createTableOption);
      }
   }

   @Override
   public void alterTable(AlterTableQuery alterTableQuery) throws DataAccessException, SQLException {
      if (MEHelper.isServerReadOnly()) {
         throw new UnsupportedOperationException("This operation is not supported in RO Server");
      } else {
         persistenceBean.alterTable(alterTableQuery);
      }
   }

   @Override
   public void dropTable(String tableName) throws DataAccessException, SQLException {
      if (MEHelper.isServerReadOnly()) {
         throw new UnsupportedOperationException("This operation is not supported in RO Server");
      } else {
         persistenceBean.dropTable(tableName);
      }
   }

   @Override
   public void addDataType(DataTypeDefinition udtDefinition) throws DataAccessException {
      if (MEHelper.isServerReadOnly()) {
         throw new UnsupportedOperationException("This operation is not supported in RO Server");
      } else {
         persistenceBean.addDataType(udtDefinition);
      }
   }

   @Override
   public DataObject get(SelectQuery query, Object[] values) throws DataAccessException {
      return persistenceBean.get(query, values);
   }

   @Override
   public void add(InsertQueryImpl insertQuery) throws DataAccessException {
      throw new UnsupportedOperationException("ROServer is not yet supported for InsertQueryImpl.");
   }
}
