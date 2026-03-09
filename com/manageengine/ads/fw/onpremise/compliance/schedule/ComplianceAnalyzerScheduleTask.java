package com.manageengine.ads.fw.onpremise.compliance.schedule;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.common.compliance.analyzer.scheduler.ComplianceSchedulerUtil;
import com.manageengine.ads.fw.common.compliance.reporter.handler.ComplianceHandler;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ComplianceAnalyzerScheduleTask implements Task {
   private static final Logger LOGGER = Logger.getLogger(ComplianceAnalyzerScheduleTask.class.getName());

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      Long compliancePolicyID = null;
      LOGGER.log(Level.INFO, "Compliance Analyzer schedule starts for schedule ID {0}", taskContext.getScheduleID());

      try {
         if (!ComplianceHandler.handleDemoMode(null, "RUN_COMPLIANCE_ANALYSIS", new ResponseBuilder())) {
            Criteria policyIdCriteria = new Criteria(
               Column.getColumn("FWComplianceAnalysisScheduleConfiguration", "SCHEDULE_ID"), taskContext.getScheduleID(), 0
            );
            compliancePolicyID = (Long)CommonUtil.getPersistence()
               .get("FWComplianceAnalysisScheduleConfiguration", policyIdCriteria)
               .getFirstValue("FWComplianceAnalysisScheduleConfiguration", "COMPLIANCE_POLICY_ID");
            ComplianceSchedulerUtil.initiateAnalysisSchedules(compliancePolicyID, false, null);
         }
      } catch (DataAccessException var4) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting compliance policy ID", (Throwable)var4);
      } catch (Exception var5) {
         LOGGER.log(
            Level.SEVERE, String.format("Exception occurred while running compliance analyzer schedule for policy ID %s", compliancePolicyID), (Throwable)var5
         );
      }
   }

   public void stopTask() throws TaskExecutionException {
   }
}
