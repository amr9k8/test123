package com.adventnet.iam.security;

import com.zoho.waf.pii.PIIConstants.JsonKeys;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;

public class SecurityLogRequestWrapper extends HttpServletRequestWrapper {
   private static final Logger LOGGER = Logger.getLogger(SecurityLogRequestWrapper.class.getName());
   boolean maskAllParamValues = false;
   private List<String> secretParamNames = new ArrayList<>();
   private List<String> piiParamNames = new ArrayList<>();
   private Map<String, List<String>> secretParamValuesMap;
   private List<String> secretHeaderNames = new ArrayList<>();
   private Map<String, List<String>> secretHeaderValuesMap;
   private List<String> extraParamList = new ArrayList<>();
   private List<String> ignoredExtraParamList;
   private Map<String, List<String>> extraJSONKeys = new HashMap<>();
   private Map<String, List<String>> ignoredExtraJSONKeys = new HashMap<>();

   public SecurityLogRequestWrapper(HttpServletRequest request) {
      super(request);
   }

   public String getParameter(String paramName) {
      String[] paramValues = this.getParameterValues(paramName);
      return paramValues != null ? paramValues[0] : null;
   }

   public Enumeration<String> getParameterNames() {
      SecurityRequestWrapper securedRequest = (SecurityRequestWrapper)this.getAttribute(SecurityRequestWrapper.class.getName());
      return securedRequest != null ? securedRequest.getParameterNames() : super.getParameterNames();
   }

   public String[] getParameterValues(String paramName) {
      SecurityRequestWrapper securedRequest = (SecurityRequestWrapper)this.getAttribute(SecurityRequestWrapper.class.getName());
      String[] values = securedRequest != null ? securedRequest.getParameterValuesForLogging(paramName) : super.getParameterValues(paramName);
      return this.getMaskedParameterValues(paramName, values);
   }

   private String[] getMaskedParameterValues(String paramName, String[] values) {
      if (values != null) {
         if (this.maskAllParamValues
            || this.secretParamNames.contains(paramName)
            || this.extraParamList.contains(paramName)
            || this.isIgnoredExtraParameter(paramName)) {
            return this.constructMultipleMaskedValues(values);
         }

         if (this.secretParamValuesMap != null && this.secretParamValuesMap.containsKey(paramName)) {
            return this.secretParamValuesMap.get(paramName).toArray(new String[0]);
         }

         if (!this.maskAllParamValues) {
            this.maskUsingPiiDetector(values, paramName);
         }
      }

      return values;
   }

   public void maskUsingPiiDetector(String[] values, String paramName) {
      if (SecurityFilterProperties.getPiiDetector() != null && !this.secretParamNames.contains(paramName) && this.piiParamNames.contains(paramName)) {
         for (int i = 0; i < values.length; i++) {
            try {
               values[i] = SecurityFilterProperties.getPiiDetector().detect(values[i]).getString(JsonKeys.MASKED_DATA.value());
            } catch (Exception var5) {
               LOGGER.log(Level.WARNING, "Error occurred while PII Detection in masking the param values", (Throwable)var5);
            }
         }
      }
   }

   public Map<String, String[]> getParameterMap() {
      Enumeration<String> paramNames = this.getParameterNames();
      if (paramNames == null) {
         return new HashMap<>();
      } else {
         Map<String, String[]> map = new HashMap<>(super.getParameterMap().size());
         SecurityRequestWrapper securedRequest = (SecurityRequestWrapper)this.getAttribute(SecurityRequestWrapper.class.getName());
         boolean isSecuredRequest = securedRequest != null;

         while (paramNames.hasMoreElements()) {
            String paramName = paramNames.nextElement();
            String[] paramValues = isSecuredRequest ? securedRequest.getParameterValuesForLogging(paramName) : super.getParameterValues(paramName);
            map.put(paramName, this.getMaskedParameterValues(paramName, paramValues));
         }

         return map;
      }
   }

