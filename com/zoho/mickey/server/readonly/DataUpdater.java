package com.zoho.mickey.server.readonly;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueValueGeneration;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.ActionInfo;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.zoho.clustering.agent.util.ServletUtil.Param;
import com.zoho.clustering.agent.util.ServletUtil.Write;
import com.zoho.mickey.MEHelper;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.naming.directory.InvalidAttributesException;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONObject;

public class DataUpdater extends HttpServlet {
   private static final Logger LOGGER = Logger.getLogger(DataUpdater.class.getName());
   private static Map<String, String> serverVsSecret = new HashMap<>(0);
   private static Persistence ro_persistence_bean = null;
   protected static Map<String, String> childTablesVsColumns = new HashMap<>(0);
   private final String value = "value";
   private static final String PATTERN = ".+||.+||.+||.+";

   public DataUpdater() throws MetaDataException {
      if (childTablesVsColumns.isEmpty()) {
         for (TableDefinition td : MetaDataUtil.getAllRelatedTableDefinitions("AaaAccSession")) {
            for (ForeignKeyDefinition fk : td.getForeignKeyList()) {
               if (fk.getMasterTableName().equals("AaaAccSession")) {
                  for (ForeignKeyColumnDefinition fkDef : fk.getForeignKeyColumns()) {
                     if (fkDef.getReferencedColumnDefinition().getColumnName().equals("SESSION_ID")) {
                        childTablesVsColumns.put(td.getTableName(), fkDef.getLocalColumnDefinition().getColumnName());
                        break;
                     }
                  }
               }
            }
         }
      }
   }

   protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.processRequest(request, response);
   }

   protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      this.processRequest(request, response);
   }

   protected void processRequest(HttpServletRequest request, HttpServletResponse response) throws IOException {
      try {
         if (MEHelper.isServerReadOnly()) {
            LOGGER.log(Level.SEVERE, "Cannot update data in RO SERVER.");
            Write.text(response, 403, "Cannot update data in RO SERVER.");
            return;
         }

         String secret = request.getHeader("uniqueID");
         String server = request.getHeader("roserver");
         if (!StringUtils.isEmpty(secret) && !StringUtils.isEmpty(server)) {
            String serverSecret = getServerSecret(server);
            if (!Objects.equals(serverSecret, secret)) {
               throw new InvalidAttributesException("request from unknown source is turned down.");
            }

            String operationType = Param.value(request, "operationType");
            String data = Param.value(request, "value");
            this.writeData(operationType, new JSONObject(data));
            Write.text(response, 200, "ok");
            return;
         }

         throw new InvalidAttributesException("request from unknown source is turned down.");
      } catch (InvalidAttributesException var8) {
         LOGGER.log(Level.SEVERE, "unauthorized request is turned down from :: {0}", request.getRemoteAddr());
         Write.text(response, 401, var8.getMessage());
      } catch (Throwable var9) {
         LOGGER.log(Level.WARNING, "Internal error occurred while processing data from read only server", var9);
         Write.text(response, 500, var9.getMessage());
      }
   }

   public void writeData(String operationType, JSONObject data) throws DataAccessException, MetaDataException {
      Object context = null;
      if (data.has("context")) {
         context = data.get("context");
      }

      if (operationType.equals(ROUtil.supportedOperations.UPDATE_QUERY.getOperation())) {
         UpdateQuery updateQuery = QueryUtil.jsonToUpdateQuery(data.getJSONObject("value"));
         this.setContext(updateQuery, context);
         this.generateValues(updateQuery);
         this.getROPersistence().update(updateQuery);
      } else if (operationType.equals(ROUtil.supportedOperations.DELETE_QUERY.getOperation())) {
         DeleteQuery deleteQuery = QueryUtil.jsonToDeleteQuery(data.getJSONObject("value"));
         this.setContext(deleteQuery, context);
         this.generateValues(deleteQuery);
         this.getROPersistence().delete(deleteQuery);
      } else if (operationType.equals(ROUtil.supportedOperations.UPDATE_DO.getOperation())) {
         DataObject dataObject = PersistenceUtil.deserializeJson(data.getJSONObject("value"), true);
         this.setContext(dataObject, context);
         this.generateValues(dataObject);
         this.getROPersistence().update(dataObject);
      } else {
         if (!operationType.equals(ROUtil.supportedOperations.ADD_DO.getOperation())) {
            throw new IllegalArgumentException("Trying to modify unauthorized data");
         }

         DataObject dataObject = PersistenceUtil.deserializeJson(data.getJSONObject("value"), true);
         this.setContext(dataObject, context);
         this.generateValues(dataObject);
         this.getROPersistence().add(dataObject);
      }
   }

   private void setContext(Object data, Object context) {
      if (context != null) {
         ROUtil.getContextHandler().setContext(data, context);
      }
   }

   private void generateValues(UpdateQuery updateQuery) throws DataAccessException {
      Criteria criteria = generateValues(updateQuery.getCriteria());
      updateQuery.setCriteria(criteria);
   }

   private void generateValues(DeleteQuery deleteQuery) throws DataAccessException {
      Criteria criteria = generateValues(deleteQuery.getCriteria());
      deleteQuery.setCriteria(criteria);
   }

   public static Criteria generateValues(Criteria criteria) throws DataAccessException {
      Criteria newCriteria = null;
      Criteria leftCriteria = null;
      Criteria rightCriteria = null;
      leftCriteria = criteria.getLeftCriteria();
      if (leftCriteria != null) {
         rightCriteria = criteria.getRightCriteria();
         newCriteria = generateValues(leftCriteria);
         if (rightCriteria != null) {
            Criteria newRightCriteria = generateValues(rightCriteria);
            if (" AND ".equals(criteria.getOperator())) {
               newCriteria = newCriteria.and(newRightCriteria);
            } else {
               newCriteria = newCriteria.or(newRightCriteria);
            }
         }

         if (criteria.isNegate()) {
            newCriteria = newCriteria.negate();
         }

         if (criteria.isNullTreatedAsValue()) {
            newCriteria.treatNullAsValue(true);
         }

         return newCriteria;
      } else {
         if (criteria.getColumn().getTableAlias().equals("AaaAccSession") && criteria.getColumn().getColumnName().equals("SESSION_ID")
            || childTablesVsColumns.containsKey(criteria.getColumn().getTableAlias())
               && childTablesVsColumns.get(criteria.getColumn().getTableAlias()).equals(criteria.getColumn().getColumnName())) {
            Object value = criteria.getValue();
            if (Objects.nonNull(value) && value instanceof String && ((String)value).matches(".+||.+||.+||.+")) {
               DataObject dobj = DataAccess.get("ROTemplateVsData", new Criteria(Column.getColumn("ROTemplateVsData", "TEMPLATE"), value, 0));
               Row patternRow = dobj.getFirstRow("ROTemplateVsData");
               if (Objects.isNull(patternRow)) {
                  throw new RuntimeException("No pattern exists as :: " + value);
               }

               Object data = patternRow.get("GENVALUE");
               newCriteria = new Criteria(criteria.getColumn(), data, criteria.getComparator(), criteria.isCaseSensitive());
               if (criteria.isNegate()) {
                  newCriteria = newCriteria.negate();
               }

               if (criteria.isNullTreatedAsValue()) {
                  newCriteria.treatNullAsValue(true);
               }

               return newCriteria;
            }
         }

         return criteria;
      }
   }

   private DataObject generateValues(DataObject dataObject) throws DataAccessException, MetaDataException {
      if (dataObject.containsTable("AaaAccSession") && dataObject.getAddedRows("AaaAccSession").hasNext()) {
         WritableDataObject writDataObject = (WritableDataObject)dataObject;

         for (ActionInfo insertActInfo : (ArrayList)writDataObject.getActionsFor("insert").get("AaaAccSession")) {
            Row row = insertActInfo.getValue();
            Object value = row.get("SESSION_ID");
            if (value instanceof String && ((String)value).matches(".+||.+||.+||.+")) {
               TableDefinition td = MetaDataUtil.getTableDefinitionByName("AaaAccSession");
               ColumnDefinition colDef = td.getColumnDefinitionByName("SESSION_ID");
               UniqueValueGeneration uvg = colDef.getUniqueValueGeneration();
               if (uvg != null) {
                  UniqueValueHolder uvh = new UniqueValueHolder();
                  if (uvg.isInstanceSpecificSequenceGeneratorEnabled()) {
                     uvh.setGeneratorName(uvg.getGeneratorNameForTemplateInstance(colDef.getTableName(), colDef.getColumnName()));
                     uvh.setTableName(colDef.getTableName());
                  } else {
                     uvh.setGeneratorName(uvg.getGeneratorName());
                     uvh.setTableName(td.getTableName());
                  }

                  row.set("SESSION_ID", uvh);
                  Row patternRow = new Row("ROTemplateVsData");
                  patternRow.set("TEMPLATE", value);
                  patternRow.set("GENVALUE", uvh);
                  dataObject.addRow(patternRow);
               }
            }
         }
      }

      if (dataObject.containsTable("AaaAccSession") && dataObject.getUpdatedRows("AaaAccSession").hasNext()) {
         WritableDataObject writDataObject = (WritableDataObject)dataObject;
         this.updateDOWithGenValues((ArrayList)writDataObject.getActionsFor("update").get("AaaAccSession"), "SESSION_ID");
      }

      for (String tableName : childTablesVsColumns.keySet()) {
         if (dataObject.containsTable(tableName)) {
            WritableDataObject writDataObject = (WritableDataObject)dataObject;
            if (dataObject.getUpdatedRows(tableName).hasNext()) {
               this.updateDOWithGenValues((ArrayList)writDataObject.getActionsFor("update").get(tableName), childTablesVsColumns.get(tableName));
            }

            if (dataObject.getAddedRows(tableName).hasNext()) {
               this.updateDOWithGenValues((ArrayList)writDataObject.getActionsFor("insert").get(tableName), childTablesVsColumns.get(tableName));
            }
         }
      }

      return dataObject;
   }

   private void updateDOWithGenValues(List<ActionInfo> actionList, String columnName) throws DataAccessException {
      for (ActionInfo insertActInfo : actionList) {
         Row row = insertActInfo.getValue();
         Object value = row.get(columnName);
         if (Objects.nonNull(value) && value instanceof String && ((String)value).matches(".+||.+||.+||.+")) {
            DataObject dobj = DataAccess.get("ROTemplateVsData", new Criteria(Column.getColumn("ROTemplateVsData", "TEMPLATE"), value, 0));
            Row patternRow = dobj.getFirstRow("ROTemplateVsData");
            if (Objects.isNull(patternRow)) {
               throw new RuntimeException("No pattern exists as :: " + value);
            }

            Object data = patternRow.get("GENVALUE");
            row.set(columnName, data);
         }
      }
   }

   private static String getServerSecret(String server) {
      if (!serverVsSecret.containsKey(server)) {
         try {
            Criteria c = new Criteria(Column.getColumn("ROInfo", "SERVER"), server, 0);
            DataObject ro_info = DataAccess.get("ROInfo", c);
            String secret = ro_info.size("ROInfo") == 1 ? ro_info.getFirstRow("ROInfo").getString("SECRET") : null;
            serverVsSecret.put(server, secret);
         } catch (DataAccessException var4) {
            LOGGER.log(Level.WARNING, "Exception occurred while getting uniqueID value :: ", (Throwable)var4);
         }
      }

      return serverVsSecret.get(server);
   }

   private Persistence getROPersistence() {
      if (ro_persistence_bean == null) {
         try {
            if (ro_persistence_bean == null) {
               ro_persistence_bean = (Persistence)BeanUtil.lookup("RODataPersistence");
            }
         } catch (Exception var2) {
            throw new IllegalArgumentException("exception while getting PurePersistenceLite instance ", var2);
         }
      }

      return ro_persistence_bean;
   }
}
