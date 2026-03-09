package com.manageengine.ads.fw.common.table.adapter;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.GroupByClause;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.manageengine.ads.fw.common.db.datasource.DBDataSource;
import com.manageengine.ads.fw.common.db.datasource.KeyBasedSearchResult;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import com.manageengine.ads.fw.common.table.datasource.ClientDBDataFormatter;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ClientTableDBDataAdapter extends ClientTableDataAdapter {
   private static final Logger LOGGER = Logger.getLogger(ClientTableDBDataAdapter.class.getName());
   private SelectQuery selectQuery = null;
   private String tableName = null;
   private Criteria criteria = null;
   private List<Column> dummyColumn = null;
   private long directCount = 0L;
   private String tableAliasNameToGetCount = null;
   private String columnNameToGetCount = "*";
   private boolean isDistinctCount = false;
   private JSONObject jsonCriteriaObj = new JSONObject();

   public ClientTableDBDataAdapter(TableUniqueIdentifier tableIdentifier, Locale locale, TimeZone timeZone, String dateFormat) {
      this(tableIdentifier, locale, timeZone, dateFormat, null, null);
      this.init();
   }

   public ClientTableDBDataAdapter(TableUniqueIdentifier tableIdentifier, Locale locale, TimeZone timeZone, String dateFormat, Long startTime, Long endTime) {
      super(tableIdentifier, locale, timeZone, dateFormat, startTime, endTime);
      this.init();
   }

   public void init() {
      try {
         this.tableName = this.tableIdentifier.getTableName();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Error while initialising ResourceDBAdapter {0}", var2.getMessage());
      }
   }

   public void setSelectQuery(SelectQuery selectQuery) {
      this.selectQuery = selectQuery;
   }

   public SelectQuery getSelectQuery() {
      return this.selectQuery;
   }

   public void addSelectColumn(List<Column> columnList) {
      List<Column> columnAdded = this.selectQuery.getSelectColumns();
      if (columnAdded != null) {
         columnList.removeAll(columnAdded);
      }

      this.selectQuery.addSelectColumns(columnList);
   }

   public void addDummyColumns(List<Column> columnList) {
      this.dummyColumn = columnList;
   }

   public void addSelectColumn(Column column) {
      if (!this.selectQuery.getSelectColumns().contains(column)) {
         this.selectQuery.addSelectColumn(column);
      }
   }

   public void addSortColumn(SortColumn sortColumn) {
      if (this.selectQuery == null) {
         throw new IllegalAccessError("Data Adapter is not initialized properly");
      } else {
         this.selectQuery.addSortColumn(sortColumn);
      }
   }

   public void addSortColumn(List<SortColumn> sortColumns) {
      if (this.selectQuery == null) {
         throw new IllegalAccessError("Data Adapter is not initialized properly");
      } else {
         this.selectQuery.addSortColumns(sortColumns);
      }
   }

   public void addCriteria(Criteria criteria) throws IllegalAccessError {
      if (criteria != null) {
         if (this.selectQuery == null) {
            throw new IllegalAccessError("Data Adapter is not initialized properly");
         } else {
            if (this.criteria == null) {
               this.criteria = criteria;
            } else {
               this.criteria = this.criteria.and(criteria);
            }

            this.selectQuery.setCriteria(this.criteria);
         }
      }
   }

   public void addCriteriaJSON(JSONObject critObj) throws JSONException {
      if (critObj != null) {
         this.jsonCriteriaObj
            .put(
               "groupByCriteria",
               this.jsonCriteriaObj.opt("groupByCriteria") == null
                  ? critObj.opt("groupByCriteria")
                  : ((Criteria)this.jsonCriteriaObj.get("groupByCriteria")).and((Criteria)critObj.opt("groupByCriteria"))
            );
         this.jsonCriteriaObj
            .put(
               "whereClauseCriteria",
               this.jsonCriteriaObj.opt("whereClauseCriteria") == null
                  ? critObj.opt("whereClauseCriteria")
                  : ((Criteria)this.jsonCriteriaObj.get("whereClauseCriteria")).and((Criteria)critObj.opt("whereClauseCriteria"))
            );
      }
   }

   public Criteria getWhereClauseCriteria() {
      return (Criteria)this.jsonCriteriaObj.opt("whereClauseCriteria");
   }

   public Criteria getGroupByCriteria() {
      return (Criteria)this.jsonCriteriaObj.opt("groupByCriteria");
   }

   public void addJoin(Join join) {
      if (join != null) {
         if (this.selectQuery == null) {
            throw new IllegalAccessError("Data Adapter is not initialized properly");
         } else {
            this.selectQuery.addJoin(join);
         }
      }
   }

   public void addGroupByClause(GroupByClause gbc) {
      if (gbc != null) {
         if (this.selectQuery == null) {
            throw new IllegalAccessError("Data Adapter is not initialized properly");
         } else {
            this.selectQuery.setGroupByClause(gbc);
         }
      }
   }

   public void resetToDefaultCriteria(Criteria defaultCriteria) {
      if (this.selectQuery == null) {
         throw new IllegalAccessError("Data Adapter is not initialized properly");
      } else {
         this.criteria = defaultCriteria;
         this.selectQuery.setCriteria(this.criteria);
      }
   }

   public JSONArray page(int limit, int offset) {
      if (this.directCount == 0L) {
         throw new IllegalStateException();
      } else if (this.getTotalCount() <= 0L) {
         return null;
      } else {
         LinkedList<HashMap<Column, Object>> mapLinkedListFromDb = new LinkedList<>();

         try {
            if (offset <= this.directCount) {
               mapLinkedListFromDb.addAll(DBDataSource.getRows(this.selectQuery, offset, limit));
            }

            int liveResultSize = mapLinkedListFromDb.size();
            return this.getTransformedResult(mapLinkedListFromDb, this.tableIdentifier.getTransformerKey());
         } catch (Exception var5) {
            LOGGER.log(Level.SEVERE, "Exception while performing pagination operation", (Throwable)var5);
            return null;
         }
      }
   }

   public JSONArray getTransformedResult(LinkedList<HashMap<Column, Object>> mapLinkedListFromDb, String transformerKey) throws Exception {
      JSONArray resultJsonArray;
      if (this.dummyColumn == null) {
         resultJsonArray = ((ClientDBDataFormatter)ObjectFactory.getInstance().getImpl("CLIENT_TABLE_DB_DATA_FORMATTER_IMPL_CLASS"))
            .getTransformedData(mapLinkedListFromDb, this.locale, this.timeZone, this.dateFormat, transformerKey, this.tableIdentifier.getRequest());
      } else {
         resultJsonArray = ((ClientDBDataFormatter)ObjectFactory.getInstance().getImpl("CLIENT_TABLE_DB_DATA_FORMATTER_IMPL_CLASS"))
            .getTransformedDataWithDummyValue(
               mapLinkedListFromDb, this.dummyColumn, this.locale, this.timeZone, this.dateFormat, transformerKey, this.tableIdentifier.getRequest()
            );
      }

      return resultJsonArray;
   }

   public KeyBasedSearchResult getkeyBasedSearchResult(Column column, String condnString, Column conditionColumn, Locale locale, int offset, int limit) {
      KeyBasedSearchResult mapLinkedListFromDb = null;

      try {
         mapLinkedListFromDb = DBDataSource.getKeyBasedSearchResult(column, condnString, this.selectQuery, conditionColumn, locale, offset, limit);
         mapLinkedListFromDb.setResultArrayForClient(this.getTransformedResult(mapLinkedListFromDb.getResultList(), this.tableIdentifier.getTransformerKey()));
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception while getting Keys based on Search Result", (Throwable)var9);
      }

      return mapLinkedListFromDb;
   }

   @Override
   public long getTotalCount() {
      if (this.directCount == 0L) {
         this.directCount = DBUtilHandler.getTotalCount(this.selectQuery, this.tableAliasNameToGetCount, this.columnNameToGetCount, this.isDistinctCount);
      }

      return this.directCount;
   }

   public TimeZone getTimeZone() {
      return this.timeZone;
   }

   public void setTimeZone(TimeZone timeZone) {
      this.timeZone = timeZone;
   }

   public void setTableAliasNameToGetCount(String tableAliasNameToGetCount) {
      this.tableAliasNameToGetCount = tableAliasNameToGetCount;
   }

   public void setColumnNameToGetCount(String columnNameToGetCount) {
      this.columnNameToGetCount = columnNameToGetCount;
   }

   public void setDistinctCount(boolean distinctCount) {
      this.isDistinctCount = distinctCount;
   }
}
