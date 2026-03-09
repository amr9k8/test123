package com.adventnet.iam.security;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.w3c.dom.Element;

public class TemplateRule {
   private String templateName = null;
   private Map<String, ParameterRule> templateParamInRegexKeyValueMap = new LinkedHashMap<>();
   private Map<String, ParameterRule> templateKeyValueMap = new LinkedHashMap<>();
   private static final Logger LOGGER = Logger.getLogger(TemplateRule.class.getName());

   protected TemplateRule(Element elem) {
      String name = elem.getAttribute("name");
      if (SecurityUtil.isValid(name)) {
         this.templateName = name;
      }

      try {
         this.initKeyValueRule(elem);
      } catch (IAMSecurityException var4) {
         LOGGER.log(Level.SEVERE, "Invalid configuration at the <template> rule. Name: \"{0}\"", new Object[]{this.templateName});
         throw var4;
      }
   }

   public TemplateRule() {
   }

   private void initKeyValueRule(Element element) {
      List<Element> keyNodeList = RuleSetParser.getChildNodesByTagName(element, RuleSetParser.TagName.KEY.getValue());
      if (keyNodeList.size() > 0) {
         for (int i = 0; i < keyNodeList.size(); i++) {
            if (keyNodeList.get(i).getNodeType() == 1) {
               Element keyElement = keyNodeList.get(i);
               ParameterRule keyRule = new ParameterRule(keyElement);
               if (keyRule.getXSSValidation() != null) {
                  LOGGER.log(Level.SEVERE, "The \"xss\" configuration is not supported for <key> rule. Name: \"{0}\"", new Object[]{keyRule.getParamName()});
                  throw new IAMSecurityException("INVALID_CONFIGURATION");
               }

               this.addTemplateKeyRule(keyRule);
            }
         }
      }
   }

   private void addTemplateKeyRule(ParameterRule keyRule) {
      if (!this.templateParamInRegexKeyValueMap.containsKey(keyRule.getParamName()) && !this.templateKeyValueMap.containsKey(keyRule.getParamName())) {
         if (keyRule.isParamNameInRegex()) {
            this.templateParamInRegexKeyValueMap.put(keyRule.getParamName(), keyRule);
         } else {
            this.templateKeyValueMap.put(keyRule.getParamName(), keyRule);
         }
      } else {
         LOGGER.log(Level.SEVERE, " Rule \"{0}\" is already defined", keyRule.toString());
         throw new IAMSecurityException("INVALID_TEMPLATE_CONFIGURATION");
      }
   }

   String getTemplateName() {
      return this.templateName;
   }

   public Map<String, ParameterRule> getTemplateKeyRule() {
      return this.templateKeyValueMap;
   }

   public Map<String, ParameterRule> getTemplateParamInRegexRule() {
      return this.templateParamInRegexKeyValueMap;
   }

   public static TemplateRule getTemplateRule(String templateName) {
      return SecurityFilterProperties.getInstance(SecurityUtil.getCurrentRequest()).getTemplateRule(templateName);
   }

   void validateDataFormat(HttpServletRequest request, DataFormatValidator dataFormat) {
      List<String> formatKeyList = dataFormat.getKeySet();

      for (ParameterRule paramRule : this.getTemplateKeyRule().values()) {
         String keyName = paramRule.getParamName();
         int noOfOccurence = 0;
         if (SecurityUtil.isValid(keyName) && formatKeyList.contains(keyName) && !dataFormat.hasValidated(keyName)) {
            noOfOccurence = this.validateKeyValuePair(request, paramRule, keyName, dataFormat);
         }

         this.validateNoOfOccurence(noOfOccurence, paramRule, request, this.getTemplateName());
      }

      for (ParameterRule paramRule : this.getTemplateParamInRegexRule().values()) {
         int noOfOccurence = 0;
         String keyName = paramRule.getParamName();

         for (String parsedKey : formatKeyList) {
            if (!dataFormat.hasValidated(parsedKey) && SecurityUtil.matchPattern(parsedKey, keyName, (SecurityRequestWrapper)request)) {
               noOfOccurence += this.validateKeyValuePair(request, paramRule, parsedKey, dataFormat);
            }
         }

         this.validateNoOfOccurence(noOfOccurence, paramRule, request, this.getTemplateName());
      }
   }

