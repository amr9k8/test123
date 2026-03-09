package com.manageengine.ads.fw.common.incident.data.provider;

import com.adventnet.persistence.DataAccessException;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.incident.adapter.IncidentAdapterFactory;
import com.manageengine.ads.fw.common.incident.adapter.IncidentTabDataAdapter;
import com.manageengine.ads.fw.common.incident.data.formatter.IncidentTabParticipantDataFormatter;
import com.manageengine.ads.fw.common.incident.data.repository.IncidentTabDetailsRepository;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.util.Locale;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IncidentTabDataProvider {
   private static final Logger LOGGER = Logger.getLogger(IncidentTabDataProvider.class.getName());

   public static JSONObject getIncidentTabUIDetails(Locale locale) throws BaseStatusCode, DataAccessException {
      ADSResourceBundle resourceBundle = null;

      try {
         resourceBundle = I18N.getInstance().getBundle(locale);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting resource bundle for incident tab details ", (Throwable)var6);
         throw BaseStatusCode.getBaseStatusCode(1003);
      }

      JSONObject incidentTabData = new JSONObject();
      JSONArray tabDetailsArray = IncidentTabDetailsRepository.getInstance().getTabDetailsJsonArray();
      if (tabDetailsArray.length() == 0) {
         throw BaseStatusCode.getBaseStatusCode(7430);
      } else {
         for (int i = 0; i < tabDetailsArray.length(); i++) {
            JSONObject tabObject = tabDetailsArray.getJSONObject(i);
            tabObject.put("title", resourceBundle.getString((String)tabObject.get("title")));
         }

         JSONObject tabComponents = IncidentTabDetailsRepository.getInstance().getTabVsUIComponentObject();
         incidentTabData.put("TABS", tabDetailsArray);
         incidentTabData.put("TAB_COMPONENTS", tabComponents);
         return incidentTabData;
      }
   }

   public static JSONObject getIncidentTabDetails(Long incidentId, Long userId, JSONObject requestJSON, Locale locale, TimeZone timeZone) throws DataAccessException, BaseStatusCode {
      JSONObject incidentTabData = new JSONObject();
      JSONArray tabNamesArray = requestJSON.optJSONArray("TAB_NAME");
      if (tabNamesArray != null && tabNamesArray.length() > 0) {
         for (int i = 0; i < tabNamesArray.length(); i++) {
            String tabName = tabNamesArray.getString(i);
            IncidentTabDataAdapter incidentTabDataAdapter = IncidentTabDetailsRepository.getInstance().getTabDataAdapter(tabName);
            incidentTabData.put(tabName, incidentTabDataAdapter.getData(tabName, incidentId, userId, locale, timeZone, requestJSON));
            IncidentTabParticipantDataFormatter.getInstance().formatParticipantData(userId, locale, tabName, incidentTabData);
            if (requestJSON.optBoolean("GET_REMEDIATION_DATA")) {
               incidentTabData = IncidentAdapterFactory.getIncidentTabDataAdapter().getRemediationData(incidentTabData, locale);
            }
         }

         return incidentTabData;
      } else {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public static JSONObject getUnsavedIncidentTabDetails(Long userId, JSONObject requestJSON, TimeZone timeZone, Locale locale) throws DataAccessException, BaseStatusCode {
      return IncidentAdapterFactory.getIncidentTabDataAdapter().getUnsavedIncidentTabData(userId, requestJSON, timeZone, locale);
   }
}
