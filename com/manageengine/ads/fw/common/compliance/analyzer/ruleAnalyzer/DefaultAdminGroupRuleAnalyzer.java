package com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;

public class DefaultAdminGroupRuleAnalyzer extends BasicUserGroupRuleAnalyzer {
   @Override
   public void setCriteria() {
      this.criteria = new Criteria(Column.getColumn("ADSADGroupGeneralDetails", "COMMON_NAME"), "Domain Admins", 0);
   }
}
