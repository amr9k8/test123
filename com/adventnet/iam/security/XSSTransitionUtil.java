package com.adventnet.iam.security;

import java.io.IOException;
import org.json.JSONException;

public class XSSTransitionUtil {
   private static final ThreadLocal<String> XSSVALIDATION_TRANSITION = new ThreadLocal<>();

   public static String filterXSS(String parameterName, String xssPatternName) throws JSONException, IOException {
      SecurityRequestWrapper request = (SecurityRequestWrapper)SecurityUtil.getCurrentRequest();
      String parameterValue = null;
      if ("zoho-inputstream".equals(parameterName)) {
         parameterValue = request.getOriginalInputStreamContent();
      } else {
         String[] paramValues = request.getParameterValuesForLogging(parameterName);
         if (paramValues != null) {
            parameterValue = paramValues[0];
         }
      }

      if (parameterValue == null) {
         return null;
      } else {
         ParameterRule paramRule = request.getParameterRule(parameterName);
         if (paramRule != null && JSONTemplateRule.isTemplateDefinedJSONType(paramRule)) {
            String dataType = paramRule.getDataType();
            setXssvalidationTransition(xssPatternName);
            Object resultObject = null;
            if ("JSONObject|JSONArray".equals(dataType)) {
               dataType = parameterValue.trim().startsWith("{") ? "JSONObject" : "JSONArray";
            }

            if ("JSONObject".equals(dataType)) {
               resultObject = JSONTemplateRule.validateJSONObject(parameterValue, paramRule);
            } else {
               resultObject = JSONTemplateRule.validateJSONArray(parameterValue, paramRule);
            }

            XSSVALIDATION_TRANSITION.remove();
            return resultObject.toString();
         } else {
            return SecurityUtil.filterXSS(request, parameterValue, xssPatternName);
         }
      }
   }

   static ThreadLocal<String> getXssvalidationTransition() {
      return XSSVALIDATION_TRANSITION;
   }

   static void setXssvalidationTransition(String xssValidation) {
      XSSVALIDATION_TRANSITION.set(xssValidation);
   }
}
