package com.manageengine.ads.fw.common.incident.adapter;

import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

public interface IncidentParticipantAdapter {
   Object getValuesFromDataStore(Long var1, JSONArray var2, String var3);

   Object formatParticipantData(Long var1, Locale var2, String var3, Object var4, JSONObject var5, JSONObject var6, Object var7) throws BaseStatusCode;
}
