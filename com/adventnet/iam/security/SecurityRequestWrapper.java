package com.adventnet.iam.security;

import com.adventnet.iam.security.component.info.HeaderInfo;
import com.zoho.security.ProxyInfo;
import com.zoho.security.eventfw.EventCallerInferrer;
import com.zoho.security.eventfw.EventDataProcessor;
import com.zoho.security.eventfw.ExecutionTimer;
import com.zoho.security.eventfw.config.EventFWConstants.TYPE;
import com.zoho.security.eventfw.pojos.log.ZSEC_ACCESS_DECRYPTPARAM_VIA_GETPARAMETER;
import com.zoho.security.eventfw.pojos.log.ZSEC_INVALID_DISPATCHER_URI;
import com.zoho.security.eventfw.pojos.log.ZSEC_PERFORMANCE_ANOMALY;
import com.zoho.security.eventfw.pojos.log.ZSEC_SERVLET_STD_ATTRIBUTE_MISUSE;
import com.zoho.security.eventfw.pojos.log.ZSEC_UNVALIDATED_BODY;
import com.zoho.security.eventfw.pojos.log.ZSEC_UNVALIDATED_PARAM;
import com.zoho.security.eventfw.type.EventProcessor;
import com.zoho.security.validator.url.ZSecURL;
import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.http.HttpAPIAccessTracker;
import com.zoho.waf.util.StringUtil;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.math.BigDecimal;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.Principal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.servlet.DispatcherType;
import javax.servlet.RequestDispatcher;
import javax.servlet.ServletInputStream;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletRequestWrapper;
import javax.servlet.http.Part;
import org.apache.commons.fileupload.FileItemIterator;
import org.apache.commons.fileupload.FileItemStream;
import org.apache.commons.fileupload.FileUploadException;
import org.apache.commons.fileupload.FileUploadBase.SizeLimitExceededException;
import org.apache.commons.fileupload.disk.DiskFileItemFactory;
import org.apache.commons.fileupload.servlet.ServletFileUpload;
import org.apache.commons.fileupload.util.Streams;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Element;

public class SecurityRequestWrapper extends HttpServletRequestWrapper {
   private static final Pattern DIGIT_PATTERN = Pattern.compile("[0-9]{0,5}");
   private String originalStreamContent = null;
   private byte[] originalStreamAsByteArray = null;
   private Map<String, ParamInfo> validatedParamValues = null;
   public static final String MULTIPART = "multipart/";
   private Map<String, ParamInfo> validatedParamValueObjects = null;
   private Map<String, List<HeaderInfo>> headerValues = null;
   private List<UploadedFileItem> multiPartValues = null;
   private Map<String, List<UploadedFilePart>> paramToPartsMap;
   protected HashMap<String, List<String>> multiPartPostParams = null;
   protected Map<String, List<String>> dynamicParsedParams = null;
   private List<UploadedFileItem> importedDataAsFileList = null;
   private ArrayList<String> validatedParams = null;
   private ArrayList<String> invalidParams = null;
   private ActionRule actionRule = null;
   private static Map<String, ParameterRule> defaultParams = new HashMap<>(10);
   private static List<String> defaultSecretParamsList = new ArrayList<>();
   private static final Logger logger = Logger.getLogger(SecurityRequestWrapper.class.getName());
   protected boolean locked = true;
   Principal principal = null;
   List roles = null;
   private String webContext = null;
   private boolean internalURL = false;
   private UserAgent userAgent = null;
   String orgUserId = "";
   private String queryString = null;
   protected String characterEncoding = null;
   private boolean isProxyRequest = false;
   private boolean isIntegrationRequest = false;
   private String validatedRequestPath = null;
   private List<String> unvalidatedExtraParams;
   boolean paramValidationCompleted = false;
   boolean enableSecretValueMasking = false;
   boolean disableParamInputValidationForTestingOE = false;
   boolean skipHeaderValidationAPIMode = false;
   boolean isMultipartRequest;
   boolean isAPIRequestValidation = false;
   private long uploadedFilesSizeInBytes = 0L;
   private int queryParamCounter = 0;
   private int extraParamCounter = 0;
   private int paramCounter = 0;
   private Map<String, Object> requestInfo = null;
   private String referer = null;
   private String cspNonce = null;
   private String method;
   boolean isAuthenticatedViaStatelessCookie = false;
   private ProxyInfo proxyInfo;
   boolean enableURINormalization = false;
   private String forwardedHost;
   private String normalizedRequestURI = null;
   private IAMSecurityException iamSecurityException;
   Set<String> secretParamsInQs = new HashSet<>();
   private boolean isThrottled;
   private URLRule urlRule = null;
   HashMap<String, List<String>> removedXSSElementsMap = null;
   private String userAgentString;
   private boolean discardRequest = false;
   Collection<Part> cachedPartsList;
   private UploadedFileItem streamContentAsFile;
   private String systemAuthenticatedServiceName = null;

   protected SecurityRequestWrapper(HttpServletRequest request) {
      super(request);
      this.characterEncoding = request.getCharacterEncoding();
      this.method = SecurityUtil.getRequestMethod(request);
      this.forwardedHost = SecurityUtil.getForwardedHost(request);
   }

   protected void init() {
      this.validatedParams = new ArrayList<>(super.getParameterMap().size());
      this.validatedParamValues = new HashMap<>(super.getParameterMap().size());
      this.validatedParamValueObjects = new HashMap<>(super.getParameterMap().size());
      this.headerValues = new HashMap<>();
      this.referer = this.getHeader("referer");
      this.webContext = SecurityUtil.getContextPath(this);
      this.validatedRequestPath = SecurityUtil.getRequestPath(this);
      this.isMultipartRequest = SecurityUtil.isMultipartRequest(this);
   }

   static SecurityRequestWrapper getRequestWrapperInstance(HttpServletRequest request) {
      SecurityRequestWrapper securedRequest = new SecurityRequestWrapper(request);
      securedRequest.init();
      return securedRequest;
   }

   static SecurityRequestBodyWrapper getRequestBodyWrapperInstance(HttpServletRequest request) {
      return new SecurityRequestBodyWrapper(request);
   }

   void addValidatedParameterValue(String paramName, String value, ParameterRule parameterRule) {
      this.addValidatedParameterValue(paramName, value, null, parameterRule);
   }

   void addValidatedParameterValue(String paramName, String value, String decryptedValue, ParameterRule parameterRule) {
      if (this.validatedParamValueObjects.containsKey(paramName)) {
         ParamInfo validateParamObj = this.validatedParamValueObjects.get(paramName);
         validateParamObj.updateValueList(value, decryptedValue);
         this.validatedParamValues.put(paramName, validateParamObj);
      } else {
         ParamInfo existingParamInfo = this.validatedParamValues.get(paramName);
         if (existingParamInfo == null) {
            existingParamInfo = new ParamInfo<>(
               paramName, value, decryptedValue, parameterRule, this.getSourceAndIncrementParamCounters(paramName, parameterRule, value)
            );
            this.validatedParamValues.put(paramName, existingParamInfo);
         } else {
            existingParamInfo.addParam(value, decryptedValue, this.getSourceAndIncrementParamCounters(paramName, parameterRule, value));
         }

         this.debugSensitiveParam(existingParamInfo);
      }
   }

   void addValidatedParameterValueObject(String paramName, Object value, Object decryptedValue, ParameterRule parameterRule) {
      ParamInfo existingParamInfo = this.validatedParamValueObjects.get(paramName);
      if (existingParamInfo == null) {
         existingParamInfo = new ParamInfo<>(
            paramName, value, decryptedValue, parameterRule, this.getSourceAndIncrementParamCounters(paramName, parameterRule, value)
         );
         this.validatedParamValueObjects.put(paramName, existingParamInfo);
      } else {
         existingParamInfo.addParam(value, decryptedValue, this.getSourceAndIncrementParamCounters(paramName, parameterRule, value));
      }

      this.debugSensitiveParam(existingParamInfo);
   }

   private void debugSensitiveParam(ParamInfo paramInfo) {
      if (!this.isAPIRequestValidation
         && this.actionRule != null
         && paramInfo.isSecret()
         && !this.actionRule.isInternal()
         && paramInfo.getSource().contains("QS")) {
         this.secretParamsInQs.add(paramInfo.getName());
      }
   }

   private String getSourceAndIncrementParamCounters(String paramName, ParameterRule parameterRule, Object value) {
      this.paramCounter++;
      if (parameterRule.isExtraParamRule()) {
         this.extraParamCounter++;
      }

      String queryStr = super.getQueryString();
      if (queryStr != null && queryStr.contains(paramName + "=") && queryStr.contains(value.toString())) {
         this.queryParamCounter++;
         return "QS";
      } else {
         return this.isMultipartRequest ? "MR" : "BY";
      }
   }

   protected static void addDefaultParameter(String paramName, ParameterRule rule) {
      if (rule.isSecret() && !defaultSecretParamsList.contains(paramName)) {
         defaultSecretParamsList.add(paramName);
      }

      defaultParams.put(paramName, rule);
   }

   public static Map<String, ParameterRule> getDefaultParameters() {
      return defaultParams;
   }

   boolean isDefaultParam(String paramName) {
      return defaultParams.containsKey(paramName);
   }

   static List<String> getDefaultSecretParameters() {
      return defaultSecretParamsList;
   }

   public void validateDefaultParameters() {
      for (Entry<String, ParameterRule> defaultParamRules : defaultParams.entrySet()) {
         String paramName = defaultParamRules.getKey();
         String paramValue = this.getParameterForValidation(paramName);
         if (paramValue != null) {
            ParameterRule rule = defaultParamRules.getValue();
            rule.validate(this);
         }
      }

      Map<String, ParameterRule> overrideAllowedDefaultParameters = SecurityFilterProperties.getInstance(this).getOverrideAllowedDefaultParameters();
      if (overrideAllowedDefaultParameters != null) {
         for (Entry<String, ParameterRule> defaultParamRule : overrideAllowedDefaultParameters.entrySet()) {
            String paramName = defaultParamRule.getKey();
            String paramValue = this.getParameterForValidation(paramName);
            if (paramValue != null) {
               ParameterRule rule = defaultParamRule.getValue();
               if (this.actionRule.getParamRuleMap().containsKey(paramName)) {
                  rule = this.actionRule.getParameterRule(paramName);
               }

               rule.validate(this);
            }
         }
      }
   }

   void validateQueryString() {
      this.getQueryString();
   }

   public String getQueryString() {
      if (!this.locked) {
         if (this.queryString == null) {
            this.queryString = this.getValidatedQueryString();
         }

         return this.queryString;
      } else {
         return null;
      }
   }

   public long getUploadedFilesSizeInBytes() {
      return this.uploadedFilesSizeInBytes;
   }

   protected void setUploadedFilesSizeInBytes(long uploadedFilesSizeInBytes) {
      this.uploadedFilesSizeInBytes = uploadedFilesSizeInBytes;
   }

