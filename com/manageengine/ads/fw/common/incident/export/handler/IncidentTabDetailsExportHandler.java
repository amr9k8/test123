package com.manageengine.ads.fw.common.incident.export.handler;

import com.manageengine.ads.fw.common.export.itext.DefaultExportDataList;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public class IncidentTabDetailsExportHandler extends DefaultExportDataList {
   JSONObject profileDetails;
   String type;
   Locale locale;

   public IncidentTabDetailsExportHandler(JSONObject profileDetails, String type, Locale locale) {
      this.profileDetails = profileDetails;
      this.type = type;
      this.locale = locale;
   }

   @Override
   public JSONArray getNextList() throws Exception {
      JSONArray result = new JSONArray();
      if (this.type.equals("pdf")) {
         result.put(this.getIncidentDetailsForExport());
      } else {
         result.put(this.getIncidentDetailsForExportCSV());
      }

      return result;
   }

   public JSONObject getIncidentDetailsForExportCSV() throws Exception {
      ADSResourceBundle resourceBundle = null;

      try {
         resourceBundle = I18N.getInstance().getBundle(this.locale);
      } catch (Exception var7) {
         throw BaseStatusCode.getBaseStatusCode(1003);
      }

      StringBuilder data = new StringBuilder();
      JSONObject detailsObj = this.getIncidentDetailsForExport();
      JSONArray keyList = detailsObj.optJSONArray("INCIDENT_KEY_LIST");

      for (int i = 0; i < keyList.length(); i++) {
         String key = keyList.optString(i);
         if (detailsObj.has(key)) {
            data.append("\"");
            data.append(resourceBundle.getString(key));
            data.append("\", \"");
            data.append(detailsObj.optString(key));
            data.append("\"\n");
         }
      }

      JSONObject result = new JSONObject();
      result.put("data", data);
      return result;
   }

   public JSONObject getIncidentDetailsForExport() throws Exception {
      JSONObject details = this.profileDetails;
      JSONArray keyList = new JSONArray();
      keyList.put("ads.incident.name");
      keyList.put("ads.incident.created_by");
      keyList.put("ads.incident.created_time");
      keyList.put("ads.incident.incident_assignee");
      keyList.put("ads.incident.incident_status");
      keyList.put("ads.incident.severity");
      keyList.put("ads.incident.age");
      keyList.put("ads.incident.closed_time");
      keyList.put("ads.incident.due_date");
      keyList.put("ads.incident.remediation_taken");
      keyList.put("ads.incident.description");
      details.put("INCIDENT_KEY_LIST", keyList);
      return details;
   }

   @Override
   public boolean isDataFillCompleted() {
      return true;
   }

   @Override
   public long getTotalCount() {
      return 1L;
   }
}
