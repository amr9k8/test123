package com.zoho.waf.old.validator;

import com.zoho.waf.old.rule.Rule;
import java.util.ArrayList;
import java.util.List;

public class CleanResult {
   private Object originalValue;
   private Rule rule;
   private Object parsedObject;
   private Boolean match;
   private Exception exception;
   private List<CleanResult> validResultChildren = null;
   private List<CleanResult> errorResultChildren = null;

   public CleanResult(Object originalValue, Rule rule) {
      this.originalValue = originalValue;
      this.rule = rule;
   }

   public CleanResult(String inputStr, Object object, Rule rule2) {
      this.originalValue = inputStr;
      this.parsedObject = object;
      this.rule = rule2;
   }

   public Object getOriginalValue() {
      return this.originalValue;
   }

   public Object getMaskedValue() {
      if (!this.rule.isSecret()) {
         return this.originalValue;
      } else {
         Object value = this.originalValue;
         if (!(value instanceof String[])) {
            return "*****";
         } else {
            String[] arrValue = (String[])value;

            for (int i = 0; i < arrValue.length; i++) {
               arrValue[i] = "*****";
            }

            return arrValue;
         }
      }
   }

   public Rule getMatchedRule() {
      return this.rule;
   }

   public Object getParsedObject() {
      return this.parsedObject;
   }

   public void setParsedObject(Object parsedObject) {
      this.parsedObject = parsedObject;
   }

   public Exception getException() {
      return this.exception;
   }

   public void setException(Exception exception) {
      this.setParsedObject(null);
      this.setMatch(false);
      this.exception = exception;
   }

   public boolean isMatched() {
      return this.match;
   }

   public void setMatch(Boolean match) {
      this.match = match;
   }

   public void update(Object validatedObject, boolean match) {
      this.parsedObject = validatedObject;
      this.match = match;
   }

   public void addChild(CleanResult child) {
      if (child.getException() != null) {
         if (this.errorResultChildren == null) {
            this.errorResultChildren = new ArrayList<>();
         }

         this.errorResultChildren.add(child);
      } else {
         if (this.validResultChildren == null) {
            this.validResultChildren = new ArrayList<>();
         }

         this.validResultChildren.add(child);
      }
   }

   public List<CleanResult> getChildren() {
      if (this.errorResultChildren != null && this.validResultChildren != null) {
         List<CleanResult> result = new ArrayList<>();
         result.addAll(this.errorResultChildren);
         result.addAll(this.validResultChildren);
         return result;
      } else if (this.errorResultChildren != null) {
         return this.errorResultChildren;
      } else {
         return this.validResultChildren != null ? this.validResultChildren : null;
      }
   }

   public List<CleanResult> getValidResultChildren() {
      return this.validResultChildren;
   }

   public List<CleanResult> getErrorResultChildren() {
      return this.errorResultChildren;
   }

   public boolean isClean() {
      return this.match != null && this.match && this.exception == null;
   }

   public String getResultAsString() {
      return this.parsedObject.toString();
   }

   public void updateOriginalInput(String[] array) {
      this.originalValue = array;
   }

   public void setValidatedResult(Object parsedObject, boolean match) {
      this.setMatch(match);
      this.setParsedObject(parsedObject);
   }
}
