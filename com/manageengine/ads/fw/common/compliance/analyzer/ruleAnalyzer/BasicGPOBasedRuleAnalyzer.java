package com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer;

import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.SourceCriteria;
import com.manageengine.ads.fw.common.compliance.analyzer.util.ComplianceRuleADGPOUtil;
import org.json.JSONObject;

public class BasicGPOBasedRuleAnalyzer extends AbstractComplianceRuleAnalyzer {
   @Override
   public JSONObject getResults(ComplianceRuleData complianceRuleData, SourceCriteria sourceCriteria, boolean isSummary, boolean isConsolidated) {
      return ComplianceRuleADGPOUtil.getResultList(complianceRuleData, sourceCriteria, complianceRuleData.getResponseType(), isSummary, isConsolidated, null, 2);
   }
}
