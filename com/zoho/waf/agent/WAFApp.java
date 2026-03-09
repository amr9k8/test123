package com.zoho.waf.agent;

import com.zoho.waf.agent.instrumentation.WAFJavaInstrumentation;
import com.zoho.waf.agent.protection.policy.WAFProtectionPolicyStore;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.api.WAFAppAPIConfiguration;
import com.zoho.waf.api.auth.WAFRoleFeatureOperation;
import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.http.WAFAppHttpAPIConfiguration;
import com.zoho.waf.api.http.WAFAppHttpAPICookie;
import com.zoho.waf.api.http.WAFAppHttpAPIParam;
import com.zoho.waf.api.http.WAFAppHttpAPIRequestHeader;
import com.zoho.waf.api.protection.HttpAPIProtectionRule;
import com.zoho.waf.api.type.APIDefinition;
import com.zoho.waf.core.rule.WAFProtectionPolicy;
import com.zoho.waf.core.template.Template;
import com.zoho.waf.util.StringOrPatternKeyMap;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public class WAFApp {
   private static final Logger LOGGER = Logger.getLogger(WAFApp.class.getName());
   private static final String APP_AUTO_ID = "APP_AUTO_ID";
   private static final String NAME = "NAME";
   public static final String CONFIGURATION = "CONFIGURATION";
   public static final String APP_PROTECTION = "APP_PROTECTION";
   public static final String REGEX = "REGEX";
   public static final String DEFAULT_REQ_HEADER = "DEFAULT_REQ_HEADER";
   public static final String DEFAULT_PARAM = "DEFAULT_PARAM";
   public static final String DEFAULT_COOKIE = "DEFAULT_COOKIE";
   public static final String API_PROTECTION = "API_PROTECTION";
   public static final String DEFAULT_PROTECTION = "DEFAULT_PROTECTION";
   public static final String ROLE = "ROLE";
   public static final String API = "APP_HTTP_API";
   public static final String POLICY = "POLICY";
   public static final String JAVA_INSTRUMENATION_CONFIG = "JAVA_INSTRUMENATION_CONFIG";
   public static final String TEMPLATE = "TEMPLATE";
   public static final String APP_IP_THREAT_ACTOR = "APP_IP_THREAT_ACTOR";
   public static final String APP_USER_THREAT_ACTOR = "APP_USER_THREAT_ACTOR";
   public static final String APP_WHITELIST_IP = "APP_WHITELIST_IP";
   public static final String APP_IP_GROUP = "APP_IP_GROUP";
   public static final String APP_PROTECTION_POLICY = "APP_PROTECTION_POLICY";
   public static final String API_PROTECTION_POLICY = "API_PROTECTION_POLICY";
   private final long appAutoId;
   private final String name;
   private Collection<WAFProtectionPolicy> policies;
   private Collection<WAFProtectionPolicy> ingressPolicies;
   private Collection<WAFProtectionPolicy> egressPolicies;
   private Map<String, HttpAPIProtectionRule> defaultAPIProtectionRules;
   private Map<String, HttpAPIProtectionRule> apiProtectionRules;
   private WAFAppAPIConfiguration appAPIConfiguration;
   private WAFAppHttpAPIRequestHeader defaultContentLengthHeader;
   private Map<String, WAFConfiguration> appConfiguration;
   private Collection<WAFJavaInstrumentation> javaInstrumentationConfigs;
   private Map<String, WAFRegex> appRegex;
   private StringOrPatternKeyMap<String, WAFAppHttpAPIParam> defaultParams;
   private StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> defaultReqHeaders;
   private StringOrPatternKeyMap<String, WAFAppHttpAPICookie> defaultCookies;
   private Map<String, WAFRoleFeatureOperation> roleFeatureOperations;
   private Map<String, Template> templates;
   private AppProtection appProtection;
   private WAFProtectionPolicy defaultProtectionPolicy;
   private WAFPortal portal;
   private WAFUserThreatActorMap userThreatActorMap;
   private WAFProtectionPolicyStore appProtectionPolicies;
   private WAFProtectionPolicyStore apiProtectionPolicies;

   public WAFApp(DataFormat data) {
      this(WAFCommonUtil.toLong(data.get("APP_AUTO_ID")), data.getString("NAME"));
   }

   WAFApp(long appAutoId, String name) {
      this.appAutoId = appAutoId;
      this.name = name;
   }

   WAFApp(String name) {
      this(-1L, name);
   }

   void setDefaultProtectionPolicy(WAFProtectionPolicy defaultProtectionPolicy) {
      this.defaultProtectionPolicy = defaultProtectionPolicy;
      this.addPolicy(defaultProtectionPolicy);
   }

   void setAppProtectionPolicy(WAFProtectionPolicyStore protectionPolicies) {
      this.appProtectionPolicies = protectionPolicies;
   }

   void setAPIProtectionPolicy(WAFProtectionPolicyStore protectionPolicies) {
      this.apiProtectionPolicies = protectionPolicies;
   }

   synchronized void setPolicies(Collection<WAFProtectionPolicy> policies) {
      this.policies = policies;
      this.ingressPolicies = null;
      this.egressPolicies = null;

      for (WAFProtectionPolicy wafPolicy : policies) {
         if (wafPolicy.isEnabled()) {
            this.addPolicy(wafPolicy);
         }
      }
   }

   private void addPolicy(WAFProtectionPolicy wafPolicy) {
      if (wafPolicy.getTrafficType() == WAFProtectionPolicy.TRAFFIC.INGRESS) {
         if (this.ingressPolicies == null) {
            this.ingressPolicies = new ArrayList<>();
         }

         this.ingressPolicies.add(wafPolicy);
      } else if (wafPolicy.getTrafficType() == WAFProtectionPolicy.TRAFFIC.EGRESS) {
         if (this.egressPolicies == null) {
            this.egressPolicies = new ArrayList<>();
         }

         this.egressPolicies.add(wafPolicy);
      }
   }

   public long getAppAutoId() {
      return this.appAutoId;
   }

   public String getName() {
      return this.name;
   }

   public boolean isStandalone() {
      return "WAF".equals(this.getName());
   }

   public Collection<WAFProtectionPolicy> getIngressPolicies() {
      return this.ingressPolicies;
   }

   public Collection<WAFProtectionPolicy> getEgressPolicies() {
      return this.egressPolicies;
   }

   WAFProtectionPolicy getDefaultProtectionPolicy() {
      return this.defaultProtectionPolicy;
   }

   Collection<WAFProtectionPolicy> getPolicies() {
      return this.policies;
   }

   public WAFConfiguration getConfiguration(String configName) {
      return this.appConfiguration != null ? this.appConfiguration.get(configName) : null;
   }

   void setConfiguration(Map<String, WAFConfiguration> configurations) {
      this.appConfiguration = configurations;
   }

   Map<String, WAFConfiguration> getConfiguration() {
      return this.appConfiguration;
   }

   public WAFAppAPIConfiguration getAppAPIConfiguration() {
      return this.appAPIConfiguration;
   }

   synchronized void setAppAPIConfiguration(WAFAppAPIConfiguration appAPIConfiguration) {
      if (this.getAppAPIConfiguration() != null) {
         WAFAppAPIConfiguration oldApiConfiguration = this.getAppAPIConfiguration();

         for (Entry<String, WAFAppAPIConfiguration> oldConfigEntry : oldApiConfiguration.getProtocolConfiguration().entrySet()) {
            APIDefinition.PROTOCOL protocol = APIDefinition.PROTOCOL.valueOf(oldConfigEntry.getKey());
            if (protocol == APIDefinition.PROTOCOL.HTTP) {
               WAFAppAPIConfiguration oldConfig = oldConfigEntry.getValue();
               WAFAppHttpAPIConfiguration httpConfig = (WAFAppHttpAPIConfiguration)appAPIConfiguration.getProtocolConfiguration(protocol);
               if (httpConfig != null) {
                  for (WAFAppAPI oldAppAPI : oldConfig.getConfigurations()) {
                     WAFAppAPI appAPI = httpConfig.getAPI((WAFAppHttpAPI)oldAppAPI);
                     if (appAPI != null) {
                        appAPI.setDBResourceAccesses(oldAppAPI.getDBResourceAccesses());
                        appAPI.setDiskFileResourceAccesses(oldAppAPI.getDiskFileResourceAccesses());
                        appAPI.setAppAPIResourceAccesses(oldAppAPI.getAppAPIResourceAccesses());
                     }
                  }
               }
            }
         }
      }

      this.appAPIConfiguration = appAPIConfiguration;
   }

   synchronized void setInstrumentationConfig(Collection<WAFJavaInstrumentation> javaInstrumentations) {
      this.javaInstrumentationConfigs = javaInstrumentations;
   }

   public Collection<WAFJavaInstrumentation> getJavaInstrumentationConfigs() {
      return this.javaInstrumentationConfigs;
   }

   Map<String, WAFRegex> getAppRegex() {
      return this.appRegex;
   }

   Pattern getAppRegex(String regexName) {
      return this.appRegex != null && this.appRegex.get(regexName) != null ? this.appRegex.get(regexName).getCompiledPattern() : null;
   }

   void setAppRegex(Map<String, WAFRegex> regexes) {
      this.appRegex = regexes;
   }

   public WAFAppHttpAPIParam getDefaultParameter(String name) {
      return this.defaultParams != null ? this.defaultParams.get(name) : null;
   }

   WAFAppHttpAPIRequestHeader getDefaultRequestHeader(String name) {
      return this.defaultReqHeaders != null ? this.defaultReqHeaders.get(name) : null;
   }

   void setDefaultRequestHeaders(StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> defaultReqHeaders) {
      if (defaultReqHeaders != null && !defaultReqHeaders.isEmpty()) {
         this.defaultReqHeaders = defaultReqHeaders;
         this.defaultContentLengthHeader = defaultReqHeaders.get("content-length");
      }
   }

   StringOrPatternKeyMap<String, WAFAppHttpAPIRequestHeader> getDefaultRequestHeaders() {
      return this.defaultReqHeaders;
   }

   void setDefaultParams(StringOrPatternKeyMap<String, WAFAppHttpAPIParam> defaultParams) {
      this.defaultParams = defaultParams;
   }

   StringOrPatternKeyMap<String, WAFAppHttpAPIParam> getDefaultParams() {
      return this.defaultParams;
   }

   WAFAppHttpAPICookie getDefaultCookie(String cookieName) {
      return this.defaultCookies != null ? this.defaultCookies.get(cookieName) : null;
   }

   StringOrPatternKeyMap<String, WAFAppHttpAPICookie> getDefaultCookieMap() {
      return this.defaultCookies;
   }

   void setDefaultCookies(StringOrPatternKeyMap<String, WAFAppHttpAPICookie> defaultCookies) {
      this.defaultCookies = defaultCookies;
   }

   public HttpAPIProtectionRule getAppOrDefaultAPIProtectionRule(String name) {
      HttpAPIProtectionRule apiProtection = null;
      if (this.apiProtectionRules != null) {
         apiProtection = this.apiProtectionRules.get(name);
      }

      return apiProtection == null && this.defaultAPIProtectionRules != null ? this.defaultAPIProtectionRules.get(name) : apiProtection;
   }

   public HttpAPIProtectionRule getAppAPIProtectionRule(String name) {
      return this.apiProtectionRules.get(name);
   }

   public void setDefaultAPIProtectionRules(Map<String, HttpAPIProtectionRule> defaultAPIProtectionRules) {
      this.defaultAPIProtectionRules = defaultAPIProtectionRules;
   }

   void setAPIProtectionRule(Map<String, HttpAPIProtectionRule> protectionRules) {
      this.apiProtectionRules = protectionRules;
   }

   Map<String, HttpAPIProtectionRule> getAPIProtectionRules() {
      return this.apiProtectionRules;
   }

   WAFAppHttpAPIRequestHeader getDefaultContentLengthHeader() {
      return this.defaultContentLengthHeader;
   }

   void setAppProtection(AppProtection appProtection) {
      if (appProtection != null) {
         this.appProtection = appProtection;
      }
   }

   public AppProtection getAppProtection() {
      return this.appProtection;
   }

   void setRoleFeatureOperations(Map<String, WAFRoleFeatureOperation> roleFeatureOperations) {
      this.roleFeatureOperations = roleFeatureOperations;
   }

   public Map<String, WAFRoleFeatureOperation> getRoleFeatureOperation() {
      return this.roleFeatureOperations;
   }

   void setTemplates(Map<String, Template> templates) {
      this.templates = templates;
   }

   public Template getTemplate(String templateName) {
      return this.templates != null ? this.templates.get(templateName) : null;
   }

   public Map<String, Template> getTemplates() {
      return this.templates;
   }

   void setWAFPortal(WAFPortal portal) {
      this.portal = portal;
   }

   public WAFPortal getWAFPortal() {
      return this.portal;
   }

   WAFUserThreatActorMap getAppUserThreatActorMap() {
      return this.userThreatActorMap;
   }

   void setAppUserThreatActorMap(WAFUserThreatActorMap userThreatActorMap) {
      this.userThreatActorMap = userThreatActorMap;
   }

   WAFUserThreatActor getUserThreatActor(long userID) {
      return this.userThreatActorMap != null ? this.userThreatActorMap.getUserThreatActor(userID) : null;
   }

   public List<com.zoho.waf.agent.protection.policy.WAFProtectionPolicy> getAppProtectionPolicy(
      com.zoho.waf.agent.protection.policy.WAFProtectionPolicy.PROTECTION_POLICY_TYPE type
   ) {
      if (this.appProtectionPolicies == null) {
         return null;
      } else {
         List<com.zoho.waf.agent.protection.policy.WAFProtectionPolicy> policies = this.appProtectionPolicies.getPolicies(type);
         return policies == null ? null : Collections.unmodifiableList(policies);
      }
   }

   public List<com.zoho.waf.agent.protection.policy.WAFProtectionPolicy> getAPIProtectionPolicy(
      com.zoho.waf.agent.protection.policy.WAFProtectionPolicy.PROTECTION_POLICY_TYPE type, long apiID
   ) {
      if (this.apiProtectionPolicies == null) {
         return null;
      } else {
         List<com.zoho.waf.agent.protection.policy.WAFProtectionPolicy> policies = this.apiProtectionPolicies.getPolicies(type, apiID);
         return policies == null ? null : Collections.unmodifiableList(policies);
      }
   }

   public DataFormat getData(FormatFactory format) {
      DataFormat data = format.newInstance();
      if (this.appAutoId != -1L) {
         data.put("APP_AUTO_ID", this.appAutoId);
      }

      data.put("NAME", this.name);
      if (this.appConfiguration != null) {
         Collection<DataFormat> configurationDataCollection = new ArrayList<>(this.appConfiguration.size());

         for (WAFConfiguration appConfiguration : this.appConfiguration.values()) {
            DataFormat configurationData = appConfiguration.getData(format);
            configurationDataCollection.add(configurationData);
         }

         data.putChildViaFormat("CONFIGURATION", configurationDataCollection);
      }

      if (this.appProtection != null) {
         data.putChildViaFormat("APP_PROTECTION", this.appProtection.getData(format));
      }

      if (this.appRegex != null) {
         Collection<DataFormat> appRegexDataCollection = new ArrayList<>(this.appRegex.size());

         for (WAFRegex regex : this.appRegex.values()) {
            DataFormat regexData = regex.getData(format);
            appRegexDataCollection.add(regexData);
         }

         data.putChildViaFormat("REGEX", appRegexDataCollection);
      }

      if (this.defaultReqHeaders != null) {
         Collection<DataFormat> defaultReqHeaderDataCollection = new ArrayList<>(this.defaultReqHeaders.size());

         for (WAFAppHttpAPIRequestHeader requestHeader : this.defaultReqHeaders.values()) {
            DataFormat reqHeaderData = requestHeader.getData(format);
            defaultReqHeaderDataCollection.add(reqHeaderData);
         }

         data.putChildViaFormat("DEFAULT_REQ_HEADER", defaultReqHeaderDataCollection);
      }

      if (this.defaultParams != null) {
         Collection<DataFormat> defaultParamDataCollection = new ArrayList<>(this.defaultParams.size());

         for (WAFAppHttpAPIParam param : this.defaultParams.values()) {
            DataFormat paramData = param.getData(format);
            defaultParamDataCollection.add(paramData);
         }

         data.putChildViaFormat("DEFAULT_PARAM", defaultParamDataCollection);
      }

      if (this.defaultCookies != null) {
         Collection<DataFormat> defaultCookieCollection = new ArrayList<>(this.defaultCookies.size());

         for (WAFAppHttpAPICookie defaultCookie : this.defaultCookies.values()) {
            DataFormat cookieData = defaultCookie.getData(format);
            defaultCookieCollection.add(cookieData);
         }

         data.putChildViaFormat("DEFAULT_COOKIE", defaultCookieCollection);
      }

      if (this.templates != null) {
         Collection<DataFormat> templatesData = new ArrayList<>(this.templates.size());

         for (Template template : this.templates.values()) {
            templatesData.add(template.getData(format));
         }

         data.putChildViaFormat("TEMPLATE", templatesData);
      }

      if (this.userThreatActorMap != null) {
         Collection<DataFormat> appUserThreatActors = new ArrayList<>();

         for (WAFUserThreatActor userThreatActor : this.userThreatActorMap.getUserThreatActorMap().values()) {
            appUserThreatActors.add(userThreatActor.getData(format));
         }

         data.putChildViaFormat("APP_USER_THREAT_ACTOR", appUserThreatActors);
      }

      if (this.appProtectionPolicies != null) {
         data.putChildViaFormat("APP_PROTECTION_POLICY", this.appProtectionPolicies.getData(format));
      }

      if (this.apiProtectionPolicies != null) {
         data.putChildViaFormat("API_PROTECTION_POLICY", this.apiProtectionPolicies.getData(format));
      }

      return data;
   }
}
