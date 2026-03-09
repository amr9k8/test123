package com.adventnet.iam.security;

import com.adventnet.iam.xss.XSSUtil;
import com.zoho.security.api.Range;
import com.zoho.security.eventfw.ExecutionTimer;
import com.zoho.security.eventfw.pojos.log.ZSEC_PERFORMANCE_ANOMALY;
import com.zoho.security.util.RangeUtil;
import com.zoho.waf.util.StringUtil;
import java.io.IOException;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONException;
import org.w3c.dom.Element;

public class ParameterRule {
   private static Pattern supportedDataTypes = Pattern.compile(
      "long|int|short|double|float|boolean|char|bigdecimal|properties|csv|JSONObject|JSONArray|JSONObject\\|JSONArray|vcardArray|String|xml|cleartext:check|cleartext:filter|cleartext:removehtmlentities|binary"
   );
   private static Pattern primitiveDataTypes = Pattern.compile("long|int|short|double|float|boolean|char|String");
   private String paramName = null;
   private Range index = null;
   private Pattern paramNameInRegex = null;
   private String allowedValueRegex = null;
   private int minLength = 0;
   private int maxLength = 100;
   private int precision = 0;
   private int minOccurrences = 0;
   private int maxOccurrences = 1;
   private int limit = 10;
   private boolean deltaContent = false;
   private boolean isParamNameInRegex = false;
   private String dataType = null;
   String xssValidation = null;
   private String defaultValue = null;
   private String split = null;
   private Pattern splitPattern = null;
   private boolean isSplitDefined = false;
   private boolean decrypt = false;
   String decrypt_label = null;
   private static final Logger logger = Logger.getLogger(ParameterRule.class.getName());
   private HashMap<String, String> customAttributes = null;
   private Boolean trim = null;
   private String mask = null;
   private String preserveChars = "0,5";
   private int preserveCharPrefix;
   private int preserveCharSuffix;
   private int preserveCharsLimitInPercent = 10;
   private String jsonTemplate = null;
   private boolean isDynamicJSONTemplate = false;
   private boolean throwAllJSONError = false;
   private String templateName = null;
   private String format = null;
   private UploadFileRule fileRuleForImportedData = null;
   private boolean filterMatchedPattern = false;
   private String replacementString = " ";
   private boolean isValidInputStreamNeeded = false;
   private boolean xmlSchemaValidation = false;
   Boolean allowEmpty = null;
   private ArrayList<Range<?>> ranges = null;
   private String rangeStr = null;
   private String arraySize = "0-10";
   private boolean isArraySizeConfigured = false;
   private Range<Integer> arraySizeInRange = null;
   private String labelStr = null;
   private String xmlSchemaName;
   private String dynamicTemplateKeyRegex;
   boolean storeParameterValue = true;
   private Boolean allowInvalid = null;
   private String templateParam = null;
   private String templatePrefix = null;
   private HashMap<String, String> labelMap = null;
   private boolean antispam = false;
   private boolean isPrimitive = false;
   private boolean isRegexValidation = false;
   boolean isMaxOccurrenceConfigured = false;
   private boolean isEditableOnValidation = false;
   boolean paramOrStreamConfig = false;
   private boolean isExtraParamRule = false;
   private boolean isNormalizeEnabled = false;
   static final String ZSEC_DEFAULT_LABEL = "ZSEC_DEFAULT_LABEL";
   private static final Pattern LABEL_MESSAGE_PATTERN = Pattern.compile("\\$([\\w]+)");
   public static final Pattern JSON_TEMPLATE_PATTERN = Pattern.compile("^([$]\\{[\\w.-]+\\})?(_[a-zA-Z0-9.-]*_)?([\\w.-]+)?$");
   String ruleName;
   String precisionFormat = null;
   SecurityFilterProperties.InputStreamValidationMode streamContentValidationMode = SecurityFilterProperties.InputStreamValidationMode.ERROR;
   boolean skipDefaultMaxOccurrenceCheckForOrCriteriaParam = false;
   private UploadFileRule fileRuleForStreamContent;
   private long inputStreamMaxSizeInKB = -1L;
   private boolean isImportFile;

   public ParameterRule() {
   }

   public ParameterRule(String paramName, String allowedValueRegex) {
      this.paramName = paramName;
      this.setAllowedValueRegex(allowedValueRegex);
   }

   public ParameterRule(String paramName, String allowedValueRegex, int minLength, int maxLength) {
      this.paramName = paramName;
      this.setAllowedValueRegex(allowedValueRegex);
      this.minLength = minLength;
      this.maxLength = maxLength;
   }

   public ParameterRule(
      String paramName, String allowedValueRegex, int minLength, int maxLength, int minOccurrences, int maxOccurrences, String dataType, String xssPatternName
   ) {
      this.paramName = paramName;
      this.setAllowedValueRegex(allowedValueRegex);
      this.minLength = minLength;
      this.maxLength = maxLength;
      this.minOccurrences = minOccurrences;
      this.maxOccurrences = maxOccurrences;
      if (dataType != null) {
         this.setDataType(dataType);
      }

      this.setXSSValidation(xssPatternName);
      this.validateParameterRuleConf();
   }

