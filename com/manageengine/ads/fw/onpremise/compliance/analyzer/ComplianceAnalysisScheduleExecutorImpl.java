package com.manageengine.ads.fw.onpremise.compliance.analyzer;

import com.manageengine.ads.fw.common.compliance.analyzer.ComplianceAnalysisScheduleExecutor;
import com.manageengine.ads.fw.common.compliance.analyzer.scheduler.ComplianceAnalysisScheduleData;
import com.manageengine.ads.fw.common.compliance.analyzer.scheduler.ComplianceSchedulerData;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ComplianceAnalysisScheduleExecutorImpl implements ComplianceAnalysisScheduleExecutor {
   public static final ExecutorService EXECUTOR_SERVICE = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
   private static final Logger LOGGER = Logger.getLogger(ComplianceAnalysisScheduleExecutorImpl.class.getName());

   @Override
   public void runAnalysis(ComplianceSchedulerData complianceSchedulerData, Long compliancePolicyId) {
      LOGGER.log(Level.INFO, "Initiating Compliance Analysis Schedule | Policy ID : {0}", new Object[]{compliancePolicyId});
      EXECUTOR_SERVICE.submit(new ScheduleThread(null, compliancePolicyId, complianceSchedulerData));

      for (int i = 0; i < complianceSchedulerData.getIndependentScheduleList().size(); i++) {
         ComplianceAnalysisScheduleData complianceAnalysisScheduleData = complianceSchedulerData.getIndependentScheduleList().get(i);
         EXECUTOR_SERVICE.submit(new ScheduleThread(complianceAnalysisScheduleData, compliancePolicyId, null));
      }
   }
}
