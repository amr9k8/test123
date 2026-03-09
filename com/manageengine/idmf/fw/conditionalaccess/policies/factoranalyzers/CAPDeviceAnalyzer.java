package com.manageengine.idmf.fw.conditionalaccess.policies.factoranalyzers;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.conditionalaccess.policies.CAPUtil;
import com.manageengine.idmf.fw.conditionalaccess.policies.ConditionalAccessRequestWrapper;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;
import ua_parser.Client;

public class CAPDeviceAnalyzer implements CAPFactorAnalyzerInterface {
   private static Logger logger = Logger.getLogger(CAPDeviceAnalyzer.class.getName());
   private Integer factorTagId;
   private CAPDevicesAPI devicesAPI;
   private boolean isAccessRestrictionEnabled = false;

   public CAPDeviceAnalyzer(Integer factorTagId) {
      this.factorTagId = factorTagId;

      try {
         this.devicesAPI = IDMAPIFactory.getInstance().getCAPDevicesAPI();
         this.isAccessRestrictionEnabled = this.devicesAPI.isAccessRestrictionEnabled();
      } catch (Exception var3) {
         logger.log(Level.INFO, "Device Access Restriction Disabled", (Throwable)var3);
      }
   }

   @Override
   public JSONObject getConfigurationDetails() {
      JSONObject details = new JSONObject();

      try {
         details.put("IS_DEVICE_RESTRICTION_ENABLED", this.isAccessRestrictionEnabled);
         JSONArray devicePlatforms = new JSONArray();

         for (DevicePlatform platform : DevicePlatform.getDevicePlatformsForDisplay()) {
            JSONObject platformDetail = new JSONObject();
            platformDetail.put("PLATFORM_TYPE", platform.getPlatformType());
            platformDetail.put("PLATFORM_DISPLAY_NAME", platform.getPlatformDisplayName());
            devicePlatforms.put(platformDetail);
         }

         details.put("DEVICE_PLATFORMS", devicePlatforms);
      } catch (Exception var6) {
         logger.log(Level.WARNING, "Exception", (Throwable)var6);
      }

      return details;
   }

   private JSONObject getConditionDetails(boolean fetchSelectedDevices) {
      try {
         Criteria criteria = new Criteria(new Column("IDMFConditionalAccessFactorsConfiguration", "FACTOR_TAG_ID"), this.factorTagId, 0);
         DataObject dob = CommonUtil.getPersistenceLite().get("IDMFConditionalAccessFactorsConfiguration", criteria);
         Row row = dob.getFirstRow("IDMFConditionalAccessFactorsConfiguration");
         if (row != null) {
            JSONObject conditionDetails = new JSONObject();
            JSONObject factorValues = new JSONObject((String)row.get("FACTOR_VALUES"));
            if (fetchSelectedDevices && this.isAccessRestrictionEnabled) {
               factorValues.put(CAPDeviceAnalyzer.UI_CONSTANTS.SELECTED_DEVICE_GROUPS.toString(), this.devicesAPI.getSelectedDevices(this.factorTagId));
            }

            conditionDetails.put("FACTOR_VALUES", factorValues);
            return conditionDetails;
         }
      } catch (Exception var7) {
         logger.log(Level.WARNING, "Exception", (Throwable)var7);
      }

      return null;
   }

   @Override
   public JSONObject getConditionDetails() {
      return this.getConditionDetails(true);
   }

   @Override
   public Object createCondition(DataObject dataObject, JSONObject details) throws DataAccessException {
      Row row = new Row("IDMFConditionalAccessFactorsConfiguration");
      if (this.isAccessRestrictionEnabled && details.optBoolean(CAPDeviceAnalyzer.UI_CONSTANTS.DEVICE_RESTRICTION.toString())) {
         this.devicesAPI
            .storeSelectedDevices(row.get("FACTOR_TAG_ID"), dataObject, details.optJSONObject(CAPDeviceAnalyzer.UI_CONSTANTS.SELECTED_DEVICE_GROUPS.toString()));
         details.remove(CAPDeviceAnalyzer.UI_CONSTANTS.SELECTED_DEVICE_GROUPS.toString());
      }

      row.set("FACTOR_VALUES", details.toString());
      dataObject.addRow(row);
      return row.get("FACTOR_TAG_ID");
   }

