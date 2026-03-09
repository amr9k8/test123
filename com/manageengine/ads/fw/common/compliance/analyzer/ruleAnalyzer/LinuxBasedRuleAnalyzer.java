package com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.analyzer.constants.ComplianceAnalyzerConstants;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleParamData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.SourceCriteria;
import com.manageengine.ads.fw.common.compliance.analyzer.util.ComplianceRuleADGPOUtil;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class LinuxBasedRuleAnalyzer extends AbstractComplianceRuleAnalyzer {
   @Override
   public JSONObject getResults(ComplianceRuleData complianceRuleData, SourceCriteria sourceCriteria, boolean isSummary, boolean isConsolidated) {
      try {
         int success = 0;
         int failure = 0;
         int unableToVerify = 0;
         JSONObject result = new JSONObject();
         JSONArray resultList = new JSONArray();
         JSONObject pagination = complianceRuleData.getResultParams();
         String sourceCriteriaName = sourceCriteria.getCriteriaName();
         Integer offset = 0;
         String layoutName = null;
         if (pagination != null && pagination.optJSONObject("INDEX") != null) {
            layoutName = pagination.getString("LAYOUT_NAME");
         }

         JSONArray unixList = sourceCriteria.getSelectedSource();
         DataObject dataObject = CommonUtil.getPersistence()
            .get("FwLinuxRuleExecutionResults", new Criteria(Column.getColumn("FwLinuxRuleExecutionResults", "HOST_ID"), JSONUtil.toArray(unixList), 8));
         SortColumn hostNameSort = new SortColumn("FwLinuxRuleExecutionResults", "HOST_NAME", true);
         dataObject.sortRows("FwLinuxRuleExecutionResults", new SortColumn[]{hostNameSort});
         Iterator<?> iterator = dataObject.getRows("FwLinuxRuleExecutionResults");
         List<Long> sourceList = new ArrayList<>();

         while (iterator.hasNext()) {
            long hostId = (Long)((Row)iterator.next()).get("HOST_ID");
            if (!sourceList.contains(hostId)) {
               sourceList.add(hostId);
            }
         }

         ArrayList<ComplianceRuleParamData> ruleList = complianceRuleData.getRuleParams();
         if (!dataObject.isEmpty()) {
            for (Long sourceId : sourceList) {
               JSONObject status = new JSONObject();
               List<String> failedUserList = new ArrayList<>();
               int paramStatusCode = ComplianceAnalyzerConstants.ResponseStatusCode.SUCCESS.getStatus();
               Row deviceRow = dataObject.getRow(
                  "FwLinuxRuleExecutionResults", new Criteria(Column.getColumn("FwLinuxRuleExecutionResults", "HOST_ID"), sourceId, 0)
               );
               if (deviceRow != null) {
                  String hostName = (String)deviceRow.get("HOST_NAME");
                  String statusMsg = null;
                  if (deviceRow.get("RULE_NAME") == null) {
                     if (deviceRow.get("STATUS_MESSAGE").equals("UNSUPPORTED")) {
                        continue;
                     }

                     paramStatusCode = ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus();
                  } else {
                     Criteria deviceIdCriteria = new Criteria(Column.getColumn("FwLinuxRuleExecutionResults", "HOST_NAME"), hostName, 0);
                     ComplianceRuleParamData previousRuleParamData = null;

                     for (ComplianceRuleParamData complianceRuleParamData : ruleList) {
                        String paramName = complianceRuleParamData.getParamName();
                        if (previousRuleParamData == null
                           || !previousRuleParamData.getParamName().equals(paramName)
                           || paramStatusCode != ComplianceAnalyzerConstants.ResponseStatusCode.SUCCESS.getStatus()) {
                           if (paramName.contains("\\")) {
                              paramName = paramName.substring(paramName.lastIndexOf("\\") + 1);
                           }

                           Criteria ruleParamCriteria = deviceIdCriteria.and(
                              new Criteria(Column.getColumn("FwLinuxRuleExecutionResults", "RULE_NAME"), paramName, 0)
                           );
                           Row ruleRow = dataObject.getRow("FwLinuxRuleExecutionResults", ruleParamCriteria);
                           if (ruleRow != null) {
                              String ruleValue = (String)ruleRow.get("RULE_VALUE");
                              if (ruleValue.startsWith("{")) {
                                 JSONObject userListRuleValue = new JSONObject(ruleValue);
                                 Iterator<String> userListIterator = userListRuleValue.keys();

                                 while (userListIterator.hasNext()) {
                                    String userName = userListIterator.next();
                                    String userRuleValue = userListRuleValue.get(userName).toString();
                                    if (!ComplianceRuleADGPOUtil.compareValue(
                                          userRuleValue, complianceRuleParamData.getParamValue(), complianceRuleParamData.getComparator()
                                       )
                                       && !failedUserList.contains(userName)) {
                                       failedUserList.add(userName);
                                       paramStatusCode = ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus();
                                    }
                                 }
                              } else if (!ComplianceRuleADGPOUtil.compareValue(
                                 ruleValue, complianceRuleParamData.getParamValue(), complianceRuleParamData.getComparator()
                              )) {
                                 paramStatusCode = ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus();
                              }
                           } else {
                              paramStatusCode = ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus();
                           }

                           previousRuleParamData = complianceRuleParamData;
                        }
                     }
                  }

                  String criteriaName;
                  if (paramStatusCode == 1) {
                     criteriaName = "SUCCESS";
                     success++;
                  } else if (paramStatusCode == ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus()) {
                     criteriaName = "FAILED";
                     failure++;
                  } else {
                     criteriaName = "UNABLE_VERIFY";
                     statusMsg = (String)deviceRow.get("STATUS_MESSAGE");
                     unableToVerify++;
                  }

                  ComplianceRuleADGPOUtil.populateResultPageStatus(
                     status,
                     complianceRuleData.getResponseType(),
                     hostName,
                     criteriaName,
                     sourceCriteriaName,
                     ComplianceRuleADGPOUtil.rb.getString("ads.compliance.source_type." + sourceCriteriaName + "_device"),
                     layoutName,
                     statusMsg,
                     failedUserList
                  );
                  status.put("DOMAIN_NAME", "-");
                  status.put("FILTER_CRITERIA", criteriaName);
                  resultList.put(status);
               }
            }
         }

         ComplianceRuleADGPOUtil.getRuleAnalysisResponseList((long)success, (long)failure, (long)unableToVerify, result);
         if (!isSummary) {
            Integer limit;
            String resultPageCriteria;
            if (pagination != null && pagination.optJSONObject("INDEX") != null) {
               offset = pagination.optJSONObject("INDEX").optIntegerObject(sourceCriteriaName, null);
               limit = pagination.optIntegerObject("LIMIT");
               resultPageCriteria = pagination.getString("FILTER_CRITERIA");
               if (offset == null) {
                  if (resultPageCriteria.equals("ALL")) {
                     offset = unixList.length() - limit;
                  } else {
                     int criteriaSourceLength = JSONUtil.getCountInJSONArray(resultList, "FILTER_CRITERIA", resultPageCriteria, false);
                     offset = criteriaSourceLength - limit;
                  }
               }

               limit = offset + limit;
               offset = Math.max(offset, 0);
               pagination.optJSONObject("INDEX").put(sourceCriteriaName, offset);
               pagination.optJSONObject("SOURCE_LIMIT").put(sourceCriteriaName, limit - offset);
            } else {
               resultPageCriteria = "ALL";
               limit = Integer.MAX_VALUE;
            }

            int sourceCount = 0;
            JSONArray filteredResultList = new JSONArray();

            for (int i = 0; i < resultList.length(); i++) {
               if (resultPageCriteria.equals(resultList.optJSONObject(i).optString("FILTER_CRITERIA")) || resultPageCriteria.equals("ALL")) {
                  if (sourceCount >= offset && offset < limit) {
                     filteredResultList.put(resultList.optJSONObject(i));
                     offset = offset + 1;
                  }

                  sourceCount++;
               }
            }

            result.put("RESULT_LIST", filteredResultList);
         }

         return result;
      } catch (DataAccessException var43) {
         throw new RuntimeException(var43);
      }
   }
}
