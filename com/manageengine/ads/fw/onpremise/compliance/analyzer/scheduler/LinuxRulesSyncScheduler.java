package com.manageengine.ads.fw.onpremise.compliance.analyzer.scheduler;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class LinuxRulesSyncScheduler extends ComponentRuleAnalyzerScheduler {
   public static final Logger LOGGER = Logger.getLogger(LinuxRulesSyncScheduler.class.getName());

   public LinuxRulesSyncScheduler(Long scheduleId) {
      super(scheduleId);
   }

   public void addRow(DataObject dataObject, String deviceId, String hostName, String ruleName, Object ruleValue, String statusMsg) {
      try {
         Row row = new Row("FwLinuxRuleExecutionResults");
         row.set("HOST_ID", Long.parseLong(deviceId));
         row.set("HOST_NAME", hostName);
         if (ruleName != null && ruleValue != null) {
            row.set("RULE_NAME", ruleName);
            row.set("RULE_VALUE", ruleValue);
         } else {
            row.set("STATUS_MESSAGE", statusMsg);
         }

         dataObject.addRow(row);
      } catch (DataAccessException var8) {
         throw new RuntimeException(var8);
      }
   }

   @Override
   public JSONObject execute(JSONObject scheduleData) throws Exception {
      LOGGER.log(Level.INFO, "Linux Execution Started");
      scheduleData.put("IS_SAME_PRODUCT_STORAGE", false);
      scheduleData.put("RULE_NAME", "LINUX_ANALYZER");
      JSONObject executionStatus = super.execute(scheduleData);
      LOGGER.log(Level.INFO, "Linux Execution Completed");
      return executionStatus;
   }

   @Override
   public boolean setResults(JSONObject results) {
      boolean throwException = false;

      try {
         if (results != null && !results.isEmpty()) {
            Iterator<String> deviceIDsIterator = results.keys();
            List<String> deviceIdList = new ArrayList<>();

            while (deviceIDsIterator.hasNext()) {
               deviceIdList.add(deviceIDsIterator.next());
            }

            DataObject dataObject = CommonUtil.getPersistence()
               .get("FwLinuxRuleExecutionResults", new Criteria(new Column("FwLinuxRuleExecutionResults", "HOST_ID"), deviceIdList.toArray(), 8));

            for (String deviceId : deviceIdList) {
               JSONObject ruleResult = results.optJSONObject(deviceId, new JSONObject());
               String hostName = ruleResult.optString("HOST_NAME");
               JSONObject resultList = ruleResult.optJSONObject("RESULT_LIST");
               Criteria deviceIdCriteria = new Criteria(new Column("FwLinuxRuleExecutionResults", "HOST_ID"), deviceId, 0);
               String statusMsg = ruleResult.optString("STATUS_MESSAGE");
               dataObject.deleteRows("FwLinuxRuleExecutionResults", deviceIdCriteria);
               if (!ruleResult.isEmpty()) {
                  if (resultList.isEmpty()) {
                     this.addRow(dataObject, deviceId, hostName, null, null, statusMsg);
                  } else {
                     Iterator<String> iterator = resultList.keys();

                     while (iterator.hasNext()) {
                        String key = iterator.next();
                        this.addRow(dataObject, deviceId, hostName, key, resultList.get(key), null);
                     }
                  }
               }
            }

            CommonUtil.getPersistence().update(dataObject);
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception in initializing Linux Sync", (Throwable)var15);
         throwException = true;
      }

      return throwException;
   }
}