   String getQueryStringForValidation() {
      return super.getQueryString();
   }

   String getOriginalQueryString() {
      return super.getQueryString();
   }

   private String getValidatedQueryString() {
      String originalQS = this.getOriginalQueryString();
      if (originalQS == null) {
         return null;
      } else if (originalQS.length() == 0) {
         return "";
      } else {
         Map<String, List<String>> validatedQueryParams = this.parse(originalQS);
         String validatedQS = this.constructQueryString(validatedQueryParams);
         return originalQS.equalsIgnoreCase(validatedQS) ? originalQS : validatedQS;
      }
   }

   private HashMap<String, List<String>> parse(String query) {
      LinkedHashMap<String, List<String>> queryParamMap = new LinkedHashMap<>();
      LinkedHashMap<String, Integer> queryParamValueCounter = new LinkedHashMap<>();
      String[] params = query.split("&");

      for (String param : params) {
         String[] paramNameValuePair = param.split("=", 2);
         String queryParamName = SecurityUtil.decode(paramNameValuePair[0], this.characterEncoding);
         String queryParamValue = "";
         if (paramNameValuePair.length > 1) {
            queryParamValue = SecurityUtil.decode(paramNameValuePair[1], this.characterEncoding);
         }

         if (queryParamName != null && queryParamValue != null) {
            this.addQueryParamValues(queryParamMap, queryParamValueCounter, queryParamName, queryParamValue);
         } else if (SecurityFilterProperties.getInstance(this).isBlockReqOnQuerystringDecodingFail()) {
            logger.log(
               Level.SEVERE,
               "Character decoding failed for query parameter. Param Name : {0} , Param Value : {1} ",
               new Object[]{paramNameValuePair[0], paramNameValuePair.length > 1 ? paramNameValuePair[1] : null}
            );
            throw new IAMSecurityException("CHARACTER_DECODING_FAILED");
         }
      }

      return queryParamMap;
   }

   private void addQueryParamValues(
      Map<String, List<String>> queryParamMap, Map<String, Integer> queryParamValueCounter, String queryParamName, String queryParamValue
   ) {
      if (!queryParamMap.containsKey(queryParamName)) {
         queryParamMap.put(queryParamName, new ArrayList<>());
         queryParamValueCounter.put(queryParamName, 0);
      }

      List<String> queryParamValues = queryParamMap.get(queryParamName);
      int queryParamValuesCount = queryParamValueCounter.get(queryParamName);
      if (SecurityUtil.isValid(queryParamValue)) {
         ParameterRule paramRule = this.getParameterRule(queryParamName);
         String[] validatedParamValues = null;
         if (this.actionRule != null && queryParamName.equals(this.actionRule.getOperationParam())) {
            validatedParamValues = this.getOperationParameterValues(queryParamName);
         } else {
            validatedParamValues = paramRule != null && paramRule.isDecryptionEnabled()
               ? super.getParameterValues(queryParamName)
               : this.getValidatedParameterValues(queryParamName);
         }

         if (validatedParamValues != null) {
            if (paramRule != null && paramRule.isSplitDefined()) {
               Pattern pattern = paramRule.getSplitPattern();
               Matcher matcher = pattern.matcher(queryParamValue);
               StringBuilder builder = new StringBuilder();

               int index;
               for (index = 0; matcher.find(); index = matcher.end()) {
                  builder.append(this.getValueByIndex(validatedParamValues, queryParamValuesCount));
                  builder.append(matcher.group());
                  queryParamValuesCount++;
               }

               if (queryParamValue.length() > index) {
                  builder.append(this.getValueByIndex(validatedParamValues, queryParamValuesCount));
                  queryParamValuesCount++;
               }

               queryParamValues.add(builder.toString());
            } else {
               queryParamValues.add(this.getValueByIndex(validatedParamValues, queryParamValuesCount));
               queryParamValuesCount++;
            }
         }
      } else {
         queryParamValues.add(queryParamValue);
         queryParamValuesCount++;
      }

      queryParamValueCounter.put(queryParamName, queryParamValuesCount);
   }

   private String[] getValidatedParameterValues(String paramName) {
      if (this.isUnvalidatedExtraParam(paramName)) {
         return null;
      } else if (this.locked && !this.isValidated(paramName)) {
         return null;
      } else {
         return this.validatedParamValues.containsKey(paramName)
            ? this.validatedParamValues.get(paramName).getValueListToArray()
            : super.getParameterValues(paramName);
      }
   }

   private String getValueByIndex(String[] validatedParamValues, int index) {
      return index < validatedParamValues.length ? validatedParamValues[index] : "";
   }

   private String constructQueryString(Map<String, List<String>> queryParams) {
      StringBuilder builder = new StringBuilder();

      for (Entry<String, List<String>> entry : queryParams.entrySet()) {
         String paramName = entry.getKey();
         paramName = SecurityUtil.encode(paramName, this.characterEncoding);
         if (paramName != null) {
            for (String paramValue : entry.getValue()) {
               if (builder.length() > 0) {
                  builder.append("&");
               }

               builder.append(paramName);
               if (!"".equals(paramValue)) {
                  paramValue = SecurityUtil.encode(paramValue, this.characterEncoding);
                  if (paramValue != null) {
                     builder.append("=");
                     builder.append(paramValue);
                  }
               }
            }
         }
      }

      return builder.toString();
   }

   boolean isCorsRequest() {
      String origin = this.getHeader("Origin");
      if (!SecurityUtil.isValid(origin)) {
         return false;
      } else if (SecurityFilterProperties.getInstance(this).isCORSCheckForBrowserExtensionReqDisabled() && this.hasExtensionScheme(origin)) {
         logger.log(Level.WARNING, "CORS check is disabled for request \"{0}\" from origin : \"{1}\" ", new Object[]{this.getRequestURI(), origin});
         return false;
      } else {
         String hostFromRequestURL = SecurityUtil.getDomainWithSchemeAndPort(this.getRequestURL().toString(), true, true);
         return !origin.trim().equals(hostFromRequestURL);
      }
   }

   boolean isCorsPreFlightRequest() {
      return SecurityFilterProperties.CORS_REQUEST_TYPE.PREFLIGHT == this.getAttribute("CORS_REQUEST_TYPE");
   }

   private boolean hasExtensionScheme(String origin) {
      try {
         URI uriObj = new URI(origin);
         return uriObj.getScheme() != null && uriObj.getScheme().contains("extension");
      } catch (URISyntaxException var3) {
         logger.log(Level.WARNING, var3.getMessage());
         return false;
      }
   }

   public String getParameter(String paramName) {
      if (this.isUnvalidatedExtraParam(paramName)) {
         if (this.actionRule != null && this.actionRule.isErrorPage()) {
            ActionRule requestActionRule = (ActionRule)this.getAttribute("RequestURLRule");
            if (requestActionRule != null) {
               ZSEC_UNVALIDATED_PARAM.pushErrRq(
                  (String)this.getAttribute("javax.servlet.error.request_uri"),
                  requestActionRule.getPrefix(),
                  requestActionRule.getPath(),
                  requestActionRule.getMethod(),
                  requestActionRule.getOperationValue(),
                  paramName,
                  this.getRequestURI(),
                  null
               );
            } else {
               ZSEC_UNVALIDATED_PARAM.pushErrRq(
                  (String)this.getAttribute("javax.servlet.error.request_uri"), null, null, null, null, paramName, this.getRequestURI(), null
               );
            }

            if (SecurityFilterProperties.getInstance(this).getErrorPageValidationMode() == SecurityFilterProperties.ErrorPageValidationMode.ENFORCEMENT) {
               throw new UnsupportedOperationException("Unsupported access for Parameter \"" + paramName + "\" not Configured in error-page marked url");
            }
         }

         return null;
      } else if (this.locked && !this.isValidated(paramName)) {
         return null;
      } else if (!this.validatedParamValues.containsKey(paramName)) {
         String superParam = super.getParameter(paramName);
         if (this.actionRule != null && this.actionRule.isErrorPage() && !this.isValidated(paramName)) {
            ActionRule requestActionRulex = (ActionRule)this.getAttribute("RequestURLRule");
            if (requestActionRulex != null) {
               ZSEC_UNVALIDATED_PARAM.pushErrRq(
                  (String)this.getAttribute("javax.servlet.error.request_uri"),
                  requestActionRulex.getPrefix(),
                  requestActionRulex.getPath(),
                  requestActionRulex.getMethod(),
                  requestActionRulex.getOperationValue(),
                  paramName,
                  this.getRequestURI(),
                  null
               );
            } else {
               ZSEC_UNVALIDATED_PARAM.pushErrRq(
                  (String)this.getAttribute("javax.servlet.error.request_uri"), null, null, null, null, paramName, this.getRequestURI(), null
               );
            }

            if (SecurityFilterProperties.getInstance(this).getErrorPageValidationMode() == SecurityFilterProperties.ErrorPageValidationMode.ENFORCEMENT) {
               throw new UnsupportedOperationException("Unsupported access for Unvalidated  Parameter :\"" + paramName + " \" in error-page marked url");
            }
         }

         return superParam;
      } else {
         if (this.getURLActionRule() != null) {
            if (this.isWebhookURLParam(paramName)) {
               return null;
            }

            ParameterRule paramRule = this.getURLActionRule().getParameterRule(paramName);
            if (paramRule != null) {
               if ("xml".equals(paramRule.getDataType())) {
                  logger.log(Level.WARNING, "Unsupported access for xml content. To access use getXMLParameter().");
                  throw new UnsupportedOperationException("Unsupported access for xml content. To access Use getXMLParameter().");
               }

               if ("url".equals(paramRule.getDataType())) {
                  logger.log(Level.WARNING, "Unsupported access for url object. To access use getURLObject(<paramName>) .");
                  throw new UnsupportedOperationException("Unsupported access for url content. To access Use getURLObject(<paramName>.");
               }

               if (paramRule.isDecryptionEnabled()) {
                  ZSEC_ACCESS_DECRYPTPARAM_VIA_GETPARAMETER.pushInfo(
                     this.getRequestURI(),
                     this.actionRule.getPrefix(),
                     this.actionRule.getPath(),
                     this.actionRule.getMethod(),
                     this.actionRule.getOperationValue(),
                     paramName,
                     null
                  );
               }

               if ((DispatcherType.FORWARD.equals(this.getDispatcherType()) || DispatcherType.INCLUDE.equals(this.getDispatcherType()))
                  && this.isAllowedInDispatcher(paramRule)) {
                  String paramvalue = super.getParameter(paramName);
                  if (paramvalue != null) {
                     return paramvalue;
                  }
               }
            }
         }

         return this.validatedParamValues.get(paramName).getValue();
      }
   }

