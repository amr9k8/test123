package com.zoho.waf.core.event.resource;

import com.zoho.waf.agent.resource.AppResource;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.protection.attack.HttpAPIAttack;
import com.zoho.waf.api.type.APIDefinition;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.event.EventConstant;
import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public abstract class ResourceAccessEvent extends WAFOrgEvent {
   private AppResource.RESOURCE_TYPE resourceType;
   private ResourceAccessEvent.RESOURCE_ACCESS_STATUS resourceAccessStatus;
   private String resourceAccessError;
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

   protected ResourceAccessEvent(String name, Attack attack, AppResource.RESOURCE_TYPE resourceType, String resourceAccessError) {
      this(name, attack, resourceType, ResourceAccessEvent.RESOURCE_ACCESS_STATUS.ERROR);
      this.resourceAccessError = resourceAccessError;
   }

   protected ResourceAccessEvent(
      String name, Attack attack, AppResource.RESOURCE_TYPE resourceType, ResourceAccessEvent.RESOURCE_ACCESS_STATUS resourceAccessStatus
   ) {
      super(WAFOrgEvent.EVENT_TYPE.API_RESOURCE_ACCESS, name);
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

      this.resourceType = resourceType;
      this.resourceAccessStatus = resourceAccessStatus;
   }

   public ResourceAccessEvent(DataFormat data) {
      super(data);
      this.resourceType = AppResource.RESOURCE_TYPE.valueOf(data.getString(EventConstant.EventField.RESOURCE_TYPE.getName()));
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
      String resourceTypeAsString = data.getString(EventConstant.EventField.RESOURCE_TYPE.getName());
      if (resourceTypeAsString != null) {
         this.resourceType = AppResource.RESOURCE_TYPE.valueOf(resourceTypeAsString);
      }

      String resourceAccessStatusAsString = data.getString(EventConstant.EventField.RESOURCE_ACCESS_STATUS.getName());
      if (resourceAccessStatusAsString != null) {
         this.resourceAccessStatus = ResourceAccessEvent.RESOURCE_ACCESS_STATUS.valueOf(resourceAccessStatusAsString);
      }

      this.resourceAccessError = data.getString(EventConstant.EventField.RESOURCE_ACCESS_ERROR.getName());
   }

   public AppResource.RESOURCE_TYPE getResourceType() {
      return this.resourceType;
   }

   public ResourceAccessEvent.RESOURCE_ACCESS_STATUS getResourceAccessStatus() {
      return this.resourceAccessStatus;
   }

   public String getResourceAccessError() {
      return this.resourceAccessError;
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

      if (this.getResourceType() != null) {
         data.put(EventConstant.EventField.RESOURCE_TYPE.getName(), this.getResourceType().name());
      }

      if (this.getResourceAccessStatus() != null) {
         data.put(EventConstant.EventField.RESOURCE_ACCESS_STATUS.getName(), this.getResourceAccessStatus().name());
      }

      if (this.getResourceAccessError() != null) {
         data.put(EventConstant.EventField.RESOURCE_ACCESS_ERROR.getName(), this.getResourceAccessError());
      }

      return data;
   }

   public static enum RESOURCE_ACCESS_STATUS {
      SUCCESS,
      ERROR;

      // $VF: synthetic method
      private static ResourceAccessEvent.RESOURCE_ACCESS_STATUS[] $values() {
         return new ResourceAccessEvent.RESOURCE_ACCESS_STATUS[]{SUCCESS, ERROR};
      }
   }
}
