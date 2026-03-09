package com.manageengine.ads.fw.common.incident.data.updater;

import com.manageengine.ads.fw.common.incident.adapter.IncidentAdapterFactory;
import com.manageengine.ads.fw.common.incident.adapter.IncidentTabDataAdapter;
import com.manageengine.ads.fw.common.incident.data.repository.IncidentActivityRepository;
import com.manageengine.ads.fw.common.incident.data.repository.IncidentTabDetailsRepository;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;

public class IncidentTabDataUpdater {
   public static JSONObject updateIncidentDetails(
      Long incidentId, Long userID, Long incidentCreationTime, JSONObject requestJSON, TimeZone timeZone, Locale locale
   ) throws BaseStatusCode {
      JSONObject responseJSON = new JSONObject();
      JSONArray tabNamesArray = requestJSON.optJSONArray("TAB_NAME");
      if (tabNamesArray != null && tabNamesArray.length() > 0) {
         for (int i = 0; i < tabNamesArray.length(); i++) {
            String tabName = tabNamesArray.getString(i);
            IncidentTabDataAdapter incidentTabDataAdapter = IncidentTabDetailsRepository.getInstance().getTabDataAdapter(tabName);
            if (incidentTabDataAdapter == null) {
               throw BaseStatusCode.getBaseStatusCode(7427);
            }

            JSONObject tabData = requestJSON.optJSONObject(tabName);
            responseJSON.put(tabName, incidentTabDataAdapter.saveData(tabName, incidentId, userID, timeZone, locale, incidentCreationTime, tabData, null));
            StringBuilder activityName = new StringBuilder(IncidentActivityRepository.IncidentActivities.UPDATE.name());
            activityName.append(IncidentActivityRepository.getInstance().getIncidentActivityKeySeparator());
            activityName.append(tabName);
            IncidentAdapterFactory.getIncidentTabDataAdapter().saveActivityData(incidentId, incidentCreationTime, activityName.toString(), userID, "-", "-");
         }
      }

      return responseJSON;
   }

   public static void deleteIncidents(Long[] incidentIds) throws BaseStatusCode {
      IncidentAdapterFactory.getIncidentTabDataAdapter().deleteIncidents(incidentIds);
   }

   public static <T> void createIncidentFromRule(
      Long incidentId, Long ruleCreatedByUserId, long incidentCreationTime, T objectToBeMatchedWithCriteria, Locale locale
   ) {
      IncidentAdapterFactory.getIncidentTabDataAdapter()
         .createIncidentFromRule(incidentId, ruleCreatedByUserId, incidentCreationTime, objectToBeMatchedWithCriteria, locale);
   }
}
