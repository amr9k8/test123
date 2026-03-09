package com.zoho.waf.old.rule;

import com.zoho.waf.old.TYPE;
import com.zoho.waf.old.rule.policy.Policy;
import com.zoho.waf.old.util.CommonUtil;
import com.zoho.waf.old.util.Range;
import com.zoho.waf.old.util.RangeUtil;
import com.zoho.waf.old.util.TypeDiscovery;
import com.zoho.waf.util.XMLUtil;
import java.util.LinkedList;
import java.util.List;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class JSONArrayRule extends ValueRule {
   private static final Logger LOGGER = Logger.getLogger(JSONArrayRule.class.getName());
   public static final String ARRAY_SIZE = "array.size";
   private String arraySizeRangeAsString;
   private Range arraySizeRange;
   private List<Rule> valueRules = new LinkedList<>();

   public JSONArrayRule(Rule parent, Element element) throws RuleException {
      super(parent, element);

      for (Element valueElement : XMLUtil.getChildElementsByTagName(element, "value")) {
         Rule rule = Rule.getRule(parent, valueElement);
         this.valueRules.add(rule);
      }

      this.arraySizeRange = this.computeArraySizeRange(Configuration.getConfigurationValue(element, "array.size"));
   }

   public JSONArrayRule(Policy learnedTemplate, Object value) {
      super(learnedTemplate, null, value, TYPE.JSONARRAY);
   }

   public JSONArrayRule(Rule rootConfig, String name, String templateRef) {
      super(rootConfig, name, null, TYPE.JSONARRAY);
      this.policyReference = templateRef;
   }

   public JSONArrayRule(Policy rootConfig, String templateRef) {
      this(rootConfig, null, templateRef);
   }

   private Range computeArraySizeRange(String arrayMaxSizeRange) {
      if (CommonUtil.isValid(arrayMaxSizeRange)) {
         Range range = RangeUtil.createRange(arrayMaxSizeRange, TYPE.INT);
         if (range != null) {
            this.arraySizeRangeAsString = arrayMaxSizeRange;
            return range;
         }
      }

      return null;
   }

   public void setTemplateReference(String jsonref) {
      this.policyReference = jsonref;
   }

   public Range getArraySizeRange() {
      if (this.arraySizeRange == null) {
         this.arraySizeRange = this.computeArraySizeRange(this.getPolicy().getConfigurationValue("array.size"));
      }

      return this.arraySizeRange;
   }

   public void updateArraySizeRange(int length) {
      if (this.arraySizeRange == null) {
         this.arraySizeRange = Range.createRange(0, length, "-");
      }

      if (length < (Integer)this.arraySizeRange.getLowerLimit()) {
         this.arraySizeRange = Range.createRange(length, (Integer)this.arraySizeRange.getUpperLimit(), "-");
      } else if ((Integer)this.arraySizeRange.getUpperLimit() < length) {
         this.arraySizeRange = Range.createRange((Integer)this.arraySizeRange.getLowerLimit(), length, "-");
      }
   }

   public List<Rule> getValueRulesList() throws RuleException {
      return this.valueRules;
   }

   @Override
   public void create() {
      List<String> list = this.getValueListOrValue();
      if (list != null) {
         super.create();
         this.setMaxLength(10000);

         for (String input : list) {
            TYPE type = TypeDiscovery.getType(input);
            if (type == TYPE.JSONARRAY) {
               JSONArray array = new JSONArray(input);
               if (array.length() == 0) {
                  this.addAndAllowVoidValueType(VoidValueType.JSON_VOID_VALUE_TYPE.EMPTY_OBJECT);
               }

               Rule lastValueRule = null;
               int start = 0;
               if (this.arraySizeRange != null) {
                  this.updateArraySizeRange(array.length());
               }

               for (int i = 0; i < array.length(); i++) {
                  Object object = array.get(i);
                  Rule ruleFromValue = Rule.getRule(this, null, object);
                  if (lastValueRule == null && this.valueRules != null && !this.valueRules.isEmpty()) {
                     lastValueRule = this.valueRules.get(0);
                  }

                  if (lastValueRule == null && (this.valueRules == null || this.valueRules.isEmpty())) {
                     this.valueRules = new LinkedList<>();
                     this.valueRules.add(ruleFromValue);
                     lastValueRule = ruleFromValue;
                  }

                  if (lastValueRule.getTypeObject() == ruleFromValue.getTypeObject()) {
                     lastValueRule.update(object.toString());
                     if (i > start) {
                        lastValueRule.setIndex(start + "-" + i);
                     }
                  } else {
                     int prev = i - 1;
                     if (prev > start) {
                        lastValueRule.setIndex(start + "-" + prev);
                     } else {
                        lastValueRule.setIndex(prev + "");
                     }

                     ruleFromValue.setIndex(i + "");

                     for (int k = 0; k < this.valueRules.size(); k++) {
                        Rule itrRule = this.valueRules.get(k);
                        int rulelowerlimit = (Integer)itrRule.getIndex().getLowerLimit();
                        int ruleFromValuelowerlimit = (Integer)ruleFromValue.getIndex().getLowerLimit();
                        if (rulelowerlimit > ruleFromValuelowerlimit) {
                           this.valueRules.remove(k);
                           k--;
                        }
                     }

                     if (this.valueRules.size() > 0) {
                        Rule prevValueRule = this.valueRules.get(this.valueRules.size() - 1);
                        if (!prevValueRule.isRangeSubset(ruleFromValue)) {
                           this.valueRules.add(ruleFromValue);
                           lastValueRule = ruleFromValue;
                        } else {
                           lastValueRule = prevValueRule;
                        }
                     } else {
                        this.valueRules.add(ruleFromValue);
                        lastValueRule = ruleFromValue;
                     }

                     start = i;
                  }
               }
            }
         }

         this.resetValueList();
      }
   }

   @Override
   public boolean update(Object value) {
      if (this.getPolicyReference() != null) {
         Policy templateRule = this.getPolicy().getPolicy(Policy.POLICY_TYPE.JSONARRAY, this.getPolicyReference());
         if (templateRule != null) {
            JSONArrayRule jsonPolicyRule = (JSONArrayRule)templateRule.getRule();
            return jsonPolicyRule.update(value);
         }
      }

      boolean ready = super.update(value);
      if (ready) {
         if (this.valueRules == null) {
            return false;
         }

         if (this.typeObject == TYPE.JSONARRAY) {
            JSONArray array;
            if (value instanceof JSONArray) {
               array = (JSONArray)value;
            } else {
               array = new JSONArray(value.toString());
            }

            if (array.length() == 0) {
               this.addAndAllowVoidValueType(VoidValueType.JSON_VOID_VALUE_TYPE.EMPTY_OBJECT);
            }

            if (this.arraySizeRange != null) {
               this.updateArraySizeRange(array.length());
            }

            for (int i = 0; i < array.length(); i++) {
               Object object = array.get(i);
               Rule ruleFromValue = Rule.getRule(this, null, object);
               if (this.valueRules.size() == 1) {
                  this.valueRules.get(0).update(object.toString());
               } else {
                  boolean add = true;

                  for (Rule storedRule : this.valueRules) {
                     if (storedRule.getIndex().contains(i)) {
                        storedRule.update(object.toString());
                        add = false;
                        break;
                     }
                  }

                  if (add) {
                     ruleFromValue.setIndex(i + "");
                     this.valueRules.add(ruleFromValue);
                  }
               }
            }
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

      if (object.has("value")) {
         object.remove("value");
      }

      if (!this.valueRules.isEmpty()) {
         JSONArray array = new JSONArray();

         for (Rule rule : this.valueRules) {
            array.put(rule.toJSON());
         }

         object.put("value", array);
      }

      if (this.arraySizeRange != null) {
         object.put(
            Configuration.getConfigurationName("array.size"),
            this.arraySizeRangeAsString != null ? this.arraySizeRangeAsString : CommonUtil.toRuleString(this.arraySizeRange)
         );
      }

      return object;
   }

   @Override
   public Element toXML(Element parent, Document doc) {
      Element parentEle = super.toXML(parent, doc);
      if (!this.valueRules.isEmpty()) {
         for (Rule rule : this.valueRules) {
            Element valueEle = doc.createElement("value");
            rule.toXML(valueEle, doc);
            parentEle.appendChild(valueEle);
         }
      }

      if (this.arraySizeRange != null) {
         parentEle.setAttribute(
            Configuration.getConfigurationName("array.size"),
            this.arraySizeRangeAsString != null ? this.arraySizeRangeAsString : CommonUtil.toRuleString(this.arraySizeRange)
         );
      }

      return parent;
   }
}
