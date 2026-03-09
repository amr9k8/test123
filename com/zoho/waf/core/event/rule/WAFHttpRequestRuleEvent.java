package com.zoho.waf.core.event.rule;

import com.zoho.waf.core.event.EventConstant;
import com.zoho.waf.core.event.WAFHttpRequestEvent;
import com.zoho.waf.core.event.rule.util.WAFRuleEventUtil;
import com.zoho.waf.core.rule.HttpRequestRule;
import com.zoho.waf.core.rule.HttpResponseRule;
import com.zoho.waf.core.rule.MapCollectionRule;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.HttpResponseDefinition;
import com.zoho.waf.core.type.def.KeyValuePairDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import org.json.JSONArray;
import org.json.JSONObject;

public class WAFHttpRequestRuleEvent extends WAFHttpRequestEvent {
   private static final String RULE = "RULE";
   private static final String MATCHED_FIELDS = "MATCHED_FIELDS";
   private static final String NAME = "name";
   private static final String VALUE = "value";
   private HttpRequestRule httpRequestRule;
   private String matchedFields;

   public WAFHttpRequestRuleEvent(TypeDefinition inputDef, HttpRequestRule httpRequestRule, ValidationResult inputResult) {
      this.initDefaultFields(inputDef);
      this.initRuleFields(httpRequestRule);
      this.initMatchedFields(inputDef, inputResult);
   }

   private void initDefaultFields(TypeDefinition inputDef) {
      this.uri = (String)inputDef.getValidatedComponentValue(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.URI);
      this.method = (String)inputDef.getValidatedComponentValue(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.METHOD);
      this.remoteIP = (String)inputDef.getValidatedComponentValue(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.REMOTE_IP);
      Map<String, String[]> headerMap = (Map<String, String[]>)inputDef.getValidatedComponentValue(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.HEADER);
      if (headerMap != null) {
         String[] refererHeaderValues = headerMap.get("referer");
         if (refererHeaderValues != null && refererHeaderValues.length > 0) {
            this.referrer = refererHeaderValues[0];
         }

         String[] userAgentHeaderValues = headerMap.get("user-agent");
         if (userAgentHeaderValues != null && userAgentHeaderValues.length > 0) {
            this.userAgent = userAgentHeaderValues[0];
         }
      }

      TypeDefinition responseTypeDef = (TypeDefinition)inputDef.getValidatedComponentValue(HttpRequestDefinition.HTTP_REQUEST_COMPONENT.RESPONSE);
      if (responseTypeDef == null) {
         this.status = -1;
      }
   }

   private void initRuleFields(HttpRequestRule httpRequestRule) {
      this.httpRequestRule = httpRequestRule;
      if (httpRequestRule.getAttacks() != null) {
         String attack = StringUtil.combineStrings(",", httpRequestRule.getAttacks()).toString();
         this.setAttack(attack);
      }
   }

   private void initMatchedFields(TypeDefinition inputDef, ValidationResult result) {
      List<String> matchedFields = new ArrayList<>();
      this.initMatchedFields(matchedFields, inputDef, result);
      this.matchedFields = matchedFields.toString();
   }

   private void initMatchedFields(List<String> matchedFields, TypeDefinition inputDef, ValidationResult result) {
      if (result != null && result.getComponentResults() != null) {
         for (Entry<Component, ValidationResult> resultEntry : result.getComponentResults().entrySet()) {
            Component component = resultEntry.getKey();
            ValidationResult validationResult = resultEntry.getValue();
            if (validationResult.isMatched()) {
               EventConstant.EventField field = WAFRuleEventUtil.toEventField(component);
               if (field != null) {
                  matchedFields.add(field.getName());
               }

               if (component == HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PARAM && validationResult.getRule() instanceof MapCollectionRule) {
                  for (ValidationResult mapResult : validationResult.getCollectionRuleResults()) {
                     if (mapResult.isMatched()) {
                        KeyValuePairDefinition keyValueDef = (KeyValuePairDefinition)mapResult.getValidatedObject();
                        if (this.params == null) {
                           this.params = new JSONArray();
                        }

                        for (String value : (String[])keyValueDef.getValue()) {
                           JSONObject obj = new JSONObject();
                           obj.put("name", (String)keyValueDef.getKey());
                           obj.put("value", value);
                           this.params.put(obj);
                        }
                     }
                  }
               }

               if (component == HttpRequestDefinition.HTTP_REQUEST_COMPONENT.HEADER && validationResult.getRule() instanceof MapCollectionRule) {
                  for (ValidationResult mapResultx : validationResult.getCollectionRuleResults()) {
                     if (mapResultx.isMatched()) {
                        KeyValuePairDefinition keyValueDef = (KeyValuePairDefinition)mapResultx.getValidatedObject();
                        if (this.requestHeaderMap == null) {
                           this.requestHeaderMap = new JSONArray();
                        }

                        for (String value : (String[])keyValueDef.getValue()) {
                           JSONObject obj = new JSONObject();
                           obj.put("name", (String)keyValueDef.getKey());
                           obj.put("value", value);
                           this.requestHeaderMap.put(obj);
                        }
                     }
                  }
               }

               if (component == HttpRequestDefinition.HTTP_REQUEST_COMPONENT.RESPONSE && validationResult.getRule() instanceof HttpResponseRule) {
                  ValidationResult responseHeaderResult = validationResult.getComponentResults().get(HttpResponseDefinition.HTTP_RESPONSE_COMPONENT.HEADER);
                  if (responseHeaderResult != null && responseHeaderResult.isMatched() && responseHeaderResult.getRule() instanceof MapCollectionRule) {
                     for (ValidationResult mapResultxx : responseHeaderResult.getCollectionRuleResults()) {
                        if (mapResultxx.isMatched()) {
                           KeyValuePairDefinition keyValueDef = (KeyValuePairDefinition)mapResultxx.getValidatedObject();
                           if (this.responseHeaderMap == null) {
                              this.responseHeaderMap = new JSONArray();
                           }

                           for (String value : (String[])keyValueDef.getValue()) {
                              JSONObject obj = new JSONObject();
                              obj.put("name", (String)keyValueDef.getKey());
                              obj.put("value", value);
                              this.responseHeaderMap.put(obj);
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public HttpRequestRule getRequestRule() {
      return this.httpRequestRule;
   }

   public String getMatchedFields() {
      return this.matchedFields;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      ro.put("RULE", this.getRequestRule().getName());
      ro.put("MATCHED_FIELDS", this.getMatchedFields());
      return ro;
   }

   @Override
   public void resolveAttackType() {
      this.setAttack(null);
   }
}
