package com.adventnet.iam.security;

import java.util.List;
import org.w3c.dom.Element;

public class ResponseRule {
   private ResponseLogRule responseLogRule = null;

   public ResponseRule(Element element) {
      this.initResponseLogRule(element);
   }

   private void initResponseLogRule(Element element) {
      List<Element> list = RuleSetParser.getChildNodesByTagName(element, "log");
      if (list != null) {
         if (list.size() == 1) {
            Element logElement = list.get(0);
            this.responseLogRule = new ResponseLogRule(logElement);
         } else if (list.size() != 0) {
            throw new RuntimeException("More than one response log rule is not allowed");
         }
      }
   }

   public ResponseLogRule getResponseLogRule() {
      return this.responseLogRule;
   }

   public void setResponseLogRule(ResponseLogRule logRule) {
      this.responseLogRule = logRule;
   }
}