   private boolean isWebhookURLParam(String paramName) {
      if (this.actionRule.isWebhookURL()
         && SecurityFilterProperties.getInstance(this).getWebhookURLValidationMode() == SecurityFilterProperties.WebhookURLValidationMode.FILTER
         && SecurityUtil.PARAMS_TO_EXCLUDE_ON_WEBHOOK_ACCEES.contains(paramName)) {
         logger.log(
            Level.WARNING,
            "Webhook URL \"{0}\" contains other(non webhook) authorization param {1}. So value is stripped off.",
            new Object[]{this.getRequestURI(), paramName}
         );
         return true;
      } else {
         return false;
      }
   }

   private boolean isWebhookURLHeader(String headerName) {
      return this.actionRule != null
         && this.actionRule.isWebhookURL()
         && SecurityFilterProperties.getInstance(this).getWebhookURLValidationMode() == SecurityFilterProperties.WebhookURLValidationMode.FILTER
         && SecurityUtil.HEADERS_TO_EXCLUDE_ON_WEBHOOK_ACCEES.contains(headerName.toLowerCase());
   }

   private boolean isAllowedParamConsumptionFromSuper(String paramName) {
      return SecurityUtil.isCaptchaParam(paramName, this.actionRule)
         || paramName.equals(SecurityFilterProperties.getInstance(this).getCSRFParamName())
         || SecurityUtil.isOperationParamOrHipDigestParam(paramName, this.actionRule);
   }

   public String getParamOrStreamContent() {
      ParameterRule paramOrStreamRule = this.getURLActionRule().getParamOrStreamRule();
      if (paramOrStreamRule != null) {
         return this.validatedParamValues.containsKey(paramOrStreamRule.getParamName())
            ? this.validatedParamValues.get(paramOrStreamRule.getParamName()).getValue()
            : this.getFilteredStreamContent();
      } else {
         return null;
      }
   }

   private boolean isAllowedInDispatcher(ParameterRule paramRule) {
      return !paramRule.isEditableOnValidation() && !paramRule.isTrim(this) && (paramRule.isRegExValidation() || paramRule.isPrimitive());
   }

   public String getFilteredStreamContent() {
      return this.getParameter("zoho-inputstream");
   }

   public String getDecryptedAndFilteredStreamContent() {
      return this.getDecryptedParameter("zoho-inputstream");
   }

   String getOriginalInputStreamContent() {
      return this.originalStreamContent;
   }

   void setOriginalInputStreamContent(String content) {
      this.originalStreamContent = content;
   }

   public String[] getParameterValues(String paramName) {
      if (this.isUnvalidatedExtraParam(paramName)) {
         if (this.actionRule != null && this.actionRule.isErrorPage()) {
            logger.log(Level.WARNING, "Unsupported access for Parameter : \"{0}\" not Configured in error-page marked url", new Object[]{paramName});
            if (SecurityFilterProperties.getInstance(this).getErrorPageValidationMode() == SecurityFilterProperties.ErrorPageValidationMode.ENFORCEMENT) {
               throw new UnsupportedOperationException("Unsupported access for Parameter \"" + paramName + "\" not Configured in error-page marked url");
            }
         }

         return null;
      } else if (this.locked && !this.isValidated(paramName)) {
         return null;
      } else if (this.validatedParamValues.containsKey(paramName)) {
         if (this.actionRule != null) {
            ParameterRule paramRule = this.actionRule.getParameterRule(paramName);
            if (paramRule != null && paramRule.isDecryptionEnabled()) {
               ZSEC_ACCESS_DECRYPTPARAM_VIA_GETPARAMETER.pushInfo(
                  this.getRequestURI(),
                  this.actionRule.getPrefix(),
                  this.actionRule.getPath(),
                  this.actionRule.getMethod(),
                  this.actionRule.getOperationValue(),
                  paramName,
                  null
               );
            }

            if (this.isWebhookURLParam(paramName)) {
               return null;
            }
         }

         return this.validatedParamValues.get(paramName).getValueListToArray();
      } else {
         if (this.actionRule != null && this.actionRule.isErrorPage()) {
            logger.log(Level.WARNING, "Unsupported access for Unvalidated Parameter : \"{0}\" in error-page marked url", new Object[]{paramName});
            if (SecurityFilterProperties.getInstance(this).getErrorPageValidationMode() == SecurityFilterProperties.ErrorPageValidationMode.ENFORCEMENT) {
               throw new UnsupportedOperationException("Unsupported access for Unvalidated  Parameter :\"" + paramName + " \" in error-page marked url");
            }
         }

         return super.getParameterValues(paramName);
      }
   }

   protected String[] getParameterValuesForLogging(String paramName) {
      String[] paramValues = super.getParameterValues(paramName);
      if (paramValues != null) {
         return paramValues;
      } else if (this.multiPartPostParams != null && this.multiPartPostParams.containsKey(paramName)) {
         return this.multiPartPostParams.get(paramName).toArray(new String[0]);
      } else {
         return this.dynamicParsedParams != null && this.dynamicParsedParams.containsKey(paramName)
            ? this.dynamicParsedParams.get(paramName).toArray(new String[0])
            : null;
      }
   }

   protected String[] getOperationParameterValues(String paramName) {
      return super.getParameterValues(paramName);
   }

   public Map getParameterMap() {
      Enumeration<String> e = this.getParameterNames();
      if (e == null) {
         return new HashMap();
      } else {
         HashMap map = new HashMap(super.getParameterMap().size());

         while (e.hasMoreElements()) {
            String key = e.nextElement();
            String[] value = this.getParameterValues(key);
            if (value != null) {
               map.put(key, value);
            } else {
               map.put(key, new String[]{""});
            }
         }

         return map;
      }
   }

   protected String[] getParameterValuesForValidation(String paramName) {
      if (this.isUnvalidatedExtraParam(paramName)) {
         return null;
      } else if (this.validatedParamValues.containsKey(paramName)) {
         return this.validatedParamValues.get(paramName).getValueListToArray();
      } else {
         String[] paramValues = super.getParameterValues(paramName);
         if (paramValues != null) {
            return paramValues;
         } else if (this.multiPartPostParams != null && this.multiPartPostParams.containsKey(paramName)) {
            return this.multiPartPostParams.get(paramName).toArray(new String[0]);
         } else {
            return this.dynamicParsedParams != null && this.dynamicParsedParams.containsKey(paramName)
               ? this.dynamicParsedParams.get(paramName).toArray(new String[0])
               : null;
         }
      }
   }

   protected String getParameterForValidation(String paramName) {
      if (this.isUnvalidatedExtraParam(paramName)) {
         return null;
      } else if (this.validatedParamValues.containsKey(paramName)) {
         return this.validatedParamValues.get(paramName).getValue();
      } else {
         String paramValue = super.getParameter(paramName);
         if (paramValue != null) {
            return paramValue;
         } else if (this.multiPartPostParams != null && this.multiPartPostParams.containsKey(paramName)) {
            return this.multiPartPostParams.get(paramName).get(0);
         } else {
            return this.dynamicParsedParams != null && this.dynamicParsedParams.containsKey(paramName) ? this.dynamicParsedParams.get(paramName).get(0) : null;
         }
      }
   }

   public Enumeration<String> getParameterNames() {
      if (!this.isMultipartRequest && this.dynamicParsedParams == null) {
         return super.getParameterNames();
      } else {
         Enumeration<String> requestParams = super.getParameterNames();
         ArrayList<String> list = Collections.list(requestParams);
         if (this.multiPartPostParams != null) {
            list.addAll(this.multiPartPostParams.keySet());
         }

         if (this.dynamicParsedParams != null) {
            list.addAll(this.dynamicParsedParams.keySet());
         }

         return Collections.enumeration(list);
      }
   }

   public boolean isMultipartRequest() {
      return this.isMultipartRequest;
   }

   protected ArrayList<String> getValidatedParameters() {
      return this.validatedParams;
   }

   public String getForwardedHost() {
      return this.forwardedHost;
   }

   void importFiles() {
      try {
         ActionRule rule = this.getURLActionRule();
         if (rule.containsImportContent()) {
            for (UploadFileRule fileRule : rule.getUploadFileRuleList()) {
               if (fileRule.isImportURL()) {
                  String fieldName = fileRule.getFieldName();
                  String urlValue = this.getParameterForValidation(fieldName);
                  String[] urls = SecurityUtil.isValid(urlValue) ? urlValue.split(",") : new String[]{""};

                  for (String url : urls) {
                     if (fileRule.getFileNameRule() == null) {
                        String fileNameRegex = "url";
                        fileRule.setFileNameRule(new ParameterRule(fieldName, fileNameRegex));
                     }

                     this.addValidatedParameter(fieldName);
                     if (url != null && !"".equals(url)) {
                        this.addValidatedParameterValue(fieldName, url, fileRule.getFileNameRule());
                        UploadedFileItem ufi = SecurityUtil.importFromURL(new URL(url), fieldName, fileRule, this);
                        if (this.multiPartValues == null) {
                           this.multiPartValues = new ArrayList<>();
                        }

                        if (ufi != null) {
                           this.multiPartValues.add(ufi);
                        }
                     }
                  }
               }
            }
         }

         this.setAttribute("MULTIPART_FORM_REQUEST", this.multiPartValues);
      } catch (MalformedURLException var12) {
         logger.log(Level.WARNING, null, var12.getMessage());
         throw new IAMSecurityException("INVALID_IMPORT_URL", this.getRequestURI(), this.getRemoteAddr(), this.getHeader("Referer"));
      } catch (IAMSecurityException var13) {
         throw new IAMSecurityException(var13.getErrorCode(), this.getRequestURI(), this.getRemoteAddr(), this.getHeader("Referer"));
      } catch (Exception var14) {
         logger.log(Level.WARNING, null, var14);
         throw new IAMSecurityException("UNABLE_TO_IMPORT", this.getRequestURI(), this.getRemoteAddr(), this.getHeader("Referer"));
      }
   }

   void initDynamicParsedParams(Map<String, List<String>> params) {
      this.dynamicParsedParams = params;
   }

