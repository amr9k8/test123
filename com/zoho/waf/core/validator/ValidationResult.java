package com.zoho.waf.core.validator;

import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.util.format.FormatFactory;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import org.json.JSONArray;
import org.json.JSONObject;

public class ValidationResult {
   private final Rule rule;
   private boolean matched;
   private Object validatedObject = null;
   private Map<Property, ValidationResult> propertyResults;
   private Map<Component, ValidationResult> componentResults;
   private Map<String, ValidationResult> customComponentResults;
   private Set<ValidationResult> collectionRuleResults;

   public ValidationResult(Validator validator, boolean matched) {
      this(validator.getRule(), matched);
   }

   public ValidationResult(Rule rule, boolean matched) {
      this.rule = rule;
      this.matched = matched;
   }

   public Rule getRule() {
      return this.rule;
   }

   public void setMatched(boolean matched) {
      this.matched = matched;
   }

   public boolean isMatched() {
      return this.matched;
   }

   public void setValidatedObject(Object input) {
      this.validatedObject = input;
   }

   public Object getValidatedObject() {
      return this.validatedObject;
   }

   public Map<Property, ValidationResult> getPropertyResults() {
      return this.propertyResults;
   }

   public void setPropertyResults(Map<Property, ValidationResult> propertyResult) {
      this.propertyResults = propertyResult;
   }

   public void addPropertyResult(Property property, ValidationResult propertyResult) {
      if (this.propertyResults == null) {
         this.propertyResults = new HashMap<>();
      }

      this.propertyResults.put(property, propertyResult);
   }

   public Map<Component, ValidationResult> getComponentResults() {
      return this.componentResults;
   }

   public void setComponentResults(Map<Component, ValidationResult> componentResult) {
      this.componentResults = componentResult;
   }

   public Map<String, ValidationResult> getCustomComponentResults() {
      return this.customComponentResults;
   }

   public void addComponentResult(Component component, ValidationResult componentResult) {
      if (this.componentResults == null) {
         this.componentResults = new HashMap<>();
      }

      this.componentResults.put(component, componentResult);
   }

   public void addCustomComponentResult(String component, ValidationResult customComponentResult) {
      if (this.customComponentResults == null) {
         this.customComponentResults = new HashMap<>();
      }

      this.customComponentResults.put(component, customComponentResult);
   }

   public Set<ValidationResult> getCollectionRuleResults() {
      return this.collectionRuleResults;
   }

   public void setCollectionRuleResults(Set<ValidationResult> ruleResults) {
      this.collectionRuleResults = ruleResults;
   }

   public void addCollectionRuleResult(ValidationResult ruleResult) {
      if (this.collectionRuleResults == null) {
         this.collectionRuleResults = new HashSet<>();
      }

      this.collectionRuleResults.add(ruleResult);
   }

   public JSONObject toJSONObject() {
      JSONObject jsonObject = new JSONObject();
      jsonObject.put("RULE", this.rule.getData(FormatFactory.JSON).getOriginal());
      jsonObject.put("IS_MATCHED", this.matched);
      if (this.getPropertyResults() != null) {
         JSONObject propertyResults = new JSONObject();

         for (Entry<Property, ValidationResult> propertyResultEntry : this.getPropertyResults().entrySet()) {
            propertyResults.put(propertyResultEntry.getKey().getName(), propertyResultEntry.getValue().toJSONObject());
         }

         jsonObject.put("PROPERTY_RESULT", propertyResults);
      }

      if (this.getComponentResults() != null) {
         JSONObject componentResults = new JSONObject();

         for (Entry<Component, ValidationResult> componentResultEntry : this.getComponentResults().entrySet()) {
            componentResults.put(componentResultEntry.getKey().getName(), componentResultEntry.getValue().toJSONObject());
         }

         jsonObject.put("COMPONENT_RESULT", componentResults);
      }

      if (this.getCollectionRuleResults() != null) {
         JSONArray collectionRuleResults = new JSONArray();

         for (ValidationResult ruleResult : this.getCollectionRuleResults()) {
            collectionRuleResults.put(ruleResult.toJSONObject());
         }

         jsonObject.put("COLLECTION_RULE_RESULT", collectionRuleResults);
      }

      return jsonObject;
   }

   @Override
   public String toString() {
      return this.toJSONObject().toString();
   }
}
