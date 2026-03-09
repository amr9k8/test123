package com.manageengine.ads.fw.logparser.parser.actions;

import com.manageengine.ads.fw.util.StrUtil;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.commons.collections4.OrderedIterator;
import org.apache.commons.collections4.set.ListOrderedSet;
import org.apache.commons.lang3.math.NumberUtils;

public class ApplyWhenAction {
   private final Long ruleID;
   private final String keyField;
   private final ApplyWhenAction.CONDITION condition;
   private ListOrderedSet values = new ListOrderedSet();
   private Pattern pattern = null;
   private Matcher matcher = null;

   public ApplyWhenAction(Long ruleID, String keyField, ApplyWhenAction.CONDITION condition) {
      this.ruleID = ruleID;
      this.keyField = keyField;
      this.condition = condition;
   }

   public Long getRuleID() {
      return this.ruleID;
   }

   public String getKeyField() {
      return this.keyField;
   }

   public ApplyWhenAction.CONDITION getCondition() {
      return this.condition;
   }

   public ApplyWhenAction setValue(String value) {
      this.values.clear();
      this.pattern = null;
      this.matcher = null;
      if (value != null && value.length() != 0) {
         switch (this.condition) {
            case EQUALS:
            case CONTAINS:
            case REGEX:
               this.values.add(value);
               break;
            case MULTI:
               this.values.addAll(StrUtil.commaDelimitedListToSet(value));
               break;
            case RANGE:
            case MULTI_RANGE:
               for (String stringValue : StrUtil.commaDelimitedListToSet(value)) {
                  String[] pair = StrUtil.delimitedListToStringArray(stringValue, "-");
                  if (pair.length == 2) {
                     Long startFrom = NumberUtils.toLong(pair[0]);
                     Long endsAt = NumberUtils.toLong(pair[1]);
                     if (startFrom > endsAt) {
                        Long temp = startFrom;
                        startFrom = endsAt;
                        endsAt = temp;
                     }

                     for (long index = startFrom; index <= endsAt; index++) {
                        this.values.add(String.valueOf(index));
                     }
                  } else {
                     this.values.add(stringValue);
                  }
               }
         }

         return this;
      } else {
         return this;
      }
   }

   public ListOrderedSet getValues() {
      return this.values;
   }

   public boolean isConditionSatisfied(Map<String, Object> fields) {
      if (this.values.isEmpty()) {
         return false;
      } else {
         String fieldValue = String.valueOf(fields.get(this.keyField));
         String firstValue = String.valueOf(this.values.get(0));
         switch (this.condition) {
            case EQUALS:
               return fieldValue.equalsIgnoreCase(firstValue);
            case CONTAINS:
               return fieldValue.contains(firstValue);
            case REGEX:
               if (this.pattern == null) {
                  this.pattern = Pattern.compile(firstValue);
                  this.matcher = this.pattern.matcher(fieldValue);
               }

               if (this.matcher == null) {
                  this.matcher = this.pattern.matcher(fieldValue);
               } else {
                  this.matcher = this.matcher.reset(fieldValue);
               }

               return this.matcher.find(0);
            case MULTI:
            case RANGE:
            case MULTI_RANGE:
               OrderedIterator var4 = this.values.iterator();

               while (var4.hasNext()) {
                  Object value = var4.next();
                  if (value.equals(fieldValue)) {
                     return true;
                  }
               }

               return false;
            default:
               return false;
         }
      }
   }

   public static enum CONDITION {
      EQUALS,
      MULTI,
      RANGE,
      MULTI_RANGE,
      CONTAINS,
      REGEX;

      public static ApplyWhenAction.CONDITION getConditionType(String type) {
         if (type.equals("EQUALS")) {
            return EQUALS;
         } else if (type.equals("MULTI")) {
            return MULTI;
         } else if (type.equals("RANGE")) {
            return RANGE;
         } else if (type.equals("MULTI_RANGE")) {
            return MULTI_RANGE;
         } else if (type.equals("CONTAINS")) {
            return CONTAINS;
         } else {
            return type.equals("REGEX") ? REGEX : null;
         }
      }
   }
}
