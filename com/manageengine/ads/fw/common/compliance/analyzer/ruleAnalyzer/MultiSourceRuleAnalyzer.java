package com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer;

import com.manageengine.ads.fw.common.compliance.analyzer.constants.ComplianceAnalyzerConstants;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.SourceCriteria;
import com.manageengine.ads.fw.common.compliance.analyzer.util.ComplianceRuleADGPOUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.ArrayList;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONObject;

public class MultiSourceRuleAnalyzer extends AbstractComplianceRuleAnalyzer {
   @Override
   public JSONObject getResults(ComplianceRuleData complianceRuleData, SourceCriteria sourceCriteria, boolean isSummary, boolean isConsolidated) {
      ArrayList<SourceCriteria> sourceCriteriaList = complianceRuleData.getSourceCriteriaList();
      JSONObject results = null;
      JSONObject pagination = complianceRuleData.getResultParams();
      if (pagination != null) {
         pagination.put("SOURCE_LIMIT", new JSONObject());
      }

      for (SourceCriteria sourceCriteriaData : sourceCriteriaList) {
         ComplianceRuleAnalyzerInterface ruleAnalyzerInterface = sourceCriteriaData.getCriteriaRuleAnalyzer();
         JSONObject result = ruleAnalyzerInterface.getResults(complianceRuleData, sourceCriteriaData, isSummary, isConsolidated);
         if (results != null
            && (
               !results.get("STATUS_ID").equals(ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus())
                  || results.optJSONObject("STATUS_RESULT_TABLE_LIST") != null
            )) {
            if (!result.get("STATUS_ID").equals(ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus())
               || result.optJSONObject("STATUS_RESULT_TABLE_LIST") != null) {
               results.put(
                  "STATUS_RESULT_TABLE_LIST",
                  ComplianceRuleADGPOUtil.concatStatusResultCount(
                     result.optJSONObject("STATUS_RESULT_TABLE_LIST"), results.optJSONObject("STATUS_RESULT_TABLE_LIST")
                  )
               );
               results.put(
                  "STATUS_ID",
                  results.optInt("STATUS_ID") != ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus()
                        && result.optInt("STATUS_ID") != ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus()
                     ? (
                        results.optInt("STATUS_ID") != ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus()
                              && result.getInt("STATUS_ID") != ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus()
                           ? ComplianceAnalyzerConstants.ResponseStatusCode.SUCCESS.getStatus()
                           : ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus()
                     )
                     : ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus()
               );
               results.put(
                  "ANALYSIS_STATUS",
                  results.getString("ANALYSIS_STATUS").equals("ads.common.status.failure")
                        || result.getString("ANALYSIS_STATUS").equals("ads.common.status.failure")
                     ? "ads.common.status.failure"
                     : (
                        results.getString("ANALYSIS_STATUS").equals("ads.compliance.analyzer.status.unable_to_verify")
                              && result.getString("ANALYSIS_STATUS").equals("ads.compliance.analyzer.status.unable_to_verify")
                           ? "ads.compliance.analyzer.status.unable_to_verify"
                           : (
                              results.getString("ANALYSIS_STATUS").equals("ads.common.status.success")
                                    && result.getString("ANALYSIS_STATUS").equals("ads.common.status.success")
                                 ? "ads.common.status.success"
                                 : "ads.compliance.analyzer.status.unable_to_verify_for_some_sources"
                           )
                     )
               );
               if (!isSummary) {
                  results.put(
                     "RESULT_LIST",
                     JSONUtil.concatJSONArray(results.optJSONArray("RESULT_LIST", new JSONArray()), result.optJSONArray("RESULT_LIST", new JSONArray()))
                  );
                  results.put(
                     "UNABLE_TO_VERIFY_LIST",
                     JSONUtil.concatJSONArray(
                        results.optJSONArray("UNABLE_TO_VERIFY_LIST", new JSONArray()), result.optJSONArray("UNABLE_TO_VERIFY_LIST", new JSONArray())
                     )
                  );
               }
            }
         } else {
            results = result;
         }
      }

      if (!isSummary && results != null && results.optJSONObject("STATUS_RESULT_TABLE_LIST") != null) {
         JSONArray resultList = JSONUtil.sortJSONArrayBasedString(
            results.optJSONArray("RESULT_LIST", new JSONArray()), complianceRuleData.getResponseType(), true
         );
         JSONArray unableToVerifyList = JSONUtil.sortJSONArrayBasedString(
            results.optJSONArray("UNABLE_TO_VERIFY_LIST", new JSONArray()), complianceRuleData.getResponseType(), true
         );
         results.remove("UNABLE_TO_VERIFY_LIST");
         resultList.putAll(unableToVerifyList);
         if (pagination != null) {
            int limit = Math.min(
               results.optJSONObject("STATUS_RESULT_TABLE_LIST")
                     .optInt(pagination.optString("FILTER_CRITERIA") == null ? "ALL" : pagination.optString("FILTER_CRITERIA"))
                  - (pagination.getInt("STARTFROM") - 1),
               pagination.getInt("LIMIT")
            );
            if (pagination.optJSONObject("INDEX") != null) {
               String page = pagination.getString("PAGE");
               if (page.equals("NEXT")) {
                  while (resultList.length() > limit) {
                     resultList.remove(limit);
                  }
               } else {
                  while (resultList.length() > limit) {
                     resultList.remove(0);
                  }
               }

               JSONObject index = pagination.getJSONObject("INDEX");
               JSONObject nextIndex = new JSONObject();
               JSONObject currentIndex = new JSONObject();
               Iterator<String> sourceNames = index.keys();

               while (sourceNames.hasNext()) {
                  String sourceName = sourceNames.next();
                  int sourceCount = JSONUtil.getCountInJSONArray(resultList, "CRITERIA", sourceName, true);
                  if (page.equals("NEXT")) {
                     nextIndex.put(sourceName, sourceCount + index.getInt(sourceName));
                     currentIndex.put(sourceName, index.getInt(sourceName));
                  } else {
                     nextIndex.put(sourceName, index.getInt(sourceName) + pagination.getJSONObject("SOURCE_LIMIT").getInt(sourceName));
                     currentIndex.put(sourceName, index.getInt(sourceName) + pagination.getJSONObject("SOURCE_LIMIT").getInt(sourceName) - sourceCount);
                  }
               }

               results.put("NEXTINDEX", nextIndex);
               results.put("CURRENTINDEX", currentIndex);
            }
         }

         results.put("RESULT_LIST", resultList);
      }

      return results;
   }
}