   void initMultipartParams() {
      try {
         this.multiPartValues = new ArrayList<>();
         this.multiPartPostParams = new HashMap<>();
         Map<String, SecurityRequestWrapper.FileUploadTracker> fileUploadRecord = new HashMap<>();
         if (this.actionRule.isPartsConfiguredForMultipart()) {
            try {
               MultipartPartsUtil.initParts(this, super.getParts(), fileUploadRecord);
            } catch (IllegalStateException var22) {
               Throwable cause = var22.getCause();
               if (cause != null) {
                  String className = cause.getClass().getSimpleName();
                  if (className.equals("FileSizeLimitExceededException")) {
                     logger.log(Level.SEVERE, "File Size Limit Exceeded", cause);
                     throw new IAMSecurityException(
                        "URL_FILE_UPLOAD_MAX_SIZE_LIMIT_EXCEEDED", this.getRequestURI(), this.getRemoteAddr(), this.getHeader("Referer")
                     );
                  }

                  if (className.equals("SizeLimitExceededException")) {
                     logger.log(Level.SEVERE, "Request Size Limit Exceeded", cause);
                     throw new IAMSecurityException(
                        "REQUEST_SIZE_MORE_THAN_ALLOWED_SIZE", this.getRequestURI(), this.getRemoteAddr(), this.getHeader("Referer")
                     );
                  }
               }

               throw var22;
            } finally {
               if (this.paramToPartsMap != null) {
                  this.multiPartValues.addAll(this.getPartsAsUploadedFilePart());
               }
            }
         } else {
            SecurityFilterProperties filterConfig = SecurityFilterProperties.getInstance(this);
            File tempFileuploadDir = SecurityFilterProperties.getTempFileUploadDir();
            DiskFileItemFactory factory = new DiskFileItemFactory(0, tempFileuploadDir);
            ServletFileUpload upload = new ServletFileUpload(factory);
            long maxRequestSize = filterConfig.getSecurityProvider().getMaxMultiPartRequestSize(this, this.getURLActionRule());
            if (maxRequestSize > 0L) {
               upload.setSizeMax(maxRequestSize * 1024L);
            }

            int maxPartHeaderSize = this.getURLActionRule().getMaxPartHeaderSize() != -1
               ? this.getURLActionRule().getMaxPartHeaderSize()
               : filterConfig.getMaxPartHeaderSize();
            if (maxPartHeaderSize > 0) {
               upload.setPartHeaderSizeMax(maxPartHeaderSize);
            }

            FileItemIterator iter = upload.getItemIterator(this);
            this.initFileItems(iter, fileUploadRecord, factory);
            if (SecurityUtil.isRequestPayloadEncryptionEnabled(filterConfig) && this.getParameterForValidation("Waf-Encryption-Key") != null) {
               String encryptData = this.getParameterForValidation("Waf-Encryption-Multipart-Data");
               String encryptKey = this.getParameterForValidation("Waf-Encryption-Key");
               String encryptBoundary = this.getParameterForValidation("Waf-Encryption-Multipart-Boundary");
               String actualData = EncryptUtil.decrypt(encryptData, SecurityUtil.getPayloadEncryptionKey(this, encryptKey));
               String actualBoundary = "multipart/form-data; boundary=" + encryptBoundary;
               WAFMultipartRequestContext wrc = new WAFMultipartRequestContext(
                  new ByteArrayInputStream(actualData.getBytes()), actualBoundary, this.getContentLength(), this.getCharacterEncoding()
               );
               FileItemIterator payloadEncryptionIter = upload.getItemIterator(wrc);
               this.initFileItems(payloadEncryptionIter, fileUploadRecord, factory);
            }
         }

         List<String> fieldNamesWithMinLimitFailed = new ArrayList<>();

         for (UploadFileRule fileRule : this.actionRule.getUploadFileRuleList()) {
            boolean mandatoryFieldPresent = false;
            if (fileRule.isMandatory()) {
               for (SecurityRequestWrapper.FileUploadTracker tracker : fileUploadRecord.values()) {
                  if (tracker.fileRule == fileRule) {
                     mandatoryFieldPresent = true;
                     break;
                  }
               }

               if (!mandatoryFieldPresent && !fileRule.continueOnError()) {
                  fieldNamesWithMinLimitFailed.add(fileRule.getFieldName());
               }
            }
         }

         if (fileUploadRecord.size() > 0) {
            for (Entry<String, SecurityRequestWrapper.FileUploadTracker> fileUploadRecordEntry : fileUploadRecord.entrySet()) {
               String fieldName = fileUploadRecordEntry.getKey();
               SecurityRequestWrapper.FileUploadTracker fileUploadTracker = fileUploadRecordEntry.getValue();
               if (!fileUploadTracker.lowerLimitSatisfied) {
                  if (fileUploadTracker.fileRule.continueOnError()) {
                     for (UploadedFileItem fileItem : fileUploadTracker.fileItemsBelowLowerLimit) {
                        fileItem.addSecurityException(
                           new IAMSecurityException(
                              "LESS_THAN_MIN_OCCURANCE",
                              this.getRequestURI(),
                              this.getRemoteAddr(),
                              this.getHeader("Referer"),
                              fieldName,
                              fileUploadTracker.fileRule
                           )
                        );
                     }
                  } else {
                     fieldNamesWithMinLimitFailed.add(fieldName);
                  }
               }
            }
         }

         if (fieldNamesWithMinLimitFailed.size() > 0) {
            logger.log(
               Level.SEVERE,
               "follwing File field(s) : \"{0}\" , does not satisfy the minimum upload limit configured \n ",
               new Object[]{fieldNamesWithMinLimitFailed}
            );
            throw new IAMSecurityException(
               "LESS_THAN_MIN_OCCURANCE", this.getRequestURI(), this.getRemoteAddr(), this.getHeader("Referer"), fieldNamesWithMinLimitFailed
            );
         } else {
            this.setAttribute("MULTIPART_FORM_REQUEST", this.multiPartValues);
         }
      } catch (IOException | IAMSecurityException var24) {
         for (UploadedFileItem p : this.multiPartValues) {
            File f = p.getUploadedFileForValidation();
            if (f != null && f.exists()) {
               f.delete();
            }
         }

         IAMSecurityException ise = null;
         if (var24 instanceof IAMSecurityException) {
            ise = var24;
         } else {
            ise = new IAMSecurityException(var24.getMessage());
         }

         throw ise;
      } catch (SizeLimitExceededException var25) {
         throw new IAMSecurityException("REQUEST_SIZE_MORE_THAN_ALLOWED_SIZE", this.getRequestURI(), this.getRemoteAddr(), this.getHeader("Referer"));
      } catch (Exception var26) {
         logger.log(Level.SEVERE, "Exception while parsing Multipart-form request for {0} {1}", new Object[]{this.getRequestURI(), var26});
         throw new IAMSecurityException(var26.getMessage());
      }
   }

   void initFileItems(FileItemIterator iter, Map<String, SecurityRequestWrapper.FileUploadTracker> fileUploadRecord, DiskFileItemFactory factory) throws FileUploadException, IOException, NoSuchAlgorithmException {
      SecurityFilterProperties filterConfig = SecurityFilterProperties.getInstance(this);
      long maxAllowedSize = filterConfig.getSecurityProvider().getMaximumUploadSize(this, this.actionRule);

      while (iter.hasNext()) {
         FileItemStream item = iter.next();
         if (item.isFormField()) {
            List<String> values = this.multiPartPostParams.get(item.getFieldName());
            if (values == null) {
               values = new ArrayList<>();
               this.multiPartPostParams.put(item.getFieldName(), values);
            }

            values.add(Streams.asString(item.openStream(), "UTF-8"));
         } else {
            SecurityDiskFileItem fileItem = (SecurityDiskFileItem)SecurityDiskFileItem.createDiskFileItem(
               new TempFileName(this.getURLActionRule()), factory, item.getFieldName(), item.getContentType(), item.isFormField(), item.getName()
            );
            String filename = fileItem.getName();
            String[] str = filename.split("[\\/\\\\]");
            String fileName = str[str.length - 1];
            UploadedFileItem uploadFileItem = new UploadedFileItem(fileName, fileItem.getFieldName(), fileItem.getContentType(), fileItem);
            HttpAPIAccessTracker httpAPIAccessTracker = WAFAPITransaction.getInstance().getHttpAPIAccessTracker();
            if (httpAPIAccessTracker != null) {
               WAFNGHttpAPIFileUpload httpAPIFileUpload = new WAFNGHttpAPIFileUpload(uploadFileItem);
               httpAPIAccessTracker.trackFileUpload(httpAPIFileUpload);
            }

            UploadFileRule uploadRule = this.getURLActionRule().getUploadFileRule(fileItem.getFieldName());
            if (uploadRule != null && filterConfig.isEnableFileRuleOverrideOption()) {
               uploadRule = filterConfig.getSecurityProvider().getUpdatedFileRule(this, uploadRule);
            }

            if (uploadRule == null) {
               uploadRule = filterConfig.getSecurityProvider().getDynamicFileRule(this, this.actionRule, uploadFileItem);
            }

            if (uploadRule == null) {
               logger.log(
                  Level.INFO, "Upload rule for the file {0} is not configured for the URL {1}", new Object[]{fileItem.getFieldName(), this.getRequestURI()}
               );
               throw new IAMSecurityException(
                  "UPLOAD_RULE_NOT_CONFIGURED", this.getRequestURI(), this.getRemoteAddr(), this.getHeader("Referer"), fileItem.getFieldName(), uploadRule
               );
            }

            try {
               long maxAllowedSizeInBytes = maxAllowedSize != -1L ? maxAllowedSize : uploadRule.getMaxSizeInKB();
               if (maxAllowedSizeInBytes > 0L) {
                  maxAllowedSizeInBytes *= 1024L;
               }

               this.validateNumberOfUploads(uploadFileItem, uploadRule, fileUploadRecord);
               MessageDigest md = null;
               String hashAlgorithm = null;
               if (filterConfig.isenableReqInfoFileHashFromProperty()) {
                  hashAlgorithm = filterConfig.getreqInfoFileHashAlgorithmFromProperty();
                  md = MessageDigest.getInstance(hashAlgorithm);
               }

               long size = SecurityUtil.copy(item.openStream(), new byte[8192], maxAllowedSizeInBytes, uploadRule, fileItem, this, md);
               if (md != null) {
                  uploadFileItem.setFileHash(SecurityUtil.getDigestString(md));
                  uploadFileItem.setFileHashAlgorithm(hashAlgorithm);
               }

               if (size > -1L && this.actionRule.isFileUploadMaxSizeExceeded(this.uploadedFilesSizeInBytes / 1024L)) {
                  throw new IAMSecurityException("URL_FILE_UPLOAD_MAX_SIZE_LIMIT_EXCEEDED");
               }

               if (fileItem.getSize() == 0L && filename.length() > 0) {
                  if (!uploadRule.isAllowedEmptyFile()) {
                     logger.log(
                        Level.SEVERE,
                        "Empty file is not allowed for the field : {0} for the request URI {1}",
                        new Object[]{fileItem.getFieldName(), this.getRequestURI()}
                     );
                     throw new IAMSecurityException(
                        "EMPTY_FILE_NOT_ALLOWED",
                        this.getRequestURI(),
                        this.getRemoteAddr(),
                        this.getHeader("Referer"),
                        null,
                        fileName,
                        0L,
                        fileItem.getFieldName(),
                        uploadRule
                     );
                  }

                  logger.log(
                     Level.WARNING,
                     "Empty file is allowed for the field : {0} for the request URI {1}::::FileName: {2}",
                     new Object[]{fileItem.getFieldName(), this.getRequestURI(), fileName}
                  );
               }
            } catch (IOException | IAMSecurityException var21) {
               fileItem.delete();
               IAMSecurityException ise = null;
               if (var21 instanceof IAMSecurityException) {
                  ise = var21;
               } else {
                  logger.log(
                     Level.INFO,
                     "The files uploaded for the request URI {0} consumed {1} bytes",
                     new Object[]{this.getRequestURI(), this.uploadedFilesSizeInBytes}
                  );
                  ise = new IAMSecurityException(var21.getMessage());
               }

               if (!uploadRule.continueOnError()) {
                  throw ise;
               }

               uploadFileItem.addSecurityException(ise);
               this.multiPartValues.add(uploadFileItem);
               continue;
            }

            boolean ignoreEmptyFile = filterConfig.isIgnoreEmptyFile();
            if ((fileItem.getSize() > 0L || !ignoreEmptyFile) && fileItem.getTempFile() != null) {
               if (!fileItem.getTempFile().exists()) {
                  fileItem.getTempFile().createNewFile();
               }

               ExecutionTimer cdtimer = ExecutionTimer.startInstance();
               String contentType = SecurityUtil.getMimeType(this, fileItem.getTempFile(), fileName);
               ZSEC_PERFORMANCE_ANOMALY.pushMimeDetection(this.getRequestURI(), fileItem.getName(), contentType, cdtimer);
               uploadFileItem.setFileSize(fileItem.getSize());
               uploadFileItem.setUploadedFile(fileItem.getTempFile());
               uploadFileItem.setContentTypeDetected(contentType);
               this.multiPartValues.add(uploadFileItem);
            }
         }
      }
   }

