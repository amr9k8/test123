package com.zoho.waf.old.rule.policy;

import com.zoho.waf.old.rule.COMPONENT;
import com.zoho.waf.old.rule.CONFIG;
import com.zoho.waf.old.rule.JSONObjectRule;
import com.zoho.waf.old.rule.Rule;
import com.zoho.waf.old.rule.RuleException;
import com.zoho.waf.util.StringUtil;
import java.util.HashMap;
import java.util.Map;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class JSONObjectPolicy extends Policy {
   private Map<String, JSONObjectRule> rules = new HashMap<>();

   public JSONObjectPolicy(Rule parent, Element element, Policy.POLICY_TYPE type) {
      super(parent, element, type);
   }

   public JSONObjectPolicy(Rule parent, String learnedPolicyName, Policy.POLICY_TYPE type) {
      super(parent, learnedPolicyName, type);
   }

   @Override
   public void initComponent(Element element) throws RuleException, WAFPolicyException {
      String childTagName = element.getTagName();
      COMPONENT component = CONFIG.POLICY.getComponent(childTagName);
      if (component != null) {
         switch (component) {
            case jsonobject:
               if (this.getPrimaryKey() != null) {
                  JSONObjectRule rule = new JSONObjectRule(this, element);
                  if (this.rules.containsKey(rule.getPrimaryKey().getValue())) {
                     throw new WAFPolicyException(WAFPolicyErrorCode.ERROR_POLICY_JSONOBJECT_RULE_IS_ALREADY_FOUND, new Object[]{rule.getPrimaryKey()});
                  }

                  this.rules.put(rule.getPrimaryKey().getValue(), rule);
               } else {
                  super.initComponent(element);
               }
               break;
            default:
               super.initComponent(element);
         }
      }
   }

   public Map<String, JSONObjectRule> getRulesByPrimaryKey() {
      return this.rules;
   }

   public synchronized boolean update(JSONObjectRule rule) {
      if (rule.getPrimaryKey() != null) {
         if (!this.rules.containsKey(rule.getPrimaryKey().getValue())) {
            this.rules.put(rule.getPrimaryKey().getValue(), rule);
         }
      } else {
         this.setRule(rule);
      }

      return false;
   }

   @Override
   public Element toXML(Element parent, Document doc) {
      Element parentEle = super.toXML(parent, doc);

      for (JSONObjectRule rule : this.rules.values()) {
         Element htmlrule = doc.createElement(StringUtil.toLowerCase(this.getPolicyType().name()));
         rule.toXML(htmlrule, doc);
         htmlrule.removeAttribute("primary-key");
         parentEle.appendChild(htmlrule);
      }

      return parent;
   }
}
