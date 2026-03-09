package com.zoho.waf.plugin.spring;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

@Configuration
public class SpringRequestHandlerMapping {
   private RequestMappingHandlerMapping handlerMapping;

   @Autowired
   public SpringRequestHandlerMapping(RequestMappingHandlerMapping handlerMapping) {
      this.handlerMapping = handlerMapping;
   }

   public RequestMappingHandlerMapping getHandlerMethods() {
      return this.handlerMapping;
   }
}
