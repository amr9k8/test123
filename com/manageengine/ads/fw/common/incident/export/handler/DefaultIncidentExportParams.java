package com.manageengine.ads.fw.common.incident.export.handler;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class DefaultIncidentExportParams {
   public static JSONObject getExportParams(String tab, JSONObject additionalParams) throws JSONException {
      JSONArray params = new JSONArray();
      JSONObject width = new JSONObject();
      JSONObject fullParams = new JSONObject();
      switch (tab) {
         case "EVIDENCE":
            params.put("FORMATTED_MESSAGE");
            params.put("INCIDENT_TIME");
            width.put("FORMATTED_MESSAGE", 70);
            break;
         case "NOTES":
            params.put("TEXT");
            params.put("INCIDENT_ADDED_BY");
            params.put("INCIDENT_TIME");
            width.put("INCIDENT_ADDED_BY", 30);
            break;
         case "ACTIVITY":
            params.put("TITLE");
            params.put("TEXT");
            params.put("INCIDENT_TIME");
            width.put("TITLE", 30);
      }

      width.put("INCIDENT_TIME", 30);
      width.put("TEXT", 40);
      fullParams.put("params", params);
      fullParams.put("width", width);
      fullParams.put("details", additionalParams);
      return fullParams;
   }
}