   public ParameterRule(Element element) {
      this.setRuleName(element.getTagName());
      this.customAttributes = SecurityUtil.convertToMap(element);
      this.setParamName(element.getAttribute("name"));
      String index = element.getAttribute("index");
      this.setAllowedValueRegex(element.getAttribute("regex"));
      String minLenStr = element.getAttribute("min-len");
      String maxLenStr = element.getAttribute("max-len");
      String minOccurStr = element.getAttribute("min-occurrences");
      String maxOccurStr = element.getAttribute("max-occurrences");
      String limit = element.getAttribute("limit");
      String defaultStr = element.getAttribute("default");
      String typeStr = element.getAttribute("type");
      String xssStr = element.getAttribute("xss");
      String csv_format = element.getAttribute("format");
      String splitStr = element.getAttribute("split");
      String jsonTemplateText = element.getAttribute("template");
      String rangeVal = element.getAttribute("range");
      String precision = element.getAttribute("precision");
      if ("extraparam".equalsIgnoreCase(element.getNodeName())) {
         this.isExtraParamRule = true;
      }

      this.isDynamicJSONTemplate = "true".equalsIgnoreCase(element.getAttribute("dynamic-json-template"));
      if (jsonTemplateText != null && !"".equalsIgnoreCase(jsonTemplateText)) {
         if (this.isDynamicJSONTemplate) {
            logger.log(
               Level.SEVERE,
               "Incorrect security configuration - both static template and dynamic-json-template configuration is defined for Param : {0}",
               this.paramName
            );
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         }

         if (!jsonTemplateText.startsWith("${")) {
            this.setJSONTemplate(jsonTemplateText);
         } else {
            this.extractJSONTemplate(jsonTemplateText);
            String dynamicTempKeyRegex = element.getAttribute("dynamic-template-key-regex");
            if (SecurityUtil.isValid(dynamicTempKeyRegex)) {
               this.dynamicTemplateKeyRegex = dynamicTempKeyRegex;
            }
         }
      }

      String templateName = element.getAttribute("template");
      if (templateName != null && !"".equalsIgnoreCase(templateName)) {
         this.setTemplateName(templateName);
      }

      if (typeStr != null && !"".equals(typeStr)) {
         this.setDataType(typeStr);
      }

      if ("url".equalsIgnoreCase(this.dataType)) {
         if (this.templateName == null) {
            logger.log(Level.SEVERE, "Incorrect security configuration - \"TEMPLATE\"  is not configured for the type = \"URL\": {0}", this);
            throw new IAMSecurityException("URL_VALIDATOR_TEMPLATE_NAME_NOT_CONFIGURED");
         }

         boolean isImport = "true".equalsIgnoreCase(element.getAttribute("import-url"));
         if (isImport) {
            this.fileRuleForImportedData = new UploadFileRule(element);
         }

         this.antispam = "true".equalsIgnoreCase(element.getAttribute("antispam"));
      }

      this.isImportFile = "true".equalsIgnoreCase(element.getAttribute("import-file"));
      if (this.isImportFile || "binary".equals(this.dataType)) {
         if (!"inputstream".equals(element.getNodeName())) {
            String logMessage = this.isImportFile ? "Invalid attribute 'import-file=true'" : "Unsupported datatype 'binary'";
            logger.log(
               Level.SEVERE,
               "{0} is configured for the {1} \"{2}\", it is supported only for <inputstream ../>",
               new Object[]{logMessage, element.getNodeName(), this.paramName}
            );
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         }

         String maxSize = element.getAttribute("max-size");
         if (!SecurityUtil.isValid(maxSize)) {
            logger.log(Level.SEVERE, "'max-size' attribute is mandatory for inputstream rule when it has type=\"binary\" or import-file=\"true\" configuration");
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         }

         this.setInputStreamMaxSizeInKB(Long.parseLong(maxSize));
         if (this.isImportFile) {
            this.fileRuleForStreamContent = new UploadFileRule(element);
         }
      }

      this.isNormalizeEnabled = "true".equals(element.getAttribute("normalize"));
      this.xmlSchemaValidation = "true".equals(element.getAttribute("xml-schema-validation"));
      this.xmlSchemaName = SecurityUtil.getValidValue(element.getAttribute("xml-schema"), null);
      this.filterMatchedPattern = "true".equals(element.getAttribute("filter-matched-content"));
      this.isRegexValidation = SecurityUtil.isValid(this.allowedValueRegex) && !this.filterMatchedPattern;
      String replacementStr = element.getAttribute("replacement-string");
      this.replacementString = replacementStr != null ? replacementStr : " ";
      this.isValidInputStreamNeeded = "true".equals(element.getAttribute("non-empty"));
      if (SecurityUtil.isValid(rangeVal)) {
         this.setRange(rangeVal);
      }

      if (minLenStr != null && !"".equals(minLenStr)) {
         this.setMinLength(Integer.parseInt(minLenStr));
      }

      if (maxLenStr != null && !"".equals(maxLenStr)) {
         this.setMaxLength(Integer.parseInt(maxLenStr));
      }

      if (minOccurStr != null && !"".equals(minOccurStr)) {
         this.setMinOccurrences(Integer.parseInt(minOccurStr));
      }

      if (maxOccurStr != null && !"".equals(maxOccurStr)) {
         this.setMaxOccurrences(Integer.parseInt(maxOccurStr));
      }

      if (limit != null && !"".equalsIgnoreCase(limit)) {
         this.setLimit(Integer.parseInt(limit));
      }

      if (csv_format != null && !"".equalsIgnoreCase(csv_format)) {
         this.setFormat(csv_format.trim());
      }

      if (defaultStr != null && !"".equals(defaultStr)) {
         this.defaultValue = defaultStr;
      }

      if (precision != null && !"".equals(precision)) {
         if (!"double".equals(this.dataType) && !"float".equals(this.dataType)) {
            logger.log(
               Level.SEVERE,
               "Incorrect configuration for datatype {0} , \"precision\" should be used only for \"double\" and \"float\" datatypes",
               new Object[]{this.dataType}
            );
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         }

         this.setPrecision(Integer.parseInt(precision));
         this.precisionFormat = "%." + precision + "f";
      }

      if (SecurityUtil.isValid(index)) {
         if (SecurityUtil.isValid(this.paramName)) {
            logger.log(
               Level.SEVERE,
               "Incorrect configuration for key/param {0} , \"name\" and \"index\" both should not be used together , use only one of them : {0}",
               new Object[]{this.paramName}
            );
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         }

         this.createIndexRange(index);
      }

      if (xssStr != null && !"".equals(xssStr)) {
         this.setXSSValidation(xssStr);
      }

      if (splitStr != null && !"".equals(splitStr)) {
         this.setSplit(splitStr);
      }

      if ("true".equals(element.getAttribute("deltacontent"))) {
         this.setDeltaContent(true);
      }

      this.isParamNameInRegex = "true".equals(element.getAttribute("name-regex"));
      this.decrypt = "true".equalsIgnoreCase(element.getAttribute("decrypt"));
      String decryptStr = element.getAttribute("decrypt-label");
      if (SecurityUtil.isValid(decryptStr)) {
         this.decrypt_label = decryptStr;
      }

      String trimStr = element.getAttribute("trim");
      if (SecurityUtil.isValid(trimStr)) {
         this.setTrim("true".equalsIgnoreCase(trimStr));
      }

      boolean secret = "true".equals(element.getAttribute("secret"));
      if (secret) {
         this.mask = "required";
      }

      String mask = element.getAttribute("mask");
      if (SecurityUtil.isValid(mask)) {
         this.mask = mask;
         if ("partial".equals(this.mask)) {
            if (this.isParamNameInRegex) {
               logger.log(
                  Level.SEVERE,
                  "Invalid Masking configuration :: Partial masking is not supported for ''name-regex=\"true\"'' configured param : {0}",
                  this.paramName
               );
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            }

            String preserveChars = element.getAttribute("preserve-chars");
            if (SecurityUtil.isValid(preserveChars)) {
               this.preserveChars = preserveChars;
            }

            String[] values = this.preserveChars.split(",", 2);
            this.preserveCharPrefix = Integer.parseInt(values[0].trim());
            this.preserveCharSuffix = values.length > 1 ? Integer.parseInt(values[1].trim()) : 0;
            if (this.preserveCharPrefix < 0 || this.preserveCharSuffix < 0) {
               logger.log(Level.SEVERE, "Invalid partial masking configuration :: ''preserve-char'' values should be a positive integer values", this.paramName);
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            }

            String preserveCharsLimit = element.getAttribute("preserve-chars-limit");
            if (SecurityUtil.isValid(preserveCharsLimit)) {
               this.preserveCharsLimitInPercent = Integer.parseInt(preserveCharsLimit);
               if (this.preserveCharsLimitInPercent > 50) {
                  logger.log(
                     Level.SEVERE,
                     "Invalid partial mask configuration : \"preserve-chars-limit\" value should not exceed 50 as it may lead to sensitive info leakage",
                     this.paramName
                  );
                  throw new IAMSecurityException("INVALID_CONFIGURATION");
               }
            }
         }
      }

      String allowEmpty = element.getAttribute("allow-empty");
      if (SecurityUtil.isValid(allowEmpty)) {
         if (this.dataType != null && this.dataType.startsWith("JSON")) {
            logger.log(
               Level.SEVERE,
               " \"allow-empty\" configuration should not be used with the type= \"JSONObject\" or \"JSONArray\" use \"allow-invalid\" instead for Param : \"{0}\" ",
               this.paramName
            );
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         }

         this.setAllowEmpty("true".equalsIgnoreCase(allowEmpty));
      }

      String allowInvalid = element.getAttribute("allow-invalid");
      if (SecurityUtil.isValid(allowInvalid)) {
         this.allowInvalid = !"false".equals(element.getAttribute("allow-invalid"));
      }

      String labelStr = element.getAttribute("label");
      if (SecurityUtil.isValid(labelStr)) {
         this.setLabel(labelStr);
      }

      if ("JSONArray".equals(this.dataType) || "JSONObject|JSONArray".equals(this.dataType) || "vcardArray".equals(this.dataType)) {
         String arraySize = element.getAttribute("array-size");
         if (SecurityUtil.isValid(arraySize)) {
            this.arraySize = arraySize;
            this.isArraySizeConfigured = true;
         }

         this.setArraysizeInRange(this.arraySize);
      }

      this.throwAllJSONError = "true".equals(element.getAttribute("throw-all-json-error"));
      this.isEditableOnValidation = this.xssValidation != null
         || this.defaultValue != null
         || this.decrypt_label != null
         || precision != null && !"".equals(precision)
         || this.deltaContent
         || this.isSplitDefined
         || this.decrypt;
      this.validateParameterRuleConf();
   }

   public UploadFileRule getFileRuleForStreamContent() {
      return this.fileRuleForStreamContent;
   }

   public String getDynamicTemplateKeyRegex() {
      return this.dynamicTemplateKeyRegex;
   }

   public void createIndexRange(String index) {
      this.index = RangeUtil.createFixedRangeForInteger("index", index, 10, false);
      this.index.setRangeNotation(index);
   }

   public UploadFileRule getFileRuleForImportedData() {
      return this.fileRuleForImportedData;
   }

   private void validateParameterRuleConf() {
      if (this.isParamNameInRegex && !this.isMaxOccurrenceConfigured
         || this.maxOccurrences == -1
         || this.minOccurrences >= 0 && this.maxOccurrences >= 1 && this.minOccurrences <= this.maxOccurrences) {
         if (!SecurityUtil.isValid(this.xssValidation)
            && !SecurityUtil.isValid(this.dataType)
            && !SecurityUtil.isValid(this.allowedValueRegex)
            && !this.isImportFile) {
            logger.log(Level.SEVERE, "Incorrect security configuration - \"XSS\" or \"TYPE\"  or \"REGEX\" is mandatory : {0}", this);
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         } else if (SecurityUtil.isValid(this.dataType)
            && SecurityUtil.isValid(this.xssValidation)
            && !this.dataType.startsWith("JSON")
            && !"xml".equalsIgnoreCase(this.dataType)) {
            logger.log(
               Level.SEVERE,
               "Incorrect security configuration - Either \"TYPE\" or \"XSS\" should be used for the param : \"{0}\", both are allowed only for JSON and XML datatypes : {1}",
               new Object[]{this.paramName, this}
            );
            throw new IAMSecurityException("INVALID_CONFIGURATION");
         } else {
            this.dataTypeSpecificChecks();
         }
      } else {
         logger.log(Level.SEVERE, "Incorrect min/max occurrences configuration : {0}", this);
         throw new IAMSecurityException("INVALID_CONFIGURATION");
      }
   }

