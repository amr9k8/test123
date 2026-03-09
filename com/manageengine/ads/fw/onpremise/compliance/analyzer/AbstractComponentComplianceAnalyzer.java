package com.manageengine.ads.fw.onpremise.compliance.analyzer;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.compliance.analyzer.constants.ComplianceAnalyzerConstants;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleResult;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleResultDetails;
import com.manageengine.ads.fw.common.compliance.analyzer.util.ComplianceRuleResultController;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public abstract class AbstractComponentComplianceAnalyzer {
   public static final Logger LOGGER = Logger.getLogger(AbstractComponentComplianceAnalyzer.class.getName());
   public static JSONObject status = new JSONObject();

   public AbstractComponentComplianceAnalyzer() throws JSONException {
      if (status.length() == 0) {
         com.manageengine.ads.fw.common.compliance.analyzer.util.ComplianceAnalyzerUtil.initializeResultStatus(status);
      }
   }

   void getAnalysisResults(JSONObject ruleDetails, JSONObject responseJSON) throws Exception {
      try {
         JSONArray sourceList = ruleDetails.getJSONArray("selectedSources");
         String layoutName = ruleDetails.optString("LAYOUT_NAME");
         JSONObject result = new JSONObject();
         boolean isSummary = ruleDetails.optBoolean("isSummary");

         for (int index = 0; index < sourceList.length(); index++) {
            JSONObject sourceResult = new JSONObject();
            sourceResult.put("STATUS", "FAILURE");
            sourceResult.put("STATUS_ID", ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus());
            sourceResult.put("ANALYSIS_STATUS", "ads.compliance.analyzer.status.unable_to_verify");
            DataObject dataObject = CommonUtil.getPersistenceLite()
               .get("FwComplianceRules", new Criteria(Column.getColumn("FwComplianceRules", "RULE_NAME"), ruleDetails.getString("ruleName"), 0));
            ComplianceRuleData complianceRuleData = new ComplianceRuleData(dataObject.getFirstRow("FwComplianceRules"));
            ComplianceRuleResult complianceRuleResult = ComplianceRuleResultController.getComplianceRuleResults(
               complianceRuleData.getRuleId(),
               sourceList.getString(index),
               ruleDetails.optInt("LIMIT", -1),
               ruleDetails.optInt("STARTFROM", -1),
               ruleDetails.optString("RESPONSE_TYPE"),
               isSummary,
               ruleDetails.optString("FILTER_CRITERIA", "ALL")
            );
            if (complianceRuleResult != null) {
               sourceResult.put("ANALYSIS_STATUS", "ads.common.status.success");
               JSONObject count = new JSONObject();
               List<ComplianceRuleResultDetails> resultDataList = complianceRuleResult.getResultData();
               count.put("UNABLE_VERIFY", 0);
               count.put("ALL", ComplianceRuleResultController.getComplianceRuleResultCount(complianceRuleData.getRuleId(), sourceList.getString(index), "ALL"));
               count.put(
                  "SUCCESS",
                  ComplianceRuleResultController.getComplianceRuleResultCount(complianceRuleData.getRuleId(), sourceList.getString(index), "SUCCESS")
               );
               count.put(
                  "FAILED", ComplianceRuleResultController.getComplianceRuleResultCount(complianceRuleData.getRuleId(), sourceList.getString(index), "FAILED")
               );
               if (complianceRuleResult.getResultData().size() > 0) {
                  sourceResult.put(
                     "STATUS_ID",
                     count.getInt("ALL") == count.getInt("SUCCESS")
                        ? ComplianceAnalyzerConstants.ResponseStatusCode.SUCCESS.getStatus()
                        : ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus()
                  );
                  sourceResult.put("STATUS_RESULT_TABLE_LIST", count);
                  if (!isSummary) {
                     JSONArray resultList = new JSONArray();

                     for (ComplianceRuleResultDetails complianceRuleResultDetails : resultDataList) {
                        JSONObject status = new JSONObject();
                        status.put(complianceRuleResultDetails.getResponseType(), complianceRuleResultDetails.getValue());
                        String ruleResultStatus;
                        if (complianceRuleResultDetails.getStatus().equals(ComplianceAnalyzerConstants.ResponseConstants.SUCCESS)) {
                           ruleResultStatus = "SUCCESS";
                        } else {
                           ruleResultStatus = "FAILED";
                           if (!layoutName.isEmpty()) {
                              status.put("HELP_DOC_LINK", layoutName + ".rule_link");
                           }
                        }

                        status.put("STATUS", AbstractComponentComplianceAnalyzer.status.getJSONObject(ruleResultStatus));
                        resultList.put(status);
                     }

                     sourceResult.put("RESULT_LIST", resultList);
                  }
               } else {
                  sourceResult.put(
                     "STATUS_ID",
                     complianceRuleResult.getAnalysisStatus().equals(ComplianceAnalyzerConstants.ResponseConstants.SUCCESS)
                        ? ComplianceAnalyzerConstants.ResponseStatusCode.SUCCESS.getStatus()
                        : ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus()
                  );
               }

               sourceResult.put("STATUS", "SUCCESS");
            }

            result.put(sourceList.getString(index), sourceResult);
         }

         if (result.length() != 0) {
            responseJSON.put("STATUS", "SUCCESS");
            responseJSON.put("analysisData", result);
         }
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, "Exception in get compliance analysis results : ", (Throwable)var19);
      }
   }

   public abstract List<ComplianceRuleResult> runAnalysis(List<ComplianceRuleData> var1, JSONArray var2) throws Exception;

   public abstract JSONObject runAnalysis(JSONArray var1) throws Exception;
}
