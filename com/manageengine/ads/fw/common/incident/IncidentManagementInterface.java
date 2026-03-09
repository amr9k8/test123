package com.manageengine.ads.fw.common.incident;

import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import org.apache.http.Header;
import org.json.JSONObject;

public interface IncidentManagementInterface {
   JSONObject getConfigDetails() throws Exception;

   void setConfigDetails(DataObject var1);

   JSONObject saveConfiguration(JSONObject var1, ADSResourceBundle var2) throws Exception;

   boolean testConnection(ADSResourceBundle var1) throws Exception;

   IncidentTicketResponse createTicket(DataObject var1, JSONObject var2, int var3, Boolean var4, IncidentManagementTicketDetailsAdapter var5) throws Exception;

   IncidentTicketResponse createTicket(JSONObject var1, int var2, Boolean var3, IncidentManagementTicketDetailsAdapter var4) throws Exception;

   JSONObject getTicket(JSONObject var1, DataObject var2);

   JSONObject getTicket(String var1);

   JSONObject updateTicket(String var1, JSONObject var2, Boolean var3);

   boolean deleteTicket(String var1);

   JSONObject processResponse(String var1, Boolean var2) throws Exception;

   JSONObject processErrorResponse(String var1, int var2, String var3) throws Exception;

   JSONObject processErrorResponse(String var1, int var2, String var3, Header[] var4) throws Exception;
}
