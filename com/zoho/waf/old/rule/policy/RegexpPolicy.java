package com.zoho.waf.old.rule.policy;

import com.zoho.waf.old.rule.Rule;
import com.zoho.waf.util.XMLUtil;
import java.util.regex.Pattern;
import org.json.JSONObject;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public class RegexpPolicy extends Policy {
   private String patternString;
   private Pattern pattern;
   private int iterationCount;

   public RegexpPolicy(Rule parent, Element element, Policy.POLICY_TYPE type) {
      super(parent, element, type);
      this.patternString = XMLUtil.getAttribute(element, "value");
      if (this.patternString != null) {
         this.pattern = Pattern.compile(this.patternString);
      }
   }

   public Pattern getPattern() {
      return this.pattern;
   }

   @Override
   public JSONObject toJSON() {
      JSONObject jo = super.toJSON();
      jo.put("value", this.patternString);
      return jo;
   }

   @Override
   public Element toXML(Element child, Document doc) {
      Element parentEle = super.toXML(child, doc);
      parentEle.setAttribute("value", this.patternString);
      return child;
   }
}
