package com.zoho.waf.core.event;

import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.protection.attack.HttpAPIAttack;
import com.zoho.waf.api.type.APIDefinition;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public abstract class CallEvent extends WAFOrgEvent {
   private CallEvent.CALL_STATUS callStatus;
   private String callError;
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

   public CallEvent(WAFOrgEvent.EVENT_TYPE eventType, String name, Attack attack, String callError) {
      this(eventType, name, attack, CallEvent.CALL_STATUS.ERROR);
      this.callError = callError;
   }

   public CallEvent(WAFOrgEvent.EVENT_TYPE eventType, String name, Attack attack, CallEvent.CALL_STATUS commandExecutionStatus) {
      super(eventType, name);
      if (attack instanceof HttpAPIAttack) {
         HttpAPIAttack httpAPIAttack = (HttpAPIAttack)attack;
         this.protocol = httpAPIAttack.getAPIProtocol();
         this.path = httpAPIAttack.getPath();
         this.method = httpAPIAttack.getMethod();
         this.uri = httpAPIAttack.getURI();
         this.remoteIP = httpAPIAttack.getRemoteIP();
         this.referrer = httpAPIAttack.getReferrer();
         this.userAgent = httpAPIAttack.getUserAgent();
      }

      this.callStatus = commandExecutionStatus;
   }

   public CallEvent(DataFormat data) {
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
      String commandExecutionStatusAsString = data.getString(EventConstant.EventField.CALL_STATUS.getName());
      if (commandExecutionStatusAsString != null) {
         this.callStatus = CallEvent.CALL_STATUS.valueOf(commandExecutionStatusAsString);
      }

      this.callError = data.getString(EventConstant.EventField.CALL_ERROR.getName());
   }

   public CallEvent.CALL_STATUS getCallStatus() {
      return this.callStatus;
   }

   public String getCallError() {
      return this.callError;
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
      if (this.getProtocol() != null) {
         data.put(EventConstant.EventField.PROTOCOL.getName(), this.getProtocol().name());
      }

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

      if (this.getCallStatus() != null) {
         data.put(EventConstant.EventField.CALL_STATUS.getName(), this.getCallStatus().name());
      }

      if (this.getCallError() != null) {
         data.put(EventConstant.EventField.CALL_ERROR.getName(), this.getCallError());
      }

      return data;
   }

   public static enum CALL_STATUS {
      SUCCESS,
      ERROR;

      // $VF: synthetic method
      private static CallEvent.CALL_STATUS[] $values() {
         return new CallEvent.CALL_STATUS[]{SUCCESS, ERROR};
      }
   }
}
