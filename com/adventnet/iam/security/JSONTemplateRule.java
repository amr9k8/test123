package com.adventnet.iam.security;

import com.zoho.security.api.Range;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

public class JSONTemplateRule {
   private String jsonTemplateName = null;
   private Map<String, ParameterRule> jsonKeyValueMap = new LinkedHashMap<>();
   private Map<String, ParameterRule> jsonParamNamesInRegexKeyValueMap = new LinkedHashMap<>();
   private static final Logger LOGGER = Logger.getLogger(JSONTemplateRule.class.getName());
   private static final String IAMARRAY = "IAMArray";
   public static final int DEFAULT_RANGE_EXTENSION = 10;
   public static final int THROW_ALL_JSON_ERRORS_MAX_COUNT = 20;
   private Map<String, String> jsonInnerTemplatesMap = new HashMap<>();
   private boolean hasSecretParam = false;
   private List<String> listOfJSONSecretParamNamesInRegex = new ArrayList<>();
   private List<String> listOfJSONSecretParamNamesInNonRegex = new ArrayList<>();
   private List<String> jsonKeyGroupList = new ArrayList<>();
   private ParameterRule extraJSONKeyRule = null;
   private boolean disableExtraJSONKey = false;
   private Boolean ignoreJSONExtraKey = null;
   private Map<Range, ParameterRule> jsonArrayIndexMap = new LinkedHashMap<>();
   private HashMap<String, String> customAttributes = null;
   private boolean continueOnError;
   private List<OrCriteriaRule> orCriteriaRules;
   private ParameterRule homogeneousArrayRule = null;
   private ParameterRule firstMandatoryKeyRule = null;

   public JSONTemplateRule(Element elem) {
      this.customAttributes = SecurityUtil.convertToMap(elem);
      String name = elem.getAttribute("name");
      if (SecurityUtil.isValid(name)) {
         this.jsonTemplateName = name;
      }

      String disableExtraJSONKey = elem.getAttribute("disable-extra-key");
      if (SecurityUtil.isValid(name)) {
         this.disableExtraJSONKey = "true".equalsIgnoreCase(disableExtraJSONKey);
      }

      String ignoreJSONExtraKey = elem.getAttribute("ignore-extrakey");
      if (SecurityUtil.isValid(ignoreJSONExtraKey)) {
         this.ignoreJSONExtraKey = "true".equalsIgnoreCase(ignoreJSONExtraKey);
      }

      if (this.disableExtraJSONKey && "true".equalsIgnoreCase(ignoreJSONExtraKey)) {
         throw new RuntimeException(
            "Invalid extrakey configuration :: Either disable-extra-key or ignore-extrakey attribute should be used for the JSONTemplate '"
               + this.jsonTemplateName
               + "'\n"
         );
      } else {
         this.continueOnError = "true".equalsIgnoreCase(elem.getAttribute("continue-onerror"));
         this.initKeyValueRule(elem);
         this.initExtraJSONKeyRule(elem);
         if (this.extraJSONKeyRule != null && (this.disableExtraJSONKey || "true".equalsIgnoreCase(ignoreJSONExtraKey))) {
            throw new RuntimeException(
               "Invalid extrakey configuration :: Either extrakey rule or disable/ignore-extrakey should be specified for the JSONTemplate '"
                  + this.jsonTemplateName
                  + "'\n"
            );
         }
      }
   }

   public JSONTemplateRule(List<ParameterRule> keyRules) {
      for (ParameterRule keyValueRule : keyRules) {
         this.addKeyValuerRule(keyValueRule);
         if (keyValueRule.getMinOccurrences() > 0 && this.firstMandatoryKeyRule == null) {
            this.firstMandatoryKeyRule = keyValueRule;
         }
      }
   }

   public JSONTemplateRule(List<ParameterRule> keyRules, ParameterRule extraKeyRule, boolean ignoreJSONExtraKey) {
      this(keyRules);
      this.ignoreJSONExtraKey = ignoreJSONExtraKey;
      this.extraJSONKeyRule = extraKeyRule;
      if (this.extraJSONKeyRule != null && ignoreJSONExtraKey) {
         throw new RuntimeException(
            "Invalid extrakey configuration :: Either extrakey rule or disable/ignore-extrakey should be specified for Dynamic JSONTemplate "
         );
      }
   }

   public String getName() {
      return this.jsonTemplateName;
   }

   public Map<String, String> getJSONInnerTemplatesMap() {
      return this.jsonInnerTemplatesMap;
   }

   public List<String> getListOfJSONSecretParamNamesInRegex() {
      return this.listOfJSONSecretParamNamesInRegex;
   }

   public List<String> getListOfJSONSecretParamNamesInNonRegex() {
      return this.listOfJSONSecretParamNamesInNonRegex;
   }

   public boolean hasSecretParam() {
      return this.hasSecretParam;
   }

   public void addKeyValuerRule(ParameterRule rule) {
      this.validateJSONParamRule(rule);
      Range index = null;
      this.initializeHomogeneousArrayRule(rule);
      String paramName = rule.getParamName();
      if (SecurityUtil.isValid(paramName)) {
         if (this.jsonKeyValueMap.containsKey(paramName) || this.jsonParamNamesInRegexKeyValueMap.containsKey(paramName)) {
            LOGGER.log(Level.SEVERE, " Duplicate <key... /> Configuration found , <key configuration rule :::: {0} ", rule.toString());
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         }

         if (rule.getJSONTemplate() != null && rule.getDataType().startsWith("JSON")) {
            this.jsonInnerTemplatesMap.put(paramName, rule.getJSONTemplate());
         }

         if (rule.isMaskingEnabled()
            && !this.listOfJSONSecretParamNamesInNonRegex.contains(paramName)
            && !this.listOfJSONSecretParamNamesInRegex.contains(paramName)) {
            if (rule.isParamNameInRegex()) {
               this.listOfJSONSecretParamNamesInRegex.add(paramName);
            } else {
               this.listOfJSONSecretParamNamesInNonRegex.add(paramName);
            }

            if (!this.hasSecretParam) {
               this.hasSecretParam = true;
            }
         }

         if (rule.isParamNameInRegex()) {
            this.jsonParamNamesInRegexKeyValueMap.put(paramName, rule);
         } else {
            this.jsonKeyValueMap.put(paramName, rule);
         }
      } else if (SecurityUtil.isValid(index = rule.getIndexRange())) {
         if (rule.isMaskingEnabled() && !this.hasSecretParam) {
            this.hasSecretParam = true;
         }

         this.jsonArrayIndexMap.put(index, rule);
      } else if (this.homogeneousArrayRule == null) {
         LOGGER.log(Level.SEVERE, " Either \"name\" or \"index\" must be defined under <jsontemplate> for <key configuration rule :::: {0} ", rule.toString());
         throw new IAMSecurityException("INVALID_CONFIGURATION");
      }
   }

   private void initializeHomogeneousArrayRule(ParameterRule rule) {
      if ("IAMArray".equals(rule.getParamName())) {
         LOGGER.log(
            Level.SEVERE,
            " <key name=\"IAMArray\" configuration is EOLed . Don't use IAMArray as a key name for JSONArray instead kindly use <value ...> based configuration"
         );
         throw new IAMSecurityException("INVALID_CONFIGURATION");
      } else {
         if ("value".equals(rule.ruleName) && rule.getIndexRange() == null) {
            this.homogeneousArrayRule = rule;
            if (rule.isMaskingEnabled() && !this.hasSecretParam) {
               this.hasSecretParam = true;
            }
         }
      }
   }

