package com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleParamData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.SourceCriteria;
import com.manageengine.ads.fw.common.compliance.analyzer.util.ComplianceRuleADGPOUtil;
import java.util.ArrayList;
import org.json.JSONObject;

public class InactiveUserBasedADRuleAnalyzer extends BasicUserBasedADRuleAnalyzer {
   String givenValue;

   @Override
   public void setCriteria() {
      this.criteria = new Criteria(Column.getColumn("ADSADUserGeneralDetails", "LAST_LOGON_TIME"), ComplianceRuleADGPOUtil.getFileTime(this.givenValue), 6);
   }

   @Override
   public JSONObject getResults(ComplianceRuleData complianceRuleData, SourceCriteria sourceCriteria, boolean isSummary, boolean isConsolidated) {
      ArrayList<ComplianceRuleParamData> ruleParams = complianceRuleData.getRuleParams();
      ComplianceRuleParamData removedEntry = null;

      for (ComplianceRuleParamData complianceRuleParamData : ruleParams) {
         if (complianceRuleParamData.getParamName().equals("LAST_LOGON_TIME")) {
            this.givenValue = complianceRuleParamData.getParamValue();
            removedEntry = complianceRuleParamData;
            complianceRuleData.getRuleParams().remove(complianceRuleParamData);
            break;
         }
      }

      this.setCriteria();
      JSONObject resultList = ComplianceRuleADGPOUtil.getResultList(complianceRuleData, sourceCriteria, "USER", isSummary, isConsolidated, this.criteria, 1);
      complianceRuleData.getRuleParams().add(removedEntry);
      return resultList;
   }
}
