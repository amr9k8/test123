package com.zoho.waf.core.event;

import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.type.APIDefinition;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.io.IOException;
import java.util.Map;

public class AppAPIAccessEvent extends WAFOrgEvent {
   private APIDefinition.PROTOCOL protocol;
   private long appApiId = -1L;
   private String path;
   private String actionParamName;
   private String actionParamValue;
   private String uri;
   private String method;
   private String remoteIP;
   private int status = -1;
   private String referrer;
   private String userAgent;
   private long ruleAutoId = -1L;
   private long policyAutoId = -1L;

   public AppAPIAccessEvent(String name, HttpAPIDefinition inputhttpAPI) {
      this(name, inputhttpAPI, null);
   }

   public AppAPIAccessEvent(String name, HttpAPIDefinition inputhttpAPI, long ruleAutoId, long policyAutoId) {
      this(name, inputhttpAPI);
      this.ruleAutoId = ruleAutoId;
      this.policyAutoId = policyAutoId;
   }

   public AppAPIAccessEvent(String name, HttpAPIDefinition inputhttpAPI, Attack attack) {
      super(WAFOrgEvent.EVENT_TYPE.API_ACCESS, name);
      this.protocol = inputhttpAPI.getAPIProtocol();
      this.path = inputhttpAPI.getPath();
      this.method = inputhttpAPI.getMethod();
      this.uri = inputhttpAPI.getURI();
      this.remoteIP = inputhttpAPI.getRemoteAddr();
      Map<String, String[]> headerMap = inputhttpAPI.getParsedHeaderMap();
      if (headerMap != null) {
         String[] refererHeaderValues = headerMap.get("referer");
         if (refererHeaderValues != null && refererHeaderValues.length > 0) {
            this.referrer = refererHeaderValues[0];
         }

         String[] userAgentHeaderValues = headerMap.get("user-agent");
         if (userAgentHeaderValues != null && userAgentHeaderValues.length > 0) {
            this.userAgent = userAgentHeaderValues[0];
         }
      }
   }

   public AppAPIAccessEvent(DataFormat data) throws IOException {
      super(data);
      this.protocol = APIDefinition.PROTOCOL.valueOf(data.getString(EventConstant.EventField.PROTOCOL.getName()));
      this.appApiId = WAFCommonUtil.toLong(data.get(EventConstant.EventField.APP_API_ID.getName()));
      this.path = data.getString(EventConstant.EventField.PATH.getName());
      this.uri = data.getString(EventConstant.EventField.REQUEST_URI.getName());
      this.method = data.getString(EventConstant.EventField.METHOD.getName());
      this.remoteIP = data.getString(EventConstant.EventField.REMOTE_IP.getName());
      this.actionParamName = data.getString(EventConstant.EventField.ACTION_PARAM_NAME.getName());
      this.actionParamValue = data.getString(EventConstant.EventField.ACTION_PARAM_VALUE.getName());
      this.status = (Integer)data.get(EventConstant.EventField.STATUS.getName());
      this.referrer = data.getString(EventConstant.EventField.REFERER.getName());
      this.userAgent = data.getString(EventConstant.EventField.USER_AGENT.getName());
      this.ruleAutoId = WAFCommonUtil.toLong(data.get(EventConstant.EventField.RULE_ID.getName()));
      this.policyAutoId = WAFCommonUtil.toLong(data.get(EventConstant.EventField.POLICY_ID.getName()));
   }

   public APIDefinition.PROTOCOL getProtocol() {
      return this.protocol;
   }

   public long getAppApiId() {
      return this.appApiId;
   }

   public String getPath() {
      return this.path;
   }

   public String getActionParamName() {
      return this.actionParamName;
   }

   public String getActionParamValue() {
      return this.actionParamValue;
   }

   public String getURI() {
      return this.uri;
   }

   public String getMethod() {
      return this.method;
   }

   public String getRemoteIP() {
      return this.remoteIP;
   }

   public String getReferrer() {
      return this.referrer;
   }

   public String getUserAgent() {
      return this.userAgent;
   }

   public int getStatus() {
      return this.status;
   }

   public long getRuleAutoId() {
      return this.ruleAutoId;
   }

   private long getPolicyAutoId() {
      return this.policyAutoId;
   }

   public void setHttpAPI(WAFAppHttpAPI httpAPI) {
      if (httpAPI != null) {
         this.appApiId = httpAPI.getAPIId();
         this.actionParamName = httpAPI.getActionParamName();
         this.actionParamValue = httpAPI.getActionParamValue();
      }
   }

   public void setHttpResponse(HttpResponseDefinition response) {
      this.status = response.getStatus();
   }

   @Override
   public void resolveAttackType() {
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      data.put(EventConstant.EventField.PROTOCOL.getName(), this.getProtocol().name());
      if (this.getAppApiId() != -1L) {
         data.put(EventConstant.EventField.APP_API_ID.getName(), this.getAppApiId());
      }

      if (this.getPath() != null) {
         data.put(EventConstant.EventField.PATH.getName(), this.getPath());
      }

      if (this.getActionParamName() != null) {
         data.put(EventConstant.EventField.ACTION_PARAM_NAME.getName(), this.getActionParamName());
      }

      if (this.getActionParamValue() != null) {
         data.put(EventConstant.EventField.ACTION_PARAM_VALUE.getName(), this.getActionParamValue());
      }

      if (this.getURI() != null) {
         data.put(EventConstant.EventField.REQUEST_URI.getName(), this.getURI());
      }

      if (this.getMethod() != null) {
         data.put(EventConstant.EventField.METHOD.getName(), this.getMethod());
      }

      if (this.getRemoteIP() != null) {
         data.put(EventConstant.EventField.REMOTE_IP.getName(), this.getRemoteIP());
      }

      if (this.getReferrer() != null) {
         data.put(EventConstant.EventField.REFERER.getName(), this.getReferrer());
      }

      if (this.getUserAgent() != null) {
         data.put(EventConstant.EventField.USER_AGENT.getName(), this.getUserAgent());
      }

      if (this.getStatus() != -1) {
         data.put(EventConstant.EventField.STATUS.getName(), this.getStatus());
      }

      if (this.getRuleAutoId() != -1L) {
         data.put(EventConstant.EventField.RULE_ID.getName(), this.getRuleAutoId());
      }

      if (this.getPolicyAutoId() != -1L) {
         data.put(EventConstant.EventField.POLICY_ID.getName(), this.getPolicyAutoId());
      }

      return data;
   }
}
