package com.manageengine.ads.fw.common.incident.rule;

import java.io.Serializable;
import java.util.ArrayList;

public abstract class IncidentRuleCriteria<T> implements Serializable {
   private String criteriaField = null;
   private Integer criteriaCondition = 1;
   private ArrayList<String> criteriaValues = null;
   private String criteriaValue = null;

   public void setCriteriaField(String field) {
      this.criteriaField = field;
   }

   public void setCriteriaCondition(Integer condition) {
      this.criteriaCondition = condition;
   }

   public void setCriteriaValues(ArrayList<String> values) {
      this.criteriaValues = values;
   }

   public void setCriteriaValue(String value) {
      this.criteriaValue = value;
   }

   public String getCriteriaField() {
      return this.criteriaField;
   }

   public Integer getCriteriaCondition() {
      return this.criteriaCondition;
   }

   public ArrayList<String> getCriteriaValues() {
      return this.criteriaValues;
   }

   public String getCriteriaValue() {
      return this.criteriaValue;
   }

   public abstract boolean check(T var1);
}