   void setPartsMap(Map<String, List<UploadedFilePart>> partsMap) {
      this.paramToPartsMap = partsMap;
   }

   private Collection<UploadedFilePart> getPartsAsUploadedFilePart() {
      return this.paramToPartsMap.values().stream().flatMap(Collection::stream).collect(Collectors.toList());
   }

   protected void unLock() {
      this.locked = false;
   }

   protected void addValidatedParameter(String paramName) {
      if (this.validatedParams == null) {
         this.validatedParams = new ArrayList<>();
      }

      this.validatedParams.add(paramName);
   }

   protected void validateNumberOfUploads(
      UploadedFileItem fileItem, UploadFileRule fileRule, Map<String, SecurityRequestWrapper.FileUploadTracker> fileUploadRecord
   ) {
      String fileName = fileItem.getFileName();
      String fieldName = fileRule.getFieldName();
      if (SecurityUtil.isValid(fileName)) {
         SecurityRequestWrapper.FileUploadTracker fileUploadTracker = fileUploadRecord.get(fieldName);
         if (fileUploadTracker == null) {
            fileUploadTracker = new SecurityRequestWrapper.FileUploadTracker(fileRule);
            fileUploadRecord.put(fieldName, fileUploadTracker);
         }

         int lowerLimit = (Integer)fileRule.getUploadLimit().getLowerLimit();
         int upperLimit = (Integer)fileRule.getUploadLimit().getUpperLimit();
         fileUploadTracker.uploadCounter++;
         if (!fileUploadTracker.lowerLimitSatisfied) {
            if (fileUploadTracker.uploadCounter >= lowerLimit) {
               fileUploadTracker.updateLowerLimitAchieved();
            } else {
               fileUploadTracker.addFileItem(fileItem);
            }
         }

         if (fileUploadTracker.uploadCounter > upperLimit) {
            logger.log(
               Level.SEVERE,
               "<file name=\"{0}\" ...  is getting more file uploads than its configured/projected  \"limit\":\"{1}\" ",
               new Object[]{fieldName, upperLimit}
            );
            throw new IAMSecurityException(
               "MORE_THAN_MAX_OCCURANCE", this.getRequestURI(), this.getRemoteAddr(), this.getHeader("Referer"), fieldName, fileRule
            );
         }
      }
   }

   void addInvalidParam(String invalidParamName) {
      this.invalidParams = this.invalidParams == null ? new ArrayList<>() : this.invalidParams;
      this.invalidParams.add(invalidParamName);
   }

   boolean isInvalidParam(String paramName) {
      return this.invalidParams != null && this.invalidParams.contains(paramName);
   }

   public boolean isValidated(String paramName) {
      return defaultParams.containsKey(paramName) || this.validatedParams.contains(paramName);
   }

   void addUnvalidatedExtraParam(String paramName) {
      if (this.unvalidatedExtraParams == null) {
         this.unvalidatedExtraParams = new ArrayList<>();
      }

      this.unvalidatedExtraParams.add(paramName);
   }

   boolean isUnvalidatedExtraParam(String paramName) {
      return this.unvalidatedExtraParams != null && this.unvalidatedExtraParams.contains(paramName);
   }

   List<String> getUnvalidatedExtraParams() {
      return this.unvalidatedExtraParams != null ? this.unvalidatedExtraParams : null;
   }

   public Long getLongParameter(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? (Long)this.validatedParamValueObjects.get(paramName).getObject()
         : null;
   }

   public Long getLongParameter(String paramName, Long ifabsent) {
      Long l = this.getLongParameter(paramName);
      return l == null ? ifabsent : l;
   }

   public List<Long> getLongParameters(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? this.validatedParamValueObjects.get(paramName).getObjectList()
         : null;
   }

   public BigDecimal getBigDecimalParameter(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? (BigDecimal)this.validatedParamValueObjects.get(paramName).getObject()
         : null;
   }

   public BigDecimal getBigDecimalParameter(String paramName, BigDecimal ifabsent) {
      BigDecimal d = this.getBigDecimalParameter(paramName);
      return d == null ? ifabsent : d;
   }

   public List<BigDecimal> getBigDecimalParameters(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? this.validatedParamValueObjects.get(paramName).getObjectList()
         : null;
   }

   public Double getDoubleParameter(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? (Double)this.validatedParamValueObjects.get(paramName).getObject()
         : null;
   }

   public Double getDoubleParameter(String paramName, Double ifabsent) {
      Double d = this.getDoubleParameter(paramName);
      return d == null ? ifabsent : d;
   }

   public List<Double> getDoubleParameters(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? this.validatedParamValueObjects.get(paramName).getObjectList()
         : null;
   }

   public Float getFloatParameter(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? (Float)this.validatedParamValueObjects.get(paramName).getObject()
         : null;
   }

   public Float getFloatParameter(String paramName, Float ifabsent) {
      Float f = this.getFloatParameter(paramName);
      return f == null ? ifabsent : f;
   }

   public List<Float> getFloatParameters(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? this.validatedParamValueObjects.get(paramName).getObjectList()
         : null;
   }

   public Integer getIntegerParameter(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? (Integer)this.validatedParamValueObjects.get(paramName).getObject()
         : null;
   }

   public Integer getIntegerParameter(String paramName, Integer ifabsent) {
      Integer i = this.getIntegerParameter(paramName);
      return i == null ? ifabsent : i;
   }

   public List<Integer> getIntegerParameters(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? this.validatedParamValueObjects.get(paramName).getObjectList()
         : null;
   }

   public Short getShortParameter(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? (Short)this.validatedParamValueObjects.get(paramName).getObject()
         : null;
   }

   public Short getShortParameter(String paramName, Short ifabsent) {
      Short s = this.getShortParameter(paramName);
      return s == null ? ifabsent : s;
   }

   public List<Short> getShortParameters(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? this.validatedParamValueObjects.get(paramName).getObjectList()
         : null;
   }

   public Boolean getBooleanParameter(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? (Boolean)this.validatedParamValueObjects.get(paramName).getObject()
         : null;
   }

   public JSONObject getJSONObjectParameter(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? (JSONObject)this.validatedParamValueObjects.get(paramName).getObject()
         : null;
   }

   public JSONObject getDecryptedJSONObjectParameter(String paramName) {
      Object value = this.getDecryptedJSON(paramName);
      return value != null ? (JSONObject)value : null;
   }

   public JSONArray getDecryptedJSONArrayParameter(String paramName) {
      Object value = this.getDecryptedJSON(paramName);
      return value != null ? (JSONArray)value : null;
   }

   private Object getDecryptedJSON(String paramName) {
      return (!this.locked || this.isValidated(paramName))
            && this.validatedParamValueObjects.containsKey(paramName)
            && this.actionRule != null
            && this.actionRule.isRequestPartialPayloadEncryptionEnabled()
         ? this.validatedParamValueObjects.get(paramName).getDecryptedObject()
         : null;
   }

   public ZSecURL getURLObject(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? (ZSecURL)this.validatedParamValueObjects.get(paramName).getObject()
         : null;
   }

   public UploadedFileItem getImportedDataAsFile(String paramName) {
      ZSecURL urlObj = this.getURLObject(paramName);
      return urlObj != null ? (UploadedFileItem)urlObj.getImportedDataAsFile() : null;
   }

   public Element getXMLParameter(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? (Element)this.validatedParamValueObjects.get(paramName).getObject()
         : null;
   }

   public JSONArray getJSONArrayParameter(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? (JSONArray)this.validatedParamValueObjects.get(paramName).getObject()
         : null;
   }

   public Object getFilteredStreamObject() {
      String paramName = "zoho-inputstream";
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? this.validatedParamValueObjects.get(paramName).getObject()
         : null;
   }

   public Properties getPropertiesParameter(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? (Properties)this.validatedParamValueObjects.get(paramName).getObject()
         : null;
   }

   public Object getDecryptedAndFilteredStreamObject() {
      String paramName = "zoho-inputstream";
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? this.validatedParamValueObjects.get(paramName).getDecryptedObject()
         : null;
   }

   public CsvValidator getCSVParameter(String paramName) {
      return (!this.locked || this.isValidated(paramName)) && this.validatedParamValueObjects.containsKey(paramName)
         ? (CsvValidator)this.validatedParamValueObjects.get(paramName).getObject()
         : null;
   }

   public UploadedFileItem getMultipartParameter(String paramName) {
      if (this.multiPartValues != null) {
         for (UploadedFileItem uf : this.multiPartValues) {
            if (uf.getFieldName().equals(paramName)) {
               return uf;
            }
         }
      }

      return null;
   }

   public List<UploadedFileItem> getMultipartParameters(String paramName) {
      if (this.multiPartValues == null) {
         return null;
      } else {
         List<UploadedFileItem> files = new ArrayList<>();

         for (UploadedFileItem uf : this.multiPartValues) {
            if (uf.getFieldName().equals(paramName)) {
               files.add(uf);
            }
         }

         return files;
      }
   }

   public List<UploadedFileItem> getMultipartFiles() {
      return this.multiPartValues;
   }

   public static SecurityRequestWrapper getInstance(HttpServletRequest request) {
      SecurityRequestWrapper securityRequest = (SecurityRequestWrapper)request.getAttribute(SecurityRequestWrapper.class.getName());
      if (securityRequest != null) {
         return securityRequest;
      } else {
         throw new IAMSecurityException("This request is not passed via SecurityFilter");
      }
   }

   public Principal getUserPrincipal() {
      return this.principal != null ? this.principal : super.getUserPrincipal();
   }

