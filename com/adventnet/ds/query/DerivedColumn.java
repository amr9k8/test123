package com.adventnet.ds.query;

import java.io.Serializable;

public class DerivedColumn extends Column implements Serializable, Cloneable {
   private static final long serialVersionUID = 1608416054029634478L;
   private Query subQuery = null;

   public DerivedColumn(String columnName, SelectQuery subQuery) throws IllegalArgumentException {
      super(null, columnName);
      this.subQuery = subQuery;
      if (subQuery.getSelectColumns().size() > 1) {
         throw new IllegalArgumentException("Column subquery cannot contain more than one column");
      }
   }

   public Query getSubQuery() {
      return this.subQuery;
   }

   @Override
   public Object clone() {
      DerivedColumn dc = (DerivedColumn)super.clone();
      dc.subQuery = (Query)this.subQuery.clone();
      return dc;
   }

   @Override
   public boolean equals(Object obj) {
      boolean equals = super.equals(obj);
      if (equals) {
         if (obj instanceof DerivedColumn) {
            DerivedColumn dc = (DerivedColumn)obj;
            equals = this.subQuery.equals(dc.subQuery);
         }

         return equals;
      } else {
         return equals;
      }
   }

   @Override
   public String toString() {
      return "( " + this.subQuery.toString() + " ) AS " + this.getColumnName();
   }
}
