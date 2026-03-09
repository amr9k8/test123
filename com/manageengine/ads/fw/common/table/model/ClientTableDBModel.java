package com.manageengine.ads.fw.common.table.model;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.GroupByClause;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.criteria.JSONCriteriaBuilder;
import com.manageengine.ads.fw.common.db.datasource.KeyBasedSearchResult;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.table.ClientTableDBCriteriaBuilder;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDBDataAdapter;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.constants.SearchType;
import com.manageengine.ads.fw.common.table.handler.ClientTableDBHandler;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ClientTableDBModel extends ClientTableModel {
   private static final Logger LOGGER = Logger.getLogger(ClientTableDBModel.class.getName());

   @Override
   public void execute(ClientRequestHandler requestHandler, JSONObject requestJSON, ResponseBuilder responseBuilder) throws IOException, BaseStatusCode {
      super.execute(requestHandler, requestJSON, responseBuilder);
   }

   @Override
   public BaseClientTableRequestHandler loadRequestHandler(JSONObject requestJSON, Locale locale) throws BaseStatusCode {
      return new ClientTableDBRequestHandler(requestJSON, locale);
   }

   @Override
   public ClientTableDataAdapter loadAdapter(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler) throws BaseStatusCode {
      Long startTime = null;
      Long endtTime = null;
      if (tableRequestHandler.getOptLong("startTime", null) != null) {
         startTime = tableRequestHandler.getOptLong("startTime", null);
      }

      if (tableRequestHandler.getOptLong("endTime", null) != null) {
         endtTime = tableRequestHandler.getOptLong("endTime", null);
      }

      ClientTableDBDataAdapter clientTableDataAdapter = new ClientTableDBDataAdapter(
         tableRequestHandler.getTableIdentifier(),
         requestHandler.getLocale(),
         requestHandler.getTimeZone(),
         requestHandler.getDateFormat(),
         startTime,
         endtTime
      );
      if (clientTableDataAdapter != null) {
         SelectQuery selectQuery = this.getDefaultSelectQuery();
         if (selectQuery == null) {
            selectQuery = this.getBaseQuery(requestHandler, (ClientTableDBRequestHandler)tableRequestHandler);
         }

         if (selectQuery != null) {
            clientTableDataAdapter.setSelectQuery(selectQuery);
         }
      }

      return clientTableDataAdapter;
   }

   @Override
   public void selectColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
      ClientTableDBRequestHandler tableHandler = (ClientTableDBRequestHandler)tableRequestHandler;
      ClientTableDBDataAdapter tableAdapter = (ClientTableDBDataAdapter)tableDataAdapter;
      if (tableHandler.isSearchRequest() && tableHandler.isAutoComplete()) {
         tableAdapter.addSelectColumn(this.getSingleSearchColumn(requestHandler, tableHandler, tableAdapter));
      } else {
         Map<String, ArrayList<Column>> allColumns = tableHandler.getAllSQLColumns();
         tableAdapter.addSelectColumn(allColumns.get("original_columns"));
         tableAdapter.addDummyColumns(allColumns.get("pseudo_columns"));
      }
   }

   @Override
   public void addSortColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
      ClientTableDBRequestHandler tableHandler = (ClientTableDBRequestHandler)tableRequestHandler;
      ClientTableDBDataAdapter tableadapter = (ClientTableDBDataAdapter)tableDataAdapter;
      tableadapter.addSortColumn(tableHandler.getSQLSortColumns());
      List<SortColumn> sortColumns = new ArrayList<>();
      SortColumn col = this.getDefaultSortColumn(requestHandler, tableHandler);
      sortColumns.add(col);
      sortColumns.addAll(this.getDefaultDBSortColumn(requestHandler, tableHandler));
      sortColumns.removeAll(Collections.singleton(null));
      if (sortColumns.size() > 0) {
         tableadapter.addSortColumn(sortColumns);
      }
   }

   @Override
   public void addCriteriaForTable(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) throws JSONException, BaseStatusCode {
      ClientTableDBRequestHandler tableHandler = (ClientTableDBRequestHandler)tableRequestHandler;
      ClientTableDBDataAdapter tableAdapter = (ClientTableDBDataAdapter)tableDataAdapter;
      if (tableHandler.isSearchRequest()) {
         this.addSearchCriteria(requestHandler, tableHandler, tableAdapter, tableRequestHandler.getSearchType());
      }

      tableAdapter.addCriteria(this.getFilterCriteria(requestHandler, tableHandler));
      tableAdapter.addCriteriaJSON(this.getFilterDBCriteria(requestHandler, tableHandler));
      this.postSearchAction(requestHandler, tableHandler, tableAdapter, responseBuilder);
      tableAdapter.addCriteria(this.getDefaultCriteria(requestHandler, tableHandler));
      tableAdapter.addCriteriaJSON(this.getDefaultDBCriteria(requestHandler, tableHandler));
      tableAdapter.addCriteria(tableAdapter.getWhereClauseCriteria());
   }

   @Override
   public JSONArray loadResult(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) throws BaseStatusCode, JSONException {
      ClientTableDBRequestHandler tableHandler = (ClientTableDBRequestHandler)tableRequestHandler;
      ClientTableDBDataAdapter tableAdapter = (ClientTableDBDataAdapter)tableDataAdapter;
      JSONArray resultJsonArray = null;
      if (tableHandler.isSearchRequest() && tableRequestHandler.getSearchType() == SearchType.KEYBASED) {
         String condnString = tableHandler.getSQLSearchActionValue();
         if (condnString == null) {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }

         Column column = this.getSingleSearchColumn(requestHandler, tableHandler, tableAdapter);
         Column conditionColumn = this.getKeyBasedSearchConditionColumn(requestHandler, tableHandler);
         KeyBasedSearchResult result = this.getKeyBasedSearchResult(
            tableAdapter, column, condnString, conditionColumn, requestHandler.getLocale(), tableHandler.getOffset(), tableHandler.getLimit()
         );
         if (result != null) {
            resultJsonArray = result.getResultArrayForClient();
            responseBuilder.setTotalCount(result.getTotalCount());
         }
      } else {
         tableAdapter.setTableAliasNameToGetCount(this.getTableAliasNameToGetCount());
         tableAdapter.setColumnNameToGetCount(this.getColumnNameToGetCount());
         tableAdapter.setDistinctCount(this.getCountFromDistinctColumn());
         long totalCount = tableAdapter.getTotalCount();
         responseBuilder.setTotalCount(totalCount);
         if (totalCount > 0L) {
            resultJsonArray = tableAdapter.page(tableHandler.getLimit(), tableHandler.getOffset());
         }
      }

      return resultJsonArray;
   }

   public KeyBasedSearchResult getKeyBasedSearchResult(
      ClientTableDBDataAdapter tableAdapter, Column column, String conditionString, Column conditionColumn, Locale locale, int offset, int limit
   ) {
      return tableAdapter.getkeyBasedSearchResult(column, conditionString, conditionColumn, locale, offset, limit);
   }

   public SelectQuery getDefaultSelectQuery() {
      return null;
   }

   protected void addSearchCriteria(
      ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler, ClientTableDBDataAdapter tableDataAdapter, SearchType searchType
   ) throws IllegalAccessError, JSONException {
      if (searchType != SearchType.KEYBASED) {
         tableDataAdapter.addCriteria(tableRequestHandler.getSQLSearchCriteria());
      }
   }

   private Column getSingleSearchColumn(
      ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler, ClientTableDBDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
      if (tableRequestHandler.getSQLSearchByColumn() != null) {
         return tableRequestHandler.getSQLSearchByColumn();
      } else {
         Column col = this.getDefaultSearchColumn(requestHandler, tableRequestHandler);
         if (col != null) {
            return col;
         } else {
            throw BaseStatusCode.getBaseStatusCode(7427);
         }
      }
   }

   public Criteria getDefaultTableFilterCriteria(JSONArray filterIDs, String table, String column, Criteria criteria) {
      try {
         if (filterIDs.length() > 0) {
            Object[] filterIDArray = new Object[filterIDs.length()];

            for (int i = 0; i < filterIDs.length(); i++) {
               filterIDArray[i] = filterIDs.get(i);
            }

            Criteria filterCriteria = new Criteria(Column.getColumn(table, column), filterIDArray, 8);
            if (criteria != null) {
               return criteria.and(filterCriteria);
            }

            return filterCriteria;
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred in getDefaultTableFilterCriteria() ::", (Throwable)var7);
      }

      return criteria;
   }

   public Criteria addFilterCriteria(JSONObject filters, String filterName, String table, String column, Criteria criteria) {
      try {
         if (filters.has(filterName)) {
            JSONArray groupFilter = filters.getJSONArray(filterName);
            if (groupFilter.length() > 0) {
               criteria = this.getDefaultTableFilterCriteria(groupFilter, table, column, criteria);
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred in addFilterCriteria() ::", (Throwable)var7);
      }

      return criteria;
   }

   protected Criteria getFilterCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      return null;
   }

   protected Column getDefaultSearchColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      return null;
   }

   protected SortColumn getDefaultSortColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      return null;
   }

   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      return null;
   }

   protected Column getKeyBasedSearchConditionColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      return null;
   }

   protected void postSearchAction(
      ClientRequestHandler requestHandler,
      ClientTableDBRequestHandler tableRequestHandler,
      ClientTableDBDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) {
   }

   @Override
   public void postAction(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ResponseBuilder responseBuilder) throws BaseStatusCode {
      super.postAction(requestHandler, tableRequestHandler, responseBuilder);
   }

   protected String getTableAliasNameToGetCount() {
      return null;
   }

   protected String getColumnNameToGetCount() {
      return "*";
   }

   protected boolean getCountFromDistinctColumn() {
      return false;
   }

   @Override
   public void finalizeSelectQuery(
      ClientRequestHandler requestHandler,
      BaseClientTableRequestHandler tableRequestHandler,
      ClientTableDataAdapter tableDataAdapter,
      ResponseBuilder responseBuilder
   ) {
      try {
         ClientTableDBDataAdapter dataAdapter = (ClientTableDBDataAdapter)tableDataAdapter;
         JSONObject tableMetaObj = tableRequestHandler.getTableIdentifier().getTableMetaObj();
         List<Column> groupList = ClientTableDBHandler.getQueryGroupByColumns(tableMetaObj.getJSONArray("ADSUIColumnGroupDetails"));
         if (groupList != null && groupList.size() > 0) {
            GroupByClause gbc = new GroupByClause(groupList, dataAdapter.getGroupByCriteria());
            dataAdapter.addGroupByClause(gbc);
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred while finalizing select query ::", (Throwable)var9);
      }
   }

   protected JSONObject getFilterDBCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      JSONObject filterCriteriaObj = new JSONObject();

      try {
         JSONObject request = tableRequestHandler.getTableIdentifier().getCustomStructureRequest();
         JSONObject tableMetaObj = tableRequestHandler.getTableIdentifier().getTableMetaObj();
         if (request != null && tableMetaObj != null && tableMetaObj.length() > 0) {
            JSONCriteriaBuilder criteriaBuilder = JSONCriteriaBuilder.fetchCriteriaBuilder(new JSONObject(request.optString("FILTER", "{}")));
            if (criteriaBuilder != null) {
               filterCriteriaObj = ClientTableDBCriteriaBuilder.getQueryCriteria(criteriaBuilder, tableMetaObj.getJSONArray("ADSUIColumnConfigurations"));
            }
         }

         return filterCriteriaObj;
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting filter criteria ::", (Throwable)var7);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   protected JSONObject getDefaultDBCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      JSONObject defaultCriteriaObject = new JSONObject();

      try {
         JSONObject tableMetaObj = tableRequestHandler.getTableIdentifier().getTableMetaObj();
         if (tableMetaObj != null && tableMetaObj.length() > 0 && tableMetaObj.length() > 0) {
            defaultCriteriaObject = ClientTableDBHandler.getTableDefaultCriteria(
               tableMetaObj.getJSONArray("ADSUIColumnConfigurations"), tableMetaObj.getJSONArray("ADSUIColumnDefaultCriteria")
            );
         }

         return defaultCriteriaObject;
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting default criteria ::", (Throwable)var5);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   protected SelectQuery getBaseQuery(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      SelectQuery query = null;

      try {
         JSONObject tableMetaObj = tableRequestHandler.getTableIdentifier().getTableMetaObj();
         if (tableMetaObj != null) {
            query = ClientTableDBHandler.getBaseQuery(tableMetaObj.getJSONArray("ADSUIColumnJoinDetails"));
         }

         return query;
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured while getting base query::", (Throwable)var5);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   protected List<SortColumn> getDefaultDBSortColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      List<SortColumn> sortColumns = new ArrayList<>();

      try {
         JSONObject tableMetaObj = tableRequestHandler.getTableIdentifier().getTableMetaObj();
         if (tableMetaObj != null) {
            sortColumns = ClientTableDBHandler.getDefaultDBSortColumn(tableMetaObj.getJSONArray("ADSUIColumnConfigurations"));
         }

         return sortColumns;
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occured while getting default sort column ::", (Throwable)var5);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }
}
