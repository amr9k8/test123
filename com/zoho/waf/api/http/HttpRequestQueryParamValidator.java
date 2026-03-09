package com.zoho.waf.api.http;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.api.type.HttpAPIDefinition;
import java.util.Map;
import java.util.TreeSet;

public class HttpRequestQueryParamValidator extends HttpRequestCommonParamValidator {
   HttpRequestQueryParamValidator(WAFAgentProxy agentProxy, HttpAPIDefinition inputAPIDefinition, WAFAppHttpAPI httpAPI, Map<String, String[]> parameterMap) {
      super(agentProxy, inputAPIDefinition, httpAPI, parameterMap, httpAPI.getQueryParamRuleLookup());
   }

   @Override
   protected void addLearnedParameterRule(WAFAppHttpAPIParam learnedParam) {
      this.httpAPI.addLearnedQueryParamRule(learnedParam);
   }

   @Override
   protected TreeSet<String> getMandatoryParams() {
      return this.httpAPI.getMandatoryQueryParams();
   }

   @Override
   protected void addValidatedParam(String paramName, String paramValue) {
      this.inputAPIDefinition.addValidatedQueryParam(paramName, paramValue);
   }

   @Override
   protected boolean isValidated(String paramName) {
      return this.inputAPIDefinition.isQueryParamValidated(paramName);
   }
}