   private void dataTypeSpecificChecks() {
      if (SecurityUtil.isValid(this.dataType)
         && this.dataType.equals("csv")
         && (!SecurityUtil.isValid(this.format) || !CsvValidator.CSV_SUPPORTED_FORMATS.contains(this.format))) {
         logger.log(
            Level.SEVERE,
            " Invalid CSV FORMAT :{0} \t expected one from : {1} refer the Configuration {2}",
            new Object[]{this.format, CsvValidator.CSV_SUPPORTED_FORMATS.toString(), this}
         );
         throw new IAMSecurityException(" INVALID CSV FORMAT ");
      }
   }

   private void setRuleName(String tagName) {
      if (tagName != "param" && tagName != "extraparam" && tagName != "paramorstream") {
         this.ruleName = tagName;
      } else {
         this.ruleName = "param";
      }
   }

   private void extractJSONTemplate(String jsonTemplateText) {
      Matcher matcher = JSON_TEMPLATE_PATTERN.matcher(jsonTemplateText);
      if (matcher.find()) {
         String templateParam = matcher.group(1);
         String templatePrefix = matcher.group(2);
         String jsonStaticTemplate = matcher.group(3);
         if (SecurityUtil.isValid(templateParam)) {
            this.templateParam = templateParam.substring(2, templateParam.length() - 1);
         }

         if (SecurityUtil.isValid(templatePrefix)) {
            if (this.templateParam == null) {
               logger.log(
                  Level.SEVERE,
                  " \"templatePrefix\" for a JSON must be defined with a valid \"templateParam\" expected a valid Format like template=\"${templateParam}_TemplatePrefix_\" for : {0} & Be careful with the use of _(underscore) it is a reserve char for <template>",
                  this
               );
               throw new IAMSecurityException("INVALID_CONFIGURATION");
            }

            this.templatePrefix = templatePrefix.substring(1, templatePrefix.length() - 1);
         }

         if (SecurityUtil.isValid(jsonStaticTemplate)) {
            this.setJSONTemplate(jsonStaticTemplate);
         }
      }
   }

   public String getArraySize() {
      return this.arraySize;
   }

   public void setArraySize(String size) {
      this.arraySize = size;
      this.setArraysizeInRange(size);
   }

   Range<Integer> getArraysizeInRange() {
      if (this.arraySizeInRange == null) {
         this.setArraysizeInRange(this.arraySize);
      }

      return this.arraySizeInRange;
   }

   void setArraysizeInRange(String size) {
      try {
         this.arraySizeInRange = RangeUtil.createFixedRangeForInteger("array-size", size, Integer.MAX_VALUE, false);
      } catch (RuntimeException var3) {
         throw new RuntimeException("Invalid array-size configuration for the param : '" + this.paramName + "' and Error message : " + var3.getMessage());
      }
   }

   public String getJSONTemplate() {
      return this.jsonTemplate;
   }

   public void setJSONTemplate(String str) {
      this.jsonTemplate = str;
   }

   public String getTemplateParam() {
      return this.templateParam;
   }

   public String getTemplatePrefix() {
      return this.templatePrefix;
   }

   public String getTemplateName() {
      return this.templateName;
   }

   public void setTemplateName(String templateName) {
      this.templateName = templateName;
   }

   public boolean isEnabledXMLSchemaValidation() {
      return this.xmlSchemaValidation;
   }

   public void setXMLSchemaValidation(boolean schemaValidation) {
      this.xmlSchemaValidation = schemaValidation;
   }

   public String getXMLSchemaName() {
      return this.xmlSchemaName;
   }

   public void setXMLSchemaName(String xmlSchema) {
      this.xmlSchemaName = xmlSchema;
   }

   public String getParamName() {
      return this.paramName;
   }

   public Range getIndexRange() {
      return this.index;
   }

   public String getDefaultValue() {
      return this.defaultValue;
   }

   public void setParamNameInRegex(Pattern paramNameInRegex) {
      this.paramNameInRegex = paramNameInRegex;
   }

   public String getXSSValidation() {
      return this.xssValidation;
   }

   public void setParamName(String paramName) {
      this.paramName = paramName;
   }

   public String getAllowedValueRegex() {
      return this.allowedValueRegex;
   }

   public void setAllowedValueRegex(String regexPattern) {
      if (regexPattern != null) {
         if ("binary".equals(regexPattern)) {
            this.allowedValueRegex = regexPattern.trim();
         } else if (StringUtil.toLowerCase(regexPattern).startsWith("xss:")) {
            this.setXSSValidation(regexPattern.substring("xss:".length(), regexPattern.length()));
         } else if (supportedDataTypes.matcher(regexPattern).matches()) {
            this.setDataType(regexPattern);
         } else {
            this.allowedValueRegex = regexPattern.trim();
         }
      }
   }

   public void setXSSValidation(String xssPattern) {
      this.xssValidation = xssPattern.trim();
   }

   public int getMinLength() {
      return this.minLength;
   }

   public void setMinLength(int minLength) {
      this.minLength = minLength;
   }

   public int getMaxLength() {
      return this.maxLength;
   }

   public void setMaxLength(int maxLength) {
      this.maxLength = maxLength;
   }

   public int getMinOccurrences() {
      return this.minOccurrences;
   }

   public void setMinOccurrences(int minOccurrences) {
      this.minOccurrences = minOccurrences;
   }

   public int getMaxOccurrences() {
      return this.maxOccurrences;
   }

   public String getFormat() {
      return this.format;
   }

   public void setFormat(String format) {
      this.format = format;
   }

   public void setDataType(String typeStr) {
      this.dataType = typeStr.trim();
      if (primitiveDataTypes.matcher(this.dataType).matches()) {
         this.isPrimitive = true;
      } else if ("vcardArray".equals(typeStr)) {
         this.arraySize = "0-1";
      }
   }

   public void setLabel(String labelStr) {
      this.labelStr = labelStr;
      if (this.labelMap == null) {
         this.labelMap = new HashMap<>();
      }

      SecurityUtil.addToLabelMap(this.labelMap, labelStr, this);
   }

   public String getLabel() {
      return this.labelStr;
   }

   public String substituteAttributeInLabelMsg(String labelMsg) {
      String attribute = null;
      if (labelMsg.contains("$")) {
         Matcher matcher = LABEL_MESSAGE_PATTERN.matcher(labelMsg);
         if (matcher.find()) {
            attribute = matcher.group(1);

            ParameterRule.ATTRIBUTES col;
            try {
               col = ParameterRule.ATTRIBUTES.valueOf(attribute);
            } catch (IllegalArgumentException var6) {
               throw new IllegalArgumentException("Unsupported attribute '" + attribute + "' in label message for the param " + this.paramName);
            }

            switch (col) {
               case type:
                  if (this.dataType == null) {
                     throw new IllegalArgumentException("Invalid label configuration for the param '" + this.paramName + "' DataType is null");
                  }

                  labelMsg = labelMsg.replace("$type", this.dataType);
                  break;
               case maxlen:
                  labelMsg = labelMsg.replace("$maxlen", String.valueOf(this.maxLength));
                  break;
               case minlen:
                  labelMsg = labelMsg.replace("$minlen", String.valueOf(this.minLength));
                  break;
               case maxoccur:
                  labelMsg = labelMsg.replace("$maxoccur", String.valueOf(this.maxOccurrences));
                  break;
               case minoccur:
                  labelMsg = labelMsg.replace("$minoccur", String.valueOf(this.minOccurrences));
                  break;
               case split:
                  if (this.split == null) {
                     throw new IllegalArgumentException("Invalid label configuration for the param '" + this.paramName + "' split is null");
                  }

                  labelMsg = labelMsg.replace("$split", this.split);
                  break;
               case defaultvalue:
                  if (this.defaultValue == null) {
                     throw new IllegalArgumentException("Invalid label configuration for the param '" + this.paramName + "' default value is null");
                  }

                  labelMsg = labelMsg.replace("$defaultvalue", this.defaultValue);
            }
         }
      }

      return labelMsg;
   }

