package com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;

public class AdminUserBasedADRuleAnalyzer extends BasicUserBasedADRuleAnalyzer {
   @Override
   public void setCriteria() {
      this.criteria = new Criteria(Column.getColumn("ADSADUserGeneralDetails", "ADMIN_COUNT"), "1", 0);
   }
}