   public Map<String, ParameterRule> getKeyValueRule() {
      return this.jsonKeyValueMap;
   }

   public Map<String, ParameterRule> getParamNameRegexKeyValueRule() {
      return this.jsonParamNamesInRegexKeyValueMap;
   }

   public static JSONTemplateRule getKeyRule(String template) {
      return SecurityFilterProperties.getInstance(SecurityUtil.getCurrentRequest()).getJSONTemplateRule(template);
   }

   public static JSONTemplateRule getKeyRule(String webappName, String template) {
      return SecurityFilterProperties.getInstance(webappName).getJSONTemplateRule(template);
   }

   public ParameterRule getParameterRule(String paramName) {
      ParameterRule rule = this.jsonKeyValueMap.get(paramName);
      if (rule != null) {
         return rule;
      } else {
         for (ParameterRule pr : this.jsonParamNamesInRegexKeyValueMap.values()) {
            if (pr.getParamNameRegex().matcher(paramName).matches()) {
               return pr;
            }
         }

         return null;
      }
   }

   public ParameterRule getJSONArrayIndexRule(int currentArrayIndex) {
      for (Range indexRange : this.jsonArrayIndexMap.keySet()) {
         if (indexRange.contains(currentArrayIndex)) {
            return this.jsonArrayIndexMap.get(indexRange);
         }
      }

      return null;
   }

   public Map<Range, ParameterRule> getJsonArrayIndexMap() {
      return this.jsonArrayIndexMap;
   }

   public List<String> getJSONKeyGroupList() {
      return this.jsonKeyGroupList;
   }

   public void initKeyValueRule(Element element) {
      List<Element> keyValueList = RuleSetParser.getChildNodesByTagName(element, RuleSetParser.TagName.KEY.getValue());
      this.initKeyValueRule(keyValueList);
      List<Element> valueList = RuleSetParser.getChildNodesByTagName(element, RuleSetParser.TagName.VALUE.getValue());
      this.initKeyValueRule(valueList);
      this.validateJSONArrayIndexRuleRange();

      for (Element keysElem : RuleSetParser.getChildNodesByTagName(element, "keys")) {
         List<Element> orCriteriaElemList = RuleSetParser.getChildNodesByTagName(keysElem, "or-criteria");
         if (orCriteriaElemList.size() > 0) {
            this.orCriteriaRules = new ArrayList<>(orCriteriaElemList.size());

            for (Element orCriteriaElem : orCriteriaElemList) {
               OrCriteriaRule criteriaRule = null;

               try {
                  criteriaRule = new OrCriteriaRule(orCriteriaElem, RuleSetParser.TagName.KEY.getValue());
               } catch (RuntimeException var13) {
                  LOGGER.log(Level.SEVERE, "Error Msg : {0}, JsonTemplate Name : {1}", new Object[]{var13.getMessage(), this.jsonTemplateName});
                  throw new IAMSecurityException("INVALID_CONFIGURATION");
               }

               this.orCriteriaRules.add(criteriaRule);

               for (ParameterRule keyRule : criteriaRule.getParameterRules()) {
                  this.addKeyValuerRule(keyRule);
               }
            }
         }

         for (Element keyElem : RuleSetParser.getChildNodesByTagName(keysElem, RuleSetParser.TagName.KEY.getValue())) {
            this.addKeyValuerRule(new ParameterRule(keyElem));
         }
      }

      List<Element> nodeList = RuleSetParser.getChildNodesByTagName(element, "key-group");
      if (nodeList.size() > 0) {
         for (int i = 0; i < nodeList.size(); i++) {
            Node keyGroupNode = nodeList.get(i);
            if (keyGroupNode.getNodeType() == 1) {
               Element keyGroupElement = (Element)keyGroupNode;
               String keyGroupName = keyGroupElement.getAttribute("name");
               if (!SecurityUtil.isValid(keyGroupName)) {
                  throw new RuntimeException(
                     "Empty jsonkey-group name '" + keyGroupName + "' not allowed for the JSON template '" + this.jsonTemplateName + "' "
                  );
               }

               if (this.jsonKeyGroupList.contains(keyGroupName)) {
                  throw new RuntimeException(
                     "The JSON key-group name '" + keyGroupName + "' for the json template '" + this.jsonTemplateName + "' is already defined"
                  );
               }

               this.jsonKeyGroupList.add(keyGroupName);
            }
         }
      }
   }

   void initKeyValueRule(List<Element> keyValueList) {
      for (Element keyElem : keyValueList) {
         if (SecurityUtil.isValid(keyElem.getAttribute("allow-empty"))) {
            LOGGER.log(
               Level.SEVERE,
               " \"allow-empty\" configuration has been deprecated. kindly use \"allow-invalid\" for key/value - {0} in jsontemplate - {1} ",
               new Object[]{keyElem.getAttribute("name"), this.jsonTemplateName}
            );
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         }

         ParameterRule keyValueRule = new ParameterRule(keyElem);
         this.addKeyValuerRule(keyValueRule);
         if (keyValueRule.getMinOccurrences() > 0 && this.firstMandatoryKeyRule == null) {
            this.firstMandatoryKeyRule = keyValueRule;
         }
      }
   }

   public List<OrCriteriaRule> getOrCriteriaRules() {
      return this.orCriteriaRules;
   }

   private void validateJSONArrayIndexRuleRange() {
      Map<String, Integer> indexRuleCount = new HashMap<>();

      for (Range range : this.jsonArrayIndexMap.keySet()) {
         if (indexRuleCount.containsKey(range.getRangeNotation())) {
            if (!this.continueOnError) {
               LOGGER.log(
                  Level.SEVERE,
                  " Duplicate <key... /> Configuration found in <jsontemplate> : {0}, <key configuration rule :::: {1} ",
                  new Object[]{this.jsonTemplateName, this.jsonArrayIndexMap.get(range).toString()}
               );
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            }

            int count = indexRuleCount.get(range.getRangeNotation()) + 1;
            if (count > 3) {
               LOGGER.log(
                  Level.SEVERE,
                  "Number of index rules with same index range \"{0}\" exceeded the default limit \"3\" in jsontemplate config : \"{1}\"",
                  new Object[]{range.getRangeNotation(), this.jsonTemplateName}
               );
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            }

            indexRuleCount.put(range.getRangeNotation(), count);
         } else {
            indexRuleCount.put(range.getRangeNotation(), 1);
         }
      }
   }

