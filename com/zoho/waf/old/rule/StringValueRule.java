package com.zoho.waf.old.rule;

import com.zoho.waf.old.TYPE;
import com.zoho.waf.old.rule.policy.Policy;
import com.zoho.waf.old.rule.policy.RegexpPolicy;
import com.zoho.waf.old.util.CommonUtil;
import com.zoho.waf.util.XMLUtil;
import com.zoho.waf.util.tool.regex.RegexGenerator;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class StringValueRule extends ValueRule {
   protected Pattern regex = null;
   List<String> regexNameList = null;
   List<Integer> vectIds = new ArrayList<>();
   List<Pattern> regexPatternList = null;
   private static final Logger LOGGER = Logger.getLogger(StringValueRule.class.getName());

   public StringValueRule(Rule parent, Element element) {
      super(parent, element);
      if (this.getTypeObject() == null) {
         this.typeObject = TYPE.STRING;
      }

      String regex = XMLUtil.getAttribute(element, "regex");
      if (regex != null) {
         this.regex = Pattern.compile(regex);
      }

      Element regexps = XMLUtil.getFirstChildElementByTagName(element, "regexp-list");
      if (regexps != null) {
         List<Element> regexp = XMLUtil.getChildElementsByTagName(regexps, "regexp");
         if (regexp.size() > 0) {
            for (Element regexEle : regexp) {
               String policy = XMLUtil.getAttribute(regexEle, "policy");
               String value = XMLUtil.getAttribute(regexEle, "value");
               if (CommonUtil.isValid(policy)) {
                  if (this.regexNameList == null) {
                     this.regexNameList = new ArrayList<>();
                  }

                  this.regexNameList.add(policy);
               } else if (CommonUtil.isValid(value)) {
                  if (this.regexPatternList == null) {
                     this.regexPatternList = new ArrayList<>();
                  }

                  this.regexPatternList.add(Pattern.compile(value));
               }
            }
         }
      }

      OPERATOR operator = this.getOperator();
      if (operator != null) {
         if (operator == OPERATOR.REGEX_MATCHES || operator == OPERATOR.REGEX_FIND) {
            this.regex = Pattern.compile(this.getValue());
         }
      } else if (this.regex == null && this.regexNameList == null && this.regexPatternList == null) {
         this.setOperator(OPERATOR.EQUALS);
      } else {
         this.setOperator(OPERATOR.REGEX_MATCHES);
      }
   }

   public StringValueRule(Rule parent, String name, Object value, OPERATOR operator) {
      super(parent, name, value, TYPE.STRING);
      this.setOperator(operator);
   }

   public StringValueRule(Rule parent, String name, Object value) {
      super(parent, name, value, TYPE.STRING);
   }

   public StringValueRule(String name, List<Pattern> allowedRegexps, List<String> allowedValues, String action, String description) {
      super(null, null);
      this.name = name;
      this.typeObject = TYPE.STRING;
      if (action != null) {
         this.action = Rule.ACTION.valueOf(action);
      }

      this.regexPatternList = allowedRegexps;
      if (allowedValues != null) {
         for (String allowedValue : allowedValues) {
            this.addValue(allowedValue);
         }
      }
   }

   public Pattern getRegex() {
      return this.regex;
   }

   @Override
   public void create() {
      List<String> list = this.getValueListOrValue();
      if (list != null) {
         super.create();

         try {
            RegexGenerator generator = new RegexGenerator(list);
            String generatedRegex = generator.getRegex();
            this.regex = Pattern.compile(generatedRegex);
            this.setOperator(OPERATOR.REGEX_MATCHES);
         } catch (Exception var4) {
            LOGGER.log(
               Level.SEVERE,
               "CREATE : Exception occurred while generating regex exception : {0}, Rule Name : {1} , value : {2} ",
               new Object[]{var4.getMessage(), this.getName(), list}
            );
         }

         this.resetValueList();
      }
   }

   @Override
   public boolean update(Object value) {
      boolean ready = super.update(value);
      if (ready) {
         try {
            RegexGenerator generator = new RegexGenerator(this.getValueListOrValue(), this.regex);
            String generatedRegex = generator.getRegex();
            if (this.regex == null || !generatedRegex.equals(this.getRegex().pattern())) {
               this.regex = Pattern.compile(generatedRegex);
               this.setOperator(OPERATOR.REGEX_MATCHES);
            }
         } catch (Exception var5) {
            LOGGER.log(
               Level.SEVERE,
               "UPDATE : Exception occurred while generating regex exception : {0}, value : {1}  , Exising regex {2}, Rule : {3} ",
               new Object[]{var5.getMessage(), this.getValueListOrValue(), this.regex, this.getName()}
            );
         }
      }

      return ready;
   }

   @Override
   public JSONObject toJSON() {
      JSONObject object = super.toJSON();
      if (object == null) {
         object = new JSONObject();
      }

      if (this.regex != null) {
         object.put("regex", this.regex.pattern());
      }

      if (this.regexNameList != null && this.regexNameList.size() > 0) {
         JSONArray nameList = new JSONArray();

         for (String reName : this.regexNameList) {
            nameList.put(reName);
         }

         object.put("policy", nameList);
      }

      if (this.regexPatternList != null && this.regexPatternList.size() > 0) {
         JSONArray patternList = new JSONArray();

         for (Pattern rePattern : this.regexPatternList) {
            patternList.put(rePattern.toString());
         }

         object.put("regex-pattern", patternList);
      }

      return object;
   }

   @Override
   public Element toXML(Element grandParent, Document doc) {
      Element grandEle = super.toXML(grandParent, doc);
      if (this.regex != null) {
         grandEle.setAttribute("regex", this.regex.pattern());
      }

      Element parent = doc.createElement("regexp-list");
      if (this.regexNameList != null && this.regexNameList.size() > 0) {
         for (String reName : this.regexNameList) {
            Element child = doc.createElement("regexp");
            child.setAttribute("name", reName);
            parent.appendChild(child);
         }

         grandEle.appendChild(parent);
      }

      if (this.regexPatternList != null && this.regexPatternList.size() > 0) {
         for (Pattern rePattern : this.regexPatternList) {
            Element child = doc.createElement("regexp");
            child.setAttribute("value", rePattern.toString());
            parent.appendChild(child);
         }

         grandEle.appendChild(parent);
      }

      return grandParent;
   }

   public List<String> getRegexNameList() {
      return this.regexNameList;
   }

   public List<Pattern> getRegexPatternList() {
      return this.regexPatternList;
   }

   public RegexpPolicy getPatternRule(String regexname) {
      Policy policy = this.getPolicy();
      if (policy != null) {
         Policy regexPolicy = policy.getPolicy(Policy.POLICY_TYPE.REGEXP, regexname);
         if (regexPolicy != null) {
            return (RegexpPolicy)regexPolicy;
         }
      }

      return null;
   }

   public void setPattern(Pattern uriPattern) {
      this.regex = uriPattern;
   }

   public boolean isPatternRule() {
      return this.regex != null;
   }
}
