package com.adventnet.ds.query;

import com.adventnet.db.api.RelationalAPI;
import java.util.ArrayList;
import java.util.List;

public class SQBuilder {
   private SelectQuery squery = null;
   private List<Column> groupByColumns;
   private Criteria havingCriteria;

   public SQBuilder(String tableName) {
      this.squery = new SelectQueryImpl(Table.getTable(tableName));
   }

   public SQBuilder(String tableName, String tableAlias) {
      this.squery = new SelectQueryImpl(Table.getTable(tableName, tableAlias));
   }

   public SQBuilder selectAll() {
      return this.select(new Column(null, "*"));
   }

   public SQBuilder select(String tableName, String columnName) {
      return this.select(Column.getColumn(tableName, columnName));
   }

   public SQBuilder select(String tableName, String columnName, String columnAlias) {
      return this.select(Column.getColumn(tableName, columnName, columnAlias));
   }

   public SQBuilder select(Column column) {
      this.squery.addSelectColumn(column);
      return this;
   }

   public SQBuilder innerJoin(String baseTableName, String referencedTableName, String baseColumnName, String referencedColumnName) {
      return this.innerJoin(baseTableName, referencedTableName, new String[]{baseColumnName}, new String[]{referencedColumnName});
   }

   public SQBuilder innerJoin(String baseTableName, String referencedTableName, String[] baseColumnNames, String[] referencedColumnNames) {
      Join j = new Join(baseTableName, referencedTableName, baseColumnNames, referencedColumnNames, 2);
      this.squery.addJoin(j);
      return this;
   }

   public SQBuilder leftJoin(String baseTableName, String referencedTableName, String baseColumnName, String referencedColumnName) {
      return this.leftJoin(baseTableName, referencedTableName, new String[]{baseColumnName}, new String[]{referencedColumnName});
   }

   public SQBuilder leftJoin(String baseTableName, String referencedTableName, String[] baseColumnNames, String[] referencedColumnNames) {
      Join j = new Join(baseTableName, referencedTableName, baseColumnNames, referencedColumnNames, 1);
      this.squery.addJoin(j);
      return this;
   }

   public SQBuilder join(Join join) {
      this.squery.addJoin(join);
      return this;
   }

   public SQBuilder where(Column column, int operator, Object value) {
      return this.where(new Criteria(column, value, operator));
   }

   public SQBuilder whereAllOf(Criteria... criterions) {
      Criteria c = new Criteria();

      for (Criteria criterion : criterions) {
         c.and(criterion);
      }

      return this.where(c);
   }

   public SQBuilder whereAnyOf(Criteria... criterions) {
      Criteria c = new Criteria();

      for (Criteria criterion : criterions) {
         c.or(criterion);
      }

      return this.where(c);
   }

   public SQBuilder where(Criteria criteria) {
      this.squery.setCriteria(criteria);
      return this;
   }

   public SQBuilder groupBy(String tableName, String columnName) {
      return this.groupBy(Column.getColumn(tableName, columnName));
   }

   public SQBuilder groupBy(Column column) {
      if (this.groupByColumns == null) {
         this.groupByColumns = new ArrayList<>();
      }

      this.groupByColumns.add(column);
      return this;
   }

   public SQBuilder having(Column column, int operator, Object value) {
      return this.having(new Criteria(column, value, operator));
   }

   public SQBuilder having(Criteria havingCriteria) {
      if (this.groupByColumns == null) {
         throw new IllegalStateException("Seems having() is invoked before invoking groupBy(). Not Allowed");
      } else {
         this.havingCriteria = havingCriteria;
         return this;
      }
   }

   public SQBuilder orderByAsc(String tableName, String columnName) {
      return this.orderByAsc(Column.getColumn(tableName, columnName));
   }

   public SQBuilder orderByAsc(Column column) {
      this.squery.addSortColumn(new SortColumn(column, true));
      return this;
   }

   public SQBuilder orderByDesc(String tableName, String columnName) {
      return this.orderByDesc(Column.getColumn(tableName, columnName));
   }

   public SQBuilder orderByDesc(Column column) {
      this.squery.addSortColumn(new SortColumn(column, false));
      return this;
   }

   public SQBuilder limit(int noOfObject) {
      return this.limit(1, noOfObject);
   }

   public SQBuilder limit(int startIndex, int noOfObjects) {
      this.squery.setRange(new Range(startIndex, noOfObjects));
      return this;
   }

   public SelectQuery toSelectQuery() {
      if (this.groupByColumns != null) {
         this.squery.setGroupByClause(new GroupByClause(this.groupByColumns, this.havingCriteria));
      }

      return this.squery;
   }

   public String toSqlString() {
      try {
         return RelationalAPI.getInstance().getSelectSQL(this.toSelectQuery());
      } catch (QueryConstructionException var2) {
         throw new RuntimeException("Problem while generating SQL string", var2);
      }
   }
}
