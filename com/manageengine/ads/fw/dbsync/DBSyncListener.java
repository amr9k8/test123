package com.manageengine.ads.fw.dbsync;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.persistence.ActionInfo;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.OperationInfo;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.util.CommonUtil;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.RollbackException;
import javax.transaction.Transaction;
import org.json.JSONArray;
import org.json.JSONObject;

public class DBSyncListener implements MessageListener {
   private Logger out = Logger.getLogger("ADSDBSyncLogger");
   private Map<String, JSONObject> publicationCriteriaMap = DBSyncModulesContainer.getPublicationCriteriaMap();
   private Publisher publisher = DBSyncModulesContainer.getPublisher();

   public void checkCanPublish(Object msg) {
      OperationInfo oprInfo = (OperationInfo)msg;

      try {
         DataObject oprInfoDataObject = oprInfo.getDataObject();
         if (!oprInfo.isBulk()) {
            List<ActionInfo> actionInfoList = oprInfoDataObject.getOperations();
            List<String> sortedTables = PersistenceUtil.sortTables(oprInfo.getOrigTableNames() != null ? oprInfo.getOrigTableNames() : oprInfo.getTableNames());
            if (!sortedTables.isEmpty()) {
               for (String tableName : sortedTables) {
                  for (ActionInfo actionInfo : actionInfoList) {
                     Row row = actionInfo.getValue();
                     if (row.getOriginalTableName().equalsIgnoreCase(tableName)) {
                        this.publish(row, actionInfo.getOperation());
                     }
                  }
               }
            } else {
               for (ActionInfo actionInfox : actionInfoList) {
                  this.publish(actionInfox.getValue(), actionInfox.getOperation());
               }
            }
         } else {
            Transaction t = DataAccess.getTransactionManager().suspend();
            int operation = oprInfo.getOperation();
            List allFilterTableNames = DBSyncModulesContainer.getPublicationTables();
            if (operation == 3) {
               for (SelectQuery element : oprInfo.getSelectQueries()) {
                  Column firstColumnName = (Column)element.getSelectColumns().get(0);
                  String tableName = element.getTableNameForTableAlias(firstColumnName.getTableAlias());
                  if (allFilterTableNames.contains(tableName) && this.canPublishDelete(tableName)) {
                     DataObject db = DataAccess.get(element);
                     if (!db.isEmpty()) {
                        Iterator it = db.getRows(tableName);

                        while (it.hasNext()) {
                           Row row = (Row)it.next();
                           Field field = row.getClass().getDeclaredField("operationIndex");
                           field.setAccessible(true);
                           field.set(row, 3);
                           this.publisher.addRow(row);
                           this.out.log(Level.INFO, "Entering in Deleted Row else Section");
                        }
                     }
                  }
               }
            }

            DataAccess.getTransactionManager().resume(t);
         }
      } catch (Exception var16) {
         this.out.log(Level.INFO, " ", (Throwable)var16);
      }
   }

   private void publish(Row row, int operation) {
      try {
         if (operation == 1 && this.canPublishAdd(row.getOriginalTableName())) {
            this.out.log(Level.INFO, "Entering in Added Row Section");
            this.publisher.addRow(row);
         } else if (operation == 3 && this.canPublishDelete(row.getOriginalTableName())) {
            this.out.log(Level.INFO, "Entering in Deleted Row if Section");
            this.publisher.addRow(row);
         } else if (operation == 2) {
            List<Object> columns = row.getColumns();
            boolean rowCreated = false;
            JSONObject JSONrow = null;
            List<String> changedColumnList = new ArrayList<>();

            for (Object columnObject : row.getChangedColumnIndices()) {
               int columnIndex = (Integer)columnObject;
               if (this.canPublishUpdate(row.getOriginalTableName(), (String)columns.get(columnIndex - 1))) {
                  changedColumnList.add((String)columns.get(columnIndex - 1));
               }
            }

            if (!changedColumnList.isEmpty()) {
               this.out.log(Level.INFO, "Entering in Updated Row if Section");
               this.publisher.addRow(row, changedColumnList);
            }
         }
      } catch (Exception var10) {
         this.out.log(Level.INFO, "", (Throwable)var10);
      }
   }

   private boolean canPublishAdd(String tableName) throws Exception {
      boolean result = false;
      JSONObject publicationCriteria = this.publicationCriteriaMap.get(tableName);
      int allowedOperation = publicationCriteria == null ? 0 : publicationCriteria.getInt("ALLOWED_OPERATION");
      return publicationCriteria == null || allowedOperation != 1 && allowedOperation != 5 && allowedOperation != 4 && allowedOperation != -1 ? result : true;
   }

   private boolean canPublishDelete(String tableName) throws Exception {
      boolean result = false;
      JSONObject publicationCriteria = this.publicationCriteriaMap.get(tableName);
      int allowedOperation = publicationCriteria == null ? 0 : publicationCriteria.getInt("ALLOWED_OPERATION");
      return publicationCriteria == null || allowedOperation != 3 && allowedOperation != 5 && allowedOperation != 6 && allowedOperation != -1 ? result : true;
   }

   private boolean canPublishUpdate(String tableName, String columnName) throws Exception {
      boolean result = false;
      JSONObject publicationCriteria = this.publicationCriteriaMap.get(tableName);
      int allowedOperation = publicationCriteria == null ? 0 : publicationCriteria.getInt("ALLOWED_OPERATION");
      JSONArray allowedColumns = publicationCriteria == null ? null : publicationCriteria.getJSONArray("COLUMNS");
      if (publicationCriteria != null
         && (allowedOperation == 2 || allowedOperation == 4 || allowedOperation == 6 || allowedOperation == -1)
         && allowedColumns != null) {
         for (int i = 0; i < allowedColumns.length(); i++) {
            String allowedColumn = allowedColumns.optString(i, null);
            if (allowedColumn.equals(columnName)) {
               return true;
            }
         }
      }

      return result;
   }

   public void onMessage(Object msg) {
      try {
         if (CommonUtil.isProductIntegrated()) {
            Transaction txn = DataAccess.getTransactionManager().getTransaction();
            if (txn != null) {
               this.checkCanPublish(msg);
               JSONObject toBePublishedEvent = this.publisher != null ? this.publisher.getEventToPublish() : null;
               DBSyncManager sync = new DBSyncManager("com.manageengine.ads.fw.dbsync.DBSyncLogHandler", "addEvent", toBePublishedEvent);

               try {
                  txn.registerSynchronization(sync);
               } catch (RollbackException var6) {
                  this.out.log(Level.INFO, " ", (Throwable)var6);
               }
            }
         }
      } catch (Exception var7) {
         throw new RuntimeException(var7);
      }
   }
}
