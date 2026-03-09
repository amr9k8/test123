package com.manageengine.ads.fw.common.compliance.analyzer.data;

import java.util.List;

public class ComplianceRuleResult {
   private Long ruleId;
   private String ruleName;
   private Long resultId;
   private String source;
   private Long analysisStatus;
   private List<ComplianceRuleResultDetails> resultData;

   public ComplianceRuleResult(Long ruleId, String source, Long analysisStatus, List<ComplianceRuleResultDetails> resultData) {
      this.ruleId = ruleId;
      this.source = source;
      this.analysisStatus = analysisStatus;
      this.resultData = resultData;
   }

   public ComplianceRuleResult(String ruleName, String source, Long analysisStatus, List<ComplianceRuleResultDetails> resultData) {
      this.ruleName = ruleName;
      this.source = source;
      this.analysisStatus = analysisStatus;
      this.resultData = resultData;
   }

   public Long getResultId() {
      return this.resultId;
   }

   public void setResultId(Long resultId) {
      this.resultId = resultId;
   }

   public Long getRuleId() {
      return this.ruleId;
   }

   public String getSourceData() {
      return this.source;
   }

   public Long getAnalysisStatus() {
      return this.analysisStatus;
   }

   public List<ComplianceRuleResultDetails> getResultData() {
      return this.resultData;
   }

   public void setRuleId(Long ruleId) {
      this.ruleId = ruleId;
   }

   public String getRuleName() {
      return this.ruleName;
   }

   public void setRuleName(String ruleName) {
      this.ruleName = ruleName;
   }
}
