package com.zoho.waf.old.rule;

import com.zoho.waf.old.TYPE;
import org.json.JSONObject;
import org.w3c.dom.Element;

public class BooleanRule extends ValueRule {
   public BooleanRule(Rule parent, Element element) {
      super(parent, element);
   }

   public BooleanRule(Rule parent, String name, Object value) {
      super(parent, name, value, TYPE.BOOLEAN);
   }

   @Override
   public JSONObject toJSON() {
      return super.toJSON();
   }
}
