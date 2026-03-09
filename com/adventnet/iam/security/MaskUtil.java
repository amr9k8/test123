package com.adventnet.iam.security;

import com.zoho.waf.pii.PIIConstants.JsonKeys;
import com.zoho.waf.util.StringUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class MaskUtil {
   private static final Logger LOGGER = Logger.getLogger(MaskUtil.class.getName());
   private static final String MASKED_VALUE = "*****";
   private static final String LOG_CUSTOM_FIELDS = "_custom_fields";

   static void maskSensitiveValues(
      HttpServletRequest request, HttpServletResponse response, SecurityRequestWrapper securedRequest, SecurityFilterProperties filterConfig
   ) {
      SecurityLogRequestWrapper logReq = (SecurityLogRequestWrapper)SecurityUtil.getCurrentLogRequest();
      if (logReq != null) {
         logReq.addSecretParameters(ZSecConstants.WAF_ENCRYPTION_MULTIPART_PARAMS);
         ActionRule actionRule = null;
         if (securedRequest != null && securedRequest.getURLActionRule() != null) {
            actionRule = securedRequest.getURLActionRule();
            setActionRuleToLogRequest(logReq, actionRule);
            if (!securedRequest.paramValidationCompleted || actionRule.hasJSONSecretParam || SecurityFilterProperties.getPiiDetector() != null) {
               Enumeration<String> requestParams = securedRequest.getParameterNames();
               if (requestParams.hasMoreElements()) {
                  List<String> configuredSecretParamList = new ArrayList<>();
                  configuredSecretParamList.addAll(actionRule.getSecretParameters());
                  configuredSecretParamList.addAll(SecurityRequestWrapper.getDefaultSecretParameters());
                  boolean partialMaskingEnabled = actionRule.getPartialMaskingParamRules() != null;
                  boolean extraParamRuleExist = SecurityUtil.getExtraParameterRule(securedRequest, actionRule) != null;

                  while (requestParams.hasMoreElements()) {
                     String requestParam = requestParams.nextElement();
                     if (!logReq.isSecretParameter(requestParam) && !logReq.isExtraParameter(requestParam)) {
                        boolean valueMasked = false;
                        if (!securedRequest.getValidatedParameters().contains(requestParam)) {
                           if (isSecretParam(requestParam, configuredSecretParamList, actionRule, filterConfig)) {
                              logReq.addSecretParameter(requestParam);
                              valueMasked = true;
                           } else if (!partialMaskingEnabled) {
                              if (!securedRequest.isDefaultParam(requestParam) && actionRule.getParameterRule(requestParam) == null) {
                                 if (!extraParamRuleExist && actionRule.isIgnoreExtraParam()) {
                                    if (filterConfig.isIgnoreExtraParamMaskingEnabled()) {
                                       logReq.addIgnoredExtraParameter(requestParam);
                                    }
                                 } else if (filterConfig.isExtraParamMaskingEnabled()) {
                                    logReq.addExtraParameter(requestParam);
                                 }
                              }
                           } else if (!checkAndSetCSRFMaskedValueToLogRequest(filterConfig, requestParam, request.getParameter(requestParam))) {
                              ParameterRule paramRule = actionRule.getPartialMaskingParamRule(requestParam);
                              if (paramRule != null) {
                                 List<String> maskedValues = new ArrayList<>();

                                 for (String value : securedRequest.getParameterValuesForLogging(requestParam)) {
                                    maskedValues.add(getPartiallyMaskedValue(value, paramRule));
                                 }

                                 logReq.addPartiallyMaskedParameter(requestParam, maskedValues);
                                 valueMasked = true;
                              }
                           }
                        }

                        if (!valueMasked) {
                           handleJSONParameter(securedRequest, requestParam, actionRule, logReq);
                        }
                     }
                  }
               }
            }

            if (filterConfig.isInputStreamLogEnabled()) {
               handleInputStream(logReq, securedRequest, actionRule);
            }
         } else if (filterConfig.maskAllParamValuesOnError()) {
            logReq.maskAllParamValues = true;
         } else {
            List<String> globalSecretParams = filterConfig.getSecretRequestParamsFromProperty();
            List<String> defaultSecretParams = SecurityRequestWrapper.getDefaultSecretParameters();
            boolean globalSecretConfigExist = globalSecretParams != null;
            if (globalSecretConfigExist || defaultSecretParams.size() > 0) {
               Enumeration<String> requestParams = request.getParameterNames();

               while (requestParams.hasMoreElements()) {
                  String paramName = requestParams.nextElement();
                  if (!checkAndSetCSRFMaskedValueToLogRequest(filterConfig, paramName, request.getParameter(paramName))
                        && globalSecretConfigExist
                        && globalSecretParams.contains(StringUtil.toLowerCase(paramName))
                     || defaultSecretParams.contains(paramName)) {
                     logReq.addSecretParameter(paramName);
                  }
               }
            }
         }

         maskSecretHeaders(logReq, request, filterConfig, actionRule);
         SecurityLogResponseWrapper logResponse = new SecurityLogResponseWrapper(response);
         if (filterConfig.getSecretResponseHeadersFromProperty() != null) {
            for (String resHeaderName : response.getHeaderNames()) {
               if (resHeaderName != null && filterConfig.getSecretResponseHeadersFromProperty().contains(StringUtil.toLowerCase(resHeaderName))) {
                  logResponse.addSecretHeader(resHeaderName);
               }
            }
         }

         logReq.setAttribute("ZSEC_LOG_RESPONSE_COOKIES", logResponse.cookiesList);
         request.setAttribute(SecurityLogRequestWrapper.class.getName(), logReq);
         request.setAttribute(SecurityLogResponseWrapper.class.getName(), logResponse);
      }

      Map<String, Object> customFieldsMap = request.getAttribute("_custom_fields") != null ? (HashMap)request.getAttribute("_custom_fields") : new HashMap<>();
      customFieldsMap.put("_c_zsec_browser_session_id", SecurityUtil.getBrowserSessionID(request));
      request.setAttribute("_custom_fields", customFieldsMap);
   }

   private static void maskSecretHeaders(
      SecurityLogRequestWrapper logReq, HttpServletRequest request, SecurityFilterProperties filterConfig, ActionRule actionRule
   ) {
      new ArrayList();
      List<String> configuredSecretHeaders = new ArrayList<>();
      configuredSecretHeaders.addAll(filterConfig.getInternalSecretRequestHeaders());
      if (SecurityFilterProperties.RequestHeaderValidationMode.DISABLE != filterConfig.getReqHeaderValidationMode()) {
         if (actionRule != null) {
            configuredSecretHeaders.addAll(actionRule.getSecretRequestHeaders());
         }

         configuredSecretHeaders.addAll(filterConfig.getDefaultSecretRequestHeaders());
      }

      for (String secretHeader : filterConfig.getSecretRequestHeadersFromProperty()) {
         if (!configuredSecretHeaders.contains(secretHeader)) {
            configuredSecretHeaders.add(secretHeader);
         }
      }

      for (String headerName : configuredSecretHeaders) {
         if (logReq.isHeaderExist(headerName)) {
            logReq.addSecretHeader(headerName);
         }
      }

      for (ParameterRule headerRule : filterConfig.getPartialMaskingInternalReqHeaderRules()) {
         if (logReq.isHeaderExist(headerRule.getParamName())) {
            logReq.addSecretHeader(headerRule.getParamName(), getPartiallyMaskedHeaderValues(request, headerRule));
         }
      }

      if (actionRule != null && actionRule.getPartialMaskingRequestHeaderRules() != null) {
         for (ParameterRule headerRulex : actionRule.getPartialMaskingRequestHeaderRules().values()) {
            if (logReq.isHeaderExist(headerRulex.getParamName())) {
               logReq.addSecretHeader(headerRulex.getParamName(), getPartiallyMaskedHeaderValues(request, headerRulex));
            }
         }
      }
   }

   private static List<String> getPartiallyMaskedHeaderValues(HttpServletRequest request, ParameterRule headerRule) {
      List<String> maskedValues = new ArrayList<>();
      Enumeration<String> headerValues = request.getHeaders(headerRule.getParamName());

      while (headerValues.hasMoreElements()) {
         String headerValue = headerValues.nextElement();
         maskedValues.add(getPartiallyMaskedValue(headerValue, headerRule));
      }

      return maskedValues;
   }

   private static boolean isSecretParam(
      String requestParam, List<String> configuredSecretParamList, ActionRule actionRule, SecurityFilterProperties filterConfig
   ) {
      if (!SecurityUtil.isOperationParamOrHipDigestParam(requestParam, actionRule)) {
         if (configuredSecretParamList.contains(requestParam)) {
            return true;
         }

         if (filterConfig.getSecretRequestParamsFromProperty().contains(StringUtil.toLowerCase(requestParam))) {
            return true;
         }

         if (!actionRule.getSecretParamNameRegexRules().isEmpty()
            && !SecurityRequestWrapper.getDefaultParameters().containsKey(requestParam)
            && !actionRule.getParamRuleMap().containsKey(requestParam)) {
            for (ParameterRule paramRule : actionRule.getSecretParamNameRegexRules()) {
               if (paramRule.getParamNameRegex().matcher(requestParam).matches()) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private static void handleJSONParameter(SecurityRequestWrapper securedRequest, String requestParam, ActionRule actionRule, SecurityLogRequestWrapper logReq) {
      if (actionRule != null && (actionRule.hasJSONSecretParam || SecurityFilterProperties.getPiiDetector() != null)) {
         ParameterRule paramRule = actionRule.getParameterRule(requestParam);
         if (paramRule == null) {
            ParameterRule paramOrStreamRule = actionRule.getParamOrStreamRule();
            paramRule = paramOrStreamRule != null && requestParam.equals(paramOrStreamRule.getParamName()) ? paramOrStreamRule : null;
         }

         if (paramRule != null && JSONTemplateRule.isTemplateDefinedJSONType(paramRule)) {
            String[] paramValues = securedRequest.getParameterValuesForLogging(requestParam);
            if (paramValues != null) {
               List<String> maskedValues = new ArrayList<>(paramValues.length);

               for (int i = 0; i < paramValues.length; i++) {
                  maskedValues.add(getMaskedJSONValue(paramValues[i], paramRule).toString());
               }

               logReq.addJSONParamValues(requestParam, maskedValues);
            }
         } else {
            logReq.addPiiParams(requestParam);
         }
      }
   }

   private static void handleInputStream(SecurityLogRequestWrapper logReq, SecurityRequestWrapper securedRequest, ActionRule actionRule) {
      ParameterRule inputStreamRule = actionRule.getInputStreamRule();
      inputStreamRule = inputStreamRule == null ? actionRule.getParamOrStreamRule() : inputStreamRule;
      if (inputStreamRule != null) {
         String inputStreamVal = securedRequest.getOriginalInputStreamContent();
         if (inputStreamVal != null) {
            if (inputStreamRule.isSecret()) {
               inputStreamVal = "*****";
            } else if (actionRule.hasJSONSecretParam && JSONTemplateRule.isTemplateDefinedJSONType(inputStreamRule)) {
               inputStreamVal = getMaskedJSONValue(inputStreamVal, inputStreamRule).toString();
            } else {
               try {
                  inputStreamVal = SecurityFilterProperties.getPiiDetector() != null
                     ? SecurityFilterProperties.getPiiDetector().detect(inputStreamVal).getString(JsonKeys.MASKED_DATA.value())
                     : inputStreamVal;
               } catch (Exception var6) {
                  LOGGER.log(Level.WARNING, "Error occurred while PII Detection in masking InputStream", (Throwable)var6);
               }
            }

            logReq.setAttribute("ACCESSLOG_STREAM_CONTENT", inputStreamVal);
         }
      }
   }

   private static Object getMaskedJSONValue(String value, ParameterRule paramRule) {
      try {
         String dataType = paramRule.getDataType();
         if ("JSONObject|JSONArray".equals(dataType)) {
            dataType = value.trim().startsWith("{") ? "JSONObject" : "JSONArray";
         }

         return "JSONObject".equals(dataType)
            ? maskJSONObject(SecurityFilterProperties.getJsonLibrary().desJSONObject(value), new JSONObject(), paramRule)
            : maskJSONArray(SecurityFilterProperties.getJsonLibrary().desJSONArray(value), new JSONArray(), paramRule);
      } catch (Exception var3) {
         LOGGER.log(Level.FINE, "Error occurred while masking sensitive values in JSON", (Throwable)var3);
         return value;
      }
   }

   private static Object maskJSONObject(JSONObject requestObject, JSONObject resultObject, ParameterRule paramRule) throws JSONException {
      if (requestObject.length() != 0) {
         HttpServletRequest request = SecurityUtil.getCurrentRequest();
         SecurityFilterProperties filterProps = SecurityFilterProperties.getInstance(request);
         List<String> globalSecretParams = filterProps.getSecretRequestParamsFromProperty();
         JSONTemplateRule templateRule = JSONTemplateRule.resolveTemplateSelection(request, requestObject, paramRule);
         SecurityLogRequestWrapper logreq = (SecurityLogRequestWrapper)SecurityUtil.getCurrentLogRequest();
         List<String> extraKeysToMask = logreq.getExtraJSONKeys(templateRule.getName());
         List<String> ignoredKeysToMask = logreq.getIgnoredExtraJSONKeys(templateRule.getName());
         if (templateRule != null) {
            List<String> jsonSecretParamNamesInRegex = templateRule.getListOfJSONSecretParamNamesInRegex();
            List<String> jsonSecretParamNamesInNonRegex = templateRule.getListOfJSONSecretParamNamesInNonRegex();
            Iterator iterator = requestObject.keys();

            while (iterator.hasNext()) {
               String keyName = iterator.next().toString();
               Object keyValue = requestObject.get(keyName);
               if (!globalSecretParams.contains(StringUtil.toLowerCase(keyName))
                  && (extraKeysToMask == null || !extraKeysToMask.contains(keyName))
                  && (ignoredKeysToMask == null || !ignoredKeysToMask.contains(keyName))) {
                  if (!jsonSecretParamNamesInNonRegex.contains(keyName)
                     && (
                        jsonSecretParamNamesInRegex.isEmpty()
                           || !isKeyNameMatchedWithRegex(keyName, jsonSecretParamNamesInRegex, filterProps)
                           || templateRule.getKeyValueRule().containsKey(keyName)
                     )) {
                     if (!(keyValue instanceof JSONObject) && !(keyValue instanceof JSONArray)) {
                        resultObject.put(keyName, detectPIICotent(keyValue));
                     } else {
                        ParameterRule innerKeyRule = templateRule.getParameterRule(keyName);
                        if (innerKeyRule != null) {
                           resultObject.put(keyName, getKeyValue(keyValue.toString(), innerKeyRule));
                        } else {
                           resultObject.put(keyName, detectPIICotent(keyValue));
                        }
                     }
                  } else {
                     ParameterRule keyRule = templateRule.getParameterRule(keyName);
                     if (keyRule.isMaskingRequired()) {
                        resultObject.put(keyName, "*****");
                     } else if (keyRule.isMaskingRequiredPartially()) {
                        resultObject.put(keyName, getPartiallyMaskedValue(keyValue.toString(), keyRule));
                     }
                  }
               } else {
                  resultObject.put(keyName, "*****");
               }
            }
         }
      }

      return resultObject;
   }

   private static Object detectPIICotent(Object keyValue) {
      try {
         return SecurityFilterProperties.getPiiDetector() != null
            ? SecurityFilterProperties.getPiiDetector().detect(keyValue.toString()).getString(JsonKeys.MASKED_DATA.value())
            : keyValue;
      } catch (Exception var2) {
         LOGGER.log(Level.WARNING, "Error occurred while PII Detection in masking JSONObject", (Throwable)var2);
         return keyValue;
      }
   }

   private static Object maskJSONArray(JSONArray requestJSONArray, JSONArray resultJSONArray, ParameterRule paramRule) throws JSONException {
      JSONTemplateRule templateRule = JSONTemplateRule.getKeyRule(paramRule.getJSONTemplate());
      String dynamicKey = paramRule.getTemplateParam();
      Object jsonArrayElement = null;

      for (int i = 0; i < requestJSONArray.length(); i++) {
         jsonArrayElement = requestJSONArray.get(i);
         if (dynamicKey == null || !(jsonArrayElement instanceof JSONObject) || !((JSONObject)jsonArrayElement).has(dynamicKey) && templateRule != null) {
            if (templateRule != null) {
               ParameterRule valueRule = templateRule.getJSONArrayRule();
               if (valueRule == null) {
                  valueRule = templateRule.getJSONArrayIndexRule(i);
               }

               if (valueRule != null) {
                  resultJSONArray.put(getKeyValue(jsonArrayElement.toString(), valueRule));
               } else if (requestJSONArray.get(i) instanceof JSONObject) {
                  resultJSONArray.put(maskJSONObject((JSONObject)jsonArrayElement, new JSONObject(), paramRule));
               } else {
                  resultJSONArray.put(jsonArrayElement.toString());
               }
            }
         } else {
            resultJSONArray.put(maskJSONObject((JSONObject)jsonArrayElement, new JSONObject(), paramRule));
         }
      }

      return resultJSONArray;
   }

   private static Object getKeyValue(String value, ParameterRule keyRule) {
      if (keyRule.isMaskingRequired()) {
         return "*****";
      } else if (keyRule.isMaskingRequiredPartially()) {
         return getPartiallyMaskedValue(value, keyRule);
      } else {
         return JSONTemplateRule.isTemplateDefinedJSONType(keyRule) ? getMaskedJSONValue(value, keyRule) : value;
      }
   }

   private static boolean isKeyNameMatchedWithRegex(String keyName, List<String> jsonSecretParamNamesInRegex, SecurityFilterProperties filterProps) {
      for (String paramNameRegex : jsonSecretParamNamesInRegex) {
         Pattern paramNameRegexPattern = filterProps.getRegexPattern(paramNameRegex);
         if (paramNameRegexPattern != null && paramNameRegexPattern.matcher(keyName).matches()) {
            return true;
         }
      }

      return false;
   }

   private static void setActionRuleToLogRequest(SecurityLogRequestWrapper logReq, ActionRule actionRule) {
      logReq.setAttribute("path", actionRule.getPath());
      logReq.setAttribute("method", actionRule.getMethod());
      logReq.setAttribute("operation-param", actionRule.getOperationParam());
      logReq.setAttribute("operation-value", actionRule.getOperationValue());
   }

   static String getPartiallyMaskedValue(String paramValue, ParameterRule paramRule) {
      return getPartiallyMaskedValue(paramValue, paramRule.getPreserveCharPrefix(), paramRule.getPreserveCharSuffix(), paramRule.getPreserveCharLimit());
   }

   static String getPartiallyMaskedValue(String paramValue, int prefix, int suffix) {
      return getPartiallyMaskedValue(paramValue, prefix, suffix, 10);
   }

   private static String getPartiallyMaskedValue(String paramValue, int prefix, int suffix, int charLimitInPercent) {
      int totalCharsToBeShown = prefix + suffix;
      return totalCharsToBeShown <= charLimitInPercent * paramValue.length() / 100
         ? paramValue.substring(0, prefix) + "***" + paramValue.substring(paramValue.length() - suffix)
         : "*****";
   }

   static boolean checkAndSetCSRFMaskedValueToLogRequest(SecurityFilterProperties filterConfig, String paramName, String paramValue) {
      if (paramName.equals(filterConfig.getCSRFParamName())) {
         SecurityLogRequestWrapper logReq = (SecurityLogRequestWrapper)SecurityUtil.getCurrentLogRequest();
         logReq.addPartiallyMaskedParameter(filterConfig.getCSRFParamName(), Arrays.asList(getCSRFMaskedValue(paramValue)));
         return true;
      } else {
         return false;
      }
   }

   static String getCSRFMaskedValue(String csrfValue) {
      return SecurityUtil.isValid(csrfValue) && csrfValue.length() > 5 ? "***" + csrfValue.substring(csrfValue.length() - 5) : csrfValue;
   }

   static boolean isSecretComponent(String paramName, SecurityFilterProperties filterConfig, ParameterRule rule) {
      if (filterConfig.isSecretParamLoggingMasked()) {
         if (rule.isMaskingEnabled()) {
            return true;
         }

         if (rule.ruleName == "param") {
            HttpServletRequest logRequest = SecurityUtil.getCurrentLogRequest();
            return logRequest != null && ((SecurityLogRequestWrapper)logRequest).isSecretParameter(paramName);
         }

         if (filterConfig.isRequestHeaderValidationEnabled() && rule.ruleName == "header") {
            return filterConfig.getSecretRequestHeadersFromProperty().contains(paramName);
         }
      }

      return false;
   }

   public static String getMaskedUrl(String urlString) {
      int index = -1;
      if (urlString != null && (index = urlString.indexOf("?")) != -1) {
         String queryStringStrippedUrl = urlString.substring(0, index + 1);
         return queryStringStrippedUrl + "****";
      } else {
         return urlString;
      }
   }

   public static String getPartiallyMaskedValue(String value) {
      return SecurityUtil.isValid(value) && value.length() > 5 ? "***" + value.substring(value.length() - 5) : value;
   }
}
