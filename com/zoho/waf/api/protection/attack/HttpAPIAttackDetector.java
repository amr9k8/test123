package com.zoho.waf.api.protection.attack;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.attack.protection.AttackDetection;
import com.zoho.waf.core.attack.protection.AttackDetector;
import com.zoho.waf.core.event.AppAPIAccessEvent;
import com.zoho.waf.core.event.WAFOrgEvent;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.MapCollectionRule;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.RuleSet;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import com.zoho.waf.core.type.def.KeyValuePairDefinition;
import com.zoho.waf.core.type.def.StringDefinition;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.core.validator.error.ValidationException;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HttpAPIAttackDetector extends AttackDetector<AppAPIAccessEvent> {
   private static final Logger LOGGER = Logger.getLogger(HttpAPIAttackDetector.class.getName());
   protected HttpAPIDefinition inputAPI;
   private String eventName;

   public HttpAPIAttackDetector(WAFAgentProxy agentProxy, AttackDetection attackDetection, HttpAPIDefinition apiDefinition, String eventName) {
      super(agentProxy.isAttackTaintEnabled() ? agentProxy.getAttackTaintTracker() : null, attackDetection);
      this.inputAPI = apiDefinition;
      this.eventName = eventName;
   }

   public String getEventName() {
      return this.eventName;
   }

   @Override
   public void detect() throws APIValidationException, RuleException, APIParseException {
      Rule attackSignature = this.attackDetection.getDetectionRule();

      ValidationResult result;
      try {
         result = Validator.validate(attackSignature, this.inputAPI);
      } catch (ParseException var4) {
         LOGGER.log(
            Level.SEVERE,
            "Request Parsing failed. Http API : {0}, Method : {1}, Remote IP : {2}",
            new Object[]{this.inputAPI.getPath(), this.inputAPI.getMethod(), this.inputAPI.getRemoteAddr()}
         );
         throw new APIParseException(ParseErrorCode.REQUEST_PARSING_FAILED, var4);
      } catch (ValidationException var5) {
         LOGGER.log(
            Level.SEVERE,
            "Request Validation failed. Http API : {0}, Method : {1}, Remote IP : {2}",
            new Object[]{this.inputAPI.getPath(), this.inputAPI.getMethod(), this.inputAPI.getRemoteAddr()}
         );
         throw new APIValidationException(APIValidationErrorCode.ATTACK_DETECTION_FAILED, var5);
      }

      if (result.isMatched()) {
         if (attackSignature instanceof RuleSet) {
            result.getCollectionRuleResults().stream().forEach(this::handleMatchedAttackSignatureResult);
         } else {
            this.handleMatchedAttackSignatureResult(result);
         }
      }
   }

   private void handleMatchedAttackSignatureResult(ValidationResult result) {
      for (Entry<Component, ValidationResult> resultEntry : result.getComponentResults().entrySet()) {
         Component component = resultEntry.getKey();
         ValidationResult validationResult = resultEntry.getValue();
         if (validationResult.isMatched()) {
            if (component != HttpRequestDefinition.HTTP_REQUEST_COMPONENT.PARAM
               && component != HttpRequestDefinition.HTTP_REQUEST_COMPONENT.QUERY_PARAM
               && component != HttpRequestDefinition.HTTP_REQUEST_COMPONENT.BODY_PARAM
               && component != HttpRequestDefinition.HTTP_REQUEST_COMPONENT.HEADER) {
               String payload = null;
               if (validationResult.getValidatedObject() instanceof StringDefinition) {
                  Object value = ((StringDefinition)validationResult.getValidatedObject()).getValue();
                  if (value != null) {
                     payload = value.toString();
                  }
               }

               HttpAPIAttack httpAPIAttackPayLoad = new HttpAPIAttack(
                  this.getAttackMeta(), payload, this.inputAPI, (HttpRequestDefinition.HTTP_REQUEST_COMPONENT)component
               );
               this.attackDetected(httpAPIAttackPayLoad);
            } else if (validationResult.getRule() instanceof MapCollectionRule) {
               for (ValidationResult mapResult : validationResult.getCollectionRuleResults()) {
                  if (mapResult.isMatched()) {
                     KeyValuePairDefinition keyValueDef = (KeyValuePairDefinition)mapResult.getValidatedObject();

                     for (String value : (String[])keyValueDef.getValue()) {
                        HttpAPIAttack httpAPIAttackPayLoad = new HttpAPIAttack(
                           this.getAttackMeta(), value, this.inputAPI, (HttpRequestDefinition.HTTP_REQUEST_COMPONENT)component, (String)keyValueDef.getKey()
                        );
                        this.attackDetected(httpAPIAttackPayLoad);
                     }
                  }
               }
            }
         }
      }
   }

   protected AppAPIAccessEvent newEvent() {
      return new AppAPIAccessEvent(this.getEventName(), this.inputAPI);
   }

   public static HttpAPIAttackDetector newInstance(WAFAgentProxy agentProxy, AttackDetection attackDetection, HttpAPIDefinition apiDefinition) {
      String eventName = null;
      switch (attackDetection.getAttackMeta()) {
         case PATH_TRAVERSAL:
            eventName = "Path Traversal Attempt";
            break;
         case SQL_INJECTION:
            eventName = "SQL Injection Attempt";
            break;
         case SERVER_SIDE_REQUEST_FORGERY:
            eventName = "SSRF Attempt";
            break;
         case CROSS_SITE_SCRIPTING:
            eventName = "XSS Attempt";
            break;
         case CODE_INJECTION:
            eventName = "Code Injection Attempt";
      }

      return new HttpAPIAttackDetector(agentProxy, attackDetection, apiDefinition, eventName);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected WAFOrgEvent newEvent() {
      return this.newEvent();
   }
}
