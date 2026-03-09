package com.zoho.waf.api.http;

import com.zoho.waf.agent.WAFAgentRuleEngineManager;
import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIErrorCode;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleEngineManager;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.pii.PIIType;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public abstract class WAFAppHttpAPIComponent implements DataFormattable {
   private static final Logger LOGGER = Logger.getLogger(WAFAppHttpAPIComponent.class.getName());
   private static final String HTTP_API_COMPONENT_AUTO_ID = "HTTP_API_COMPONENT_AUTO_ID";
   public static final String NAME_REGEX_REFERENCE = "NAME_REGEX_REFERENCE";
   public static final String NAME = "NAME";
   public static final String VALUE_RULE = "VALUE_RULE";
   public static final String IS_PATTERN = "IS_PATTERN";
   public static final String IS_SECRET = "IS_SECRET";
   public static final String IS_MANDATORY = "IS_MANDATORY";
   public static final String MAX_OCCURRENCE = "MAX_OCCURRENCE";
   public static final String MIN_OCCURRENCE = "MIN_OCCURRENCE";
   public static final String SPLIT_SEPARATOR = "SPLIT_SEPARATOR";
   public static final String PIITYPE = "PIITYPE";
   private long apiComponentAutoId = -1L;
   protected String name;
   protected String nameRegexReference;
   protected Pattern namePattern;
   protected boolean isPattern;
   private boolean isSecret;
   private boolean isMandatory;
   private int minOccurrence = -1;
   private int maxOccurrence = -1;
   private String splitSeparator;
   protected Rule valueRule;
   private Set<PIIType> piiTypes;

   public WAFAppHttpAPIComponent(WAFApp app, DataFormat data) throws RuleException, APIException {
      this.apiComponentAutoId = WAFCommonUtil.toLong(data.getString("HTTP_API_COMPONENT_AUTO_ID"));
      this.name = data.getString("NAME");
      this.isPattern = WAFCommonUtil.toBoolean(data.get("IS_PATTERN"));
      if (this.isPattern) {
         this.nameRegexReference = data.getString("NAME_REGEX_REFERENCE");
         if (this.nameRegexReference == null) {
            throw new APIException(APIErrorCode.INVALID_NAME_PATTERN);
         }

         this.setNamePattern(this.nameRegexReference);
      }

      this.isSecret = WAFCommonUtil.toBoolean(data.get("IS_SECRET"));
      this.isMandatory = WAFCommonUtil.toBoolean(data.get("IS_MANDATORY"));
      this.minOccurrence = WAFCommonUtil.toInt(data.get("MIN_OCCURRENCE"));
      this.maxOccurrence = WAFCommonUtil.toInt(data.get("MAX_OCCURRENCE"));
      this.splitSeparator = data.getString("SPLIT_SEPARATOR");
      DataFormat ruleDataFormat = data.getFirstChildAsFormat("VALUE_RULE");
      if (ruleDataFormat != null) {
         this.initValueRule(ruleDataFormat);
      }

      String piiTypeNames = data.getString("PIITYPE");
      if (piiTypeNames != null) {
         this.piiTypes = new HashSet<>();

         for (String piiTypeName : StringUtil.splitToList(',', piiTypeNames)) {
            PIIType piiType = app.getWAFPortal().getPIIType(piiTypeName);
            if (piiType == null) {
               LOGGER.log(Level.SEVERE, "Invalid PIIType name");
               throw new APIException(APIErrorCode.PII_TYPE_INITIALIZATION_FAILED);
            }

            this.piiTypes.add(piiType);
         }
      }
   }

   protected void initValueRule(DataFormat ruleDataFormat) throws RuleException {
   }

   public WAFAppHttpAPIComponent(String componentName) {
      this.name = componentName;
   }

   public WAFAppHttpAPIComponent(String componentName, Set<PIIType> piiTypes) {
      this.name = componentName;
      this.piiTypes = piiTypes;
   }

   public Pattern getNamePattern() {
      return this.namePattern;
   }

   private void setNamePattern(String name) throws RuleException {
      this.namePattern = WAFAgentRuleEngineManager.getInstance().getRegex(name);
      if (this.namePattern == null) {
         this.namePattern = Pattern.compile(name);
      }
   }

   public long getParamAutoId() {
      return this.apiComponentAutoId;
   }

   protected void initValueRule(String[] values) throws RuleException {
      if (values != null) {
         for (String value : values) {
            if (this.valueRule == null) {
               RuleEngineManager ruleEngineManager = WAFAgentRuleEngineManager.getInstance();
               this.valueRule = ruleEngineManager.getRuleWithLearning(null, this.name, value);
            } else {
               this.valueRule.update(value);
            }
         }
      }
   }

   public Rule getValueRule() {
      return this.valueRule;
   }

   public String getName() {
      return this.name;
   }

   public String getNameRegexReference() {
      return this.nameRegexReference;
   }

   public boolean isPattern() {
      return this.isPattern;
   }

   public boolean isSecret() {
      return this.isSecret;
   }

   public boolean isMandatory() {
      return this.isMandatory;
   }

   public int getMaxOccurrence() {
      return this.maxOccurrence;
   }

   public int getMinOccurrence() {
      return this.minOccurrence;
   }

   public String getSplitSeparator() {
      return this.splitSeparator;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat dataFormat = formatter.newInstance();
      if (this.getParamAutoId() != -1L) {
         dataFormat.put("HTTP_API_COMPONENT_AUTO_ID", this.getParamAutoId());
      }

      dataFormat.put("NAME", this.getName());
      if (this.isPattern()) {
         dataFormat.put("IS_PATTERN", this.isPattern());
         dataFormat.put("NAME_REGEX_REFERENCE", this.getNameRegexReference());
      }

      if (this.isSecret()) {
         dataFormat.put("IS_SECRET", this.isSecret());
      }

      if (this.getValueRule() != null) {
         dataFormat.putChildViaFormat("VALUE_RULE", this.getValueRule().getData(formatter));
      }

      if (this.isMandatory) {
         dataFormat.put("IS_MANDATORY", this.isMandatory());
      }

      if (this.maxOccurrence != -1) {
         dataFormat.put("MAX_OCCURRENCE", this.getMaxOccurrence());
      }

      if (this.minOccurrence != -1) {
         dataFormat.put("MIN_OCCURRENCE", this.getMinOccurrence());
      }

      if (this.splitSeparator != null) {
         dataFormat.put("SPLIT_SEPARATOR", this.getSplitSeparator());
      }

      if (this.piiTypes != null) {
         Collection<DataFormat> piiTypesData = new ArrayList<>();

         for (PIIType piiType : this.piiTypes) {
            piiTypesData.add(piiType.getData(formatter));
         }

         dataFormat.putChildViaFormat("PIITYPE", piiTypesData);
      }

      return dataFormat;
   }
}
