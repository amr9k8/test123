package com.manageengine.ads.fw.common.reports;

public enum ReportSourceTypes {
   PREDEFINED(0),
   CUSTOM(1),
   EXTENSION(2);

   private Integer value;

   private ReportSourceTypes(int value) {
      this.value = value;
   }

   public Integer getValue() {
      return this.value;
   }
}
