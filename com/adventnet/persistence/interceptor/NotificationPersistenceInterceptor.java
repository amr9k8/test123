package com.adventnet.persistence.interceptor;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.adapter.mds.DBThreadLocal;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.mfw.message.Messenger.Topics;
import com.adventnet.persistence.ActionInfo;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.DeleteUtil;
import com.adventnet.persistence.OperationInfo;
import com.adventnet.persistence.PersistenceBean;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.internal.Operation;
import com.adventnet.persistence.internal.OperationHandlerConfiguration;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.SystemException;

public class NotificationPersistenceInterceptor implements PersistenceInterceptor {
   private static final String CLASS_NAME = NotificationPersistenceInterceptor.class.getName();
   private static final Logger OUT = Logger.getLogger(CLASS_NAME);
   private ThreadLocal<OperationInfo> opInfo = new ThreadLocal<>();
   PersistenceInterceptor nextPI = null;
   private String dataModelTopicName = "DataModelTopic";
   private String persistenceTopicName = "PersistenceTopic";
   private Map<String, Object> beanProps = new HashMap<>();

   public NotificationPersistenceInterceptor() throws DataAccessException {
   }

   @Override
   public void setBeanConfiguration(DataObject beanDO) throws DataAccessException {
      String beanName = (String)beanDO.getRow("Bean").get("BEAN_NAME");
      this.beanProps.put("beanname", beanName);
      Iterator itr = beanDO.getRows("BeanProperties");
      Row row = null;

      while (itr.hasNext()) {
         row = (Row)itr.next();
         this.beanProps.put((String)row.get("PROPERTY"), row.get("VALUE"));
      }

      OUT.log(Level.FINE, "bean props:: " + this.beanProps);
   }

   @Override
   public String getInterceptorName() {
      return "NotificationPersistenceInterceptor";
   }

