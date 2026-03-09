package com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer;

import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.SourceCriteria;
import com.manageengine.ads.fw.common.compliance.analyzer.util.ComplianceRuleADGPOUtil;
import org.json.JSONObject;

public class BasicUserBasedADRuleAnalyzer extends BasicADSyncRuleAnalyzer {
   @Override
   public JSONObject getResults(ComplianceRuleData complianceRuleData, SourceCriteria sourceCriteria, boolean isSummary, boolean isConsolidated) {
      this.setCriteria();
      return ComplianceRuleADGPOUtil.getResultList(complianceRuleData, sourceCriteria, "USER", isSummary, isConsolidated, this.criteria, 1);
   }
}
