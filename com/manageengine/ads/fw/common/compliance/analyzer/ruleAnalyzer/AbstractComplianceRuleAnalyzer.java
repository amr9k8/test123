package com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer;

import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.SourceCriteria;
import org.json.JSONObject;

public abstract class AbstractComplianceRuleAnalyzer implements ComplianceRuleAnalyzerInterface {
   @Override
   public abstract JSONObject getResults(ComplianceRuleData var1, SourceCriteria var2, boolean var3, boolean var4);

   @Override
   public JSONObject getResultTypeDetails(ComplianceRuleData complianceRuleData) {
      JSONObject details = new JSONObject();
      details.put("TYPE", "TABLE");
      details.put("COLUMNS", complianceRuleData.getColumnList());
      return details;
   }
}
