package com.manageengine.ads.fw.common.compliance.analyzer;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.analyzer.constants.ComplianceAnalyzerConstants;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceRuleData;
import com.manageengine.ads.fw.common.compliance.analyzer.data.SourceCriteria;
import com.manageengine.ads.fw.common.compliance.analyzer.ruleAnalyzer.ComplianceRuleAnalyzerInterface;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public class ComplianceAnalyzerHandler {
   public static void getComponentsAvailabilityDetails(
      Long layoutId,
      DataObject dataObject,
      HashMap<String, JSONObject> componentAvailabilityInReportActs,
      HashMap<String, JSONObject> componentAvailabilityInAutomatedActs,
      boolean isExportRequest,
      boolean isSecurityPosture
   ) throws Exception {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSLayoutTabs"));
      selectQuery.addJoin(new Join("ADSLayoutTabs", "ComplianceTabs", new String[]{"TAB_NAME"}, new String[]{"TAB_NAME"}, 1));
      selectQuery.addJoin(new Join("ComplianceTabs", "FwSourceCriteria", new String[]{"CRITERIA_NAME"}, new String[]{"CRITERIA_NAME"}, 1));
      selectQuery.setCriteria(new Criteria(Column.getColumn("ADSLayoutTabs", "LAYOUT_ID"), layoutId, 0));
      selectQuery.addSelectColumn(Column.getColumn(null, "*"));
      DataObject layoutTabDataObject = CommonUtil.getPersistence().get(selectQuery);
      layoutTabDataObject.append(dataObject);
      if (layoutTabDataObject.containsTable("ADSLayoutTabs")) {
         getTabBasedComponentAvailability(
            layoutTabDataObject,
            layoutId,
            new Criteria(Column.getColumn("ComplianceReportGroup", "CRITERIA_NAME"), null, 1),
            new Join("ComplianceReportGroup", "ComplianceTabs", new String[]{"CRITERIA_NAME"}, new String[]{"CRITERIA_NAME"}, 2),
            componentAvailabilityInReportActs,
            false,
            false,
            isExportRequest
         );
      }

      if (layoutTabDataObject.containsTable("FwSourceCriteria")) {
         getTabBasedComponentAvailability(
            layoutTabDataObject,
            layoutId,
            new Criteria(Column.getColumn("FwSourceCriteria", "PRODUCT_ID"), null, 1),
            new Join("ComplianceTabs", "FwSourceCriteria", new String[]{"CRITERIA_NAME"}, new String[]{"CRITERIA_NAME"}, 2),
            componentAvailabilityInAutomatedActs,
            true,
            isSecurityPosture,
            isExportRequest
         );
      }
   }

   public static void getTabBasedComponentAvailability(
      DataObject layoutTabDataObject,
      Long layoutId,
      Criteria criteria,
      Join join,
      HashMap<String, JSONObject> componentAvailabilityDetails,
      boolean isAnalysisSupported,
      boolean isSecurityPosture,
      boolean isExportRequest
   ) throws Exception {
      Iterator<?> complianceTabsIterator = layoutTabDataObject.getRows("ComplianceTabs", criteria, join);

      while (complianceTabsIterator.hasNext()) {
         Row tabRow = (Row)complianceTabsIterator.next();
         Long tabId = (Long)layoutTabDataObject.getRow("ADSLayoutTabs", tabRow).get("TAB_ID");
         JSONObject reqJSONObject = new JSONObject();
         reqJSONObject.put("IS_ANALYSIS_SUPPORTED", isAnalysisSupported);
         reqJSONObject.put("IS_SECURITY_POSTURE", isSecurityPosture);
         reqJSONObject.put("SELECTED_COMPONENT", 1L);
         reqJSONObject.put("TAB_ID", tabId);
         reqJSONObject.put("LAYOUT_ID", layoutId);
         reqJSONObject.put("IS_EXPORT_REQUEST", isExportRequest);
         reqJSONObject.put("CRITERIA_NAME", tabRow.get("CRITERIA_NAME"));
         JSONObject reportCriteria = ComplianceHandler.getCategoryCriteria(null, reqJSONObject, null);
         reportCriteria.put("TAB_ID", tabId);
         componentAvailabilityDetails.put((String)tabRow.get("CRITERIA_NAME"), reportCriteria);
      }
   }

   public static JSONArray getComplianceAnalyzerActResults(
      ComplianceData complianceData,
      ResponseBuilder responseBuilder,
      ADSResourceBundle resourceBundle,
      boolean isSummary,
      boolean isConsolidated,
      boolean isExportRequest
   ) throws Exception {
      DataObject dataObject = complianceData.getDataObject();
      HashMap<String, JSONObject> componentAvailabilityInAutomatedActs = new HashMap<>();
      HashMap<String, JSONObject> componentAvailabilityInReportActs = new HashMap<>();
      HashMap<Long, JSONObject> consolidatedComponentNotAvailableDetails = new HashMap<>();
      HashMap<String, JSONObject> consolidatedDeviceNotAvailableDetails = new HashMap<>();
      Row compliancePolicyRow = dataObject.getFirstRow("CompliancePolicy");
      boolean isSecurityPosture = compliancePolicyRow != null && (Boolean)compliancePolicyRow.get("IS_SECURITY_POSTURE");
      getComponentsAvailabilityDetails(
         (Long)dataObject.getRow("ADSLayout").get("LAYOUT_ID"),
         dataObject,
         componentAvailabilityInReportActs,
         componentAvailabilityInAutomatedActs,
         isExportRequest,
         isSecurityPosture
      );
      Iterator iterator = dataObject.getRows("CompliancePolicyAct");
      JSONArray actList = new JSONArray();
      boolean isSourceSelected = dataObject.getRow(
            "ComplianceCategoryCriteria", new Criteria(new Column("ComplianceCategoryCriteria", "LAYOUT_ID"), complianceData.getLayoutId(), 0)
         )
         != null;
      responseBuilder.addKeyPair("IS_SOURCE_CONFIGURED", isSourceSelected);

      while (iterator.hasNext()) {
         JSONObject actDetails = new JSONObject();
         actList.put(actDetails);
         Row actRow = (Row)iterator.next();
         actDetails.put("ACT_ID", String.valueOf(actRow.get("ACT_ID")));
         actDetails.put("ACT_NAME", actRow.get("ACT_NAME"));
         actDetails.put("DESCRIPTION", actRow.get("DESCRIPTION"));
         Row actVsModeRow = dataObject.getRow("FwComplianceActVsMode", actRow);
         Row actModeRow = dataObject.getRow("FwComplianceActVerificationModes", actVsModeRow);
         String mode = actModeRow == null ? "REPORT" : (String)actModeRow.get("NAME");
         actDetails.put("ACT_TYPE", mode);
         if (!isSourceSelected && !mode.equals("AUTOMATIC")) {
            JSONObject actData = new JSONObject();
            actData.put("ANALYSIS_STATUS", "ads.compliance.analyzer.status.unable_to_verify");
            actData.put("STATUS_ID", ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus());
            actDetails.put("ACT_DATA", actData);
         } else {
            switch (mode) {
               case "AUTOMATIC":
                  setAutomatedActResultData(
                     actDetails,
                     resourceBundle,
                     complianceData,
                     dataObject,
                     actRow,
                     componentAvailabilityInAutomatedActs,
                     consolidatedComponentNotAvailableDetails,
                     consolidatedDeviceNotAvailableDetails,
                     isSummary,
                     isConsolidated
                  );
                  break;
               case "DOCUMENT":
                  setDocumentActData(actDetails, dataObject, actRow);
                  break;
               case "REPORT":
                  setReportActData(
                     actDetails,
                     resourceBundle,
                     dataObject,
                     actRow,
                     componentAvailabilityInReportActs,
                     consolidatedComponentNotAvailableDetails,
                     consolidatedDeviceNotAvailableDetails
                  );
            }
         }
      }

      if (!consolidatedComponentNotAvailableDetails.isEmpty()) {
         JSONArray componentNotAvailableMapToArray = new JSONArray();

         for (Long key : consolidatedComponentNotAvailableDetails.keySet()) {
            componentNotAvailableMapToArray.put(consolidatedComponentNotAvailableDetails.get(key));
         }

         responseBuilder.addKeyPair("componentNotAvailable", new JSONObject().put("products", componentNotAvailableMapToArray));
      }

      if (!consolidatedDeviceNotAvailableDetails.isEmpty() && isSecurityPosture) {
         for (String key : consolidatedDeviceNotAvailableDetails.keySet()) {
            responseBuilder.addKeyPair("deviceNotAvailable", consolidatedDeviceNotAvailableDetails.get(key).getJSONObject("deviceNotAvailable"));
         }
      }

      return actList;
   }

   public static double getAverage(double a, double b, int count) {
      return (a * count + b) / (count + 1);
   }

   public static JSONObject getAveragePercentage(JSONObject percentageOne, JSONObject percentageTwo, int count, boolean last) {
      JSONObject result = new JSONObject();
      double failedPercentage = getAverage(percentageOne.getDouble("FAILED_PERCENTAGE"), percentageTwo.getDouble("FAILED_PERCENTAGE"), count);
      result.put("FAILED_PERCENTAGE", last ? (int)Math.round(failedPercentage) : failedPercentage);
      JSONArray percentageList = percentageOne.getJSONArray("PERCENTAGE_LIST");
      JSONArray resultList = new JSONArray();

      for (int i = 0; i < percentageList.length(); i++) {
         JSONObject status = new JSONObject();
         JSONObject status1 = percentageList.getJSONObject(i);
         JSONObject status2 = percentageTwo.getJSONArray("PERCENTAGE_LIST").getJSONObject(i);
         if (status1.getInt("STATUS_ID") == status2.getInt("STATUS_ID")) {
            status.put("STATUS_ID", status1.getInt("STATUS_ID"));
            status.put("COUNT", status1.getInt("COUNT") + status2.getInt("COUNT"));
            double percentage = getAverage(status1.getDouble("PERCENTAGE"), status2.getDouble("PERCENTAGE"), count);
            status.put("PERCENTAGE", last ? (int)Math.round(percentage) : percentage);
         }

         resultList.put(status);
      }

      result.put("PERCENTAGE_LIST", resultList);
      return result;
   }

   public static void calculatePercentage(JSONArray actList, long complianceId, JSONArray domainList) throws DataAccessException {
      JSONObject percentageList = null;

      for (int i = 0; i < domainList.length(); i++) {
         JSONObject statusGraph = calculatePercentage(actList, complianceId, domainList.getString(i));
         int totalPercentage = (Integer)statusGraph.remove("TOTAL_PERCENTAGE");
         int unableToVerifyPercentage = (Integer)statusGraph.remove("UNABLE_TO_VERIFY_PERCENTAGE");
         if (totalPercentage == 100 && unableToVerifyPercentage != 100) {
            if (percentageList == null) {
               percentageList = statusGraph;
            } else {
               percentageList = getAveragePercentage(percentageList, statusGraph, i, i == domainList.length() - 1);
            }
         }
      }

      if (percentageList != null && !percentageList.isEmpty()) {
         setPolicyRow(complianceId, percentageList);
      }
   }

   public static void setPolicyRow(long complianceId, JSONObject statusGraph) throws DataAccessException {
      DataObject dataObject = CommonUtil.getPersistence()
         .get("FwCompliancePolicyResults", new Criteria(new Column("FwCompliancePolicyResults", "POLICY_ID"), complianceId, 0));
      if (dataObject.isEmpty()) {
         Row row = new Row("FwCompliancePolicyResults");
         row.set("POLICY_ID", complianceId);
         row.set("PERCENTAGE", statusGraph);
         dataObject.addRow(row);
      } else {
         Row policyRow = dataObject.getFirstRow("FwCompliancePolicyResults");
         policyRow.set("PERCENTAGE", statusGraph);
         dataObject.updateRow(policyRow);
      }

      CommonUtil.getPersistence().update(dataObject);
   }

   public static void calculatePercentage(JSONArray actList, long complianceId) throws DataAccessException {
      JSONObject statusGraph = calculatePercentage(actList, complianceId, (String)null);
      int totalPercentage = (Integer)statusGraph.remove("TOTAL_PERCENTAGE");
      int unableToVerifyPercentage = (Integer)statusGraph.remove("UNABLE_TO_VERIFY_PERCENTAGE");
      if (totalPercentage == 100 && unableToVerifyPercentage != 100) {
         setPolicyRow(complianceId, statusGraph);
      }
   }

   public static JSONObject calculatePercentage(JSONArray actList, long complianceId, String domainName) {
      try {
         int failedPercentage = 0;
         int totalPercentage = 0;
         int unableToVerifyPercentage = 0;
         ComplianceAnalyzerConstants.ResponseStatusCode[] responseStatusCodes = ComplianceAnalyzerConstants.ResponseStatusCode.values();
         JSONArray status = new JSONArray();

         for (ComplianceAnalyzerConstants.ResponseStatusCode ignored : responseStatusCodes) {
            JSONObject statusCode = new JSONObject();
            statusCode.put("STATUS_ID", ignored.getStatus());
            statusCode.put("COUNT", 0);
            status.put(statusCode);
         }

         for (int i = 0; i < actList.length(); i++) {
            JSONObject actData = actList.getJSONObject(i).getJSONObject("ACT_DATA");
            int statusID = domainName != null ? actData.getJSONObject(domainName).getInt("STATUS_ID") : actData.getInt("STATUS_ID");

            for (int j = 0; j < status.length(); j++) {
               if (statusID == status.getJSONObject(j).getInt("STATUS_ID")) {
                  status.getJSONObject(j).put("COUNT", status.getJSONObject(j).getInt("COUNT") + 1);
               }
            }
         }

         for (int i = 0; i < status.length(); i++) {
            int percentage = (int)Math.round((double)(status.getJSONObject(i).getInt("COUNT") * 100) / actList.length());
            status.getJSONObject(i).put("PERCENTAGE", percentage);
            if (status.getJSONObject(i).getInt("STATUS_ID") == ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus()) {
               failedPercentage = percentage;
            }

            if (status.getJSONObject(i).getInt("STATUS_ID") == ComplianceAnalyzerConstants.ResponseStatusCode.UNABLE_TO_VERIFY.getStatus()) {
               unableToVerifyPercentage = percentage;
            }

            totalPercentage += percentage;
         }

         if (totalPercentage != 0 && totalPercentage != 100) {
            failedPercentage += 100 - totalPercentage;

            for (int i = 0; i < status.length(); i++) {
               if (status.getJSONObject(i).getInt("STATUS_ID") == ComplianceAnalyzerConstants.ResponseStatusCode.FAILED.getStatus()) {
                  status.getJSONObject(i).put("PERCENTAGE", failedPercentage);
               }
            }

            totalPercentage = 100;
         }

         JSONObject statusGraph = new JSONObject();
         statusGraph.put("FAILED_PERCENTAGE", failedPercentage);
         statusGraph.put("PERCENTAGE_LIST", status);
         statusGraph.put("TOTAL_PERCENTAGE", totalPercentage);
         statusGraph.put("UNABLE_TO_VERIFY_PERCENTAGE", unableToVerifyPercentage);
         return statusGraph;
      } catch (Exception var15) {
         throw new RuntimeException(var15);
      }
   }

   public static void setAutomatedActResultData(
      JSONObject actDetails,
      ADSResourceBundle resourceBundle,
      ComplianceData complianceData,
      DataObject dataObject,
      Row actRow,
      HashMap<String, JSONObject> componentNotAvailableInAutomatedActs,
      HashMap<Long, JSONObject> consolidatedComponentNotAvailableProductList,
      HashMap<String, JSONObject> consolidatedDeviceNotAvailableList,
      boolean isSummary,
      boolean isConsolidated
   ) throws Exception {
      Row actVsRuleRow = dataObject.getRow("FwComplianceActVsRules", actRow);
      if (actVsRuleRow != null) {
         Row ruleRow = dataObject.getRow("FwComplianceRules", actVsRuleRow);
         Long ruleId = (Long)ruleRow.get("RULE_ID");
         Long policyId = (Long)actRow.get("POLICY_ID");
         Criteria criteria = new Criteria(Column.getColumn("FwComplianceRuleParamMapping", "RULE_ID"), ruleId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("FwComplianceRuleParamMapping", "POLICY_ID"), policyId, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("FwComplianceRuleParamMapping", "IS_VIEW"), "true", 0));
         Iterator iterator = dataObject.getRows("FwComplianceRuleParamMapping", criteria);
         ArrayList<String> ruleParamValueList = new ArrayList<>();

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            ruleParamValueList.add((String)row.get("PARAM_VALUE"));
         }

         String[] ruleParamValueArray = new String[ruleParamValueList.size()];
         ruleParamValueArray = ruleParamValueList.toArray(ruleParamValueArray);
         actDetails.put("DESCRIPTION", resourceBundle.handleGetObject(actDetails.getString("DESCRIPTION"), ruleParamValueArray));
         ComplianceRuleData complianceRuleData = new ComplianceRuleData(ruleRow, dataObject);
         complianceRuleData.setRuleParams(dataObject);
         complianceRuleData.setSelectedSourceData(complianceData);
         ArrayList<String> criteriaList = new ArrayList<>();

         for (SourceCriteria sourceCriteria : complianceRuleData.getSourceCriteriaList()) {
            if (!criteriaList.contains(sourceCriteria.getCriteriaName())) {
               criteriaList.add(sourceCriteria.getCriteriaName());
            }
         }

         ComplianceRuleAnalyzerInterface ruleAnalyzerInterface = complianceRuleData.getAnalyzer();
         JSONObject results = ruleAnalyzerInterface.getResults(complianceRuleData, complianceRuleData.getSelectedSourceCriteria(), isSummary, isConsolidated);
         if (!isSummary) {
            results.put("RESULT_TYPE", ruleAnalyzerInterface.getResultTypeDetails(complianceRuleData));
         }

         actDetails.put(
            "WARNINGS",
            getComplianceActWarningDetails(
               criteriaList, componentNotAvailableInAutomatedActs, consolidatedComponentNotAvailableProductList, consolidatedDeviceNotAvailableList
            )
         );
         actDetails.put("ACT_DATA", results);
      }
   }

   public static void setDocumentActData(JSONObject actDetails, DataObject dataObject, Row actRow) throws DataAccessException {
      Row documentRow = dataObject.getRow("FwComplianceDocuments", actRow);
      JSONObject actData = new JSONObject();
      actData.put("ANALYSIS_STATUS", "ads.compliance.analyzer.status.manual_verification");
      actData.put("STATUS_ID", ComplianceAnalyzerConstants.ResponseStatusCode.ATTENTION.getStatus());
      if (documentRow != null) {
         actData.put("ANALYSIS_STATUS", "ads.common.status.success");
         actData.put("STATUS_ID", ComplianceAnalyzerConstants.ResponseStatusCode.SUCCESS.getStatus());
         String fileName = (String)documentRow.get("UPLOADED_FILE_NAME");
         long fileID = (Long)documentRow.get("DOCUMENT_ID");
         actData.put("FILE_ID", fileID);
         actData.put("FILE_NAME", fileName);
      }

      actDetails.put("ACT_DATA", actData);
   }

   public static void setReportActData(
      JSONObject actDetails,
      ADSResourceBundle resourceBundle,
      DataObject dataObject,
      Row actRow,
      HashMap<String, JSONObject> componentNotAvailableInReportActs,
      HashMap<Long, JSONObject> consolidatedComponentNotAvailableProductList,
      HashMap<String, JSONObject> consolidatedDeviceNotAvailableList
   ) throws DataAccessException {
      JSONObject actData = new JSONObject();
      actData.put("ANALYSIS_STATUS", "ads.compliance.analyzer.status.manual_verification");
      actData.put("STATUS_ID", ComplianceAnalyzerConstants.ResponseStatusCode.MANUAL_VERIFICATION.getStatus());
      JSONArray reportdata = new JSONArray();
      DataObject actDataObject = dataObject.getDataObject(dataObject.getTableNames(), actRow);
      Iterator reportGroupIterator = actDataObject.getRows("ComplianceReportGroup");
      List<String> criteriaList = new ArrayList<>();

      while (reportGroupIterator.hasNext()) {
         JSONObject reportGroupObject = new JSONObject();
         Row reportGroupRow = (Row)reportGroupIterator.next();
         Long productId = (Long)reportGroupRow.get("PRODUCT_ID");
         String criteraName = (String)reportGroupRow.get("CRITERIA_NAME");
         if (!criteriaList.contains(criteraName)) {
            criteriaList.add(criteraName);
         }

         Long groupID = (Long)reportGroupRow.get("COMPONENT_ID");
         Row componentRow = dataObject.getRow("ADSModuleVsComponent", new Criteria(Column.getColumn("ADSModuleVsComponent", "COMPONENT_ID"), groupID, 0));
         reportGroupObject.put("PRODUCT_ID", productId);
         reportGroupObject.put("CRITERIA_NAME", criteraName);
         reportGroupObject.put("GROUP_NAME", resourceBundle.getString((String)componentRow.get("COMPONENT_NAME")));
         JSONArray reportListJSONArray = new JSONArray();
         Iterator reportListIterator = dataObject.getRows(
            "ComplianceReportDetails", new Criteria(Column.getColumn("ComplianceReportDetails", "COMPONENT_ID"), groupID, 0)
         );

         while (reportListIterator.hasNext()) {
            Row reportRow = (Row)reportListIterator.next();
            JSONObject reportJSON = new JSONObject();
            Long reportId = (Long)reportRow.get("REPORT_ID");
            reportJSON.put("REPORT_ID", reportId);
            String reportName = (String)reportRow.get("REPORT_NAME");
            if (resourceBundle != null) {
               reportName = resourceBundle.getString(reportName);
            }

            reportJSON.put("REPORT_NAME", reportName);
            reportListJSONArray.put(reportJSON);
         }

         reportGroupObject.put("REPORT_LIST", reportListJSONArray);
         reportdata.put(reportGroupObject);
      }

      actDetails.put(
         "WARNINGS",
         getComplianceActWarningDetails(
            criteriaList, componentNotAvailableInReportActs, consolidatedComponentNotAvailableProductList, consolidatedDeviceNotAvailableList
         )
      );
      actData.put("REPORT_DATA", reportdata);
      actDetails.put("ACT_DATA", actData);
   }

   public static JSONArray getComplianceActWarningDetails(
      List<String> criteriaList,
      HashMap<String, JSONObject> componentNotAvailableInActs,
      HashMap<Long, JSONObject> consolidatedComponentNotAvailableProductList,
      HashMap<String, JSONObject> consolidatedDeviceNotAvailableList
   ) {
      JSONArray complianceActWarningDetails = new JSONArray();
      HashMap<String, JSONObject> deviceNotAvailableDetailsMap = new HashMap<>();
      HashMap<Long, JSONObject> actBasedComponentNotAvailableProductList = new HashMap<>();

      for (String criteria : criteriaList) {
         JSONObject reportData = componentNotAvailableInActs.get(criteria);
         JSONArray componentNotAvailableProductList = reportData.optJSONObject("componentNotAvailable", new JSONObject())
            .optJSONObject("multiple", new JSONObject())
            .optJSONArray("products", new JSONArray());

         for (int i = 0; i < componentNotAvailableProductList.length(); i++) {
            JSONObject componentNotAvailable = componentNotAvailableProductList.optJSONObject(i);
            Long productId = CommonUtil.getProductIdByTagName(componentNotAvailable.optString("TAG_NAME"));
            componentNotAvailable.put("PRODUCT_ID", productId);
            actBasedComponentNotAvailableProductList.put(productId, componentNotAvailable);
            consolidatedComponentNotAvailableProductList.put(productId, componentNotAvailable);
         }

         JSONObject deviceNotAvailableDetails = reportData.optJSONObject("deviceNotAvailable", new JSONObject());
         if (deviceNotAvailableDetails.optBoolean("availability")) {
            deviceNotAvailableDetails.remove("availability");
         }

         if (!deviceNotAvailableDetails.isEmpty() && !deviceNotAvailableDetailsMap.containsKey(deviceNotAvailableDetails.optString("displayText"))) {
            if (deviceNotAvailableDetails.has("url")) {
               deviceNotAvailableDetails.put("TAB_ID", reportData.get("TAB_ID"));
            }

            deviceNotAvailableDetailsMap.put(
               deviceNotAvailableDetails.optString("displayText"), new JSONObject().put("deviceNotAvailable", deviceNotAvailableDetails)
            );
            consolidatedDeviceNotAvailableList.put(
               deviceNotAvailableDetails.optString("displayText"), new JSONObject().put("deviceNotAvailable", deviceNotAvailableDetails)
            );
         }
      }

      for (String key : deviceNotAvailableDetailsMap.keySet()) {
         complianceActWarningDetails.put(deviceNotAvailableDetailsMap.get(key));
      }

      if (!actBasedComponentNotAvailableProductList.isEmpty()) {
         JSONObject componentNotAvailableProductList = new JSONObject();
         JSONArray componentNotAvailableMapToJSONArray = new JSONArray();

         for (Long key : actBasedComponentNotAvailableProductList.keySet()) {
            componentNotAvailableMapToJSONArray.put(actBasedComponentNotAvailableProductList.get(key));
         }

         componentNotAvailableProductList.put("componentNotAvailable", new JSONObject().put("products", componentNotAvailableMapToJSONArray));
         complianceActWarningDetails.put(componentNotAvailableProductList);
      }

      return !complianceActWarningDetails.isEmpty() ? complianceActWarningDetails : null;
   }
}
