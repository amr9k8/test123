package com.manageengine.ads.fw.common.incident.adapter;

import com.adventnet.persistence.DataAccessException;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONObject;

public interface IncidentTabAdapter {
   JSONObject saveActivityData(Long var1, Long var2, String var3, Long var4, String var5, String var6) throws BaseStatusCode;

   void deleteIncidents(Long[] var1) throws BaseStatusCode;

   <T> void createIncidentFromRule(Long var1, Long var2, long var3, T var5, Locale var6);

   JSONObject getUnsavedIncidentTabData(Long var1, JSONObject var2, TimeZone var3, Locale var4) throws DataAccessException, BaseStatusCode;

   JSONObject getRemediationData(JSONObject var1, Locale var2) throws BaseStatusCode;
}