   private int validateKeyValuePair(HttpServletRequest request, ParameterRule paramRule, String keyName, DataFormatValidator dataFormat) {
      if (dataFormat.getDataFormatType() != ZSecConstants.DataType.Vcard) {
         String validatedValue = null;
         String value = dataFormat.get(keyName);
         validatedValue = this.validateParamValue(request, keyName, value, paramRule);
         dataFormat.set(keyName, validatedValue);
         return 1;
      } else {
         List<String> validatedValueList = new LinkedList<>();

         for (String value : dataFormat.getList(keyName)) {
            validatedValueList.add(this.validateParamValue(request, paramRule.getParamName(), value, paramRule));
         }

         dataFormat.setList(keyName, validatedValueList);
         return validatedValueList.size();
      }
   }

   private String validateParamValue(HttpServletRequest request, String keyName, String value, ParameterRule paramRule) {
      String validatedValue = null;
      if (!SecurityUtil.isValid(value.trim())) {
         this.checkForEmptyValue(request, keyName, paramRule.isEmptyValueAllowed());
         validatedValue = value;
      } else {
         validatedValue = paramRule.validateParamValue((SecurityRequestWrapper)request, keyName, value, paramRule);
      }

      return validatedValue;
   }

   void validateNoOfOccurence(int noOfOccurance, ParameterRule paramRule, HttpServletRequest request, String templateName) {
      int minOccurrence = paramRule.getMinOccurrences();
      int maxOccurrence = paramRule.getMaxOccurrences();
      if (noOfOccurance < minOccurrence) {
         LOGGER.log(
            Level.SEVERE,
            "The key \"{0}\" for the template \"{1}\" is less than the minimum occurrences configured in the param rule :\n",
            new Object[]{paramRule.getParamName(), templateName}
         );
         throw new IAMSecurityException("LESS_THAN_MIN_OCCURANCE", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"));
      } else if (noOfOccurance > maxOccurrence) {
         LOGGER.log(
            Level.SEVERE,
            "The key \"{0}\" for the template \"{1}\" is more than the maximum occurrences configured in the param rule :\n",
            new Object[]{paramRule.getParamName(), templateName}
         );
         throw new IAMSecurityException("MORE_THAN_MAX_OCCURANCE", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"));
      }
   }

   private void checkForEmptyValue(HttpServletRequest request, String paramName, boolean allowEmptyValue) {
      if (!allowEmptyValue) {
         LOGGER.log(
            Level.SEVERE, "Empty value is not allowed for the param \"{0}\" in the request url \"{1}\" ", new Object[]{paramName, request.getRequestURI()}
         );
         throw new IAMSecurityException("EMPTY_VALUE_NOT_ALLOWED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName);
      }
   }

   private static TemplateRule getTemplateRule(String paramName, String templateName, String parameterValue) {
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      LOGGER.log(Level.FINE, "\ntemplate = \"{0}\"\n paremeterValue = \"{1}\"\n", new Object[]{templateName, parameterValue});
      TemplateRule templateRule = getTemplateRule(templateName);
      if (templateRule == null) {
         LOGGER.log(Level.SEVERE, "The template Rule for the template = {0} is not defined ", templateName);
         throw new IAMSecurityException("TEMPLATE_RULE_NOT_DEFINED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName);
      } else {
         return templateRule;
      }
   }

   static Object validateDataFormat(String paramName, String parameterValue, ParameterRule paramRule) throws IOException {
      TemplateRule templateRule = getTemplateRule(paramName, paramRule.getTemplateName(), parameterValue);
      String var4 = paramRule.getDataType();
      switch (var4) {
         case "vcardArray":
            VcardValidator vcardValidator = new VcardValidator();
            return vcardValidator.getVcardFormatAsString(vcardValidator.parseAndValidateVcardFormat(paramName, parameterValue, templateRule, paramRule));
         case "properties":
            PropertiesValidator propertiesProperty = new PropertiesValidator();
            return propertiesProperty.parseAndValidatePropertiesFormat(paramName, parameterValue, templateRule, paramRule.isEmptyValueAllowed());
         case "csv":
            CsvValidator csvValidator = new CsvValidator();
            return csvValidator.parseAndValidateCSVFormat(paramName, parameterValue, templateRule, paramRule.getFormat(), paramRule.isEmptyValueAllowed());
         default:
            return null;
      }
   }

   static CsvValidator csvValidation(String paramName, String paramValue, String templateName, String format, boolean allowEmptyValue) throws IOException {
      return new CsvValidator().parseAndValidateCSVFormat(paramName, paramValue, getTemplateRule(templateName), format, allowEmptyValue);
   }
}
