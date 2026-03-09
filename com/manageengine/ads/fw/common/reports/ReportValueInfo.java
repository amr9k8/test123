package com.manageengine.ads.fw.common.reports;

public class ReportValueInfo {
   private String fieldValue;
   private String displayName;
   private String imagePath;
   private String conditionType;

   public void setFieldValue(String fieldValue) {
      this.fieldValue = fieldValue;
   }

   public String getFieldValue() {
      return this.fieldValue;
   }

   public void setDisplayName(String displayName) {
      this.displayName = displayName;
   }

   public String getDisplayName() {
      return this.displayName;
   }

   public void setImagePath(String imagePath) {
      this.imagePath = imagePath;
   }

   public String getImagePath() {
      return this.imagePath;
   }

   public void setConditonType(String conditonType) {
      this.conditionType = conditonType;
   }

   public String getConditionType() {
      return this.conditionType;
   }
}
