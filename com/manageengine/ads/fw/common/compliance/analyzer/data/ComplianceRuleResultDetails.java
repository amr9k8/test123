package com.manageengine.ads.fw.common.compliance.analyzer.data;

public class ComplianceRuleResultDetails {
   private Long resultId;
   private final Long status;
   private final String value;
   private String responseType;

   public ComplianceRuleResultDetails(Long status, String value) {
      this.status = status;
      this.value = value;
   }

   public Long getResultId() {
      return this.resultId;
   }

   public void setResultId(Long resultId) {
      this.resultId = resultId;
   }

   public Long getStatus() {
      return this.status;
   }

   public String getValue() {
      return this.value;
   }

   public String getResponseType() {
      return this.responseType;
   }

   public void setResponseType(String responseType) {
      this.responseType = responseType;
   }
}