   public String getRemoteUser() {
      return this.principal != null ? this.principal.getName() : super.getRemoteUser();
   }

   public boolean isUserInRole(String role) {
      return this.roles != null && this.roles.contains(role) ? true : super.isUserInRole(role);
   }

   public void addRemoteUser(String user) {
      this.principal = new SecurityRequestWrapper.SimplePrincipal(user);
   }

   public void addOrgUser(String user) {
      this.orgUserId = user;
   }

   public String getOrgUser() {
      return this.orgUserId;
   }

   public void addRoles(List roles) {
      this.roles = roles;
   }

   void setURLActionRule(ActionRule actionRule) {
      this.actionRule = actionRule;
   }

   public ActionRule getURLActionRule() {
      return this.actionRule;
   }

   public String getURLActionRulePrefix() {
      return this.actionRule != null ? this.actionRule.getPrefix() : null;
   }

   public String getURLActionRulePath() {
      return this.actionRule != null ? this.actionRule.getPath() : null;
   }

   public String getURLActionRuleMethod() {
      return this.actionRule != null ? this.actionRule.getMethod() : null;
   }

   public String getURLActionRuleOperation() {
      return this.actionRule != null ? this.actionRule.getOperationValue() : null;
   }

   public ArrayList<String> getDynamicParamNames() {
      Enumeration<String> allParams = this.getParameterNames();
      ArrayList<String> list = new ArrayList<>();

      while (allParams.hasMoreElements()) {
         String name = allParams.nextElement();
         if (!this.isValidated(name)) {
            list.add(name);
         }
      }

      return list;
   }

   public List<String> getRemovedXSSElements(String paramName) {
      return this.removedXSSElementsMap != null ? this.removedXSSElementsMap.get(paramName) : null;
   }

   void setRemovedXSSElements(String paramName, List<String> remList) {
      if (this.removedXSSElementsMap == null) {
         this.removedXSSElementsMap = new HashMap<>();
      }

      this.removedXSSElementsMap.put(paramName, remList);
   }

   public boolean isRemovedXSSElement(String paramName, String elementName) {
      if (this.removedXSSElementsMap != null && paramName != null && elementName != null) {
         List<String> remElements = this.removedXSSElementsMap.get(paramName);
         if (remElements != null) {
            return remElements.contains(StringUtil.toLowerCase(elementName));
         }
      }

      return false;
   }

   public boolean isAnyXSSElementRemoved(String paramName) {
      if (this.removedXSSElementsMap != null && paramName != null) {
         List<String> remElements = this.removedXSSElementsMap.get(paramName);
         if (remElements != null && remElements.size() > 0) {
            return true;
         }
      }

      return false;
   }

   void setUserAgent() {
      this.userAgentString = this.getHeader("User-Agent");
      if (SecurityUtil.isValid(this.userAgentString)) {
         this.userAgent = new UserAgent(this, this.userAgentString);
      }
   }

   public UserAgent getUserAgent() {
      return this.userAgent;
   }

   public String getRemoteAddr() {
      String remoteIp = super.getRemoteAddr();
      return SecurityFilterProperties.getInstance(this).isAuthenticationProviderConfigured()
         ? SecurityFilterProperties.getInstance(this).getAuthenticationProvider().getRemoteAddr(this, remoteIp)
         : remoteIp;
   }

   public String getRemoteUserIPAddr() {
      String remoteUserIP = null;
      if (this.isInternalURL() || this.isProxyRequest()) {
         if (this.getHeader("Z-SIGNED_REMOTE_USER_IP") != null) {
            remoteUserIP = SecurityUtil.verifySignatureAndGetData(this.getHeader("Z-SIGNED_REMOTE_USER_IP"), this, SecurityUtil.SystemAuthType.ISC);
            if (remoteUserIP == null && this.isProxyRequest()) {
               remoteUserIP = this.getHeader("REMOTE_USER_IP");
            }
         } else {
            remoteUserIP = this.getHeader("REMOTE_USER_IP");
         }
      }

      return remoteUserIP != null ? remoteUserIP : this.getRemoteAddr();
   }

   public ArrayList<String> getSecretParams() {
      return SecurityUtil.getSecretParamList(this);
   }

   public String getContextName() {
      return SecurityUtil.getContextName(this.webContext);
   }

   public String getRequestWebContext() {
      return this.webContext;
   }

   boolean isOptionsURL() {
      return "OPTIONS".equals(SecurityUtil.getRequestMethodForActionRuleLookup(this));
   }

   void discardRequest() {
      this.discardRequest = true;
   }

   boolean isRequestDiscarded() {
      return this.discardRequest;
   }

   static void clearDefaultParamConfiguration() {
      defaultParams = new HashMap<>(10);
      defaultSecretParamsList = new ArrayList<>();
   }

   void setInternalURL(boolean internal) {
      this.internalURL = internal;
   }

   boolean isInternalURL() {
      return this.internalURL;
   }

   public Collection<Part> getParts() {
      if (this.paramToPartsMap == null) {
         return Collections.EMPTY_LIST;
      } else {
         return this.cachedPartsList == null
            ? (this.cachedPartsList = Collections.unmodifiableCollection(this.getPartsAsUploadedFilePart()))
            : this.cachedPartsList;
      }
   }

   public Part getPart(String paramName) {
      if (this.paramToPartsMap == null) {
         return null;
      } else {
         List<UploadedFilePart> list = this.paramToPartsMap.get(paramName);
         return list != null ? list.get(0) : null;
      }
   }

   public Collection<Part> getAllPartsOfParam(String paramName) {
      return this.paramToPartsMap == null ? Collections.EMPTY_LIST : this.paramToPartsMap.get(paramName);
   }

   public void setAttribute(String name, Object o) {
      if (name != null) {
         if (name.startsWith("javax.servlet.forward")) {
            ZSEC_SERVLET_STD_ATTRIBUTE_MISUSE.pushFwdAttrSetInRq(
               this.getRequestURI(),
               this.getURLActionRulePrefix(),
               this.getURLActionRulePath(),
               this.getURLActionRuleMethod(),
               this.getURLActionRuleOperation(),
               this.getServletPath(),
               this.getPathInfo(),
               name,
               null
            );
         } else if (name.startsWith("javax.servlet.include")) {
            ZSEC_SERVLET_STD_ATTRIBUTE_MISUSE.pushIncAttrSetInRq(
               this.getRequestURI(),
               this.getURLActionRulePrefix(),
               this.getURLActionRulePath(),
               this.getURLActionRuleMethod(),
               this.getURLActionRuleOperation(),
               this.getServletPath(),
               this.getPathInfo(),
               name,
               null
            );
         } else if (name.startsWith("javax.servlet.async")) {
            ZSEC_SERVLET_STD_ATTRIBUTE_MISUSE.pushAsyncAttrSetInRq(
               this.getRequestURI(),
               this.getURLActionRulePrefix(),
               this.getURLActionRulePath(),
               this.getURLActionRuleMethod(),
               this.getURLActionRuleOperation(),
               this.getServletPath(),
               this.getPathInfo(),
               name,
               null
            );
         }
      }

      super.setAttribute(name, o);
   }

   public RequestDispatcher getRequestDispatcher(String path) {
      if (path != null) {
         Pattern requestDispatchURIsPattern = this.actionRule.getRequestDispatchURIsPattern();
         if (requestDispatchURIsPattern != null && !requestDispatchURIsPattern.matcher(path).matches()) {
            if (SecurityFilterProperties.getInstance(this).getReqDispValidationMode() == SecurityFilterProperties.DispatcherValidationMode.ENFORCEMENT) {
               logger.log(
                  Level.SEVERE,
                  "Dispatch uri \"{0}\" does not match with configured uris pattern \"{1}\"",
                  new Object[]{path, requestDispatchURIsPattern.toString()}
               );
               throw new IAMSecurityException("INVALID_REQUEST_DISPATCH_PATH_URI");
            }

            ZSEC_INVALID_DISPATCHER_URI.pushInfo(
               this.getRequestURI(),
               this.actionRule.getPrefix(),
               this.actionRule.getPath(),
               this.actionRule.getMethod(),
               this.actionRule.getOperationValue(),
               this.getServletPath(),
               this.getPathInfo(),
               path,
               requestDispatchURIsPattern.toString(),
               null
            );
         }
      }

      return super.getRequestDispatcher(path);
   }

   void setURLRule(URLRule urlRule) {
      this.urlRule = urlRule;
   }

   URLRule getURLRule() {
      return this.urlRule;
   }

   private void pushPathTraversal(
      String rqUri,
      String wcUriPrefix,
      String wcUri,
      String wcMethod,
      String wcOperation,
      String ssServletPath,
      String ssPathInfo,
      String rqDispatcherType,
      String pathPayload,
      String monitoringCondition
   ) {
      EventProcessor pathTraversalEvent = EventDataProcessor.getEventProcessor(TYPE.EVENT, "PATH_TRAVERSAL");
      Map<String, Object> dataMap = new HashMap<>();
      dataMap.put("URI", rqUri);
      dataMap.put("WC_URI_PREFIX", wcUriPrefix);
      dataMap.put("WC_URI", wcUri);
      dataMap.put("WC_METHOD", wcMethod);
      dataMap.put("WC_OPERATION", wcOperation);
      dataMap.put("SS_SERVLET_PATH", ssServletPath);
      dataMap.put("SS_PATH_INFO", ssPathInfo);
      dataMap.put("SS_DISPATCHER_TYPE", rqDispatcherType);
      dataMap.put("PATH_PAYLOAD", pathPayload);
      dataMap.put("MONITORING_CONDITION", monitoringCondition);
      EventDataProcessor.pushData(pathTraversalEvent, dataMap, EventCallerInferrer.inferClass(pathTraversalEvent, "PATH_TRAVERSAL", "pushInfo"), null);
   }

   long getRequestSize() {
      if (SecurityUtil.isValid(this.getOriginalInputStreamContent())) {
         return this.getOriginalInputStreamContent().length();
      } else if (this.getParameterMap().size() > 0) {
         return this.getRequestParamMapSize(this);
      } else {
         int contentLength = this.getContentLength();
         if (contentLength != -1) {
            return contentLength;
         } else {
            String contentLenHeader = this.getHeader("content-length");
            return SecurityUtil.getLong(contentLenHeader);
         }
      }
   }

   private long getRequestParamMapSize(SecurityRequestWrapper req) {
      long size = 0L;
      HashMap<String, String[]> map = (HashMap<String, String[]>)req.getParameterMap();

      for (Entry<String, String[]> entry : map.entrySet()) {
         String paramName = entry.getKey();
         String[] paramValues = entry.getValue();

         for (int i = 0; i < paramValues.length; i++) {
            size += paramName.length() + 1;
            if (SecurityUtil.isValid(paramValues[i])) {
               size += paramValues[i].length() + 1;
            }
         }
      }

      if (size > 0L) {
         size--;
      }

      int queryStringLength = this.getQueryStringLength();
      if (queryStringLength > 0) {
         if (queryStringLength < size) {
            size -= queryStringLength + 1;
         } else {
            size -= queryStringLength;
         }
      }

      return size;
   }

