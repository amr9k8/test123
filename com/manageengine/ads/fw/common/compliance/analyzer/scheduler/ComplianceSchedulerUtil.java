package com.manageengine.ads.fw.common.compliance.analyzer.scheduler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.analyzer.ComplianceAnalysisScheduleExecutor;
import com.manageengine.ads.fw.common.compliance.analyzer.constants.ComplianceAnalyzerConstants;
import com.manageengine.ads.fw.common.compliance.analyzer.db.ComplianceDBUtil;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ComplianceSchedulerUtil {
   private static final Logger LOGGER = Logger.getLogger(ComplianceSchedulerUtil.class.getName());

   public static void updateScheduleStatus(Long compliancePolicyID, Long scheduleId, String status) throws DataAccessException {
      updateScheduleStatus(compliancePolicyID, null, scheduleId, status, null, null);
   }

   public static void updateScheduleStatus(Long compliancePolicyID, String policyUniqueName, Long scheduleId, String status, Long startTime, Long endTime) throws DataAccessException {
      compliancePolicyID = compliancePolicyID == null ? ComplianceDBUtil.getPolicyId(policyUniqueName) : compliancePolicyID;
      DataObject dataObject = ComplianceDBUtil.getComplianceAnalyzerScheduleHistoryDataObject(compliancePolicyID, scheduleId);
      Row historyRow = dataObject.getRow("FwComplianceRuleScheduleHistory", (Criteria)null);
      boolean isNew = false;
      if (historyRow == null) {
         historyRow = new Row("FwComplianceRuleScheduleHistory");
         isNew = true;
      }

      if (status.equals("STARTED") || isNew) {
         historyRow.set("START_TIME", startTime != null ? startTime : System.currentTimeMillis());
      }

      if (status.equals("COMPLETED") || isNew) {
         historyRow.set("END_TIME", endTime != null ? endTime : System.currentTimeMillis());
      }

      historyRow.set("STATUS", status);
      if (isNew) {
         historyRow.set("SCHEDULE_ID", scheduleId);
         historyRow.set("POLICY_ID", compliancePolicyID);
         dataObject.addRow(historyRow);
      } else {
         dataObject.updateRow(historyRow);
      }

      CommonUtil.getPersistence().update(dataObject);
   }

   public static HashMap getScheduleDetails(long compliancePolicyId, boolean isCustomCompliance) throws DataAccessException {
      DataObject dataObject = ComplianceDBUtil.getComplianceAnalyzerScheduleDataObject(compliancePolicyId, isCustomCompliance);
      return getScheduleDetails(compliancePolicyId, dataObject);
   }

   public static HashMap getScheduleDetails(Long compliancePolicyId, DataObject dataObject) throws DataAccessException {
      HashMap scheduleDetails = new HashMap();
      Criteria policyCriteria = new Criteria(Column.getColumn("FwComplianceRuleScheduleHistory", "POLICY_ID"), compliancePolicyId, 0);
      Iterator iterator = dataObject.getRows("FwComplianceRuleScheduleHistory", policyCriteria);
      String status = "COMPLETED";
      long lastExecutedTime = Long.MIN_VALUE;
      int totalCount = 0;
      int failedCount = 0;
      int successCount = 0;

      while (iterator.hasNext()) {
         Row row = (Row)iterator.next();
         String historyStatus = (String)row.get("STATUS");
         Long lastExecutedTimeFromDB = (Long)row.get("END_TIME");
         if (historyStatus.equals("RUNNING") || historyStatus.equals("STARTED")) {
            status = "RUNNING";
            if (lastExecutedTimeFromDB != null) {
               lastExecutedTime = Math.max(lastExecutedTime, lastExecutedTimeFromDB);
            }
            break;
         }

         if (historyStatus.equals("COMPLETED")) {
            successCount++;
         } else {
            failedCount++;
         }

         totalCount++;
         if (lastExecutedTimeFromDB != null) {
            lastExecutedTime = Math.max(lastExecutedTime, lastExecutedTimeFromDB);
         }
      }

      if (!status.equals("RUNNING")) {
         if (failedCount == totalCount) {
            status = "FAILED";
         } else if (successCount != totalCount) {
            status = "PARTIALLY_COMPLETED";
         }

         if (lastExecutedTime != Long.MIN_VALUE) {
            scheduleDetails.put(ComplianceAnalyzerConstants.RequestConstants.LAST_EXECUTED_TIME, lastExecutedTime);
         }
      }

      scheduleDetails.put("SCHEDULE_STATUS", status);
      return scheduleDetails;
   }

   public static void initiateAnalysisSchedules(Long compliancePolicyId, boolean isCustomCompliance, JSONArray sourceCriteria) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("FwCompliancePolicyVsCriteria", "POLICY_ID"), compliancePolicyId, 0);
      DataObject dataObject = ComplianceDBUtil.getComplianceAnalyzerDataObject(
         compliancePolicyId, isCustomCompliance, null, criteria, false, false, true, false, false, false, true, false, false, false
      );
      dataObject.sortRows("FwComplianceRuleSchedules", new SortColumn[]{new SortColumn(Column.getColumn("FwComplianceRuleSchedules", "PRIORITY_ID"), true)});
      Iterator iterator = dataObject.getRows("FwComplianceRuleSchedules");
      JSONObject requestData = new JSONObject();
      ComplianceSchedulerData complianceSchedulerData = new ComplianceSchedulerData(requestData);

      while (iterator.hasNext()) {
         Row scheduleRow = (Row)iterator.next();
         Long scheduleId = (Long)scheduleRow.get("SCHEDULE_ID");
         Long priorityID = (Long)scheduleRow.get("PRIORITY_ID");
         updateScheduleStatus(compliancePolicyId, scheduleId, "STARTED");
         ComplianceScheduleExecutor complianceScheduleExecutor = (ComplianceScheduleExecutor)Class.forName((String)scheduleRow.get("SCHEDULE_CLASS"))
            .getConstructor(Long.class)
            .newInstance(scheduleId);
         if (sourceCriteria != null) {
            complianceScheduleExecutor.setScheduleSourceList(sourceCriteria);
         }

         complianceSchedulerData.addSchedulerData(new ComplianceAnalysisScheduleData(scheduleId, complianceScheduleExecutor, compliancePolicyId, priorityID));
      }

      ComplianceAnalysisScheduleExecutor complianceAnalysisScheduleExecutor = (ComplianceAnalysisScheduleExecutor)ObjectFactory.getInstance()
         .getImpl("COMPLIANCE_ANALYSIS_SCHEDULE_EXECUTOR_IMPL");
      complianceAnalysisScheduleExecutor.runAnalysis(complianceSchedulerData, compliancePolicyId);
      if (compliancePolicyId != null) {
         ComplianceHandler.percentageAnalysis(compliancePolicyId, isCustomCompliance, true);
      }
   }

   public static synchronized boolean initiateAnalysisInSequence(Long policyId, boolean isCustomCompliance, JSONArray sourceCriteria, Long exportId) throws Exception {
      LOGGER.log(Level.INFO, "Checking running Schedule Status for PolicyID {0}", policyId);
      if (isAnalysisRunning(policyId, isCustomCompliance)) {
         LOGGER.log(Level.INFO, "Already an Analysis is Running for PolicyID {0}, Waiting for it to Complete", policyId);
         if (waitTillAnalysisCompletes(policyId, isCustomCompliance)) {
            LOGGER.log(
               Level.INFO,
               "Existing running analysis was completed , Initiating new analysis for {0} with criteria {1}",
               new Object[]{policyId, sourceCriteria}
            );
            initiateAnalysisSchedules(policyId, isCustomCompliance, sourceCriteria);
            ObjectFactory.getInstance().getExportAdapter().updateExportStatus(exportId, "INITIALIZING");
            if (exportId != null) {
               ComplianceHandler.setExportLoadingMessage(exportId, "ads.compliance.running_analysis");
            }

            return true;
         } else {
            return false;
         }
      } else {
         LOGGER.log(Level.INFO, "Initiating new analysis for {0} with criteria {1}", new Object[]{policyId, sourceCriteria});
         initiateAnalysisSchedules(policyId, isCustomCompliance, sourceCriteria);
         ObjectFactory.getInstance().getExportAdapter().updateExportStatus(exportId, "INITIALIZING");
         if (exportId != null) {
            ComplianceHandler.setExportLoadingMessage(exportId, "ads.compliance.running_analysis");
         }

         return true;
      }
   }

   public static synchronized boolean waitTillAnalysisCompletes(Long policyId, boolean isCustomCompliance) throws DataAccessException, InterruptedException {
      long maxWaitThreshold = Long.parseLong(ObjectFactory.getServiceProperty("ads.compliance.analysis.schedule.max_threshold", "600000"));

      for (long currentWaitTime = 0L; isAnalysisRunning(policyId, isCustomCompliance); currentWaitTime += 5000L) {
         if (maxWaitThreshold < currentWaitTime) {
            LOGGER.log(Level.INFO, "Analysis Running for policyID {0}, exceeded max threshold marking as failed", policyId);
            return false;
         }

         LOGGER.log(Level.INFO, "Analysis Running for policyID {0}, so going to wait for 5 seconds", policyId);
         Thread.sleep(5000L);
      }

      LOGGER.log(Level.INFO, "Analysis Wait for policyID {0} Completed", policyId);
      return true;
   }

   public static synchronized boolean isAnalysisRunning(Long policyId, boolean isCustomCompliance) throws DataAccessException {
      return getScheduleDetails(policyId.longValue(), isCustomCompliance).get("SCHEDULE_STATUS").equals("RUNNING");
   }
}
