package com.adventnet.ds.query;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.util.QueryUtil;
import java.lang.reflect.Array;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.json.JSONArray;
import org.json.JSONObject;

public class QueryToJsonConverter {
   public static QueryToJsonConverter createNewQueryToJsonConverter() {
      try {
         return createNewQueryToJsonConverter((String)null);
      } catch (InstantiationException | IllegalAccessException | ClassNotFoundException var1) {
         var1.printStackTrace();
         throw new RuntimeException(var1);
      }
   }

   public static QueryToJsonConverter createNewQueryToJsonConverter(String className) throws ClassNotFoundException, InstantiationException, IllegalAccessException {
      if (className == null) {
         return new QueryToJsonConverter();
      } else {
         Class<? extends QueryToJsonConverter> clazz = (Class<? extends QueryToJsonConverter>)Thread.currentThread()
            .getContextClassLoader()
            .loadClass(className);
         return createNewQueryToJsonConverter(clazz);
      }
   }

   protected static QueryToJsonConverter createNewQueryToJsonConverter(Class<? extends QueryToJsonConverter> clazz) throws InstantiationException, IllegalAccessException {
      Objects.requireNonNull(clazz, "QueryToJsonConverter class cannot be null");
      return clazz.newInstance();
   }

   QueryToJsonConverter() {
   }

   public JSONObject fromQuery(Query query) {
      if (query instanceof SelectQuery) {
         return this.fromSelectQuery((SelectQuery)query);
      } else if (query instanceof UnionQuery) {
         return this.fromUnionQuery((UnionQuery)query);
      } else {
         throw new IllegalArgumentException();
      }
   }

   public JSONObject fromUpdateQuery(UpdateQuery updateQuery) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("query_type", "updateQuery");
      jsonObject.put("table", updateQuery.getTableName());
      jsonObject.put("updateColumns", this.fromUpdateColumns(updateQuery.getUpdateColumns()));
      if (!updateQuery.getJoins().isEmpty()) {
         jsonObject.put("join", this.fromJoins(updateQuery.getJoins()));
      }

      if (updateQuery.getCriteria() != null) {
         jsonObject.put("criteria", this.fromCriteria(updateQuery.getCriteria()));
      }

