package com.manageengine.ads.fw.common.credentials.types;

import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import org.json.JSONException;
import org.json.JSONObject;

public class IMWorkflowRESTTokenCredentials extends BaseCredential {
   private static final String DEFAULT_TYPE = "IM_WORKFLOW_REST_TOKEN";
   private String host = null;
   private String protocol = null;
   private Integer port = null;
   private String authToken = null;
   private JSONObject help = null;
   private String deviceType = null;

   public String getHost() {
      return this.host;
   }

   public void setHost(String host) {
      this.host = host;
   }

   public String getProtocol() {
      return this.protocol;
   }

   public void setProtocol(String protocol) {
      this.protocol = protocol;
   }

   public Integer getPort() {
      return this.port;
   }

   public void setPort(Integer port) {
      this.port = port;
   }

   public String getAuthToken() {
      return this.authToken;
   }

   public void setAuthToken(String authToken) {
      this.authToken = authToken;
   }

   public JSONObject getHelp() {
      return this.help;
   }

   public void setHelp(JSONObject help) {
      this.help = help;
   }

   public String getDeviceType() {
      return this.deviceType;
   }

   public void setDeviceType(String deviceType) {
      this.deviceType = deviceType;
   }

   @Override
   public JSONObject credentialJson(boolean hidePassword) throws JSONException {
      JSONObject credentialJson = new JSONObject();
      credentialJson.put("TYPE", "IM_WORKFLOW_REST_TOKEN");
      credentialJson.put("DEVICETYPE", JSONUtil.checkAndGetJSONNull(this.deviceType));
      credentialJson.put("PRODUCT_ID", CommonUtil.getProductId(this.deviceType));
      credentialJson.put("HOST", JSONUtil.checkAndGetJSONNull(this.host));
      credentialJson.put("PORT", JSONUtil.checkAndGetJSONNull(this.port));
      if (this.protocol == null) {
         credentialJson.put("PROTOCOL", "http");
      } else {
         credentialJson.put("PROTOCOL", JSONUtil.checkAndGetJSONNull(this.protocol));
      }

      credentialJson.put("HELP", JSONUtil.checkAndGetJSONNull(this.help));
      if (!hidePassword) {
         credentialJson.put("AUTH_TOKEN", JSONUtil.checkAndGetJSONNull(this.authToken));
      } else {
         credentialJson.put("AUTH_TOKEN", JSONObject.NULL);
      }

      if (this.host == null) {
         credentialJson.put("isEditCred", false);
      }

      return credentialJson;
   }
}
