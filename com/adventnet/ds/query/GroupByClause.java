package com.adventnet.ds.query;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class GroupByClause implements Serializable, Cloneable {
   private static final long serialVersionUID = 3256994925354713004L;
   private ArrayList groupByColumns = new ArrayList();
   private Criteria criteriaForHavingClause;
   int hashCode = -1;

   public GroupByClause(List groupByColumns) {
      this.groupByColumns.addAll(groupByColumns);
   }

   public GroupByClause(List groupByColumns, Criteria criteriaForHavingClause) {
      this.groupByColumns.addAll(groupByColumns);
      this.criteriaForHavingClause = criteriaForHavingClause;
   }

   public List getGroupByColumns() {
      return (List)this.groupByColumns.clone();
   }

   public Criteria getCriteriaForHavingClause() {
      return this.criteriaForHavingClause;
   }

   @Override
   public Object clone() {
      return this;
   }

   @Override
   public int hashCode() {
      if (this.hashCode == -1) {
         this.hashCode = this.hashCode(this.groupByColumns) + this.hashCode(this.criteriaForHavingClause);
      }

      return this.hashCode;
   }

   private int hashCode(Object obj) {
      return obj != null ? obj.hashCode() : 0;
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj != null && obj instanceof GroupByClause) {
         GroupByClause clause2 = (GroupByClause)obj;
         if (this.criteriaForHavingClause == null) {
            if (clause2.criteriaForHavingClause != null) {
               return false;
            }
         } else if (!this.criteriaForHavingClause.equals(clause2.criteriaForHavingClause)) {
            return false;
         }

         return this.groupByColumns.equals(clause2.getGroupByColumns());
      } else {
         return false;
      }
   }

   @Override
   public String toString() {
      if (this.groupByColumns.isEmpty()) {
         return "";
      } else {
         StringBuffer buff = new StringBuffer();
         buff.append("GROUP BY ").append(this.groupByColumns);
         if (this.criteriaForHavingClause != null) {
            buff.append(" HAVING ").append(this.criteriaForHavingClause);
         }

         return buff.toString();
      }
   }
}