   public String getLabelMessage(HttpServletRequest request, String errorCode) {
      String labelMsg = null;
      String defaultLabelMsg = null;
      if (this.labelMap != null) {
         if (this.labelMap.containsKey(errorCode)) {
            labelMsg = this.labelMap.get(errorCode);
         } else {
            defaultLabelMsg = this.labelMap.get("ZSEC_DEFAULT_LABEL");
         }
      }

      HashMap<String, String> defaultLabelMap = SecurityFilterProperties.getInstance(request).getDefaultLabelMap();
      if (defaultLabelMap == null) {
         return labelMsg != null ? labelMsg : defaultLabelMsg;
      } else if (labelMsg == null && defaultLabelMap.containsKey(errorCode)) {
         try {
            labelMsg = this.substituteAttributeInLabelMsg(defaultLabelMap.get(errorCode));
            return labelMsg != null ? labelMsg : defaultLabelMsg;
         } catch (IllegalArgumentException var7) {
            throw var7;
         } catch (Exception var8) {
            defaultLabelMsg = defaultLabelMsg != null ? defaultLabelMsg : defaultLabelMap.get("ZSEC_DEFAULT_LABEL");
            return labelMsg != null ? labelMsg : defaultLabelMsg;
         }
      } else {
         if (defaultLabelMsg == null) {
            defaultLabelMsg = defaultLabelMap.get("ZSEC_DEFAULT_LABEL");
         }

         return labelMsg != null ? labelMsg : defaultLabelMsg;
      }
   }

   String matchAndReplace(SecurityRequestWrapper request, String paramName, String parameterValue) {
      if (this.allowedValueRegex != null && this.allowedValueRegex.length() != 0) {
         Pattern rx = SecurityUtil.getRegexPattern(request, this.allowedValueRegex);
         if (rx == null) {
            logger.log(Level.SEVERE, " regex pattern name : {0} is not defined in the configuration files , kindly recheck ", this.allowedValueRegex);
            throw new IAMSecurityException(
               "PATTERN_NOT_MATCHED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, this
            );
         } else {
            return rx.matcher(parameterValue).replaceAll(this.replacementString).trim();
         }
      } else {
         return parameterValue;
      }
   }

   public String getDataType() {
      return this.dataType;
   }

   public void setMaxOccurrences(int maxOccurrences) {
      this.isMaxOccurrenceConfigured = true;
      this.maxOccurrences = maxOccurrences;
   }

   public boolean isDeltaContent() {
      return this.deltaContent;
   }

   public void setDeltaContent(boolean deltaContent) {
      this.deltaContent = deltaContent;
   }

   public void setSplit(String split) {
      this.split = split;
      this.splitPattern = Pattern.compile(split);
      this.isSplitDefined = true;
   }

   public String getSplit() {
      return this.split;
   }

   public void validate(SecurityRequestWrapper request) {
      String parameterName = this.getParamName();

      try {
         if (this.isParamNameInRegex()) {
            int noOfOccurrence = 0;
            boolean enableIndividualOccurrenceCheck = SecurityFilterProperties.getInstance(request).isEnabledIndividualOccurrenceCheckForDynamicParams();
            Enumeration<String> e = request.getParameterNames();
            if (e.hasMoreElements()) {
               SecurityFilterProperties filterConfig = SecurityFilterProperties.getInstance(request);
               RegexRule regexRule = filterConfig.getRegexRule(parameterName);
               if (regexRule == null) {
                  regexRule = new RegexRule(this.paramName, this.paramName);
                  this.paramNameInRegex = regexRule.getPattern();
               }

               while (e.hasMoreElements()) {
                  parameterName = e.nextElement();
                  if (!request.isValidated(parameterName) && !request.isInvalidParam(parameterName) && SecurityUtil.matchPattern(parameterName, regexRule)) {
                     noOfOccurrence += this.getNumberOfOccurances(request.getParameterValuesForValidation(parameterName));
                     if (!enableIndividualOccurrenceCheck) {
                        this.checkForMaxOccurrence(request, noOfOccurrence, parameterName);
                     }

                     this.validateParam(request, parameterName);
                  }
               }
            }

            if (!enableIndividualOccurrenceCheck) {
               this.checkForMinOccurrence(request, noOfOccurrence, parameterName);
            }
         } else if (!request.getValidatedParameters().contains(parameterName)) {
            this.validateParam(request, parameterName);
         }
      } catch (IAMSecurityException var8) {
         if (((ActionRule)request.getAttribute("urlrule")).throwAllErrors()) {
            request.addInvalidParam(parameterName);
         }

         throw var8;
      }
   }

   boolean isDecryptionEnabled() {
      return this.isEncryptedParam() || this.getDecryptLabel() != null;
   }

   public boolean isEncryptedParam() {
      return this.decrypt;
   }

   public void setEncrypted(boolean encrypt) {
      this.decrypt = encrypt;
   }

   public boolean isInputStream(String paramName) {
      return "zoho-inputstream".equals(paramName);
   }

   public void setRange(String range) {
      this.rangeStr = range;
      if (SecurityUtil.isValid(range) && SecurityUtil.isValid(this.dataType)) {
         String[] rangeVal = range.split(",");
         this.ranges = new ArrayList<>();

         for (int i = 0; i < rangeVal.length; i++) {
            this.ranges.add(RangeUtil.createRange(rangeVal[i], this.dataType));
         }
      }
   }

   public String getRange() {
      return this.rangeStr;
   }

   public void validateParam(SecurityRequestWrapper request, String paramName) {
      String[] parameterValues = null;
      boolean isInputStream = false;
      if (this.paramOrStreamConfig) {
         parameterValues = request.getParameterValuesForValidation(paramName);
         if (parameterValues == null && SecurityUtil.isValid(request.getOriginalInputStreamContent())) {
            parameterValues = new String[]{request.getOriginalInputStreamContent()};
            paramName = "zoho-inputstream";
            isInputStream = true;
         }
      } else if (this.isInputStream(paramName)) {
         if (this.isImportFile) {
            this.validateStreamContentAsFile(request);
            return;
         }

         if (this.isInputStreamTypeBinary()) {
            return;
         }

         parameterValues = SecurityUtil.isValid(request.getOriginalInputStreamContent()) ? new String[]{request.getOriginalInputStreamContent()} : null;
      } else {
         parameterValues = request.getParameterValuesForValidation(paramName);
      }

      boolean partialMaskingEnabled = false;
      SecurityLogRequestWrapper logRequest = null;
      if (request.enableSecretValueMasking && parameterValues != null && this.storeParameterValue && this.isSecretParam(request, paramName)) {
         logRequest = (SecurityLogRequestWrapper)SecurityUtil.getCurrentLogRequest();
         if (this.isMaskingRequiredPartially()) {
            partialMaskingEnabled = true;
            logRequest.addPartiallyMaskedParameter(paramName, new ArrayList<>());
         } else {
            logRequest.addSecretParameter(paramName);
         }
      }

      if (this.isInputStream(paramName) && !this.paramOrStreamConfig && this.isValidInputStreamNeeded && parameterValues == null) {
         logger.log(
            Level.SEVERE, "Invalid Inputstream passed through this request : {0} , param Value : {1}", new Object[]{request.getRequestURI(), parameterValues}
         );
         throw new IAMSecurityException("INVALID_INPUTSTREAM");
      } else {
         if (!isInputStream) {
            int noOfOccurance = this.getNumberOfOccurances(parameterValues);
            boolean doOccurrenceCheck = this.isParamNameInRegex
               ? SecurityFilterProperties.getInstance(request).isEnabledIndividualOccurrenceCheckForDynamicParams()
               : !this.skipDefaultMaxOccurrenceCheckForOrCriteriaParam;
            if (doOccurrenceCheck) {
               this.checkForMinOccurrence(request, noOfOccurance, paramName);
            }

            if (parameterValues == null) {
               return;
            }

            if (doOccurrenceCheck) {
               this.checkForMaxOccurrence(request, noOfOccurance, paramName);
            }
         }

         for (String parameterValue : parameterValues) {
            if (parameterValue != null) {
               if (partialMaskingEnabled
                  && !MaskUtil.checkAndSetCSRFMaskedValueToLogRequest(SecurityFilterProperties.getInstance(request), paramName, parameterValue)) {
                  logRequest.getPartiallyMaskedParameter(paramName).add(MaskUtil.getPartiallyMaskedValue(parameterValue, this));
               }

               if (this.filterMatchedPattern) {
                  parameterValue = this.matchAndReplace(request, paramName, parameterValue);
               }

               if (parameterValue.length() != 0) {
                  if (this.isSplitDefined) {
                     String[] subParamValues = this.splitPattern.split(parameterValue);

                     for (String subParamValue : subParamValues) {
                        this.validateParamValue(request, paramName, subParamValue);
                     }
                  } else {
                     this.validateParamValue(request, paramName, parameterValue);
                  }
               } else {
                  if (!this.isEmptyValueAllowed()) {
                     logger.log(
                        Level.SEVERE,
                        "Empty value is not allowed for the param \"{0}\" for the request url \"{1}\" in the param rule : \n {2}",
                        new Object[]{paramName, request.getRequestURI(), this.toString()}
                     );
                     throw new IAMSecurityException(
                        "EMPTY_VALUE_NOT_ALLOWED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, this
                     );
                  }

                  if (SecurityUtil.isValid(this.dataType) && this.dataType.startsWith("JSON") && !this.isInvalidAllowed()) {
                     JSONTemplateRule.invalidValueCheck(this, request, SecurityFilterProperties.JSON_INVALID_VALUE_TYPE.EMPTYSTRING, null);
                  } else if (this.storeParameterValue) {
                     request.addValidatedParameterValue(paramName, parameterValue, this);
                  }
               }

               request.addValidatedParameter(paramName);
            }
         }
      }
   }

