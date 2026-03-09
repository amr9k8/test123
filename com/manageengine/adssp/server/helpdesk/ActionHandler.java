package com.manageengine.adssp.server.helpdesk;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.db.PersistenceFactory;
import com.manageengine.adssp.server.db.util.DBUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ActionHandler {
   private static final Logger LOGGER = Logger.getLogger(ActionHandler.class.getName());
   private static volatile ActionHandler instance = null;
   private DataObject operationsDO;
   public static final String OPERATIONS_TABLE_NAME = "ADSSPOperations";
   public static final String ACTION_ID = "ACTION_ID";
   public static final String ACTION_NAME = "ACTION_NAME";
   public static final String PARENT_ACTION_ID = "PARENT_ACTION_ID";

   private ActionHandler() {
      try {
         this.operationsDO = DBUtil.getDataObject("ADSSPOperations", (Criteria)null, PersistenceFactory.SSPPersistenceBean.Cached);
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception in ActionHandler" + var2.getMessage(), (Throwable)var2);
      }
   }

   public static ActionHandler getInstance() {
      if (instance == null) {
         synchronized (ActionHandler.class) {
            if (instance == null) {
               instance = new ActionHandler();
            }
         }
      }

      return instance;
   }

   public JSONArray getChildAction(Long actionId, String[] columnNames) {
      JSONArray childActions = new JSONArray();

      try {
         Criteria childCriteria = new Criteria(Column.getColumn("ADSSPOperations", "PARENT_ACTION_ID"), actionId, 0);
         Iterator rows = this.operationsDO.getRows("ADSSPOperations", childCriteria);

         while (rows.hasNext()) {
            JSONObject actionObject = new JSONObject();
            Row actionRow = (Row)rows.next();

            for (String columnName : columnNames) {
               Object actionColumnValue = actionRow.get(columnName);
               actionObject.put(columnName, actionColumnValue);
            }

            childActions.put(actionObject);
         }

         LOGGER.log(Level.FINE, "CHILD ACTION" + columnNames + "::" + childActions);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in getChildAction" + var13.getMessage(), (Throwable)var13);
      }

      return childActions;
   }

   public JSONArray getParentAction(Long actionId, String[] columnNames) {
      JSONArray parentActions = new JSONArray();

      try {
         Criteria parentCriteria = new Criteria(Column.getColumn("ADSSPOperations", "ACTION_ID"), actionId, 0);
         parentCriteria = parentCriteria.and(new Criteria(Column.getColumn("ADSSPOperations", "PARENT_ACTION_ID"), null, 1));
         Iterator rows = this.operationsDO.getRows("ADSSPOperations", parentCriteria);

         while (rows.hasNext()) {
            JSONObject actionObject = new JSONObject();
            Row actionRow = (Row)rows.next();

            for (String columnName : columnNames) {
               Object actionColumnFromRow = actionRow.get(columnName);
               actionObject.put(columnName, actionColumnFromRow);
            }

            parentActions.put(actionObject);
         }

         LOGGER.log(Level.FINE, "PARENT ACTION" + columnNames + "::" + parentActions);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in getParentAction" + var13.getMessage(), (Throwable)var13);
      }

      return parentActions;
   }

   public JSONObject getActionNameDetails(Object keyValue, String keyColumn, String[] columnNames) {
      JSONObject actionObject = new JSONObject();

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSSPOperations", keyColumn), keyValue, 0);
         Iterator rows = this.operationsDO.getRows("ADSSPOperations", criteria);

         while (rows.hasNext()) {
            Row actionRow = (Row)rows.next();

            for (String columnName : columnNames) {
               Object actionColumnFromRow = actionRow.get(columnName);
               actionObject.put(columnName, actionColumnFromRow);
            }
         }

         LOGGER.log(
            Level.FINE, "ACTION KEY_COLUMN::" + keyColumn + "KEY_VALUE::" + keyValue + "COLUMN_NAMES::" + columnNames + "::ACTION_OBJECT::" + actionObject
         );
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in getActionNameDetails" + var13.getMessage(), (Throwable)var13);
      }

      return actionObject;
   }
}
