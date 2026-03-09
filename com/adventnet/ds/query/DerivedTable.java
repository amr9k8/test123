package com.adventnet.ds.query;

import java.io.Serializable;

public class DerivedTable extends Table implements Serializable, Cloneable {
   private static final long serialVersionUID = 6702559897994332103L;
   private String tableAlias = null;
   private Query subQuery = null;
   int hashCode = -1;

   public DerivedTable(String tableAlias, Query subQuery) {
      super(tableAlias);
      this.subQuery = subQuery;
   }

   public Query getSubQuery() {
      return this.subQuery;
   }

   @Override
   public boolean equals(Object obj) {
      DerivedTable table = null;
      if (this == obj) {
         return true;
      } else if (obj instanceof DerivedTable) {
         table = (DerivedTable)obj;
         return super.equals(obj) ? this.subQuery.equals(table.subQuery) : true;
      } else {
         return false;
      }
   }

   @Override
   public int hashCode() {
      if (this.hashCode == -1) {
         this.hashCode = super.hashCode() + this.subQuery.hashCode();
      }

      return this.hashCode;
   }

   private int hashCode(Object obj) {
      return obj == null ? 0 : obj.hashCode();
   }

   @Override
   public String toString() {
      return "( " + this.subQuery.toString() + ") AS " + this.getTableAlias();
   }

   @Override
   public Object clone() {
      return new DerivedTable(this.getTableName(), (Query)this.getSubQuery().clone());
   }

   public Object deepClone() {
      return new DerivedTable(this.getTableName(), (Query)this.getSubQuery().clone());
   }
}
