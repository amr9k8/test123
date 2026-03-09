package com.adventnet.ds.query.util;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.CaseExpression;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.CommonTableExpression;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.DerivedTable;
import com.adventnet.ds.query.Function;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.LocaleColumn;
import com.adventnet.ds.query.Operation;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.QueryConstants;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.QueryToJsonConverter;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.Utf8mb4String;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.cache.CacheManager;
import com.adventnet.persistence.cache.CacheRepository;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.personality.PersonalityConfigurationUtil;
import com.adventnet.persistence.xml.XmlDoUtil;
import com.zoho.mickey.api.DataTypeUtil;
import java.lang.reflect.Array;
import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class QueryUtil {
   private static final String CLASS_NAME = QueryUtil.class.getName();
   private static final Logger OUT = Logger.getLogger(CLASS_NAME);
   private static final int VALTYPE_EXPRESSION = -9999;
   private static final int VALTYPE_COLUMN = -9998;
   private static final int VALTYPE_CRITERIA = -9997;
   private static final int VALTYPE_RESERVED_PARAM = -9996;
   public static List<String> selectQueryTableList = null;
   private static final String[] DELIMITERS_FOR_IN = new String[]{"!%%!", "#@@#", ":`@:", "`%#`", "@#%`", "::"};
   private static SASCachePlugin queryCache = null;
   private static CacheRepository cacheRepository = null;
   private static final int INT_ARRAY = 1;
   private static final int LONG_ARRAY = 2;
   private static final int STRING_ARRAY = 3;
   private static final int OBJECT_ARRAY = 4;
   private static final int FLOAT_ARRAY = 5;
   private static final int DOUBLE_ARRAY = 6;
   private static final String[] QUERY_ID = new String[]{"QUERYID"};
   private static final String[] QUERYID_TABLEALIAS = new String[]{"QUERYID", "TABLEALIAS"};
   private static final String[] QID_TALIAS_CINDEX = new String[]{"QUERYID", "TABLEALIAS", "COLUMNINDEX"};
   private static final String[] QID_TALIAS_SINDEX = new String[]{"QUERYID", "TABLEALIAS", "SORTINDEX"};
   private static final String[] QID_CID_RCID = new String[]{"QUERYID", "CRITERIAID", "RELATIONALCRITERIAID"};
   private static QueryUtil.SortedObjectComparator sortedObjectComparator = new QueryUtil.SortedObjectComparator();
   private static final QueryToJsonConverter CONVERTER = QueryToJsonConverter.createNewQueryToJsonConverter();

   public static int hashCode(Object obj) {
      if (obj == null) {
         return 0;
      } else if (!obj.getClass().isArray()) {
         return obj.hashCode();
      } else if (obj instanceof int[]) {
         return hashCode((int[])obj);
      } else if (obj instanceof long[]) {
         return hashCode((long[])obj);
      } else if (obj instanceof String[]) {
         return hashCode((String[])obj);
      } else {
         return obj instanceof Object[] ? hashCode((Object[])obj) : obj.hashCode();
      }
   }

   private static int hashCode(int[] values) {
      int length = values.length;
      int hashCode = 0;

      for (int i = 0; i < length; i++) {
         hashCode += values[i];
      }

      return hashCode;
   }

   private static int hashCode(long[] values) {
      int length = values.length;
      int hashCode = 0;

      for (int i = 0; i < length; i++) {
         hashCode += (int)values[i];
      }

      return hashCode;
   }

   private static int hashCode(String[] values) {
      int length = values.length;
      int hashCode = 0;

      for (int i = 0; i < length; i++) {
         hashCode += hashCode(values[i]);
      }

      return hashCode;
   }

   private static int hashCode(Object[] values) {
      int length = values.length;
      int hashCode = 0;

      for (int i = 0; i < length; i++) {
         hashCode += hashCode(values[i]);
      }

      return hashCode;
   }

   public static Row addSelectQueryIntoDO(SelectQuery select, DataObject dataObject) throws DataAccessException {
      return addSelectQueryWithQueryID(select, dataObject, null);
   }

   private static Row addSelectQueryWithQueryID(SelectQuery select, DataObject dataObject, Row selectRow) throws DataAccessException {
      if (AppResources.TRANSFORM_CRITERIA_VALUE_ON_PERSIST.equalsIgnoreCase("true")) {
         setDataType(select);
      }

      List<Join> joins = select.getJoins();
      Criteria criteria = select.getCriteria();
      List<SortColumn> sortCols = select.getSortColumns();
      Row row = null;
      if (selectRow != null) {
         row = selectRow;
      } else {
         row = getSelectQueryRow(select);
         dataObject.addRow(row);
      }

      addSelectTables(dataObject, select.getTableList(), row);
      addSelectColRows(dataObject, select.getSelectColumns(), row);
      if (joins != null && joins.size() > 0) {
         addJoinRows(dataObject, joins, row);
      }

      if (sortCols != null && sortCols.size() > 0) {
         addSortColRows(dataObject, sortCols, row);
      }

      if (criteria != null) {
         addCriteriaRows(dataObject, criteria, row, QueryUtil.CriteriaType.WHERE);
      }

      if (select.getGroupByClause() != null) {
         throw new UnsupportedOperationException("SelectQuery containing GroupByClause cannot be stored in the DB :: [" + select + "]");
      } else {
         return row;
      }
   }

   private static void initQueryCache() {
      if (PersistenceInitializer.onSAS()) {
         queryCache = SASCachePlugin.getSASCachePluginImpl();
      } else {
         cacheRepository = CacheManager.getCacheRepository();
      }
   }

   public static SelectQuery getSelectQuery(long queryID) throws DataAccessException {
      SelectQuery sq = null;

      try {
         if (PersistenceInitializer.onSAS()) {
            if (getQueryCache() != null) {
               sq = (SelectQuery)queryCache.get(queryID);
               if (sq == null) {
                  sq = getQuery(queryID);
                  queryCache.put(queryID, sq);
               }

               sq = (SelectQuery)sq.clone();
            }
         } else if (getCacheRepo() != null) {
            String cacheKey = "SelectQueryObject_" + queryID;
            sq = (SelectQuery)cacheRepository.getFromCache(cacheKey, null, true);
            if (sq == null) {
               sq = getQuery(queryID);
               cacheRepository.addToCache(cacheKey, sq, selectQueryTableList);
            }

            sq = (SelectQuery)sq.clone();
         }

         if (null == sq) {
            sq = getQuery(queryID);
         }

         return sq;
      } catch (Exception var4) {
         throw new DataAccessException(var4);
      }
   }

   private static SelectQuery getQuery(long queryID) throws DataAccessException {
      SelectQuery[] sqs = null;
      DataObject dObj = getSelectQueryDO(queryID);
      sqs = getSelectQueryFromDO(dObj);
      return sqs[0];
   }

   public static DataObject getSelectQueryDO(Criteria criteria) throws DataAccessException {
      SelectQuery sQuery = getSelectQueryForSelectQueryRetrieval(criteria);
      return getSelectQueryDOFromDB(sQuery);
   }

   private static DataObject getSelectQueryDOFromDB(SelectQuery select) throws DataAccessException {
      DataObject sqDO = DataAccess.get(select);
      OUT.log(Level.FINE, "sqDO :: {0}", sqDO);
      List sqTableNames = sqDO.getTableNames();
      if (sqTableNames.contains("SelCol_Expression")
         || sqTableNames.contains("SortCol_Expression")
         || sqTableNames.contains("RelCri_Expression")
         || sqTableNames.contains("JoinRelCri_Expression")) {
         List<String> tableNames = new ArrayList<>();
         tableNames.add("SelCol_Expression");
         tableNames.add("RelCri_Expression");
         tableNames.add("JoinRelCri_Expression");
         tableNames.add("SortCol_Expression");
         List<Long> exprIDs = new ArrayList<>();

         for (String tableName : tableNames) {
            Iterator iterator = sqDO.get(tableName, "EXPRESSION_ID");

            while (iterator.hasNext()) {
               Long exprID = (Long)iterator.next();
               exprIDs.add(exprID);
            }
         }

         OUT.log(Level.FINE, "exprIDs :: {0}", exprIDs);
         SelectQuery exprSQ = new SelectQueryImpl(Table.getTable("Expression"));
         exprSQ.addSelectColumn(Column.getColumn(null, "*"));
         exprSQ.addJoin(new Join("Expression", "FunctionParams", new String[]{"EXPRESSION_ID"}, new String[]{"EXPRESSION_ID"}, 1));
         exprSQ.addJoin(new Join("Expression", "OperationParams", new String[]{"EXPRESSION_ID"}, new String[]{"EXPRESSION_ID"}, 1));
         exprSQ.addSortColumn(new SortColumn(Column.getColumn("FunctionParams", "PARAM_INDEX"), true));
         Criteria c = new Criteria(Column.getColumn("Expression", "ROOT_EXPRESSION_ID"), exprIDs.toArray(), 8);
         exprSQ.setCriteria(c);
         DataObject exprDO = DataAccess.get(exprSQ);
         OUT.log(Level.FINE, "exprDO :: [{0}]", exprDO);
         sqDO.append(exprDO);
         OUT.log(Level.FINE, "dataObject :: [{0}]", sqDO);
      }

      return sqDO;
   }

   private static SelectQuery getSelectQueryForSelectQueryRetrieval(Criteria criteria) {
      SelectQuery sq = getSelectQueryObject();
      Criteria cri = getRelationalCriteria(criteria);
      sq.setCriteria(cri);
      return sq;
   }

   private static Criteria getRelationalCriteria(Criteria criteria) {
      Criteria leftCriteria = criteria.getLeftCriteria();
      Criteria rightCriteria = criteria.getRightCriteria();
      Object value = criteria.getValue();
      int comparator = criteria.getComparator();
      switch (comparator) {
         case 8:
         case 9:
            value = getValuesStringForIN(comparator, value);
         case 10:
         case 11:
         case 12:
         case 13:
         default:
            break;
         case 14:
         case 15:
            value = getValuesStringForBetween(value);
      }

      if (leftCriteria == null && rightCriteria == null) {
         Column column = criteria.getColumn();
         String tableAlias = column.getTableAlias();
         String columnName = column.getColumnName();
         boolean caseSensitive = criteria.isCaseSensitive();
         Criteria relCri = new Criteria(Column.getColumn("RelationalCriteria", "TABLEALIAS"), tableAlias, 0);
         relCri = relCri.and(Column.getColumn("RelationalCriteria", "COLUMNNAME"), columnName, 0);
         relCri = relCri.and(Column.getColumn("RelationalCriteria", "COMPARATOR"), comparator, 0);
         relCri = relCri.and(Column.getColumn("RelationalCriteria", "VALUE"), "*" + value + "*", 2);
         return relCri.and(Column.getColumn("RelationalCriteria", "CASESENSITIVE"), caseSensitive, 0);
      } else {
         String operator = criteria.getOperator();
         if (leftCriteria != null) {
            leftCriteria = getRelationalCriteria(leftCriteria);
         }

         if (rightCriteria != null) {
            rightCriteria = getRelationalCriteria(rightCriteria);
         }

         return " AND ".equals(operator) ? leftCriteria.and(rightCriteria) : leftCriteria.or(rightCriteria);
      }
   }

   private static Object getValuesStringForBetween(Object value) {
      String pattern = " :&: ";
      if (value.equals("preparedstatement:{?}")) {
         return value;
      } else {
         if (value instanceof Object[]) {
            value = getString((Object[])value, pattern);
         } else if (value instanceof int[]) {
            value = getString((int[])value, pattern);
         } else if (value instanceof long[]) {
            value = getString((long[])value, pattern);
         } else if (value instanceof float[]) {
            value = getString((float[])value, pattern);
         } else if (value instanceof double[]) {
            value = getString((double[])value, pattern);
         }

         return value;
      }
   }

   private static String getValuesStringForIN(int comparator, Object value) {
      int arrayType = getArrayType(value);
      int arraylength = -1;

      try {
         arraylength = Array.getLength(value);
      } catch (IllegalArgumentException var9) {
         throw new IllegalArgumentException("Value for IN/NOT_IN comparator is not an array");
      }

      String s = null;
      int delimiter_type = 0;
      StringBuilder sb = new StringBuilder();

      for (int index = 0; index < arraylength; index++) {
         s = getString(value, index, arrayType);
         if (arrayType == 3 && s.indexOf(DELIMITERS_FOR_IN[delimiter_type]) >= 0) {
            int new_delimiter_type = delimiter_type + 1;
            sb.replace(0, sb.length(), sb.toString().replaceAll(DELIMITERS_FOR_IN[delimiter_type], DELIMITERS_FOR_IN[new_delimiter_type]));
            delimiter_type = new_delimiter_type;
         }

         sb.append(DELIMITERS_FOR_IN[delimiter_type]);
         sb.append(s);
         if (sb.length() == 290) {
            return sb.toString();
         }
      }

      return sb.toString();
   }

   private static int getArrayType(Object value) {
      if (value instanceof String[]) {
         return 3;
      } else if (value instanceof int[]) {
         return 1;
      } else if (value instanceof long[]) {
         return 2;
      } else if (value instanceof float[]) {
         return 5;
      } else {
         return value instanceof double[] ? 6 : 4;
      }
   }

   private static SelectQuery getSelectQueryObject() {
      SelectQuery sQuery = new SelectQueryImpl(Table.getTable("SelectQuery"));
      sQuery.addSelectColumn(Column.getColumn(null, "*"));
      sQuery.addJoin(new Join("SelectQuery", "SelectTable", QUERY_ID, QUERY_ID, 2));
      sQuery.addJoin(new Join("SelectTable", "SelectColumn", QUERYID_TABLEALIAS, QUERYID_TABLEALIAS, 1));
      sQuery.addJoin(new Join(Table.getTable("SelectColumn"), Table.getTable("SelCol_Expression"), QID_TALIAS_CINDEX, QID_TALIAS_CINDEX, 1));
      sQuery.addJoin(new Join("SelectTable", "JoinTable", QUERYID_TABLEALIAS, QUERYID_TABLEALIAS, 1));
      sQuery.addJoin(new Join("JoinTable", "JoinColumns", QUERYID_TABLEALIAS, QUERYID_TABLEALIAS, 1));
      sQuery.addJoin(new Join("SelectQuery", "Criteria", QUERY_ID, QUERY_ID, 1));
      sQuery.addJoin(new Join("Criteria", "RelationalCriteria", new String[]{"QUERYID", "CRITERIAID"}, new String[]{"QUERYID", "CRITERIAID"}, 1));
      sQuery.addJoin(new Join(Table.getTable("RelationalCriteria"), Table.getTable("RelCri_Expression"), QID_CID_RCID, QID_CID_RCID, 1));
      sQuery.addJoin(new Join("SelectTable", "SortColumn", QUERYID_TABLEALIAS, QUERYID_TABLEALIAS, 1));
      sQuery.addJoin(new Join(Table.getTable("SortColumn"), Table.getTable("SortCol_Expression"), QID_TALIAS_SINDEX, QID_TALIAS_SINDEX, 1));
      sQuery.addJoin(new Join("SelectQuery", "JoinCriteria", QUERY_ID, QUERY_ID, 1));
      sQuery.addJoin(new Join("JoinCriteria", "JoinRelCriteria", new String[]{"QUERYID", "CRITERIAID"}, new String[]{"QUERYID", "CRITERIAID"}, 1));
      sQuery.addJoin(new Join(Table.getTable("JoinRelCriteria"), Table.getTable("JoinRelCri_Expression"), QID_CID_RCID, QID_CID_RCID, 1));
      sQuery.addSortColumn(new SortColumn(Column.getColumn("SelectColumn", "COLUMNINDEX"), true));
      sQuery.addSortColumn(new SortColumn(Column.getColumn("SortColumn", "SORTINDEX"), true));
      sQuery.addSortColumn(new SortColumn(Column.getColumn("RelationalCriteria", "RELATIONALCRITERIAID"), true));
      sQuery.addSortColumn(new SortColumn(Column.getColumn("JoinRelCriteria", "RELATIONALCRITERIAID"), true));
      return sQuery;
   }

   public static DataObject getSelectQueryDO(long queryID) throws DataAccessException {
      Long[] queryIDs = new Long[]{queryID};
      return getSelectQueryDO(queryIDs);
   }

   public static DataObject getSelectQueryDO(Long[] queryIDs) throws DataAccessException {
      SelectQuery select = getSelectQueryForSelectQueryRetrieval(queryIDs);
      return getSelectQueryDOFromDB(select);
   }

   public static SelectQuery[] getSelectQueryFromDO(DataObject dataObject) throws DataAccessException {
      List<SelectQuery> selectQueries = new ArrayList<>();
      Iterator itr = dataObject.getRows("SelectQuery");

      while (itr.hasNext()) {
         SelectQuery select = null;
         List joins = new ArrayList();
         List tabList = new ArrayList();
         List tabRowsList = new ArrayList();
         List selectCols = new ArrayList();
         List sortCols = new ArrayList();
         Row selectRow = (Row)itr.next();
         Range range = null;
         if (selectRow.get("STARTINDEX") != null && selectRow.get("NUMOFOBJECTS") != null) {
            int startIndex = (Integer)selectRow.get("STARTINDEX");
            int numOfObjects = (Integer)selectRow.get("NUMOFOBJECTS");
            if (startIndex != 0 || numOfObjects >= 1) {
               range = new Range(startIndex, numOfObjects);
            }
         }

         Iterator selectTabItr = dataObject.getRows("SelectTable", selectRow);

         while (selectTabItr.hasNext()) {
            Row selectTabRow = (Row)selectTabItr.next();
            String tabAlias = (String)selectTabRow.get(2);
            if (!tabAlias.equals("<<EXPRESSION>>")) {
               tabRowsList.add(selectTabRow);
               Table table = Table.getTable((String)selectTabRow.get("TABLENAME"), (String)selectTabRow.get("TABLEALIAS"));
               if (!dataObject.containsTable("JoinTable")) {
                  if (select == null) {
                     select = new SelectQueryImpl(table);
                     if (range != null) {
                        select.setRange(range);
                     }
                  }

                  tabList.add(table);
               } else {
                  Iterator tempItr = dataObject.getRows("JoinTable", selectTabRow);
                  if (!tempItr.hasNext()) {
                     select = new SelectQueryImpl(table);
                     select.setRange(range);
                  }

                  tabList.add(table);
               }
            }
         }

         int tabsSize = tabRowsList.size();

         for (int i = 0; i < tabsSize; i++) {
            Row selectTab = (Row)tabRowsList.get(i);
            Table refTable = getTable((String)selectTab.get("TABLEALIAS"), tabList);
            if (dataObject.containsTable("JoinTable")) {
               Iterator joinItr = dataObject.getRows("JoinTable", selectTab);

               while (joinItr.hasNext()) {
                  Row joinTabRow = (Row)joinItr.next();
                  Table baseTable = getTable((String)joinTabRow.get("REFERENCEDTABLE"), tabList);
                  Join join = formJoin(dataObject, joinTabRow, baseTable, refTable, tabList);
                  Integer indexObj = (Integer)joinTabRow.get(5);
                  int index = 0;
                  if (indexObj != null) {
                     index = indexObj;
                  }

                  joins.add(new QueryUtil.SortedObject(index, join));
               }
            }
         }

         iterateSelectColumns(dataObject, selectCols, (Long)selectRow.get("QUERYID"));
         iterateSortColumns(dataObject, sortCols, (Long)selectRow.get("QUERYID"));
         selectCols = QueryUtil.SortedObject.getSortedListOfObjects(selectCols);
         sortCols = QueryUtil.SortedObject.getSortedListOfObjects(sortCols);
         joins = QueryUtil.SortedObject.getSortedListOfObjects(joins);
         addJoins(select, select.getTableList().get(0), joins);
         select.addSelectColumns(selectCols);
         addCriteria(dataObject, select, selectRow, tabList);
         Criteria crit = select.getCriteria();
         if (crit != null && AppResources.TRANSFORM_CRITERIA_VALUE_ON_PERSIST.equals("true")) {
            setTypeForCriteria(crit, tabList);
         }

         select.addSortColumns(sortCols);
         selectQueries.add(select);
      }

      if (selectQueries.size() == 0) {
         throw new DataAccessException("No SelectQuery present for this queryID");
      } else {
         return selectQueries.toArray(new SelectQuery[selectQueries.size()]);
      }
   }

   public static Map<Long, SelectQuery> getSelectQueryMapFromDO(DataObject dataObject) throws DataAccessException {
      Map<Long, SelectQuery> selectQueries = new HashMap<>();
      Iterator itr = dataObject.getRows("SelectQuery");

      while (itr.hasNext()) {
         SelectQuery select = null;
         List joins = new ArrayList();
         List<Table> tabList = new ArrayList<>();
         List<Row> tabRowsList = new ArrayList<>();
         List<Column> selectCols = new ArrayList<>();
         List<SortColumn> sortCols = new ArrayList<>();
         Row selectRow = (Row)itr.next();
         Range range = null;
         int startIndex = (Integer)selectRow.get(2);
         int numOfObjects = (Integer)selectRow.get(3);
         if (startIndex != 0 || numOfObjects >= 1) {
            range = new Range(startIndex, numOfObjects);
         }

         Iterator selectTabItr = dataObject.getRows("SelectTable", selectRow);

         while (selectTabItr.hasNext()) {
            Row selectTabRow = (Row)selectTabItr.next();
            String tabAlias = (String)selectTabRow.get(2);
            if (!tabAlias.equals("<<EXPRESSION>>")) {
               tabRowsList.add(selectTabRow);
               Table table = Table.getTable((String)selectTabRow.get(3), tabAlias);
               if (!dataObject.containsTable("JoinTable")) {
                  if (select == null) {
                     select = new SelectQueryImpl(table);
                     select.setRange(range);
                  }

                  tabList.add(table);
               } else {
                  Iterator tempItr = dataObject.getRows("JoinTable", selectTabRow);
                  if (!tempItr.hasNext()) {
                     select = new SelectQueryImpl(table);
                     select.setRange(range);
                  }

                  tabList.add(table);
               }
            }
         }

         int tabsSize = tabRowsList.size();

         for (int i = 0; i < tabsSize; i++) {
            Row selectTab = tabRowsList.get(i);
            Table refTable = getTable((String)selectTab.get(2), tabList);
            if (dataObject.containsTable("JoinTable")) {
               Iterator joinItr = dataObject.getRows("JoinTable", selectTab);

               while (joinItr.hasNext()) {
                  Row joinTabRow = (Row)joinItr.next();
                  Table baseTable = getTable((String)joinTabRow.get(3), tabList);
                  Join join = formJoin(dataObject, joinTabRow, baseTable, refTable, tabList);
                  Integer indexObj = (Integer)joinTabRow.get(5);
                  int index = 0;
                  if (indexObj != null) {
                     index = indexObj;
                  }

                  joins.add(new QueryUtil.SortedObject(index, join));
               }
            }
         }

         iterateSelectColumns(dataObject, selectCols, (Long)selectRow.get("QUERYID"));
         iterateSortColumns(dataObject, sortCols, (Long)selectRow.get("QUERYID"));
         selectCols = QueryUtil.SortedObject.getSortedListOfObjects(selectCols);
         sortCols = QueryUtil.SortedObject.getSortedListOfObjects(sortCols);
         joins = QueryUtil.SortedObject.getSortedListOfObjects(joins);
         addJoins(select, select.getTableList().get(0), joins);
         select.addSelectColumns(selectCols);
         addCriteria(dataObject, select, selectRow, tabList);
         select.addSortColumns(sortCols);
         selectQueries.put((Long)selectRow.get("QUERYID"), select);
      }

      return selectQueries;
   }

   public static void updateDOWithSelectQuery(DataObject dataObject, SelectQuery select, long queryID) throws Exception {
      Long objQueryID = new Long(queryID);
      Row row = new Row("SelectQuery");
      row.set(1, new Long(queryID));
      Row selectQueryRow = dataObject.getFirstRow("SelectQuery", row);
      List tableNames = PersonalityConfigurationUtil.getConstituentTables("SelectQuery");
      DataObject sqDO = dataObject.getDataObject(tableNames, row);
      Row selectRow = getSelectQueryRow(select);
      selectRow.set("QUERYID", objQueryID);
      DataObject dbo = DataAccess.constructDataObject();
      Row newRow = addSelectQueryWithQueryID(select, dbo, selectRow);
      dbo.addRow(newRow);
      DataObject diffDo = sqDO.diff(dbo);
      dataObject.merge(diffDo);
      if (getQueryCache() != null) {
         queryCache.invalidate(queryID);
      }

      if (getCacheRepo() != null) {
         String cacheKey = "SelectQueryObject_" + queryID;
         cacheRepository.removeCachedData(cacheKey);
      }
   }

   private static void deleteFromTable(DataObject dataObject, Row condition) throws DataAccessException {
      Iterator itr = dataObject.getRows("SelectTable", condition);

      while (itr.hasNext()) {
         Row row = (Row)itr.next();
         itr.remove();
      }
   }

   private static void deleteFromJoinTable(DataObject dataObject, Row condition) throws DataAccessException {
      Iterator itr = dataObject.getRows("JoinTable", condition);

      while (itr.hasNext()) {
         Row row = (Row)itr.next();
         deleteFromJoinColumns(dataObject, row);
      }

      dataObject.deleteRows("JoinTable", condition);
   }

   private static void deleteFromJoinColumns(DataObject dataObject, Row condition) throws DataAccessException {
      dataObject.deleteRows("JoinColumns", condition);
   }

   private static void deleteFromJoinCriteria(DataObject dataObject, Row condition) throws DataAccessException {
      Iterator itr = dataObject.getRows("JoinCriteria", condition);

      while (itr.hasNext()) {
         Row row = (Row)itr.next();
         dataObject.deleteRows("JoinRelCriteria", row);
      }

      dataObject.deleteRows("JoinCriteria", condition);
   }

   private static void deleteFromSelectColumn(DataObject dataObject, Row condition) throws DataAccessException {
      dataObject.deleteRows("SelectColumn", condition);
   }

   private static void deleteFromSortColumn(DataObject dataObject, Row condition) throws DataAccessException {
      dataObject.deleteRows("SortColumn", condition);
   }

   private static void deleteFromCriteria(DataObject dataObject, Row condition) throws DataAccessException {
      Iterator itr = dataObject.getRows("Criteria", condition);

      while (itr.hasNext()) {
         Row row = (Row)itr.next();
         deleteFromRelCriteria(dataObject, row);
      }

      dataObject.deleteRows("Criteria", condition);
   }

   private static void deleteFromRelCriteria(DataObject dataObject, Row condition) throws DataAccessException {
      dataObject.deleteRows("RelationalCriteria", condition);
   }

   private static void iterateSelectColumns(DataObject sqDO, List selectCols, Long queryID) throws DataAccessException {
      Iterator<Row> selectColItr = sqDO.getRows("SelectColumn", new Criteria(Column.getColumn("SelectColumn", "QUERYID"), queryID, 0));

      while (selectColItr.hasNext()) {
         Row selectRow = selectColItr.next();
         Integer indexObj = (Integer)selectRow.get(2);
         int index = 0;
         if (indexObj != null) {
            index = indexObj;
         }

         Row selColExprRow = sqDO.getRow("SelCol_Expression", selectRow);
         Column col = null;
         if (selColExprRow != null) {
            col = getColumn(sqDO, selColExprRow);
            String colAlias = (String)selectRow.get(3);
            if (colAlias != null) {
               col.setColumnAlias(colAlias);
            }
         } else {
            col = Column.getColumn((String)selectRow.get(5), (String)selectRow.get("COLUMNNAME"), (String)selectRow.get(3));
         }

         selectCols.add(new QueryUtil.SortedObject(index, col));
      }
   }

   private static Column getColumn(DataObject sqDO, Row rel_ExprRow) throws DataAccessException {
      OUT.log(Level.FINE, "Entering :: [{0}]", rel_ExprRow);
      Join join = new Join("Expression", rel_ExprRow.getTableName(), new String[]{"EXPRESSION_ID"}, new String[]{"EXPRESSION_ID"}, 2);
      Row exprRow = sqDO.getRow("Expression", rel_ExprRow, join);
      OUT.log(Level.FINE, "exprRow :: [{0}]", exprRow);
      Column retCol = getExpression(exprRow, sqDO);
      if (retCol == null) {
         throw new IllegalArgumentException("No expression defined for rel_ExprRow :: " + rel_ExprRow);
      } else {
         return retCol;
      }
   }

   private static Column getExpression(Row exprRow, DataObject sqDO) throws DataAccessException {
      Row operRow = sqDO.getRow("OperationParams", exprRow);
      Column c = null;
      if (operRow != null) {
         c = getOperation(exprRow, sqDO);
      } else {
         c = getFunction(exprRow, sqDO);
      }

      c.setType((Integer)exprRow.get("VALUE_TYPE"));
      return c;
   }

   private static Column getFunction(Row exprRow, DataObject sqDO) throws DataAccessException {
      String funcName = (String)exprRow.get(3);
      Iterator<Row> iterator = sqDO.getRows("FunctionParams", exprRow);
      if (!iterator.hasNext()) {
         return Column.createFunction(funcName);
      } else {
         List<Object> args = new ArrayList<>();

         while (iterator.hasNext()) {
            Row fpRow = iterator.next();
            int valueType = (Integer)fpRow.get(4);
            args.add(getValueAsObject(fpRow, "PARAM_VALUE", valueType, sqDO));
         }

         return Column.createFunction(funcName, args.toArray());
      }
   }

   private static Column getOperation(Row exprRow, DataObject sqDO) throws DataAccessException {
      Operation.operationType operationType = Operation.getOperationFor((String)exprRow.get(3));
      Row operParamsRow = sqDO.getRow("OperationParams", exprRow);
      int lValueType = (Integer)operParamsRow.get(3);
      int rValueType = (Integer)operParamsRow.get(5);
      Column lValue = (Column)getValueAsObject(operParamsRow, "LVALUE", lValueType, sqDO);
      Object rValue = getValueAsObject(operParamsRow, "RVALUE", rValueType, sqDO);
      return Column.createOperation(operationType, lValue, rValue);
   }

   private static Object getValueAsObject(Row row, String valColName, int type, DataObject sqDO) throws DataAccessException {
      String value = (String)row.get(valColName);
      switch (type) {
         case -9999:
            Row r = new Row("Expression");
            r.set(1, Long.parseLong(value));
            return getExpression(sqDO.getRow("Expression", r), sqDO);
         case -9998:
            String[] s = value.split("\\.");
            return Column.getColumn(s[0], s[1], s[2]);
         case -9997:
            String lr = sqDO.getRow("Criteria").get("LOGICALREPRESENTATION").toString();
            char[] delimArray = new char[lr.length()];
            int k = 0;
            int i = 0;

            for (; i < lr.length(); i++) {
               if (lr.charAt(i) == '&' || lr.charAt(i) == '|') {
                  delimArray[k++] = lr.charAt(i);
               }
            }

            k = 0;
            Object obj = null;
            Iterator itr = sqDO.getRows("RelationalCriteria");
            Row rcRow = (Row)itr.next();
            String criValue = rcRow.get("VALUE").toString();
            String tableName = rcRow.get("TABLEALIAS").toString();
            String colName = rcRow.get("COLUMNNAME").toString();
            int comparator = (Integer)rcRow.get("COMPARATOR");
            String dataType = (String)rcRow.get("VALUE_DATATYPE");

            try {
               obj = getObject(criValue, comparator, dataType);
            } catch (Exception var21) {
            }

            Criteria cri = new Criteria(Column.getColumn(tableName, colName), obj, comparator);

            while (itr.hasNext()) {
               rcRow = (Row)itr.next();
               criValue = rcRow.get("VALUE").toString();
               tableName = rcRow.get("TABLEALIAS").toString();
               colName = rcRow.get("COLUMNNAME").toString();
               comparator = (Integer)rcRow.get("COMPARATOR");
               dataType = (String)rcRow.get("VALUE_DATATYPE");

               try {
                  Object var24 = getObject(criValue, comparator, dataType);
                  if (delimArray[k++] == '&') {
                     cri = cri.and(Column.getColumn(tableName, colName), var24, comparator);
                  } else {
                     cri = cri.or(Column.getColumn(tableName, colName), var24, comparator);
                  }
               } catch (Exception var20) {
               }
            }

            return cri;
         case -9996:
            return new Function.ReservedParameter(value);
         case -5:
            return Long.parseLong(value);
         case 1:
            return value;
         case 3:
            return new BigDecimal(value);
         case 4:
            return Integer.parseInt(value);
         case 6:
            return Float.parseFloat(value);
         case 8:
            return Double.parseDouble(value);
         case 16:
            return Boolean.parseBoolean(value);
         case 91:
         case 92:
         case 93:
            return null;
         default:
            throw new IllegalArgumentException("Unknown type received [" + type + "] for getValueAsObject method for column [" + valColName + "]");
      }
   }

   private static void iterateSortColumns(DataObject sqDO, List sortCols, Long queryID) throws DataAccessException {
      Iterator sortColItr = sqDO.getRows("SortColumn", new Criteria(Column.getColumn("SortColumn", "QUERYID"), queryID, 0));

      while (sortColItr.hasNext()) {
         Row sortRow = (Row)sortColItr.next();
         Row sortToExpr_RelRow = sqDO.getRow("SortCol_Expression", sortRow);
         String sortColumnAlias = (String)sortRow.get(5);
         String sortColumnName = (String)sortRow.get(4);
         String sortTableAlias = (String)sortRow.get(2);
         boolean sortOrder = (Boolean)sortRow.get(6);
         Boolean isNullsFirst = (Boolean)sortRow.get(7);
         Column col = null;
         if (sortToExpr_RelRow == null) {
            col = Column.getColumn(sortTableAlias, sortColumnName, sortColumnAlias);
         } else {
            col = getColumn(sqDO, sortToExpr_RelRow);
            col.setColumnAlias(sortColumnAlias);
         }

         SortColumn sortcol = new SortColumn(col, sortOrder, false, isNullsFirst);
         Integer indexObj = (Integer)sortRow.get(3);
         int index = 0;
         if (indexObj != null) {
            index = indexObj;
         }

         sortCols.add(new QueryUtil.SortedObject(index, sortcol));
      }
   }

   private static void addCriteria(DataObject dataObject, SelectQuery select, Row selectRow, List<Table> tableList) throws DataAccessException {
      Iterator critItr = dataObject.getRows("Criteria", selectRow);

      while (critItr.hasNext()) {
         Row critRow = (Row)critItr.next();
         if (!(Boolean)critRow.get("IS_EXPRESSION_PARAM")) {
            Criteria crit = formCriteria(dataObject, critRow, dataObject.getRows("RelationalCriteria", critRow), tableList);
            if (crit != null) {
               select.setCriteria(crit);
            }
         }
      }
   }

   public static Criteria formCriteria(DataObject criteriaDO, List<Table> tableList) throws DataAccessException {
      Row critRow = criteriaDO.getRow("Criteria");
      Iterator relCritItr = criteriaDO.getRows("RelationalCriteria", critRow);
      return formCriteria(critRow, relCritItr, tableList);
   }

   public static Criteria formCriteria(Row critRow, Iterator relCritItr, List<Table> tableList) throws DataAccessException {
      return formCriteria(null, critRow, relCritItr, tableList);
   }

   public static Criteria formCriteria(DataObject selectQueryDO, Row critRow, Iterator relCritItr, List<Table> tableList) throws DataAccessException {
      String logicalRep = (String)critRow.get("LOGICALREPRESENTATION");
      if (logicalRep == null) {
         return null;
      } else {
         StringTokenizer tok = new StringTokenizer(logicalRep, "()&|", false);
         long[] mainRelCriIDs = new long[tok.countTokens()];
         int index = 0;

         while (tok.hasMoreTokens()) {
            mainRelCriIDs[index++] = new Long(tok.nextToken());
         }

         tok = new StringTokenizer(logicalRep, "()&|", true);
         List relCritList = new ArrayList();

         while (relCritItr.hasNext()) {
            Row relCritRow = (Row)relCritItr.next();
            relCritList.add(relCritRow);
         }

         return formCriteria(selectQueryDO, tok, relCritList, mainRelCriIDs);
      }
   }

   private static Criteria formCriteria(DataObject selectQueryDO, StringTokenizer tok, List relCritList, long[] mainRelCriIDs) throws DataAccessException {
      if (!tok.hasMoreTokens()) {
         return null;
      } else {
         String firstTok = tok.nextToken();
         if (!firstTok.equals("(")) {
            return getCriteria(selectQueryDO, firstTok, relCritList, mainRelCriIDs);
         } else {
            Criteria leftCriteria = formCriteria(selectQueryDO, tok, relCritList, mainRelCriIDs);
            String operator = tok.nextToken();
            Criteria rightCriteria = formCriteria(selectQueryDO, tok, relCritList, mainRelCriIDs);
            String lastTok = tok.nextToken();
            return operator.equals("&") ? leftCriteria.and(rightCriteria) : leftCriteria.or(rightCriteria);
         }
      }
   }

   public static Object getObject(Object value, int comparator, String dataType) throws Exception {
      if (value == null) {
         return null;
      } else if (value instanceof Column) {
         return value;
      } else if (dataType != null && dataType.equals("DERIVED_COLUMN")) {
         return value;
      } else if (value.equals("preparedstatement:{?}")) {
         return QueryConstants.PREPARED_STMT_CONST;
      } else {
         String strValue = (String)value;
         if (strValue.matches(".*\\$\\{.+}.*")) {
            return value;
         } else {
            Object origValues = null;
            if (comparator == 8 || comparator == 9) {
               String delimiter = null;
               if (value.toString().startsWith("(") && value.toString().endsWith(")")) {
                  String str = (String)value;
                  str = str.substring(1, str.length() - 1);
                  StringTokenizer tok = new StringTokenizer(str, ",");
                  String[] vals = new String[tok.countTokens()];
                  int i = 0;

                  while (tok.hasMoreTokens()) {
                     vals[i++] = tok.nextToken();
                  }

                  value = vals;
               } else if (value.toString().startsWith(DELIMITERS_FOR_IN[0])
                  || value.toString().startsWith(DELIMITERS_FOR_IN[1])
                  || value.toString().startsWith(DELIMITERS_FOR_IN[2])
                  || value.toString().startsWith(DELIMITERS_FOR_IN[3])
                  || value.toString().startsWith(DELIMITERS_FOR_IN[4])) {
                  delimiter = value.toString().substring(0, 4);
                  value = value.toString().substring(4).split(delimiter);
               } else if (value.toString().startsWith("::")) {
                  delimiter = value.toString().substring(0, 2);
                  value = value.toString().substring(2).split(delimiter);
               } else {
                  value = value.toString().split("::");
               }

               origValues = getArray((String[])value, dataType);
            } else if (comparator != 14 && comparator != 15) {
               if (dataType != null && dataType.equals("COLUMN")) {
                  String newValue = (String)value;
                  int index = newValue.indexOf(46);
                  return new Column(newValue.substring(0, index), newValue.substring(index + 1));
               }

               if (dataType == null) {
                  return (String)value;
               }

               try {
                  origValues = (String)value;
                  origValues = XmlDoUtil.convert((String)value, dataType);
               } catch (Exception var10) {
               }
            } else {
               value = value.toString().split(" :&: ");
               origValues = getArray((String[])value, dataType);
            }

            return origValues;
         }
      }
   }

   public static Object getArray(String[] values, String dataType) throws Exception {
      if (dataType == null) {
         return values;
      } else if (!dataType.equals("COLUMN")) {
         return MetaDataUtil.convertArray(values, dataType);
      } else {
         Column[] temp = new Column[values.length];

         for (int i = 0; i < values.length; i++) {
            String newValue = values[i];
            int index = newValue.indexOf(46);
            Column column = Column.getColumn(newValue.substring(0, index), newValue.substring(index + 1));
            temp[i] = column;
         }

         return temp;
      }
   }

   private static void checkNullExistsForPrimitive(String[] values, String dataType) {
      for (String value : values) {
         if (value == null) {
            OUT.log(Level.WARNING, "Cant provide null as value for primitive datatype {0}. Set transform.criteria.value.on.persist as [true]", dataType);
            throw new IllegalArgumentException("Cant provide null as value for primitive datatype");
         }
      }
   }

   private static Criteria getCriteria(DataObject selectQueryDO, String singleCriteria, List relCritList, long[] mainRelCriIDs) throws DataAccessException {
      long rcID = Long.parseLong(singleCriteria);
      StringBuilder sb = new StringBuilder();
      int relCritSize = relCritList.size();

      for (int i = 0; i < relCritSize; i++) {
         Row relCrit = (Row)relCritList.get((int)rcID - 1);
         String tableAlias = null;
         String columnName = null;
         if ((Long)relCrit.get("RELATIONALCRITERIAID") == rcID) {
            Column criCol = null;
            String relCri_ExprTableName = relCrit.getTableName().equals("RelationalCriteria") ? "RelCri_Expression" : "JoinRelCri_Expression";
            Row relCri_ExprRow = selectQueryDO.getRow(relCri_ExprTableName, relCrit);
            if (relCri_ExprRow != null) {
               criCol = getColumn(selectQueryDO, relCri_ExprRow);
            } else {
               tableAlias = (String)relCrit.get("TABLEALIAS");
               columnName = (String)relCrit.get("COLUMNNAME");
               criCol = Column.getColumn(tableAlias, columnName);
            }

            int comparator = (Integer)relCrit.get("COMPARATOR");
            Object value = relCrit.get("VALUE");
            if (null != value) {
               String strValue = value.toString();
               if (strValue.startsWith("column:{") && strValue.endsWith("}")) {
                  String tableName = strValue.substring(strValue.indexOf(123) + 1, strValue.indexOf(46));
                  columnName = strValue.substring(strValue.indexOf(46) + 1, strValue.indexOf(125));
                  Column colValue = Column.getColumn(tableName, columnName);
                  value = colValue;
               }
            }

            String dataType = (String)relCrit.get("VALUE_DATATYPE");
            Row selTableRow = selectQueryDO.getRow("SelectTable", relCrit);
            String tableName = (String)selTableRow.get("TABLENAME");
            if (criCol.getType() == 1111
               && dataType != null
               && !dataType.equals("DERIVED_COLUMN")
               && !(value instanceof Column)
               && !dataType.equalsIgnoreCase("Column")) {
               criCol.setType(MetaDataUtil.getJavaSQLType(dataType.trim()));
            } else if (dataType == null && value != null && !value.toString().matches(".*\\$\\{.+}.*")) {
               try {
                  if (selectQueryDO == null) {
                     return new Criteria(Column.getColumn(tableAlias, columnName), value, comparator, (Boolean)relCrit.get("CASESENSITIVE"));
                  }

                  if (selTableRow == null && relCri_ExprRow == null) {
                     if (comparator != 8 && comparator != 9 && comparator != 14 && comparator != 15) {
                        return new Criteria(criCol, value, comparator, (Boolean)relCrit.get("CASESENSITIVE"));
                     }

                     throw new DataAccessException(
                        "Not found suitable SelectTable Row, while converting criteriaValue to corresponding dataType for criteria using IN & BETWEEN operators."
                     );
                  }

                  if (selTableRow == null) {
                     return new Criteria(criCol, value, comparator, (Boolean)relCrit.get("CASESENSITIVE"));
                  }

                  ColumnDefinition colDef = null;

                  try {
                     colDef = MetaDataUtil.getTableDefinitionByName(tableName).getColumnDefinitionByName(columnName);
                  } catch (MetaDataException var24) {
                     throw new DataAccessException("Cannot able to find suitable tableDefinition for tableAlias [" + tableAlias + "]");
                  }

                  dataType = colDef.getDataType();
                  criCol.setType(DataTypeUtil.getJavaSQLType(dataType.trim()));
               } catch (Exception var25) {
                  OUT.warning(var25.getMessage());
                  OUT.warning("Unable to resolve datatype for [" + tableAlias + "." + columnName + "]. Hence returning the string value.");
               }
            }

            if ((comparator == 8 || comparator == 9) && !value.toString().startsWith("(")) {
               int pos = Arrays.binarySearch(mainRelCriIDs, rcID);
               long nextRCID = pos == mainRelCriIDs.length - 1 ? -1L : mainRelCriIDs[pos + 1];
               sb.append(value != null ? value.toString().trim() : null);

               for (int index = (int)rcID; nextRCID == -1L ? index < relCritList.size() : index < nextRCID - 1L; index++) {
                  relCrit = (Row)relCritList.get(index);
                  value = (String)relCrit.get("VALUE");
                  if (value != null) {
                     sb.append(value.toString().trim());
                  }
               }
            }

            Object origValues = null;

            try {
               if (sb.length() == 0 && value == null) {
                  origValues = getObject(null, comparator, dataType);
               } else if (sb.length() == 0 && value != null) {
                  origValues = getObject(value, comparator, dataType);
               } else if (sb.length() != 0 && value != null) {
                  origValues = getObject(sb.toString(), comparator, dataType);
               }
            } catch (Exception var26) {
               throw new DataAccessException(var26);
            }

            Criteria retCriteria = null;
            if (criCol.getType() != 16 || value == null || comparator != 2 && comparator != 3) {
               retCriteria = new Criteria(criCol, origValues, comparator, (Boolean)relCrit.get("CASESENSITIVE"));
            } else {
               retCriteria = new Criteria(criCol, removeWildCardCharacters(value.toString()), comparator, (Boolean)relCrit.get("CASESENSITIVE"));
            }

            if (criCol.getTableAlias() != null && !(origValues instanceof Column)) {
               List<Table> tableList = new ArrayList<>();
               tableList.add(Table.getTable(tableName, tableAlias));
               if (AppResources.TRANSFORM_CRITERIA_VALUE_ON_PERSIST.equals("true")) {
                  setTypeForCriteria(retCriteria, tableList);
               }
            }

            return retCriteria;
         }
      }

      return null;
   }

   private static String removeWildCardCharacters(String valueStr) {
      valueStr = valueStr.replaceAll("\\*", "");
      return valueStr.replaceAll("\\?", "");
   }

   private static void addJoins(SelectQuery select, Table table, List joins) {
      int joinsSize = joins.size();

      for (int i = 0; i < joinsSize; i++) {
         Join join = (Join)joins.get(i);
         if (join.getBaseTableAlias().equals(table.getTableAlias())) {
            select.addJoin(join);
            addJoins(select, Table.getTable(join.getReferencedTableName(), join.getReferencedTableAlias()), joins);
         }
      }
   }

   private static Join formJoin(DataObject dataObject, Row joinTabRow, Table baseTable, Table refTable, List<Table> tableList) throws DataAccessException {
      List baseTableCols = new ArrayList();
      List refTableColumns = new ArrayList();
      Row critRow = dataObject.getRow("JoinCriteria", new Criteria(Column.getColumn("JoinCriteria", "QUERYID"), joinTabRow.get("QUERYID"), 0));
      if (critRow != null && critRow.get("TABLEALIAS") != null) {
         Criteria cri = new Criteria(Column.getColumn("JoinCriteria", "QUERYID"), joinTabRow.get("QUERYID"), 0);
         cri = cri.and(new Criteria(Column.getColumn("JoinCriteria", "TABLEALIAS"), joinTabRow.get("TABLEALIAS"), 0));
         critRow = dataObject.getRow("JoinCriteria", cri);
      }

      Iterator joinColIterator = dataObject.getRows("JoinColumns", joinTabRow);
      if (!joinColIterator.hasNext()) {
         if (critRow != null) {
            Criteria criteria = formCriteria(dataObject, critRow, dataObject.getRows("JoinRelCriteria", critRow), tableList);
            if (criteria != null) {
               return new Join(baseTable, refTable, criteria, (Integer)joinTabRow.get("JOINTYPE"));
            }
         }

         return null;
      } else {
         while (joinColIterator.hasNext()) {
            Row joinCol = (Row)joinColIterator.next();
            baseTableCols.add(joinCol.get("BASETABLECOLUMN"));
            refTableColumns.add(joinCol.get("REFERENCEDTABLECOLUMN"));
         }

         return new Join(
            baseTable,
            refTable,
            baseTableCols.toArray(new String[baseTableCols.size()]),
            refTableColumns.toArray(new String[refTableColumns.size()]),
            (Integer)joinTabRow.get("JOINTYPE")
         );
      }
   }

   private static Row getSelectQueryRow(SelectQuery select) throws DataAccessException {
      int startIndex = 0;
      int numOfObjects = 0;
      Range range = select.getRange();
      if (range != null) {
         startIndex = range.getStartIndex();
         numOfObjects = range.getNumberOfObjects();
      }

      Row row = new Row("SelectQuery");
      row.set("STARTINDEX", new Integer(startIndex));
      row.set("NUMOFOBJECTS", new Integer(numOfObjects));
      return row;
   }

   private static void addSelectTables(DataObject dataObject, List tables, Row selectRow) throws DataAccessException {
      int tabSize = tables.size();

      for (int i = 0; i < tabSize; i++) {
         Table table = (Table)tables.get(i);
         Row row = new Row("SelectTable");
         row.set("QUERYID", selectRow.get("QUERYID"));
         row.set("TABLEALIAS", table.getTableAlias());
         row.set("TABLENAME", table.getTableName());
         dataObject.addRow(row);
      }
   }

   private static void addJoinRows(DataObject dataObject, List joins, Row selectRow) throws DataAccessException {
      int joinSize = joins.size();
      Object queryID = selectRow.get("QUERYID");

      for (int i = 0; i < joinSize; i++) {
         Join join = (Join)joins.get(i);
         Row joinTabRow = new Row("JoinTable");
         joinTabRow.set("QUERYID", queryID);
         joinTabRow.set("TABLEALIAS", join.getReferencedTableAlias());
         joinTabRow.set("REFERENCEDTABLE", join.getBaseTableAlias());
         joinTabRow.set("JOINTYPE", new Integer(join.getJoinType()));
         joinTabRow.set(5, i + 1);
         dataObject.addRow(joinTabRow);
         Criteria joinCriteria = join.getCriteria();
         if (joinCriteria != null) {
            addCriteriaRows(dataObject, joinCriteria, queryID, join.getReferencedTableAlias(), "JoinCriteria", "JoinRelCriteria", QueryUtil.CriteriaType.WHERE);
         } else {
            int joinColsLength = join.getNumberOfColumns();

            for (int j = 0; j < joinColsLength; j++) {
               Row joinColRow = new Row("JoinColumns");
               joinColRow.set("QUERYID", queryID);
               joinColRow.set("BASETABLECOLUMN", join.getBaseTableColumn(j));
               joinColRow.set("REFERENCEDTABLECOLUMN", join.getReferencedTableColumn(j));
               joinColRow.set("TABLEALIAS", join.getReferencedTableAlias());
               dataObject.addRow(joinColRow);
            }
         }
      }
   }

   private static List<Row> addSelectColRows(DataObject dataObject, List<Column> selectCols, Row selectRow) throws DataAccessException {
      List<Row> addedSelColRows = new ArrayList<>();
      int index = 1;

      for (Column col : selectCols) {
         addedSelColRows.add(addSelectColRow(dataObject, col, selectRow, index++));
      }

      return addedSelColRows;
   }

   private static Row addSelectColRow(DataObject dataObject, Column selectCol, Row selectQueryRow, int columnIndex) throws DataAccessException {
      if (selectCol instanceof DerivedColumn) {
         throw new UnsupportedOperationException("SelectQuery containing DerivedColumn as a SelectColumn cannot be stored in the DB :: [" + selectCol + "]");
      } else {
         Row row = new Row("SelectColumn");
         row.set(1, selectQueryRow.get("QUERYID"));
         row.set(3, selectCol.getColumnAlias());
         row.set(2, columnIndex);
         if (selectCol instanceof Function || selectCol instanceof Operation) {
            addSelectTableRow(dataObject, selectQueryRow.get("QUERYID"));
            row.set(5, "<<EXPRESSION>>");
            dataObject.addRow(row);
            Object exprID = null;
            if (selectCol instanceof Function) {
               exprID = addFuncParamRows((Function)selectCol, dataObject, null);
            } else {
               exprID = addOperParamRows((Operation)selectCol, dataObject, null);
            }

            if (selectCol.getColumnAlias() != null) {
               row.set(3, selectCol.getColumnAlias());
            }

            Row selColExprRow = new Row("SelCol_Expression");
            selColExprRow.set(1, selectQueryRow.get(1));
            selColExprRow.set("COLUMNINDEX", columnIndex);
            selColExprRow.set(2, "<<EXPRESSION>>");
            selColExprRow.set(4, exprID);
            dataObject.addRow(selColExprRow);
         } else if (selectCol instanceof Column) {
            row.set(4, selectCol.getColumnName());
            row.set(5, selectCol.getTableAlias());
            dataObject.addRow(row);
         }

         return row;
      }
   }

   private static void addSortColRows(DataObject dataObject, List sortCols, Row selectRow) throws DataAccessException {
      int sortSize = sortCols.size();

      for (int i = 0; i < sortSize; i++) {
         SortColumn sortCol = (SortColumn)sortCols.get(i);
         if (sortCol == SortColumn.NULL_COLUMN) {
            throw new IllegalArgumentException("SelectQuery with NULL_COLUMN as sortColumn cannot be processed.");
         }

         Row row = new Row("SortColumn");
         row.set("QUERYID", selectRow.get("QUERYID"));
         row.set("COLUMNNAME", sortCol.getColumnName());
         row.set("COLUMNALIAS", sortCol.getColumnAlias());
         row.set("ASCENDING_ORDER", sortCol.isAscending());
         row.set("SORTINDEX", new Integer(i));
         row.set("TABLEALIAS", sortCol.getTableAlias());
         row.set("ISNULLSFIRST", sortCol.isNullsFirst());
         Column col = sortCol.getColumn();
         if (!(col instanceof Function) && !(col instanceof Operation)) {
            row.set(2, sortCol.getTableAlias());
            row.set(4, sortCol.getColumnName());
            dataObject.addRow(row);
         } else {
            addSelectTableRow(dataObject, selectRow.get("QUERYID"));
            row.set(2, "<<EXPRESSION>>");
            dataObject.addRow(row);
            Object exprID = null;
            if (col instanceof Function) {
               exprID = addFuncParamRows((Function)col, dataObject, null);
            } else {
               exprID = addOperParamRows((Operation)col, dataObject, null);
            }

            Row sortCol_ExprRow = new Row("SortCol_Expression");
            sortCol_ExprRow.set("QUERYID", selectRow.get("QUERYID"));
            sortCol_ExprRow.set(2, "<<EXPRESSION>>");
            sortCol_ExprRow.set(3, i);
            sortCol_ExprRow.set(4, exprID);
            dataObject.addRow(sortCol_ExprRow);
         }
      }
   }

   public static void fillSQDOWithCriteria(DataObject dataObject, Criteria criteria) throws DataAccessException {
      fillSQDOWithCriteria(dataObject, criteria, QueryUtil.CriteriaType.WHERE);
   }

   private static void fillSQDOWithCriteria(DataObject dataObject, Criteria criteria, QueryUtil.CriteriaType criteriaType) throws DataAccessException {
      int startIndex = 0;
      int numOfObjects = 0;
      if (dataObject.isEmpty() || dataObject.getRow("SelectQuery") == null) {
         Row row = new Row("SelectQuery");
         row.set("STARTINDEX", new Integer(startIndex));
         row.set("NUMOFOBJECTS", new Integer(numOfObjects));
         dataObject.addRow(row);
      }

      Row selectQueryRow = dataObject.getRow("SelectQuery");
      addCriteriaRows(dataObject, criteria, selectQueryRow, criteriaType);
   }

   private static void addCriteriaRows(DataObject dataObject, Criteria criteria, Row selectRow, QueryUtil.CriteriaType criteriaType) throws DataAccessException {
      addCriteriaRows(dataObject, criteria, selectRow.get("QUERYID"), null, "Criteria", "RelationalCriteria", criteriaType);
   }

   public static Object addCriteriaRows(DataObject dataObject, Criteria criteria, Object queryID, String criteriaTableName, String relCriteriaTableName) throws DataAccessException {
      return addCriteriaRows(dataObject, criteria, queryID, null, criteriaTableName, relCriteriaTableName, QueryUtil.CriteriaType.WHERE);
   }

   public static Object addCriteriaRows(
      DataObject dataObject,
      Criteria criteria,
      Object queryID,
      String referencedTableAlias,
      String criteriaTableName,
      String relCriteriaTableName,
      QueryUtil.CriteriaType criteriaType
   ) throws DataAccessException {
      List relCriteriaList = new ArrayList();
      List criteriaList = new ArrayList();
      Row critRow = new Row(criteriaTableName);
      if (queryID != null) {
         critRow.set("QUERYID", queryID);
      }

      critRow.set(
         "LOGICALREPRESENTATION", getLogicalRepresentationAndFillRelCriRows(dataObject, criteria, criteriaList, relCriteriaList, critRow, relCriteriaTableName)
      );
      if (criteriaTableName.equals("JoinCriteria")) {
         critRow.set("TABLEALIAS", referencedTableAlias);
      }

      if (criteriaType == QueryUtil.CriteriaType.EXPRESSION_PARAM) {
         critRow.set("IS_EXPRESSION_PARAM", true);
      }

      dataObject.addRow(critRow);

      for (int i = 0; i < criteriaList.size(); i++) {
         criteria = (Criteria)criteriaList.get(i);
      }

      int relCritSize = relCriteriaList.size();

      for (int i = 0; i < relCritSize; i++) {
         Row row = (Row)relCriteriaList.get(i);
         dataObject.addRow(row);
      }

      return critRow.get("CRITERIAID");
   }

   private static Object addFuncParamRows(Function col, DataObject dataObject, Object rootExprID) throws DataAccessException {
      Row exprRow = new Row("Expression");
      exprRow.set(3, col.getFunctionName());
      dataObject.addRow(exprRow);
      Object exprID = exprRow.get(1);
      if (rootExprID == null) {
         rootExprID = exprID;
      }

      exprRow.set(2, rootExprID);
      exprRow.set("VALUE_TYPE", col.getType());
      Row funcParamsRow = null;
      int index = 0;
      Object[] funcArgs = col.getFunctionArguments();

      for (Object arg : funcArgs) {
         funcParamsRow = new Row("FunctionParams");
         funcParamsRow.set(1, exprID);
         funcParamsRow.set(2, index++);
         if (arg instanceof Function) {
            Object functionID = addFuncParamRows((Function)arg, dataObject, rootExprID);
            funcParamsRow.set(3, functionID);
            funcParamsRow.set(4, -9999);
         } else if (arg instanceof Operation) {
            Object operationID = addOperParamRows((Operation)arg, dataObject, rootExprID);
            funcParamsRow.set(3, operationID);
            funcParamsRow.set(4, -9999);
         } else if (arg instanceof Column) {
            Column c = (Column)arg;
            if (c.getFunction() == 0) {
               funcParamsRow.set(3, c.getTableAlias() + "." + c.getColumnName() + "." + c.getColumnAlias());
            } else {
               funcParamsRow.set(3, c.getColumnAlias());
            }

            funcParamsRow.set(4, -9998);
         } else if (arg instanceof Criteria) {
            Criteria cri = (Criteria)arg;
            if (cri.getColumn() instanceof Function || cri.getColumn() instanceof Operation) {
               throw new UnsupportedOperationException("Nested Function/Operation cannot be stored in the DB :: [" + arg + "]");
            }

            fillSQDOWithCriteria(dataObject, cri, QueryUtil.CriteriaType.EXPRESSION_PARAM);
            funcParamsRow.set(3, dataObject.getRow("Criteria").get("CRITERIAID"));
            funcParamsRow.set(4, -9997);
         } else if (arg instanceof Function.ReservedParameter) {
            Function.ReservedParameter reservedParam = (Function.ReservedParameter)arg;
            funcParamsRow.set(3, reservedParam.getParamValue());
            funcParamsRow.set(4, -9996);
         } else {
            setValueAndTypeInRow(funcParamsRow, "PARAM_VALUE", "VALUE_TYPE", arg);
         }

         dataObject.addRow(funcParamsRow);
      }

      return exprID;
   }

   private static Object addOperParamRows(Operation col, DataObject dataObject, Object rootExprID) throws DataAccessException {
      Row exprRow = new Row("Expression");
      exprRow.set(3, col.getOperation().toString().trim());
      dataObject.addRow(exprRow);
      Object exprID = exprRow.get(1);
      if (rootExprID == null) {
         rootExprID = exprID;
      }

      exprRow.set(2, rootExprID);
      exprRow.set("VALUE_TYPE", col.getType());
      Row operParamsRow = new Row("OperationParams");
      operParamsRow.set(1, exprID);
      Object lhsArg = col.getLHSArgument();
      Object rhsArg = col.getRHSArgument();
      if (lhsArg instanceof Function) {
         Object functionID = addFuncParamRows((Function)lhsArg, dataObject, rootExprID);
         operParamsRow.set(2, functionID);
         operParamsRow.set(3, -9999);
      } else if (lhsArg instanceof Operation) {
         Object operationID = addOperParamRows((Operation)lhsArg, dataObject, rootExprID);
         operParamsRow.set(2, operationID);
         operParamsRow.set(3, -9999);
      } else if (lhsArg instanceof Column) {
         Column lhsCol = (Column)lhsArg;
         if (lhsCol.getFunction() == 0) {
            operParamsRow.set(2, lhsCol.getTableAlias() + "." + lhsCol.getColumnName() + "." + lhsCol.getColumnAlias());
         } else {
            operParamsRow.set(2, lhsCol.getColumnAlias());
         }

         operParamsRow.set(3, -9998);
      }

      if (rhsArg instanceof Function) {
         Object functionID = addFuncParamRows((Function)rhsArg, dataObject, rootExprID);
         operParamsRow.set(4, functionID);
         operParamsRow.set(5, -9999);
      } else if (rhsArg instanceof Operation) {
         Object operationID = addOperParamRows((Operation)rhsArg, dataObject, rootExprID);
         operParamsRow.set(4, operationID);
         operParamsRow.set(5, -9999);
      } else if (rhsArg instanceof Column) {
         Column c = (Column)rhsArg;
         if (c.getFunction() == 0) {
            operParamsRow.set(4, c.getTableAlias() + "." + c.getColumnName() + "." + c.getColumnAlias());
         } else {
            operParamsRow.set(4, c.getColumnAlias());
         }

         operParamsRow.set(5, -9998);
      } else {
         setValueAndTypeInRow(operParamsRow, "RVALUE", "RVALUE_TYPE", rhsArg);
      }

      dataObject.addRow(operParamsRow);
      return exprID;
   }

   private static void setValueAndTypeInRow(Row row, String valueColName, String typeColName, Object arg) {
      if (arg instanceof String) {
         row.set(valueColName, arg);
         row.set(typeColName, 1);
      } else if (arg instanceof Long) {
         row.set(valueColName, arg);
         row.set(typeColName, -5);
      } else if (arg instanceof Integer) {
         row.set(valueColName, arg.toString());
         row.set(typeColName, 4);
      } else if (arg instanceof Double) {
         row.set(valueColName, arg.toString());
         row.set(typeColName, 8);
      } else if (arg instanceof BigDecimal) {
         row.set(valueColName, arg.toString());
         row.set(typeColName, 3);
      } else if (arg instanceof Boolean) {
         row.set(valueColName, arg.toString());
         row.set(typeColName, 16);
      } else if (arg instanceof Float) {
         row.set(valueColName, arg.toString());
         row.set(typeColName, 6);
      } else if (arg instanceof Date) {
         row.set(valueColName, arg);
         row.set(typeColName, 91);
      } else if (arg instanceof Timestamp) {
         row.set(valueColName, arg);
         row.set(typeColName, 93);
      } else {
         if (!(arg instanceof Time)) {
            if (arg instanceof Utf8mb4String) {
               throw new UnsupportedOperationException("SelectQuery containing Utf8mb4String cannot be persisted in DB.");
            }

            throw new IllegalArgumentException("The type of the argument [" + arg + "] set in the function parameters is unknown.");
         }

         row.set(valueColName, arg);
         row.set(typeColName, 92);
      }
   }

   private static void addSelectTableRow(DataObject dataObject, Object queryID) throws DataAccessException {
      Row row = new Row("SelectTable");
      row.set(1, queryID);
      row.set(2, "<<EXPRESSION>>");
      row.set(3, "<<EXPRESSION>>");
      if (dataObject.getRow("SelectTable", row) == null) {
         dataObject.addRow(row);
      }
   }

   public static String getString(Object value, int comparator) {
      if (value == null) {
         return null;
      } else {
         if (value instanceof Column && (!(value instanceof Function) || value instanceof Operation)) {
            value = "column:{" + ((Column)value).getTableAlias() + "." + ((Column)value).getColumnName() + "}";
         }

         if (comparator == 8 || comparator == 9) {
            String pattern = "::";
            if (value instanceof Object[]) {
               value = getString((Object[])value, pattern);
            } else if (value instanceof int[]) {
               value = getString((int[])value, pattern);
            } else if (value instanceof long[]) {
               value = getString((long[])value, pattern);
            } else if (value instanceof double[]) {
               value = getString((double[])value, pattern);
            } else if (value instanceof float[]) {
               value = getString((float[])value, pattern);
            }
         } else if (comparator == 14 || comparator == 15) {
            String pattern = " :&: ";
            if (value instanceof Object[]) {
               value = getString((Object[])value, pattern);
            } else if (value instanceof int[]) {
               value = getString((int[])value, pattern);
            } else if (value instanceof long[]) {
               value = getString((long[])value, pattern);
            } else if (value instanceof double[]) {
               value = getString((double[])value, pattern);
            } else if (value instanceof float[]) {
               value = getString((float[])value, pattern);
            }
         }

         return value.toString();
      }
   }

   private static String getString(Object[] value, String pattern) {
      StringBuffer buff = new StringBuffer(value.length);

      for (int i = 0; i < value.length; i++) {
         if (i > 0) {
            buff.append(pattern);
         }

         buff.append("" + value[i]);
      }

      return buff.toString();
   }

   private static String getString(int[] value, String pattern) {
      StringBuffer buff = new StringBuffer(value.length);

      for (int i = 0; i < value.length; i++) {
         if (i > 0) {
            buff.append(pattern);
         }

         buff.append("" + value[i]);
      }

      return buff.toString();
   }

   private static String getString(long[] value, String pattern) {
      StringBuffer buff = new StringBuffer(value.length);

      for (int i = 0; i < value.length; i++) {
         if (i > 0) {
            buff.append(pattern);
         }

         buff.append("" + value[i]);
      }

      return buff.toString();
   }

   private static String getString(double[] value, String pattern) {
      StringBuffer buff = new StringBuffer(value.length);

      for (int i = 0; i < value.length; i++) {
         if (i > 0) {
            buff.append(pattern);
         }

         buff.append("").append(value[i]);
      }

      return buff.toString();
   }

   private static String getString(float[] value, String pattern) {
      StringBuffer buff = new StringBuffer(value.length);

      for (int i = 0; i < value.length; i++) {
         if (i > 0) {
            buff.append(pattern);
         }

         buff.append("").append(value[i]);
      }

      return buff.toString();
   }

   public static void setTypeForUpdateColumns(List tabList, Map values, Criteria cri) {
      setTypeForCriteria(cri, tabList);
      Set set = values.keySet();
      Iterator itr = set.iterator();
      String tableName = ((Table)tabList.get(0)).getTableName();
      TableDefinition tableDefinition = TypeUtil.getTableDefinition(tableName);
      if (tableDefinition == null) {
         throw new IllegalArgumentException("Unknown table name specified " + tableName);
      } else {
         while (itr.hasNext()) {
            Column col = (Column)itr.next();
            Object value = values.get(col);
            if (tableDefinition.getPhysicalColumns().contains(col.getColumnName())) {
               col.setType(1111);
            } else {
               setType(tableName, col, tabList);
            }

            if (value instanceof Column) {
               Column valColumn = (Column)value;
               if (valColumn instanceof DerivedColumn) {
                  DerivedColumn dc = (DerivedColumn)valColumn;
                  SelectQuery subQuery = (SelectQuery)dc.getSubQuery();
                  Column sqColumn = subQuery.getSelectColumns().get(0);
                  setDataType(subQuery);
                  if (valColumn.getType() == 1111) {
                     valColumn.setType(sqColumn.getType());
                  }

                  return;
               }

               if (valColumn instanceof Function) {
                  Function function = (Function)valColumn;

                  for (Object arg : function.getFunctionArguments()) {
                     if (arg instanceof Criteria) {
                        setTypeForCriteria((Criteria)arg, tabList);
                     } else if (!(arg instanceof Function.ReservedParameter) && arg instanceof Column) {
                        setType(((Column)arg).getTableAlias(), (Column)arg, tabList);
                     }
                  }
               } else if (valColumn instanceof Operation) {
                  Operation operation = (Operation)valColumn;
                  if (operation.getLHSArgument() instanceof Column) {
                     setType(((Column)operation.getLHSArgument()).getTableAlias(), (Column)operation.getLHSArgument(), tabList);
                  }

                  if (operation.getRHSArgument() instanceof Column) {
                     setType(((Column)operation.getRHSArgument()).getTableAlias(), (Column)operation.getRHSArgument(), tabList);
                  }
               } else if (!(valColumn instanceof CaseExpression)) {
                  if (valColumn instanceof Column) {
                     TableDefinition tabDefinition = TypeUtil.getTableDefinition(tableName);
                     if (tabDefinition == null) {
                        throw new IllegalArgumentException("Unknown table name specified " + valColumn.getTableAlias());
                     }

                     if (tabDefinition.getPhysicalColumns().contains(valColumn.getColumnName())) {
                        valColumn.setType(1111);
                     } else {
                        setType(valColumn.getTableAlias(), valColumn, tabList);
                     }
                  }
               } else {
                  CaseExpression ce = (CaseExpression)valColumn;

                  for (CaseExpression.WhenExpr we : ce.getWhenExpressions()) {
                     if (we.getExpr() instanceof Criteria) {
                        setTypeForCriteria((Criteria)we.getExpr(), tabList);
                     } else if (we.getExpr() instanceof Column) {
                        Column modifiedColumn = (Column)we.getExpr();
                        setType(modifiedColumn.getTableAlias(), modifiedColumn, tabList);
                     }

                     if (we.getValue() instanceof Column) {
                        Column modifiedColumn = (Column)we.getValue();
                        setType(modifiedColumn.getTableAlias(), modifiedColumn, tabList);
                     }
                  }

                  if (ce.getElseVal() != null && ce.getElseVal() instanceof Column) {
                     Column modifiedColumn = (Column)ce.getElseVal();
                     setType(modifiedColumn.getTableAlias(), modifiedColumn, tabList);
                  }

                  if (valColumn.getTableAlias() != null) {
                     Table table = getTable(valColumn.getTableAlias(), tabList);
                     setType(table.getTableName(), valColumn);
                  }
               }
            }
         }
      }
   }

   public static void setDataTypeForUpdateQuery(UpdateQuery query) {
      List tabList = query.getTableList();
      Map newValues = query.getUpdateColumns();
      List joins = query.getJoins();
      Criteria criteria = query.getCriteria();
      setTypeForUpdateColumns(tabList, newValues, criteria);
      if (joins != null && joins.size() > 0) {
         for (int i = 0; i < joins.size(); i++) {
            Join join = (Join)joins.get(i);
            Criteria joinCriteria = join.getCriteria();
            if (joinCriteria != null) {
               setTypeForCriteria(joinCriteria, tabList);
            }
         }
      }
   }

   public static void setDataTypeForDeleteQuery(DeleteQuery query) {
      List tableList = query.getTableList();
      List sortColumns = query.getSortColumns();
      int sortSize = sortColumns.size();
      List joins = query.getJoins();
      if (joins != null && joins.size() > 0) {
         for (int i = 0; i < joins.size(); i++) {
            Join join = (Join)joins.get(i);
            Criteria joinCriteria = join.getCriteria();
            if (joinCriteria != null) {
               setTypeForCriteria(joinCriteria, tableList);
            }
         }
      }

      if (query.getCriteria() != null) {
         setTypeForCriteria(query.getCriteria(), tableList);
      }

      for (int ix = 0; ix < sortSize; ix++) {
         SortColumn sortCol = (SortColumn)sortColumns.get(ix);
         if (sortCol != SortColumn.NULL_COLUMN) {
            Column col = sortCol.getColumn();
            if (col instanceof Function) {
               Function function = (Function)col;

               for (Object arg : function.getFunctionArguments()) {
                  if (arg instanceof Criteria) {
                     setTypeForCriteria((Criteria)arg, tableList);
                  } else if (!(arg instanceof Function.ReservedParameter) && arg instanceof Column) {
                     setType(((Column)arg).getTableAlias(), (Column)arg);
                  }
               }
            } else if (col instanceof Operation) {
               Operation operation = (Operation)col;
               if (operation.getLHSArgument() instanceof Column) {
                  setType(((Column)operation.getLHSArgument()).getTableAlias(), (Column)operation.getLHSArgument());
               }

               if (operation.getRHSArgument() instanceof Column) {
                  setType(((Column)operation.getRHSArgument()).getTableAlias(), (Column)operation.getRHSArgument());
               }
            }

            if (col.getType() == 1111) {
               int colFunction = col.getFunction();
               if (colFunction == 0) {
                  Table sortTable = getTable(col.getTableAlias(), tableList);
                  if (sortTable instanceof DerivedTable) {
                     setDerivedTablesColumnType((DerivedTable)sortTable, col);
                  } else {
                     setType(sortTable.getTableName(), col);
                  }
               }
            }
         }
      }
   }

   private static String getLogicalRepresentationAndFillRelCriRows(
      DataObject dataObject, Criteria criteria, List critList, List relCriteriaList, Row criteriaRow, String relCriteriaTableName
   ) throws DataAccessException {
      StringBuffer logicalRepresentationBuf = new StringBuffer();
      if (criteria.getLeftCriteria() == null) {
         critList.add(criteria);
         List<Row> rcRows = getRelationalCriteriaRows(dataObject, criteria, criteriaRow, relCriteriaList.size() + 1, relCriteriaTableName);
         if (null != rcRows) {
            Long relCriteriaID = (Long)rcRows.get(0).get(3);
            relCriteriaList.addAll(rcRows);
            logicalRepresentationBuf.append(relCriteriaID);
         }

         return logicalRepresentationBuf.toString();
      } else {
         logicalRepresentationBuf.insert(0, "(");
         logicalRepresentationBuf.append(
            getLogicalRepresentationAndFillRelCriRows(dataObject, criteria.getLeftCriteria(), critList, relCriteriaList, criteriaRow, relCriteriaTableName)
         );
         if (criteria.getOperator().equals(" AND ")) {
            logicalRepresentationBuf.append("&");
         } else {
            logicalRepresentationBuf.append("|");
         }

         logicalRepresentationBuf.append(
            getLogicalRepresentationAndFillRelCriRows(dataObject, criteria.getRightCriteria(), critList, relCriteriaList, criteriaRow, relCriteriaTableName)
         );
         logicalRepresentationBuf.append(")");
         return logicalRepresentationBuf.toString();
      }
   }

   private static List<Row> getRelationalCriteriaRows(
      DataObject dataObject, Criteria relCriteria, Row criteriaRow, int relCriteriaID, String relCriteriaTableName
   ) throws DataAccessException {
      List<Row> rowList = new ArrayList<>();
      Row relCritRow = new Row(relCriteriaTableName);
      relCritRow.set(1, criteriaRow.get("QUERYID"));
      relCritRow.set(2, criteriaRow.get("CRITERIAID"));
      relCritRow.set(3, new Long(relCriteriaID));
      Column relCriColumn = relCriteria.getColumn();
      if (relCriColumn instanceof LocaleColumn) {
         LocaleColumn lc = (LocaleColumn)relCriColumn;
         relCriColumn = lc.getColumn();
      }

      if (relCriColumn instanceof DerivedColumn) {
         throw new UnsupportedOperationException("SelectQuery containing DerivedColumn in the Criteria cannot be stored in the DB :: [" + relCriteria + "]");
      } else {
         if (!(relCriColumn instanceof Function) && !(relCriColumn instanceof Operation)) {
            relCritRow.set(4, relCriColumn.getTableAlias());
            relCritRow.set(5, relCriColumn.getColumnName());
            Row selectTableRow = dataObject.getRow("SelectTable", relCritRow);
            if (selectTableRow == null && criteriaRow.get(1) != null) {
               selectTableRow = new Row("SelectTable");
               selectTableRow.set(1, criteriaRow.get(1));
               selectTableRow.set(2, relCriteria.getColumn().getTableAlias());
               selectTableRow.set(3, relCriteria.getColumn().getTableAlias());
               dataObject.addRow(selectTableRow);
            }
         } else {
            addSelectTableRow(dataObject, criteriaRow.get(1));
            relCritRow.set("TABLEALIAS", "<<EXPRESSION>>");
            Object exprID = null;
            if (relCriColumn instanceof Function) {
               exprID = addFuncParamRows((Function)relCriColumn, dataObject, null);
            } else {
               exprID = addOperParamRows((Operation)relCriColumn, dataObject, null);
            }

            Row relCri_ExprRow = null;
            if (relCriteriaTableName.equals("RelationalCriteria")) {
               relCri_ExprRow = new Row("RelCri_Expression");
            } else {
               relCri_ExprRow = new Row("JoinRelCri_Expression");
            }

            relCri_ExprRow.set(1, criteriaRow.get(1));
            relCri_ExprRow.set(2, criteriaRow.get("CRITERIAID"));
            relCri_ExprRow.set(3, new Long(relCriteriaID));
            relCri_ExprRow.set(4, exprID);
            dataObject.addRow(relCri_ExprRow);
         }

         int comparator = relCriteria.getComparator();
         relCritRow.set(6, new Integer(comparator));
         relCritRow.set(8, relCriteria.isCaseSensitive());
         Object value = relCriteria.getValue();
         if (value != null) {
            if (value instanceof Utf8mb4String) {
               throw new UnsupportedOperationException("SelectQuery containing Utf8mb4String cannot be persisted in DB.");
            }

            if (value instanceof String) {
               if (value.toString().startsWith("column:{") && value.toString().endsWith("}")) {
                  throw new IllegalArgumentException(
                     "The pattern 'column:{*}' has a special meaning used by Mickey. Hence this cannot be used in criteria value part while persisting SelectQuery."
                  );
               }

               if (value.toString().equals("preparedstatement:{?}")) {
                  throw new IllegalArgumentException(
                     "The pattern 'preparedstatement:{?}' has a special meaning used by Mickey. Hence this cannot be used in criteria value part while persisting SelectQuery."
                  );
               }
            }

            if (value instanceof QueryConstants.PreparedStmtConstRepr) {
               if (comparator == 8 || comparator == 9) {
                  throw new UnsupportedOperationException(
                     "SelectQuery containing PreparedStatement constant in the Criteria value part with IN/NOT_IN comparator is not supported."
                  );
               }

               value = "preparedstatement:{?}";
            }

            if (!(value instanceof Column)
               && AppResources.TRANSFORM_CRITERIA_VALUE_ON_PERSIST.equalsIgnoreCase("true")
               && (!(value instanceof String) || !value.toString().startsWith("${") || !value.toString().endsWith("}"))) {
               relCriteria.transformValueAsTypeSpecific();
            }
         }

         if (value instanceof Column && !(value instanceof Function) && !(value instanceof Operation)) {
            value = "column:{" + ((Column)value).getTableAlias() + "." + ((Column)value).getColumnName() + "}";
         }

         if (value == null || !(value instanceof Function) && !(value instanceof Operation)) {
            if (value != null && !value.toString().matches(".*\\$\\{.+}.*")) {
               if (relCriteria.getValue() instanceof DerivedColumn || relCriteria.getValue() instanceof DerivedColumn[]) {
                  relCritRow.set("VALUE_DATATYPE", "DERIVED_COLUMN");
               } else if (relCriteria.getValue() instanceof Column || relCriteria.getValue() instanceof Column[]) {
                  relCritRow.set("VALUE_DATATYPE", "COLUMN");
               } else if (relCriteria.getColumn().getDefinition() != null) {
                  relCritRow.set("VALUE_DATATYPE", relCriteria.getColumn().getDefinition().getDataType());
               }
            }

            if ((comparator == 8 || comparator == 9) && value != null && !value.toString().matches(".*\\$\\{.+}.*")) {
               int arrayType = getArrayType(value);
               int arraylength = -1;

               try {
                  arraylength = Array.getLength(value);
               } catch (IllegalArgumentException var22) {
                  throw new DataAccessException("Value for IN/NOT_IN comparator is not an array");
               }

               OUT.log(Level.FINE, "arrayType :: [{0}] arraylength :: [{1}]", new Object[]{arrayType, arraylength});
               String s = null;
               int total_length = 0;
               int length = 0;
               int delimiter_type = 0;
               StringBuilder sb = new StringBuilder();
               StringBuilder fullSB = new StringBuilder();

               for (int index = 0; index < arraylength; index++) {
                  s = getString(value, index, arrayType);
                  if (arrayType == 3 && s.indexOf(DELIMITERS_FOR_IN[delimiter_type]) >= 0) {
                     int new_delimiter_type = getNextDelimiter(delimiter_type, s, fullSB.toString(), rowList);
                     sb.replace(0, sb.length(), sb.toString().replaceAll(DELIMITERS_FOR_IN[delimiter_type], DELIMITERS_FOR_IN[new_delimiter_type]));

                     for (Row r : rowList) {
                        r.set(7, r.get(7).toString().replaceAll(DELIMITERS_FOR_IN[delimiter_type], DELIMITERS_FOR_IN[new_delimiter_type]));
                     }

                     delimiter_type = new_delimiter_type;
                  }

                  length = s.length();
                  if (length > 290) {
                     throw new DataAccessException(
                        "Size of an String in WHERE clause inside IN cannot be more than 290 characters but this string ["
                           + s
                           + "] has "
                           + length
                           + " characters."
                     );
                  }

                  OUT.log(Level.FINE, "index :: [{0}] length ::  [{1}]", new Object[]{index, length});
                  if (total_length + length + 4 <= 290) {
                     total_length += length + 4;
                     sb.append(DELIMITERS_FOR_IN[delimiter_type]);
                     sb.append(s);
                     fullSB.append(s);
                     fullSB.append(",");
                  }

                  OUT.log(Level.FINE, "total_length :: [{0}]", total_length);
                  length = index + 1 == arraylength ? 0 : getString(value, index + 1, arrayType).length();
                  if (total_length + length + 4 >= 290 || length == 0) {
                     relCritRow.set(7, sb.toString());
                     rowList.add(relCritRow);
                     total_length = 0;
                     if (index + 1 < arraylength) {
                        Row row = new Row("RelationalCriteria");
                        sb.delete(0, sb.length());
                        row.setAll(relCritRow.getValues());
                        relCritRow = row;
                        row.set(7, null);
                        row.set(3, new Long(++relCriteriaID));
                     }
                  }
               }
            } else if (comparator != 14 && comparator != 15) {
               value = null == value ? null : value.toString();
               relCritRow.set(7, value);
               rowList.add(relCritRow);
            } else {
               relCritRow.set(7, getValuesStringForBetween(value));
               rowList.add(relCritRow);
            }

            return rowList;
         } else {
            throw new UnsupportedOperationException(
               "SelectQuery containing Function/Operation in the Criteria value part cannot be stored in the DB :: [" + value + "]"
            );
         }
      }
   }

   private static String getString(Object value, int index, int arrayType) {
      switch (arrayType) {
         case 1:
            return String.valueOf(((int[])value)[index]);
         case 2:
            return String.valueOf(((long[])value)[index]);
         case 3:
            return String.valueOf(((String[])value)[index]);
         case 4:
            return String.valueOf(((Object[])value)[index]);
         case 5:
            return String.valueOf(((float[])value)[index]);
         case 6:
            return String.valueOf(((double[])value)[index]);
         default:
            return null;
      }
   }

   private static int getNextDelimiter(int delimiter_type, String s, String fullStr, List<Row> rowList) {
      if (++delimiter_type > 4) {
         throw new IllegalArgumentException(
            "Value part of this String Array contains all the pre-defined delimiters, so query with this criteria cannot be persisted."
         );
      } else {
         boolean patternFound = s.indexOf(DELIMITERS_FOR_IN[delimiter_type]) >= 0;
         if (!patternFound) {
            patternFound = fullStr.indexOf(DELIMITERS_FOR_IN[delimiter_type]) >= 0;
         }

         if (!patternFound) {
            for (Row relCriRow : rowList) {
               String value = (String)relCriRow.get(7);
               if (value.indexOf(DELIMITERS_FOR_IN[delimiter_type]) >= 0) {
                  patternFound = true;
                  break;
               }
            }
         }

         return patternFound ? getNextDelimiter(delimiter_type, s, fullStr, rowList) : delimiter_type;
      }
   }

   @Deprecated
   public static void setDataType(Query query) {
      if (null != query) {
         query.processDataType();
      }
   }

   private static void setDerivedTablesColumnType(DerivedTable dt, Column column) {
      TypeUtil.setDerivedTablesColumnType(dt, column);
   }

   private static Table getTable(String tableAlias, List<Table> tableList) {
      return TypeUtil.getTable(tableAlias, tableList);
   }

   public static boolean setType(String tableAlias, Column column, List<Table> tableList) {
      return TypeUtil.setType(tableAlias, column, tableList);
   }

   public static void setType(String tableName, Column column) {
      TypeUtil.setType(tableName, column);
   }

   public static int getSQLType(String tableName, String columnName) {
      return TypeUtil.getSQLType(tableName, columnName);
   }

   private static void setFuncColType(Column column, int type) {
      TypeUtil.setFuncColType(column, type);
   }

   public static int getJavaSQLType(String dataType) {
      return MetaDataUtil.getJavaSQLType(dataType);
   }

   @Deprecated
   public static String getSQLTypeAsString(int sqlTypeVal) throws IllegalArgumentException {
      return MetaDataUtil.getSQLTypeAsString(sqlTypeVal);
   }

   public static void syncForDataType(SelectQuery selectQuery) throws DataAccessException {
      if (selectQuery == null) {
         throw new DataAccessException("Select passed is Null");
      } else {
         List tableList = selectQuery.getTableList();

         try {
            Criteria toChange = selectQuery.getCriteria();
            if (toChange != null) {
               Criteria complete = getNewCriteria(toChange, tableList);
               setTypeForCriteria(complete, tableList);
               selectQuery.setCriteria(complete);
            }
         } catch (MetaDataException var4) {
            throw new DataAccessException(var4);
         }
      }
   }

   public static Criteria syncForDataType(Criteria criteria) throws DataAccessException {
      return syncForDataType(criteria, null);
   }

   public static Criteria syncForDataType(Criteria criteria, DataObject dataObject) throws DataAccessException {
      if (criteria == null) {
         throw new DataAccessException("Criteria passed for syncForDataType in Criteria is Null");
      } else {
         if (dataObject == null) {
            dataObject = DataAccess.constructDataObject();
         }

         List tableList = new ArrayList();
         getTableList(criteria, tableList, dataObject);
         OUT.log(Level.FINE, "Tables in passed Criteria are {0}  ", new Object[]{tableList});
         if (tableList.size() == 0) {
            return criteria;
         } else {
            Criteria returnCriteria = null;

            try {
               returnCriteria = getNewCriteria(criteria, tableList);
               OUT.log(Level.FINE, "New Criteria returned is {0}  ", new Object[]{returnCriteria});
               setTypeForCriteria(returnCriteria, tableList);
               OUT.log(Level.FINE, " Successfully set the Data Type for the Columns in the Criteria ");
            } catch (MetaDataException var5) {
               OUT.log(Level.WARNING, "Exception occured while setting the exact DataType in the Criteria ", (Throwable)var5);
               returnCriteria = criteria;
            }

            return returnCriteria;
         }
      }
   }

   private static void setCommonTableExpressionColumnType(CommonTableExpression table, Column column) {
      TypeUtil.setCommonTableExpressionColumnType(table, column);
   }

   private static void getTableList(Criteria old, List tableList, DataObject dataObject) {
      Criteria old_rightCriteria = null;
      Criteria old_leftCriteria = old.getLeftCriteria();
      if (old_leftCriteria == null) {
         Column column = old.getColumn();
         String tableAlias = column.getTableAlias();
         String tableName = tableAlias;
         if (dataObject instanceof WritableDataObject) {
            tableName = ((WritableDataObject)dataObject).getOrigTableName(tableAlias);
         }

         Table table = Table.getTable(tableName, tableAlias);
         tableList.add(table);
         if (old.getValue() instanceof Column) {
            tableAlias = ((Column)old.getValue()).getTableAlias();
            tableName = tableAlias;
            if (dataObject instanceof WritableDataObject) {
               tableName = ((WritableDataObject)dataObject).getOrigTableName(tableAlias);
            }

            tableList.add(Table.getTable(tableName, tableAlias));
         }
      } else {
         old_rightCriteria = old.getRightCriteria();
         getTableList(old_leftCriteria, tableList, dataObject);
         if (old_rightCriteria != null) {
            getTableList(old_rightCriteria, tableList, dataObject);
         }
      }
   }

   private static Criteria getNewCriteria(Criteria old, List tableList) throws MetaDataException {
      Criteria newCriteria = null;
      Criteria old_rightCriteria = null;
      Criteria old_leftCriteria = old.getLeftCriteria();
      if (old_leftCriteria == null) {
         Object value = old.getValue();
         Column column = old.getColumn();
         Table table = getTable(column.getTableAlias(), tableList);
         Object toSet = value instanceof Column ? value : convertValue(table.getTableName(), column.getColumnName(), value);
         newCriteria = new Criteria(column, toSet, old.getComparator());
         if (old.isNegate()) {
            newCriteria = newCriteria.negate();
         }

         return newCriteria;
      } else {
         old_rightCriteria = old.getRightCriteria();
         newCriteria = getNewCriteria(old_leftCriteria, tableList);
         if (old_rightCriteria != null) {
            Criteria newRightCriteria = getNewCriteria(old_rightCriteria, tableList);
            if (" AND ".equals(old.getOperator())) {
               newCriteria = newCriteria.and(newRightCriteria);
            } else {
               newCriteria = newCriteria.or(newRightCriteria);
            }

            if (old.isNegate()) {
               newCriteria = newCriteria.negate();
            }
         }

         return newCriteria;
      }
   }

   public static void setTypeForCriteria(Criteria criteria) {
      setTypeForCriteria(criteria, null);
   }

   private static boolean setType(String tableAlias, Column column, List tableList, SelectQuery sq) {
      return TypeUtil.setType(tableAlias, column, tableList, sq);
   }

   public static void setTypeForCriteria(Criteria criteria, List<Table> tableList) {
      setTypeForCriteria(criteria, tableList, null);
   }

   public static void setTypeForCriteria(Criteria criteria, List tableList, SelectQuery sq) {
      TypeUtil.setTypeForCriteria(criteria, tableList, sq);
   }

   public static Object convertValue(String tableName, String columnName, Object value) throws MetaDataException {
      TableDefinition tDef = TypeUtil.getTableDefinition(tableName);
      if (tDef == null) {
         OUT.log(Level.WARNING, "TableDefinition is Null for Table {0} ", tableName);
         return null;
      } else {
         ColumnDefinition colDef = tDef.getColumnDefinitionByName(columnName);
         if (colDef == null) {
            OUT.log(Level.WARNING, "ColumnDefinition is Null for Column {0} in Table {1}", new Object[]{columnName, tableName});
            return null;
         } else {
            String dataType = colDef.getDataType();
            Object returnValue = null;

            try {
               returnValue = convert(value, dataType);
            } catch (MetaDataException var8) {
               OUT.log(Level.WARNING, "Exception while converting the value to corresponding data type ", (Throwable)var8);
               throw var8;
            }

            OUT.log(
               Level.FINE,
               "Value to returned from convertValue is {0} of type {1} for Column {2} in Table {3} ",
               new Object[]{returnValue, dataType, columnName, tableName}
            );
            return returnValue;
         }
      }
   }

   public static Object convert(Object value, String dataType) throws MetaDataException {
      if (value == null) {
         return null;
      } else {
         Object retVal;
         if (!dataType.equals("CHAR") && !dataType.equals("SCHAR") && !dataType.equals("NCHAR") && !dataType.equals("BLOB") && !dataType.equals("SBLOB")) {
            if (dataType.equals("INTEGER") || dataType.equals("TINYINT")) {
               try {
                  if (value.getClass().isArray()) {
                     if (value instanceof Integer[]) {
                        retVal = value;
                     } else if (value instanceof int[]) {
                        Integer[] intarray = new Integer[((int[])value).length];

                        for (int i = 0; i < ((int[])((int[])value)).length; i++) {
                           intarray[i] = Integer.valueOf(String.valueOf(((int[])value)[i]));
                        }

                        retVal = intarray;
                     } else {
                        Integer[] intarray = new Integer[((Object[])value).length];

                        for (int i = 0; i < ((Object[])((Object[])value)).length; i++) {
                           intarray[i] = Integer.valueOf(String.valueOf(((Object[])value)[i]));
                        }

                        retVal = intarray;
                     }
                  } else if (value instanceof Integer) {
                     retVal = value;
                  } else {
                     retVal = new Integer(String.valueOf(value));
                  }
               } catch (NumberFormatException var12) {
                  throw new MetaDataException("Illegal value (" + String.valueOf(value) + ") specified for an INTEGER column: " + value, var12);
               }
            } else if (dataType.equals("BIGINT")) {
               try {
                  if (value.getClass().isArray()) {
                     if (value instanceof Long[]) {
                        retVal = value;
                     } else if (value instanceof long[]) {
                        Long[] intarray = new Long[((long[])value).length];

                        for (int i = 0; i < ((long[])((long[])value)).length; i++) {
                           intarray[i] = Long.valueOf(String.valueOf(((long[])value)[i]));
                        }

                        retVal = intarray;
                     } else {
                        Long[] intarray = new Long[((Object[])value).length];

                        for (int i = 0; i < ((Object[])((Object[])value)).length; i++) {
                           intarray[i] = Long.valueOf(String.valueOf(((Object[])value)[i]));
                        }

                        retVal = intarray;
                     }
                  } else if (value instanceof Long) {
                     retVal = value;
                  } else {
                     retVal = new Long(String.valueOf(value));
                  }
               } catch (NumberFormatException var11) {
                  throw new MetaDataException("Illegal value specified for a BIGINT column: " + value, var11);
               }
            } else if (dataType.equals("BOOLEAN")) {
               if (value instanceof Boolean) {
                  retVal = value;
               } else {
                  retVal = Boolean.valueOf(String.valueOf(value));
               }
            } else if (dataType.equals("DOUBLE")) {
               try {
                  if (value.getClass().isArray()) {
                     if (value instanceof Double[]) {
                        retVal = value;
                     } else if (value instanceof double[]) {
                        Double[] intarray = new Double[((double[])value).length];

                        for (int i = 0; i < ((double[])((double[])value)).length; i++) {
                           intarray[i] = Double.valueOf(String.valueOf(((double[])value)[i]));
                        }

                        retVal = intarray;
                     } else {
                        Double[] intarray = new Double[((Object[])value).length];

                        for (int i = 0; i < ((Object[])((Object[])value)).length; i++) {
                           intarray[i] = Double.valueOf(String.valueOf(((Object[])value)[i]));
                        }

                        retVal = intarray;
                     }
                  } else if (value instanceof Double) {
                     retVal = value;
                  } else {
                     retVal = new Double(String.valueOf(value));
                  }
               } catch (NumberFormatException var10) {
                  throw new MetaDataException("Illegal value specified for a DOUBLE column: " + value, var10);
               }
            } else if (dataType.equals("FLOAT")) {
               try {
                  if (value.getClass().isArray()) {
                     if (value instanceof Float[]) {
                        retVal = value;
                     } else if (value instanceof float[]) {
                        Float[] intarray = new Float[((float[])value).length];

                        for (int i = 0; i < ((float[])((float[])value)).length; i++) {
                           intarray[i] = Float.valueOf(String.valueOf(((float[])value)[i]));
                        }

                        retVal = intarray;
                     } else {
                        Float[] intarray = new Float[((Object[])value).length];

                        for (int i = 0; i < ((Object[])((Object[])value)).length; i++) {
                           intarray[i] = Float.valueOf(String.valueOf(((Object[])value)[i]));
                        }

                        retVal = intarray;
                     }
                  } else if (value instanceof Float) {
                     retVal = value;
                  } else {
                     retVal = new Float(String.valueOf(value));
                  }
               } catch (NumberFormatException var9) {
                  throw new MetaDataException("Illegal value specified for a FLOAT column: " + value, var9);
               }
            } else if (dataType.equals("DECIMAL")) {
               try {
                  if (value.getClass().isArray()) {
                     if (value instanceof BigDecimal[]) {
                        retVal = value;
                     } else {
                        BigDecimal[] intarray = new BigDecimal[((Object[])value).length];

                        for (int i = 0; i < ((Object[])((Object[])value)).length; i++) {
                           intarray[i] = new BigDecimal(String.valueOf(((Object[])value)[i]));
                        }

                        retVal = intarray;
                     }
                  } else if (value instanceof BigDecimal) {
                     retVal = value;
                  } else {
                     retVal = new BigDecimal(String.valueOf(value));
                  }
               } catch (NumberFormatException var8) {
                  throw new MetaDataException("Illegal value specified for a DECIMAL column: " + value, var8);
               }
            } else if (dataType.equals("DATE")) {
               try {
                  if (value.getClass().isArray()) {
                     if (value instanceof Date[]) {
                        retVal = value;
                     } else {
                        Date[] intarray = new Date[((Object[])value).length];

                        for (int i = 0; i < ((Object[])((Object[])value)).length; i++) {
                           intarray[i] = Date.valueOf(String.valueOf(((Object[])value)[i]));
                        }

                        retVal = intarray;
                     }
                  } else if (value instanceof Date) {
                     retVal = value;
                  } else {
                     retVal = Date.valueOf(String.valueOf(value));
                  }
               } catch (NumberFormatException var7) {
                  throw new MetaDataException("Illegal value specified for a DATE column: " + value, var7);
               }
            } else if (dataType.equals("TIME")) {
               try {
                  if (value.getClass().isArray()) {
                     if (value instanceof Time[]) {
                        retVal = value;
                     } else {
                        Time[] intarray = new Time[((Object[])value).length];

                        for (int i = 0; i < ((Object[])((Object[])value)).length; i++) {
                           intarray[i] = Time.valueOf(String.valueOf(((Object[])value)[i]));
                        }

                        retVal = intarray;
                     }
                  } else if (value instanceof Time) {
                     retVal = value;
                  } else {
                     retVal = Time.valueOf(String.valueOf(value));
                  }
               } catch (NumberFormatException var6) {
                  throw new MetaDataException("Illegal value specified for a TIME column: " + value, var6);
               }
            } else {
               if (!dataType.equals("TIMESTAMP") && !dataType.equals("DATETIME")) {
                  throw new MetaDataException("Unknown data type: " + dataType);
               }

               try {
                  if (value.getClass().isArray()) {
                     if (value instanceof Timestamp[]) {
                        retVal = value;
                     } else {
                        Timestamp[] intarray = new Timestamp[((Object[])value).length];

                        for (int i = 0; i < ((Object[])((Object[])value)).length; i++) {
                           intarray[i] = Timestamp.valueOf(String.valueOf(((Object[])value)[i]));
                        }

                        retVal = intarray;
                     }
                  } else if (value instanceof Timestamp) {
                     retVal = value;
                  } else {
                     retVal = Timestamp.valueOf(String.valueOf(value));
                  }
               } catch (NumberFormatException var5) {
                  throw new MetaDataException("Illegal value specified for a TIMESTAMP column: " + value, var5);
               }
            }
         } else if (!(value instanceof String) && !value.getClass().isArray()) {
            retVal = String.valueOf(value);
         } else {
            retVal = value;
         }

         return retVal;
      }
   }

   public static Criteria getTemplateReplacedCriteria(Criteria criteria, Map valuesForTemplates) throws QueryConstructionException {
      return getTemplateReplacedCriteria(criteria, new QueryUtil.GenericTemplateHandler(null, valuesForTemplates));
   }

   public static Criteria getTemplateReplacedCriteria(Criteria criteria, DataObject dObj) throws QueryConstructionException {
      return getTemplateReplacedCriteria(criteria, new QueryUtil.DOTemplateHandler(dObj));
   }

   public static Criteria getTemplateReplacedCriteria(Criteria criteria, DataObject dObj, Map valuesForTemplates) throws QueryConstructionException {
      return getTemplateReplacedCriteria(criteria, new QueryUtil.GenericTemplateHandler(dObj, valuesForTemplates));
   }

   private static Criteria getTemplateReplacedCriteria(Criteria criteria, QueryUtil.TemplateHandler handler) throws QueryConstructionException {
      return getTemplateReplacedCriteria(criteria, handler, null);
   }

   public static Criteria getTemplateReplacedCriteria(Criteria templateCriteria, Object handler, Object handlerContext) throws QueryConstructionException {
      Criteria leftCriteria = templateCriteria.getLeftCriteria();
      Criteria rightCriteria = templateCriteria.getRightCriteria();
      if (leftCriteria == null) {
         Object value = templateCriteria.getValue();
         if (value instanceof String) {
            String trimedValue = ((String)value).trim();
            int startIndex = trimedValue.indexOf("${");
            int endIndex = trimedValue.indexOf("}");
            if (startIndex >= 0 && endIndex >= 0 && startIndex < endIndex) {
               OUT.log(Level.FINEST, "Trimmed value is : {0}", trimedValue);
               int len = trimedValue.length();
               String template = trimedValue.substring(startIndex + 2, endIndex);
               OUT.log(Level.FINEST, "Template : {0}", template);
               Object actualValue = null;
               if (handler instanceof QueryUtil.TemplateHandler) {
                  actualValue = ((QueryUtil.TemplateHandler)handler).getValue(template);
               } else if (handler instanceof QueryUtil.TemplateVariableHandler) {
                  actualValue = ((QueryUtil.TemplateVariableHandler)handler).getValue(template, handlerContext);
               }

               if (actualValue instanceof String) {
                  actualValue = trimedValue.replaceAll("\\$\\{" + template + "\\}", (String)actualValue);
               }

               OUT.log(Level.FINEST, "Actual value is : {0} ", actualValue);
               Criteria newRelCriteria = new Criteria(
                  (Column)templateCriteria.getColumn().clone(), actualValue, templateCriteria.getComparator(), templateCriteria.isCaseSensitive()
               );
               if (newRelCriteria.isNegate()) {
                  newRelCriteria.negate();
               }

               return newRelCriteria;
            }
         }

         return templateCriteria;
      } else {
         Criteria newLeftCriteria = getTemplateReplacedCriteria(leftCriteria, handler, handlerContext);
         Criteria newRightCriteria = getTemplateReplacedCriteria(rightCriteria, handler, handlerContext);
         String operator = templateCriteria.getOperator();
         return operator.equals(" AND ") ? newLeftCriteria.and(newRightCriteria) : newLeftCriteria.or(newRightCriteria);
      }
   }

   private static SelectQuery getSelectQueryForSelectQueryRetrieval(Long[] queryIDs) {
      SelectQuery sqForQueryID = new SelectQueryImpl(Table.getTable("SelectQuery"));
      sqForQueryID.addSelectColumn(Column.getColumn(null, "*"));
      sqForQueryID.addJoin(new Join("SelectQuery", "SelectTable", QUERY_ID, QUERY_ID, 2));
      sqForQueryID.addJoin(new Join("SelectTable", "SelectColumn", QUERYID_TABLEALIAS, QUERYID_TABLEALIAS, 1));
      sqForQueryID.addJoin(new Join(Table.getTable("SelectColumn"), Table.getTable("SelCol_Expression"), QID_TALIAS_CINDEX, QID_TALIAS_CINDEX, 1));
      sqForQueryID.addJoin(new Join("SelectTable", "JoinTable", QUERYID_TABLEALIAS, QUERYID_TABLEALIAS, 1));
      sqForQueryID.addJoin(new Join("JoinTable", "JoinColumns", QUERYID_TABLEALIAS, QUERYID_TABLEALIAS, 1));
      sqForQueryID.addJoin(new Join("SelectQuery", "Criteria", QUERY_ID, QUERY_ID, 1));
      sqForQueryID.addJoin(new Join("Criteria", "RelationalCriteria", new String[]{"QUERYID", "CRITERIAID"}, new String[]{"QUERYID", "CRITERIAID"}, 1));
      sqForQueryID.addJoin(new Join(Table.getTable("RelationalCriteria"), Table.getTable("RelCri_Expression"), QID_CID_RCID, QID_CID_RCID, 1));
      sqForQueryID.addJoin(new Join("SelectTable", "SortColumn", QUERYID_TABLEALIAS, QUERYID_TABLEALIAS, 1));
      sqForQueryID.addJoin(new Join(Table.getTable("SortColumn"), Table.getTable("SortCol_Expression"), QID_TALIAS_SINDEX, QID_TALIAS_SINDEX, 1));
      sqForQueryID.addJoin(new Join("SelectQuery", "JoinCriteria", QUERY_ID, QUERY_ID, 1));
      sqForQueryID.addJoin(new Join("JoinCriteria", "JoinRelCriteria", new String[]{"QUERYID", "CRITERIAID"}, new String[]{"QUERYID", "CRITERIAID"}, 1));
      sqForQueryID.addJoin(new Join(Table.getTable("JoinRelCriteria"), Table.getTable("JoinRelCri_Expression"), QID_CID_RCID, QID_CID_RCID, 1));
      Criteria sqCriteria = new Criteria(Column.getColumn("SelectQuery", "QUERYID"), queryIDs, 8);
      sqForQueryID.setCriteria(sqCriteria);
      sqForQueryID.addSortColumn(new SortColumn(Column.getColumn("SelectColumn", "COLUMNINDEX"), true));
      sqForQueryID.addSortColumn(new SortColumn(Column.getColumn("SortColumn", "SORTINDEX"), true));
      sqForQueryID.addSortColumn(new SortColumn(Column.getColumn("RelationalCriteria", "RELATIONALCRITERIAID"), true));
      sqForQueryID.addSortColumn(new SortColumn(Column.getColumn("JoinTable", "JOINORDER"), true));
      sqForQueryID.addSortColumn(new SortColumn(Column.getColumn("JoinRelCriteria", "RELATIONALCRITERIAID"), true));
      return sqForQueryID;
   }

   public static boolean compareList(List list1, List list2, boolean ignoreOrder) {
      boolean equals = true;
      boolean isEquals = true;
      if (list1 == null) {
         equals = list2 == null;
      } else if (list2 == null) {
         equals = false;
      } else {
         int size = list1.size();
         if (list2.size() != size) {
            equals = false;
         } else {
            for (int i = 0; i < size; i++) {
               Object sq = list1.get(i);
               isEquals = !ignoreOrder ? !list2.get(i).equals(sq) : !list2.contains(sq);
               if (isEquals) {
                  equals = false;
                  break;
               }
            }
         }
      }

      return equals;
   }

   public static void setTypeForHavingCriteria(Criteria criteria, List tableList) {
      if (criteria != null) {
         Criteria leftCriteria = criteria.getLeftCriteria();
         Criteria rightCriteria = criteria.getRightCriteria();
         Table table = null;
         if (leftCriteria == null && rightCriteria == null) {
            Column column = criteria.getColumn();
            if (column instanceof Function) {
               Function function = (Function)column;

               for (Object arg : function.getFunctionArguments()) {
                  if (arg instanceof Criteria) {
                     setTypeForCriteria((Criteria)arg, tableList);
                  } else if (!(arg instanceof Function.ReservedParameter) && arg instanceof Column) {
                     setType(((Column)arg).getTableAlias(), (Column)arg, tableList);
                  }
               }
            } else if (column instanceof Operation) {
               Operation operation = (Operation)column;
               if (operation.getLHSArgument() instanceof Column) {
                  setType(((Column)operation.getLHSArgument()).getTableAlias(), (Column)operation.getLHSArgument(), tableList);
               }

               if (operation.getRHSArgument() instanceof Column) {
                  setType(((Column)operation.getRHSArgument()).getTableAlias(), (Column)operation.getRHSArgument(), tableList);
               }
            } else if (!(column instanceof CaseExpression)) {
               if (column.getColumn() != null && column.getFunction() == 2) {
                  column.setType(4);
               } else {
                  Column modifiedColumn = column;
                  if (column.getColumn() != null) {
                     modifiedColumn = column.getColumn();
                  }

                  if (modifiedColumn.getTableAlias() != null && (modifiedColumn.getColumnName() == null || !modifiedColumn.getColumnName().equals("*"))) {
                     table = getTable(modifiedColumn.getTableAlias(), tableList);
                     if (table instanceof DerivedTable) {
                        setDerivedTablesColumnType((DerivedTable)table, column);
                     } else if (table instanceof CommonTableExpression) {
                        setCommonTableExpressionColumnType((CommonTableExpression)table, column);
                     } else {
                        setType(table.getTableName(), modifiedColumn);
                     }
                  }
               }
            } else {
               CaseExpression ce = (CaseExpression)column;
               ce.setType(1);

               for (CaseExpression.WhenExpr we : ce.getWhenExpressions()) {
                  if (we.getExpr() instanceof Criteria) {
                     setTypeForCriteria((Criteria)we.getExpr(), tableList);
                  } else if (we.getExpr() instanceof Column) {
                     Column modifiedColumnx = (Column)we.getExpr();
                     setType(modifiedColumnx.getTableAlias(), modifiedColumnx, tableList);
                  }

                  if (we.getValue() instanceof Column) {
                     Column modifiedColumnx = (Column)we.getValue();
                     setType(modifiedColumnx.getTableAlias(), modifiedColumnx, tableList);
                  }
               }

               if (ce.getElseVal() != null && ce.getElseVal() instanceof Column) {
                  Column modifiedColumnx = (Column)ce.getElseVal();
                  setType(modifiedColumnx.getTableAlias(), modifiedColumnx, tableList);
               }

               if (column.getTableAlias() != null) {
                  table = getTable(column.getTableAlias(), tableList);
                  setType(table.getTableName(), column);
               }
            }

            if (criteria.getValue() instanceof DerivedColumn) {
               return;
            }

            if (criteria.getValue() instanceof Column) {
               if (((Column)criteria.getValue()).getColumn() != null && ((Column)criteria.getValue()).getFunction() == 2) {
                  ((Column)criteria.getValue()).setType(4);
               }

               if (criteria.getValue() instanceof Function) {
                  Function function = (Function)criteria.getValue();

                  for (Object argx : function.getFunctionArguments()) {
                     if (argx instanceof Criteria) {
                        setTypeForCriteria((Criteria)argx, tableList);
                     } else if (!(argx instanceof Function.ReservedParameter) && argx instanceof Column) {
                        setType(((Column)argx).getTableAlias(), (Column)argx, tableList);
                     }
                  }
               } else if (criteria.getValue() instanceof Operation) {
                  Operation operationx = (Operation)criteria.getValue();
                  if (operationx.getLHSArgument() instanceof Column) {
                     setType(((Column)operationx.getLHSArgument()).getTableAlias(), (Column)operationx.getLHSArgument(), tableList);
                  }

                  if (operationx.getRHSArgument() instanceof Column) {
                     setType(((Column)operationx.getRHSArgument()).getTableAlias(), (Column)operationx.getRHSArgument(), tableList);
                  }
               } else {
                  Column modifiedColumnx = (Column)criteria.getValue();
                  if (modifiedColumnx.getColumn() != null) {
                     modifiedColumnx = modifiedColumnx.getColumn();
                  }

                  if (modifiedColumnx.getTableAlias() != null && (modifiedColumnx.getColumnName() == null || !modifiedColumnx.getColumnName().equals("*"))) {
                     table = getTable(modifiedColumnx.getTableAlias(), tableList);
                     if (table instanceof DerivedTable) {
                        setDerivedTablesColumnType((DerivedTable)table, column);
                     } else if (table instanceof CommonTableExpression) {
                        setCommonTableExpressionColumnType((CommonTableExpression)table, column);
                     } else {
                        setType(table.getTableName(), modifiedColumnx);
                     }
                  }
               }
            } else {
               criteria.transformValue();
            }
         } else {
            if (leftCriteria != null) {
               setTypeForHavingCriteria(leftCriteria, tableList);
            }

            if (rightCriteria != null) {
               setTypeForHavingCriteria(rightCriteria, tableList);
            }
         }
      }
   }

   static SASCachePlugin getQueryCache() {
      if (AppResources.DISABLE_QUERY_CACHE) {
         return null;
      } else {
         if (null == queryCache) {
            queryCache = SASCachePlugin.getSASCachePluginImpl();
         }

         return queryCache;
      }
   }

   static CacheRepository getCacheRepo() {
      if (null == cacheRepository) {
         cacheRepository = CacheManager.getCacheRepository();
      }

      return cacheRepository;
   }

   public static JSONObject queryToJson(Query query) {
      return CONVERTER.fromQuery(query);
   }

   public static Query jsonToQuery(JSONObject jsonObject) {
      return CONVERTER.toQuery(jsonObject);
   }

   public static JSONObject updateQueryToJson(UpdateQuery updateQuery) {
      return CONVERTER.fromUpdateQuery(updateQuery);
   }

   public static UpdateQuery jsonToUpdateQuery(JSONObject jsonObject) {
      return CONVERTER.toUpdateQuery(jsonObject);
   }

   public static JSONObject deleteQueryToJson(DeleteQuery deleteQuery) {
      return CONVERTER.fromDeleteQuery(deleteQuery);
   }

   public static DeleteQuery jsonToDeleteQuery(JSONObject jsonObject) {
      return CONVERTER.toDeleteQuery(jsonObject);
   }

   public static JSONObject criteriaToJson(Criteria criteria) {
      return CONVERTER.fromCriteria(criteria);
   }

   public static Criteria jsonToCriteria(JSONObject jsonObject) {
      return CONVERTER.toCriteria(jsonObject);
   }

   static {
      selectQueryTableList = new ArrayList<>();
      selectQueryTableList.add("SelectQuery");
      selectQueryTableList.add("SelectTable");
      selectQueryTableList.add("SelectColumn");
      selectQueryTableList.add("JoinTable");
      selectQueryTableList.add("JoinColumns");
      selectQueryTableList.add("JoinCriteria");
      selectQueryTableList.add("JoinRelCriteria");
      selectQueryTableList.add("Criteria");
      selectQueryTableList.add("RelationalCriteria");
      selectQueryTableList.add("SortColumn");
      selectQueryTableList = Collections.unmodifiableList(selectQueryTableList);
      initQueryCache();
   }

   private static class ColumnObjKeyTemplateHandler extends QueryUtil.TableColumnBasedTemplateHandler {
      private Map valuesForTemplates;

      ColumnObjKeyTemplateHandler(Map valuesForTemplates) {
         this.valuesForTemplates = valuesForTemplates;
      }

      @Override
      protected Object getValue(String tableName, String columnName) {
         if (this.valuesForTemplates == null) {
            return null;
         } else {
            Column column = Column.getColumn(tableName, columnName);
            return this.valuesForTemplates.get(column);
         }
      }
   }

   private static enum CriteriaType {
      WHERE,
      EXPRESSION_PARAM;
   }

   private static class DOTemplateHandler extends QueryUtil.TableColumnBasedTemplateHandler {
      private DataObject dObj;

      DOTemplateHandler(DataObject dObj) {
         this.dObj = dObj;
      }

      @Override
      protected Object getValue(String tableName, String columnName) throws QueryConstructionException {
         Object[] params = new Object[]{tableName, columnName};
         QueryUtil.OUT.entering(QueryUtil.CLASS_NAME, "The tableName and columnName received in DOTemplateHandler getValue method is {0} , {1} ", params);
         if (this.dObj == null) {
            return null;
         } else {
            try {
               Row row = this.dObj.getFirstRow(tableName);
               return row.get(columnName);
            } catch (DataAccessException var5) {
               throw new QueryConstructionException(var5.toString(), var5);
            }
         }
      }
   }

   private static class GenericTemplateHandler implements QueryUtil.TemplateHandler {
      private DataObject dObj;
      private Map valuesForTemplates;
      QueryUtil.TemplateHandler[] handlers = null;
      int len = 3;

      GenericTemplateHandler(DataObject dObj, Map valuesForTemplates) {
         this.handlers = new QueryUtil.TemplateHandler[this.len];
         this.handlers[0] = new QueryUtil.DOTemplateHandler(dObj);
         this.handlers[1] = new QueryUtil.ColumnObjKeyTemplateHandler(valuesForTemplates);
         this.handlers[2] = new QueryUtil.MapTemplateHandler(valuesForTemplates);
      }

      @Override
      public Object getValue(String templateStr) throws QueryConstructionException {
         QueryUtil.OUT.entering(QueryUtil.CLASS_NAME, "getValue", templateStr);

         for (int i = 0; i < this.len; i++) {
            Object value = this.handlers[i].getValue(templateStr);
            Object[] params = new Object[]{this.handlers[i], value};
            QueryUtil.OUT.log(Level.FINER, "Value returned is  {1} using the handler {0} ", params);
            if (value != null) {
               return value;
            }
         }

         return null;
      }
   }

   private static class MapTemplateHandler implements QueryUtil.TemplateHandler {
      private Map valuesForTemplates;

      MapTemplateHandler(Map valuesForTemplates) {
         this.valuesForTemplates = valuesForTemplates;
      }

      @Override
      public Object getValue(String template) {
         return this.valuesForTemplates.get(template);
      }
   }

   private static class SortedObject {
      int index;
      Object obj;

      SortedObject(int index, Object obj) {
         this.index = index;
         this.obj = obj;
      }

      int getIndex() {
         return this.index;
      }

      Object getObject() {
         return this.obj;
      }

      @Override
      public String toString() {
         return this.obj + "@" + this.index;
      }

      static List getSortedListOfObjects(List sortedObjectList) {
         if (sortedObjectList == null) {
            return null;
         } else {
            QueryUtil.OUT.log(Level.FINEST, "Before sorting..{0}", sortedObjectList);
            Collections.sort(sortedObjectList, QueryUtil.sortedObjectComparator);
            int size = sortedObjectList.size();
            QueryUtil.OUT.log(Level.FINEST, "After sorting..{0}", sortedObjectList);
            ArrayList list = new ArrayList(size);

            for (int i = 0; i < size; i++) {
               QueryUtil.SortedObject so = (QueryUtil.SortedObject)sortedObjectList.get(i);
               list.add(so.getObject());
            }

            return list;
         }
      }
   }

   private static class SortedObjectComparator implements Comparator {
      private SortedObjectComparator() {
      }

      @Override
      public int compare(Object vectObj1, Object vectObj2) {
         QueryUtil.SortedObject so1 = (QueryUtil.SortedObject)vectObj1;
         QueryUtil.SortedObject so2 = (QueryUtil.SortedObject)vectObj2;
         int index1 = so1.getIndex();
         int index2 = so2.getIndex();
         return index1 - index2;
      }
   }

   private abstract static class TableColumnBasedTemplateHandler implements QueryUtil.TemplateHandler {
      private TableColumnBasedTemplateHandler() {
      }

      @Override
      public Object getValue(String template) throws QueryConstructionException {
         int indexOfDot = template.indexOf(".");
         int len = template.length();
         if (indexOfDot > 0) {
            String tableName = template.substring(0, indexOfDot);
            String colName = template.substring(indexOfDot + 1, len);
            return this.getValue(tableName, colName);
         } else {
            return null;
         }
      }

      protected abstract Object getValue(String var1, String var2) throws QueryConstructionException;
   }

   private interface TemplateHandler {
      Object getValue(String var1) throws QueryConstructionException;
   }

   public interface TemplateVariableHandler {
      String getValue(String var1, Object var2);
   }
}