   private int getQueryStringLength() {
      int queryStringLength = 0;
      String queryString = this.getQueryString();
      if (SecurityUtil.isValid(queryString)) {
         String[] params = queryString.split("&");

         for (String param : params) {
            String[] paramNameValuePair = param.split("=");
            String queryParamName = SecurityUtil.decode(paramNameValuePair[0], this.characterEncoding);
            String queryParamValue = "";
            if (paramNameValuePair.length > 1) {
               queryParamValue = SecurityUtil.decode(paramNameValuePair[1], this.characterEncoding);
            }

            if (queryParamName != null && queryParamValue != null) {
               if ("".equals(queryParamValue)) {
                  queryStringLength += queryParamName.length() + 1;
               } else {
                  String[] paramValues = new String[]{queryParamValue};
                  ParameterRule paramRule = this.getParameterRule(queryParamName);
                  if (paramRule != null && paramRule.isSplitDefined()) {
                     paramValues = paramRule.getSplitPattern().split(queryParamValue);
                  }

                  for (int i = 0; i < paramValues.length; i++) {
                     queryStringLength += queryParamName.length() + 1;
                     queryStringLength += paramValues[i].length() + 1;
                  }
               }
            }
         }

         if (queryStringLength > 0) {
            queryStringLength--;
         }
      }

      return queryStringLength;
   }

   ParameterRule getParameterRule(String paramName) {
      ParameterRule paramRule = this.actionRule.getParameterRule(paramName);
      return paramRule != null ? paramRule : defaultParams.get(paramName);
   }

   void setImportedDataAsFile_RequestAttribute(String importedDataAsFile, UploadedFileItem fileItem) {
      if (this.importedDataAsFileList == null) {
         this.importedDataAsFileList = new ArrayList<>();
         this.setAttribute("IMPORTED_DATA_AS_FILE", this.importedDataAsFileList);
      }

      this.importedDataAsFileList.add(fileItem);
   }

   public StringBuffer getRequestURL() {
      if (this.forwardedHost != null) {
         StringBuffer url = SecurityUtil.getRequestDomain(this);
         url.append(this.getRequestURI());
         return url;
      } else {
         return super.getRequestURL();
      }
   }

   public String getHeader(String headerName) {
      if ("Host".equalsIgnoreCase(headerName) && this.forwardedHost != null) {
         return this.forwardedHost;
      } else if (this.isWebhookURLHeader(headerName)) {
         String headerValue = super.getHeader(headerName);
         if (headerValue != null) {
            if (SecurityFilterProperties.getInstance(this).getAuthenticationProvider().isWebhookAuthHeader(this, this.actionRule, headerName, headerValue)) {
               return headerValue;
            }

            logger.log(
               Level.WARNING,
               "Webhook URL \"{0}\" contains other(non webhook) authorization header {1}. So header value is stripped off.",
               new Object[]{this.getRequestURI(), headerName}
            );
         }

         return null;
      } else {
         return super.getHeader(headerName);
      }
   }

   public Enumeration<String> getHeaders(String headerName) {
      if (!"Host".equalsIgnoreCase(headerName) && !this.isWebhookURLHeader(headerName)) {
         return super.getHeaders(headerName);
      } else {
         String headerValue = this.getHeader(headerName);
         if (headerValue != null) {
            List<String> headerValues = new ArrayList<>();
            headerValues.add(headerValue);
            return Collections.enumeration(headerValues);
         } else {
            return Collections.emptyEnumeration();
         }
      }
   }

   public String getServerName() {
      if (this.isProxyRequest()) {
         String serverName = this.getHeader("ZSEC_PROXY_SERVER_NAME");
         if (SecurityUtil.isValid(serverName)) {
            if (!serverName.contains(":")) {
               return serverName;
            }

            int firstIndex = serverName.indexOf(":");
            int lastIndex = serverName.lastIndexOf(":");
            if (firstIndex != lastIndex) {
               logger.log(Level.WARNING, "More than one colon present in the Host header : {0}", serverName);
               throw new IAMSecurityException("INVALID_PROXY_HOST_HEADER");
            }

            String[] serverNameComps = serverName.trim().split(":");
            if (serverNameComps.length == 2) {
               String domain = serverNameComps[0];
               String port = serverNameComps[1];
               if (SecurityUtil.isValid(port) && !DIGIT_PATTERN.matcher(port).matches()) {
                  logger.log(Level.WARNING, "Port is not a DIGIT Port : {0}, Host : {1}", new Object[]{port, serverName});
                  throw new IAMSecurityException("INVALID_PROXY_HOST_HEADER");
               }

               return domain;
            }
         }
      }

      return this.forwardedHost != null ? this.forwardedHost : super.getServerName();
   }

   public void setProxyRequest(boolean isProxy) {
      this.isProxyRequest = isProxy;
   }

   public boolean isProxyRequest() {
      return this.isProxyRequest;
   }

   public void setIntegrationRequest(boolean isIntegrationRequest) {
      this.isIntegrationRequest = isIntegrationRequest;
   }

   public boolean isIntegrationRequest() {
      return this.isIntegrationRequest;
   }

   public String getValidatedRequestPath() {
      return this.validatedRequestPath;
   }

   void cacheInputStream(long maxSize, boolean isBinaryType) {
      InputStream in;
      try {
         in = this.getInputStream();
      } catch (IOException var6) {
         logger.log(Level.WARNING, "IOException while reading inputstream from request URI : {0}, {1}", new Object[]{this.getRequestURI(), var6.getMessage()});
         throw new IAMSecurityException("UNABLE_TO_READ_INPUTSTREAM", this.getRequestURI(), this.getRemoteAddr(), this.getHeader("Referer"));
      }

      if (isBinaryType) {
         this.originalStreamAsByteArray = SecurityUtil.convertInputStreamAsByteArray(in, maxSize * 1024L);
      } else {
         this.originalStreamContent = SecurityUtil.convertInputStreamAsString(in, maxSize);
      }
   }

   public ServletInputStream getInputStream() throws IOException {
      if (this.locked) {
         return super.getInputStream();
      } else if ((
            this.actionRule == null
               || this.actionRule.parseRequestBody() && !this.actionRule.skipInputstreamValidation() && !this.actionRule.dynamicParseRequestBody()
         )
         && !this.isMultipartRequest) {
         ParameterRule inputStreamRule = SecurityUtil.getInputStreamRule(this, this.actionRule);
         if (inputStreamRule != null) {
            if (inputStreamRule.isImportFile()) {
               throw new UnsupportedOperationException("Unsupported access for file import through request body. To access Use getStreamContentAsFile()");
            }

            if (inputStreamRule.isInputStreamTypeBinary()) {
               return new CachedServletInputStream(this.originalStreamAsByteArray);
            }
         }

         String streamContent = this.getValidatedStreamContent(inputStreamRule, false);
         if (streamContent == null) {
            if (super.getInputStream().available() > 0) {
               ZSEC_UNVALIDATED_BODY.pushInfo(
                  this.getRequestURI(),
                  this.actionRule.getPrefix(),
                  this.actionRule.getPath(),
                  this.actionRule.getMethod(),
                  this.actionRule.getOperationValue(),
                  null
               );
            }

            return super.getInputStream();
         } else {
            return streamContent.isEmpty()
                  && inputStreamRule != null
                  && inputStreamRule.streamContentValidationMode == SecurityFilterProperties.InputStreamValidationMode.LOG
               ? new CachedServletInputStream(this.originalStreamContent, this.getCharacterEncoding())
               : new CachedServletInputStream(streamContent, this.getCharacterEncoding());
         }
      } else {
         return super.getInputStream();
      }
   }

   public ServletInputStream getDecryptedInputStream() throws IOException {
      if (this.locked) {
         return super.getInputStream();
      } else if ((
            this.actionRule == null
               || this.actionRule.parseRequestBody() && !this.actionRule.skipInputstreamValidation() && !this.actionRule.dynamicParseRequestBody()
         )
         && !this.isMultipartRequest) {
         ParameterRule inputStreamRule = SecurityUtil.getInputStreamRule(this, this.actionRule);
         if (inputStreamRule != null) {
            if (inputStreamRule.isImportFile()) {
               throw new UnsupportedOperationException("Unsupported access for file import through request body. To access Use getStreamContentAsFile()");
            }

            if (inputStreamRule.isInputStreamTypeBinary()) {
               return new CachedServletInputStream(this.originalStreamAsByteArray);
            }
         }

         String streamContent = this.getValidatedStreamContent(inputStreamRule, true);
         if (streamContent == null) {
            if (super.getInputStream().available() > 0) {
               ZSEC_UNVALIDATED_BODY.pushInfo(
                  this.getRequestURI(),
                  this.actionRule.getPrefix(),
                  this.actionRule.getPath(),
                  this.actionRule.getMethod(),
                  this.actionRule.getOperationValue(),
                  null
               );
            }

            return super.getInputStream();
         } else {
            return streamContent.isEmpty()
                  && inputStreamRule != null
                  && inputStreamRule.streamContentValidationMode == SecurityFilterProperties.InputStreamValidationMode.LOG
               ? new CachedServletInputStream(this.originalStreamContent, this.getCharacterEncoding())
               : new CachedServletInputStream(streamContent, this.getCharacterEncoding());
         }
      } else {
         return super.getInputStream();
      }
   }

   public BufferedReader getReader() throws IOException {
      if (this.locked) {
         return super.getReader();
      } else if ((
            this.actionRule == null
               || this.actionRule.parseRequestBody() && !this.actionRule.skipInputstreamValidation() && !this.actionRule.dynamicParseRequestBody()
         )
         && !this.isMultipartRequest) {
         ParameterRule inputStreamRule = SecurityUtil.getInputStreamRule(this, this.actionRule);
         if (inputStreamRule != null) {
            if (inputStreamRule.isImportFile()) {
               throw new UnsupportedOperationException("Unsupported access for file import via request body. To access Use getStreamContentAsFile()");
            }

            if (inputStreamRule.isInputStreamTypeBinary()) {
               return new BufferedReader(new InputStreamReader(new ByteArrayInputStream(this.originalStreamAsByteArray)));
            }
         }

         String streamContent = this.getValidatedStreamContent(inputStreamRule, false);
         if (streamContent == null) {
            if (super.getReader().ready()) {
               ZSEC_UNVALIDATED_BODY.pushInfo(
                  this.getRequestURI(),
                  this.actionRule.getPrefix(),
                  this.actionRule.getPath(),
                  this.actionRule.getMethod(),
                  this.actionRule.getOperationValue(),
                  null
               );
            }

            return super.getReader();
         } else {
            return streamContent.isEmpty()
                  && inputStreamRule != null
                  && inputStreamRule.streamContentValidationMode == SecurityFilterProperties.InputStreamValidationMode.LOG
               ? new BufferedReader(new StringReader(this.originalStreamContent))
               : new BufferedReader(new StringReader(streamContent));
         }
      } else {
         return new BufferedReader(new InputStreamReader(super.getInputStream(), "UTF-8"));
      }
   }

