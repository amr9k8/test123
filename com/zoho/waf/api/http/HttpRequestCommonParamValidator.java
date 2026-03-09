package com.zoho.waf.api.http;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.pii.PIIException;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeSet;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public abstract class HttpRequestCommonParamValidator extends HttpRequestComponentValidator {
   private static final Logger LOGGER = Logger.getLogger(HttpRequestCommonParamValidator.class.getName());
   private Map<String, String[]> parameterMap;
   private HttpComponentRuleLookup parameterRuleLookup;
   private boolean validateCommonParamOccurrance;

   HttpRequestCommonParamValidator(
      WAFAgentProxy agentProxy,
      HttpAPIDefinition inputAPIDefinition,
      WAFAppHttpAPI httpAPI,
      Map<String, String[]> parameterMap,
      HttpComponentRuleLookup componentRuleLookup
   ) {
      super(agentProxy, inputAPIDefinition, httpAPI);
      this.parameterMap = parameterMap;
      this.parameterRuleLookup = componentRuleLookup;
      this.validateCommonParamOccurrance = !agentProxy.isBodyValidationEnabled();
   }

   HttpRequestCommonParamValidator(
      WAFAgentProxy agentProxy,
      HttpAPIDefinition inputAPIDefinition,
      WAFAppHttpAPI httpAPI,
      Map<String, String[]> parameterMap,
      HttpComponentRuleLookup componentRuleLookup,
      boolean validateCommonParamOccurrance
   ) {
      this(agentProxy, inputAPIDefinition, httpAPI, parameterMap, componentRuleLookup);
      this.validateCommonParamOccurrance = validateCommonParamOccurrance;
   }

   @Override
   void validate() throws APIValidationException, APIParseException, RuleException {
      TreeSet<String> validatedMandatoryParam = new TreeSet<>();

      for (Entry<String, String[]> paramEntry : this.parameterMap.entrySet()) {
         String paramName = paramEntry.getKey();
         String[] paramValues = paramEntry.getValue();
         if (!this.isValidated(paramName)) {
            WAFAppHttpAPIParam paramRule = this.parameterRuleLookup.getByName(paramName);
            if (paramRule != null) {
               paramValues = this.split(paramValues, paramRule.getSplitSeparator());
               int paramValueSize = paramValues.length;
               if (paramRule.isMandatory()) {
                  validatedMandatoryParam.add(paramRule.getName());
               }

               if (paramRule.getMinOccurrence() != -1 && paramValueSize < paramRule.getMinOccurrence()) {
                  LOGGER.log(Level.SEVERE, "Parameter {0} has count less than minimum requirement", paramName);
                  throw new APIValidationException(APIValidationErrorCode.PARAMETER_MIN_OCCURRENCE_FAILED);
               }

               if (paramRule.getMaxOccurrence() != -1 && paramValueSize > paramRule.getMaxOccurrence()) {
                  LOGGER.log(Level.SEVERE, "Parameter {0} has count more than maximum requirement", paramName);
                  throw new APIValidationException(APIValidationErrorCode.PARAMETER_MAX_OCCURRENCE_FAILED);
               }
            } else if ((paramRule = this.httpAPI.getCommonParamRule(paramName)) != null) {
               paramValues = this.split(paramValues, paramRule.getSplitSeparator());
               int paramValueSizex = paramValues.length;
               if (this.inputAPIDefinition.getQueryParameterValues(paramName) != null) {
                  paramValueSizex += this.inputAPIDefinition.getQueryParameterValues(paramName).length;
               }

               if (paramRule.getMaxOccurrence() != -1 && paramValueSizex > paramRule.getMaxOccurrence()) {
                  LOGGER.log(Level.SEVERE, "Parameter {0} has count more than maximum requirement", paramName);
                  throw new APIValidationException(APIValidationErrorCode.PARAMETER_MAX_OCCURRENCE_FAILED);
               }
            }

            if (paramRule != null && paramRule.getValueRule() != null) {
               for (String paramValue : paramValues) {
                  ValidationResult result;
                  try {
                     result = Validator.validate(paramRule.getValueRule(), paramValue);
                  } catch (ParseException var14) {
                     LOGGER.log(
                        Level.SEVERE,
                        "Parameter Parsing failed. Http API : {0}, Method : {1}, Remote IP : {2}, Parameter : {3}",
                        new Object[]{
                           this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), paramName
                        }
                     );
                     throw new APIParseException(ParseErrorCode.REQUEST_PARAMETER_PARSING_FAILED, var14);
                  } catch (ValidationException var15) {
                     LOGGER.log(
                        Level.SEVERE,
                        "Parameter Validation failed. Http API : {0}, Method : {1}, Remote IP : {2}, Parameter : {3}",
                        new Object[]{
                           this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), paramName
                        }
                     );
                     throw new APIValidationException(APIValidationErrorCode.INVALID_HTTP_API_PARAMETER, var15);
                  }

                  if (!result.isMatched()) {
                     LOGGER.log(
                        Level.SEVERE,
                        "Invalid Parameter. Http API : {0}, Method : {1}, Remote IP : {2}, Parameter : {3}",
                        new Object[]{
                           this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), paramName
                        }
                     );
                     throw new APIValidationException(APIValidationErrorCode.INVALID_HTTP_API_PARAMETER);
                  }

                  this.addValidatedParam(paramName, paramValue);
               }
            } else {
               if (!this.agentProxy.isApiDiscoveryEnabled()) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Parameter protection is not found. Http API : {0}, Method : {1}, Remote IP : {2}, Parameter : {3}",
                     new Object[]{this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), paramName}
                  );
                  throw new APIValidationException(APIValidationErrorCode.HTTP_API_EXTRA_PARAMETER);
               }

               try {
                  WAFAppHttpAPIParam learnedParam;
                  if (this.agentProxy.isPIIDetectionEnabled()) {
                     learnedParam = new WAFAppHttpAPIParam(paramName, paramValues, this.agentProxy.getPIIDetector().detectPIITypes(paramValues));
                  } else {
                     learnedParam = new WAFAppHttpAPIParam(paramName, paramValues);
                  }

                  this.addLearnedParameterRule(learnedParam);
                  this.httpAPI.setLastDiscoveredTime(System.currentTimeMillis());
               } catch (PIIException | RuleException var13) {
                  LOGGER.log(
                     Level.SEVERE,
                     "App Http API Param discovery failed. Http API : {0}, Method : {1}, Remote IP : {2}, Parameter : {3}",
                     new Object[]{this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), paramName}
                  );
                  throw new APIValidationException(APIValidationErrorCode.API_DISCOVERY_FAILED, var13);
               }

               Arrays.stream(paramValues).forEach(paramValuex -> {
                  this.addValidatedParam(paramName, paramValuex);
               });
            }
         }
      }

      if (!this.agentProxy.isApiDiscoveryEnabled()) {
         if (this.getMandatoryParams() != null && !validatedMandatoryParam.equals(this.getMandatoryParams())) {
            LOGGER.log(Level.SEVERE, "Mandatory parameter is missing in the request");
            throw new APIValidationException(APIValidationErrorCode.MISSING_MANDATORY_PARAMETER);
         }

         if (this.validateCommonParamOccurrance) {
            for (Entry<String, WAFAppHttpAPIParam> param : this.httpAPI.getAggregatedCommonParamMap().entrySet()) {
               String[] paramValues = this.inputAPIDefinition.getParameterValues(param.getKey());
               if (paramValues == null) {
                  if (param.getValue().isMandatory()) {
                     LOGGER.log(Level.SEVERE, "Mandatory parameter {0} is missing in the request", param.getKey());
                     throw new APIValidationException(APIValidationErrorCode.MISSING_MANDATORY_PARAMETER);
                  }
               } else if (param.getValue().getMinOccurrence() != -1 && paramValues.length < param.getValue().getMinOccurrence()) {
                  LOGGER.log(Level.SEVERE, "Parameter {0} has count less than minimum requirement", param.getKey());
                  throw new APIValidationException(APIValidationErrorCode.PARAMETER_MIN_OCCURRENCE_FAILED);
               }
            }
         }
      }
   }

   protected abstract TreeSet<String> getMandatoryParams();

   protected abstract void addLearnedParameterRule(WAFAppHttpAPIParam var1);

   protected abstract void addValidatedParam(String var1, String var2);

   protected abstract boolean isValidated(String var1);
}
