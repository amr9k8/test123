package com.manageengine.ads.fw.onpremise.compliance.analyzer;

import com.manageengine.ads.fw.common.compliance.analyzer.constants.ComplianceAnalyzerConstants;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.SourceCriteria;
import com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer.AbstractComplianceRuleAnalyzer;
import com.manageengine.ads.fw.common.compliance.analyzer.util.ComplianceRuleADGPOUtil;
import com.manageengine.ads.fw.onpremise.compliance.OnPremComplianceImpl;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ComponentRuleAnalyzerAPI extends AbstractComplianceRuleAnalyzer {
   private static final Logger LOGGER = Logger.getLogger(ComponentRuleAnalyzerAPI.class.getName());

   @Override
   public JSONObject getResults(ComplianceRuleData complianceRuleData, SourceCriteria sourceCriteria, boolean isSummary, boolean isConsolidated) {
      JSONObject responseJSON = new JSONObject();
      JSONArray sourceList = sourceCriteria.getSelectedSource() == null ? complianceRuleData.getSelectedSourceArray() : sourceCriteria.getSelectedSource();
      OnPremComplianceImpl onPremComplianceImpl = new OnPremComplianceImpl();
      if (sourceList.length() > 0) {
         for (int index = 0; index < sourceList.length(); index++) {
            if (!responseJSON.has(sourceList.getString(index))) {
               JSONObject sourceResult = new JSONObject();
               sourceResult.put("ANALYSIS_STATUS", "ads.compliance.analyzer.status.unable_to_verify");
               sourceResult.put("STATUS_ID", ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus());
               responseJSON.put(sourceList.getString(index), sourceResult);
            }
         }

         try {
            JSONObject requestJSONObject = this.setRequestJSON(complianceRuleData, isSummary, sourceList);
            JSONObject apiResponseJSON = onPremComplianceImpl.getComplianceData(
               complianceRuleData.getSourceCriteriaList().get(0).getProductId(),
               "GET_COMPONENT_COMPLIANCE_ANALYZER_RESULTS",
               requestJSONObject,
               new Properties(),
               null
            );
            if (apiResponseJSON != null && apiResponseJSON.optString("STATUS", "").equals("SUCCESS")) {
               JSONArray selectedSources = apiResponseJSON.getJSONArray("selectedSources");
               JSONObject analyzerData = apiResponseJSON.getJSONObject("analysisData");

               for (int indexx = 0; indexx < selectedSources.length(); indexx++) {
                  JSONObject sourceResponseJSON = analyzerData.getJSONObject(selectedSources.get(indexx).toString());
                  JSONObject sourceResult = new JSONObject();
                  if (sourceResponseJSON.optString("STATUS", "").equals("SUCCESS")) {
                     sourceResult.put("STATUS_ID", sourceResponseJSON.getLong("STATUS_ID"));
                     sourceResult.put("ANALYSIS_STATUS", sourceResponseJSON.getString("ANALYSIS_STATUS"));
                     if (sourceResponseJSON.has("STATUS_RESULT_TABLE_LIST")) {
                        sourceResult.put("STATUS_RESULT_TABLE_LIST", sourceResponseJSON.getJSONObject("STATUS_RESULT_TABLE_LIST"));
                     }

                     if (!isSummary && sourceResponseJSON.has("RESULT_LIST")) {
                        JSONObject resultParams = complianceRuleData.getResultParams();
                        String layoutName = null;
                        if (resultParams != null) {
                           layoutName = resultParams.optString("LAYOUT_NAME");
                        }

                        JSONArray sourceResultList = sourceResponseJSON.getJSONArray("RESULT_LIST");

                        for (int i = 0; i < sourceResultList.length(); i++) {
                           JSONObject resultList = sourceResultList.getJSONObject(i);
                           String status = resultList.optJSONObject("STATUS").optString("STATUS");
                           if (status.equals("ads.compliance.status.high_risk") && layoutName != null) {
                              resultList.put("HELP_DOC_LINK", layoutName + ".rule_link");
                           } else if (status.equals("ads.common.status.unable_to_verify")) {
                              resultList.put("HELP_DOC_LINK", "ads.home.layout.name.compliance.analyzer.ts_link");
                           }
                        }

                        sourceResult.put("RESULT_LIST", sourceResultList);
                     }
                  }

                  if (sourceResult.length() > 0) {
                     responseJSON.put(selectedSources.getString(indexx), sourceResult);
                  }
               }
            }
         } catch (Exception var21) {
            LOGGER.log(Level.SEVERE, "Exception occurred while getting rest api rule results | {0}", (Throwable)var21);
         }
      }

      return responseJSON.length() == 0
         ? responseJSON.put("ANALYSIS_STATUS", "ads.compliance.analyzer.status.unable_to_verify")
            .put("STATUS_ID", ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus())
         : (!isConsolidated ? responseJSON : ComplianceRuleADGPOUtil.getFullResultList(responseJSON, sourceList));
   }

   private JSONObject setRequestJSON(ComplianceRuleData complianceRuleData, boolean isSummary, JSONArray sourceList) {
      JSONObject reqJSON = new JSONObject();
      JSONObject ruleDetails = new JSONObject();
      JSONObject pagination = complianceRuleData.getResultParams();
      if (pagination != null) {
         ruleDetails.put("LIMIT", pagination.getInt("LIMIT"));
         ruleDetails.put("STARTFROM", pagination.getInt("STARTFROM"));
         ruleDetails.put("FILTER_CRITERIA", pagination.getString("FILTER_CRITERIA"));
      } else {
         ruleDetails.put("FILTER_CRITERIA", "ALL");
         ruleDetails.put("LIMIT", -1);
      }

      ruleDetails.put("selectedSources", sourceList);
      ruleDetails.put("ruleName", complianceRuleData.getRuleName());
      ruleDetails.put("RULE_ID", complianceRuleData.getRuleId());
      ruleDetails.put("isSummary", isSummary);
      ruleDetails.put("RESPONSE_TYPE", complianceRuleData.getResponseType());
      reqJSON.put("ruleDetails", ruleDetails);
      return reqJSON;
   }
}
