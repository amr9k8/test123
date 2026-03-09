package com.manageengine.ads.fw.common.incident.adapter;

import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import org.json.JSONObject;

public interface IncidentRuleCriteriaFieldAdapter {
   void getEditRuleCriteria(Long var1, Long var2, String var3, DataObject var4, JSONObject var5) throws BaseStatusCode;

   boolean saveRuleCriteria(Long var1, Long var2, DataObject var3, JSONObject var4, int var5) throws BaseStatusCode;

   void fillFieldValueOptions(Long var1, JSONObject var2) throws BaseStatusCode;
}
