package com.adventnet.persistence;

import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.mfw.bean.Initializable;
import com.adventnet.persistence.interceptor.PersistenceInterceptor;
import com.adventnet.persistence.interceptor.RetrievePersistenceRequest;
import com.adventnet.persistence.personality.PersonalityConfigurationUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ReadOnlyPersistenceBean implements Initializable, ReadOnlyPersistence {
   private static final String CLASS_NAME = ReadOnlyPersistenceBean.class.getName();
   private static final Logger logger = Logger.getLogger(CLASS_NAME);
   private static final String CORE_INTERCEPTOR = "com.adventnet.persistence.interceptor.CorePersistenceInterceptor";
   PersistenceInterceptor startup = null;

   public void initialize(DataObject beanDO) throws Exception {
      logger.log(Level.FINEST, "BeanDO :: {0}", beanDO);
      PersistenceInterceptor current = null;
      Iterator i = beanDO.getRows("BeanInterceptor");
      List interceptors = new ArrayList();

      while (i.hasNext()) {
         Row interceptorRow = (Row)i.next();
         String interceptorName = (String)interceptorRow.get("CLASSNAME");
         var interceptor = (PersistenceInterceptor & PersistenceInterceptor)Class.forName(interceptorName).newInstance();
         interceptor.setBeanConfiguration(beanDO);
         interceptors.add(interceptor);
      }

      PersistenceInterceptor interceptor = (PersistenceInterceptor)Class.forName("com.adventnet.persistence.interceptor.CorePersistenceInterceptor")
         .newInstance();
      interceptors.add(interceptor);
      this.startup = (PersistenceInterceptor)interceptors.get(0);
      current = this.startup;

      for (int j = 1; j < interceptors.size(); j++) {
         interceptor = (PersistenceInterceptor)interceptors.get(j);
         current.setNextInterceptor(interceptor);
         current = interceptor;
      }
   }

   @Override
   public DataObject get(String tableName, Row instance) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableName, instance);
      return (DataObject)this.startup.process(new RetrievePersistenceRequest(sq));
   }

   @Override
   public DataObject get(String tableName, List instances) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableName, instances);
      return (DataObject)this.startup.process(new RetrievePersistenceRequest(sq));
   }

   @Override
   public DataObject get(String tableName, Criteria condition) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableName, condition);
      return (DataObject)this.startup.process(new RetrievePersistenceRequest(sq));
   }

   @Override
   public DataObject get(List tableNames, Criteria condition) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableNames, condition);
      return (DataObject)this.startup.process(new RetrievePersistenceRequest(sq));
   }

   @Override
   public DataObject get(List tableNames, List instances) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableNames, instances);
      return (DataObject)this.startup.process(new RetrievePersistenceRequest(sq));
   }

   @Override
   public DataObject get(List tableNames, Row instance) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableNames, instance);
      return (DataObject)this.startup.process(new RetrievePersistenceRequest(sq));
   }

   @Override
   public DataObject get(List tableNames, List optionalTableNames, Criteria condition) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableNames, optionalTableNames, condition);
      return (DataObject)this.startup.process(new RetrievePersistenceRequest(sq));
   }

   @Override
   public DataObject get(SelectQuery selectQuery) throws DataAccessException {
      return (DataObject)this.startup.process(new RetrievePersistenceRequest(selectQuery));
   }

   @Override
   public DataObject get(SelectQuery selectQuery, Object[] values) throws DataAccessException {
      return (DataObject)this.startup.process(new RetrievePersistenceRequest(selectQuery, values));
   }

   @Override
   public DataObject getForPersonalities(List personalities, Criteria condition) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonalities(personalities, condition);
      return (DataObject)this.startup.process(new RetrievePersistenceRequest(query));
   }

   @Override
   public DataObject getForPersonalities(List personalities, List instances) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonalities(personalities, instances);
      return (DataObject)this.startup.process(new RetrievePersistenceRequest(query));
   }

   @Override
   public DataObject getForPersonalities(List personalities, Row instance) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonalities(personalities, instance);
      return (DataObject)this.startup.process(new RetrievePersistenceRequest(query));
   }

   @Override
   public DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, Row instance) throws DataAccessException {
      if (PersonalityConfigurationUtil.areAllPersonalitiesNotIndexed(deepRetrievedPersonalities)) {
         SelectQuery query = QueryConstructor.getForPersonalities(personalities, deepRetrievedPersonalities, QueryConstructor.formCriteria(instance));
         return (DataObject)this.startup.process(new RetrievePersistenceRequest(query));
      } else {
         return DataAccess.getForPersonalities(personalities, deepRetrievedPersonalities, instance);
      }
   }

   @Override
   public DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, List instances) throws DataAccessException {
      if (PersonalityConfigurationUtil.areAllPersonalitiesNotIndexed(deepRetrievedPersonalities)) {
         SelectQuery query = QueryConstructor.getForPersonalities(personalities, deepRetrievedPersonalities, QueryConstructor.formCriteria(instances));
         return (DataObject)this.startup.process(new RetrievePersistenceRequest(query));
      } else {
         return DataAccess.getForPersonalities(personalities, deepRetrievedPersonalities, instances);
      }
   }

   @Override
   public DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, Criteria condition) throws DataAccessException {
      if (PersonalityConfigurationUtil.areAllPersonalitiesNotIndexed(deepRetrievedPersonalities)) {
         SelectQuery query = QueryConstructor.getForPersonalities(personalities, deepRetrievedPersonalities, condition);
         return (DataObject)this.startup.process(new RetrievePersistenceRequest(query));
      } else {
         return DataAccess.getForPersonalities(personalities, deepRetrievedPersonalities, condition);
      }
   }

   @Override
   public DataObject getForPersonality(String personalityName, Criteria condition) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonality(personalityName, condition);
      return (DataObject)this.startup.process(new RetrievePersistenceRequest(query));
   }

   @Override
   public DataObject getForPersonality(String personalityName, List instances) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonality(personalityName, instances);
      return (DataObject)this.startup.process(new RetrievePersistenceRequest(query));
   }

   @Override
   public DataObject getForPersonality(String personalityName, Row instance) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonality(personalityName, instance);
      return (DataObject)this.startup.process(new RetrievePersistenceRequest(query));
   }

   @Override
   public List getPersonalities(Row instance) throws DataAccessException {
      return DataAccess.getPersonalities(instance);
   }

   @Override
   public DataObject getCompleteData(Row row) throws DataAccessException {
      return DataAccess.getCompleteData(row);
   }

   @Override
   public DataObject getPrimaryKeys(String tableName, Criteria condition) throws DataAccessException {
      return DataAccess.getPrimaryKeys(tableName, condition);
   }

   @Override
   public boolean isInstanceOf(Row instance, List personalities) throws DataAccessException {
      return DataAccess.isInstanceOf(instance, personalities);
   }

   @Override
   public boolean isInstanceOf(Row instance, String personalityName) throws DataAccessException {
      return DataAccess.isInstanceOf(instance, personalityName);
   }

   @Override
   public List getDominantPersonalities(Row instance) throws DataAccessException {
      return DataAccess.getDominantPersonalities(instance);
   }
}
