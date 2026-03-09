package com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;

public class EnabledAdminUserBasedADRuleAnalyzer extends EnabledAccountsBasedRuleAnalyzer {
   @Override
   public void setCriteria() {
      super.setCriteria();
      this.criteria = this.criteria.and(new Criteria(Column.getColumn("ADSADUserGeneralDetails", "ADMIN_COUNT"), "1", 0));
   }
}
