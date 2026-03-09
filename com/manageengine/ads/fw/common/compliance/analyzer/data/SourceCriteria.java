package com.manageengine.ads.fw.common.compliance.analyzer.data;

import com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer.AbstractComplianceRuleAnalyzer;
import com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer.ComplianceRuleAnalyzerInterface;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import org.json.JSONArray;

public class SourceCriteria {
   String criteriaName;
   JSONArray selectedSource;
   ComplianceRuleAnalyzerInterface criteriaRuleAnalyzer;
   Long productId;

   public String getCriteriaName() {
      return this.criteriaName;
   }

   public Long getProductId() {
      return this.productId;
   }

   public void setSelectedSource(JSONArray selectedSource) {
      this.selectedSource = selectedSource;
   }

   public SourceCriteria(String criteriaName, String analyzerClass, Long productId) throws ClassNotFoundException, InstantiationException, IllegalAccessException {
      this.criteriaName = criteriaName;
      this.productId = productId;

      try {
         WhitelistedReflectionHandler ruleAnalyzerClassHandler = new WhitelistedReflectionHandler();
         ruleAnalyzerClassHandler.forName(analyzerClass, AbstractComplianceRuleAnalyzer.class.getName(), ComplianceRuleAnalyzerInterface.class.getName());
         this.criteriaRuleAnalyzer = (AbstractComplianceRuleAnalyzer)ruleAnalyzerClassHandler.newInstance();
      } catch (Exception var5) {
         this.criteriaRuleAnalyzer = (ComplianceRuleAnalyzerInterface)Class.forName(
               "com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer.BasicGPOBasedRuleAnalyzer"
            )
            .newInstance();
      }
   }

   public ComplianceRuleAnalyzerInterface getCriteriaRuleAnalyzer() {
      return this.criteriaRuleAnalyzer;
   }

   public JSONArray getSelectedSource() {
      return this.selectedSource;
   }
}
