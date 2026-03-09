package com.manageengine.ads.fw.common.incident;

import com.adventnet.persistence.DataObject;
import org.json.JSONObject;

public interface IncidentManagementTicketDetailsAdapter {
   boolean addTicketDetails(JSONObject var1, JSONObject var2);

   boolean updateTicketDetails(JSONObject var1, JSONObject var2);

   JSONObject getTicketDetails(String var1);

   DataObject getUserTicketConfigData(Long var1) throws Exception;

   String getAuthentication();

   void setAuthentication(String var1);

   boolean getIsAccessTokenNeededToBeInCache();

   boolean hasAccessforDefaultAction(Long var1);

   boolean hasAccess(Long var1, String var2);

   boolean hasAccess(Long var1, String var2, JSONObject var3);
}
