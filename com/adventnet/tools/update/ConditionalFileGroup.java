package com.adventnet.tools.update;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.w3c.dom.Element;

public class ConditionalFileGroup {
   private Map<ConditionalFileGroup.FileUpgradeCriteria, String> criteriaVsValueMap = new HashMap<>();
   private ConditionalFileGroup.FileUpgradeCondition condition;

   public void setCriteria(ConditionalFileGroup.FileUpgradeCriteria criteria, String value) {
      this.criteriaVsValueMap.put(criteria, value);
   }

   public void setCondition(ConditionalFileGroup.FileUpgradeCondition condition) {
      if (condition == null) {
         if (this.criteriaVsValueMap.size() > 1) {
            this.condition = ConditionalFileGroup.FileUpgradeCondition.AND;
         }
      } else if (this.criteriaVsValueMap.size() > 1) {
         this.condition = condition;
      }
   }

   public boolean isConditionSatisfied() {
      boolean isExists = false;
      boolean isNotExists = false;

      for (ConditionalFileGroup.FileUpgradeCriteria criteria : this.criteriaVsValueMap.keySet()) {
         if (criteria == ConditionalFileGroup.FileUpgradeCriteria.EXISTS) {
            isExists = Files.exists(Paths.get(UpdateManagerUtil.getHomeDirectory(), this.criteriaVsValueMap.get(criteria)));
            if (this.criteriaVsValueMap.size() == 1) {
               return isExists;
            }
         } else if (criteria == ConditionalFileGroup.FileUpgradeCriteria.NOT_EXISTS) {
            isNotExists = !Files.exists(Paths.get(UpdateManagerUtil.getHomeDirectory(), this.criteriaVsValueMap.get(criteria)));
            if (this.criteriaVsValueMap.size() == 1) {
               return isNotExists;
            }
         }
      }

      if (this.criteriaVsValueMap.size() <= 1) {
         return true;
      } else {
         return this.condition != null && this.condition == ConditionalFileGroup.FileUpgradeCondition.OR ? isExists || isNotExists : isExists && isNotExists;
      }
   }

   public void convertToXmlElement(Element element) {
      if (element != null) {
         for (ConditionalFileGroup.FileUpgradeCriteria criteria : this.criteriaVsValueMap.keySet()) {
            if (criteria == ConditionalFileGroup.FileUpgradeCriteria.EXISTS) {
               element.setAttribute("exists", this.criteriaVsValueMap.get(criteria));
            }

            if (criteria == ConditionalFileGroup.FileUpgradeCriteria.NOT_EXISTS) {
               element.setAttribute("not-exists", this.criteriaVsValueMap.get(criteria));
            }
         }

         if (this.criteriaVsValueMap.size() > 1) {
            if (this.condition == null) {
               element.setAttribute("condition", "and");
            } else {
               element.setAttribute("condition", String.valueOf(this.condition).toLowerCase(Locale.ENGLISH));
            }
         }
      }
   }

   static enum FileUpgradeCondition {
      OR,
      AND;
   }

   static enum FileUpgradeCriteria {
      EXISTS("FC01", "exists"),
      NOT_EXISTS("FC02", "not-exists");

      private String code;
      private String criteriaName;

      private FileUpgradeCriteria(String code, String criteriaName) {
         this.code = code;
         this.criteriaName = criteriaName;
      }

      public String getCode() {
         return this.code;
      }

      public void setCode(String code) {
         this.code = code;
      }

      public String getCriteriaName() {
         return this.criteriaName;
      }

      public void setCriteriaName(String criteriaName) {
         this.criteriaName = criteriaName;
      }
   }
}
