package com.manageengine.ads.fw.common.compliance.analyzer.scheduler;

public class ComplianceAnalysisScheduleData {
   private Long policyId;
   private Long scheduleId;
   private ComplianceScheduleExecutor complianceScheduleExecutor;
   private final Long priorityID;

   public ComplianceAnalysisScheduleData(Long scheduleId, ComplianceScheduleExecutor complianceScheduleExecutor, Long policyId, Long priorityID) {
      this.scheduleId = scheduleId;
      this.complianceScheduleExecutor = complianceScheduleExecutor;
      this.priorityID = priorityID;
      this.policyId = policyId;
   }

   public Long getScheduleId() {
      return this.scheduleId;
   }

   public Long getPriorityID() {
      return this.priorityID;
   }

   public ComplianceScheduleExecutor getComplianceScheduleExecutor() {
      return this.complianceScheduleExecutor;
   }

   public Long getPolicyId() {
      return this.policyId;
   }
}