   @Override
   public Object process(PersistenceRequest pRequest) throws DataAccessException {
      if (!Messenger.hasListener()) {
         return this.nextPI.process(pRequest);
      } else {
         boolean sendNotification = true;
         if (pRequest.getOperationType() == 604) {
            TerminalPersistenceRequest tpr = (TerminalPersistenceRequest)pRequest;
            if (tpr.getTerminalType() == 902) {
               OperationInfo delInfo = this.opInfo.get();
               if (!this.isEmpty(delInfo)) {
                  this.sendLMNotification("delete", delInfo);
               }
            }

            if (tpr.getTerminalType() == 901) {
               this.opInfo.set(null);
            }

            Operation.clearOperationHandler();
         } else if (pRequest.getOperationType() == 602) {
            OUT.log(Level.FINER, "Processing Delete Request");
            DeletePersistenceRequest request = (DeletePersistenceRequest)pRequest;
            DeleteQuery query = request.getQuery();
            if (query != null) {
               OperationInfo delInfo = (OperationInfo)request.getContextInfo(query);
               if (delInfo == null) {
                  boolean fetchSlaveTables = Boolean.valueOf((String)this.beanProps.getOrDefault("fetchSlaveTables", "true"));
                  delInfo = DeleteUtil.getDeleteInfo(query, fetchSlaveTables);
                  request.setContextInfo(query, delInfo);
               }

               if (!this.isEmpty(delInfo)) {
                  delInfo.setOperation("DELETE");
                  if (this.opInfo.get() != null) {
                     OperationInfo previousInfo = this.opInfo.get();
                     OperationInfo mergedInfo = Operation.merge(previousInfo, delInfo);
                     mergedInfo.setOperation("DELETE");
                     this.opInfo.set(mergedInfo);
                  } else {
                     this.opInfo.set(delInfo);
                  }
               }
            } else {
               Criteria criteria = request.getCriteria();
               OperationInfo delInfox = (OperationInfo)request.getContextInfo(criteria);
               if (delInfox == null) {
                  String tableName = this.getTableName(criteria);
                  boolean fetchSlaveTables = Boolean.valueOf((String)this.beanProps.getOrDefault("fetchSlaveTables", "true"));
                  delInfox = DeleteUtil.getDeleteInfo(tableName, criteria, fetchSlaveTables);
                  request.setContextInfo(criteria, delInfox);
               }

               if (!this.isEmpty(delInfox)) {
                  delInfox.setOperation("DELETE");
                  if (this.opInfo.get() != null) {
                     OperationInfo previousInfo = this.opInfo.get();
                     OperationInfo mergedInfo = Operation.merge(previousInfo, delInfox);
                     mergedInfo.setOperation("DELETE");
                     this.opInfo.set(mergedInfo);
                  } else {
                     this.opInfo.set(delInfox);
                  }
               }
            }
         } else if (pRequest.getOperationType() == 601) {
            OUT.log(Level.FINER, "Processing Modify Request");
            PersistenceBean pr = PersistenceBean.getRef();
            DataObject dob = ((ModifyPersistenceRequest)pRequest).getDataObject();
            OUT.log(Level.FINER, "Modify Request DataObject is {0}", dob);
            if (dob == null) {
               UpdateQuery updateQuery = ((ModifyPersistenceRequest)pRequest).getUpdateQuery();
               OUT.log(Level.FINER, "Modify Request UpdateQuery {0}", updateQuery);
               String table = updateQuery.getTableName();
               Criteria criteriax = updateQuery.getCriteria();
               HashMap updateColumns = (HashMap)updateQuery.getUpdateColumns();
               SelectQuery select = new SelectQueryImpl(Table.getTable(table));
               select.addSelectColumn(Column.getColumn(table, "*"));
               select.setCriteria(criteriax);

               for (Join join : updateQuery.getJoins()) {
                  select.addJoin(join);
               }

               OUT.log(Level.FINER, "Constructed query is {0}", select);
               DataObject dataObject = pr.get(select);
               this.processAndSetDOToOperation(dataObject, table, updateColumns);
               if (dataObject instanceof WritableDataObject) {
                  Map<String, List<ActionInfo>> updateActions = ((WritableDataObject)dataObject).getActionsFor("update");
                  if (updateActions == null || updateActions.isEmpty()) {
                     OUT.log(Level.FINE, "Nothing has been changed in DB hence nothing is notified - for the UpdateQuery :: [{0}]", updateQuery);
                     sendNotification = false;
                  }
               }
            }
         }

         Object retObj = this.nextPI.process(pRequest);
         if (sendNotification) {
            this.sendNotification(pRequest);
         }

         return retObj;
      }
   }

   private void processAndSetDOToOperation(DataObject dataObject, String tableName, HashMap updateColumns) throws DataAccessException {
      OUT.log(Level.FINER, "In processAndSetDOTooperation DO {0} table {1} columns {2}", new Object[]{dataObject, tableName, updateColumns});

      for (Column key : updateColumns.keySet()) {
         Object value = updateColumns.get(key);
         if (value instanceof Column) {
            value = "<ComputedValue>";
         }

         dataObject.set(tableName, key.getColumnName(), value);
      }

      OUT.log(Level.FINER, "Setting dataObject as {0}", dataObject);
      Operation.setDataObject((WritableDataObject)dataObject);
   }

   private boolean isEmpty(OperationInfo delInfo) {
      return delInfo == null || !delInfo.isBulk() && delInfo.getDataObject() == null && delInfo.getInputInsertQuery() == null;
   }

   private void sendNotification(PersistenceRequest pRequest) throws DataAccessException {
      if (pRequest.getOperationType() == 600) {
         if (((CreatePersistenceRequest)pRequest).getInsertQuery() != null) {
            this.sendLMNotification("upsert", Operation.getOperationInfo());
         } else {
            this.sendLMNotification("add", Operation.getOperationInfo());
         }
      } else if (pRequest.getOperationType() == 601) {
         this.sendLMNotification("update", Operation.getOperationInfo());
      }
   }