   private void validateStreamContentAsFile(SecurityRequestWrapper request) {
      UploadedFileItem fileItem = null;

      try {
         fileItem = SecurityUtil.createUploadedFileItem(
            "zoho-inputstream", null, null, this.getFileRuleForStreamContent(), request.getInputStream(), null, request
         );
      } catch (Exception var4) {
         if (var4 instanceof IAMSecurityException) {
            throw (IAMSecurityException)var4;
         }

         logger.log(
            Level.SEVERE,
            "Error occurred while processing the stream content in the request URI : {0}, ErrorMsg : {1}",
            new Object[]{request.getRequestURI(), var4.getMessage()}
         );
         throw new IAMSecurityException("UNABLE_TO_READ_INPUTSTREAM");
      }

      if (fileItem != null) {
         this.fileRuleForStreamContent.validate(fileItem);
         request.setStreamContentAsFile(fileItem);
      } else if (this.isValidInputStreamNeeded) {
         logger.log(Level.SEVERE, "Invalid Inputstream passed through this request, URI : {0} ", new Object[]{request.getRequestURI()});
         throw new IAMSecurityException("INVALID_INPUTSTREAM");
      }
   }

   private boolean isSecretParam(SecurityRequestWrapper request, String paramName) {
      if (this.isMaskingEnabled()) {
         return true;
      } else {
         List<String> globalSecretParams = SecurityFilterProperties.getInstance(request).getSecretRequestParamsFromProperty();
         return globalSecretParams.contains(StringUtil.toLowerCase(paramName));
      }
   }

   private void checkForMinOccurrence(SecurityRequestWrapper request, int noOfOccurance, String paramName) {
      if (isParamOccuranceLessThanMinLimit(noOfOccurance, this.getMinOccurrences(), request)) {
         logger.log(
            Level.SEVERE,
            "The parameter \"{0}\" for the URL \"{1}\" is less than the minimum occurances configured in the param rule :\n{2}",
            new Object[]{paramName, request.getRequestURI(), this.toString()}
         );
         throw new IAMSecurityException(
            "LESS_THAN_MIN_OCCURANCE", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, noOfOccurance, this
         );
      }
   }

   void checkForMaxOccurrence(SecurityRequestWrapper request, int noOfOccurance, String paramName) {
      if (isParamOccuranceExceedsMaxLimit(noOfOccurance, this.getMaxOccurrences())) {
         logger.log(
            Level.SEVERE,
            "The parameter \"{0}\" for the URL \"{1}\" is more than the maximum occurances configured in the param rule :\n {2}",
            new Object[]{paramName, request.getRequestURI(), this.toString()}
         );
         throw new IAMSecurityException(
            "MORE_THAN_MAX_OCCURANCE", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, noOfOccurance, this
         );
      }
   }

   static boolean isParamOccuranceExceedsMaxLimit(int paramOccurance, int configuredMaxOccurance) {
      return configuredMaxOccurance != -1 && configuredMaxOccurance < paramOccurance;
   }

   static boolean isParamOccuranceLessThanMinLimit(int paramOccurance, int configuredMinOccurance, SecurityRequestWrapper request) {
      ActionRule rule = request.getURLActionRule();
      return configuredMinOccurance > paramOccurance && rule != null && isEnabledMinOccurrenceCheck(request, rule);
   }

   static boolean isEnabledMinOccurrenceCheck(SecurityRequestWrapper request, ActionRule rule) {
      return rule.isPatchURL() ? SecurityFilterProperties.getInstance(request).isEnabledPatchMethodMinOccurCheck() : true;
   }

   static Object getDecryptedValue(Object validatedValue) {
      if (validatedValue instanceof WrappedJSONObject) {
         return ((WrappedJSONObject)validatedValue).getDecryptedValue();
      } else {
         return validatedValue instanceof WrappedJSONArray ? ((WrappedJSONArray)validatedValue).getDecryptedValue() : null;
      }
   }

   public void setParamNameInRegex(boolean b) {
      if (b) {
         this.paramNameInRegex = Pattern.compile(this.paramName);
         this.isParamNameInRegex = b;
      }
   }

   public boolean isParamNameInRegex() {
      return this.isParamNameInRegex;
   }

   public Pattern getParamNameRegex() {
      return this.paramNameInRegex;
   }

