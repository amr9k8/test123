package com.zoho.waf.old.rule;

import com.zoho.waf.util.XMLUtil;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class NameValueRule extends Rule {
   private Rule valueRule;
   private Rule nameRule;

   public NameValueRule(Rule parent, Element paramElement) throws RuleException {
      super(parent, paramElement);
      Element nameElement = XMLUtil.getFirstChildElementByTagName(paramElement, "name");
      if (nameElement != null) {
         this.nameRule = Rule.getRule(parent, nameElement);
         Element valueElement = XMLUtil.getFirstChildElementByTagName(paramElement, "value");
         if (valueElement != null) {
            this.valueRule = Rule.getRule(parent, valueElement);
            if (this.nameRule.getMaxOccurrence() > 1) {
               this.valueRule.setMaxOccurrence(this.nameRule.getMaxOccurrence());
            }
         }
      } else {
         String type = XMLUtil.getAttribute(paramElement, "type");
         if (type != null) {
            this.valueRule = Rule.getRule(parent, paramElement);
         }
      }
   }

   public NameValueRule(Rule parent, Rule nameRule, Rule valueRule) {
      super(parent, null);
      this.nameRule = nameRule;
      this.valueRule = valueRule;
   }

   @Override
   public JSONObject toJSON() {
      if (this.nameRule == null) {
         return this.valueRule != null ? this.valueRule.toJSON() : super.toJSON();
      } else {
         JSONObject object = super.toJSON();
         object.put("NAME", this.nameRule.toJSON());
         if (this.valueRule != null) {
            object.put("VALUE", this.valueRule.toJSON());
         }

         return object;
      }
   }

   @Override
   public Element toXML(Element parent, Document doc) {
      if (this.nameRule == null) {
         return this.valueRule != null ? this.valueRule.toXML(parent, doc) : super.toXML(parent, doc);
      } else {
         Element parentEle = super.toXML(parent, doc);
         Element child1 = doc.createElement("name");
         this.nameRule.toXML(child1, doc);
         parentEle.appendChild(child1);
         if (this.valueRule != null) {
            Element child2 = doc.createElement("value");
            this.valueRule.toXML(child2, doc);
            parentEle.appendChild(child2);
         }

         return parentEle;
      }
   }

   public Rule getCompositeValueRule() {
      return this.valueRule;
   }

   public Rule getNameRule() {
      return this.nameRule;
   }

   @Override
   public boolean update(Object value) {
      return this.valueRule.update(value);
   }
}
