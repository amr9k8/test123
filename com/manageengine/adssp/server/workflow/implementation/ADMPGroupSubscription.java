package com.manageengine.adssp.server.workflow.implementation;

import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.workflow.interfaces.WFProviderActionInterface;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADMPGroupSubscription implements WFProviderActionInterface {
   @Override
   public JSONObject createRequest(JSONObject wfRequest) throws Exception {
      new JSONObject();
      JSONObject requestDetails = wfRequest.getJSONObject("REQUEST_DETAILS");
      JSONObject inputDetails = wfRequest.getJSONObject("INPUT_DETAILS");
      JSONArray inputNames = inputDetails.names();
      Properties params = new Properties();
      if ((!inputDetails.has("operation") || !inputDetails.optString("operation", null).equalsIgnoreCase("unsubscribe"))
         && !inputDetails.has("isRemoveAllGroup")) {
         params.put("REQUEST_ACTION", "ADD_GROUP");
      } else {
         params.put("REQUEST_ACTION", "REMOVE_GROUP");
      }

      params.put("IS_MULTI_VALUED", "true");
      JSONArray requestParams = new JSONArray();

      for (int i = 0; i < inputNames.length(); i++) {
         if (!inputNames.get(i).equals("operation")) {
            JSONObject groupParam = new JSONObject();
            groupParam.put("GROUP_NAME", inputNames.getString(i));
            groupParam.put("GROUP_SID", inputDetails.optString(inputNames.getString(i), null));
            requestParams.put(groupParam);
         }
      }

      params.put("PARAMS", URLEncoder.encode(requestParams.toString(), StandardCharsets.UTF_8.name()));
      params.put("userName", requestDetails.optString("userName", null));
      params.put("domainName", requestDetails.optString("domainName", null));
      if (requestDetails.has("locale")) {
         params.put("locale", requestDetails.optString("locale", null));
      }

      params.put("subject", URLEncoder.encode(requestDetails.optString("SUBJECT", null), StandardCharsets.UTF_8.name()));
      params.put("description", URLEncoder.encode(requestDetails.optString("DESCRIPTION", null), StandardCharsets.UTF_8.name()));
      params.put("priority", requestDetails.optString("PRIORITY", null));
      params.put("mode", ADMPProvider.REQUEST_MODE);
      Long productId = CommonUtil.getProductId("ManageEngine ADManager Plus");
      RestAPI api = new RestAPI();
      api.execute(productId, "CREATE_WF_REQUEST", params);
      return api.getResponseJSON();
   }
}
