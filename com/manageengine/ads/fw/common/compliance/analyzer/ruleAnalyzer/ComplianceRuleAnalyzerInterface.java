package com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer;

import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.SourceCriteria;
import org.json.JSONObject;

public interface ComplianceRuleAnalyzerInterface {
   JSONObject getResults(ComplianceRuleData var1, SourceCriteria var2, boolean var3, boolean var4);

   JSONObject getResultTypeDetails(ComplianceRuleData var1);
}
