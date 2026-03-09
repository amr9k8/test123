package com.adventnet.ds.query;

import java.util.Objects;

public class GroupByColumn {
   private Column column = null;
   private boolean caseSensitive;
   private boolean isAscending = true;

   public GroupByColumn(Column column, boolean caseSensitive) {
      if (column == null) {
         throw new IllegalArgumentException("column cannot be null");
      } else {
         this.column = column;
         this.caseSensitive = caseSensitive;
      }
   }

   public GroupByColumn(Column column, boolean caseSensitive, boolean isAscending) {
      if (column == null) {
         throw new IllegalArgumentException("column cannot be null");
      } else {
         this.column = column;
         this.caseSensitive = caseSensitive;
         this.isAscending = isAscending;
      }
   }

   public boolean isCaseSensitive() {
      return this.caseSensitive;
   }

   public Column getGroupByColumn() {
      return this.column;
   }

   public boolean isAscending() {
      return this.isAscending;
   }

   public void setAscending(boolean ascending) {
      this.isAscending = ascending;
   }

   @Override
   public String toString() {
      return this.column.toString();
   }

   @Override
   public int hashCode() {
      return Objects.hash(this.column, this.caseSensitive, this.isAscending);
   }

   @Override
   public boolean equals(Object obj) {
      if (obj == this) {
         return true;
      } else if (!(obj instanceof GroupByColumn)) {
         return false;
      } else {
         GroupByColumn groupByColumn = (GroupByColumn)obj;
         return this.column.equals(groupByColumn.column) && this.caseSensitive == groupByColumn.caseSensitive && this.isAscending == groupByColumn.isAscending;
      }
   }
}