   private static JSONObject checkForExtraKey(
      String paramName, JSONObject resultJSON, JSONObject inputJSON, JSONTemplateRule templateRule, boolean isThrowAllJSONError
   ) throws JSONException, IOException {
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      List<String> extraKeys = new ArrayList<>();
      List<String> ignoredExtraKeys = new ArrayList<>();
      SecurityLogRequestWrapper securedLogRequest = (SecurityLogRequestWrapper)SecurityUtil.getCurrentLogRequest();
      IAMSecurityException exception = null;
      SecurityFilterProperties filterProps = SecurityFilterProperties.getInstance(request);
      ParameterRule extraJSONKeyRule = templateRule.getExtraJSONKeyRule() == null ? filterProps.getExtraJSONKeyRule() : templateRule.getExtraJSONKeyRule();
      boolean isIgnoreJSONExtraKey = templateRule.isIgnoreJSONExtraKey() == null ? filterProps.isIgnoreJSONExtraKey() : templateRule.isIgnoreJSONExtraKey();
      boolean jsonExtraKeyRuleExist = extraJSONKeyRule != null
         && !templateRule.isDisableExtraJSONKey()
         && (templateRule.isIgnoreJSONExtraKey() == null || !templateRule.isIgnoreJSONExtraKey());

      for (String keyName : inputJSON.keySet()) {
         if (!resultJSON.has(keyName)) {
            if (jsonExtraKeyRuleExist) {
               LOGGER.log(Level.FINE, "JSON Extra Key validation : started");
               extraKeys.add(keyName);
               if (extraKeys.size() > extraJSONKeyRule.getLimit()) {
                  LOGGER.log(
                     Level.SEVERE,
                     "Extra key limit({0}) exceeded in json : {1} for the URI : {2}",
                     new Object[]{extraJSONKeyRule.getLimit(), extraKeys, request.getRequestURI()}
                  );
                  IAMSecurityException ex = new IAMSecurityException(
                     "EXCEEDS_EXTRA_KEY_LIMIT_IN_JSON",
                     request.getRequestURI(),
                     request.getRemoteAddr(),
                     request.getHeader("Referer"),
                     extraKeys.get(0),
                     extraJSONKeyRule
                  );
                  exception = addToExceptionList(exception, ex, JSONTemplateRule.JSON_ELEMENT_TYPE_INDICATOR.KEY, keyName, isThrowAllJSONError);
                  break;
               }

               try {
                  if ("".equals(keyName.trim())) {
                     invalidValueCheck(extraJSONKeyRule, request, SecurityFilterProperties.JSON_INVALID_VALUE_TYPE.EMPTYSTRING, null);
                  } else {
                     validateKeyValue(extraJSONKeyRule, keyName, keyName);
                  }

                  extraJSONKeyRule.setParamName(keyName);
                  resultJSON = validateJSONValue(inputJSON, resultJSON, extraJSONKeyRule, keyName, isThrowAllJSONError);
               } catch (IAMSecurityException var17) {
                  exception = addToExceptionList(exception, var17, JSONTemplateRule.JSON_ELEMENT_TYPE_INDICATOR.KEY, keyName, isThrowAllJSONError);
               }
            } else {
               if (!isIgnoreJSONExtraKey) {
                  IAMSecurityException ex = new IAMSecurityException(
                     "EXTRA_KEY_FOUND_IN_JSON", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), keyName, extraJSONKeyRule
                  );
                  exception = addToExceptionList(exception, ex, JSONTemplateRule.JSON_ELEMENT_TYPE_INDICATOR.KEY, keyName, isThrowAllJSONError);
                  break;
               }

               ignoredExtraKeys.add(keyName);
            }
         }
      }

      if (!extraKeys.isEmpty()) {
         if (extraJSONKeyRule.isMaskingEnabled()) {
            securedLogRequest.setExtraJSONKeys(templateRule.jsonTemplateName, extraKeys);
         }

         LOGGER.log(
            Level.WARNING,
            "Extra key \"{0}\" found in json template \"{1}\" for the URI : {2}",
            new Object[]{extraKeys, templateRule.getName(), request.getRequestURI()}
         );
      } else if (!ignoredExtraKeys.isEmpty()) {
         if (filterProps.isIgnoreExtraParamMaskingEnabled()) {
            securedLogRequest.setIgnoredExtraJSONKeys(templateRule.jsonTemplateName, ignoredExtraKeys);
         }

         LOGGER.log(
            Level.FINE,
            "Extra key \"{0}\" found in json template \"{1}\" that are ignored for validation for the URI : {2}",
            new Object[]{ignoredExtraKeys, templateRule.getName(), request.getRequestURI()}
         );
      }

