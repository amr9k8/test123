package com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;

public class DefaultAdminUserRuleAnalyzer extends AdminUserBasedADRuleAnalyzer {
   @Override
   public void setCriteria() {
      super.setCriteria();
      this.criteria = this.criteria
         .and(
            new Criteria(Column.getColumn("ADSADUserGeneralDetails", "SID_STRING"), "S-1-5-", 10)
               .and(new Criteria(Column.getColumn("ADSADUserGeneralDetails", "SID_STRING"), "-500", 11))
         );
   }
}
