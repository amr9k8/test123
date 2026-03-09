package com.manageengine.ads.fw.common.compliance.analyzer.scheduler;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.compliance.analyzer.ComplianceGpoHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class GPOSettingsSyncScheduler extends ComplianceScheduleExecutor {
   private static final Logger LOGGER = Logger.getLogger(GPOSettingsSyncScheduler.class.getName());

   public GPOSettingsSyncScheduler(Long scheduleId) {
      super(scheduleId);
   }

   @Override
   public JSONObject execute(JSONObject scheduleData) {
      LOGGER.log(Level.INFO, "GPO Settings Sync Started .....");
      JSONArray unalteredDomainList = scheduleData.getJSONArray("SOURCE_LIST");
      JSONArray domainList = new JSONArray(unalteredDomainList.toString());
      JSONObject result = ComplianceGpoHandler.getGPOSettings(domainList, 5);
      result.put("SOURCE_LIST", domainList);
      JSONObject responseErrorCode = new JSONObject();
      boolean throwException = this.setResults(result);
      responseErrorCode.put("ERROR", throwException);
      this.setComplete(throwException ? "FAILED" : "COMPLETED");
      LOGGER.log(Level.INFO, "GPO Settings Sync Finished");
      return responseErrorCode;
   }

   @Override
   public boolean setResults(JSONObject results) {
      boolean throwException = false;
      JSONObject status = results.getJSONObject("STATUS");
      JSONArray domainList = results.getJSONArray("SOURCE_LIST");

      try {
         DataObject dataObject = CommonUtil.getPersistence().get("ADSGPOSettingDetails", (Criteria)null);

         for (int i = 0; i < domainList.length(); i++) {
            try {
               ComplianceGpoHandler.updateGPOSettings(domainList.getString(i), status, dataObject);
            } catch (Exception var8) {
               throwException = true;
               LOGGER.log(Level.SEVERE, String.format("Exception while updating the GPO settings for domain: %s", domainList.get(i)), (Throwable)var8);
            }
         }
      } catch (DataAccessException var9) {
         throwException = true;
         LOGGER.log(Level.SEVERE, "Exception while getting ADSGPOSettingsDetails Data Object ", (Throwable)var9);
      }

      return throwException;
   }
}
