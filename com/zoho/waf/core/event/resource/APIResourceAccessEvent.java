package com.zoho.waf.core.event.resource;

import com.zoho.waf.agent.resource.AppResource;
import com.zoho.waf.core.attack.Attack;
import com.zoho.waf.core.event.EventConstant;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class APIResourceAccessEvent extends ResourceAccessEvent {
   private String url;

   public APIResourceAccessEvent(String name, Attack attack, HttpRequestDefinition apiResource, ResourceAccessEvent.RESOURCE_ACCESS_STATUS resourceAccessStatus) {
      super(name, attack, AppResource.RESOURCE_TYPE.API, resourceAccessStatus);
      this.url = WAFCommonUtil.getMaskedUrl(apiResource.getURL());
   }

   public APIResourceAccessEvent(String name, Attack attack, HttpRequestDefinition apiResource, String errorMessage) {
      super(name, attack, AppResource.RESOURCE_TYPE.API, errorMessage);
      this.url = WAFCommonUtil.getMaskedUrl(apiResource.getURL());
   }

   public APIResourceAccessEvent(DataFormat data) {
      super(data);
      this.url = data.getString(EventConstant.EventField.API_URL.getName());
   }

   public String getAPIResourceURL() {
      return this.url;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      data.put(EventConstant.EventField.API_URL.getName(), this.getAPIResourceURL());
      return data;
   }
}
