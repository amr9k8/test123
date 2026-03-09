package com.manageengine.ads.fw.common.compliance.analyzer.scheduler;

import java.util.ArrayList;
import org.json.JSONObject;

public class ComplianceSchedulerData {
   ArrayList<ComplianceAnalysisScheduleData> dependentScheduleList = new ArrayList<>();
   ArrayList<ComplianceAnalysisScheduleData> independentScheduleList = new ArrayList<>();
   public JSONObject scheduleparms = new JSONObject();

   public JSONObject getParams() {
      return this.scheduleparms;
   }

   public ComplianceSchedulerData(JSONObject params) {
      this.scheduleparms = params;
   }

   public void addSchedulerData(ComplianceAnalysisScheduleData instance) {
      if (instance.getPriorityID() == 0L) {
         this.independentScheduleList.add(instance);
      } else {
         this.dependentScheduleList.add(instance);
      }
   }

   public ArrayList<ComplianceAnalysisScheduleData> getDependentScheduleList() {
      return this.dependentScheduleList;
   }

   public ArrayList<ComplianceAnalysisScheduleData> getIndependentScheduleList() {
      return this.independentScheduleList;
   }
}