   public String getHeader(String headerName) {
      if (this.secretHeaderNames.contains(headerName)) {
         return "*****";
      } else {
         return this.secretHeaderValuesMap != null && this.secretHeaderValuesMap.containsKey(headerName)
            ? this.secretHeaderValuesMap.get(headerName).get(0)
            : super.getHeader(headerName);
      }
   }

   public Enumeration<String> getHeaders(String headerName) {
      if (this.secretHeaderNames.contains(headerName)) {
         List<String> headerValues = new ArrayList<>();
         headerValues.add("*****");
         return Collections.enumeration(headerValues);
      } else {
         return this.secretHeaderValuesMap != null && this.secretHeaderValuesMap.containsKey(headerName)
            ? Collections.enumeration(this.secretHeaderValuesMap.get(headerName))
            : super.getHeaders(headerName);
      }
   }

   private String[] constructMultipleMaskedValues(String[] values) {
      String[] maskedValues = new String[values.length];

      for (int i = 0; i < values.length; i++) {
         String value = "*****";
         maskedValues[i] = value;
      }

      return maskedValues;
   }

   void addJSONParamValues(String requestParam, List<String> maskedValues) {
      if (this.secretParamValuesMap == null) {
         this.secretParamValuesMap = new HashMap<>();
      }

      this.secretParamValuesMap.put(requestParam, maskedValues);
   }

   boolean isHeaderExist(String headerName) {
      return super.getHeader(headerName) != null;
   }

   public void addPiiParams(String requestParam) {
      this.piiParamNames.add(requestParam);
   }

   void addPartiallyMaskedParameter(String param, List<String> values) {
      if (this.secretParamValuesMap == null) {
         this.secretParamValuesMap = new HashMap<>();
      }

      this.secretParamValuesMap.put(param, values);
   }

   List<String> getPartiallyMaskedParameter(String param) {
      return this.secretParamValuesMap.get(param);
   }

   public boolean isSecretParameter(String paramName) {
      return this.secretParamNames.contains(paramName) || this.secretParamValuesMap != null && this.secretParamValuesMap.containsKey(paramName);
   }

   void addSecretParameter(String paramName) {
      this.secretParamNames.add(paramName);
   }

   void addSecretParameters(List<String> paramNames) {
      this.secretParamNames.addAll(paramNames);
   }

   public void addSecretHeader(String headerName) {
      this.secretHeaderNames.add(headerName);
   }

   public void addSecretHeader(String headerName, List<String> headerValues) {
      if (this.secretHeaderValuesMap == null) {
         this.secretHeaderValuesMap = new HashMap<>();
      }

      this.secretHeaderValuesMap.put(headerName, headerValues);
   }

   void addExtraParameter(String paramName) {
      this.extraParamList.add(paramName);
   }

   boolean isExtraParameter(String paramName) {
      return this.extraParamList.contains(paramName);
   }

   void addIgnoredExtraParameters(List<String> unvalidatedExtraParams) {
      if (this.ignoredExtraParamList == null) {
         this.ignoredExtraParamList = new ArrayList<>();
      }

      this.ignoredExtraParamList = unvalidatedExtraParams;
   }

   void addIgnoredExtraParameter(String paramName) {
      if (this.ignoredExtraParamList == null) {
         this.ignoredExtraParamList = new ArrayList<>();
      }

      this.ignoredExtraParamList.add(paramName);
   }

   boolean isIgnoredExtraParameter(String paramName) {
      return this.ignoredExtraParamList != null && this.ignoredExtraParamList.contains(paramName);
   }

   List<String> getExtraJSONKeys(String templatename) {
      return this.extraJSONKeys.get(templatename);
   }

   List<String> getIgnoredExtraJSONKeys(String templatename) {
      return this.ignoredExtraJSONKeys.get(templatename);
   }

   void setExtraJSONKeys(String templateName, List<String> extraKeys) {
      this.extraJSONKeys.put(templateName, new ArrayList<>(extraKeys));
   }

   void setIgnoredExtraJSONKeys(String templateName, List<String> ignoredExtraKeys) {
      this.ignoredExtraJSONKeys.put(templateName, new ArrayList<>(ignoredExtraKeys));
   }
}
