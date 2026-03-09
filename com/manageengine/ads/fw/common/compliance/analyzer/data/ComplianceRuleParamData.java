package com.manageengine.ads.fw.common.compliance.analyzer.data;

public class ComplianceRuleParamData {
   String paramName;
   String paramValue;
   int comparator;

   public ComplianceRuleParamData(String paramName, String paramValue, int comparator) {
      this.paramName = paramName;
      this.paramValue = paramValue;
      this.comparator = comparator;
   }

   public String getParamValue() {
      return this.paramValue;
   }

   public void setParamValue(String paramValue) {
      this.paramValue = paramValue;
   }

   public int getComparator() {
      return this.comparator;
   }

   public void setComparator(int comparator) {
      this.comparator = comparator;
   }

   public String getParamName() {
      return this.paramName;
   }

   public void setParamName(String paramName) {
      this.paramName = paramName;
   }
}
