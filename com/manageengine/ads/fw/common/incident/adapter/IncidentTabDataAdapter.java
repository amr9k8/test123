package com.manageengine.ads.fw.common.incident.adapter;

import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONObject;

public interface IncidentTabDataAdapter {
   Object getData(String var1, Long var2, Long var3, Locale var4, TimeZone var5, JSONObject var6) throws BaseStatusCode;

   Object saveData(String var1, Long var2, Long var3, TimeZone var4, Locale var5, Long var6, JSONObject var7, Object var8) throws BaseStatusCode;
}
