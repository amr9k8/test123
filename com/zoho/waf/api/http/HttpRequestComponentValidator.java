package com.zoho.waf.api.http;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.StringUtil;
import java.util.ArrayList;
import java.util.List;

public abstract class HttpRequestComponentValidator {
   WAFAgentProxy agentProxy;
   HttpAPIDefinition inputAPIDefinition;
   WAFAppHttpAPI httpAPI;

   HttpRequestComponentValidator(WAFAgentProxy agentProxy, HttpAPIDefinition inputAPIDefinition, WAFAppHttpAPI httpAPI) {
      this.agentProxy = agentProxy;
      this.inputAPIDefinition = inputAPIDefinition;
      this.httpAPI = httpAPI;
   }

   abstract void validate() throws APIValidationException, APIParseException, RuleException;

   String[] split(String[] componentValues, String delimiter) {
      List<String> transformedComponentValues = new ArrayList<>();
      if (delimiter == null) {
         return componentValues;
      } else {
         for (String componentValue : componentValues) {
            transformedComponentValues.addAll(StringUtil.splitToList(delimiter, componentValue));
         }

         return transformedComponentValues.toArray(new String[transformedComponentValues.size()]);
      }
   }
}
