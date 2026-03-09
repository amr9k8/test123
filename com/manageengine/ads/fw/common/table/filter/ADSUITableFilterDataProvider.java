package com.manageengine.ads.fw.common.table.filter;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.constants.ADSUITableConstants;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ADSUITableFilterDataProvider {
   public static final Object HEADER = null;
   private static final Logger LOGGER = Logger.getLogger(ADSUITableFilterDataProvider.class.getName());

   public static JSONArray getFilters(Long userId, String tableName, JSONObject requestObject) throws JSONException {
      JSONArray resultArray = new JSONArray();
      String filterTable = "ADSUITableFilters";
      requestObject.put("userId", userId);
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable(filterTable));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      selectQuery.addJoin(new Join(filterTable, "ADSUITableDetails", new String[]{"TABLE_ID"}, new String[]{"TABLEID"}, 2));
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSUITableDetails", "NAME"), tableName, 0));
      selectQuery.addSortColumn(new SortColumn(Column.getColumn(filterTable, "ORDER"), true));

      try {
         Persistence persistence = CommonUtil.getPersistence();
         Locale locale = (Locale)requestObject.opt("conversionLocale");
         ADSResourceBundle rb = locale == null ? I18N.getInstance().getBundle() : I18N.getInstance().getBundle(locale);
         requestObject.put("RESOURCE_BUNDLE", rb);
         Criteria headerCriteria = new Criteria(Column.getColumn(filterTable, "PARENT_ID"), HEADER, 0);
         headerCriteria = headerCriteria.or(new Criteria(Column.getColumn(filterTable, "PARENT_ID"), -1, 0));
         DataObject overAllDataObject = persistence.get(selectQuery);
         LOGGER.log(Level.FINE, "Result DO : {0}", overAllDataObject);
         Iterator headerIterator = overAllDataObject.getRows(filterTable, headerCriteria);
         Map<Long, JSONObject> headerMap = new LinkedHashMap<>();

         while (headerIterator.hasNext()) {
            Row row = (Row)headerIterator.next();
            Long filterId = Long.parseLong(row.get("TABLE_FILTER_ID").toString());
            JSONObject tempObject = new JSONObject();
            tempObject.put("key", row.get("FILTER_NAME").toString());
            tempObject.put("title", row.get("DISPLAY_NAME").toString());
            tempObject.put("search", row.get("IS_SEARCH_AVAILABLE"));
            tempObject.put("display", row.get("DISPLAY"));
            tempObject.put("class", row.get("FILTER_CLASS") != null ? row.get("FILTER_CLASS").toString() : "");
            tempObject.put("method", row.get("FILTER_METHOD") != null ? row.get("FILTER_METHOD").toString() : "");
            headerMap.put(filterId, tempObject);
         }

         LOGGER.log(Level.FINE, "Header map is : {0}", headerMap);

         for (Long filterId : headerMap.keySet()) {
            JSONObject resultObject = new JSONObject();
            JSONArray tempArray = new JSONArray();
            Criteria filterCriteria = new Criteria(Column.getColumn(filterTable, "PARENT_ID"), filterId, 0);
            Iterator filterIterator = overAllDataObject.getRows(filterTable, filterCriteria);

            while (filterIterator.hasNext()) {
               JSONObject tempObject = new JSONObject();
               Row row = (Row)filterIterator.next();
               tempObject.put("selected", false);
               tempObject.put("display", row.get("DISPLAY"));
               tempObject.put("key", row.get("FILTER_NAME").toString());
               tempObject.put("title", row.get("DISPLAY_NAME").toString());
               tempObject.put("name", rb.getString(row.get("DISPLAY_NAME").toString()));
               tempArray.put(tempObject);
            }

            if (headerMap.get(filterId).get("class").toString().length() > 0) {
               JSONArray filterOptionsArray = getFilterOptions(
                  headerMap.get(filterId).get("class").toString(), headerMap.get(filterId).get("method").toString(), requestObject
               );
               if (filterOptionsArray != null && filterOptionsArray.length() > 0) {
                  mergeJSONArray(tempArray, filterOptionsArray);
               }
            }

            if (tempArray.length() != 0) {
               resultObject.put("selected", false);
               resultObject.put("search", headerMap.get(filterId).getBoolean("search"));
               if (headerMap.get(filterId).getBoolean("search")) {
                  resultObject.put("showSearch", false);
               }

               resultObject.put("display", headerMap.get(filterId).getBoolean("display"));
               resultObject.put("key", headerMap.get(filterId).optString("key", null));
               resultObject.put("title", headerMap.get(filterId).optString("title", null));
               resultObject.put("name", rb.getString(headerMap.get(filterId).optString("title", null)));
               resultObject.put("value", tempArray);
               resultArray.put(resultObject);
            }
         }
      } catch (Exception var21) {
         LOGGER.log(Level.SEVERE, "Exception while getting filter data : ", (Throwable)var21);
      }

      return resultArray;
   }

   private static JSONArray getFilterOptions(String filterClass, String filterMethod, JSONObject requestObject) {
      LOGGER.log(Level.FINE, "fetching data from external class: {0}", filterClass);
      JSONArray resultArray = new JSONArray();

      try {
         Class dynamicClass = new WhitelistedReflectionHandler().forName(filterClass, ADSUITableConstants.ADSUITableSecurityConstants.ALLOWED_PARENT_CLASS);
         Method dynamicMethod = Class.forName(ADSUITableFilterDataProviderOptions.class.getName())
            .getDeclaredMethod("getFilterData", Class.class, String.class, JSONObject.class);
         resultArray = (JSONArray)dynamicMethod.invoke(dynamicClass.newInstance(), dynamicClass, filterMethod, requestObject);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting Filter Options", (Throwable)var6);
      }

      return resultArray;
   }

   private static void mergeJSONArray(JSONArray firstArray, JSONArray secondArray) throws JSONException {
      for (int i = 0; i < secondArray.length(); i++) {
         firstArray.put(secondArray.getJSONObject(i));
      }
   }

   public static JSONObject getAllViews(Long userId, String tableName, JSONObject requestJson) throws BaseStatusCode {
      JSONObject viewsObject = new JSONObject();

      try {
         Locale locale = (Locale)requestJson.opt("conversionLocale");

         ADSResourceBundle adsResourceBundle;
         try {
            adsResourceBundle = locale == null ? I18N.getInstance().getBundle() : I18N.getInstance().getBundle(locale);
         } catch (Exception var18) {
            LOGGER.log(Level.SEVERE, "Exception while getting resource bundle : ", (Throwable)var18);
            throw BaseStatusCode.getBaseStatusCode(1003);
         }

         JSONArray predefinedViews = new JSONArray();
         JSONArray customViews = new JSONArray();
         Criteria userOrPredefinedCriteria = new Criteria(Column.getColumn("ADSUITableViews", "CREATED_BY"), userId, 0);
         userOrPredefinedCriteria = userOrPredefinedCriteria.or(Column.getColumn("ADSUITableViews", "IS_PREDEFINED"), true, 0);
         Criteria criteria = userOrPredefinedCriteria.and(new Criteria(Column.getColumn("ADSUITableDetails", "NAME"), tableName, 0));
         DataObject viewsDO = getViewsDO(criteria);
         if (viewsDO != null && viewsDO.containsTable("ADSUITableViews")) {
            Iterator<Row> adsUIViewRows = viewsDO.getRows("ADSUITableViews");

            while (adsUIViewRows.hasNext()) {
               Row tableViewRow = adsUIViewRows.next();
               Long viewId = (Long)tableViewRow.get("VIEW_ID");
               JSONObject viewObject = new JSONObject();
               viewObject.put("VIEW_ID", viewId);
               String viewDescription = (String)tableViewRow.get("VIEW_DESCRIPTION");
               String viewName = (String)tableViewRow.get("VIEW_NAME");
               Boolean isPredefined = (Boolean)tableViewRow.get("IS_PREDEFINED");
               if (isPredefined) {
                  viewObject.put("VIEW_NAME", adsResourceBundle.getString(viewName));
                  if (viewDescription != null) {
                     viewDescription = adsResourceBundle.getString(viewDescription);
                  }

                  viewObject.put("VIEW_DESCRIPTION", viewDescription);
                  predefinedViews.put(viewObject);
               } else {
                  viewObject.put("VIEW_NAME", tableViewRow.get("VIEW_NAME"));
                  viewObject.put("VIEW_DESCRIPTION", tableViewRow.get("VIEW_DESCRIPTION"));
                  customViews.put(viewObject);
               }
            }

            viewsObject.put("PREDEFINED_VIEWS", predefinedViews);
            viewsObject.put("CUSTOM_VIEWS", customViews);
            return viewsObject;
         } else {
            throw BaseStatusCode.getBaseStatusCode(7430);
         }
      } catch (DataAccessException var19) {
         LOGGER.log(Level.SEVERE, "Exception while getting view details : ", (Throwable)var19);
         throw BaseStatusCode.getBaseStatusCode(7429);
      }
   }

   private static DataObject getViewsDO(Criteria criteria) throws DataAccessException {
      String[] tableIdArray = new String[]{"TABLEID"};
      String[] var10000 = new String[]{"VIEW_ID"};
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSUITableViews"));
      selectQuery.addJoin(new Join("ADSUITableViews", "ADSUITableDetails", tableIdArray, tableIdArray, 1));
      selectQuery.setCriteria(criteria);
      ArrayList<SortColumn> sortColumns = new ArrayList<>();
      sortColumns.add(new SortColumn(Column.getColumn("ADSUITableViews", "PRIORITY"), true));
      sortColumns.add(new SortColumn(Column.getColumn("ADSUITableViews", "VIEW_ID"), true));
      selectQuery.addSortColumns(sortColumns);
      selectQuery.addSelectColumn(Column.getColumn("ADSUITableViews", "VIEW_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSUITableViews", "VIEW_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSUITableViews", "VIEW_DESCRIPTION"));
      selectQuery.addSelectColumn(Column.getColumn("ADSUITableViews", "IS_PREDEFINED"));
      selectQuery.addSelectColumn(Column.getColumn("ADSUITableViews", "TABLEID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSUITableDetails", "TABLEID"));
      selectQuery.addSelectColumn(Column.getColumn("ADSUITableDetails", "NAME"));
      return DBHandler.getPersistenceObject().get(selectQuery);
   }

   public static JSONArray getFilterModelData(String tableName, JSONObject additionalParam) throws DataAccessException, BaseStatusCode {
      ADSResourceBundle resourceBundle;
      try {
         resourceBundle = I18N.getInstance().getBundle(UserHandler.getUserId());
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting Resource bundle", (Throwable)var16);
         throw BaseStatusCode.getBaseStatusCode(1003);
      }

      JSONArray filterDataArray = new JSONArray();
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSUITableFilters"));
      selectQuery.addJoin(new Join("ADSUITableFilters", "ADSUITableDetails", new String[]{"TABLE_ID"}, new String[]{"TABLEID"}, 2));
      Criteria criteria = new Criteria(Column.getColumn("ADSUITableDetails", "NAME"), tableName, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("ADSUITableFilters", "DISPLAY"), Boolean.TRUE, 0));
      selectQuery.setCriteria(criteria);
      selectQuery.addSortColumn(new SortColumn(Column.getColumn("ADSUITableFilters", "ORDER"), Boolean.TRUE));
      selectQuery.addSelectColumn(Column.getColumn("ADSUITableDetails", "NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ADSUITableFilters", "*"));
      DataObject dataObject = CommonUtil.getCachedPersistence().get(selectQuery);
      Criteria parentFilterCriteria = new Criteria(Column.getColumn("ADSUITableFilters", "PARENT_ID"), HEADER, 0);
      parentFilterCriteria = parentFilterCriteria.or(new Criteria(Column.getColumn("ADSUITableFilters", "PARENT_ID"), -1, 0));
      Iterator parentFilterRows = dataObject.getRows("ADSUITableFilters", parentFilterCriteria);

      while (parentFilterRows.hasNext()) {
         Row parentFilterRow = (Row)parentFilterRows.next();
         JSONObject filterObj = new JSONObject();
         filterObj.put("value", parentFilterRow.get("FILTER_NAME"));
         filterObj.put("title", resourceBundle.getString((String)parentFilterRow.get("DISPLAY_NAME")));
         JSONArray subFilters = new JSONArray();
         Long filterId = (Long)parentFilterRow.get("TABLE_FILTER_ID");
         Iterator subFilterRows = dataObject.getRows("ADSUITableFilters", new Criteria(Column.getColumn("ADSUITableFilters", "PARENT_ID"), filterId, 0));
         if (subFilterRows != null) {
            while (subFilterRows.hasNext()) {
               Row subFilterRow = (Row)subFilterRows.next();
               JSONObject subFilterObj = new JSONObject();
               subFilterObj.put("value", subFilterRow.get("FILTER_NAME"));
               subFilterObj.put("title", resourceBundle.getString((String)subFilterRow.get("DISPLAY_NAME")));
               subFilterObj.put("TABLE_FILTER_ID", subFilterRow.get("TABLE_FILTER_ID"));
               subFilters.put(subFilterObj);
            }
         }

         String filterClass = (String)parentFilterRow.get("FILTER_CLASS");
         if (filterClass != null) {
            String filterMethod = (String)parentFilterRow.get("FILTER_METHOD");
            additionalParam.put("SUB_FILTERS", subFilters);
            additionalParam.put("DATA_OBJECT", dataObject);
            additionalParam.put("RESOURCE_BUNDLE", resourceBundle);
            subFilters.putAll(getFilterOptions(filterClass, filterMethod, additionalParam));
         }

         if (!subFilters.isEmpty()) {
            filterObj.put("options", subFilters);
         }

         filterDataArray.put(filterObj);
      }

      return filterDataArray;
   }
}