      return jsonObject;
   }

   public JSONObject fromDeleteQuery(DeleteQuery deleteQuery) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("query_type", "deleteQuery");
      jsonObject.put("table", deleteQuery.getTableName());
      if (deleteQuery.getLimit() != -1) {
         jsonObject.put("limit", deleteQuery.getLimit());
      }

      if (!deleteQuery.getJoins().isEmpty()) {
         jsonObject.put("join", this.fromJoins(deleteQuery.getJoins()));
      }

      if (deleteQuery.getCriteria() != null) {
         jsonObject.put("criteria", this.fromCriteria(deleteQuery.getCriteria()));
      }

      if (!deleteQuery.getSortColumns().isEmpty()) {
         jsonObject.put("sortColumns", this.fromSortColumns(deleteQuery.getSortColumns()));
      }

      return jsonObject;
   }

   private JSONObject fromUpdateColumns(Map<Column, Object> updateColumns) {
      Map<String, JSONObject> updateColumnsMap = new HashMap<>();

      for (Column column : updateColumns.keySet()) {
         JSONObject jsonObject = new JSONObject();
         updateColumnsMap.put(column.getColumnName(), jsonObject.put("value", this.fromValue(updateColumns.get(column))));
      }

      return new JSONObject(updateColumnsMap);
   }

   protected JSONObject fromSelectQuery(SelectQuery selectQuery) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("query_type", "selectQuery");
      jsonObject.put("table", this.fromSelectTable(selectQuery.getTableList().get(0)));
      jsonObject.put("selectColumns", this.fromColumns(selectQuery.getSelectColumns()));
      if (selectQuery.getCriteria() != null) {
         jsonObject.put("criteria", this.fromCriteria(selectQuery.getCriteria()));
      }

      if (selectQuery.getRange() != null) {
         jsonObject.put("range", this.fromRange(selectQuery.getRange()));
      }

      if (!selectQuery.getSortColumns().isEmpty()) {
         jsonObject.put("sortColumns", this.fromSortColumns(selectQuery.getSortColumns()));
      }

      if (!selectQuery.getGroupByColumns().isEmpty()) {
         jsonObject.put("groupByColumns", this.fromGroupByColumns(selectQuery.getGroupByColumns()));
      } else if (selectQuery.getGroupByClause() != null) {
         jsonObject.put("groupByClause", this.fromGroupByClause(selectQuery.getGroupByClause()));
      }

      if (!selectQuery.getJoins().isEmpty()) {
         jsonObject.put("join", this.fromJoins(selectQuery.getJoins()));
      }

      if (selectQuery.isDistinct()) {
         jsonObject.put("distinct", selectQuery.isDistinct());
      }

      if (selectQuery.getLockStatus()) {
         jsonObject.put("lock", selectQuery.getLockStatus());
      }

      if (selectQuery.isParallelSelect()) {
         jsonObject.put("parallel", selectQuery.isParallelSelect());
      }

      if (selectQuery.getParallelWorkers() > 0) {
         jsonObject.put("parallel_workers", selectQuery.getParallelWorkers());
      }

      return jsonObject;
   }

   public JSONArray fromJoins(List<Join> joins) {
      JSONArray jsonArray = new JSONArray();

      for (int i = 0; i < joins.size(); i++) {
         jsonArray.put(this.fromJoin(joins.get(i)));
      }

      return jsonArray;
   }

   public JSONObject fromJoin(Join join) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("joinType", join.getJoinType());
      jsonObject.put("referencedTable", this.fromTable(join.getReferencedTable()));
      jsonObject.put("baseTable", this.fromTable(join.getBaseTable()));
      if (join.getCriteria() != null) {
         jsonObject.put("criteria", this.fromJoinCriteria(join.getCriteria()));
      } else {
         JSONArray baseTableColumnsJsonArray = new JSONArray();
         JSONArray referencedTableColumnsJsonArray = new JSONArray();
         String[] baseTableColumns = join.getBaseTableColumns();
         String[] referencedTableColumns = join.getReferencedTableColumns();

         for (int i = 0; i < baseTableColumns.length; i++) {
            baseTableColumnsJsonArray.put(baseTableColumns[i]);
            referencedTableColumnsJsonArray.put(referencedTableColumns[i]);
         }

         jsonObject.put("baseTableColumns", baseTableColumnsJsonArray);
         jsonObject.put("referencedTableColumns", referencedTableColumnsJsonArray);
      }

      return jsonObject;
   }

   protected JSONObject fromJoinCriteria(Criteria criteria) {
      return this.fromCriteria(criteria);
   }

   protected JSONObject fromGroupByClause(GroupByClause groupByClause) {
      JSONObject jsonObject = new JSONObject();
      List groupByColumns = groupByClause.getGroupByColumns();
      if (!groupByColumns.isEmpty()) {
         jsonObject.put("columns", this.fromGroupByColumns(groupByColumns));
      }

      if (groupByClause.getCriteriaForHavingClause() != null) {
         jsonObject.put("havingCriteria", this.fromCriteria(groupByClause.getCriteriaForHavingClause()));
      }

      return jsonObject;
   }

   protected JSONArray fromGroupByColumns(List groupByColumns) {
      JSONArray groupByColumnsJson = new JSONArray();

      for (int i = 0; i < groupByColumns.size(); i++) {
         Object column = groupByColumns.get(i);
         if (column instanceof Column) {
            groupByColumnsJson.put(this.fromColumn((Column)column));
         } else if (column instanceof GroupByColumn) {
            groupByColumnsJson.put(this.fromGroupByColumn((GroupByColumn)column));
         }
      }

      return groupByColumnsJson;
   }

   protected JSONObject fromGroupByColumn(GroupByColumn groupByColumn) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("column", this.fromColumn(groupByColumn.getGroupByColumn()));
      jsonObject.put("caseSensitive", groupByColumn.isCaseSensitive());
      jsonObject.put("isAscending", groupByColumn.isAscending());
      return jsonObject;
   }

   protected JSONArray fromSortColumns(List<SortColumn> sortColumns) {
      JSONArray jsonArray = new JSONArray();

      for (int i = 0; i < sortColumns.size(); i++) {
         jsonArray.put(this.fromSortColumn(sortColumns.get(i)));
      }

      return jsonArray;
   }

   protected JSONObject fromSortColumn(SortColumn sortColumn) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("column", this.fromColumn(sortColumn.getColumn()));
      jsonObject.put("isAscending", sortColumn.isAscending());
      jsonObject.put("isCaseSensitive", sortColumn.isCaseSensitive());
      jsonObject.put("isNullsFirst", sortColumn.isNullsFirst());
      return jsonObject;
   }

   protected JSONObject fromRange(Range range) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("from", range.getStartIndex());
      jsonObject.put("count", range.getNumberOfObjects());
      return jsonObject;
   }

   public JSONObject fromCriteria(Criteria criteria) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("negated", criteria.isNegate());
      if (criteria.getLeftCriteria() == null && criteria.getRightCriteria() == null) {
         jsonObject.put("criterion", this.fromSimpleCriteria(criteria));
      } else if (criteria.getLeftCriteria() != null) {
         jsonObject.put("leftCriteria", this.fromCriteria(criteria.getLeftCriteria()));
      }

      if (criteria.getRightCriteria() != null) {
         jsonObject.put("operator", criteria.getOperator());
         jsonObject.put("rightCriteria", this.fromCriteria(criteria.getRightCriteria()));
      }

      return jsonObject;
   }

   protected JSONObject fromSimpleCriteria(Criteria criteria) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("column", this.fromColumn(criteria.getColumn()));
      jsonObject.put("comparator", criteria.getComparator());
      jsonObject.put("caseSensitive", criteria.isCaseSensitive());
      Object value = criteria.getValue();
      jsonObject.put("value", this.fromValue(value));
      return jsonObject;
   }

   private Object fromValue(Object value) {
      if (value instanceof Column || value instanceof QueryConstants.PreparedStmtConstRepr) {
         return this.convertColumnOrValueObject(value);
      } else if (value != null && value.getClass().isArray()) {
         JSONArray jsonArray = new JSONArray();
         List<String> primitiveArrayTypes = Arrays.asList("boolean[]", "byte[]", "char[]", "double[]", "float[]", "int[]", "long[]", "short[]");
         if (primitiveArrayTypes.contains(value.getClass().getCanonicalName())) {
            for (int i = 0; i < Array.getLength(value); i++) {
               jsonArray.put(Array.get(value, i));
            }
         } else {
            Object[] objectArray = (Object[])value;

            for (int i = 0; i < objectArray.length; i++) {
               jsonArray.put(this.convertColumnOrValueObject(objectArray[i]));
            }
         }

         return jsonArray;
      } else {
         return this.convertValueObject(value);
      }
   }

   protected JSONObject fromPreparedStmtConstRepr(QueryConstants.PreparedStmtConstRepr value) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("valueType", "preparedStmtConst");
      jsonObject.put("value", value.toString());
      return jsonObject;
   }

   protected Object convertColumnOrValueObject(Object object) {
      if (object instanceof Column) {
         return this.fromColumn((Column)object);
      } else {
         return object instanceof QueryConstants.PreparedStmtConstRepr
            ? this.fromPreparedStmtConstRepr((QueryConstants.PreparedStmtConstRepr)object)
            : this.convertValueObject(object);
      }
   }

   protected Object convertValueObject(Object object) {
      if (object instanceof Date && !(object instanceof java.sql.Date) && !(object instanceof Timestamp) && !(object instanceof Time)) {
         object = new java.sql.Date(((Date)object).getTime());
      }

      return object;
   }

   protected JSONArray fromColumns(List<Column> columns) {
      JSONArray jsonArray = new JSONArray();

      for (int i = 0; i < columns.size(); i++) {
         jsonArray.put(this.fromColumn(columns.get(i)));
      }

      return jsonArray;
   }

   public JSONObject fromColumn(Column column) {
      if (column instanceof DerivedColumn) {
         return this.fromDerivedColumn((DerivedColumn)column);
      } else if (column instanceof Function) {
         return this.fromFunction((Function)column);
      } else if (column instanceof Operation) {
         return this.fromOperation((Operation)column);
      } else if (column instanceof CaseExpression) {
         return this.fromCaseExpression((CaseExpression)column);
      } else {
         return column instanceof LocaleColumn ? this.fromLocaleColumn((LocaleColumn)column) : this.fromSimpleColumn(column);
      }
   }

   protected JSONObject fromSimpleColumn(Column column) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("column_type", "column");
      jsonObject.put("tableAlias", column.getTableAlias());
      jsonObject.put("columnName", column.getColumnName());
      if (column.getColumnAlias() != null && !column.getColumnAlias().equals(column.getColumnName())) {
         jsonObject.put("columnAlias", column.getColumnAlias());
      }

      if (column.getColumnIndex() != -1) {
         jsonObject.put("columnIndex", column.getColumnIndex());
      }

      jsonObject.put("dataType", column.getDataType());
      int type = column.getType();
      if (type != 1111) {
         jsonObject.put("type", type);
      }

      if (column.getFunction() != 0) {
         jsonObject.put("function", column.getFunction());
         jsonObject.put("function_column", this.fromColumn(column.getColumn()));
      }

      return jsonObject;
   }

   protected JSONObject fromLocaleColumn(LocaleColumn localeColumn) {
      JSONObject jsonObject = this.fromSimpleColumn(localeColumn);
      jsonObject.put("column_type", "locale_column");
      jsonObject.put("locale", localeColumn.getLocale().toLanguageTag());
      jsonObject.put("column", this.fromColumn(localeColumn.getColumn()));
      return jsonObject;
   }

   protected JSONObject fromCaseExpression(CaseExpression caseExpression) {
      JSONObject jsonObject = this.fromSimpleColumn(caseExpression);
      jsonObject.put("column_type", "case_expression");
      List<CaseExpression.WhenExpr> whenExpressions = caseExpression.getWhenExpressions();
      if (!whenExpressions.isEmpty()) {
         jsonObject.put("when", this.fromWhenExpressions(whenExpressions));
      }

      Object elseVal = caseExpression.getElseVal();
      if (elseVal != null) {
         if (elseVal instanceof Column) {
            jsonObject.put("elseVal", this.fromColumn((Column)elseVal));
         } else {
            jsonObject.put("elseVal", elseVal);
         }
      }

      Criteria expr = caseExpression.getExpr();
      if (expr != null) {
         jsonObject.put("expr", this.fromWhenExpressionCriteria(expr));
      }

      jsonObject.put("withCriteria", caseExpression.useAddWhen_With_Criteria);
      return jsonObject;
   }

   protected JSONObject fromWhenExpressionCriteria(Criteria expr) {
      return this.fromCriteria(expr);
   }

   protected JSONArray fromWhenExpressions(List<CaseExpression.WhenExpr> whenExpressions) {
      JSONArray jsonArray = new JSONArray();

      for (int i = 0; i < whenExpressions.size(); i++) {
         jsonArray.put(this.fromWhenExpression(whenExpressions.get(i)));
      }

      return jsonArray;
   }

   protected JSONObject fromWhenExpression(CaseExpression.WhenExpr whenExpr) {
      JSONObject jsonObject = new JSONObject();
      if (whenExpr.value != null) {
         if (whenExpr.value instanceof Column) {
            jsonObject.put("value", this.fromWhenExpressionColumn((Column)whenExpr.value));
         } else {
            jsonObject.put("value", whenExpr.value);
         }
      }

      if (whenExpr.expr != null) {
         if (whenExpr.expr instanceof Column) {
            jsonObject.put("expr", this.fromWhenExpressionColumn((Column)whenExpr.value));
         } else if (whenExpr.expr instanceof Criteria) {
            jsonObject.put("expr", this.fromWhenExpressionCriteria((Criteria)whenExpr.expr));
         } else {
            jsonObject.put("expr", whenExpr.expr);
         }
      }

      return jsonObject;
   }

   protected JSONObject fromWhenExpressionColumn(Column column) {
      return this.fromColumn(column);
   }

   protected JSONObject fromOperation(Operation operation) {
      JSONObject jsonObject = this.fromSimpleColumn(operation);
      jsonObject.put("column_type", "operation");
      jsonObject.put("operationType", String.valueOf(operation.getOperation()));
      Object lhsArg = operation.getLHSArgument();
      if (lhsArg instanceof Column) {
         jsonObject.put("lhsArg", this.fromColumn((Column)lhsArg));
      } else {
         jsonObject.put("lhsArg", lhsArg);
      }

      Object rhsArg = operation.getRHSArgument();
      if (rhsArg instanceof Column) {
         jsonObject.put("rhsArg", this.fromColumn((Column)rhsArg));
      } else {
         jsonObject.put("rhsArg", rhsArg);
      }

      return jsonObject;
   }

   protected JSONObject fromFunction(Function function) {
      JSONObject jsonObject = this.fromSimpleColumn(function);
      jsonObject.put("column_type", "function");
      jsonObject.put("functionName", function.getFunctionName());
      JSONArray argumentjsonArray = new JSONArray();
      Object[] functionArgs = function.getFunctionArguments();

      for (int i = 0; i < functionArgs.length; i++) {
         Object obj = functionArgs[i];
         if (obj instanceof Column) {
            argumentjsonArray.put(this.fromColumn((Column)obj));
         } else if (obj instanceof Function.ReservedParameter) {
            argumentjsonArray.put(this.fromReservedParameter((Function.ReservedParameter)obj));
         } else {
            argumentjsonArray.put(obj);
         }
      }

      jsonObject.put("arguments", argumentjsonArray);
      return jsonObject;
   }

   protected JSONObject fromReservedParameter(Function.ReservedParameter reservedParameter) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("reserved_parameter", reservedParameter.getParamValue());
      return jsonObject;
   }

   protected JSONObject fromDerivedColumn(DerivedColumn derivedColumn) {
      JSONObject jsonObject = this.fromSimpleColumn(derivedColumn);
      jsonObject.put("column_type", "derived_column");
      jsonObject.put("subQuery", this.fromQuery(derivedColumn.getSubQuery()));
      return jsonObject;
   }

   protected JSONObject fromSelectTable(Table table) {
      return this.fromTable(table);
   }

   protected JSONObject fromTable(Table table) {
      if (table instanceof DerivedTable) {
         return this.fromDerivedTable((DerivedTable)table);
      } else {
         return table instanceof CommonTableExpression ? this.fromCommonTableExpression((CommonTableExpression)table) : this.fromSimpleTable(table);
      }
   }

   protected JSONObject fromSimpleTable(Table table) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("tableName", table.getTableName());
      if (!Objects.equals(table.getTableName(), table.getTableAlias())) {
         jsonObject.put("tableAlias", table.getTableAlias());
      }

      return jsonObject;
   }

   protected JSONObject fromDerivedTable(DerivedTable derivedTable) {
      JSONObject jsonObject = this.fromSimpleTable(derivedTable);
      jsonObject.put("tabletype", "derivedTable");
      jsonObject.put("subQuery", this.fromQuery(derivedTable.getSubQuery()));
      return jsonObject;
   }

   protected JSONObject fromCommonTableExpression(CommonTableExpression commonTableExpression) {
      JSONObject jsonObject = this.fromSimpleTable(commonTableExpression);
      jsonObject.put("tabletype", "commonTableExpression");
      if (!commonTableExpression.getColumns().isEmpty()) {
         jsonObject.put("cte_column", new JSONArray(commonTableExpression.getColumns()));
      }

      jsonObject.put("subQuery", this.fromQuery(commonTableExpression.getQuery()));
      jsonObject.put("recursion", commonTableExpression.isRecursion());
      return jsonObject;
   }

   protected JSONObject fromUnionQuery(UnionQuery unionQuery) {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("query_type", "unionQuery");
      jsonObject.put("leftQuery", this.fromQuery(unionQuery.getLeftQuery()));
      jsonObject.put("rightQuery", this.fromQuery(unionQuery.getRightQuery()));
      jsonObject.put("retainDuplicateRows", unionQuery.isRetainDuplicateRows());
      if (unionQuery.getRange() != null) {
         jsonObject.put("range", this.fromRange(unionQuery.getRange()));
      }

      if (!unionQuery.getSortColumns().isEmpty()) {
         jsonObject.put("sortColumns", this.fromSortColumns(unionQuery.getSortColumns()));
      }

      return jsonObject;
   }

   public Query toQuery(JSONObject jsonObject) {
      if (jsonObject.get("query_type").equals("selectQuery")) {
         return this.toSelectQuery(jsonObject);
      } else if (jsonObject.get("query_type").equals("unionQuery")) {
         return this.toUnionQuery(jsonObject);
      } else {
         throw new IllegalArgumentException();
      }
   }

   public UpdateQueryImpl toUpdateQuery(JSONObject jsonObject) {
      if (!jsonObject.get("query_type").equals("updateQuery")) {
         throw new IllegalArgumentException("JSON Object does not have update query");
      } else {
         String tableName = String.valueOf(jsonObject.get("table"));
         UpdateQueryImpl updateQuery = new UpdateQueryImpl(tableName);
         JSONObject updateColumnsJsonObject = jsonObject.getJSONObject("updateColumns");

         for (String column : updateColumnsJsonObject.keySet()) {
            Object value;
            if (updateColumnsJsonObject.getJSONObject(column).has("value")) {
               try {
                  value = this.toValue(updateColumnsJsonObject.getJSONObject(column).get("value"), Column.getColumn(tableName, column).getDataType());
               } catch (Exception var9) {
                  throw new RuntimeException(var9);
               }
            } else {
               value = null;
            }

            updateQuery.setUpdateColumn(column, value);
         }

         if (jsonObject.has("join")) {
            JSONArray jsonArray = jsonObject.getJSONArray("join");
            List<Join> joins = this.toJoins(jsonArray);
            joins.forEach(updateQuery::addJoin);
         }

         if (jsonObject.has("criteria")) {
            updateQuery.setCriteria(this.toCriteria(jsonObject.getJSONObject("criteria")));
         }

         return updateQuery;
      }
   }

   public DeleteQueryImpl toDeleteQuery(JSONObject jsonObject) {
      if (!jsonObject.get("query_type").equals("deleteQuery")) {
         throw new IllegalArgumentException("JSON Object does not have delete query");
      } else {
         String tableName = String.valueOf(jsonObject.get("table"));
         DeleteQueryImpl deleteQuery = new DeleteQueryImpl(tableName);
         if (jsonObject.has("join")) {
            JSONArray jsonArray = jsonObject.getJSONArray("join");
            List<Join> joins = this.toJoins(jsonArray);
            joins.forEach(deleteQuery::addJoin);
         }

         if (jsonObject.has("criteria")) {
            deleteQuery.setCriteria(this.toCriteria(jsonObject.getJSONObject("criteria")));
         }

         if (jsonObject.has("limit")) {
            deleteQuery.setLimit(jsonObject.getInt("limit"));
         }

         if (jsonObject.has("sortColumns")) {
            JSONArray jsonArray = jsonObject.getJSONArray("sortColumns");
            List<SortColumn> sortColumns = this.toSortColumns(jsonArray);
            deleteQuery.addSortColumns(sortColumns);
         }

         return deleteQuery;
      }
   }

   protected UnionQueryImpl toUnionQuery(JSONObject jsonObject) {
      Query leftQuery = this.toQuery(jsonObject.getJSONObject("leftQuery"));
      Query rightQuery = this.toQuery(jsonObject.getJSONObject("rightQuery"));
      boolean retainDuplicateRows = jsonObject.getBoolean("retainDuplicateRows");
      UnionQueryImpl uq = new UnionQueryImpl(leftQuery, rightQuery, retainDuplicateRows);
      if (jsonObject.has("range")) {
         uq.setRange(this.toRange(jsonObject.getJSONObject("range")));
      }

      if (jsonObject.has("sortColumns")) {
         JSONArray jsonArray = jsonObject.getJSONArray("sortColumns");
         List<SortColumn> sortColumns = this.toSortColumns(jsonArray);
         sortColumns.forEach(uq::addSortColumn);
      }

      return uq;
   }

   protected List<SortColumn> toSortColumns(JSONArray jsonArray) {
      List<SortColumn> sortColumns = new ArrayList<>(jsonArray.length());

      for (int i = 0; i < jsonArray.length(); i++) {
         sortColumns.add(this.toSortColumn(jsonArray.getJSONObject(i)));
      }

      return sortColumns;
   }

   protected SortColumn toSortColumn(JSONObject jsonObject) {
      Column column = this.toColumn(jsonObject.getJSONObject("column"));
      boolean ascending = jsonObject.getBoolean("isAscending");
      boolean caseSensitive = false;
      if (jsonObject.has("isCaseSensitive")) {
         caseSensitive = jsonObject.getBoolean("isCaseSensitive");
      }

      Boolean isNullsFirst = null;
      if (jsonObject.has("isNullsFirst")) {
         isNullsFirst = jsonObject.getBoolean("isNullsFirst");
      }

      return new SortColumn(column, ascending, caseSensitive, isNullsFirst);
   }

   public Column toColumn(JSONObject jsonObject) {
      String columnType = jsonObject.getString("column_type");
      switch (columnType) {
         case "function":
            return this.toFunction(jsonObject);
         case "operation":
            return this.toOperation(jsonObject);
         case "derived_column":
            return this.toDerivedColumn(jsonObject);
         case "case_expression":
            return this.toCaseExpression(jsonObject);
         case "locale_column":
            return this.toLocaleColumn(jsonObject);
         default:
            if (jsonObject.has("function")) {
               Column subColumn = this.generateColumn(jsonObject.getJSONObject("function_column"));
               Column column = this.generateColumn(jsonObject);
               column.setFunction(jsonObject.getInt("function"));
               column.setColumn(subColumn);
               return column;
            } else {
               return this.generateColumn(jsonObject);
            }
      }
   }

   protected LocaleColumn toLocaleColumn(JSONObject jsonObject) {
      String localeLanguageTag = jsonObject.getString("locale");
      Locale locale = Locale.forLanguageTag(localeLanguageTag);
      Column column = this.toColumn(jsonObject.getJSONObject("column"));
      LocaleColumn localeColumn = new LocaleColumn(column, locale);
      this.generateColumn(localeColumn, jsonObject);
      return localeColumn;
   }

   protected CaseExpression toCaseExpression(JSONObject jsonObject) {
      String columnAlias;
      if (jsonObject.has("columnAlias")) {
         columnAlias = jsonObject.getString("columnAlias");
      } else {
         columnAlias = jsonObject.getString("columnName");
      }

      CaseExpression caseExpression;
      if (jsonObject.has("expr")) {
         Criteria expr = this.tocaseExpressionCriteria(jsonObject.getJSONObject("expr"));
         caseExpression = new CaseExpression(expr, columnAlias);
      } else {
         caseExpression = new CaseExpression(columnAlias);
         boolean whenWithCriteria = false;
         if (jsonObject.has("withCriteria")) {
            whenWithCriteria = jsonObject.getBoolean("withCriteria");
         }

         if (whenWithCriteria) {
            caseExpression.useAddWhen_With_Criteria = true;
         } else {
            caseExpression.useAddWhen_WO_Criteria = true;
            caseExpression.useAddWhen_With_Criteria = false;
         }
      }

      this.generateColumn(caseExpression, jsonObject);
      int ceType = jsonObject.getInt("type");
      if (jsonObject.has("when")) {
         JSONArray jsonArray = jsonObject.getJSONArray("when");

         for (int i = 0; i < jsonArray.length(); i++) {
            JSONObject jo = jsonArray.getJSONObject(i);
            Object value = null;
            if (jo.has("value")) {
               value = this.getAsColumnOrObject(jo.get("value"));
            }

            if (caseExpression.useAddWhen_With_Criteria) {
               Criteria expr = null;
               if (jo.has("expr")) {
                  expr = this.toCriteria(jo.getJSONObject("expr"));
               }

               caseExpression.addWhen(expr, value);
            } else {
               Object expr = null;
               if (jo.has("expr")) {
                  expr = this.getAsColumnOrObject(jo.get("expr"));
               }

               caseExpression.addWhen(expr, value);
            }

            if (ceType != -1 && caseExpression.getType() == -1) {
               caseExpression.validateValue(value);
            }
         }
      }

      if (jsonObject.has("elseVal")) {
         Object elseVal = this.getAsColumnOrObject(jsonObject.get("elseVal"));
         caseExpression.elseVal(elseVal);
         if (ceType != -1 && caseExpression.getType() == -1) {
            caseExpression.validateValue(elseVal);
         }
      }

      return caseExpression;
   }

   protected Criteria tocaseExpressionCriteria(JSONObject jsonObject) {
      return this.toCriteria(jsonObject);
   }

   protected DerivedColumn toDerivedColumn(JSONObject jsonObject) {
      String columnName = jsonObject.getString("columnName");
      Query subQuery = this.toQuery(jsonObject.getJSONObject("subQuery"));
      DerivedColumn dc = new DerivedColumn(columnName, (SelectQuery)subQuery);
      this.generateColumn(dc, jsonObject);
      return dc;
   }

   protected Operation toOperation(JSONObject jsonObject) {
      Object lhsArg = this.getAsColumnOrObject(jsonObject.get("lhsArg"));
      Object rhsArg = this.getAsColumnOrObject(jsonObject.get("rhsArg"));
      Operation.operationType opType = Operation.operationType.valueOf(jsonObject.getString("operationType"));
      Operation operation = new Operation(opType, lhsArg, rhsArg);
      this.generateColumn(operation, jsonObject);
      return operation;
   }

   protected Function toFunction(JSONObject jsonObject) {
      String functionName = jsonObject.getString("functionName");
      Object[] args;
      if (jsonObject.has("arguments")) {
         JSONArray argumentjsonArray = jsonObject.getJSONArray("arguments");
         args = new Object[argumentjsonArray.length()];

         for (int i = 0; i < argumentjsonArray.length(); i++) {
            args[i] = this.getAsColumnOrObjectOrReserved(argumentjsonArray.get(i));
         }
      } else {
         args = new Object[0];
      }

      Function function = new Function(functionName, args);
      this.generateColumn(function, jsonObject);
      return function;
   }

   protected Column generateColumn(JSONObject jsonObject) {
      Column column = new Column();
      this.generateColumn(column, jsonObject);
      return column;
   }

   protected void generateColumn(Column column, JSONObject jsonObject) {
      if (jsonObject.has("tableAlias")) {
         column.setTableAlias(jsonObject.getString("tableAlias"));
      }

      if (jsonObject.has("columnName")) {
         column.setColumnName(jsonObject.getString("columnName"));
      }

      if (jsonObject.has("columnAlias")) {
         column.setColumnAlias(jsonObject.getString("columnAlias"));
      } else if (jsonObject.has("columnName")) {
         column.setColumnAlias(jsonObject.getString("columnName"));
      }

      if (jsonObject.has("columnIndex")) {
         column.setColumnIndex(jsonObject.getInt("columnIndex"));
      }

      if (jsonObject.has("dataType")) {
         column.setDataType(jsonObject.getString("dataType"));
      }

      if (jsonObject.has("type")) {
         column.setType(jsonObject.getInt("type"));
      }
   }

   protected Range toRange(JSONObject jsonObject) {
      int startIndex = jsonObject.getInt("from");
      int numOfObjects = jsonObject.getInt("count");
      return new Range(startIndex, numOfObjects);
   }

   protected SelectQueryImpl toSelectQuery(JSONObject jsonObject) {
      Table table = this.toTable(jsonObject.getJSONObject("table"));
      SelectQueryImpl sq = new SelectQueryImpl(table);
      JSONArray selectColumnsJson = jsonObject.getJSONArray("selectColumns");
      List<Column> selectColumns = this.toColumns(selectColumnsJson);
      selectColumns.forEach(sq::addSelectColumn);
      if (jsonObject.has("criteria")) {
         sq.setCriteria(this.toCriteria(jsonObject.getJSONObject("criteria")));
      }

      if (jsonObject.has("range")) {
         sq.setRange(this.toRange(jsonObject.getJSONObject("range")));
      }

      if (jsonObject.has("sortColumns")) {
         JSONArray jsonArray = jsonObject.getJSONArray("sortColumns");
         List<SortColumn> sortColumns = this.toSortColumns(jsonArray);
         sq.addSortColumns(sortColumns);
      }

      if (jsonObject.has("groupByClause")) {
         sq.setGroupByClause(this.toGroupByClause(jsonObject.getJSONObject("groupByClause")));
      } else if (jsonObject.has("groupByColumns")) {
         JSONArray groupByColumnsJson = jsonObject.getJSONArray("groupByColumns");
         List<?> groupByColumns = this.toGroupyByColumns(groupByColumnsJson);
         sq.addGroupByColumns(groupByColumns);
      }

      if (jsonObject.has("join")) {
         JSONArray jsonArray = jsonObject.getJSONArray("join");
         List<Join> joins = this.toJoins(jsonArray);
         joins.forEach(sq::addJoin);
      }

      if (jsonObject.has("distinct")) {
         sq.setDistinct(jsonObject.getBoolean("distinct"));
      }

      if (jsonObject.has("lock")) {
         sq.setLock(jsonObject.getBoolean("lock"));
      }

      if (jsonObject.has("parallel_workers")) {
         sq.setParallelSelect(jsonObject.getBoolean("parallel"), jsonObject.getInt("parallel_workers"));
      }

      return sq;
   }

   protected List<Column> toColumns(JSONArray selectColumnsJson) {
      List<Column> columns = new ArrayList<>(selectColumnsJson.length());

      for (int i = 0; i < selectColumnsJson.length(); i++) {
         columns.add((Column)this.getAsColumnOrObject(selectColumnsJson.get(i)));
      }

      return columns;
   }

   public List<Join> toJoins(JSONArray jsonArray) {
      List<Join> joins = new ArrayList<>(jsonArray.length());

      for (int i = 0; i < jsonArray.length(); i++) {
         JSONObject joinJson = jsonArray.getJSONObject(i);
         joins.add(this.toJoin(joinJson));
      }

      return joins;
   }

   public Join toJoin(JSONObject jsonObject) {
      Table referencedTable = this.toTable(jsonObject.getJSONObject("referencedTable"));
      Table baseTable = this.toTable(jsonObject.getJSONObject("baseTable"));
      int joinType = jsonObject.getInt("joinType");
      Join join;
      if (jsonObject.has("criteria")) {
         Criteria criteria = this.toJoinCriteria(jsonObject.getJSONObject("criteria"));
         join = new Join(baseTable, referencedTable, criteria, joinType);
      } else {
         JSONArray baseTableColumnsJsonArray = jsonObject.getJSONArray("baseTableColumns");
         JSONArray referencedTableColumnsJsonArray = jsonObject.getJSONArray("referencedTableColumns");
         String[] baseTableColumns = new String[baseTableColumnsJsonArray.length()];
         String[] referencedTableColumns = new String[referencedTableColumnsJsonArray.length()];

         for (int i = 0; i < baseTableColumns.length; i++) {
            baseTableColumns[i] = baseTableColumnsJsonArray.getString(i);
            referencedTableColumns[i] = referencedTableColumnsJsonArray.getString(i);
         }

         join = new Join(baseTable, referencedTable, baseTableColumns, referencedTableColumns, joinType);
      }

      return join;
   }

   protected Criteria toJoinCriteria(JSONObject jsonObject) {
      return this.toCriteria(jsonObject);
   }

   protected List<?> toGroupyByColumns(JSONArray groupByColumnsJson) {
      List groupByColumns = new ArrayList(groupByColumnsJson.length());

      for (int i = 0; i < groupByColumnsJson.length(); i++) {
         Object columnObject = this.getAsColumnOrObject(groupByColumnsJson.get(i));
         if (columnObject instanceof Column) {
            groupByColumns.add(columnObject);
         } else {
            groupByColumns.add(this.toGroupyByColumn((JSONObject)columnObject));
         }
      }

      return groupByColumns;
   }

   protected GroupByColumn toGroupyByColumn(JSONObject jsonObject) {
      Column column = this.toColumn(jsonObject.getJSONObject("column"));
      boolean caseSensitive = jsonObject.getBoolean("caseSensitive");
      if (jsonObject.has("isAscending")) {
         boolean isAscending = jsonObject.getBoolean("isAscending");
         return new GroupByColumn(column, caseSensitive, isAscending);
      } else {
         return new GroupByColumn(column, caseSensitive);
      }
   }

   protected GroupByClause toGroupByClause(JSONObject jsonObject) {
      Criteria criteria = null;
      if (jsonObject.has("havingCriteria")) {
         criteria = this.toGroupByCriteria(jsonObject.getJSONObject("havingCriteria"));
      }

      JSONArray groupByColumnsJson = jsonObject.getJSONArray("columns");
      List groupByColumns = this.toGroupyByColumns(groupByColumnsJson);
      return new GroupByClause(groupByColumns, criteria);
   }

   protected Criteria toGroupByCriteria(JSONObject jsonObject) {
      return this.toCriteria(jsonObject);
   }

   public Criteria toCriteria(JSONObject jsonObject) {
      Criteria c;
      if (jsonObject.has("criterion")) {
         JSONObject criterionJsonObject = jsonObject.getJSONObject("criterion");
         c = this.toSimpleCriteria(criterionJsonObject);
      } else {
         String operator = jsonObject.getString("operator");
         Criteria leftCriteria = this.toCriteria(jsonObject.getJSONObject("leftCriteria"));
         Criteria rightCriteria = this.toCriteria(jsonObject.getJSONObject("rightCriteria"));
         c = !operator.equals(" AND ") && !operator.equals(" AND ".trim()) ? leftCriteria.or(rightCriteria) : leftCriteria.and(rightCriteria);
      }

      return jsonObject.has("negated") && jsonObject.getBoolean("negated") ? c.negate() : c;
   }

   protected Criteria toSimpleCriteria(JSONObject jsonObject) {
      try {
         Column column = this.toColumn(jsonObject.getJSONObject("column"));
         String dataType = column.getDataType();
         int comparator = jsonObject.getInt("comparator");
         boolean caseSensitive = jsonObject.getBoolean("caseSensitive");
         Object value;
         if (jsonObject.has("value")) {
            value = this.toValue(jsonObject.get("value"), dataType);
         } else {
            value = null;
         }

         return new Criteria(column, value, comparator, caseSensitive);
      } catch (Exception var8) {
         throw new RuntimeException(var8);
      }
   }

   private Object toValue(Object valueObject, String dataType) throws Exception {
      Object value;
      if (valueObject instanceof JSONObject) {
         value = this.getAsColumnOrObject(valueObject);
      } else if (valueObject instanceof JSONArray) {
         JSONArray valueArray = (JSONArray)valueObject;
         Object[] values = new Object[valueArray.length()];
         if (dataType == null) {
            for (int i = 0; i < values.length; i++) {
               if (!valueArray.isNull(i)) {
                  values[i] = this.getAsColumnOrObject(valueArray.get(i));
               }
            }

            value = values;
         } else {
            boolean isTransformed = false;

            for (int ix = 0; ix < values.length; ix++) {
               if (!valueArray.isNull(ix)) {
                  values[ix] = this.getAsColumnOrObject(valueArray.get(ix));
                  if (values[ix] instanceof Column || values[ix] instanceof QueryConstants.PreparedStmtConstRepr) {
                     isTransformed = true;
                  } else if (values[ix] instanceof String && this.isTemplateValue((String)values[ix])) {
                     isTransformed = true;
                  }
               }
            }

            if (isTransformed) {
               for (int ixx = 0; ixx < values.length; ixx++) {
                  Object v = values[ixx];
                  if (v != null && !(v instanceof Column) && (!(v instanceof String) || !this.isTemplateValue((String)v))) {
                     values[ixx] = MetaDataUtil.convert(v.toString(), dataType);
                  }
               }

               value = values;
            } else {
               String[] valuesAsArray = new String[values.length];

               for (int ixxx = 0; ixxx < values.length; ixxx++) {
                  valuesAsArray[ixxx] = values[ixxx] == null ? null : values[ixxx].toString();
               }

               value = QueryUtil.getArray(valuesAsArray, dataType);
            }
         }
      } else if (valueObject instanceof String) {
         if (dataType == null) {
            value = valueObject;
         } else {
            String strValue = (String)valueObject;
            if (this.isTemplateValue(strValue)) {
               value = strValue;
            } else {
               value = MetaDataUtil.convert(strValue, dataType);
            }
         }
      } else {
         value = valueObject;
      }

      return value;
   }

   private boolean isTemplateValue(String strValue) {
      return strValue.startsWith("${") && strValue.endsWith("}");
   }

   protected Table toTable(JSONObject jsonObject) {
      if (jsonObject.has("tabletype")) {
         if (jsonObject.get("tabletype").equals("commonTableExpression")) {
            return this.toCommonTableExpression(jsonObject);
         }

         if (jsonObject.get("tabletype").equals("derivedTable")) {
            return this.toDerivedTable(jsonObject);
         }
      } else {
         if (jsonObject.has("subQuery")) {
            return this.toDerivedTable(jsonObject);
         }

         if (jsonObject.has("tableAlias")) {
            return new Table(jsonObject.getString("tableName"), jsonObject.getString("tableAlias"));
         }
      }

      return new Table(jsonObject.getString("tableName"));
   }

   protected DerivedTable toDerivedTable(JSONObject jsonObject) {
      Query subQuery = this.toQuery(jsonObject.getJSONObject("subQuery"));
      String tableAlias;
      if (jsonObject.has("tableAlias")) {
         tableAlias = jsonObject.getString("tableAlias");
      } else {
         tableAlias = jsonObject.getString("tableName");
      }

      return new DerivedTable(tableAlias, subQuery);
   }

   protected CommonTableExpression toCommonTableExpression(JSONObject jsonObject) {
      Query query = this.toQuery(jsonObject.getJSONObject("subQuery"));
      String tableAlias;
      if (jsonObject.has("tableAlias")) {
         tableAlias = jsonObject.getString("tableAlias");
      } else {
         tableAlias = jsonObject.getString("tableName");
      }

      List<String> strings = new ArrayList<>();
      if (jsonObject.has("cte_column")) {
         JSONArray jsonArray = jsonObject.getJSONArray("cte_column");
         strings = jsonArray.toList().stream().map(obj -> {
            return String.valueOf(obj);
         }).collect(Collectors.toList());
      }

      return new CommonTableExpression(tableAlias, strings, query, jsonObject.getBoolean("recursion"));
   }

   protected Object getAsColumnOrObjectOrReserved(Object object) {
      return object instanceof JSONObject && ((JSONObject)object).has("reserved_parameter")
         ? new Function.ReservedParameter(((JSONObject)object).getString("reserved_parameter"))
         : this.getAsColumnOrObject(object);
   }

   protected Object getAsColumnOrObject(Object object) {
      if (object instanceof JSONObject) {
         JSONObject jo = (JSONObject)object;
         if (jo.has("valueType")) {
            if (jo.getString("valueType").equals("preparedStmtConst")) {
               return QueryConstants.PREPARED_STMT_CONST;
            }

            throw new IllegalStateException("Unknown valueType : " + jo.getString("valueType"));
         }

         if (jo.has("column_type")) {
            return this.toColumn(jo);
         }
      }

      return object instanceof JSONObject && ((JSONObject)object).has("column_type") ? this.toColumn((JSONObject)object) : object;
   }
}