      if (exception != null) {
         throw exception;
      } else {
         return resultJSON;
      }
   }

   private boolean isDisableExtraJSONKey() {
      return this.disableExtraJSONKey;
   }

   private Boolean isIgnoreJSONExtraKey() {
      return this.ignoreJSONExtraKey;
   }

   private void initExtraJSONKeyRule(Element element) {
      List<Element> nodeList = RuleSetParser.getChildNodesByTagName(element, "extrakey");
      if (nodeList.size() != 0) {
         int nodeListLength = nodeList.size();
         if (nodeListLength == 1) {
            Node node = nodeList.get(0);
            if (node.getNodeType() == 1) {
               Element extraJSONKeyElement = (Element)node;
               this.extraJSONKeyRule = new ParameterRule(extraJSONKeyElement);
            }
         } else if (nodeListLength > 1) {
            throw new RuntimeException("More than one extra key configuration found for jsontemplate");
         }
      }
   }

   public ParameterRule getExtraJSONKeyRule() {
      return this.extraJSONKeyRule;
   }

   public static JSONArray validateJSONArray(String paramName, String paramValue, String template) throws JSONException, IOException {
      ParameterRule paramRule = new ParameterRule();
      paramRule.setParamName(paramName);
      paramRule.setJSONTemplate(template);
      paramRule.setArraysizeInRange(paramRule.getArraySize());
      return validateJSONArray(paramValue, paramRule);
   }

   public static JSONArray validateJSONArray(String paramName, JSONArray reqJSONArray, String template) throws JSONException, IOException {
      ParameterRule paramRule = new ParameterRule();
      paramRule.setParamName(paramName);
      paramRule.setJSONTemplate(template);
      paramRule.setArraysizeInRange(paramRule.getArraySize());
      return validateJSONArray(reqJSONArray, paramRule, false);
   }

   public static JSONArray validateJSONArray(String paramValue, ParameterRule paramRule) throws JSONException, IOException {
      if (paramRule.isThrowAllJSONError()) {
         SecurityUtil.resetThrowAllJSONErrorsCount();
      }

      return validateJSONArray(SecurityFilterProperties.getJsonLibrary().desJSONArray(paramValue), paramRule, paramRule.isThrowAllJSONError());
   }

   public static JSONArray validateJSONArray(JSONArray reqJSONArray, ParameterRule paramRule) throws JSONException, IOException {
      if (paramRule.isThrowAllJSONError()) {
         SecurityUtil.resetThrowAllJSONErrorsCount();
      }

      return validateJSONArray(reqJSONArray, paramRule, paramRule.isThrowAllJSONError());
   }

   private static JSONArray validateJSONArray(JSONArray reqJSONArray, ParameterRule paramRule, boolean isThrowAllJSONError) throws JSONException, IOException {
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      SecurityFilterProperties filterConfig = SecurityFilterProperties.getInstance(request);
      ActionRule actionRule = ((SecurityRequestWrapper)request).getURLActionRule();
      String paramName = paramRule.getParamName();
      String staticTemplateName = paramRule.getJSONTemplate();
      JSONTemplateRule jsonTemplateRule = null;
      int elementIndex = -1;
      boolean encryptionEnabled = actionRule != null && actionRule.isRequestPartialPayloadEncryptionEnabled();
      JSONArray resultJSONArray = new WrappedJSONArray(encryptionEnabled);
      IAMSecurityException exception = null;

      try {
         if (SecurityUtil.isValid(staticTemplateName)) {
            jsonTemplateRule = getValidJSONTemplateRule(paramName, paramRule.getJSONTemplate());
         }

         if (paramRule.isDynamicJSONTemplate()) {
            jsonTemplateRule = SecurityFilterProperties.getInstance(request)
               .getSecurityProvider()
               .getDynamicJSONTemplateRule(request, paramRule.getParamName(), null);
         }

         if (paramRule.isArraySizeConfigured() || jsonTemplateRule != null && jsonTemplateRule.jsonArrayIndexMap.isEmpty()) {
            checkForJSONArraySize(reqJSONArray.length(), paramRule);
         }

         if (reqJSONArray.length() == 0) {
            invalidValueCheck(paramRule, request, SecurityFilterProperties.JSON_INVALID_VALUE_TYPE.EMPTYARRAY, null);
            return resultJSONArray;
         }

         Object jsonArrayElement = null;
         String jsonArrayElementStringValue = null;
         String dynamicKey = paramRule.getTemplateParam();

         for (int i = 0; i < reqJSONArray.length(); i++) {
            try {
               elementIndex = i;
               jsonArrayElement = reqJSONArray.get(i);
               if (dynamicKey != null && jsonArrayElement instanceof JSONObject && ((JSONObject)jsonArrayElement).has(dynamicKey)) {
                  Object resultObj = validateJSONObject((JSONObject)jsonArrayElement, null, paramRule, isThrowAllJSONError);
                  Object decryptedValue = ParameterRule.getDecryptedValue(resultObj);
                  Object encryptedValue = null;
                  if (decryptedValue != null) {
                     encryptedValue = resultObj;
                     resultObj = decryptedValue;
                  }

                  ((WrappedJSONArray)resultJSONArray).put(resultObj, encryptedValue);
               } else {
                  if (jsonTemplateRule == null) {
                     LOGGER.log(
                        Level.SEVERE,
                        "Incomplete Template Configuration is found for JSONArray \"{0}\" , kindly define a \"index\" based configuration for element at index : {1}   ",
                        new Object[]{paramName, i}
                     );
                     throw new IAMSecurityException(
                        "INVALID_CONFIGURATION", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, paramRule
                     );
                  }

                  ParameterRule valueRule = jsonTemplateRule.getJSONArrayRule();
                  if (valueRule == null) {
                     valueRule = jsonTemplateRule.getJSONArrayIndexRule(i);
                  }

                  if (valueRule != null) {
                     jsonArrayElementStringValue = jsonArrayElement.toString();
                     jsonArrayElementStringValue = valueRule.isContentReplacementEnabled()
                        ? valueRule.matchAndReplace((SecurityRequestWrapper)request, paramName, jsonArrayElementStringValue)
                        : jsonArrayElementStringValue;
                     String trimmedValue = jsonArrayElementStringValue.trim();
                     boolean isEmpty = "".equals(trimmedValue);
                     if (!isEmpty && !reqJSONArray.isNull(i)) {
                        Object encryptedValue = null;
                        Object validatedValue = validateValueWithIndexRule(
                           request,
                           jsonArrayElement,
                           jsonArrayElementStringValue,
                           jsonTemplateRule,
                           paramRule.getParamName(),
                           i,
                           valueRule,
                           isThrowAllJSONError
                        );
                        Object decryptedValue = ParameterRule.getDecryptedValue(validatedValue);
                        if (decryptedValue != null) {
                           encryptedValue = validatedValue;
                           validatedValue = decryptedValue;
                        } else if (encryptionEnabled && valueRule.isEncryptedParam()) {
                           encryptedValue = jsonArrayElement;
                        }

                        ((WrappedJSONArray)resultJSONArray).put(validatedValue, encryptedValue);
                     } else if (isEmpty) {
                        invalidValueCheck(valueRule, request, SecurityFilterProperties.JSON_INVALID_VALUE_TYPE.EMPTYSTRING, paramName);
                        resultJSONArray.put(valueRule.isTrim(request) ? trimmedValue : jsonArrayElementStringValue);
                     } else {
                        invalidValueCheck(valueRule, request, SecurityFilterProperties.JSON_INVALID_VALUE_TYPE.JSONNULL, paramName);
                        resultJSONArray.put(JSONObject.NULL);
                     }
                  } else {
                     if (!(jsonArrayElement instanceof JSONObject)) {
                        LOGGER.log(
                           Level.SEVERE,
                           "Extra value is found inside JSONArray \"{0}\" , kindly define a \"index\" based configuration for extra-value at index : {1}   ",
                           new Object[]{paramName, i}
                        );
                        throw new IAMSecurityException(
                           "EXTRA_VALUE_FOUND_IN_JSONARRAY", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName
                        );
                     }

                     Object resultObj = validateJSONObject((JSONObject)jsonArrayElement, jsonTemplateRule, paramRule, isThrowAllJSONError);
                     Object decryptedValue = ParameterRule.getDecryptedValue(resultObj);
                     Object encryptedValue = null;
                     if (decryptedValue != null) {
                        encryptedValue = resultObj;
                        resultObj = decryptedValue;
                     }

                     ((WrappedJSONArray)resultJSONArray).put(resultObj, encryptedValue);
                  }
               }
            } catch (IAMSecurityException var23) {
               String indexAsString = elementIndex > -1 ? Integer.toString(elementIndex) : null;
               exception = addToExceptionList(exception, var23, JSONTemplateRule.JSON_ELEMENT_TYPE_INDICATOR.INDEX, indexAsString, isThrowAllJSONError);
            }
         }
      } catch (IAMSecurityException var24) {
         if (!isThrowAllJSONError) {
            String indexAsString = elementIndex > -1 ? Integer.toString(elementIndex) : null;
            generateAndUpdateJSONStackTrace(var24.getErrorInfo(), JSONTemplateRule.JSON_ELEMENT_TYPE_INDICATOR.INDEX, indexAsString);
         }

         throw var24;
      }

      if (exception != null) {
         throw exception;
      } else {
         return resultJSONArray;
      }
   }

   private static Object validateValueWithIndexRule(
      HttpServletRequest request,
      Object value,
      String valueAsString,
      JSONTemplateRule templateRule,
      String keyName,
      int currentIndex,
      ParameterRule valueRule,
      boolean isThrowAllJSONError
   ) throws JSONException, IOException {
      if (templateRule.continueOnError()) {
         valueAsString = valueAsString.trim();
         boolean isJsonValue = valueAsString.startsWith("{") || valueAsString.startsWith("[");
         IAMSecurityException ex = null;
         int retryCount = 0;

         for (Entry<Range, ParameterRule> entry : templateRule.getJsonArrayIndexMap().entrySet()) {
            if (entry.getKey().contains(currentIndex)) {
               ParameterRule indexRule = entry.getValue();

               try {
                  return validateKeyValue(request, value, valueAsString, indexRule, keyName, isThrowAllJSONError);
               } catch (IAMSecurityException var15) {
                  if (isJsonValue && isTemplateDefinedJSONType(indexRule) || ++retryCount == 3) {
                     throw var15;
                  }

                  LOGGER.log(
                     Level.FINE,
                     "Exception : {0} occurred while trying to validate the value : {1} against the index rule : {2}. As continue-onerror=true is set, so going to re-try with next best-matched index rule",
                     new Object[]{var15.getErrorCode(), indexRule.getParameterValueForLogging(valueAsString, keyName), indexRule}
                  );
                  ex = var15;
               }
            }
         }

         if (ex != null) {
            throw ex;
         }
      }

      return validateKeyValue(request, value, valueAsString, valueRule, keyName, isThrowAllJSONError);
   }

   private static void checkForJSONArraySize(int inputJSONArraySize, ParameterRule paramRule) {
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      Range<Integer> range = paramRule.getArraysizeInRange();
      if (!range.contains(inputJSONArraySize)) {
         LOGGER.log(
            Level.SEVERE,
            "The size of the jsonarray parameter \"{0}\" is out of the configured range in the request URL : \"{1}\". InputArraySize : {2}, ConfiguredArraySize : {3}, ParameterRule : {4}",
            new Object[]{paramRule.getParamName(), request.getRequestURI(), inputJSONArraySize, paramRule.getArraySize(), paramRule}
         );
         throw new IAMSecurityException(
            "ARRAY_SIZE_OUT_OF_RANGE", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramRule.getParamName(), paramRule
         );
      }
   }

   public static JSONObject validateJSONObject(String paramName, String parameterValue, String template) throws JSONException, IOException {
      ParameterRule paramRule = new ParameterRule();
      paramRule.setParamName(paramName);
      paramRule.setJSONTemplate(template);
      return validateJSONObject(SecurityFilterProperties.getJsonLibrary().desJSONObject(parameterValue), getKeyRule(template), paramRule, false);
   }

   public static JSONObject validateJSONObject(String paramName, JSONObject requestJSONObj, String template) throws JSONException, IOException {
      ParameterRule paramRule = new ParameterRule();
      paramRule.setParamName(paramName);
      paramRule.setJSONTemplate(template);
      return validateJSONObject(requestJSONObj, getKeyRule(template), paramRule, false);
   }

   public static JSONObject validateJSONObject(String parameterValue, ParameterRule paramRule) throws JSONException, IOException {
      if (paramRule.isThrowAllJSONError()) {
         SecurityUtil.resetThrowAllJSONErrorsCount();
      }

      return validateJSONObject(
         SecurityFilterProperties.getJsonLibrary().desJSONObject(parameterValue),
         getKeyRule(paramRule.getJSONTemplate()),
         paramRule,
         paramRule.isThrowAllJSONError()
      );
   }

   public static JSONObject validateJSONObject(JSONObject requestJSONObj, ParameterRule paramRule) throws JSONException, IOException {
      if (paramRule.isThrowAllJSONError()) {
         SecurityUtil.resetThrowAllJSONErrorsCount();
      }

      return validateJSONObject(requestJSONObj, getKeyRule(paramRule.getJSONTemplate()), paramRule, paramRule.isThrowAllJSONError());
   }

   private static JSONObject validateJSONObject(JSONObject requestJSONObj, JSONTemplateRule templateRule, ParameterRule paramRule, boolean isThrowAllJSONError) throws JSONException, IOException {
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      ActionRule actionRule = ((SecurityRequestWrapper)request).getURLActionRule();
      JSONObject resultObj = null;
      String elementName = null;
      IAMSecurityException exception = null;

      try {
         JSONTemplateRule resolvedTemplateRule = resolveTemplateSelection(request, requestJSONObj, paramRule);
         actionRule.setJSONSecretParam(resolvedTemplateRule);
         boolean encryptionEnabled = actionRule != null && actionRule.isRequestPartialPayloadEncryptionEnabled();
         resultObj = new WrappedJSONObject(encryptionEnabled);
         if (resolvedTemplateRule != templateRule && paramRule.getTemplateParam() != null) {
            String dynamicKey = paramRule.getTemplateParam();
            String dynamicKeyValue = requestJSONObj.get(dynamicKey).toString();
            dynamicKeyValue = paramRule.getTemplatePrefix() != null ? paramRule.getTemplatePrefix() + "." + dynamicKeyValue : dynamicKeyValue;
            if (getKeyRule(dynamicKeyValue) != null || SecurityUtil.isValid(paramRule.getDynamicTemplateKeyRegex())) {
               resultObj.put(dynamicKey, requestJSONObj.get(dynamicKey));
            }
         }

         templateRule = resolvedTemplateRule;
         if (resolvedTemplateRule.getOrCriteriaRules() != null && isEnabledMinOccurrenceCheck(request)) {
            for (OrCriteriaRule criteriaRule : resolvedTemplateRule.getOrCriteriaRules()) {
               int noOfOccurrences = 0;
               List<String> mandatoryKeys = new ArrayList<>();

               for (ParameterRule keyRule : criteriaRule.getParameterRules()) {
                  if (requestJSONObj.has(keyRule.getParamName())) {
                     noOfOccurrences++;
                  }

                  mandatoryKeys.add(keyRule.getParamName());
               }

               if (criteriaRule.getMinOccurrences() > noOfOccurrences) {
                  if (noOfOccurrences == 0) {
                     LOGGER.log(
                        Level.SEVERE,
                        "Expecting one of the keys \"{0}\" configured in jsontemplate : \"{1}\", Criteria Rule is : \n{2}",
                        new Object[]{mandatoryKeys.toString(), resolvedTemplateRule.getName(), criteriaRule.toString()}
                     );
                  } else {
                     LOGGER.log(
                        Level.SEVERE,
                        "The Occurrences of the keys \"{0}\" configured in jsontemplate : \"{1}\" are less than the minimum occurances configured in the Criteria rule :\n{2}",
                        new Object[]{mandatoryKeys.toString(), resolvedTemplateRule.getName(), criteriaRule.toString()}
                     );
                  }

                  throw new IAMSecurityException(
                     "LESS_THAN_MIN_OCCURANCE",
                     request.getRequestURI(),
                     request.getRemoteAddr(),
                     request.getHeader("Referer"),
                     mandatoryKeys.toString(),
                     noOfOccurrences,
                     null
                  );
               }
            }
         }

         SecurityFilterProperties filterProps = SecurityFilterProperties.getInstance(request);
         if (requestJSONObj.length() != 0) {
            Collection<ParameterRule> jsonParamRules = resolvedTemplateRule.getKeyValueRule().values();
            Collection<ParameterRule> jsonParamNameRegexParamRules = resolvedTemplateRule.getParamNameRegexKeyValueRule().values();

            for (ParameterRule jsonParamRule : jsonParamRules) {
               String keyName = jsonParamRule.getParamName();
               elementName = keyName;

               try {
                  if (requestJSONObj.has(keyName) && !resultObj.has(keyName)) {
                     resultObj = validateJSONValue(requestJSONObj, resultObj, jsonParamRule, keyName, isThrowAllJSONError);
                  } else {
                     checkForMinOccurrence(request, 0, jsonParamRule, keyName, templateRule.getName());
                  }
               } catch (IAMSecurityException var26) {
                  exception = addToExceptionList(exception, var26, JSONTemplateRule.JSON_ELEMENT_TYPE_INDICATOR.KEY, keyName, isThrowAllJSONError);
                  resultObj.put(keyName, "");
               }
            }

            for (ParameterRule jsonParamNameRegexRule : jsonParamNameRegexParamRules) {
               int noOfOccurrence = 0;
               int maxOccurrences = jsonParamNameRegexRule.getMaxOccurrences();
               String keyName = jsonParamNameRegexRule.getParamName();
               RegexRule regexRule = filterProps.getRegexRule(keyName);
               boolean isMaxOccurExceeded = false;

               for (String name : requestJSONObj.keySet()) {
                  elementName = name;
                  if (!resultObj.has(name) && SecurityUtil.matchPattern(name, regexRule)) {
                     noOfOccurrence++;

                     try {
                        if (isMaxOccurExceeded) {
                           resultObj.put(elementName, "");
                        } else {
                           if (!filterProps.isEnabledIndividualOccurrenceCheckForDynamicParams() && maxOccurrences != -1 && noOfOccurrence > maxOccurrences) {
                              isMaxOccurExceeded = true;
                              LOGGER.log(
                                 Level.SEVERE,
                                 "Number of keys matched against name-regex key \"{0}\" are more than the maximum occurrences \"{1}\" configured in jsontemplate \"{2}\"",
                                 new Object[]{jsonParamNameRegexRule.getParamName(), maxOccurrences, templateRule.getName()}
                              );
                              throw new IAMSecurityException(
                                 "MORE_THAN_MAX_OCCURANCE",
                                 request.getRequestURI(),
                                 request.getRemoteAddr(),
                                 request.getHeader("Referer"),
                                 name,
                                 noOfOccurrence,
                                 jsonParamNameRegexRule
                              );
                           }

                           resultObj = validateJSONValue(requestJSONObj, resultObj, jsonParamNameRegexRule, name, isThrowAllJSONError);
                        }
                     } catch (IAMSecurityException var25) {
                        exception = addToExceptionList(exception, var25, JSONTemplateRule.JSON_ELEMENT_TYPE_INDICATOR.KEY, name, isThrowAllJSONError);
                        resultObj.put(name, "");
                     }
                  }
               }

               try {
                  if (filterProps.isEnabledIndividualOccurrenceCheckForDynamicParams()) {
                     if (isJSONKeyRequired(request, jsonParamNameRegexRule) && noOfOccurrence == 0) {
                        LOGGER.log(Level.SEVERE, "The Key = \"{0}\" occurrence is less than the minimum occurrence", keyName);
                        throw new IAMSecurityException(
                           "LESS_THAN_MIN_OCCURANCE",
                           request.getRequestURI(),
                           request.getRemoteAddr(),
                           request.getHeader("Referer"),
                           keyName,
                           jsonParamNameRegexRule
                        );
                     }
                  } else {
                     checkForMinOccurrence(request, noOfOccurrence, jsonParamNameRegexRule, keyName, templateRule.getName());
                  }
               } catch (IAMSecurityException var24) {
                  exception = addToExceptionList(exception, var24, JSONTemplateRule.JSON_ELEMENT_TYPE_INDICATOR.KEY, keyName, isThrowAllJSONError);
               }
            }

            elementName = null;
            resultObj = checkForExtraKey(paramRule.getParamName(), resultObj, requestJSONObj, templateRule, isThrowAllJSONError);
         } else {
            if (filterProps.isEnabledMinOccurrenceCheckForEmptyJsonObject() && resolvedTemplateRule.getFirstMandatoryKeyRule() != null) {
               checkForMinOccurrence(
                  request,
                  0,
                  resolvedTemplateRule.getFirstMandatoryKeyRule(),
                  resolvedTemplateRule.getFirstMandatoryKeyRule().getParamName(),
                  resolvedTemplateRule.getName()
               );
            }

            invalidValueCheck(paramRule, request, SecurityFilterProperties.JSON_INVALID_VALUE_TYPE.EMPTYOBJECT, null);
         }
      } catch (IAMSecurityException var27) {
         if (!isThrowAllJSONError) {
            generateAndUpdateJSONStackTrace(var27.getErrorInfo(), JSONTemplateRule.JSON_ELEMENT_TYPE_INDICATOR.KEY, elementName);
            throw var27;
         }

         exception = addToExceptionList(exception, var27, JSONTemplateRule.JSON_ELEMENT_TYPE_INDICATOR.KEY, elementName, isThrowAllJSONError);
         throw exception;
      }

      if (exception != null) {
         throw exception;
      } else {
         return resultObj;
      }
   }

   private static void checkForMinOccurrence(HttpServletRequest request, int noOfOccurrence, ParameterRule keyRule, String keyName, String templateName) {
      if (isJSONKeyRequired(request, keyRule) && noOfOccurrence < keyRule.getMinOccurrences()) {
         LOGGER.log(
            Level.SEVERE,
            "Number of keys matched against key = \"{0}\" are less than the minimum occurrences \"{1}\" configured in jsontemplate \"{2}\"",
            new Object[]{keyName, keyRule.getMinOccurrences(), templateName}
         );
         throw new IAMSecurityException(
            "LESS_THAN_MIN_OCCURANCE", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), keyName, noOfOccurrence, keyRule
         );
      }
   }

   private void validateJSONParamRule(ParameterRule jsonParamRule) {
      if (!SecurityUtil.isValid(jsonParamRule.xssValidation)
         && !SecurityUtil.isValid(jsonParamRule.getDataType())
         && !SecurityUtil.isValid(jsonParamRule.getAllowedValueRegex())) {
         throw new RuntimeException(
            "Invalid security configuration - \"XSS\" or \"TYPE\" or \"REGEX\" is mandatory for the key '"
               + jsonParamRule.getParamName()
               + "' in jsontemplate '"
               + this.jsonTemplateName
               + "'"
         );
      }
   }

   public static JSONTemplateRule getValidJSONTemplateRule(String paramName, String template) {
      JSONTemplateRule keyRule = getKeyRule(template);
      if (keyRule == null) {
         HttpServletRequest request = SecurityUtil.getCurrentRequest();
         LOGGER.log(Level.SEVERE, "The jsontemplate Rule for the template = {0} is not defined ", template);
         throw new IAMSecurityException(
            "JSON_TEMPLATE_RULE_NOT_DEFINED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName
         );
      } else {
         return keyRule;
      }
   }

   static JSONTemplateRule resolveTemplateSelection(HttpServletRequest request, JSONObject requestJSONObj, ParameterRule paramRule) {
      String dynamicTemplateParam = null;
      String dynamicTemplateValue = null;
      JSONTemplateRule templateRule = null;
      if ((dynamicTemplateParam = paramRule.getTemplateParam()) != null) {
         if (requestJSONObj.has(dynamicTemplateParam)) {
            dynamicTemplateValue = requestJSONObj.get(dynamicTemplateParam).toString();
            if (SecurityUtil.isValid(paramRule.getDynamicTemplateKeyRegex())) {
               validateDynamicTemplateValue((SecurityRequestWrapper)request, dynamicTemplateValue, paramRule);
            }

            String dynamicTemplateprefix = null;
            if ((dynamicTemplateprefix = paramRule.getTemplatePrefix()) != null) {
               dynamicTemplateValue = dynamicTemplateprefix + "." + dynamicTemplateValue;
            }

            templateRule = getKeyRule(dynamicTemplateValue);
            if (templateRule == null && paramRule.getJSONTemplate() == null) {
               LOGGER.log(
                  Level.SEVERE,
                  "No template rule found for the value of the templateParam key {0}, also no static jsontemplate configured for the rule {1} ",
                  new Object[]{dynamicTemplateParam, paramRule}
               );
               throw new IAMSecurityException(
                  "JSON_TEMPLATE_RULE_NOT_DEFINED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramRule.getParamName()
               );
            }
         } else if (paramRule.getJSONTemplate() == null) {
            LOGGER.log(
               Level.SEVERE, "expected \"templateParam\" key :\"{0}\" is not present in the JSONObject for {1}", new Object[]{dynamicTemplateParam, paramRule}
            );
            LOGGER.log(Level.INFO, "Dynamic JSON Template Format : \"${templateParam}_Prefix_StaticTemplate\"");
            throw new IAMSecurityException(
               "LESS_THAN_MIN_OCCURANCE", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), dynamicTemplateParam, paramRule
            );
         }
      }

      if (!paramRule.isDynamicJSONTemplate()) {
         templateRule = templateRule == null ? getValidJSONTemplateRule(paramRule.getParamName(), paramRule.getJSONTemplate()) : templateRule;
      } else {
         templateRule = SecurityFilterProperties.getInstance(request)
            .getSecurityProvider()
            .getDynamicJSONTemplateRule(request, paramRule.getParamName(), requestJSONObj.keySet());
         if (templateRule == null) {
            LOGGER.log(Level.SEVERE, "No jsontemplate rule provided for param :\"{0}\" configured as dynamic-json-template", paramRule.getParamName());
            throw new IAMSecurityException(
               "JSON_TEMPLATE_RULE_NOT_DEFINED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramRule.getParamName()
            );
         }
      }

      return templateRule;
   }

   private static void validateDynamicTemplateValue(SecurityRequestWrapper request, String dynamicTemplateValue, ParameterRule paramRule) {
      String dynamicTemplateRegex = paramRule.getDynamicTemplateKeyRegex();
      if (dynamicTemplateRegex != null) {
         SecurityFilterProperties filterConfig = SecurityFilterProperties.getInstance(request);
         RegexRule regexRule = filterConfig.getRegexRule(dynamicTemplateRegex);
         if (!SecurityUtil.matchPattern(dynamicTemplateValue, regexRule)) {
            LOGGER.log(
               Level.SEVERE,
               "Template value : \"{0}\" for the Key : \"{1}\" does not matches the configured pattern : \"{2}\" ",
               new Object[]{dynamicTemplateValue, paramRule.getTemplateParam(), regexRule.getPattern().toString()}
            );
            throw new IAMSecurityException(
               "PATTERN_NOT_MATCHED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramRule.getTemplateParam()
            );
         }
      }
   }

   private static JSONObject validateJSONValue(
      JSONObject requestJSONObj, JSONObject resultObj, ParameterRule jsonParamRule, String keyName, boolean isThrowAllJSONError
   ) throws JSONException, IOException {
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      Object value = requestJSONObj.get(keyName);
      String valueAsString = value.toString();
      valueAsString = jsonParamRule.isContentReplacementEnabled()
         ? jsonParamRule.matchAndReplace((SecurityRequestWrapper)request, keyName, valueAsString)
         : valueAsString;
      String trimmedValue = valueAsString.trim();
      boolean isEmpty = "".equals(trimmedValue);
      if (!isEmpty && !requestJSONObj.isNull(keyName)) {
         ActionRule actionRule = ((SecurityRequestWrapper)request).getURLActionRule();
         boolean encryptionEnabled = actionRule != null && actionRule.isRequestPartialPayloadEncryptionEnabled();
         Object encryptedValue = null;
         Object validatedValue = validateKeyValue(request, value, valueAsString, jsonParamRule, keyName, isThrowAllJSONError);
         Object decryptedValue = ParameterRule.getDecryptedValue(validatedValue);
         if (decryptedValue != null) {
            encryptedValue = validatedValue;
            validatedValue = decryptedValue;
         } else if (encryptionEnabled && jsonParamRule.isEncryptedParam()) {
            encryptedValue = valueAsString;
         }

         ((WrappedJSONObject)resultObj).put(keyName, validatedValue, encryptedValue);
      } else if (isEmpty) {
         invalidValueCheck(jsonParamRule, request, SecurityFilterProperties.JSON_INVALID_VALUE_TYPE.EMPTYSTRING, null);
         resultObj.put(keyName, jsonParamRule.isTrim(request) ? trimmedValue : valueAsString);
      } else {
         invalidValueCheck(jsonParamRule, request, SecurityFilterProperties.JSON_INVALID_VALUE_TYPE.JSONNULL, null);
         resultObj.put(keyName, JSONObject.NULL);
      }

      return resultObj;
   }

   private static Object validateKeyValue(
      HttpServletRequest request, Object value, String valueAsString, ParameterRule keyRule, String keyName, boolean isThrowAllJSONError
   ) throws JSONException, IOException {
      Object resultObject = null;
      if (isTemplateDefinedJSONType(keyRule)) {
         if (!keyRule.isEncryptedParam() && keyRule.decrypt_label == null && !keyRule.isDeltaContent()) {
            keyRule.checkParamValueLength(request, keyName, valueAsString);
            ((SecurityRequestWrapper)request).getURLActionRule().setJSONSecretParam(getKeyRule(keyRule.getJSONTemplate()));
            String dataType = keyRule.getDataType();
            if ("JSONObject|JSONArray".equals(dataType)) {
               dataType = valueAsString.trim().startsWith("{") ? "JSONObject" : "JSONArray";
            }

            try {
               if ("JSONObject".equals(dataType)) {
                  JSONObject inputJSONObj = value instanceof JSONObject
                     ? (JSONObject)value
                     : SecurityFilterProperties.getJsonLibrary().desJSONObject(valueAsString);
                  resultObject = validateJSONObject(inputJSONObj, getKeyRule(keyRule.getJSONTemplate()), keyRule, isThrowAllJSONError);
               } else {
                  JSONArray inputJSONArray = value instanceof JSONArray
                     ? (JSONArray)value
                     : SecurityFilterProperties.getJsonLibrary().desJSONArray(valueAsString);
                  resultObject = validateJSONArray(inputJSONArray, keyRule, isThrowAllJSONError);
               }
            } catch (IOException | JSONException var9) {
               LOGGER.log(
                  Level.SEVERE,
                  "\n Unable to parse String : \"{0}\" to : {1}",
                  new Object[]{keyRule.getParameterValueForLogging(valueAsString, keyName), dataType}
               );
               throw new IAMSecurityException(
                  "JSON_PARSE_ERROR", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), keyName, keyRule
               );
            }
         } else {
            valueAsString = keyRule.validateParamValue((SecurityRequestWrapper)request, keyName, valueAsString, keyRule);
            resultObject = getDataTypeValue(valueAsString, keyRule.getDataType());
         }
      } else {
         valueAsString = validateKeyValue(keyRule, keyName, valueAsString);
         resultObject = getDataTypeValue(valueAsString, keyRule.getDataType());
      }

      return resultObject;
   }

   static boolean isTemplateDefinedJSONType(ParameterRule paramRule) {
      return (paramRule.getJSONTemplate() != null || paramRule.getTemplateParam() != null || paramRule.isDynamicJSONTemplate())
         && paramRule.getDataType().startsWith("JSON");
   }

   private static String validateKeyValue(ParameterRule jsonParamRule, String keyName, String jsonValue) {
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      return jsonParamRule.xssValidation != null && XSSTransitionUtil.getXssvalidationTransition().get() != null
         ? SecurityUtil.filterXSS((SecurityRequestWrapper)request, jsonValue, XSSTransitionUtil.getXssvalidationTransition().get())
         : jsonParamRule.validateParamValue((SecurityRequestWrapper)request, keyName, jsonValue, jsonParamRule);
   }

   private static boolean isJSONKeyRequired(HttpServletRequest request, ParameterRule parRule) {
      return parRule.getMinOccurrences() > 0 && isEnabledMinOccurrenceCheck(request);
   }

   private static boolean isEnabledMinOccurrenceCheck(HttpServletRequest request) {
      ActionRule rule = ((SecurityRequestWrapper)request).getURLActionRule();
      boolean isPutCheckDisabled = SecurityFilterProperties.getInstance(request).isPutMinoccurCheckDisabled();
      return rule == null || (!isPutCheckDisabled || !rule.isPutURL()) && ParameterRule.isEnabledMinOccurrenceCheck((SecurityRequestWrapper)request, rule);
   }

   static void invalidValueCheck(
      ParameterRule jsonParamRule, HttpServletRequest request, SecurityFilterProperties.JSON_INVALID_VALUE_TYPE invalidToken, String parentKeyName
   ) {
      if (!jsonParamRule.isInvalidAllowed() && SecurityFilterProperties.getInstance(request).isInvalidJSONContentBlocked(invalidToken)) {
         String keyName = jsonParamRule.getParamName();
         keyName = SecurityUtil.isValid(keyName) ? keyName : parentKeyName;
         LOGGER.log(
            Level.SEVERE,
            " \"{0}\" as a value is not allowed for the json param \"{1}\" in the request url \"{2}\" ",
            new Object[]{invalidToken.getValue(), keyName, request.getRequestURI()}
         );
         throw new IAMSecurityException(
            "INVALID_VALUE_NOT_ALLOWED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), keyName, jsonParamRule
         );
      }
   }

   /** @deprecated */
   public static Object getDataTypeValues(String value, String dataType) throws JSONException, IOException {
      return getDataTypeValue(value, dataType);
   }

   public static Object getDataTypeValue(String value, String dataType) throws JSONException, IOException {
      if (value.length() != 0 && dataType != null && dataType.length() != 0 && !dataType.startsWith("cleartext:")) {
         Object retValue = null;
         if ("long".equals(dataType)) {
            retValue = Long.parseLong(value);
         } else if ("int".equals(dataType)) {
            retValue = Integer.parseInt(value);
         } else if ("float".equals(dataType)) {
            retValue = Float.parseFloat(value);
         } else if ("double".equals(dataType)) {
            retValue = Double.parseDouble(value);
         } else if ("short".equals(dataType)) {
            retValue = Short.parseShort(value);
         } else if ("char".equals(dataType)) {
            if (value.length() == 1) {
               retValue = value;
            }
         } else if ("boolean".equals(dataType)) {
            retValue = Boolean.parseBoolean(value);
         } else if (dataType.startsWith("JSON")) {
            retValue = value.trim().startsWith("{")
               ? SecurityFilterProperties.getJsonLibrary().desJSONObject(value)
               : SecurityFilterProperties.getJsonLibrary().desJSONArray(value);
         } else {
            retValue = value;
         }

         return retValue;
      } else {
         return value;
      }
   }

   @Override
   public String toString() {
      return "JSON Name ::: \"" + this.jsonTemplateName + "\" \n";
   }

   void initializeParentVariables(JSONTemplateRule parentJSONTemplatesRule) {
      for (ParameterRule keyRule : parentJSONTemplatesRule.getKeyValueRule().values()) {
         if (!this.jsonKeyValueMap.containsKey(keyRule.getParamName())) {
            this.addKeyValuerRule(keyRule);
         }
      }

      for (ParameterRule keyRulex : parentJSONTemplatesRule.getParamNameRegexKeyValueRule().values()) {
         if (!this.jsonParamNamesInRegexKeyValueMap.containsKey(keyRulex.getParamName())) {
            this.addKeyValuerRule(keyRulex);
         }
      }

      if (parentJSONTemplatesRule.getOrCriteriaRules() != null) {
         this.orCriteriaRules = (List<OrCriteriaRule>)(this.orCriteriaRules == null ? new ArrayList<>() : this.orCriteriaRules);
         this.orCriteriaRules.addAll(parentJSONTemplatesRule.getOrCriteriaRules());
      }

      if (this.extraJSONKeyRule == null) {
         this.extraJSONKeyRule = parentJSONTemplatesRule.getExtraJSONKeyRule();
      }
   }

   void initializeJSONKeyGroup(Map<String, List<ParameterRule>> jsonKeyGroupRuleMap, Map<String, List<OrCriteriaRule>> jsonKeyGroupCriteriaRuleMap) {
      for (String keyGroupName : this.jsonKeyGroupList) {
         if (!jsonKeyGroupRuleMap.containsKey(keyGroupName)) {
            throw new RuntimeException("The JSON key group rule for the jsonkey-group name '" + keyGroupName + "' is not defined");
         }

         for (ParameterRule jsonKeyRule : jsonKeyGroupRuleMap.get(keyGroupName)) {
            if (!this.jsonKeyValueMap.containsKey(jsonKeyRule.getParamName()) && !this.jsonParamNamesInRegexKeyValueMap.containsKey(jsonKeyRule)) {
               this.addKeyValuerRule(jsonKeyRule);
            }
         }

         if (jsonKeyGroupCriteriaRuleMap != null && jsonKeyGroupCriteriaRuleMap.containsKey(keyGroupName)) {
            this.orCriteriaRules = (List<OrCriteriaRule>)(this.orCriteriaRules == null ? new ArrayList<>() : this.orCriteriaRules);
            this.orCriteriaRules.addAll(jsonKeyGroupCriteriaRuleMap.get(keyGroupName));
         }
      }
   }

   public void setCustomAttribute(String name, String value) {
      if (this.customAttributes == null) {
         this.customAttributes = new HashMap<>();
      }

      this.customAttributes.put(name, value);
   }

   public String getCustomAttribute(String name) {
      return this.customAttributes != null ? this.customAttributes.get(name) : null;
   }

   public boolean continueOnError() {
      return this.continueOnError;
   }

   public ParameterRule getJSONArrayRule() {
      return this.homogeneousArrayRule;
   }

   private ParameterRule getFirstMandatoryKeyRule() {
      return this.firstMandatoryKeyRule;
   }

   static IAMSecurityException addToExceptionList(
      IAMSecurityException exception,
      IAMSecurityException currentexception,
      JSONTemplateRule.JSON_ELEMENT_TYPE_INDICATOR jsonElementType,
      String exceptionTracePoint,
      boolean isThrowAllJSONError
   ) {
      if (!isThrowAllJSONError) {
         throw currentexception;
      } else {
         if (exception == null) {
            exception = new IAMSecurityException();
         }

         exception.addIAMSecurityException(currentexception);
         List<IAMSecurityException.ErrorInfo> errors = currentexception.getErrorsList();

         for (int i = 0; i < errors.size(); i++) {
            generateAndUpdateJSONStackTrace(errors.get(i), jsonElementType, exceptionTracePoint);
         }

         if (currentexception.getErrorsList().size() == 1) {
            SecurityUtil.incrementThrowAllJSONErrorsCount();
         }

         if (SecurityUtil.getThrowAllJSONErrorsCount() < 20) {
            return exception;
         } else {
            throw exception;
         }
      }
   }

   static void generateAndUpdateJSONStackTrace(
      IAMSecurityException.ErrorInfo errorInfo, JSONTemplateRule.JSON_ELEMENT_TYPE_INDICATOR jsonElementType, String exceptionTracePoint
   ) {
      if (exceptionTracePoint != null) {
         List<JSONObject> exceptionTraceList = errorInfo.getJsonExceptionTraceList();
         if (exceptionTraceList == null) {
            exceptionTraceList = new ArrayList<>();
            errorInfo.setJsonExceptionTraceList(exceptionTraceList);
         }

         JSONObject exceptionTraceDetail = new JSONObject();
         exceptionTraceDetail.put(JSONTemplateRule.JSON_EXCEPTION_TRACE.TYPE.name(), jsonElementType.name());
         exceptionTraceDetail.put(JSONTemplateRule.JSON_EXCEPTION_TRACE.VALUE.name(), exceptionTracePoint);
         exceptionTraceList.add(0, exceptionTraceDetail);
      }
   }

   public static enum JSON_ELEMENT_TYPE_INDICATOR {
      KEY,
      INDEX;
   }

   public static enum JSON_EXCEPTION_TRACE {
      TYPE,
      VALUE;
   }
}
