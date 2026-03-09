package com.zoho.waf.api.http;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.validator.ValidationResult;
import com.zoho.waf.core.validator.Validator;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.pii.PIIException;
import com.zoho.waf.util.StringUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HttpRequestHeaderValidator {
   private static final Logger LOGGER = Logger.getLogger(HttpRequestHeaderValidator.class.getName());
   private WAFAgentProxy agentProxy;
   private HttpAPIDefinition inputAPIDefinition;
   private WAFAppHttpAPI httpAPI;
   private WAFAppHttpAPIRequestHeader contentLengthHeader;

   HttpRequestHeaderValidator(WAFAgentProxy agentProxy, HttpAPIDefinition inputAPIDefinition, WAFAppHttpAPI httpAPI) {
      this.agentProxy = agentProxy;
      this.inputAPIDefinition = inputAPIDefinition;
      this.httpAPI = httpAPI;
   }

   HttpRequestHeaderValidator(WAFAgentProxy agentProxy, HttpAPIDefinition inputAPIDefinition, WAFAppHttpAPIRequestHeader contentLengthHeader) {
      this.agentProxy = agentProxy;
      this.inputAPIDefinition = inputAPIDefinition;
      this.contentLengthHeader = contentLengthHeader;
   }

   void validate() throws APIValidationException, APIParseException, RuleException {
      Map<String, String[]> headerMap = this.inputAPIDefinition.getParsedHeaderMap();
      TreeSet<String> mandatoryHeader = new TreeSet<>();

      for (Entry<String, String[]> headerEntry : headerMap.entrySet()) {
         String headerName = headerEntry.getKey();
         if (!"Cookie".equalsIgnoreCase(headerName) && !this.inputAPIDefinition.isValidatedHeader(headerName)) {
            String[] headerValues = headerEntry.getValue();
            WAFAppHttpAPIRequestHeader header = this.httpAPI.getRequestHeader(headerName);
            if (header == null) {
               header = this.agentProxy.getDefaultHeader(headerName);
            }

            if (header != null) {
               Rule headerValueRule = header.getValueRule();
               if (headerValueRule != null) {
                  int minOccurrence = header.getMinOccurrence();
                  int maxOccurrence = header.getMaxOccurrence();
                  String splitSeparator = header.getSplitSeparator();
                  headerValues = this.split(headerValues, splitSeparator);
                  int headerValueSize = headerValues.length;
                  if (header.isMandatory()) {
                     mandatoryHeader.add(header.getName());
                  }

                  if (minOccurrence != -1 && headerValueSize < minOccurrence) {
                     LOGGER.log(Level.SEVERE, "Header {0} has count less than minimum requirement", headerName);
                     throw new APIValidationException(APIValidationErrorCode.REQUEST_HEADER_MIN_OCCURRENCE_FAILED);
                  }

                  if (maxOccurrence != -1 && headerValueSize > maxOccurrence) {
                     LOGGER.log(Level.SEVERE, "Header {0} has count more than maximum requirement", headerName);
                     throw new APIValidationException(APIValidationErrorCode.REQUEST_HEADER_MAX_OCCURRENCE_FAILED);
                  }

                  for (String headerValue : headerValues) {
                     ValidationResult result;
                     try {
                        result = Validator.validate(headerValueRule, headerValue);
                     } catch (ParseException var19) {
                        LOGGER.log(
                           Level.SEVERE,
                           "Request Header parsing failed. Http API : {0}, Method : {1}, Remote IP : {2}, Request Header : {3}",
                           new Object[]{
                              this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), headerName
                           }
                        );
                        throw new APIParseException(ParseErrorCode.REQUEST_HEADER_PARSING_FAILED, var19);
                     } catch (ValidationException var20) {
                        LOGGER.log(
                           Level.SEVERE,
                           "Request Header Validation failed. Http API : {0}, Method : {1}, Remote IP : {2}, Request Header : {3}",
                           new Object[]{
                              this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), headerName
                           }
                        );
                        throw new APIValidationException(APIValidationErrorCode.INVALID_HTTP_API_REQUEST_HEADER, var20);
                     }

                     if (!result.isMatched()) {
                        LOGGER.log(
                           Level.SEVERE,
                           "Invalid Request Header. Http API : {0}, Method : {1}, Remote IP : {2}, Request Header : {3}",
                           new Object[]{
                              this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), headerName
                           }
                        );
                        throw new APIValidationException(APIValidationErrorCode.INVALID_HTTP_API_REQUEST_HEADER);
                     }

                     this.inputAPIDefinition.addValidatedHeader(headerName, headerValue);
                  }
               }
            } else if (this.agentProxy.isApiDiscoveryEnabled()) {
               try {
                  WAFAppHttpAPIRequestHeader learnedHeader;
                  if (this.agentProxy.isPIIDetectionEnabled()) {
                     learnedHeader = new WAFAppHttpAPIRequestHeader(headerName, headerValues, this.agentProxy.getPIIDetector().detectPIITypes(headerValues));
                  } else {
                     learnedHeader = new WAFAppHttpAPIRequestHeader(headerName, headerValues);
                  }

                  this.httpAPI.addLearnedRequestHeaderRule(learnedHeader);
                  this.httpAPI.setLastDiscoveredTime(System.currentTimeMillis());
               } catch (PIIException | RuleException var21) {
                  LOGGER.log(
                     Level.SEVERE,
                     "App Http API Header discovery failed. Http API : {0}, Method : {1}, Remote IP : {2}, Request Header : {3}",
                     new Object[]{this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), headerName}
                  );
                  throw new APIValidationException(APIValidationErrorCode.API_DISCOVERY_FAILED, var21);
               }
            } else {
               LOGGER.log(
                  Level.SEVERE,
                  "Request Header protection is not found. Http API : {0}, Method : {1}, Remote IP : {2}, Request Header : {3}",
                  new Object[]{this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), headerName}
               );
               if (!this.agentProxy.isApiHttpRequestExtraHeaderAllow()) {
                  throw new APIValidationException(APIValidationErrorCode.HTTP_API_EXTRA_REQUEST_HEADER);
               }
            }
         }
      }

      if (!this.agentProxy.isApiDiscoveryEnabled()
         && this.httpAPI.getRequestHeaderRuleMap() != null
         && this.httpAPI.getMandatoryRequestHeaders() != null
         && !mandatoryHeader.equals(this.httpAPI.getMandatoryRequestHeaders())) {
         LOGGER.log(Level.SEVERE, "Mandatory request headers are missing in the request");
         throw new APIValidationException(APIValidationErrorCode.MISSING_MANDATORY_REQUEST_HEADER);
      }
   }

   void validatingContentLengthRequestHeader() throws APIParseException, APIValidationException, RuleException {
      String[] headerValues = this.inputAPIDefinition.getParsedHeaderMap().get("content-length");
      if (headerValues == null && this.contentLengthHeader.isMandatory()) {
         LOGGER.log(Level.SEVERE, "Content Length Request Header is mandatory for this request: {0}", this.inputAPIDefinition.getPath());
         throw new APIValidationException(APIValidationErrorCode.REQUEST_HEADER_MIN_OCCURRENCE_FAILED);
      } else {
         if (headerValues != null) {
            if (headerValues.length > 1) {
               LOGGER.log(Level.SEVERE, "Content Length Request Header has more than one occurrence. Request Header Length: {0}", headerValues.length);
               throw new APIValidationException(APIValidationErrorCode.REQUEST_HEADER_MAX_OCCURRENCE_FAILED);
            }

            if (this.contentLengthHeader != null) {
               Rule headerValueRule = this.contentLengthHeader.getValueRule();
               if (headerValueRule != null) {
                  String headerValue = headerValues[0];

                  ValidationResult result;
                  try {
                     result = Validator.validate(headerValueRule, headerValue);
                  } catch (ParseException var6) {
                     LOGGER.log(
                        Level.SEVERE,
                        "Request Header parsing failed. Http API : {0}, Method : {1}, Remote IP : {2}, Request Header : {3}",
                        new Object[]{
                           this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), "content-length"
                        }
                     );
                     throw new APIParseException(ParseErrorCode.REQUEST_HEADER_PARSING_FAILED, var6);
                  } catch (ValidationException var7) {
                     LOGGER.log(
                        Level.SEVERE,
                        "Request Header Validation failed. Http API : {0}, Method : {1}, Remote IP : {2}, Request Header : {3}",
                        new Object[]{
                           this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), "content-length"
                        }
                     );
                     throw new APIValidationException(APIValidationErrorCode.INVALID_HTTP_API_REQUEST_HEADER, var7);
                  }

                  if (!result.isMatched()) {
                     LOGGER.log(
                        Level.SEVERE,
                        "Invalid Request Header. Http API : {0}, Method : {1}, Remote IP : {2}, Request Header : {3}",
                        new Object[]{
                           this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), "content-length"
                        }
                     );
                     throw new APIValidationException(APIValidationErrorCode.INVALID_HTTP_API_REQUEST_HEADER);
                  }

                  this.inputAPIDefinition.addValidatedHeader("content-length", headerValue);
               }
            }
         }
      }
   }

   private String[] split(String[] componentValues, String delimiter) {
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
