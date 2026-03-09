package com.manageengine.ads.fw.common.incident.adapter;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;

public interface IncidentDetailsAdapter {
   boolean isNotesAvailable(JSONObject var1);

   void customizeData(JSONObject var1, Long var2, JSONObject var3, ADSResourceBundle var4, TimeZone var5);

   JSONArray getUsersList(Long var1, boolean var2) throws BaseStatusCode;

   String getUserName(Long var1) throws BaseStatusCode;

   void updateStatusAction(DataObject var1, Row var2, String var3, String var4, StringBuilder var5) throws DataAccessException;

   void customizeTableData(JSONObject var1, ADSResourceBundle var2, TimeZone var3) throws BaseStatusCode;
}
