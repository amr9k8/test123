package com.zoho.waf.api.http;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.api.type.HttpAPIDefinition;
import java.util.Map;
import java.util.TreeSet;

public class HttpRequestBodyParamValidator extends HttpRequestCommonParamValidator {
   HttpRequestBodyParamValidator(WAFAgentProxy agentProxy, HttpAPIDefinition inputAPIDefinition, WAFAppHttpAPI httpAPI, Map<String, String[]> parameterMap) {
      super(agentProxy, inputAPIDefinition, httpAPI, parameterMap, httpAPI.getBodyParamRuleLookup(), true);
   }

   @Override
   protected void addLearnedParameterRule(WAFAppHttpAPIParam learnedParam) {
      this.httpAPI.addLearnedBodyParamRule(learnedParam);
   }

   @Override
   protected TreeSet<String> getMandatoryParams() {
      return this.httpAPI.getMandatoryBodyParams();
   }

   @Override
   protected void addValidatedParam(String paramName, String paramValue) {
      this.inputAPIDefinition.addValidatedBodyParam(paramName, paramValue);
   }

   @Override
   protected boolean isValidated(String paramName) {
      return this.inputAPIDefinition.isBodyParamValidated(paramName);
   }
}