   @Override
   public boolean isMatches() {
      ConditionalAccessRequestWrapper parsedRequest = CAPUtil.getParsedRequest();

      try {
         JSONObject conditionDetails = this.getConditionDetails(false);
         JSONObject ruleObj = conditionDetails.optJSONObject("FACTOR_VALUES");
         boolean isDeviceRestrictionEnabled = ruleObj.optBoolean(CAPDeviceAnalyzer.UI_CONSTANTS.DEVICE_RESTRICTION.toString());
         boolean isPlatformRestrictionEnabled = ruleObj.optBoolean(CAPDeviceAnalyzer.UI_CONSTANTS.PLATFORM_RESTRICTION.toString());
         return isPlatformRestrictionEnabled && this.isPlatformMatches(ruleObj, parsedRequest)
            || isDeviceRestrictionEnabled && this.isDeviceIdMatches(parsedRequest);
      } catch (Exception var6) {
         logger.log(Level.WARNING, "Exception", (Throwable)var6);
         return false;
      }
   }

   private boolean isPlatformMatches(JSONObject configurationDetails, ConditionalAccessRequestWrapper parsedRequest) {
      try {
         JSONArray selectedPlatforms = configurationDetails.optJSONArray(CAPDeviceAnalyzer.UI_CONSTANTS.SELECTED_DEVICE_PLATFORMS.toString());
         String deviceType = this.getDeviceType(parsedRequest);
         if (selectedPlatforms != null && deviceType != null) {
            List<String> platforms = new ArrayList<>();

            for (int i = 0; i < selectedPlatforms.length(); i++) {
               platforms.add(selectedPlatforms.getString(i));
            }

            return platforms.contains(deviceType);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var7);
      }

      return false;
   }

   private boolean isDeviceIdMatches(ConditionalAccessRequestWrapper parsedRequest) {
      try {
         return this.isAccessRestrictionEnabled
            && this.devicesAPI.isDeviceMapped(this.factorTagId, parsedRequest.getHostName(), IDMThreadLocal.getCurrentRequest());
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception", (Throwable)var3);
         return false;
      }
   }

   private String getDeviceType(ConditionalAccessRequestWrapper parsedRequest) {
      try {
         Client clientDetails = parsedRequest.getClientDetails();
         String deviceName = clientDetails.device.family.toLowerCase();
         String osFamily = clientDetails.os.family.toLowerCase();
         String userAgentString = parsedRequest.getHeader(ConditionalAccessRequestWrapper.CONTEXT_HEADERS.USER_AGENT.toString()).toLowerCase();

         for (DevicePlatform platform : DevicePlatform.getDevicePlatformsForMatching()) {
            if (platform.isPlatformMatches(deviceName, osFamily)) {
               return platform.getPlatformType();
            }
         }

         for (DevicePlatform platformx : DevicePlatform.getDevicePlatformsForMatching()) {
            if (platformx.isUserAgentMatches(userAgentString)) {
               return platformx.getPlatformType();
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "Exception", (Throwable)var8);
      }

      return null;
   }

   @Override
   public Integer getFactorTagId() {
      return this.factorTagId;
   }

   @Override
   public void setUsageStatisticsData(Properties usageProp) {
      JSONObject conditionDetails = this.getConditionDetails(false);
      if (conditionDetails != null) {
         JSONObject factorValue = conditionDetails.optJSONObject("FACTOR_VALUES");
         if (this.isAccessRestrictionEnabled && factorValue.optBoolean(CAPDeviceAnalyzer.UI_CONSTANTS.DEVICE_RESTRICTION.toString())) {
            usageProp.put("DEVICES_COUNT", this.devicesAPI.getSelectedDevicesCount(this.factorTagId));
         }

         if (factorValue.optBoolean(CAPDeviceAnalyzer.UI_CONSTANTS.PLATFORM_RESTRICTION.toString())) {
            usageProp.put("PLATFORMS", factorValue.getJSONArray(CAPDeviceAnalyzer.UI_CONSTANTS.SELECTED_DEVICE_PLATFORMS.toString()).toString());
         }
      }
   }

   private static enum UI_CONSTANTS {
      DEVICE_RESTRICTION,
      SELECTED_DEVICE_GROUPS,
      PLATFORM_RESTRICTION,
      SELECTED_DEVICE_PLATFORMS;
   }
}