   public boolean isContentReplacementEnabled() {
      return this.filterMatchedPattern;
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

   int getNumberOfOccurances(String[] parameterValues) {
      int noOfOccurance = 0;
      if (parameterValues == null) {
         return noOfOccurance;
      } else {
         for (String value : parameterValues) {
            if (!value.trim().equals("")) {
               if (this.isSplitDefined) {
                  noOfOccurance += this.splitPattern.split(value).length;
               } else {
                  noOfOccurance++;
               }
            }
         }

         return noOfOccurance;
      }
   }

   String getParameterValueForLogging(String parameterValue, String paramName) {
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      SecurityFilterProperties filterConfig = SecurityFilterProperties.getInstance(request);
      if (filterConfig == null
         || (!filterConfig.isExtraParamMaskingEnabled() || !this.isExtraParamRule) && !MaskUtil.isSecretComponent(paramName, filterConfig, this)) {
         if (filterConfig.getMaxLenForParamValInAppLog() != -1 && parameterValue.length() >= filterConfig.getMaxLenForParamValInAppLog()) {
            logger.log(
               Level.SEVERE,
               "Parameter value logging is skipped as the parameter value of length {0} exceeds the max limit {1} configured for logging",
               new Object[]{parameterValue.length(), filterConfig.getMaxLenForParamValInAppLog()}
            );
            return "";
         } else {
            return parameterValue;
         }
      } else {
         return "*****";
      }
   }

   private String validateParamValue(SecurityRequestWrapper request, String paramName, String parameterValue) {
      return this.validateParamValue(request, paramName, parameterValue, null);
   }

   String validateParamValue(SecurityRequestWrapper request, String paramName, String parameterValue, ParameterRule embedParamRule) {
      if (this.isTrim(request)) {
         parameterValue = parameterValue.trim();
      }

      SecurityFilterProperties filterProps = SecurityFilterProperties.getInstance(request);
      ActionRule actionRule = request.getURLActionRule();
      String encryptedValue = null;
      if (this.isEncryptedParam() || this.decrypt_label != null) {
         String decryptedValue = null;

         try {
            if (actionRule.isRequestPartialPayloadEncryptionEnabled()) {
               if (filterProps.getSecurityProvider().isEnabledPayloadEncryption(request, paramName)) {
                  encryptedValue = parameterValue;
                  decryptedValue = EncryptUtil.decrypt(parameterValue, SecurityUtil.getPayloadEncryptionKey(request));
               }
            } else {
               decryptedValue = filterProps.getSecurityProvider().decrypt(request, paramName, parameterValue, this.decrypt_label);
            }
         } catch (IAMSecurityException var10) {
            throw var10;
         } catch (Exception var11) {
            logger.log(
               Level.SEVERE,
               "Exception while decrypting the param {0}, value {1} for the URL {2}. Error : {3}",
               new Object[]{paramName, this.getParameterValueForLogging(parameterValue, paramName), request.getRequestURI(), var11.getMessage()}
            );
            throw new IAMSecurityException("UNABLE_TO_DECRYPT", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, this);
         }

         parameterValue = decryptedValue != null ? decryptedValue : parameterValue;
      }

      this.checkParamValueLength(request, paramName, parameterValue);
      if (this.isDeltaContent()) {
         SecurityProvider securityProvider = filterProps.getSecurityProvider();
         if (securityProvider != null) {
            logger.log(
               Level.FINE, "ParamName : {0}  DELTA CONTENT : {1} ", new Object[]{paramName, this.getParameterValueForLogging(parameterValue, paramName)}
            );
            parameterValue = securityProvider.getCompleteContent(request, paramName, parameterValue);
            logger.log(
               Level.FINE, "ParamName : {0}  COMPLETE CONTENT : {1}", new Object[]{paramName, this.getParameterValueForLogging(parameterValue, paramName)}
            );
         }
      }

      parameterValue = this.checkForDataType(request, paramName, parameterValue, embedParamRule);
      this.checkForRange(request, paramName, parameterValue);
      parameterValue = this.checkForXSS(request, paramName, parameterValue);
      parameterValue = this.checkForAllowedValueRegex(request, paramName, parameterValue);
      if (filterProps.isNormalizationEnabled() && this.isNormalizeEnabled()) {
         parameterValue = Normalizer.normalize(parameterValue, filterProps.getNormalizationForm());
      }

      if (embedParamRule == null && this.storeParameterValue) {
         if (this.isDecryptionEnabled() && encryptedValue == null) {
            encryptedValue = parameterValue;
         }

         if (encryptedValue != null) {
            request.addValidatedParameterValue(paramName, encryptedValue, parameterValue, this);
         } else {
            request.addValidatedParameterValue(paramName, parameterValue, this);
         }
      }

      return parameterValue;
   }

   void checkParamValueLength(HttpServletRequest request, String paramName, String parameterValue) {
      if (this.getMinLength() > parameterValue.length()) {
         logger.log(
            Level.SEVERE,
            "The parameter \"{0}\" for the URL \"{1}\" is less than the minimum length configured in the param rule :\n{2}",
            new Object[]{paramName, request.getRequestURI(), this.toString()}
         );
         throw new IAMSecurityException("LESS_THAN_MIN_LENGTH", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, this);
      } else if (this.getMaxLength() != -1 && this.getMaxLength() < parameterValue.length()) {
         logger.log(
            Level.SEVERE,
            "The parameter \"{0}\" for the URL \"{1}\" is greater than the maximum length configured in the param rule :\n{2}",
            new Object[]{paramName, request.getRequestURI(), this.toString()}
         );
         throw new IAMSecurityException("MORE_THAN_MAX_LENGTH", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, this);
      }
   }

   String checkForXSS(SecurityRequestWrapper request, String paramName, String parameterValue) {
      if (this.xssValidation != null && this.xssValidation.length() != 0 && (this.dataType == null || this.dataType.length() <= 0)) {
         ExecutionTimer xsstimer = ExecutionTimer.startInstance();

         try {
            String filterStr = SecurityUtil.applyXSSPattern(request, this.xssValidation, paramName, parameterValue);
            ZSEC_PERFORMANCE_ANOMALY.pushXssValidation(request.getRequestURI(), paramName, this.xssValidation, null, xsstimer);
            return filterStr;
         } catch (IAMSecurityException var6) {
            if (!var6.getErrorCode().equals("PATTERN_NOT_DEFINED")
               && !var6.getErrorCode().equals("INVALID_XSSFILTER_CONFIGURATION")
               && !var6.getErrorCode().equals("HTML_PARSE_FAILED")) {
               ZSEC_PERFORMANCE_ANOMALY.pushXssValidation(request.getRequestURI(), paramName, this.xssValidation, "XSS_DETECTED", xsstimer);
               logger.log(
                  Level.SEVERE,
                  "XSS detected for the parameter \"{0}\" in the request URI \"{1}\". The value is  \"{2}\" and the param rule is :\n{3}",
                  new Object[]{
                     paramName, request.getRequestURI(), XSSUtil.getLogString(this.getParameterValueForLogging(parameterValue, paramName)), this.toString()
                  }
               );
               throw new IAMSecurityException("XSS_DETECTED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, this);
            } else {
               throw var6;
            }
         }
      } else {
         return parameterValue;
      }
   }

   String checkForAllowedValueRegex(SecurityRequestWrapper request, String paramName, String parameterValue) {
      if (this.allowedValueRegex != null && this.allowedValueRegex.length() != 0 && !this.filterMatchedPattern) {
         ExecutionTimer rxMatchTimer = ExecutionTimer.startInstance();
         SecurityFilterProperties filterProps = SecurityFilterProperties.getInstance(request);
         RegexRule regexRule = filterProps.getRegexRule(this.allowedValueRegex);
         if (regexRule != null
            && SecurityUtil.matchPattern(
               parameterValue,
               regexRule.getPattern(),
               regexRule.getTimeOut(),
               regexRule.getIterationCount(),
               MaskUtil.isSecretComponent(paramName, filterProps, this)
            )) {
            ZSEC_PERFORMANCE_ANOMALY.pushRegexMatches(request.getRequestURI(), this.paramName, this.allowedValueRegex, null, rxMatchTimer);
            return parameterValue;
         } else {
            logger.log(
               Level.SEVERE,
               "Incorrect value for the parameter \"{0}\" in the request URI \"{1}\". The value is  \"{2}\" and loaded regex : {3} and param rule is :\n{4}",
               new Object[]{
                  paramName,
                  request.getRequestURI(),
                  this.getParameterValueForLogging(parameterValue, paramName),
                  regexRule != null ? regexRule.getValue() : null,
                  this.toString()
               }
            );
            ZSEC_PERFORMANCE_ANOMALY.pushRegexMatches(request.getRequestURI(), this.paramName, this.allowedValueRegex, "PATTERN_NOT_MATCHED", rxMatchTimer);
            throw new IAMSecurityException(
               "PATTERN_NOT_MATCHED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, this
            );
         }
      } else {
         return parameterValue;
      }
   }

   String checkForDataType(SecurityRequestWrapper request, String paramName, String parameterValue, ParameterRule embedParamRule) {
      if (this.dataType != null && this.dataType.length() != 0 && !"String".equals(this.dataType)) {
         Object resultObject = null;
         boolean isJSONTemplateDefined = false;
         boolean returnOriginalParamValue = true;

         try {
            if ("long".equals(this.dataType)) {
               resultObject = new Long(parameterValue);
            } else if ("int".equals(this.dataType)) {
               resultObject = new Integer(parameterValue);
            } else if ("float".equals(this.dataType)) {
               resultObject = new Float(parameterValue);
               if (this.precisionFormat != null) {
                  String result = String.format(this.precisionFormat, resultObject);
                  resultObject = new Float(result);
                  returnOriginalParamValue = false;
               }
            } else if ("double".equals(this.dataType)) {
               resultObject = new Double(parameterValue);
               if (this.precisionFormat != null) {
                  String result = String.format(this.precisionFormat, resultObject);
                  resultObject = new Double(result);
                  returnOriginalParamValue = false;
               }
            } else if ("short".equals(this.dataType)) {
               resultObject = new Short(parameterValue);
            } else if ("char".equals(this.dataType)) {
               if (parameterValue.length() == 1) {
                  resultObject = parameterValue.charAt(0);
               }
            } else if ("boolean".equals(this.dataType)) {
               if (parameterValue.equalsIgnoreCase("true") || parameterValue.equalsIgnoreCase("false")) {
                  resultObject = Boolean.valueOf(parameterValue);
               }
            } else if ("bigdecimal".equals(this.dataType)) {
               resultObject = new BigDecimal(parameterValue);
            } else if (this.dataType.startsWith("JSON")) {
               ActionRule rule = request.getURLActionRule();
               ParameterRule jsonParamRule = embedParamRule != null ? embedParamRule : this;
               String jsonTemplate = jsonParamRule.getJSONTemplate();
               String type = this.dataType;
               if ("JSONObject|JSONArray".equals(this.dataType)) {
                  type = parameterValue.trim().startsWith("{") ? "JSONObject" : "JSONArray";
               }

               if (!SecurityUtil.isValid(jsonTemplate) && this.templateParam == null && !this.isDynamicJSONTemplate) {
                  if (this.xssValidation == null) {
                     logger.log(Level.SEVERE, "Invalid Configuration found , JsonTemplate (static or Dynamic) is not defined for {0}", this);
                     throw new IAMSecurityException("INVALID_CONFIGURATION");
                  }

                  resultObject = SecurityUtil.applyJSONXSSPattern(request, type, this.xssValidation, paramName, parameterValue);
               } else {
                  isJSONTemplateDefined = true;
                  request.getURLActionRule().setJSONSecretParam(JSONTemplateRule.getKeyRule(jsonTemplate));

                  try {
                     if ("".equals(parameterValue.trim())) {
                        JSONTemplateRule.invalidValueCheck(jsonParamRule, request, SecurityFilterProperties.JSON_INVALID_VALUE_TYPE.EMPTYSTRING, null);
                        return parameterValue;
                     }

                     if ("null".equals(parameterValue)) {
                        JSONTemplateRule.invalidValueCheck(jsonParamRule, request, SecurityFilterProperties.JSON_INVALID_VALUE_TYPE.JSONNULL, null);
                        return parameterValue;
                     }

                     if ("JSONObject".equals(type)) {
                        resultObject = JSONTemplateRule.validateJSONObject(parameterValue, jsonParamRule);
                     } else {
                        resultObject = JSONTemplateRule.validateJSONArray(parameterValue, jsonParamRule);
                     }
                  } catch (IOException | JSONException var16) {
                     logger.log(
                        Level.SEVERE,
                        "\n Unable to parse String : \"{0}\" to : {1} & Exception Message : {2}",
                        new Object[]{this.getParameterValueForLogging(parameterValue, paramName), this.dataType, var16.getMessage()}
                     );
                     Exception jsonEx = new IAMSecurityException(
                        "JSON_PARSE_ERROR", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, this
                     );
                     jsonEx.initCause(var16);
                     throw jsonEx;
                  }
               }

               returnOriginalParamValue = false;
            } else if ("url".equals(this.dataType)) {
               String urlValidatorName = this.getTemplateName();
               if (SecurityUtil.isValid(urlValidatorName)) {
                  resultObject = SecurityUtil.validateURLParameter(paramName, parameterValue, this);
               }

               returnOriginalParamValue = false;
            } else if (ZSecConstants.DataType.getDataTypeList().contains(this.dataType)) {
               ParameterRule dataFormatParamRule = embedParamRule != null ? embedParamRule : this;
               String dataFormatTemplate = dataFormatParamRule.getTemplateName();
               boolean allowEmpty = dataFormatParamRule.isEmptyValueAllowed();
               if (!SecurityUtil.isValid(dataFormatTemplate)) {
                  logger.log(Level.SEVERE, "Invalid Configuration found , {0} Template is not defined for {1}", new Object[]{this.dataType, this});
                  throw new IAMSecurityException("INVALID_CONFIGURATION");
               }

               try {
                  resultObject = TemplateRule.validateDataFormat(paramName, parameterValue, dataFormatParamRule);
               } catch (IOException var14) {
                  logger.log(
                     Level.SEVERE,
                     "\n Unable to parse String : \"{0}\" to : {1} & Exception Message : {2}",
                     new Object[]{this.getParameterValueForLogging(parameterValue, paramName), this.dataType, var14.getMessage()}
                  );
                  throw new IAMSecurityException(
                     ZSecConstants.DataType.errorcodeMap.get(this.dataType),
                     request.getRequestURI(),
                     request.getRemoteAddr(),
                     request.getHeader("Referer"),
                     paramName,
                     this
                  );
               } catch (IAMSecurityException var15) {
                  throw new IAMSecurityException(
                     var15.getErrorCode(), request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, this
                  );
               }

               returnOriginalParamValue = false;
            } else if (this.dataType != null && this.dataType.startsWith("cleartext:")) {
               resultObject = SecurityUtil.applyClearTextPattern(request, this.dataType, paramName, parameterValue);
               returnOriginalParamValue = false;
            } else if ("xml".equalsIgnoreCase(this.dataType)) {
               try {
                  Element root = null;
                  if (this.xmlSchemaName == null && !this.xmlSchemaValidation) {
                     if (this.xssValidation == null) {
                        logger.log(
                           Level.SEVERE,
                           "Invalid Configuration found , type=\"xml\" must be defined with xss=\"...\" or xml-schema-validation=\"true\" for Conf {0}",
                           this
                        );
                        throw new IAMSecurityException("INVALID_CONFIGURATION");
                     }

                     XMLXSSRemover remover = new XMLXSSRemover(request, parameterValue, this.xssValidation, false);
                     root = remover.filterXSS();
                  } else {
                     XMLParameterValidation xmlParamValidation = new XMLParameterValidation(
                        request.getRequestWebContext(), parameterValue, false, this.xmlSchemaName
                     );
                     root = xmlParamValidation.validateXML();
                  }

                  returnOriginalParamValue = false;
                  resultObject = root;
               } catch (IAMSecurityException var17) {
                  if ("UNABLE_TO_PARSE_DOCUMENT".equals(var17.getErrorCode())) {
                     logger.log(Level.SEVERE, "Unable to parse xml document string \"{0}\"", this.getParameterValueForLogging(parameterValue, paramName));
                  }

                  if (var17.getErrorCode().equals("XSS_DETECTED")) {
                     logger.log(
                        Level.SEVERE,
                        "XSS detected for the parameter \"{0}\" in the request URI \"{1}\". The value is  \"{2}\" and the param rule is :\n{3}",
                        new Object[]{paramName, request.getRequestURI(), this.getParameterValueForLogging(parameterValue, paramName), this.toString()}
                     );
                     throw new IAMSecurityException(
                        "XSS_DETECTED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, this
                     );
                  }

                  throw new IAMSecurityException(
                     var17.getErrorCode(),
                     request.getRequestURI(),
                     request.getRemoteAddr(),
                     request.getHeader("Referer"),
                     paramName,
                     this,
                     var17.getXMLErrorMessage(),
                     var17.getXMLErrorLineNumber(),
                     var17.getXMLErrorColumnNumber()
                  );
               }
            }
         } catch (IAMSecurityException var18) {
            if (embedParamRule == null && isJSONTemplateDefined && !paramName.equals(var18.getParameterName())) {
               IAMSecurityException ex = new IAMSecurityException(
                  var18.getErrorCode(),
                  request.getRequestURI(),
                  request.getRemoteAddr(),
                  request.getHeader("Referer"),
                  paramName,
                  null,
                  var18.getParameterName(),
                  this,
                  var18.getParameterRule()
               );
               if (this.isThrowAllJSONError()) {
                  ex.setJsonExceptionList(var18.getErrorsList());
               } else {
                  ex.setJsonExceptionTrace(var18.getJsonExceptionTrace());
               }

               throw ex;
            }

            throw var18;
         } catch (NumberFormatException var19) {
            logger.log(
               Level.SEVERE,
               "Exception while parsing the datatype : \"{0}\" for the parameter \"{1}\" in the request URI \"{2}\". The value is  \"{3}\" and the param rule is :\n{4}\nException Message : Number Format Exception",
               new Object[]{this.dataType, paramName, request.getRequestURI(), this.getParameterValueForLogging(parameterValue, paramName), this.toString()}
            );
            throw new IAMSecurityException(
               "UNABLE_TO_PARSE_DATA_TYPE", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, this
            );
         } catch (Exception var20) {
            logger.log(
               Level.SEVERE,
               "Exception while parsing the datatype : \"{0}\" for the parameter \"{1}\" in the request URI \"{2}\". The value is  \"{3}\" and the param rule is :\n{4}\nException Message : {5}",
               new Object[]{
                  this.dataType,
                  paramName,
                  request.getRequestURI(),
                  this.getParameterValueForLogging(parameterValue, paramName),
                  this.toString(),
                  var20.getMessage()
               }
            );
            throw new IAMSecurityException(
               "UNABLE_TO_PARSE_DATA_TYPE", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, this
            );
         }

         if (resultObject != null) {
            if (embedParamRule == null && this.storeParameterValue) {
               Object encryptedValue = this.isEncryptedParam() ? parameterValue : resultObject;
               Object decryptedValue = this.isEncryptedParam() ? resultObject : getDecryptedValue(resultObject);
               request.addValidatedParameterValueObject(paramName, encryptedValue, decryptedValue, this);
            }

            return returnOriginalParamValue ? parameterValue : resultObject.toString();
         } else {
            logger.log(
               Level.SEVERE,
               "Incorrect datatype for the parameter \"{0}\" in the request URI \"{1}\". The value is  \"{2}\" and the param rule is :\n{3}",
               new Object[]{paramName, request.getRequestURI(), this.getParameterValueForLogging(parameterValue, paramName), this.toString()}
            );
            throw new IAMSecurityException(
               "DATATYPE_NOT_MATCHED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, this
            );
         }
      } else {
         return parameterValue;
      }
   }

   void checkForRange(HttpServletRequest request, String paramName, String parameterValue) {
      if (SecurityUtil.isValid(this.ranges)) {
         for (int i = 0; i < this.ranges.size(); i++) {
            if (((Range)this.ranges.get(i)).contains(parameterValue)) {
               return;
            }
         }

         logger.log(
            Level.SEVERE,
            "The parameter \"{0}\" for the URL \"{1}\" is out of the range value configured in the param rule :\n{2}",
            new Object[]{paramName, request.getRequestURI(), this.toString()}
         );
         throw new IAMSecurityException("OUT_OF_RANGE", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), paramName, this);
      }
   }

   String validateConfiguration(SecurityFilterProperties sfp) {
      if (this.dataType != null && this.dataType.length() != 0
         || this.allowedValueRegex != null && this.allowedValueRegex.length() != 0
         || this.xssValidation != null && this.xssValidation.length() != 0) {
         if (this.dataType != null && !"".equals(this.dataType) && !supportedDataTypes.matcher(this.dataType).matches()) {
            return "Unsupported data type \"" + this.dataType + "\" given for the parameter rule :\n" + this.toString() + "\n";
         } else if (this.dataType == null
            || !this.dataType.startsWith("JSON")
            || this.templateParam != null
            || this.jsonTemplate != null
            || this.xssValidation != null && this.xssValidation.length() != 0) {
            if ("xml".equalsIgnoreCase(this.dataType)) {
               if (this.xmlSchemaName != null && sfp.getXMLSchemaRule(this.xmlSchemaName) == null) {
                  return "XMLSchema rule for the name \"" + this.xmlSchemaName + "\" is not found for the parameter rule :\n" + this.toString() + "\n";
               }

               if (this.xmlSchemaValidation && sfp.getXMLSchemas().isEmpty()) {
                  return "XMLSchema is not configured in web.xml for XML data type, in the parameter rule :\n" + this.toString() + "\n";
               }

               if (this.xmlSchemaName == null && !this.xmlSchemaValidation && (this.xssValidation == null || this.xssValidation.length() == 0)) {
                  return "XML Schema or XSS Validation is not set for XML data type, in the rule :\n" + this.toString() + "\n";
               }
            }

            if (this.xssValidation != null
               && !"".equals(this.xssValidation)
               && !"throwerror".equalsIgnoreCase(this.xssValidation)
               && !"throw".equals(this.xssValidation)
               && !"escape".equalsIgnoreCase(this.xssValidation)
               && sfp.getXSSUtil(this.xssValidation) == null) {
               return "XSS Pattern definition for the pattern name \""
                  + this.xssValidation
                  + "\" is not found for the parameter rule :\n"
                  + this.toString()
                  + "\n";
            } else {
               int maxOccur = this.maxOccurrences;
               if (this.isParamNameInRegex) {
                  maxOccur = this.isMaxOccurrenceConfigured ? maxOccur : sfp.getDynamicParamsMaxOccurrenceLimit();
               }

               if (this.minOccurrences > maxOccur) {
                  return "Minimum occurences greater than max occurences for the rule :\n" + this.toString() + "\n";
               } else if (this.maxLength != -1 && this.minLength > this.maxLength) {
                  return "Minimum length greater than max length for the rule :\n" + this.toString() + "\n";
               } else if (this.split != null && this.split.length() > 0 && maxOccur == 1) {
                  return "Max-occurences should be more than one if split configured for the rule :\n" + this.toString() + "\n";
               } else {
                  return SecurityUtil.isValid(this.ranges) && !"int".equals(this.dataType) && !"long".equals(this.dataType)
                     ? "Range value specified for non-Integer and non-Long data type\n" + this.toString() + "\n"
                     : null;
               }
            }
         } else {
            return "JSONTemplate or XSSValidation  is not set for JSON data type, in the rule :\n" + this.toString() + "\n";
         }
      } else {
         return "Missing input validation. At least any one of \"type\", \"regex\" or \"xss\" should be configured for the parameter rule :\n"
            + this.toString()
            + "\n";
      }
   }

   @Override
   public String toString() {
      return "ParameterRule :: paramName : \""
         + this.paramName
         + "\" index : \""
         + this.getRangeNotation()
         + "\" paramNameInRegex : \""
         + this.paramNameInRegex
         + "\" allowedValueRegex : \""
         + this.allowedValueRegex
         + "\" minLength : \""
         + this.minLength
         + "\" maxLength : \""
         + this.maxLength
         + "\" minOccurrences : \""
         + this.minOccurrences
         + "\" maxOccurrences  : \""
         + this.maxOccurrences
         + "\" isParamNameInRegex : \""
         + this.isParamNameInRegex
         + "\" dataType : \""
         + this.dataType
         + "\" xssValidation : \""
         + this.xssValidation
         + "\" decrypt : \""
         + this.decrypt
         + "\" trim : \""
         + this.trim
         + "\" secret : \""
         + this.isMaskingEnabled()
         + "\" Range : \""
         + this.rangeStr
         + "\" defaultValue : \""
         + this.defaultValue
         + "\" template : \""
         + this.jsonTemplate
         + "\" xmlSchemaValidation : \""
         + this.xmlSchemaValidation
         + "\" xmlSchemaName : \""
         + this.xmlSchemaName
         + "\" arraySize : \""
         + this.arraySize
         + "\" allowEmpty : \""
         + this.allowEmpty
         + "\"";
   }

   public boolean isTrim(HttpServletRequest request) {
      return this.trim == null ? SecurityFilterProperties.getInstance(request).isTrimEnabled() : this.trim;
   }

   public boolean isTrim() {
      return this.trim == null ? false : this.trim;
   }

   public void setTrim(boolean trim) {
      this.trim = trim;
   }

   public void setSecret(boolean secret) {
      if (secret) {
         this.mask = "required";
      }
   }

   public boolean isSecret() {
      return this.isMaskingRequired();
   }

   public boolean isMaskingEnabled() {
      return this.mask != null;
   }

   public boolean isMaskingRequired() {
      return "required".equals(this.mask);
   }

   public boolean isMaskingRequiredPartially() {
      return "partial".equals(this.mask);
   }

   public int getPreserveCharPrefix() {
      return this.preserveCharPrefix;
   }

   public int getPreserveCharSuffix() {
      return this.preserveCharSuffix;
   }

   public int getPreserveCharLimit() {
      return this.preserveCharsLimitInPercent;
   }

   public boolean isInvalidAllowed() {
      return this.allowInvalid == null ? SecurityFilterProperties.getInstance(SecurityUtil.getCurrentRequest()).allowInvalidValue() : this.allowInvalid;
   }

   boolean isEmptyValueAllowed() {
      return this.allowEmpty == null ? SecurityFilterProperties.getInstance(SecurityUtil.getCurrentRequest()).allowEmptyValue() : this.allowEmpty;
   }

   public void setAllowInvalid(Boolean allowInvalid) {
      this.allowInvalid = allowInvalid;
   }

   public void setAllowEmpty(boolean allowEmpty) {
      this.allowEmpty = allowEmpty;
   }

   protected int getLimit() {
      return this.limit;
   }

   private void setLimit(int limit) {
      this.limit = limit;
   }

   protected int getPrecision() {
      return this.precision;
   }

   private void setPrecision(int precision) {
      this.precision = precision;
   }

   boolean isSplitDefined() {
      return this.isSplitDefined;
   }

   Pattern getSplitPattern() {
      return this.splitPattern;
   }

   public String getRangeNotation() {
      return this.index != null ? this.index.getRangeNotation() : null;
   }

   public boolean isPrimitive() {
      return this.isPrimitive;
   }

   public boolean isRegExValidation() {
      return this.isRegexValidation;
   }

   public boolean isSpamCheckEnabled() {
      return this.antispam;
   }

   public boolean isEditableOnValidation() {
      return this.isEditableOnValidation;
   }

   public boolean isExtraParamRule() {
      return this.isExtraParamRule;
   }

   public void setNonEmpty(boolean nonEmpty) {
      this.isValidInputStreamNeeded = nonEmpty;
   }

   public String getReplacementString() {
      return this.replacementString;
   }

   public void setReplacementString(String replacementStr) {
      this.replacementString = replacementStr;
   }

   public boolean isInputStreamRequired() {
      return this.isValidInputStreamNeeded;
   }

   public void inputStreamRequired(boolean streamRequired) {
      this.isValidInputStreamNeeded = streamRequired;
   }

   public String getDecryptLabel() {
      return this.decrypt_label;
   }

   public void setDecryptLabel(String decryptLabel) {
      this.decrypt_label = decryptLabel;
   }

   public String getPreserveChars() {
      return this.preserveChars;
   }

   public void setInputStreamMaxSizeInKB(long maxSizeInKB) {
      this.inputStreamMaxSizeInKB = maxSizeInKB;
   }

   public long getInputStreamMaxSizeInKB() {
      return this.inputStreamMaxSizeInKB;
   }

   boolean isInputStreamTypeBinary() {
      return "binary".equals(this.dataType);
   }

   public boolean isImportFile() {
      return this.isImportFile;
   }

   public void setImportFile(boolean importFile) {
      this.isImportFile = importFile;
   }

   public boolean isNormalizeEnabled() {
      return this.isNormalizeEnabled;
   }

   public void setThrowAllJSONError(boolean throwAllJSONError) {
      this.throwAllJSONError = throwAllJSONError;
   }

   protected boolean isArraySizeConfigured() {
      return this.isArraySizeConfigured;
   }

   public boolean isThrowAllJSONError() {
      return this.throwAllJSONError;
   }

   public boolean isDynamicJSONTemplate() {
      return this.isDynamicJSONTemplate;
   }

   public void setDynamicJSONTemplate(boolean isDynamicJSONTemplate) {
      this.isDynamicJSONTemplate = isDynamicJSONTemplate;
   }

   void setMask(String mask) {
      this.mask = mask;
   }

   public static enum ATTRIBUTES {
      type,
      maxlen,
      minlen,
      maxoccur,
      minoccur,
      split,
      defaultvalue;
   }
}
