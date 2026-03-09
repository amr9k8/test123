package com.manageengine.ads.fw.common.compliance.analyzer.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;

public class ComplianceRuleUtil {
   public static JSONArray getRuleData(String criteriaName, DataObject dataObject) throws DataAccessException {
      JSONArray ruleList = new JSONArray();
      Criteria criteria = new Criteria(Column.getColumn("FwSourceCriteria", "CRITERIA_NAME"), criteriaName, 0);
      Row sourceCriteriaRow = dataObject.getRow("FwSourceCriteria", criteria);
      if (sourceCriteriaRow == null) {
         return null;
      } else {
         criteria = new Criteria(Column.getColumn("FwCompliancePolicyVsCriteria", "CRITERIA_ID"), sourceCriteriaRow.get("CRITERIA_ID"), 0);
         Row policyVsCriteria = dataObject.getRow("FwCompliancePolicyVsCriteria", criteria);
         criteria = new Criteria(Column.getColumn("FwComplianceRulesVsPolicyCriteria", "POLICY_VS_CRITERIA_ID"), policyVsCriteria.get("MAP_ID"), 0);
         Long policyId = (Long)policyVsCriteria.get("POLICY_ID");
         Iterator iterator = dataObject.getRows("FwComplianceRules", criteria);

         while (iterator.hasNext()) {
            JSONObject ruleData = new JSONObject();
            ruleList.put(ruleData);
            Row complianceRuleRow = (Row)iterator.next();
            Long ruleId = (Long)complianceRuleRow.get("RULE_ID");
            ruleData.put("NAME", complianceRuleRow.get("RULE_NAME"));
            ruleData.put("IS_SELECTED", true);
            ruleData.put("ID", ruleId.toString());
            JSONArray ruleParamList = new JSONArray();
            JSONObject ruleParamData = new JSONObject();
            criteria = new Criteria(Column.getColumn("FwComplianceRuleParamMapping", "RULE_ID"), ruleId, 0);
            criteria = criteria.and(new Criteria(Column.getColumn("FwComplianceRuleParamMapping", "POLICY_ID"), policyId, 0));
            criteria = criteria.and(new Criteria(Column.getColumn("FwComplianceRuleParamMapping", "IS_VIEW"), "true", 0));
            Iterator ruleIterator = dataObject.getRows("FwComplianceRuleParamMapping", criteria);

            while (ruleIterator.hasNext()) {
               Row row = (Row)ruleIterator.next();
               Row paramRow = dataObject.getRow("FwComplianceRuleParams", row);
               String paramName = (String)paramRow.get("PARAM_NAME");
               String paramType = (String)paramRow.get("PARAM_TYPE");
               Row paramValueRow = dataObject.getRow("FwComplianceRuleParamMapping", row);
               String paramValue = (String)paramValueRow.get("PARAM_VALUE");
               String paramDefaultValue = (String)paramValueRow.get("DEFAULT_VALUE");
               Long paramID = (Long)paramValueRow.get("MAP_ID");
               if (Long.parseLong(paramValue) > 0L) {
                  ruleParamData.put("NAME", "ads.compliance.rule.params." + paramName.trim().substring(paramName.lastIndexOf("\\") + 1).toLowerCase());
                  ruleParamData.put("ID", paramID.toString());
                  ruleParamData.put("VALUE", paramValue);
                  ruleParamData.put("DEFAULT", paramDefaultValue);
                  ruleParamData.put("TYPE", paramType);
               }
            }

            if (!ruleParamData.isEmpty()) {
               ruleParamList.put(ruleParamData);
            }

            ruleData.put("PARAM_DATA", ruleParamList);
         }

         return ruleList;
      }
   }
}
