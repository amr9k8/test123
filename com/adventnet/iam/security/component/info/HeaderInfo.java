package com.adventnet.iam.security.component.info;

import com.adventnet.iam.security.HeaderRule;
import java.util.HashMap;
import java.util.Map;

public class HeaderInfo {
   private String value;
   private HeaderRule rule;
   private String infoStr;

   public HeaderInfo(String name, Object value, HeaderRule rule) {
      this.value = value.toString();
      this.rule = rule;
   }

   @Override
   public String toString() {
      if (this.infoStr == null) {
         Map<String, Object> infoMap = new HashMap<>();
         if (this.rule != null) {
            infoMap.put("secret", this.rule.getHeaderRule().isSecret());
         }

         infoMap.put("value", this.value);
         this.infoStr = infoMap.toString();
      }

      return this.infoStr;
   }
}
