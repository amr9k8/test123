package com.manageengine.adssp.server.workflow.implementation;

import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.workflow.interfaces.WFProviderActionInterface;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADMPPasswordReset implements WFProviderActionInterface {
   @Override
   public JSONObject createRequest(JSONObject wfrequest) throws Exception {
      new JSONObject();
      JSONObject requestDetails = wfrequest.getJSONObject("REQUEST_DETAILS");
      JSONObject inputDetails = wfrequest.getJSONObject("INPUT_DETAILS");
      JSONObject requestParams = new JSONObject();
      JSONArray keys = inputDetails.names();

      for (int i = 0; i < keys.length(); i++) {
         String key = keys.getString(i);
         requestParams.put(key, inputDetails.optString(key, null));
      }

      Properties params = new Properties();
      params.put("REQUEST_ACTION", requestDetails.optString("WF_ACTION", null));
      params.put("IS_MULTI_VALUED", "false");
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
