package com.manageengine.ads.fw.common.reports.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.user.UserHandler;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ViewsUtil {
   public static boolean isPredefined(long viewTabId) throws DataAccessException {
      Criteria crit = new Criteria(Column.getColumn("FwReportsViews", "VIEW_ID"), viewTabId, 0);
      DataObject dObj = DBHandler.getPersistenceObject().get("FwReportsViews", crit);
      return !dObj.isEmpty() && (Boolean)dObj.getFirstValue("FwReportsViews", "IS_PREDEFINED");
   }

   public static boolean isViewTabExist(long reportId, String viewTabName) {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsViews"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      Criteria crit = new Criteria(Column.getColumn("FwReportsViews", "REPORT_ID"), reportId, 0);
      crit = crit.and(new Criteria(Column.getColumn("FwReportsViews", "VIEW_NAME"), viewTabName, 0));
      query.setCriteria(crit);
      return DBUtilHandler.getTotalCount(query) > 0L;
   }

   public static JSONArray getViewTabs(long reportId, Long... viewTabId) throws Exception {
      JSONArray viewsList = new JSONArray();
      ADSResourceBundle instance = I18N.getInstance().getBundle(UserHandler.getUserId());
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsViews"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      query.addSortColumn(new SortColumn(Column.getColumn("FwReportsViews", "PRIORITY"), true));
      Criteria crit = new Criteria(Column.getColumn("FwReportsViews", "REPORT_ID"), reportId, 0);
      crit = crit.and(new Criteria(Column.getColumn("FwReportsViews", "IS_ENABLED"), Boolean.TRUE, 0));
      if (viewTabId.length > 0) {
         crit = crit.and(new Criteria(Column.getColumn("FwReportsViews", "VIEW_ID"), viewTabId, 8));
      }

      query.setCriteria(crit);
      DataObject dobj = DBHandler.getPersistenceObject().get(query);
      Iterator<?> it = dobj.getRows("FwReportsViews");

      while (it.hasNext()) {
         Row row = (Row)it.next();
         boolean isPredefined = (Boolean)row.get("IS_PREDEFINED");
         String title = (String)row.get("DISPLAY_NAME");
         if (title == null) {
            title = (String)row.get("VIEW_NAME");
         }

         if (isPredefined) {
            title = instance.getString(title);
         }

         JSONObject viewDetails = new JSONObject();
         viewDetails.put("ID", row.get("VIEW_ID"));
         viewDetails.put("NAME", row.get("VIEW_NAME"));
         viewDetails.put("TITLE", title);
         viewDetails.put("IS_PREDEFINED", isPredefined);
         viewDetails.put("LIMIT", row.get("LIMIT"));
         viewDetails.put("SHOW_PERCENTAGE", row.get("SHOW_PERCENTAGE"));
         viewsList.put(viewDetails);
      }

      return viewsList;
   }

   public static Object getViewTypeDetails(long viewTabId, String columnName) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("FwReportsViews"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      query.setCriteria(new Criteria(Column.getColumn("FwReportsViews", "VIEW_ID"), viewTabId, 0));
      query.addJoin(new Join("FwReportsViews", "FwReportsViewsTypes", new String[]{"VIEW_TYPE_ID"}, new String[]{"VIEW_TYPE_ID"}, 2));
      DataObject doo = DBHandler.getPersistenceObject().get(query);
      return columnName == null ? doo.getFirstRow("FwReportsViewsTypes") : doo.getFirstValue("FwReportsViewsTypes", columnName);
   }

   public static Map<String, Long> getViewTypeIds(List<String> viewTypes) throws DataAccessException {
      Map<String, Long> viewTypeIdMap = new HashMap<>();
      DataObject dobj = DBHandler.getPersistenceObject()
         .get("FwReportsViewsTypes", new Criteria(Column.getColumn("FwReportsViewsTypes", "VIEW_TYPE"), viewTypes.toArray(), 8));
      Iterator<?> iterator = dobj.getRows("FwReportsViewsTypes");

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         String viewType = (String)row.get("VIEW_TYPE");
         Long viewTypeId = (Long)row.get("VIEW_TYPE_ID");
         viewTypeIdMap.put(viewType, viewTypeId);
      }

      return viewTypeIdMap;
   }

   public static long getViewTypeId(String viewType) throws DataAccessException {
      DataObject dobj = DBHandler.getPersistenceObject()
         .get("FwReportsViewsTypes", new Criteria(Column.getColumn("FwReportsViewsTypes", "VIEW_TYPE"), viewType, 0));
      return dobj.isEmpty() ? -1L : (Long)dobj.getFirstValue("FwReportsViewsTypes", "VIEW_TYPE_ID");
   }

   public static String getViewTypeHandler(String viewType) throws DataAccessException {
      DataObject dobj = DBHandler.getPersistenceObject()
         .get("FwReportsViewsTypes", new Criteria(Column.getColumn("FwReportsViewsTypes", "VIEW_TYPE"), viewType, 0));
      return dobj.isEmpty() ? null : (String)dobj.getFirstValue("FwReportsViewsTypes", "HANDLER_CLASS");
   }

   public static void addViewsRow(DataObject dObj, Object viewTabId, JSONObject rowField) throws JSONException, DataAccessException {
      addViewsRows(dObj, viewTabId, new JSONArray().put(rowField));
   }

   public static void addViewsRows(DataObject dObj, Object viewTabId, JSONArray rowFields) throws JSONException, DataAccessException {
      for (int i = 0; i < rowFields.length(); i++) {
         Row viewsRowRow = new Row("FwReportsViewsRows");
         viewsRowRow.set("VIEW_ID", viewTabId);
         viewsRowRow.set("FIELD_ID", rowFields.getJSONObject(i).getLong("id"));
         viewsRowRow.set("PRIORITY", i + 1);
         dObj.addRow(viewsRowRow);
      }
   }

   public static void updateViewsRow(DataObject dObj, Object viewTabId, JSONObject rowField) throws DataAccessException, JSONException {
      updateViewsRows(dObj, viewTabId, new JSONArray().put(rowField));
   }

   public static void updateViewsRows(DataObject dObj, Object viewTabId, JSONArray rowFields) throws DataAccessException, JSONException {
      deleteViewsRows(dObj, viewTabId);
      addViewsRows(dObj, viewTabId, rowFields);
   }

   public static void deleteViewsRows(DataObject dObj, Object viewTabId) throws DataAccessException {
      dObj.deleteRows("FwReportsViewsRows", new Criteria(Column.getColumn("FwReportsViewsRows", "VIEW_ID"), viewTabId, 0));
   }

   public static void addViewsColumn(DataObject dObj, Object viewTabId, JSONObject columnField) throws JSONException, DataAccessException {
      Row columnRow = new Row("FwReportsViewsColumns");
      columnRow.set("VIEW_ID", viewTabId);
      columnRow.set("FIELD_ID", columnField.getLong("id"));
      columnRow.set("PRIORITY", 1);
      dObj.addRow(columnRow);
      JSONArray columnValues = columnField.getJSONArray("COLUMN_VALUES");

      for (int i = 0; i < columnValues.length(); i++) {
         Row columnValuesRow = new Row("FwReportsViewsColumnValues");
         columnValuesRow.set("COLUMN_ID", columnRow.get("COLUMN_ID"));
         columnValuesRow.set("COLUMN_VALUE_NAME", columnValues.get(i));
         columnValuesRow.set("PRIORITY", i + 1);
         dObj.addRow(columnValuesRow);
      }
   }

   public static void updateViewsColumn(DataObject dObj, Object viewTabId, JSONObject field) throws JSONException, DataAccessException {
      deleteViewsColumns(dObj, viewTabId);
      addViewsColumn(dObj, viewTabId, field);
   }

   public static void deleteViewsColumns(DataObject dObj, Object viewTabId) throws DataAccessException {
      dObj.deleteRows("FwReportsViewsColumns", new Criteria(Column.getColumn("FwReportsViewsColumns", "VIEW_ID"), viewTabId, 0));
   }
}