   protected void sendLMNotification(String cause, Serializable obj) throws DataAccessException {
      OUT.entering(CLASS_NAME, "sendLMNotification", new Object[]{cause, obj});
      OperationInfo opInfo = (OperationInfo)obj;
      opInfo.setOperation(cause.toUpperCase());
      if (this.isEmpty(opInfo)) {
         OUT.log(Level.WARNING, "Empty Notification is being notified. Please check it ...");
      } else {
         OperationInfo filteredOperationInfo = null;
         if (cause.equals("delete") || cause.equals("upsert")) {
            filteredOperationInfo = opInfo;
         } else if (opInfo.getDataObject() != null) {
            Operation.filterDataObject(opInfo.getDataObject());
            filteredOperationInfo = Operation.getOperationInfo();
            filteredOperationInfo.setOperation(cause.toUpperCase());
         } else {
            OUT.log(Level.WARNING, "Need to check this OperationInfo :: {0}", opInfo);
            filteredOperationInfo = opInfo;
         }

         OperationInfo persistenceOpInfoObject = opInfo;
         if (OperationHandlerConfiguration.isTableSpecificCountConfigured()) {
            persistenceOpInfoObject = filteredOperationInfo;
            if (this.isEmpty(filteredOperationInfo)) {
               OUT.log(Level.INFO, "Empty Notification identified. The tables involved may not be included in the configuration or it might be skipped.");
               return;
            }
         }

         this.sendNotification(cause, persistenceOpInfoObject, Topics.PERSISTENCE_TOPIC.get());

         try {
            if (DataAccess.getTransactionManager().getTransaction() != null) {
               this.sendNotification(cause, persistenceOpInfoObject, Topics.COMMIT_TOPIC.get());
            }
         } catch (SystemException var7) {
            OUT.log(Level.SEVERE, "Exception when sending commit notification - ", (Throwable)var7);
         }

         Operation.setDataObject(null);
         this.sendNotification(cause, filteredOperationInfo, Topics.DATAMODEL_TOPIC.get());
         Operation.clear();
      }
   }

   protected void sendNotification(String cause, Serializable obj, String topicName) throws DataAccessException {
      List tableNames = null;
      StringBuffer tablesBuffer = new StringBuffer();
      OperationInfo opInfo = (OperationInfo)obj;
      tableNames = opInfo.getOrigTableNames();
      if (opInfo.getDataObject() != null) {
         WritableDataObject dObj = (WritableDataObject)opInfo.getDataObject();
         dObj.makeImmutable();
      }

      long time = System.currentTimeMillis();
      if (tableNames != null) {
         int tabSize = tableNames.size();

         for (int i = 0; i < tabSize; i++) {
            String tableName = (String)tableNames.get(i);

            try {
               TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
               td.setModifiedTime(time);
            } catch (MetaDataException var14) {
               throw new DataAccessException(var14);
            }

            if (i != 0) {
               tablesBuffer.append(",");
            }

            tablesBuffer.append("<").append(tableName).append(">");
         }
      }

      Map props = Operation.getMessageProperties();
      if (props == null) {
         props = new HashMap();
      }

      props.put("beaninfo", this.beanProps);
      opInfo.setMessageProperties(props);
      Map hashMap = DBThreadLocal.get();
      String datasourceName = hashMap != null ? (String)hashMap.get("dbAdapter") : "default";
      opInfo.setDSName(datasourceName);

      try {
         Messenger.publish(topicName, obj);
      } catch (Exception var13) {
         OUT.log(Level.SEVERE, "Exception occured while publishing message to the topic :: [" + topicName + "]", (Throwable)var13);
         throw new DataAccessException("Exception occured while publishing message to the topic :: [" + topicName + "]", var13);
      }
   }

   private String getTableName(Criteria criteria) {
      while (criteria.getLeftCriteria() != null) {
         criteria = criteria.getLeftCriteria();
      }

      return criteria.getColumn().getTableAlias();
   }

   @Override
   public void setNextInterceptor(PersistenceInterceptor nextPI) {
      this.nextPI = nextPI;
   }

   @Override
   public void cleanup() {
   }
}
