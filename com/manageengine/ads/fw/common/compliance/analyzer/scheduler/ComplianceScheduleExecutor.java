package com.manageengine.ads.fw.common.compliance.analyzer.scheduler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.analyzer.data.ComplianceData;
import com.manageengine.ads.fw.common.compliance.analyzer.util.ComplianceRuleADGPOUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public abstract class ComplianceScheduleExecutor {
   protected boolean isComplete = false;
   protected Long scheduleId;
   private static final Logger LOGGER = Logger.getLogger(ComplianceScheduleExecutor.class.getName());
   protected JSONArray scheduleSourceList;
   protected Long compliancePolicyId;

   public ComplianceScheduleExecutor(Long scheduleId) {
      this.scheduleId = scheduleId;
   }

   public abstract JSONObject execute(JSONObject var1) throws Exception;

   public abstract boolean setResults(JSONObject var1);

   public boolean isComplete() {
      return this.isComplete;
   }

   public void setScheduleSourceList(JSONArray scheduleSourceList) {
      this.scheduleSourceList = scheduleSourceList;
   }

   public void init(Long compliancePolicyId) throws Exception {
      this.compliancePolicyId = compliancePolicyId;
      if (this.scheduleSourceList == null) {
         this.scheduleSourceList = new JSONArray();
         ComplianceData complianceData = new ComplianceData(compliancePolicyId);
         DataObject dataObject = complianceData.getDataObject();
         Iterator<?> iterator = dataObject.getRows(
            "FwCompliancePolicyVsCriteria",
            new Criteria(Column.getColumn("FwCompliancePolicyCriteriaVsSchedule", "SCHEDULE_ID"), this.scheduleId, 0),
            new Join("FwCompliancePolicyCriteriaVsSchedule", "FwCompliancePolicyVsCriteria", new String[]{"POLICY_VS_CRITERIA_ID"}, new String[]{"MAP_ID"}, 2)
         );
         List<String> sourceCriteriaList = new ArrayList<>();

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            if (row.get("POLICY_ID").equals(compliancePolicyId)) {
               sourceCriteriaList.add(String.valueOf(dataObject.getRow("FwSourceCriteria", row).get("CRITERIA_NAME")));
            }
         }

         for (String sourceCriteria : sourceCriteriaList) {
            JSONObject selectedSourceData = complianceData.getSelectedSourceData(sourceCriteria);
            if (selectedSourceData != null) {
               JSONArray groupData = selectedSourceData.optJSONArray("GROUP_DATA");
               List<String> sourceList = new ArrayList<>();

               for (int i = 0; i < groupData.length(); i++) {
                  JSONArray elements = groupData.getJSONObject(i).optJSONArray("ELEMENTS");

                  for (int k = 0; k < elements.length(); k++) {
                     String sourceName = sourceCriteria.equals("domainList")
                        ? ComplianceRuleADGPOUtil.getDomainName(elements.getJSONObject(k).getString("ELEMENT_ID"))
                        : (
                           sourceCriteria.equals("windowsList")
                              ? elements.getJSONObject(k).optJSONObject("DETAILS", new JSONObject()).optString("DOMAIN")
                              : elements.getJSONObject(k).get("ELEMENT_ID").toString()
                        );
                     if (!sourceName.isEmpty() && !sourceList.contains(sourceName)) {
                        sourceList.add(sourceName);
                     }
                  }
               }

               JSONUtil.concatJSONArray(this.scheduleSourceList, JSONUtil.convertListToJSONArray(sourceList), false);
            }
         }
      } else {
         for (int i = 0; i < this.scheduleSourceList.length(); i++) {
            this.scheduleSourceList.put(i, ComplianceRuleADGPOUtil.getDomainName(this.scheduleSourceList.getString(i)));
         }
      }

      if (this.execute(new JSONObject().put("SOURCE_LIST", this.scheduleSourceList).put("POLICY_ID", compliancePolicyId)).optBoolean("ERROR")) {
         throw new Exception("Exception in ComplianceScheduleExecutor Impl Class | " + this.getClass().getSimpleName());
      }
   }

   public void setComplete(String status) {
      try {
         ComplianceSchedulerUtil.updateScheduleStatus(this.compliancePolicyId, this.scheduleId, status);
      } catch (DataAccessException var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while updating schedule status", (Throwable)var3);
      }

      this.isComplete = true;
   }

   public String getCurrentStatus() {
      return this.isComplete ? "COMPLETED" : "RUNNING";
   }
}
