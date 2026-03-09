package com.manageengine.ads.fw.onpremise.compliance.analyzer;

import com.manageengine.ads.fw.common.compliance.analyzer.scheduler.ComplianceAnalysisScheduleData;
import com.manageengine.ads.fw.common.compliance.analyzer.scheduler.ComplianceSchedulerData;
import java.util.logging.Level;
import java.util.logging.Logger;

class ScheduleThread extends Thread {
   private static final Logger LOGGER = Logger.getLogger(ScheduleThread.class.getName());
   ComplianceAnalysisScheduleData complianceAnalysisScheduleData;
   Long compliancePolicyId;
   ComplianceSchedulerData complianceSchedulerData;

   ScheduleThread(ComplianceAnalysisScheduleData complianceAnalysisScheduleData, Long compliancePolicyId, ComplianceSchedulerData complianceSchedulerData) {
      this.complianceAnalysisScheduleData = complianceAnalysisScheduleData;
      this.compliancePolicyId = compliancePolicyId;
      this.complianceSchedulerData = complianceSchedulerData;
   }

   @Override
   public void run() {
      if (this.complianceAnalysisScheduleData != null) {
         this.initiateAnalysis(this.complianceAnalysisScheduleData, this.compliancePolicyId);
      } else {
         for (int i = 0; i < this.complianceSchedulerData.getDependentScheduleList().size(); i++) {
            this.initiateAnalysis(this.complianceSchedulerData.getDependentScheduleList().get(i), this.compliancePolicyId);
         }
      }
   }

   private void initiateAnalysis(ComplianceAnalysisScheduleData complianceAnalysisScheduleData, Long compliancePolicyId) {
      try {
         complianceAnalysisScheduleData.getComplianceScheduleExecutor().init(compliancePolicyId);
      } catch (Exception var4) {
         complianceAnalysisScheduleData.getComplianceScheduleExecutor().setComplete("FAILED");
         LOGGER.log(
            Level.SEVERE,
            String.format(
               "Exception occurred in Analysis Schedule | Impl Class : %s",
               complianceAnalysisScheduleData.getComplianceScheduleExecutor().getClass().getSimpleName()
            ),
            (Throwable)var4
         );
      }
   }
}
