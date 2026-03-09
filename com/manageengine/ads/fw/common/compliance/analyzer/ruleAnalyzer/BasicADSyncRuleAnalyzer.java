package com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer;

import com.adventnet.ds.query.Criteria;

public abstract class BasicADSyncRuleAnalyzer extends AbstractComplianceRuleAnalyzer {
   Criteria criteria;

   public void setCriteria() {
      this.criteria = null;
   }
}
