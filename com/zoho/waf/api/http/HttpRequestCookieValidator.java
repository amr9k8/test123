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
import java.util.Map;
import java.util.TreeSet;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class HttpRequestCookieValidator extends HttpRequestComponentValidator {
   private static final Logger LOGGER = Logger.getLogger(HttpRequestCookieValidator.class.getName());

   HttpRequestCookieValidator(WAFAgentProxy agentProxy, HttpAPIDefinition inputAPIDefinition, WAFAppHttpAPI httpAPI) {
      super(agentProxy, inputAPIDefinition, httpAPI);
   }

   @Override
   void validate() throws APIValidationException, APIParseException, RuleException {
      TreeSet<String> mandatoryCookie = new TreeSet<>();
      Map<String, String> cookies = this.inputAPIDefinition.getParsedCookies();

      for (Entry<String, String> cookieEntry : cookies.entrySet()) {
         String cookieName = cookieEntry.getKey();
         String[] cookieValues = new String[]{cookieEntry.getValue()};
         if (!this.inputAPIDefinition.isValidatedCookie(cookieName)) {
            WAFAppHttpAPICookie cookie = this.httpAPI.getCookie(cookieName);
            if (cookie == null) {
               cookie = this.agentProxy.getDefaultCookie(cookieName);
            }

            if (cookie != null) {
               int minOccurrence = cookie.getMinOccurrence();
               int maxOccurrence = cookie.getMaxOccurrence();
               String splitSeparator = cookie.getSplitSeparator();
               cookieValues = this.split(cookieValues, splitSeparator);
               int cookieValueSize = cookieValues.length;
               Rule cookieValueRule = cookie.getValueRule();
               if (cookie.isMandatory()) {
                  mandatoryCookie.add(cookie.getName());
               }

               if (minOccurrence != -1 && minOccurrence > cookieValueSize) {
                  LOGGER.log(Level.SEVERE, "Cookie {0} has count less than minimum requirement", cookieName);
                  throw new APIValidationException(APIValidationErrorCode.COOKIE_MIN_OCCURRENCE_FAILED);
               }

               if (maxOccurrence != -1 && maxOccurrence < cookieValueSize) {
                  LOGGER.log(Level.SEVERE, "Cookie {0} has count more than maximum requirement", cookieName);
                  throw new APIValidationException(APIValidationErrorCode.COOKIE_MAX_OCCURRENCE_FAILED);
               }

               for (String cookieValue : cookieValues) {
                  ValidationResult result;
                  try {
                     result = Validator.validate(cookieValueRule, cookieValue);
                  } catch (ParseException var19) {
                     LOGGER.log(
                        Level.SEVERE,
                        "Cookie parsing failed. Http API : {0}, Method : {1}, Remote IP : {2}, Cookie : {3}",
                        new Object[]{
                           this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), cookieName
                        }
                     );
                     throw new APIParseException(ParseErrorCode.REQUEST_COOKIE_PARSING_FAILED, var19);
                  } catch (ValidationException var20) {
                     LOGGER.log(
                        Level.SEVERE,
                        "Cookie validation failed. Http API : {0}, Method : {1}, Remote IP : {2}, Cookie : {3}",
                        new Object[]{
                           this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), cookieName
                        }
                     );
                     throw new APIValidationException(APIValidationErrorCode.INVALID_HTTP_API_COOKIE, var20);
                  }

                  if (!result.isMatched()) {
                     LOGGER.log(
                        Level.SEVERE,
                        "Invalid cookie. Http API : {0}, Method : {1}, Remote IP : {2}, Cookie : {3}",
                        new Object[]{
                           this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), cookieName
                        }
                     );
                     throw new APIValidationException(APIValidationErrorCode.INVALID_HTTP_API_COOKIE);
                  }

                  this.inputAPIDefinition.addValidatedCookie(cookieName, cookieValue);
               }
            } else {
               if (!this.agentProxy.isApiDiscoveryEnabled()) {
                  LOGGER.log(
                     Level.SEVERE,
                     "App Http API Cookie protection is not found. Http API : {0}, Method : {1}, Remote IP : {2}, Cookie : {3}",
                     new Object[]{this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), cookieName}
                  );
                  throw new APIValidationException(APIValidationErrorCode.HTTP_API_EXTRA_COOKIE);
               }

               try {
                  WAFAppHttpAPICookie learnedCookie;
                  if (this.agentProxy.isPIIDetectionEnabled()) {
                     learnedCookie = new WAFAppHttpAPICookie(cookieName, cookieEntry.getValue(), this.agentProxy.getPIIDetector().detectPIITypes(cookieValues));
                  } else {
                     learnedCookie = new WAFAppHttpAPICookie(cookieName, cookieEntry.getValue());
                  }

                  this.httpAPI.addLearnedAPICookieRule(learnedCookie);
                  this.httpAPI.setLastDiscoveredTime(System.currentTimeMillis());
               } catch (PIIException | RuleException var21) {
                  LOGGER.log(
                     Level.SEVERE,
                     "App Http API Cookie discovery failed. Http API : {0}, Method : {1}, Remote IP : {2}, Cookie : {3}",
                     new Object[]{this.inputAPIDefinition.getPath(), this.inputAPIDefinition.getMethod(), this.inputAPIDefinition.getRemoteAddr(), cookieName}
                  );
                  throw new APIValidationException(APIValidationErrorCode.API_DISCOVERY_FAILED, var21);
               }
            }
         }
      }

      if (!this.agentProxy.isApiDiscoveryEnabled()
         && this.httpAPI.getCookieMapRule() != null
         && this.httpAPI.getMandatoryCookies() != null
         && !mandatoryCookie.equals(this.httpAPI.getMandatoryCookies())) {
         LOGGER.log(Level.SEVERE, "Mandatory cookieis missing in the request");
         throw new APIValidationException(APIValidationErrorCode.MISSING_MANDATORY_COOKIE);
      }
   }
}
