package com.adventnet.persistence;

import com.adventnet.db.persistence.metadata.DataTypeDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.mfw.bean.Initializable;
import com.adventnet.persistence.interceptor.CreatePersistenceRequest;
import com.adventnet.persistence.interceptor.DeletePersistenceRequest;
import com.adventnet.persistence.interceptor.ModifyPersistenceRequest;
import com.adventnet.persistence.interceptor.PersistenceInterceptor;
import com.adventnet.persistence.interceptor.PersistenceRequest;
import com.adventnet.persistence.interceptor.RetrievePersistenceRequest;
import com.adventnet.persistence.interceptor.TerminalPersistenceRequest;
import com.adventnet.persistence.internal.Operation;
import com.adventnet.persistence.personality.PersonalityConfigurationUtil;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Stack;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PersistenceBean implements Initializable, Persistence, ReadOnlyPersistence {
   private static final String CLASS_NAME = PersistenceBean.class.getName();
   private static final Logger logger = Logger.getLogger(CLASS_NAME);
   private static final String CORE_INTERCEPTOR = "com.adventnet.persistence.interceptor.CorePersistenceInterceptor";
   PersistenceInterceptor startup = null;
   private static ThreadLocal<PersistenceBean> ref = new ThreadLocal<>();

   public void initialize(DataObject beanDO) throws Exception {
      logger.log(Level.FINEST, "BeanDO :: {0}", beanDO);
      PersistenceInterceptor current = null;
      Iterator i = beanDO.getRows("BeanInterceptor");
      List<PersistenceInterceptor> interceptors = new ArrayList<>();
      List<String> interceptorNames = new ArrayList<>();

      while (i.hasNext()) {
         Row interceptorRow = (Row)i.next();
         String interceptorName = (String)interceptorRow.get("CLASSNAME");
         interceptorNames.add(interceptorName);
         var interceptor = (PersistenceInterceptor & PersistenceInterceptor)Class.forName(interceptorName).newInstance();
         interceptor.setBeanConfiguration(beanDO);
         interceptors.add(interceptor);
      }

      PersistenceInterceptor interceptor = null;
      if (!interceptorNames.contains("com.adventnet.persistence.ejb.interceptor.CorePersistenceInterceptor")) {
         interceptor = (PersistenceInterceptor)Class.forName("com.adventnet.persistence.interceptor.CorePersistenceInterceptor").newInstance();
         interceptors.add(interceptor);
      }

      this.startup = interceptors.get(0);
      current = this.startup;

      for (int j = 1; j < interceptors.size(); j++) {
         interceptor = interceptors.get(j);
         current.setNextInterceptor(interceptor);
         current = interceptor;
      }
   }

   @Override
   public void add(InsertQueryImpl insertQuery) throws DataAccessException {
      logger.finer("addDataObject request in PersistenceBean delegating through interceptors chain... ");
      if (insertQuery != null) {
         Operation.start();
         Operation.setInsertQuery(insertQuery);

         try {
            PersistenceRequest pr = new CreatePersistenceRequest(insertQuery);
            this.process(pr);
         } finally {
            Operation.clear();
         }
      }
   }

   @Override
   public DataObject add(DataObject dataObject) throws DataAccessException {
      logger.finer("addDataObject request in PersistenceBean delegating through interceptors chain... ");
      if (dataObject != null && !dataObject.isEmpty()) {
         Operation.start();

         try {
            PersistenceRequest pr = new CreatePersistenceRequest(dataObject);
            dataObject = (DataObject)this.process(pr);
         } finally {
            Operation.clear();
         }
      }

      return dataObject;
   }

   @Override
   public DataObject constructDataObject() throws DataAccessException {
      return DataAccess.constructDataObject();
   }

   @Override
   public void delete(Criteria condition) throws DataAccessException {
      long requestId = TerminalPersistenceRequest.nextRequestId();
      TerminalPersistenceRequest tpr = new TerminalPersistenceRequest(901, requestId);
      this.process(tpr);
      Map messageProperties = Operation.getMessageProperties();
      this.delete(condition, messageProperties, true);
      Operation.setMessageProperties(messageProperties);
      tpr = new TerminalPersistenceRequest(902, requestId);
      Operation.start();
      this.process(tpr);
      Operation.clear();
   }

   @Override
   public void delete(Row row) throws DataAccessException {
      Criteria criteria = QueryConstructor.formCriteria(row);
      this.delete(criteria);
   }

   @Override
   public int delete(DeleteQuery query) throws DataAccessException {
      long requestId = TerminalPersistenceRequest.nextRequestId();
      TerminalPersistenceRequest tpr = new TerminalPersistenceRequest(901, requestId);
      this.process(tpr);
      Map messageProperties = Operation.getMessageProperties();
      int noOfRowsDeleted = this.delete(query, messageProperties);
      Operation.setMessageProperties(messageProperties);
      tpr = new TerminalPersistenceRequest(902, requestId);
      Operation.start();
      this.process(tpr);
      Operation.clear();
      return noOfRowsDeleted;
   }

   @Override
   public DataObject get(String tableName, Row instance) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableName, instance);
      return (DataObject)this.process(new RetrievePersistenceRequest(sq));
   }

   @Override
   public DataObject get(String tableName, List instances) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableName, instances);
      return (DataObject)this.process(new RetrievePersistenceRequest(sq));
   }

   @Override
   public DataObject get(String tableName, Criteria condition) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableName, condition);
      return (DataObject)this.process(new RetrievePersistenceRequest(sq));
   }

   @Override
   public DataObject get(List tableNames, Criteria condition) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableNames, condition);
      return (DataObject)this.process(new RetrievePersistenceRequest(sq));
   }

   @Override
   public DataObject get(List tableNames, List instances) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableNames, instances);
      return (DataObject)this.process(new RetrievePersistenceRequest(sq));
   }

   @Override
   public DataObject get(List tableNames, Row instance) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableNames, instance);
      return (DataObject)this.process(new RetrievePersistenceRequest(sq));
   }

   @Override
   public DataObject get(List tableNames, List optionalTableNames, Criteria condition) throws DataAccessException {
      SelectQuery sq = QueryConstructor.get(tableNames, optionalTableNames, condition);
      return (DataObject)this.process(new RetrievePersistenceRequest(sq));
   }

   @Override
   public DataObject get(SelectQuery selectQuery) throws DataAccessException {
      return (DataObject)this.process(new RetrievePersistenceRequest(selectQuery));
   }

   @Override
   public DataObject get(SelectQuery query, Object[] values) throws DataAccessException {
      return (DataObject)this.process(new RetrievePersistenceRequest(query, values));
   }

   @Override
   public DataObject getForPersonalities(List personalities, Criteria condition) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonalities(personalities, condition);
      return (DataObject)this.process(new RetrievePersistenceRequest(query));
   }

   @Override
   public DataObject getForPersonalities(List personalities, List instances) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonalities(personalities, instances);
      return (DataObject)this.process(new RetrievePersistenceRequest(query));
   }

   @Override
   public DataObject getForPersonalities(List personalities, Row instance) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonalities(personalities, instance);
      return (DataObject)this.process(new RetrievePersistenceRequest(query));
   }

   @Override
   public DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, Row instance) throws DataAccessException {
      if (PersonalityConfigurationUtil.areAllPersonalitiesNotIndexed(deepRetrievedPersonalities)) {
         SelectQuery query = QueryConstructor.getForPersonalities(personalities, deepRetrievedPersonalities, QueryConstructor.formCriteria(instance));
         return (DataObject)this.process(new RetrievePersistenceRequest(query));
      } else {
         return DataAccess.getForPersonalities(personalities, deepRetrievedPersonalities, instance);
      }
   }

   @Override
   public DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, List instances) throws DataAccessException {
      if (PersonalityConfigurationUtil.areAllPersonalitiesNotIndexed(deepRetrievedPersonalities)) {
         SelectQuery query = QueryConstructor.getForPersonalities(personalities, deepRetrievedPersonalities, QueryConstructor.formCriteria(instances));
         return (DataObject)this.process(new RetrievePersistenceRequest(query));
      } else {
         return DataAccess.getForPersonalities(personalities, deepRetrievedPersonalities, instances);
      }
   }

   @Override
   public DataObject getForPersonalities(List personalities, List deepRetrievedPersonalities, Criteria condition) throws DataAccessException {
      if (PersonalityConfigurationUtil.areAllPersonalitiesNotIndexed(deepRetrievedPersonalities)) {
         SelectQuery query = QueryConstructor.getForPersonalities(personalities, deepRetrievedPersonalities, condition);
         return (DataObject)this.process(new RetrievePersistenceRequest(query));
      } else {
         return DataAccess.getForPersonalities(personalities, deepRetrievedPersonalities, condition);
      }
   }

   @Override
   public DataObject getForPersonality(String personalityName, Criteria condition) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonality(personalityName, condition);
      return (DataObject)this.process(new RetrievePersistenceRequest(query));
   }

   @Override
   public DataObject getForPersonality(String personalityName, List instances) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonality(personalityName, instances);
      return (DataObject)this.process(new RetrievePersistenceRequest(query));
   }

   @Override
   public DataObject getForPersonality(String personalityName, Row instance) throws DataAccessException {
      SelectQuery query = QueryConstructor.getForPersonality(personalityName, instance);
      return (DataObject)this.process(new RetrievePersistenceRequest(query));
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
   public DataObject update(DataObject dataObject) throws DataAccessException {
      logger.log(Level.FINEST, "Update method invoked with the DataObject:{0}", dataObject);
      WritableDataObject writeDataObject = (WritableDataObject)dataObject;
      Map messageProperties = Operation.getMessageProperties();
      List insertActionsList = writeDataObject.removeActionsFor("insert");
      List deleteActionsList = writeDataObject.removeActionsFor("delete");
      if (insertActionsList != null) {
         WritableDataObject newObject = new WritableDataObject();
         int size = insertActionsList.size();
         Operation.setMessageProperties(messageProperties);
         Operation.start();

         for (int i = 0; i < size; i++) {
            ActionInfo info = (ActionInfo)insertActionsList.get(i);
            Row thisRow = info.getValue();
            logger.log(Level.FINEST, "ActionInfo:{0}", info);
            newObject.addRow(thisRow);
         }

         PersistenceRequest cpr = new CreatePersistenceRequest(newObject);
         this.process(cpr);
         Operation.clear();
      }

      HashMap updateInfos = writeDataObject.getActionsFor("update");
      if (updateInfos != null) {
         Operation.setMessageProperties(messageProperties);
         Operation.start();
         PersistenceRequest mpr = new ModifyPersistenceRequest(dataObject);
         this.process(mpr);
         Operation.clear();
      }

      if (deleteActionsList != null) {
         int size = deleteActionsList.size();
         long requestId = TerminalPersistenceRequest.nextRequestId();
         TerminalPersistenceRequest tpr = new TerminalPersistenceRequest(901, requestId);
         this.process(tpr);

         for (int i = size - 1; i >= 0; i--) {
            ActionInfo info = (ActionInfo)deleteActionsList.get(i);
            if (info.getCause() != 4) {
               Row thisRow = info.getValue();
               logger.log(Level.FINEST, "ActionInfo:{0}", info);
               Criteria criteria = QueryConstructor.formCriteria(thisRow);
               this.delete(criteria, messageProperties, true);
            }
         }

         Operation.setMessageProperties(messageProperties);
         tpr = new TerminalPersistenceRequest(902, requestId);
         Operation.start();
         this.process(tpr);
         Operation.clear();
      }

      ((WritableDataObject)dataObject).clearIndices();
      return dataObject;
   }

   @Override
   public int update(UpdateQuery updateQuery) throws DataAccessException {
      logger.entering(CLASS_NAME, "update", updateQuery);
      PersistenceRequest pr = new ModifyPersistenceRequest(null, updateQuery);
      logger.exiting(CLASS_NAME, "update", updateQuery);
      Operation.start();
      Operation.setUpdateQuery(updateQuery);
      int noOfRowsUpdated = (Integer)this.process(pr);
      Operation.clear();
      return noOfRowsUpdated;
   }

   @Override
   public List getDominantPersonalities(Row instance) throws DataAccessException {
      return DataAccess.getDominantPersonalities(instance);
   }

   @Override
   public DataObject fillGeneratedValues(DataObject dataObject) throws DataAccessException {
      return DataAccess.fillGeneratedValues(dataObject);
   }

   private DataObject delete(Criteria condition, Map messageProperties, boolean firstTime) throws DataAccessException {
      DataObject returnedDataObject = null;

      while (condition != null) {
         try {
            Operation.start();
            if (firstTime) {
               DeleteUtil.setBdfkStack(new Stack());
               Operation.addInputDeleteCriteria(condition);
               firstTime = false;
            }

            PersistenceRequest pr = new DeletePersistenceRequest(condition);
            this.process(pr);
            returnedDataObject = Operation.getDataObject();
         } finally {
            Operation.clear();
         }

         condition = null;

         while (condition == null && !DeleteUtil.isBdfkStackEmpty()) {
            condition = DeleteUtil.getCondition(DeleteUtil.popBdfkStack());
         }
      }

      return returnedDataObject;
   }

   private int delete(DeleteQuery query, Map messageProperties) throws DataAccessException {
      DeleteUtil.setBdfkStack(new Stack());
      int noOfRowsDeleted = 0;

      try {
         Operation.start();
         Operation.addDeleteQuery(query);
         PersistenceRequest pr = new DeletePersistenceRequest(query);
         noOfRowsDeleted = (Integer)this.process(pr);
      } finally {
         Operation.clear();
      }

      Criteria var9 = null;

      while (var9 == null && !DeleteUtil.isBdfkStackEmpty()) {
         var9 = DeleteUtil.getCondition(DeleteUtil.popBdfkStack());
      }

      if (var9 != null) {
         this.delete(var9, messageProperties, false);
      }

      return noOfRowsDeleted;
   }

   @Override
   public void createTable(String moduleName, TableDefinition tableDefinition) throws DataAccessException, SQLException {
      try {
         DataAccess.createTable(moduleName, tableDefinition);
      } catch (DataAccessException var4) {
         throw var4;
      } catch (SQLException var5) {
         throw var5;
      }
   }

   @Override
   public void createTable(String moduleName, TableDefinition tableDefinition, String createTableOption) throws DataAccessException, SQLException {
      DataAccess.createTable(moduleName, tableDefinition, createTableOption);
   }

   @Override
   public void alterTable(AlterTableQuery alterTableQuery) throws DataAccessException, SQLException {
      try {
         DataAccess.alterTable(alterTableQuery);
      } catch (DataAccessException var3) {
         throw var3;
      } catch (SQLException var4) {
         throw var4;
      }
   }

   @Override
   public void dropTable(String tableName) throws DataAccessException, SQLException {
      try {
         DataAccess.dropTable(tableName);
      } catch (DataAccessException var3) {
         throw var3;
      } catch (SQLException var4) {
         throw var4;
      }
   }

   @Override
   public void dropTables(String moduleName) throws DataAccessException, SQLException {
      try {
         DataAccess.dropTables(moduleName);
      } catch (DataAccessException var3) {
         throw var3;
      } catch (SQLException var4) {
         throw var4;
      }
   }

   @Override
   public void createTables(String moduleName) throws DataAccessException, SQLException {
      try {
         DataAccess.createTables(moduleName);
      } catch (DataAccessException var3) {
         throw var3;
      } catch (SQLException var4) {
         throw var4;
      }
   }

   @Override
   public void createTables(List tables) throws DataAccessException, SQLException {
      try {
         DataAccess.createTables(tables);
      } catch (DataAccessException var3) {
         throw var3;
      } catch (SQLException var4) {
         throw var4;
      }
   }

   private Object process(PersistenceRequest pr) throws DataAccessException {
      Object var2;
      try {
         ref.set(this);
         var2 = this.startup.process(pr);
      } finally {
         ref.set(null);
      }

      return var2;
   }

   public static PersistenceBean getRef() {
      return ref.get();
   }

   @Override
   public void addDataType(DataTypeDefinition edtDefinition) throws DataAccessException {
      DataAccess.addDataType(edtDefinition);
   }
}
