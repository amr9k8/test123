package com.manageengine.ads.fw.common.logtypefields;

import com.adventnet.persistence.Row;

public class LogType {
   private Long logTypeId;
   private String name;
   private String serverValue;
   private Boolean isPredefined;
   private Integer priority;

   public LogType(String name, String serverValue, Boolean isPredefined, Integer priority) {
      this.name = name;
      this.serverValue = serverValue;
      this.isPredefined = isPredefined;
      this.priority = priority;
   }

   public LogType(Row logTypeRow) {
      this.logTypeId = (Long)logTypeRow.get("LOGTYPE_ID");
      this.name = (String)logTypeRow.get("NAME");
      this.serverValue = (String)logTypeRow.get("SERVER_VALUE");
      this.isPredefined = (Boolean)logTypeRow.get("IS_PREDEFINED");
      this.priority = (Integer)logTypeRow.get("PRIORITY");
   }

   public Long getLogTypeId() {
      return this.logTypeId;
   }

   public void setLogTypeId(Long logTypeId) {
      this.logTypeId = logTypeId;
   }

   public String getName() {
      return this.name;
   }

   public void setName(String name) {
      this.name = name;
   }

   public String getServerValue() {
      return this.serverValue;
   }

   public void setServerValue(String serverValue) {
      this.serverValue = serverValue;
   }

   public Boolean getPredefined() {
      return this.isPredefined;
   }

   public void setPredefined(Boolean predefined) {
      this.isPredefined = predefined;
   }

   public Integer getPriority() {
      return this.priority;
   }

   public void setPriority(Integer priority) {
      this.priority = priority;
   }
}
