package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.OperatorInterface;
import org.json.JSONObject;

public interface Condition {
   Object getReference();

   String getTag();

   OperatorInterface getOperator();

   default JSONObject toJSONObject() {
      JSONObject jsonObject = new JSONObject();
      if (this.getTag() != null) {
         jsonObject.put("TAG", this.getTag());
      }

      jsonObject.put("OP", this.getOperator());
      jsonObject.put("REF", this.getReference());
      return jsonObject;
   }
}
