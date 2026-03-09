package com.adventnet.ds.query;

import java.io.Serializable;
import java.util.Vector;
import java.util.logging.Logger;

public class SortColumn implements Serializable {
   private static final long serialVersionUID = -6458907283560886756L;
   public static final SortColumn NULL_COLUMN = null;
   private static Logger logger = Logger.getLogger(SortColumn.class.getName());
   private Column column;
   private boolean ascending;
   private Boolean isNullsFirst = null;
   private boolean isCaseSensitive = Boolean.FALSE;
   private Vector sortOrder = null;
   int hashCode = -1;

   public SortColumn(String tableAlias, String columnName, boolean isAscending) throws IllegalArgumentException {
      this(Column.getColumn(tableAlias, columnName), isAscending);
   }

   public SortColumn(String tableAlias, String columnName, boolean isAscending, boolean isCaseSensitive, Boolean isNullsFirst) throws IllegalArgumentException {
      this(Column.getColumn(tableAlias, columnName), isAscending, isCaseSensitive, isNullsFirst);
   }

   /** @deprecated */
   public SortColumn(String tableAlias, String columnName, boolean isAscending, boolean isCaseSensitive) throws IllegalArgumentException {
      this(Column.getColumn(tableAlias, columnName), isAscending, isCaseSensitive);
   }

   public SortColumn(Column column, boolean isAscending) throws IllegalArgumentException {
      this(column, isAscending, false, null);
   }

   /** @deprecated */
   public SortColumn(Column column, boolean isAscending, boolean isCaseSensitive) throws IllegalArgumentException {
      if (column == null) {
         throw new IllegalArgumentException("column cannot be null");
      } else {
         this.column = column;
         this.ascending = isAscending;
         this.setCaseSensitive(isCaseSensitive);
      }
   }

   public SortColumn(Column column, boolean isAscending, boolean isCaseSensitive, Boolean isNullsFirst) throws IllegalArgumentException {
      if (column == null) {
         throw new IllegalArgumentException("column cannot be null");
      } else {
         this.column = column;
         this.ascending = isAscending;
         this.isCaseSensitive = isCaseSensitive;
         this.isNullsFirst = isNullsFirst;
      }
   }

   public SortColumn(String tableAlias, String columnName, String columnAlias, boolean isAscending) throws IllegalArgumentException {
      this(Column.getColumn(tableAlias, columnName, columnAlias), isAscending);
   }

   public SortColumn(String tableAlias, String columnName, String columnAlias, boolean isAscending, boolean isCaseSensitive, Boolean isNullsFirst) throws IllegalArgumentException {
      this(Column.getColumn(tableAlias, columnName, columnAlias), isAscending, isCaseSensitive, isNullsFirst);
   }

   /** @deprecated */
   public SortColumn(String tableAlias, String columnName, String columnAlias, boolean isAscending, boolean isCaseSensitive) throws IllegalArgumentException {
      this(Column.getColumn(tableAlias, columnName, columnAlias), isAscending, isCaseSensitive);
   }

   public String getColumnName() {
      return this.column.getColumnName();
   }

   public String getColumnAlias() {
      return this.column.getColumnAlias();
   }

   public String getTableAlias() {
      return this.column.getTableAlias();
   }

   public Column getColumn() {
      return this.column;
   }

   public boolean isAscending() {
      return this.ascending;
   }

   public void setAscending(boolean ascending) {
      this.ascending = ascending;
   }

   public Boolean isNullsFirst() {
      return this.isNullsFirst;
   }

   public void setSortOrder(Vector sortOrder) {
      this.sortOrder = sortOrder;
   }

   public Vector getSortOrder() {
      return this.sortOrder;
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj != null && obj instanceof SortColumn) {
         SortColumn sc = (SortColumn)obj;
         return this.column.equals(sc.column) && this.ascending == sc.ascending && this.equals(this.sortOrder, sc.sortOrder);
      } else {
         return false;
      }
   }

   @Override
   public int hashCode() {
      if (this.hashCode == -1) {
         this.hashCode = this.hashCode(this.column) + this.hashCode(this.sortOrder) + (this.ascending ? 1 : 0);
      }

      return this.hashCode;
   }

   private int hashCode(Object obj) {
      return obj != null ? obj.hashCode() : 0;
   }

   private boolean equals(Object o1, Object o2) {
      if (o1 == o2) {
         return true;
      } else {
         return o1 != null && o2 != null ? o1.equals(o2) : false;
      }
   }

   @Override
   public String toString() {
      StringBuilder sb = new StringBuilder();
      sb.append(" ORDER BY ");
      if (!(this.column instanceof Function) && !(this.column instanceof Operation)) {
         String alias = null;
         if (this.column instanceof LocaleColumn) {
            alias = ((LocaleColumn)this.column).getColumn().getColumnAlias();
         } else {
            alias = this.column.getColumnAlias();
         }

         sb.append(alias != null && alias.equals(this.column.getColumnName()) ? String.valueOf(this.column) : alias);
      } else {
         sb.append(this.column.toString());
      }

      if (this.ascending) {
         sb.append(" ASC ");
      } else {
         sb.append(" DESC ");
      }

      if (this.isNullsFirst() != null) {
         if (this.isNullsFirst()) {
            sb.append(" NULLS FIRST");
         } else {
            sb.append(" NULLS LAST");
         }
      }

      return sb.toString();
   }

   public boolean isCaseSensitive() {
      return this.isCaseSensitive;
   }

   public void setCaseSensitive(boolean isCaseSensitivity) {
      this.isCaseSensitive = isCaseSensitivity;
   }
}
