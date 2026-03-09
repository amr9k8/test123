package com.adventnet.ds.query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class CommonTableExpression extends Table {
   private final String cteName;
   private final List<String> colnames;
   private final Query cte_query;
   private final boolean recursion;
   private int hashCode = -1;

   public CommonTableExpression(String cteName, List<String> colnames, Query cte_query, boolean recursion) {
      super(cteName);
      if (colnames != null && !colnames.isEmpty() && colnames.stream().map(String::toLowerCase).distinct().count() != colnames.size()) {
         throw new IllegalArgumentException("Duplicate Column names within a single CTE definition are not allowed");
      } else {
         this.cteName = cteName;
         this.colnames = colnames == null ? new ArrayList<>() : new ArrayList<>(colnames);
         this.cte_query = cte_query;
         this.recursion = false;
      }
   }

   public String getCTEName() {
      return this.cteName;
   }

   public List<String> getColumns() {
      return Collections.unmodifiableList(this.colnames);
   }

   public Query getQuery() {
      return this.cte_query;
   }

   public boolean isRecursion() {
      return this.recursion;
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (!(obj instanceof CommonTableExpression)) {
         return false;
      } else if (!super.equals(obj)) {
         return false;
      } else {
         CommonTableExpression that = (CommonTableExpression)obj;
         return this.isRecursion() == that.isRecursion()
            && this.cteName.equals(that.cteName)
            && this.colnames.equals(that.colnames)
            && this.getQuery().equals(that.getQuery());
      }
   }

   @Override
   public int hashCode() {
      if (this.hashCode == -1) {
         this.hashCode = Objects.hash(super.hashCode(), this.cteName, this.colnames, this.getQuery(), this.isRecursion());
      }

      return this.hashCode;
   }

   @Override
   public String toString() {
      return "CommonTableExpression : [ \n Name="
         + this.cteName
         + "\n Columns="
         + this.colnames
         + "\n query="
         + this.cte_query.toString()
         + "\n Recursion="
         + this.recursion
         + ']';
   }

   @Override
   public Object clone() {
      return new CommonTableExpression(this.getCTEName(), this.getColumns(), (Query)this.cte_query.clone(), this.isRecursion());
   }
}
