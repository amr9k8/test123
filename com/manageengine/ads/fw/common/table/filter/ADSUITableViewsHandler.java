package com.manageengine.ads.fw.common.table.filter;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ADSUITableViewsHandler {
   private static final Logger LOGGER = Logger.getLogger(ADSUITableViewsHandler.class.getName());

   public static JSONObject getViewDetails(Long userId, Long viewId, Locale locale, boolean isViewAccessGranted) throws DataAccessException, BaseStatusCode {
      JSONObject viewObject = null;
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSUITableViews"));
      Criteria criteria = new Criteria(Column.getColumn("ADSUITableViews", "VIEW_ID"), viewId, 0);
      if (!isViewAccessGranted) {
         Criteria userOrPredefinedCriteria = new Criteria(Column.getColumn("ADSUITableViews", "CREATED_BY"), userId, 0);
         userOrPredefinedCriteria = userOrPredefinedCriteria.or(Column.getColumn("ADSUITableViews", "IS_PREDEFINED"), true, 0);
         criteria = criteria.and(userOrPredefinedCriteria);
      }

      selectQuery.setCriteria(criteria);
      selectQuery.addSelectColumn(Column.getColumn("ADSUITableViews", "*"));
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      if (dataObject.containsTable("ADSUITableViews")) {
         ADSResourceBundle adsResourceBundle = null;

         try {
            adsResourceBundle = I18N.getInstance().getBundle(locale);
         } catch (Exception var11) {
            LOGGER.log(Level.INFO, "Exception while resource bundle for view : ", (Throwable)var11);
            throw BaseStatusCode.getBaseStatusCode(1003);
         }

         Row viewRow = dataObject.getRow("ADSUITableViews");
         viewObject = new JSONObject();
         viewObject.put("VIEW_ID", viewRow.get("VIEW_ID"));
         boolean isPredefined = (Boolean)viewRow.get("IS_PREDEFINED");
         viewObject.put("IS_PREDEFINED", isPredefined);
         if (isPredefined) {
            viewObject.put("VIEW_NAME", adsResourceBundle.getString((String)viewRow.get("VIEW_NAME")));
         } else {
            viewObject.put("VIEW_NAME", viewRow.get("VIEW_NAME"));
         }

         viewObject.put("VIEW_DESCRIPTION", viewRow.get("VIEW_DESCRIPTION"));
         viewObject.put("FILTER_CRITERIA", viewRow.get("FILTER_CRITERIA"));
         return viewObject;
      } else {
         throw BaseStatusCode.getBaseStatusCode(7426);
      }
   }

   public static JSONObject saveView(Long userId, JSONObject requestJson, boolean isCreateOrUpdateAccessAllowed) throws DataAccessException, BaseStatusCode {
      JSONObject responseJson = new JSONObject();
      boolean isUpdateRequest = false;
      Long viewId = requestJson.optLong("VIEW_ID", -1L);
      if (viewId != -1L) {
         isUpdateRequest = true;
      }

      String viewName = requestJson.getString("VIEW_NAME");
      String tableName = requestJson.getString("TABLE_NAME");
      if (isValidViewName(userId, viewId, viewName, tableName, isUpdateRequest)) {
         Row viewRow = null;
         DataObject dataObject = null;
         if (isUpdateRequest) {
            SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSUITableViews"));
            selectQuery.addSelectColumn(Column.getColumn(null, "*"));
            Criteria criteria = new Criteria(Column.getColumn("ADSUITableViews", "VIEW_ID"), viewId, 0);
            if (!isCreateOrUpdateAccessAllowed) {
               criteria = criteria.and(Column.getColumn("ADSUITableViews", "CREATED_BY"), userId, 0);
               criteria = criteria.and(Column.getColumn("ADSUITableViews", "IS_PREDEFINED"), true, 1);
            }

            selectQuery.setCriteria(criteria);
            dataObject = DBHandler.getPersistenceObject().get(selectQuery);
            if (!dataObject.containsTable("ADSUITableViews")) {
               throw BaseStatusCode.getBaseStatusCode(7426);
            }

            viewRow = dataObject.getFirstRow("ADSUITableViews");
            if ((Boolean)viewRow.get("IS_PREDEFINED")) {
               throw BaseStatusCode.getBaseStatusCode(7427);
            }
         } else {
            SelectQuery selectQueryx = new SelectQueryImpl(Table.getTable("ADSUITableDetails"));
            selectQueryx.addSelectColumn(Column.getColumn("ADSUITableDetails", "TABLEID"));
            selectQueryx.addSelectColumn(Column.getColumn("ADSUITableDetails", "NAME"));
            selectQueryx.setCriteria(new Criteria(Column.getColumn("ADSUITableDetails", "NAME"), tableName, 0));
            dataObject = DBHandler.getPersistenceObject().get(selectQueryx);
            if (!dataObject.containsTable("ADSUITableDetails")) {
               throw BaseStatusCode.getBaseStatusCode(7427);
            }

            Row tableRow = dataObject.getRow("ADSUITableDetails");
            Long tableId = (Long)tableRow.get("TABLEID");
            viewRow = new Row("ADSUITableViews");
            viewRow.set("TABLEID", tableId);
            viewRow.set("CREATED_BY", userId);
         }

         viewRow.set("VIEW_NAME", viewName);
         viewRow.set("VIEW_DESCRIPTION", requestJson.optString("VIEW_DESCRIPTION", null));
         viewRow.set("FILTER_CRITERIA", requestJson.optString("FILTER_CRITERIA"));
         if (isUpdateRequest) {
            dataObject.updateRow(viewRow);
         } else {
            dataObject.addRow(viewRow);
         }

         DBHandler.getPersistenceObject().update(dataObject);
         viewId = (Long)viewRow.get("VIEW_ID");
         responseJson.put("VIEW_ID", viewId);
         return responseJson;
      } else {
         throw BaseStatusCode.getBaseStatusCode(2000);
      }
   }

   private static boolean isValidViewName(Long userId, Long viewId, String viewName, String tableName, boolean isUpdateRequest) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSUITableViews"));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      selectQuery.addJoin(new Join("ADSUITableViews", "ADSUITableDetails", new String[]{"TABLEID"}, new String[]{"TABLEID"}, 1));
      Criteria criteria = new Criteria(Column.getColumn("ADSUITableViews", "VIEW_NAME"), viewName, 0, false);
      criteria = criteria.and(Column.getColumn("ADSUITableDetails", "NAME"), tableName, 0);
      criteria = criteria.and(Column.getColumn("ADSUITableViews", "CREATED_BY"), userId, 0);
      selectQuery.setCriteria(criteria);
      DataObject dataObject = DBHandler.getPersistenceObject().get(selectQuery);
      int size = dataObject.size("ADSUITableViews");
      if (isUpdateRequest && size == 1) {
         Row row = dataObject.getFirstRow("ADSUITableViews");
         Long viewIdFromDB = (Long)row.get("VIEW_ID");
         return viewIdFromDB.equals(viewId);
      } else {
         return size < 1;
      }
   }

   public static boolean deleteView(Long userId, Long viewId, boolean isDeleteAccessAllowed) throws DataAccessException {
      boolean isDeleted = false;
      DeleteQuery deleteQuery = new DeleteQueryImpl("ADSUITableViews");
      Criteria deleteCriteria = new Criteria(Column.getColumn("ADSUITableViews", "VIEW_ID"), viewId, 0);
      if (!isDeleteAccessAllowed) {
         deleteCriteria = deleteCriteria.and(Column.getColumn("ADSUITableViews", "CREATED_BY"), userId, 0);
         deleteCriteria = deleteCriteria.and(Column.getColumn("ADSUITableViews", "IS_PREDEFINED"), true, 1);
      }

      deleteQuery.setCriteria(deleteCriteria);
      DBHandler.getPersistenceObject().delete(deleteQuery);
      return true;
   }
}
