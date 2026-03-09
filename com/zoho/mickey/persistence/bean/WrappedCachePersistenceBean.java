package com.zoho.mickey.persistence.bean;

import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.mfw.bean.Initializable;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.ReadOnlyPersistence;
import com.adventnet.persistence.Row;
import com.zoho.mickey.MEHelper;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class WrappedCachePersistenceBean implements Initializable, ReadOnlyPersistence {
   private static final Logger LOGGER = Logger.getLogger(WrappedCachePersistenceBean.class.getName());
   private static ReadOnlyPersistence readOnlyPersistence = null;
   private static ReadOnlyPersistence readOnlyPersistenceforROServer = null;

   public void initialize(DataObject beanDO) throws Exception {
      Iterator itr = beanDO.getRows("BeanProperties");
      Row row = null;

      while (itr.hasNext()) {
         row = (Row)itr.next();
         String beanName = (String)row.get("PROPERTY");
         if (beanName.equals("ROServerBean")) {
            readOnlyPersistenceforROServer = (ReadOnlyPersistence)BeanUtil.lookup((String)row.get("VALUE"));
         }

         if (beanName.equals("ServerBean")) {
            readOnlyPersistence = (ReadOnlyPersistence)BeanUtil.lookup((String)row.get("VALUE"));
         }
      }

      if (readOnlyPersistenceforROServer == null) {
         readOnlyPersistenceforROServer = (ReadOnlyPersistence)BeanUtil.lookup("PureCachedPersistence");
      }

      if (readOnlyPersistence == null) {
         readOnlyPersistence = (ReadOnlyPersistence)BeanUtil.lookup("PureReadOnlyPersistence");
      }

      LOGGER.log(Level.FINE, "readCacheBean for ROServer is initialized with {0}", readOnlyPersistenceforROServer.getClass().getName());
      LOGGER.log(Level.FINE, "readCacheBean for Server is initialized with {0}", readOnlyPersistence.getClass().getName());
   }

   private ReadOnlyPersistence getBean() {
      return MEHelper.isServerReadOnly() ? readOnlyPersistenceforROServer : readOnlyPersistence;
   }

   @Override
   public DataObject get(String tableName, Row instance) throws DataAccessException {
      return this.getBean().get(tableName, instance);
   }

   @Override
   public DataObject get(String tableName, List instances) throws DataAccessException {
      return this.getBean().get(tableName, instances);
   }

   @Override
   public DataObject get(String tableName, Criteria condition) throws DataAccessException {
      return this.getBean().get(tableName, condition);
   }

   @Override
   public DataObject get(List tableNames, Criteria condition) throws DataAccessException {
      return this.getBean().get(tableNames, condition);
   }

   @Override
   public DataObject get(List tableNames, List instances) throws DataAccessException {
      return this.getBean().get(tableNames, instances);
   }

   @Override
   public DataObject get(List tableNames, Row instance) throws DataAccessException {
      return this.getBean().get(tableNames, instance);
   }

   @Override
   public DataObject get(List tableNames, List optionalTableNames, Criteria condition) throws DataAccessException {
      return this.getBean().get(tableNames, optionalTableNames, condition);
   }

   @Override
   public DataObject get(SelectQuery condition) throws DataAccessException {
      return this.getBean().get(condition);
   }

   @Override
   public DataObject getForPersonalities(List personalities, Criteria condition) throws DataAccessException {
      return this.getBean().get(personalities, condition);
   }

   @Override
   public DataObject getForPersonalities(List personalities, List instances) throws DataAccessException {
      return this.getBean().getForPersonalities(personalities, instances);
   }

   @Override
   public DataObject getForPersonalities(List personalities, Row instance) throws DataAccessException {
      return this.getBean().getForPersonalities(personalities, instance);
   }

   @Override
   public DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, Row instance) throws DataAccessException {
      return this.getBean().getForPersonalities(personalities, deepRetrievedPersonalities, instance);
   }

   @Override
   public DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, List instances) throws DataAccessException {
      return this.getBean().getForPersonalities(personalities, deepRetrievedPersonalities, instances);
   }

   @Override
   public DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, Criteria condition) throws DataAccessException {
      return this.getBean().getForPersonalities(personalities, deepRetrievedPersonalities, condition);
   }

   @Override
   public DataObject getForPersonality(String personalyName, Criteria condition) throws DataAccessException {
      return this.getBean().getForPersonality(personalyName, condition);
   }

   @Override
   public DataObject getForPersonality(String personalityName, List instances) throws DataAccessException {
      return this.getBean().getForPersonality(personalityName, instances);
   }

   @Override
   public DataObject getForPersonality(String personalityName, Row instance) throws DataAccessException {
      return this.getBean().getForPersonality(personalityName, instance);
   }

   @Override
   public List getPersonalities(Row instance) throws DataAccessException {
      return this.getBean().getPersonalities(instance);
   }

   @Override
   public DataObject getCompleteData(Row row) throws DataAccessException {
      return this.getBean().getCompleteData(row);
   }

   @Override
   public DataObject getPrimaryKeys(String tableName, Criteria condition) throws DataAccessException {
      return this.getBean().getPrimaryKeys(tableName, condition);
   }

   @Override
   public boolean isInstanceOf(Row instance, List personalities) throws DataAccessException {
      return this.getBean().isInstanceOf(instance, personalities);
   }

   @Override
   public boolean isInstanceOf(Row instance, String personalityName) throws DataAccessException {
      return this.getBean().isInstanceOf(instance, personalityName);
   }

   @Override
   public List getDominantPersonalities(Row instance) throws DataAccessException {
      return this.getBean().getDominantPersonalities(instance);
   }

   @Override
   public DataObject get(SelectQuery query, Object[] values) throws DataAccessException {
      return this.getBean().get(query, values);
   }
}
