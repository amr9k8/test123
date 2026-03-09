package com.manageengine.ads.fw.common.table.request.handler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.datasource.ClientDBDataFormatter;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ClientTableDBRequestHandler extends BaseClientTableRequestHandler {
   private static final Logger LOGGER = Logger.getLogger(ClientTableDBRequestHandler.class.getName());
   private boolean isAutoComplete = false;
   private ArrayList<Column> columnArrayList = null;

   public ClientTableDBRequestHandler(JSONObject request, Locale locale) throws BaseStatusCode {
      super(request, locale);

      try {
         this.isAutoComplete = this.reqJsonObject.has("IS_AUTOCOMPLETE") && this.reqJsonObject.getBoolean("IS_AUTOCOMPLETE");
         if (this.isAutoComplete) {
            this.limit = 7;
            this.offset = 1;
         } else {
            if (this.reqJsonObject.has("LIMIT")) {
               this.limit = this.reqJsonObject.getInt("LIMIT");
            }

            if (this.reqJsonObject.has("STARTFROM")) {
               this.offset = this.reqJsonObject.getInt("STARTFROM");
            }
         }

         if (this.reqJsonObject.has("PARTIAL")) {
            JSONArray partialList = this.reqJsonObject.getJSONArray("PARTIAL");
            this.columnArrayList = new ArrayList<>();

            for (int index = 0; index < partialList.length(); index++) {
               JSONObject jsonObject = partialList.getJSONObject(index);
               String tableName = jsonObject.optString("TABLE_NAME", null);
               JSONArray columnArray = jsonObject.getJSONArray("COLUMN_LIST");

               for (int colIndex = 0; colIndex < columnArray.length(); colIndex++) {
                  Column column = Column.getColumn(tableName, columnArray.optString(colIndex, null));
                  this.columnArrayList.add(column);
               }
            }
         }
      } catch (JSONException var10) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   private static String[] getStringArray(JSONArray jsonArray) {
      String[] stringArray = null;
      if (jsonArray != null) {
         int length = jsonArray.length();
         stringArray = new String[length];

         for (int i = 0; i < length; i++) {
            stringArray[i] = jsonArray.optString(i);
         }
      }

      return stringArray;
   }

   public Map<String, ArrayList<Column>> getAllSQLColumns() throws BaseStatusCode {
      ClientDBDataFormatter dataFormatter = null;

      try {
         dataFormatter = (ClientDBDataFormatter)ObjectFactory.getInstance().getImpl("CLIENT_TABLE_DB_DATA_FORMATTER_IMPL_CLASS");
      } catch (Exception var3) {
         dataFormatter = ClientDBDataFormatter.getInstance();
      }

      return this.columnArrayList == null
         ? dataFormatter.getAllColumns(this.tableUniqueIdentifier)
         : dataFormatter.getAllColumns(this.tableUniqueIdentifier, this.columnArrayList);
   }

   public List<?> getCustomValues(String customCriteriaKey, String tableName, String columnName, boolean isMultivalue) {
      try {
         if (this.containsParameter(customCriteriaKey)) {
            if (isMultivalue) {
               String[] lisValue = this.getString(customCriteriaKey).split(",");
               return Arrays.asList(lisValue);
            }

            String value = this.getString(customCriteriaKey);
            return Arrays.asList(value);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting custom values", (Throwable)var6);
      }

      return null;
   }

   public boolean isAutoComplete() {
      return this.isAutoComplete;
   }

   public Criteria getSQLOUFilterCriteria(String tableName, String columnName) throws BaseStatusCode {
      Criteria criteria = null;

      try {
         JSONArray filterListJsonArray = this.reqJsonObject.isNull("OU_CHILD_FILTER") ? null : this.reqJsonObject.getJSONArray("OU_CHILD_FILTER");
         if (filterListJsonArray != null && filterListJsonArray.length() > 0) {
            criteria = new Criteria(Column.getColumn(tableName, columnName), getStringArray(filterListJsonArray), 8);
         }

         filterListJsonArray = this.reqJsonObject.isNull("OU_PARENT_FILTER") ? null : this.reqJsonObject.getJSONArray("OU_PARENT_FILTER");
         if (filterListJsonArray != null && filterListJsonArray.length() > 0) {
            for (int index = 0; index < filterListJsonArray.length(); index++) {
               if (criteria == null) {
                  criteria = new Criteria(Column.getColumn(tableName, columnName), "*" + filterListJsonArray.get(index).toString(), 2);
               } else {
                  criteria = criteria.or(new Criteria(Column.getColumn(tableName, columnName), "*" + filterListJsonArray.get(index).toString(), 2));
               }
            }
         }

         return criteria;
      } catch (Exception var6) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public Column getSQLSearchByColumn() throws JSONException {
      String searchColumn = !this.reqJsonObject.isNull("SEARCHBY") ? this.reqJsonObject.optString("SEARCHBY", null) : null;
      String searchTable = !this.reqJsonObject.isNull("SEARCH_TABLE") ? this.reqJsonObject.optString("SEARCH_TABLE", null) : null;
      return searchColumn != null && searchTable != null ? Column.getColumn(searchTable, searchColumn) : null;
   }

   public String getSQLSearchActionValue() throws JSONException {
      return this.reqJsonObject.has("SEARCH_VALUE") ? this.reqJsonObject.optString("SEARCH_VALUE").trim() : null;
   }

   public boolean isSearchRequest() throws JSONException {
      return this.reqJsonObject.optBoolean("IS_SEARCH_REQUEST") || this.reqJsonObject.has("SEARCH_VALUE");
   }

   public List<SortColumn> getSQLSortColumns() throws JSONException {
      ArrayList<SortColumn> sortColumns = new ArrayList<>();
      String sortBy = this.reqJsonObject.optString("SORTBY", null);
      String sortByTable = this.reqJsonObject.optString("SORTBY_TABLE", null);
      Boolean isAscending = !this.reqJsonObject.has("SORTTYPE") || this.reqJsonObject.get("SORTTYPE").toString().equals("1");
      if (sortBy != null && sortByTable != null && !sortBy.equals("") && !sortByTable.equals("")) {
         SortColumn sortColumn = new SortColumn(Column.getColumn(sortByTable, sortBy), isAscending);
         sortColumns.add(sortColumn);
      }

      return sortColumns;
   }

   public Criteria getSQLSearchCriteria() throws JSONException {
      String searchColumn = this.reqJsonObject.optString("SEARCHBY", null);
      String searchTable = this.reqJsonObject.optString("SEARCH_TABLE", null);
      String searchValue = this.reqJsonObject.has("SEARCH_VALUE") ? this.reqJsonObject.optString("SEARCH_VALUE").trim() : null;
      return searchColumn != null && searchTable != null ? new Criteria(Column.getColumn(searchTable, searchColumn), searchValue, 12, false) : null;
   }

   public Criteria getSQLCustomCriteria(String customCriteriaKey, String tableName, String columnName, boolean isMultivalue) {
      try {
         if (this.containsParameter(customCriteriaKey)) {
            if (isMultivalue) {
               String[] lisValue = this.getString(customCriteriaKey).split(",");
               return new Criteria(Column.getColumn(tableName, columnName), lisValue, 8);
            }

            String value = this.getString(customCriteriaKey);
            return new Criteria(Column.getColumn(tableName, columnName), value, 0);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting SQL Custom Criteria", (Throwable)var6);
      }

      return null;
   }
}