   public BufferedReader getDecryptedReader() throws IOException {
      if (this.locked) {
         return super.getReader();
      } else if ((
            this.actionRule == null
               || this.actionRule.parseRequestBody() && !this.actionRule.skipInputstreamValidation() && !this.actionRule.dynamicParseRequestBody()
         )
         && !this.isMultipartRequest) {
         ParameterRule inputStreamRule = SecurityUtil.getInputStreamRule(this, this.actionRule);
         if (inputStreamRule != null) {
            if (inputStreamRule.isImportFile()) {
               throw new UnsupportedOperationException("Unsupported access for file import via request body. To access Use getStreamContentAsFile()");
            }

            if (inputStreamRule.isInputStreamTypeBinary()) {
               return new BufferedReader(new InputStreamReader(new ByteArrayInputStream(this.originalStreamAsByteArray)));
            }
         }

         String streamContent = this.getValidatedStreamContent(inputStreamRule, true);
         if (streamContent == null) {
            if (super.getReader().ready()) {
               ZSEC_UNVALIDATED_BODY.pushInfo(
                  this.getRequestURI(),
                  this.actionRule.getPrefix(),
                  this.actionRule.getPath(),
                  this.actionRule.getMethod(),
                  this.actionRule.getOperationValue(),
                  null
               );
            }

            return super.getReader();
         } else {
            return streamContent.isEmpty()
                  && inputStreamRule != null
                  && inputStreamRule.streamContentValidationMode == SecurityFilterProperties.InputStreamValidationMode.LOG
               ? new BufferedReader(new StringReader(this.originalStreamContent))
               : new BufferedReader(new StringReader(streamContent));
         }
      } else {
         return new BufferedReader(new InputStreamReader(super.getInputStream(), "UTF-8"));
      }
   }

   private String getValidatedStreamContent(ParameterRule inputStreamRule, boolean decrypted) throws IOException {
      if (inputStreamRule == null) {
         if (SecurityFilterProperties.getInstance(this).isInputStreamValidationErrorMode()) {
            if (super.getInputStream().available() > 0) {
               logger.log(Level.SEVERE, "INPUTSTREAM VALIDATION LOG :: INPUTSTREAM RULE NOT CONFIGURED for the URL : {0}", this.getRequestURI());
            }

            return "";
         } else {
            return null;
         }
      } else {
         String streamContent = null;
         if (decrypted && this.actionRule != null && this.actionRule.isRequestPartialPayloadEncryptionEnabled()) {
            streamContent = this.getDecryptedAndFilteredStreamContent();
         } else {
            streamContent = this.getFilteredStreamContent();
         }

         return streamContent != null ? streamContent : "";
      }
   }

   void storeHeader(String headerName, String headerValue, HeaderRule headerRule) {
      List<HeaderInfo> values = this.headerValues.get(headerName);
      if (values == null) {
         values = new ArrayList<>();
         this.headerValues.put(headerName, values);
      }

      values.add(new HeaderInfo(headerName, headerValue, headerRule));
   }

   public Map<String, Object> toMap() {
      if (this.requestInfo != null) {
         return this.requestInfo;
      } else {
         this.requestInfo = new HashMap<>();
         this.requestInfo.put("URI", this.getRequestURI());
         this.requestInfo.put("REMOTE_IP", this.getRemoteAddr());
         this.requestInfo.put("METHOD", super.getMethod());
         this.requestInfo.put("REQ_CONTENT_TYPE", this.getContentType());
         this.requestInfo.put("USER_AGENT", this.userAgentString);
         if (this.referer != null) {
            this.requestInfo.put("REFERER", this.referer);
         }

         if (this.actionRule != null) {
            this.requestInfo.put("ACTIONRULE", this.actionRule.getPath());
         }

         int size = this.validatedParamValues.size();
         if (size > 0 && this.validatedParamValues.containsKey("zoho-inputstream")) {
            size--;
         }

         if (size > 0) {
            List<HashMap<String, Object>> values = new ArrayList<>();

            for (ParamInfo paramInfo : this.validatedParamValues.values()) {
               HashMap<String, Object> map = (HashMap<String, Object>)paramInfo.toMap();
               if (map != null) {
                  values.add(map);
               }
            }

            this.requestInfo.put(InfoFields.ACCESSLOGFIELDS.PARAM.getValue(), values);
            this.requestInfo.put(InfoFields.ACCESSLOGFIELDS.PARAM_CNT.getValue(), this.paramCounter);
         }

         if (this.multiPartValues != null && this.multiPartValues.size() > 0) {
            List<HashMap<String, Object>> multipartList = new ArrayList<>();

            for (UploadedFileItem fileitem : this.multiPartValues) {
               HashMap<String, Object> map = (HashMap<String, Object>)fileitem.toMap();
               if (map != null) {
                  multipartList.add(map);
               }
            }

            this.requestInfo.put(InfoFields.ACCESSLOGFIELDS.FILE.getValue(), multipartList);
            this.requestInfo.put(InfoFields.ACCESSLOGFIELDS.FILE_CNT.getValue(), this.multiPartValues.size());
            this.requestInfo.put(InfoFields.ACCESSLOGFIELDS.DETECTOR.getValue(), SecurityFilterProperties.getInstance(this).getContentTypeDetectOption());
         }

         if (SecurityFilterProperties.getInstance(this).isDevelopmentMode() && this.validatedParamValues.containsKey("zoho-inputstream")) {
            ParamInfo info = this.validatedParamValues.get("zoho-inputstream");
            if (!info.isSecret()) {
               this.requestInfo.put("INPUTSTREAM", info.getValue());
            }
         }

         this.requestInfo.put("REQ_HEADER", this.headerValues.keySet());
         this.requestInfo.put(InfoFields.ACCESSLOGFIELDS.REQ_HEADER_CNT.getValue(), this.headerValues.size());
         Cookie[] cookie = this.getCookies();
         if (cookie != null && cookie.length > 0) {
            this.requestInfo.put(InfoFields.ACCESSLOGFIELDS.COOKIE_CNT.getValue(), cookie.length);
         }

         if (this.queryParamCounter > 0) {
            this.requestInfo.put(InfoFields.ACCESSLOGFIELDS.QP_CNT.getValue(), this.queryParamCounter);
         }

         if (this.extraParamCounter > 0) {
            this.requestInfo.put(InfoFields.ACCESSLOGFIELDS.EP_CNT.getValue(), this.extraParamCounter);
         }

         List<String> errorCodes = SecurityUtil.getErrorCodes(this);
         if (!errorCodes.isEmpty()) {
            SecurityUtil.fillErrorCodeRequestInfo(errorCodes, this.requestInfo);
         }

         return this.requestInfo;
      }
   }

   public String getCSPNonce() {
      return SecurityUtil.getCSPNonce(this);
   }

   public String getMethod() {
      return this.method;
   }

   String getActualRequestMethod() {
      return super.getMethod();
   }

   public String getRequestURI() {
      if (this.enableURINormalization) {
         if (DispatcherType.REQUEST.equals(this.getDispatcherType())) {
            if (this.normalizedRequestURI == null) {
               this.normalizedRequestURI = SecurityUtil.getNormalizedURI(super.getRequestURI());
            }

            return this.normalizedRequestURI;
         } else {
            return SecurityUtil.getNormalizedURI(super.getRequestURI());
         }
      } else {
         return super.getRequestURI();
      }
   }

   public String getOriginalRequestURI() {
      return super.getRequestURI();
   }

   void setStreamContentAsFile(UploadedFileItem fileItem) {
      this.setAttribute("STREAM_CONTENT_AS_FILE", fileItem);
      this.streamContentAsFile = fileItem;
   }

   public UploadedFileItem getStreamContentAsFile() {
      return this.streamContentAsFile;
   }

   public void setProxyInfo(ProxyInfo proxyInfo) {
      this.proxyInfo = proxyInfo;
   }

   public ProxyInfo getProxyInfo() {
      return this.proxyInfo;
   }

   public void setThrottledFlagAsTrue() {
      this.isThrottled = true;
   }

   public boolean isThrottled() {
      return this.isThrottled;
   }

   void setIAMSecurityException(IAMSecurityException ex) {
      this.iamSecurityException = ex;
   }

   public IAMSecurityException getIAMSecurityException() {
      return this.iamSecurityException;
   }

   public String getDecryptedParameter(String paramName) {
      if ((!this.locked || this.isValidated(paramName)) && this.validatedParamValues.containsKey(paramName) && this.actionRule != null) {
         ParameterRule paramRule = this.actionRule.getParameterRule(paramName);
         boolean isDecryptionEnabledInRule = paramRule != null && paramRule.isDecryptionEnabled();
         if (this.actionRule.isRequestPartialPayloadEncryptionEnabled()) {
            String decryptedValue = this.validatedParamValues.get(paramName).getDecryptedValue();
            if (decryptedValue == null && isDecryptionEnabledInRule) {
               decryptedValue = this.validatedParamValues.get(paramName).getValue();
            }

            return decryptedValue;
         }

         if (isDecryptionEnabledInRule) {
            return this.validatedParamValues.get(paramName).getDecryptedValue();
         }
      }

      return null;
   }

   void setSystemAuthenticatedService(String serviceName) {
      this.systemAuthenticatedServiceName = serviceName;
   }

   String getSystemAuthenticatedService() {
      return this.systemAuthenticatedServiceName;
   }

   class FileUploadTracker {
      UploadFileRule fileRule = null;
      boolean lowerLimitSatisfied = false;
      List<UploadedFileItem> fileItemsBelowLowerLimit = null;
      int uploadCounter = 0;

      FileUploadTracker(UploadFileRule fileRule) {
         this.fileRule = fileRule;
         this.fileItemsBelowLowerLimit = new ArrayList<>();
      }

      void updateLowerLimitAchieved() {
         this.lowerLimitSatisfied = true;
         this.fileItemsBelowLowerLimit = null;
      }

      void addFileItem(UploadedFileItem fileItem) {
         if (this.fileItemsBelowLowerLimit != null) {
            this.fileItemsBelowLowerLimit.add(fileItem);
         }
      }
   }

   static class SimplePrincipal implements Principal {
      String name = "";

      public SimplePrincipal(String name) {
         this.name = name;
      }

      @Override
      public String getName() {
         return this.name;
      }
   }

   static enum WAF_STATUS {
      BLOCKED,
      SUSPECTED;
   }

   public static enum ZsecAttributes {
      urlrule,
      live_window_throttles_key_map,
      waf_throttle_credit_score,
      waf_csp_nonce;
   }
}
