package com.adventnet.persistence.internal;

import com.adventnet.db.persistence.metadata.parser.ParserUtil;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.persistence.ActionInfo;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.DefaultOperationHandler;
import com.adventnet.persistence.OperationHandler;
import com.adventnet.persistence.OperationInfo;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class Operation {
   private static final String CLASS_NAME = Operation.class.getName();
   private static final Logger LOGGER = Logger.getLogger(CLASS_NAME);
   private static ThreadLocal<OperationHandler> operationHandler = new ThreadLocal<>();
   private static ThreadLocal handler = new ThreadLocal();
   private static ThreadLocal delQuery = new ThreadLocal();
   private static ThreadLocal updateQuery = new ThreadLocal();
   private static ThreadLocal insertQuery = new ThreadLocal();
   private static ThreadLocal tableVsPKs = new ThreadLocal();
   private static ThreadLocal sqsLocal = new ThreadLocal();
   private static ThreadLocal criteriasLocal = new ThreadLocal();
   private static ThreadLocal inputCriteriasLocal = new ThreadLocal();
   private static Properties opHandlerProps;
   private static String operationHandlerName;
   private static ThreadLocal messagePropertyHolder = new ThreadLocal();
   private static ThreadLocal<Map> contextInfo = new ThreadLocal<>();

   private Operation() {
   }

   public static void setContextInfo(Object key, Object value) {
      if (contextInfo.get() == null) {
         contextInfo.set(new HashMap());
      }

      contextInfo.get().put(key, value);
   }

   public static Object getContextInfo(Object key) {
      return contextInfo.get() == null ? null : contextInfo.get().get(key);
   }

   public static Map getAllContextInfo() {
      return contextInfo.get();
   }

   public static void setOperationHandler(String opHandler) {
      operationHandlerName = PersistenceInitializer.getConfigurationValue(opHandler);
      if (operationHandlerName == null) {
         LOGGER.log(Level.WARNING, "Operation handler class name not specified. Defaulting to com.adventnet.persistence.DefaultOperationHandler");
         operationHandlerName = "com.adventnet.persistence.DefaultOperationHandler";
      }

      opHandlerProps = PersistenceInitializer.getConfigurationProps(opHandler);
   }

   public static void clear() {
      handler.set(null);
      delQuery.set(null);
      updateQuery.set(null);
      insertQuery.set(null);
      tableVsPKs.set(null);
      sqsLocal.set(null);
      criteriasLocal.set(null);
      inputCriteriasLocal.set(null);
      messagePropertyHolder.set(null);
      contextInfo.set(null);
   }

   public static void start() {
      handler.set(getOperationHandler());
      tableVsPKs.set(null);
      sqsLocal.set(new ArrayList());
      criteriasLocal.set(new ArrayList());
      inputCriteriasLocal.set(new ArrayList());
      contextInfo.set(new HashMap());
   }

   public static void addRow(int operation, Row row) throws DataAccessException {
      OperationHandler opHandler = (OperationHandler)handler.get();
      if (opHandler != null) {
         opHandler.addRow(operation, row);
      }
   }

   public static void addRow(int operation, Row updRow, int foreignKeyConstraint) throws DataAccessException {
      OperationHandler opHandler = (OperationHandler)handler.get();
      if (opHandler != null) {
         opHandler.addRow(operation, updRow, foreignKeyConstraint);
      }
   }

   public static void resume() {
      OperationHandler opHandler = (OperationHandler)handler.get();
      if (opHandler != null) {
         opHandler.resume();
      }
   }

   public static void suspend() {
      OperationHandler opHandler = (OperationHandler)handler.get();
      if (opHandler != null) {
         opHandler.suspend();
      }
   }

   public static void setDataObject(WritableDataObject dObj) {
      OperationHandler opHandler = (OperationHandler)handler.get();
      if (opHandler != null) {
         opHandler.setDataObject(dObj);
      }
   }

   public static DataObject getDataObject() throws DataAccessException {
      OperationHandler opHandler = (OperationHandler)handler.get();
      return opHandler == null ? null : opHandler.getDataObject();
   }

   public static Set getPKs(String tableName) {
      Map tableVsPKsMap = (Map)tableVsPKs.get();
      return tableVsPKsMap == null ? null : (Set)tableVsPKsMap.get(tableName);
   }

   public static void addPK(String tableName, List pkValues) {
      Map tableVsPKsMap = (Map)tableVsPKs.get();
      if (tableVsPKsMap == null) {
         tableVsPKsMap = new HashMap();
         tableVsPKs.set(tableVsPKsMap);
      }

      Set pkSet = (Set)tableVsPKsMap.get(tableName);
      if (pkSet == null) {
         pkSet = new HashSet();
         tableVsPKsMap.put(tableName, pkSet);
      }

      pkSet.add(pkValues);
   }

   public static void addMessageProperty(String key, Object value) throws DataAccessException {
      Map messageProperties = (Map)messagePropertyHolder.get();
      if (messageProperties == null) {
         messageProperties = new HashMap();
         messagePropertyHolder.set(messageProperties);
      }

      messageProperties.put(key, value);
   }

   public static Map getMessageProperties() {
      return (Map)messagePropertyHolder.get();
   }

   public static void setMessageProperties(Map value) {
      Map messageProperties = (Map)messagePropertyHolder.get();
      if (messageProperties == null) {
         messageProperties = value;
      } else {
         messageProperties.putAll(value);
      }

      messagePropertyHolder.set(messageProperties);
   }

   private static Properties getProperties(Element elem) {
      Properties props = new Properties();
      NodeList nodes = elem.getChildNodes();
      int length = nodes.getLength();

      for (int i = 0; i < length; i++) {
         Node node = nodes.item(i);
         switch (node.getNodeType()) {
            case 1:
               Element nodeElement = (Element)node;
               String tagName = nodeElement.getTagName();
               String value = ParserUtil.getTextNodeVal(nodeElement);
               props.setProperty(tagName, value);
               break;
            case 4:
            case 7:
         }
      }

      LOGGER.exiting(CLASS_NAME, "getProperties", props);
      return props;
   }

   public static OperationInfo getOperationInfo() throws DataAccessException {
      OperationInfo delInfo = new OperationInfo();
      delInfo.setSelectQueries((List)sqsLocal.get());
      delInfo.setInputDeleteCriterias((List)inputCriteriasLocal.get());
      delInfo.setInputDeleteQuery((DeleteQuery)delQuery.get());
      delInfo.setInputUpdateQuery((UpdateQuery)updateQuery.get());
      delInfo.setInputInsertQuery((InsertQueryImpl)insertQuery.get());
      OperationHandler opHandler = (OperationHandler)handler.get();
      if (opHandler != null) {
         delInfo.setBulk(opHandler.isBulk());
         DataObject dataObject = opHandler.getDataObject();
         delInfo.setDataObject(dataObject);
         List tableNames = opHandler.getTableNames();
         List origTableNames = opHandler.getOrigTableNames();
         if (tableNames != null && tableNames.size() > 0) {
            delInfo.setTableNames(tableNames);
            delInfo.setOrigTableNames(origTableNames);
         } else if (dataObject == null) {
            delInfo.setTableNames(new ArrayList());
         } else {
            tableNames = dataObject.getTableNames();
            List var10 = new ArrayList();
            int tSize = tableNames.size();

            for (int i = 0; i < tSize; i++) {
               String tableName = (String)tableNames.get(i);
               String origTableName = ((WritableDataObject)dataObject).getOrigTableName(tableName);
               var10.add(origTableName);
            }

            delInfo.setTableNames(tableNames);
            delInfo.setOrigTableNames(var10);
         }

         List bulkTableNames = opHandler.getBulkTableNames();
         delInfo.setBulkTableNames(bulkTableNames);
      }

      return delInfo;
   }

   public static void filterDataObject(DataObject dObj) throws DataAccessException {
      OperationHandler opHandler = (OperationHandler)handler.get();
      if (opHandler != null) {
         opHandler.filterDataObject(dObj);
      }
   }

   public static void addDeleteCriteria(Criteria criteria) {
      List criteriaList = (List)criteriasLocal.get();
      if (criteriaList != null) {
         criteriaList.add(criteria);
      }
   }

   public static List getDeleteCriteriaList() {
      return (List)criteriasLocal.get();
   }

   public static void clearCriteriaList() {
      List criteriaList = (List)criteriasLocal.get();
      if (criteriaList != null) {
         criteriaList.clear();
      }
   }

   public static void addSelectQuery(SelectQuery sq) {
      List sqList = (List)sqsLocal.get();
      if (sqList != null) {
         sqList.add(sq);
      }
   }

   public static void addInputDeleteCriteria(Criteria criteria) {
      List inputCriteriaList = (List)inputCriteriasLocal.get();
      if (inputCriteriaList != null) {
         inputCriteriaList.add(criteria);
      }
   }

   public static List getInputDeleteCriterias() {
      return (List)inputCriteriasLocal.get();
   }

   public static void addDeleteQuery(DeleteQuery query) {
      delQuery.set(query);
   }

   public static DeleteQuery getDeleteQuery() {
      return (DeleteQuery)delQuery.get();
   }

   public static void setUpdateQuery(UpdateQuery query) {
      updateQuery.set(query);
   }

   public static UpdateQuery getUpdateQuery() {
      return (UpdateQuery)updateQuery.get();
   }

   public static void setInsertQuery(InsertQueryImpl query) {
      insertQuery.set(query);
   }

   public static InsertQueryImpl getInsertQuery() {
      return (InsertQueryImpl)insertQuery.get();
   }

   public static void clearPKs() {
      tableVsPKs.set(null);
   }

   public static void clearOperationHandler() {
      operationHandler.set(null);
   }

   public static OperationInfo merge(OperationInfo previousInfo, OperationInfo opInfo) throws DataAccessException {
      List bulkTableNames = previousInfo.getBulkTableNames();
      List tableNames = previousInfo.getTableNames();
      List originalTableNames = previousInfo.getOrigTableNames();
      List selectQueries = previousInfo.getSelectQueries();
      List inputDeleteCriterias = previousInfo.getInputDeleteCriterias();
      DeleteQuery delQuery = previousInfo.getInputDeleteQuery();
      HashSet btnSet = new HashSet(bulkTableNames);
      HashSet tnSet = new HashSet(tableNames);
      HashSet otnSet = new HashSet(originalTableNames);
      HashSet sqSet = new HashSet(selectQueries);
      HashSet idcSet = new HashSet(inputDeleteCriterias);
      btnSet.addAll(opInfo.getBulkTableNames());
      tnSet.addAll(opInfo.getTableNames());
      otnSet.addAll(opInfo.getOrigTableNames());
      sqSet.addAll(opInfo.getSelectQueries());
      idcSet.addAll(opInfo.getInputDeleteCriterias());
      List var23 = new ArrayList(btnSet);
      List var24 = new ArrayList(tnSet);
      List var25 = new ArrayList(otnSet);
      List var26 = new ArrayList(sqSet);
      List var27 = new ArrayList(idcSet);
      if (previousInfo.getDataObject() == null && opInfo.getDataObject() == null) {
         OperationInfo returnedOpInfo = new OperationInfo();
         returnedOpInfo.setBulk(true);
         returnedOpInfo.setBulkTableNames(var23);
         returnedOpInfo.setTableNames(var24);
         returnedOpInfo.setOrigTableNames(var25);
         returnedOpInfo.setDataObject(null);
         returnedOpInfo.setSelectQueries(var26);
         returnedOpInfo.setInputDeleteCriterias(var27);
         returnedOpInfo.setInputDeleteQuery(delQuery);
         return returnedOpInfo;
      } else {
         int defaultFKConstraint = -1;
         OperationHandler opHandler = operationHandler.get() != null ? operationHandler.get() : getOperationHandler();
         opHandler.setTableNames(var24);
         opHandler.setBulkTableNames(var23);
         DataObject dObj = previousInfo.getDataObject();
         int cause = previousInfo.getOperation();
         if (dObj != null && operationHandler.get() == null) {
            List operations = dObj.getOperations();
            int size = operations.size();

            for (int i = 0; i < size; i++) {
               ActionInfo info = (ActionInfo)operations.get(i);
               Row row = info.getValue();
               int operation = info.getOperation();
               if (operation == 3 || operation == 4) {
                  opHandler.addRow(operation, row, 1);
               } else if (cause == 3) {
                  opHandler.addRow(3, row, defaultFKConstraint);
               } else {
                  opHandler.addRow(operation, row);
               }
            }
         }

         dObj = opInfo.getDataObject();
         cause = opInfo.getOperation();
         if (dObj != null) {
            List operations = dObj.getOperations();
            int size = operations.size();

            for (int ix = 0; ix < size; ix++) {
               ActionInfo info = (ActionInfo)operations.get(ix);
               Row row = info.getValue();
               int operation = info.getOperation();
               if (operation == 3 || operation == 4) {
                  opHandler.addRow(operation, row, 1);
               } else if (cause == 3) {
                  opHandler.addRow(3, row, defaultFKConstraint);
               } else {
                  opHandler.addRow(operation, row);
               }
            }
         }

         OperationInfo returnedOpInfo = new OperationInfo();
         returnedOpInfo.setBulk(opHandler.isBulk());
         returnedOpInfo.setBulkTableNames(opHandler.getBulkTableNames());
         returnedOpInfo.setTableNames(opHandler.getTableNames());
         returnedOpInfo.setOrigTableNames(opHandler.getOrigTableNames());
         returnedOpInfo.setDataObject(opHandler.getDataObject());
         returnedOpInfo.setSelectQueries(var26);
         returnedOpInfo.setInputDeleteCriterias(var27);
         returnedOpInfo.setInputDeleteQuery(delQuery);
         operationHandler.set(opHandler);
         return returnedOpInfo;
      }
   }

   private static OperationHandler getOperationHandler() {
      if (operationHandlerName == null) {
         LOGGER.log(Level.SEVERE, "Operation handler class name not specified.");
         operationHandlerName = "com.adventnet.persistence.DefaultOperationHandler";
      }

      OperationHandler opHandler = null;

      try {
         Class clz = Class.forName(operationHandlerName);
         Class[] params = new Class[]{Properties.class};
         Constructor cons = clz.getConstructor(params);
         opHandler = (OperationHandler)cons.newInstance(opHandlerProps);
      } catch (ClassNotFoundException var4) {
         LOGGER.log(
            Level.WARNING, "Specified operation handler class not found. Defaulting to com.adventnet.persistence.DefaultOperationHandler", (Throwable)var4
         );
         opHandler = new DefaultOperationHandler();
      } catch (NoSuchMethodException var5) {
         LOGGER.log(
            Level.WARNING,
            "Specified operation handler class doesn't have constructor accepting Element. Defaulting to com.adventnet.persistence.DefaultOperationHandler",
            (Throwable)var5
         );
         opHandler = new DefaultOperationHandler();
      } catch (InstantiationException var6) {
         LOGGER.log(Level.WARNING, "Can not instantiate operation handler. Defaulting to com.adventnet.persistence.DefaultOperationHandler", (Throwable)var6);
         opHandler = new DefaultOperationHandler();
      } catch (IllegalAccessException var7) {
         LOGGER.log(Level.WARNING, "Can not instantiate operation handler. Defaulting to com.adventnet.persistence.DefaultOperationHandler", (Throwable)var7);
         opHandler = new DefaultOperationHandler();
      } catch (InvocationTargetException var8) {
         LOGGER.log(Level.WARNING, "Can not instantiate operation handler. Defaulting to com.adventnet.persistence.DefaultOperationHandler", (Throwable)var8);
         opHandler = new DefaultOperationHandler();
      }

      return opHandler;
   }
}
