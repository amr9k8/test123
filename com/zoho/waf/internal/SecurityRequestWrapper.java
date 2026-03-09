package com.zoho.waf.internal;

import com.zoho.waf.core.type.Useragent;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.validator.ParsedObject;
import com.zoho.waf.plugin.servlet.WAFRequestWrapper;
import java.util.Collections;
import java.util.Map;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class SecurityRequestWrapper extends WAFRequestWrapper {
   private WAFAgentV0 wafAgentV0;
   private Useragent userAgent = null;

   public SecurityRequestWrapper(HttpServletRequest request) {
      super(request);
   }

   public SecurityRequestWrapper(HttpServletRequest request, HttpServletResponse response) {
      super(request, response);
   }

   void setWafAgentV0(WAFAgentV0 wafAgentV0) {
      this.wafAgentV0 = wafAgentV0;
   }

   public WAFAgentV0 getWafAgentV0() {
      return this.wafAgentV0;
   }

   @Override
   protected ParsedObject getParsedComponentValue(HttpRequestDefinition.HTTP_REQUEST_COMPONENT httpComponent) {
      return httpComponent == HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY_PARAM
         ? new ParsedObject(super.getParsedBodyParameterMap())
         : super.getParsedComponentValue(httpComponent);
   }

   @Override
   public void setValidatedBodyParameters(Object value) {
   }

   @Override
   public Map<String, String[]> getParameterMap() {
      this.initValidatedBodyParameters();
      return super.getParameterMap();
   }

   @Override
   public String[] getParameterValues(String paramName) {
      this.initValidatedBodyParameters();
      return super.getParameterValues(paramName);
   }

   @Override
   public Map<String, String[]> getBodyParameterMap() {
      this.initValidatedBodyParameters();
      return super.getBodyParameterMap();
   }

   @Override
   public Map<String, String[]> getParsedBodyParameterMap() {
      return Collections.emptyMap();
   }

   private void initValidatedBodyParameters() {
      if (this.validatedBodyParameterMap == null) {
         super.setValidatedBodyParameters(super.getParsedBodyParameterMap());
      }
   }

   public void setUserAgent(Useragent userAgent) {
      this.userAgent = userAgent;
   }

   @Override
   public Useragent getUserAgent() {
      return this.userAgent;
   }
}
