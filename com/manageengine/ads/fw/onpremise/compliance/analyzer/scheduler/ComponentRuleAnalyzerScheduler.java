package com.manageengine.ads.fw.onpremise.compliance.analyzer.scheduler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.compliance.analyzer.db.ComplianceDBUtil;
import com.manageengine.ads.fw.common.compliance.analyzer.scheduler.ComplianceScheduleExecutor;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.onpremise.compliance.OnPremComplianceImpl;
import com.manageengine.ads.fw.onpremise.compliance.analyzer.ComplianceAnalyzerUtil;
import java.util.Properties;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ComponentRuleAnalyzerScheduler extends ComplianceScheduleExecutor {
   public static final Logger LOGGER = Logger.getLogger(ComponentRuleAnalyzerScheduler.class.getName());

   public ComponentRuleAnalyzerScheduler(Long scheduleId) {
      super(scheduleId);
   }

   @Override
   public JSONObject execute(JSONObject scheduleData) throws Exception {
      boolean throwException = false;
      JSONObject responseErrorCode = new JSONObject();
      boolean isCompleted = false;

      try {
         OnPremComplianceImpl onPremComplianceImpl = new OnPremComplianceImpl();
         if (scheduleData.getJSONArray("SOURCE_LIST").length() == 0) {
            this.setComplete("FAILED");
            return responseErrorCode;
         }

         DataObject dataObject = ComplianceDBUtil.getComplianceAnalyzerScheduleDetailsDataObject(this.scheduleId, this.compliancePolicyId, null);
         Row criteriaRow = dataObject.getFirstRow("FwSourceCriteria");
         Row scheduleRow = dataObject.getFirstRow("FwComplianceRuleSchedules");
         JSONObject requestJSONObject = new JSONObject();
         requestJSONObject.put("SCHEDULE_NAME", scheduleRow.get("SCHEDULE_NAME"));
         requestJSONObject.put("PRODUCT_NAME", CommonUtil.getProductName());
         requestJSONObject.put("POLICY_UNIQUE_NAME", dataObject.getFirstValue("FWCompliancePolicyVsUniqueName", "UNIQUE_NAME"));
         requestJSONObject.put("SOURCE_LIST", scheduleData.getJSONArray("SOURCE_LIST"));
         requestJSONObject.put("IS_SAME_PRODUCT_STORAGE", scheduleData.optBoolean("IS_SAME_PRODUCT_STORAGE", true));
         requestJSONObject.put("RULE_NAME", scheduleData.optString("RULE_NAME"));
         ComplianceAnalyzerUtil.setUserCredentials();
         JSONObject apiResponseJSON = onPremComplianceImpl.getComplianceData(
            Long.parseLong(String.valueOf(criteriaRow.get("PRODUCT_ID"))), "RUN_COMPLIANCE_ANALYSIS", requestJSONObject, new Properties(), null
         );
         if (apiResponseJSON != null && apiResponseJSON.get("STATUS").equals("SUCCESS")) {
            ExecutorService executorService = Executors.newSingleThreadExecutor();
            Future future = executorService.submit(
               new Callable() {
                  @Override
                  public Object call() {
                     try {
                        String status = "STARTED";

                        while (true) {
                           DataObject historyDataObject = CommonUtil.getPersistence()
                              .get(
                                 "FwComplianceRuleScheduleHistory",
                                 new Criteria(
                                    Column.getColumn("FwComplianceRuleScheduleHistory", "SCHEDULE_ID"), ComponentRuleAnalyzerScheduler.this.scheduleId, 0
                                 )
                              );
                           if (historyDataObject.isEmpty()) {
                              return status;
                           }

                           Row historyRow = historyDataObject.getFirstRow("FwComplianceRuleScheduleHistory");
                           status = (String)historyRow.get("STATUS");
                           if (!status.equals("STARTED")) {
                              return status;
                           }

                           Thread.sleep(20000L);
                        }
                     } catch (Exception var4) {
                        throw new RuntimeException(var4);
                     }
                  }
               }
            );
            isCompleted = !future.get(600L, TimeUnit.SECONDS).equals("STARTED");
            executorService.shutdown();
         }
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception in initializing Run analysis schedule", (Throwable)var13);
         throwException = true;
      }

      if (!isCompleted) {
         this.setComplete("FAILED");
      }

      LOGGER.log(Level.INFO, "Run analysis schedule Completed");
      responseErrorCode.put("ERROR", throwException);
      return responseErrorCode;
   }

   @Override
   public boolean setResults(JSONObject results) {
      return true;
   }
}
