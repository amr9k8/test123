package com.adventnet.iam.security;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.w3c.dom.Element;

public class CookieRequestHeaderRule extends HeaderRule {
   private Map<String, ParameterRule> cookieMapWithStrictName = new LinkedHashMap<>();
   private Map<String, ParameterRule> cookieMapWithRegexName = new LinkedHashMap<>();
   private List<String> mandatoryCookies = new ArrayList<>();
   static final String COOKIES = "cookies";
   static final String COOKIE = "cookie";

   public CookieRequestHeaderRule(Element cookiesElement) {
      List<Element> cookiesList = RuleSetParser.getChildNodesByTagName(cookiesElement, "cookie");
      if (cookiesList.size() > 0) {
         for (int i = 0; i < cookiesList.size(); i++) {
            if (cookiesList.get(i).getNodeType() == 1) {
               Element cookieElement = cookiesList.get(i);
               String cookieName = cookieElement.getAttribute("name").trim();
               if (!SecurityUtil.isValid(cookieName)) {
                  throw new RuntimeException("Cookie Rule with invalid name not allowed \n");
               }

               ParameterRule cookieRule = new ParameterRule(cookieElement);
               cookieRule.storeParameterValue = false;
               if (cookieRule.isParamNameInRegex()) {
                  this.cookieMapWithRegexName.put(cookieName, cookieRule);
               } else {
                  this.cookieMapWithStrictName.put(cookieName, cookieRule);
                  if (cookieRule.getMinOccurrences() == 1) {
                     this.mandatoryCookies.add(cookieName);
                  }
               }
            }
         }
      }
   }

   @Override
   public String getHeaderName() {
      return "cookie";
   }

   Map<String, ParameterRule> getCookieMapWithStrictName() {
      return this.cookieMapWithStrictName;
   }

   Map<String, ParameterRule> getCookieMapWithRegexName() {
      return this.cookieMapWithRegexName;
   }

   public Map<String, ParameterRule> getCookieMapWithStrictNameForAnalysis() {
      return Collections.unmodifiableMap(this.cookieMapWithStrictName);
   }

   public Map<String, ParameterRule> getCookieMapWithRegexNameForAnalysis() {
      return Collections.unmodifiableMap(this.cookieMapWithRegexName);
   }

   @Override
   public String toString() {
      return this.cookieMapWithStrictName.toString() + this.cookieMapWithRegexName.toString();
   }

   public List<String> getMandatoryCookieNames() {
      return this.mandatoryCookies;
   }
}
