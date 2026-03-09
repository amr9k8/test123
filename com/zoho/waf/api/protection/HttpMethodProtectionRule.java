package com.zoho.waf.api.protection;

import com.google.common.base.Splitter;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.HttpMethod;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class HttpMethodProtectionRule extends HttpAPIProtectionRule {
   private static final String CUSTOM_METHODS = "CUSTOM_METHODS";
   private static final String ALLOW_TRACE = "ALLOW_TRACE";
   private static final String ALLOW_XHTTP_METHOD_OVERRIDE = "ALLOW_XHTTP_METHOD_OVERRIDE";
   private static final String HTTP_OVERRIDE_METHODS = "HTTP_OVERRIDE_METHODS";
   private static final List<String> DEFAULT_ALLOWED_METHODS = new ArrayList<>();
   private String customMethodsStr;
   private List<String> customMethods;
   private boolean allowTrace = false;
   private boolean allowHttpMethodOverride = false;
   private Set<String> httpOverrideMethods = new HashSet<>(Arrays.asList("PUT", "PATCH", "DELETE"));
   private String overrideMethods;

   public HttpMethodProtectionRule(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
      this.customMethodsStr = data.getString("CUSTOM_METHODS");
      if (this.customMethodsStr != null) {
         this.customMethods = Arrays.asList(this.customMethodsStr.split(","));
      }

      this.allowTrace = WAFCommonUtil.toBoolean(data.get("ALLOW_TRACE"));
      this.allowHttpMethodOverride = WAFCommonUtil.toBoolean(data.get("ALLOW_XHTTP_METHOD_OVERRIDE"));
      this.overrideMethods = data.getString("HTTP_OVERRIDE_METHODS");
      if (this.overrideMethods != null) {
         this.httpOverrideMethods = new HashSet<>();

         for (String method : Splitter.on(',').splitToList(this.overrideMethods)) {
            this.httpOverrideMethods.add(method);
         }
      } else {
         this.overrideMethods = "PUT,PATCH,DELETE";
      }
   }

   @Override
   public void update(DataFormat data) throws RuleException, APIException {
      super.update(data);
      this.customMethodsStr = data.getString("CUSTOM_METHODS");
      if (this.customMethodsStr != null) {
         this.customMethods = Arrays.asList(this.customMethodsStr.split(","));
      } else {
         this.customMethods = null;
      }

      this.allowTrace = WAFCommonUtil.toBoolean(data.get("ALLOW_TRACE"));
   }

   public List<String> getDefaultAllowedMethods() {
      return DEFAULT_ALLOWED_METHODS;
   }

   public List<String> getCustomMethods() {
      return this.customMethods;
   }

   public boolean isAllowTrace() {
      return this.allowTrace;
   }

   public boolean isAllowHttpMethodOverride() {
      return this.allowHttpMethodOverride;
   }

   public Set<String> getHttpOverrideMethods() {
      return this.httpOverrideMethods;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat dataFormat = super.getData(formatter);
      if (this.customMethodsStr != null) {
         dataFormat.put("CUSTOM_METHODS", this.customMethodsStr);
      }

      if (this.isAllowTrace()) {
         dataFormat.put("ALLOW_TRACE", this.isAllowTrace());
      }

      if (this.isAllowHttpMethodOverride()) {
         dataFormat.put("ALLOW_XHTTP_METHOD_OVERRIDE", this.isAllowHttpMethodOverride());
      }

      if (this.overrideMethods != null) {
         dataFormat.put("HTTP_OVERRIDE_METHODS", this.overrideMethods);
      }

      return dataFormat;
   }

   static {
      DEFAULT_ALLOWED_METHODS.add(HttpMethod.GET.name());
      DEFAULT_ALLOWED_METHODS.add(HttpMethod.POST.name());
      DEFAULT_ALLOWED_METHODS.add(HttpMethod.PUT.name());
      DEFAULT_ALLOWED_METHODS.add(HttpMethod.DELETE.name());
      DEFAULT_ALLOWED_METHODS.add(HttpMethod.HEAD.name());
      DEFAULT_ALLOWED_METHODS.add(HttpMethod.OPTIONS.name());
   }
}
