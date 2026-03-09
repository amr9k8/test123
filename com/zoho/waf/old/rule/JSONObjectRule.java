package com.zoho.waf.old.rule;

import com.zoho.waf.old.TYPE;
import com.zoho.waf.old.rule.policy.Policy;
import com.zoho.waf.old.util.CommonUtil;
import com.zoho.waf.old.util.TypeDiscovery;
import com.zoho.waf.util.XMLUtil;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class JSONObjectRule extends ValueRule {
   private static final Logger LOGGER = Logger.getLogger(JSONObjectRule.class.getName());
   private List<NameValueRule> dynamicRules = new LinkedList<>();
   private Map<String, NameValueRule> keyRuleMap = new HashMap<>();
   public static final String IGNORE_EXTRA_KEY = "ignore.extra.key";
   private boolean isIgnoreExtraKey;

   public JSONObjectRule(Rule parent, Element element) throws RuleException {
      super(parent, element);
      this.setDirectives();

      for (Element keyElement : XMLUtil.getChildElementsByTagName(element, "key")) {
         NameValueRule rule = new NameValueRule(parent, keyElement);
         if (rule.getName() != null) {
            if (parent.getPrimaryKey() != null && rule.getName().equals(parent.getPrimaryKey().getKey())) {
               this.setPrimaryKey(rule.getName(), ((ValueRule)rule.getCompositeValueRule()).getValue());
            }

            this.keyRuleMap.put(rule.getName(), rule);
         } else {
            this.dynamicRules.add(rule);
         }
      }

      this.isIgnoreExtraKey = CommonUtil.isValid(this.getPolicy().getConfigurationValue("ignore.extra.key"))
         ? Boolean.parseBoolean(this.getPolicy().getConfigurationValue("ignore.extra.key"))
         : false;
   }

   public JSONObjectRule(Policy learnedTemplate, Object value) {
      super(learnedTemplate, null, value, TYPE.JSONOBJECT);
      this.setDirectives();
   }

   public JSONObjectRule(Policy rootConfig, String templateRef) {
      this(rootConfig, null, templateRef);
   }

   public JSONObjectRule(Rule rootConfig, String name, String templateRef) {
      super(rootConfig, name, null, TYPE.JSONOBJECT);
      this.policyReference = templateRef;
   }

   private void setDirectives() {
   }

   public Map<String, NameValueRule> getValueRulesMap() throws RuleException {
      return this.keyRuleMap;
   }

   @Override
   public void create() {
      List<String> list = this.getValueListOrValue();
      if (list != null) {
         super.create();
         this.setMaxLength(10000);

         for (String input : list) {
            TYPE type = TypeDiscovery.getType(input);
            if (type == TYPE.JSONOBJECT) {
               JSONObject object = new JSONObject(input);
               if (object.length() == 0) {
                  this.addAndAllowVoidValueType(VoidValueType.JSON_VOID_VALUE_TYPE.EMPTY_OBJECT);
               }

               this.updateRuleFromJSONObject(object);
            }
         }

         this.resetValueList();
      }
   }

   @Override
   public boolean update(Object value) {
      if (this.getPolicyReference() != null) {
         Policy templateRule = this.getPolicy().getPolicy(Policy.POLICY_TYPE.JSONOBJECT, this.getPolicyReference());
         if (templateRule != null) {
            JSONObjectRule jsonPolicyRule = (JSONObjectRule)templateRule.getRule();
            return jsonPolicyRule.update(value);
         }
      }

      boolean ready = super.update(value);
      if (ready) {
         if (this.keyRuleMap == null) {
            return false;
         }

         if (this.typeObject == TYPE.JSONOBJECT) {
            JSONObject object;
            if (value instanceof JSONObject) {
               object = (JSONObject)value;
            } else {
               object = new JSONObject(value.toString());
            }

            if (object.length() == 0) {
               this.addAndAllowVoidValueType(VoidValueType.JSON_VOID_VALUE_TYPE.EMPTY_OBJECT);
            }

            this.updateRuleFromJSONObject(object);
         }
      }

      return ready;
   }

   private void updateRuleFromJSONObject(JSONObject object) {
      for (String key : object.keySet()) {
         Object value = object.get(key);
         this.updateKeyRule(key, value);
      }
   }

   public void updateKeyRule(String key, Object value) {
      Rule valueRule = null;
      if (this.keyRuleMap != null) {
         valueRule = this.keyRuleMap.get(key);
      }

      if (valueRule == null) {
         this.addKeyRule(new NameValueRule(this, null, Rule.getRule(this, key, value, OPERATOR.EQUALS)));
      } else {
         valueRule.update(value.toString());
      }
   }

   private void addKeyRule(NameValueRule rule) {
      if (this.keyRuleMap == null) {
         this.keyRuleMap = new HashMap<>();
      }

      String name = rule.getCompositeValueRule().getName();
      Policy parent = this.getPolicy();
      if (parent.getPrimaryKey() != null && parent.getPrimaryKey().getKey().equals(name)) {
         this.setPrimaryKey(name, ((ValueRule)rule.getCompositeValueRule()).getValue());
      }

      this.keyRuleMap.put(name, rule);
   }

   @Override
   public JSONObject toJSON() {
      JSONObject object = super.toJSON();
      if (object == null) {
         object = new JSONObject();
      }

      if (!this.keyRuleMap.isEmpty()) {
         JSONArray array = new JSONArray();

         for (Rule rule : this.keyRuleMap.values()) {
            array.put(rule.toJSON());
         }

         object.put("keys", array);
      }

      if (!this.dynamicRules.isEmpty()) {
         JSONArray array = new JSONArray();

         for (Rule rule : this.dynamicRules) {
            array.put(rule.toJSON());
         }

         object.put("dynamic-keys", array);
      }

      return object;
   }

   @Override
   public Element toXML(Element parent, Document doc) {
      Element parentEle = super.toXML(parent, doc);
      if (!this.keyRuleMap.isEmpty()) {
         try {
            for (Rule rule : this.keyRuleMap.values()) {
               Element child = doc.createElement("key");
               rule.toXML(child, doc);
               parentEle.appendChild(child);
            }
         } catch (Exception var7) {
            LOGGER.log(Level.SEVERE, var7.getMessage());
         }
      }

      if (!this.dynamicRules.isEmpty()) {
         for (Rule rule : this.dynamicRules) {
            Element child = doc.createElement("key");
            rule.toXML(child, doc);
            parentEle.appendChild(child);
         }
      }

      return parent;
   }

   public void setTemplateReference(String jsonref) {
      this.policyReference = jsonref;
   }

   public List<NameValueRule> getDynamicRulesList() throws RuleException {
      return this.dynamicRules;
   }

   public boolean isIgnoreExtraKey() {
      return this.isIgnoreExtraKey;
   }
}
