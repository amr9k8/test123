package com.manageengine.adssp.server.workflow.interfaces;

import org.json.JSONArray;
import org.json.JSONObject;

public interface WFProviderInterface {
   JSONObject getAllRequests(JSONObject var1) throws Exception;

   JSONObject getRequestDetails(JSONObject var1) throws Exception;

   JSONArray getConfiguredDomains() throws Exception;
}
