package com.zoho.waf.plugin.spring;

import com.zoho.waf.plugin.servlet.WAFFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;

public class SpringFilterRegistration {
   @Bean
   public FilterRegistrationBean<WAFFilter> myWAFBean() {
      FilterRegistrationBean<WAFFilter> registration = new FilterRegistrationBean();
      registration.setFilter(new WAFFilter());
      registration.addUrlPatterns(new String[]{"/*"});
      registration.setOrder(Integer.MIN_VALUE);
      return registration;
   }
}
