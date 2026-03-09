package com.adventnet.iam.security;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import org.w3c.dom.Element;

public class OrCriteriaRule {
   private int minOccurrences = 1;
   private int maxOccurrences = 1;
   private Map<String, ParameterRule> paramRuleMap = new LinkedHashMap<>();

   public OrCriteriaRule(Element criteriaElem, String childTagName) {
      String minOccur = criteriaElem.getAttribute("min-occurrences");
      if (SecurityUtil.isValid(minOccur)) {
         this.minOccurrences = Integer.parseInt(minOccur);
      }

      String maxOccur = criteriaElem.getAttribute("max-occurrences");
      if (SecurityUtil.isValid(maxOccur)) {
         this.maxOccurrences = Integer.parseInt(maxOccur);
      }

      if (this.maxOccurrences == -1 || this.minOccurrences >= 0 && this.maxOccurrences >= 1 && this.minOccurrences <= this.maxOccurrences) {
         for (Element paramEle : RuleSetParser.getChildNodesByTagName(criteriaElem, childTagName)) {
            String paramName = paramEle.getAttribute("name");
            if (this.paramRuleMap.containsKey(paramName)) {
               throw new RuntimeException("Invalid configuration : Parameter rule '" + paramName + "' already defined under <or-criteria/> tag");
            }

            ParameterRule paramRule = new ParameterRule(paramEle);
            paramRule.skipDefaultMaxOccurrenceCheckForOrCriteriaParam = true;
            this.paramRuleMap.put(paramName, paramRule);
         }
      } else {
         throw new RuntimeException("Invalid configuration : Min/Max occurrences value configured in <or-criteria> rule is incorrect");
      }
   }

   public Collection<ParameterRule> getParameterRules() {
      return this.paramRuleMap.values();
   }

   public int getMinOccurrences() {
      return this.minOccurrences;
   }

   public int getMaxOccurrences() {
      return this.maxOccurrences;
   }

   @Override
   public String toString() {
      return "Or-Criteria Rule :: minOccurrences : \"" + this.minOccurrences + "\" maxOccurrences : \"" + this.maxOccurrences + "\"";
   }
}
