package com.adventnet.iam.security;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.w3c.dom.Element;

public class UserAgentRequestHeaderRule extends HeaderRule {
   private static final Logger LOGGER = Logger.getLogger(UserAgentRequestHeaderRule.class.getName());
   private Map<String, ParameterRule> userAgentRulesMap;
   static final String USERAGENT = "user-agent";
   private Version browserVersion = null;
   private Version osVersion = null;
   private String deviceFamilyRegex = null;

   public UserAgentRequestHeaderRule(Element userAgentsElement) {
      this.userAgentRulesMap = new HashMap<>();

      for (UserAgentRequestHeaderRule.USERAGENTTAG allowedElement : UserAgentRequestHeaderRule.USERAGENTTAG.values()) {
         ParameterRule userAgentElementRule = this.convertIntoParamRule(userAgentsElement, allowedElement);
         if (userAgentElementRule != null) {
            userAgentElementRule.storeParameterValue = false;
            this.userAgentRulesMap.put(allowedElement.getName(), userAgentElementRule);
         }
      }
   }

   ParameterRule convertIntoParamRule(Element userAgentElement, UserAgentRequestHeaderRule.USERAGENTTAG tag) {
      ParameterRule userAgentSubElementRule = null;
      Element userAgentsubElement = RuleSetParser.getFirstChildNodeByTagName(userAgentElement, tag.getName());
      if (userAgentsubElement != null) {
         userAgentSubElementRule = new ParameterRule(userAgentsubElement);
         String deviceFamily = null;
         if (tag == UserAgentRequestHeaderRule.USERAGENTTAG.DEVICE && !"".equals(deviceFamily = userAgentsubElement.getAttribute("family").trim())) {
            this.deviceFamilyRegex = deviceFamily;
         } else {
            Version v = new Version(tag.getName(), userAgentsubElement.getAttribute("major").trim(), userAgentsubElement.getAttribute("minor"));
            if (tag == UserAgentRequestHeaderRule.USERAGENTTAG.BROWSER) {
               this.browserVersion = v;
            } else {
               this.osVersion = v;
            }
         }
      }

      return userAgentSubElementRule;
   }

   @Override
   public String getHeaderName() {
      return "user-agent";
   }

   Map<String, ParameterRule> getUserAgentRulesMap() {
      return this.userAgentRulesMap;
   }

   public Map<String, ParameterRule> getUserAgentRulesMapForAnalysis() {
      return Collections.unmodifiableMap(this.userAgentRulesMap);
   }

   ParameterRule getUserAgentRule(String tag) {
      return this.userAgentRulesMap.get(tag);
   }

   boolean validate(SecurityRequestWrapper securedRequest, String tag, String tagValue) {
      ParameterRule componentRule = this.userAgentRulesMap.get(tag);
      componentRule.validateParamValue(securedRequest, componentRule.getParamName(), tagValue, null);
      return true;
   }

   void validateVersions(String tag, String tagValue, double userAgentMajorVersion, double userAgentMinorVersion) {
      Version v = "browser".equals(tag) ? this.browserVersion : this.osVersion;
      if (v != null) {
         v.limitCheck(tagValue, userAgentMajorVersion, userAgentMinorVersion);
      }
   }

   boolean validateDeviceType(SecurityRequestWrapper securedRequest, String deviceType) {
      if (!SecurityUtil.matchPattern(deviceType, this.deviceFamilyRegex, securedRequest)) {
         LOGGER.log(Level.SEVERE, " REQUEST HEADER VALIDATION : Device family = \"{0}\" is not allowed to access the resource", new Object[]{deviceType});
         throw new IAMSecurityException("DEVICE_NOT_ALLOWED");
      } else {
         return true;
      }
   }

   boolean contains(String tag) {
      return this.userAgentRulesMap.containsKey(tag);
   }

   @Override
   public String toString() {
      return this.userAgentRulesMap.toString();
   }

   public static enum USERAGENTTAG {
      BROWSER("browser"),
      OS("os"),
      DEVICE("device");

      private String name;

      private USERAGENTTAG(String name) {
         this.name = name;
      }

      public String getName() {
         return this.name;
      }
   }
}
