package com.zoho.waf.old.rule;

import com.zoho.waf.old.Mode;
import com.zoho.waf.old.TYPE;
import com.zoho.waf.old.rule.policy.Policy;
import com.zoho.waf.old.rule.policy.WAFPolicyException;
import com.zoho.waf.old.rule.policy.WAFPolicyFactory;
import com.zoho.waf.old.util.CommonUtil;
import com.zoho.waf.old.util.Range;
import com.zoho.waf.old.util.RangeUtil;
import com.zoho.waf.old.util.TypeDiscovery;
import com.zoho.waf.util.SafeContentCheckerUtil;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.XMLUtil;
import java.util.AbstractMap.SimpleEntry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class Rule implements Cloneable {
   public static final int DEFAULT_RANGE_EXTENSION = 10;
   private static final Logger LOGGER = Logger.getLogger(Rule.class.getName());
   private Rule parent = null;
   protected String name = null;
   protected String type = null;
   protected TYPE typeObject = null;
   protected Mode mode = null;
   private String indexStr = null;
   private Range index = null;
   protected String policyReference = null;
   private int minOccurrence = 0;
   private int maxOccurrence = 1;
   Rule.ACTION action = null;
   private boolean secret;
   private String tag = null;
   private String modeString;
   private String identifier = "_" + Long.toString(System.currentTimeMillis() + CommonUtil.getSecureRandomNumber());
   private String preSplit;
   private boolean preTrim;
   private static final int DEFAULT_LIMIT = 10;
   private int limit = 0;
   protected SimpleEntry<String, String> primaryKey = null;

   public Rule(Rule parent, String name, TYPE type) {
      this.parent = parent;
      this.name = name;
      this.typeObject = type;
      if (type != null) {
         this.type = StringUtil.toLowerCase(type.name());
      }
   }

   public Rule(Rule parent, Element element) {
      this.parent = parent;
      if (element != null) {
         this.parent = parent;
         this.name = XMLUtil.getAttribute(element, "name");
         this.type = XMLUtil.getAttribute(element, "type");
         if (this.type != null) {
            this.typeObject = TYPE.valueOf(StringUtil.toUpperCase(this.type));
         }

         this.indexStr = XMLUtil.getAttribute(element, "index");
         if (this.indexStr != null) {
            this.index = RangeUtil.createFixedRangeForInteger("index", this.indexStr, 10, false);
         }

         this.policyReference = XMLUtil.getAttribute(element, "policy");
         String minOccurrenceStr = XMLUtil.getAttribute(element, "min-occurrence");
         if (minOccurrenceStr != null) {
            this.minOccurrence = Integer.parseInt(minOccurrenceStr);
         }

         String maxOccurrenceStr = XMLUtil.getAttribute(element, "max-occurrence");
         if (maxOccurrenceStr != null) {
            this.maxOccurrence = Integer.parseInt(maxOccurrenceStr);
         }

         String actionStr = XMLUtil.getAttribute(element, "action");
         if (actionStr != null) {
            this.action = Rule.ACTION.valueOf(actionStr);
         }

         this.secret = Boolean.parseBoolean(XMLUtil.getAttribute(element, "secret"));
         String modeStr = XMLUtil.getAttribute(element, "_c_mode");
         if (modeStr != null) {
            this.modeString = modeStr;
            this.mode = Mode.valueOf(modeStr);
         }

         String tagStr = XMLUtil.getAttribute(element, "tag");
         if (tagStr != null) {
            this.tag = tagStr;
         }

         String split = XMLUtil.getAttribute(element, "_pre_split");
         if (split != null) {
            this.preSplit = split;
         }

         String trim = XMLUtil.getAttribute(element, "_pre_trim");
         if (trim != null) {
            this.preTrim = Boolean.parseBoolean(trim);
         }

         String limitStr = XMLUtil.getAttribute(element, "limit");
         if (limitStr != null) {
            this.limit = Integer.parseInt(limitStr);
         }

         String primaryKey = XMLUtil.getAttribute(element, "primary-key");
         if (CommonUtil.isValid(primaryKey)) {
            this.primaryKey = new SimpleEntry<>(primaryKey, null);
         }
      }
   }

   public Rule getParent() {
      return this.parent;
   }

   public String getName() {
      return this.name;
   }

   public String getValidRuleName() {
      return CommonUtil.isValid(this.name) ? this.name : "";
   }

   public String getType() {
      return this.type;
   }

   public TYPE getTypeObject() {
      return this.typeObject;
   }

   protected void setIndex(String indexStr) {
      this.indexStr = indexStr;
      if (indexStr != null) {
         this.index = RangeUtil.createFixedRangeForInteger("index", indexStr, 10, false);
      }
   }

   public Range getIndex() {
      return this.index;
   }

   public String getPolicyReference() {
      return this.policyReference;
   }

   public int getMinOccurrence() {
      return this.minOccurrence;
   }

   public int getMaxOccurrence() {
      return this.maxOccurrence;
   }

   public boolean isSecret() {
      return this.secret;
   }

   public Rule.ACTION getAction() {
      return this.action != null ? this.action : Rule.ACTION.allow;
   }

   public void create() {
   }

   public boolean update(Object value) {
      return false;
   }

   public void setAttribute(Element child, Document doc, String variable, String value) {
      child.setAttribute(variable, value);
   }

   public Element toXML(Element child, Document doc) {
      if (this.name != null) {
         this.setAttribute(child, doc, "name", this.name);
      }

      if (this.type != null) {
         this.setAttribute(child, doc, "type", this.type);
      }

      if (this.indexStr != null) {
         this.setAttribute(child, doc, "index", this.indexStr);
      }

      if (this.policyReference != null) {
         this.setAttribute(child, doc, "policy", this.policyReference);
      }

      if (this.minOccurrence > 0) {
         this.setAttribute(child, doc, "min-occurrence", Long.toString(this.minOccurrence));
      }

      if (this.maxOccurrence > 1) {
         this.setAttribute(child, doc, "max-occurrence", Long.toString(this.maxOccurrence));
      }

      if (this.action != null) {
         this.setAttribute(child, doc, "action", this.action.toString());
      }

      if (this.secret) {
         this.setAttribute(child, doc, "secret", Boolean.toString(true));
      }

      if (this.modeString != null) {
         this.setAttribute(child, doc, "_c_mode", this.modeString);
      }

      if (this.preTrim) {
         this.setAttribute(child, doc, "_pre_trim", "true");
      }

      if (this.preSplit != null) {
         this.setAttribute(child, doc, "_pre_split", this.preSplit);
      }

      if (this.limit > 0 & this.limit != 10) {
         this.setAttribute(child, doc, "limit", Integer.toString(this.limit));
      }

      if (this.primaryKey != null) {
         this.setAttribute(child, doc, "primary-key", this.primaryKey.getKey());
      }

      return child;
   }

   public JSONObject toJSON() {
      JSONObject object = new JSONObject();
      if (this.name != null) {
         object.put("name", this.name);
      }

      if (this.type != null) {
         object.put("type", this.type);
      }

      if (this.indexStr != null) {
         object.put("index", this.indexStr);
      }

      if (this.policyReference != null) {
         object.put("policy", this.policyReference);
      }

      if (this.minOccurrence > 0) {
         object.put("min-occurrence", this.minOccurrence);
      }

      if (this.maxOccurrence > 1) {
         object.put("max-occurrence", this.maxOccurrence);
      }

      if (this.limit > 0 & this.limit != 10) {
         object.put("limit", this.limit);
      }

      if (this.action != null) {
         object.put("action", this.action);
      }

      if (this.secret) {
         object.put("secret", true);
      }

      if (this.modeString != null) {
         object.put("_c_mode", this.modeString);
      }

      if (this.preTrim) {
         object.put("_pre_trim", this.preTrim);
      }

      if (this.preSplit != null) {
         object.put("_pre_split", this.preSplit);
      }

      if (this.primaryKey != null) {
         object.put("primary-key", this.primaryKey.getKey());
      }

      return object;
   }

   public static Rule getRule(Rule parent, String name, Object value) {
      return getRule(parent, name, value, null);
   }

   public static Rule getRule(Rule parent, String name, Object value, OPERATOR operator) {
      TYPE type = TypeDiscovery.getType(value);
      Rule rule = null;
      switch (type) {
         case STRING:
            value = SafeContentCheckerUtil.getSafeString(value.toString());
            rule = new StringValueRule(parent, name, value, operator);
            break;
         case JSONOBJECT: {
            name = name != null ? name : "";
            Policy learnedPolicy = getAutoLearnedPolicy(parent, name, value, Policy.POLICY_TYPE.JSONOBJECT, "JO_");
            return new JSONObjectRule(parent, name, learnedPolicy.getName());
         }
         case JSONARRAY: {
            name = name != null ? name : "";
            Policy learnedPolicy = getAutoLearnedPolicy(parent, name, value, Policy.POLICY_TYPE.JSONARRAY, "JA_");
            return new JSONArrayRule(parent, name, learnedPolicy.getName());
         }
         case SHORT:
         case INT:
         case LONG:
         case DOUBLE:
         case FLOAT:
            rule = new NumericRule(parent, name, value, type);
            break;
         case BOOLEAN:
            rule = new BooleanRule(parent, name, value);
      }

      if (rule != null) {
         rule.create();
      }

      return rule;
   }

   private static Policy getAutoLearnedPolicy(Rule parentRule, String name, Object value, Policy.POLICY_TYPE policyType, String prefix) {
      String learnedPolicyName = prefix + name + parentRule.getIdentifier();
      return parentRule.getPolicy().containsPolicy(policyType, learnedPolicyName)
         ? parentRule.getPolicy().getPolicyByName(policyType, learnedPolicyName)
         : createAutoLearnedPolicy(parentRule, name, value, policyType, prefix, learnedPolicyName);
   }

   private static synchronized Policy createAutoLearnedPolicy(
      Rule parentRule, String name, Object value, Policy.POLICY_TYPE policyType, String prefix, String learnedPolicyName
   ) {
      if (parentRule.getPolicy().containsPolicy(policyType, learnedPolicyName)) {
         return parentRule.getPolicy().getPolicyByName(policyType, learnedPolicyName);
      } else {
         Policy learnedTemplate = WAFPolicyFactory.getPolicy(parentRule.getPolicy(), learnedPolicyName, policyType);
         learnedTemplate.setConfiguration(new Configuration("validation.mode", "learning"));
         Rule rule = null;
         if (policyType == Policy.POLICY_TYPE.JSONOBJECT) {
            rule = new JSONObjectRule(learnedTemplate, value);
         } else if (policyType == Policy.POLICY_TYPE.JSONARRAY) {
            rule = new JSONArrayRule(learnedTemplate, value);
         }

         rule.create();
         learnedTemplate.setRule(rule);

         try {
            parentRule.getPolicy().addPolicy(policyType, learnedTemplate);
         } catch (WAFPolicyException var9) {
            LOGGER.log(Level.SEVERE, "Exception Occurred while Learning Template {0} ", learnedPolicyName);
         }

         return learnedTemplate;
      }
   }

   public static Rule getRule(Rule parent, Element element) throws RuleException {
      String type = XMLUtil.getAttribute(element, "type");
      if (type == null) {
         String policyRef = XMLUtil.getAttribute(element, "policy");
         if (policyRef != null) {
            return new Rule(parent, element);
         }

         type = element.getNodeName();
      }

      TYPE typeName = TYPE.valueOf(StringUtil.toUpperCase(type));
      switch (typeName) {
         case STRING:
            return new StringValueRule(parent, element);
         case JSONOBJECT:
            return new JSONObjectRule(parent, element);
         case JSONARRAY:
            return new JSONArrayRule(parent, element);
         case SHORT:
         case INT:
         case LONG:
         case DOUBLE:
         case FLOAT:
            return new NumericRule(parent, element);
         case BOOLEAN:
            return new BooleanRule(parent, element);
         default:
            return null;
      }
   }

   public void setMode(Mode validationMode) {
      this.mode = validationMode;
   }

   public Policy getPolicy() {
      Rule parentForMode = this;
      if (this != null) {
         while (parentForMode != null && !(parentForMode instanceof Policy)) {
            parentForMode = parentForMode.parent;
         }
      }

      return (Policy)parentForMode;
   }

   public Mode getValidationMode() {
      if (this.mode != null) {
         return this.mode;
      } else {
         Rule parentForMode = this.parent;
         Mode parentMode = null;

         while (parentMode == null && parentForMode != null) {
            parentMode = parentForMode.getValidationMode();
            if (parentMode == null) {
               parentForMode = parentForMode.parent;
            }
         }

         return parentMode;
      }
   }

   public boolean isLearningModeEnabled() {
      return Mode.learning.equals(this.getValidationMode());
   }

   protected String getIdentifier() {
      return this.identifier;
   }

   public String getPreSpilt() {
      return this.preSplit;
   }

   public boolean getPreTrim() {
      return this.preTrim;
   }

   protected void setPreSplit(String separator) {
      this.preSplit = separator;
   }

   public void setMaxOccurrence(int maxOccur) {
      this.maxOccurrence = maxOccur;
   }

   public int getLimit() {
      return this.limit > 0 ? this.limit : 10;
   }

   public void setLimit(int limit) {
      this.limit = limit;
   }

   public boolean isRangeSubset(Rule rule) {
      if (this.index != null && rule.getIndex() != null) {
         Comparable<?> lowerlimit = rule.getIndex().getLowerLimit();
         Comparable<?> upperlimit = rule.getIndex().getUpperLimit();
         return this.index.contains(lowerlimit) && this.index.contains(upperlimit);
      } else {
         return false;
      }
   }

   public SimpleEntry<String, String> getPrimaryKey() {
      return this.primaryKey;
   }

   protected void setPrimaryKey(String name, String value) {
      if (this.primaryKey == null) {
         this.primaryKey = new SimpleEntry<>(name, value);
      }
   }

   @Override
   public Object clone() {
      try {
         return super.clone();
      } catch (CloneNotSupportedException var2) {
         LOGGER.log(Level.SEVERE, "Exception Occurred while creating  Clonened Object of Rule {0} , Ex : {1} ", new Object[]{this.getName(), var2.getMessage()});
         return null;
      }
   }

   public static enum ACTION {
      allow,
      block,
      log,
      add,
      append,
      update,
      validate,
      filter,
      truncate,
      remove,
      onInvalidremoveTag,
      onInvalidfilterTag,
      onInvalidencodeTag,
      encode,
      encodetag;

      // $VF: synthetic method
      private static Rule.ACTION[] $values() {
         return new Rule.ACTION[]{
            allow,
            block,
            log,
            add,
            append,
            update,
            validate,
            filter,
            truncate,
            remove,
            onInvalidremoveTag,
            onInvalidfilterTag,
            onInvalidencodeTag,
            encode,
            encodetag
         };
      }
   }

   public static enum CATEGORY {
      simple,
      pattern,
      complex;

      // $VF: synthetic method
      private static Rule.CATEGORY[] $values() {
         return new Rule.CATEGORY[]{simple, pattern, complex};
      }
   }
}
