package com.zoho.waf.core.rule;

import com.zoho.waf.core.condition.OPERATOR;
import com.zoho.waf.core.type.Numeric;
import com.zoho.waf.core.type.ReferenceFormat;
import com.zoho.waf.core.type.def.NumericDefinition;
import com.zoho.waf.core.type.def.StringDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.util.TypeDiscovery;
import com.zoho.waf.util.Range;
import com.zoho.waf.util.RangeUtil;
import com.zoho.waf.util.format.DataFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class NumericRule extends ValueRule {
   private static final Logger LOGGER = Logger.getLogger(NumericRule.class.getName());

   public NumericRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public NumericRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object value) throws RuleException {
      this(ruleEngineManager, parent, name, TypeDiscovery.getTypeObject(value), OPERATOR.EQUAL_TO);
   }

   public NumericRule(RuleEngineManager ruleEngineManager, Rule parent, String name, long value, OPERATOR operator) throws RuleException {
      this(ruleEngineManager, parent, name, TypeDiscovery.getNumericTypeObject(value), operator);
   }

   public NumericRule(RuleEngineManager ruleEngineManager, Rule parent, String name, int value, OPERATOR operator) throws RuleException {
      this(ruleEngineManager, parent, name, TypeDiscovery.getNumericTypeObject(value), operator);
   }

   public NumericRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object value, OPERATOR operator) throws RuleException {
      super(ruleEngineManager, parent, name, value);
      this.type = TypeDiscovery.getType(value);
      this.setOperator(operator);
   }

   @Override
   protected ReferenceFormat getReferenceFormat(String format) {
      for (NumericDefinition.NUMERIC_REFERENCE_FORMAT referenceFormat : NumericDefinition.NUMERIC_REFERENCE_FORMAT.values()) {
         if (referenceFormat.getFormat().equalsIgnoreCase(format)) {
            return referenceFormat;
         }
      }

      return super.getReferenceFormat(format);
   }

   @Override
   protected void initOperator(OPERATOR operator) throws RuleException {
      super.initOperator(operator);
   }

   @Override
   void initReference(Object reference) throws RuleException {
      if (this.getReferenceFormat() == StringDefinition.STRING_REFERENCE_FORMAT.LIST) {
         String refAsString = reference instanceof String ? (String)reference : reference.toString();
         List<String> stringReferenceList = this.splitByComma(refAsString);
         this.checkReferenceList(stringReferenceList);
         List referenceList = new ArrayList();

         for (String eachreference : stringReferenceList) {
            referenceList.add(this.parse(eachreference, this.getAssociatedType()));
         }

         this.reference = referenceList;
      } else if (this.getOperator() != OPERATOR.EQUAL_TO && this.getOperator() != OPERATOR.NOT_EQUAL) {
         if (this.getReferenceFormat() == NumericDefinition.NUMERIC_REFERENCE_FORMAT.RANGE) {
            LOGGER.log(
               Level.SEVERE,
               "Range format not supported. Rule Name: {0}, Operator: {1}, Reference Format: {2}",
               new Object[]{this.getName(), this.getOperator(), this.getReferenceFormat()}
            );
            throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
         }

         super.initReference(reference);
      } else {
         String referenceAsString = reference instanceof String ? (String)reference : reference.toString();
         this.checkReferenceValue(referenceAsString);
         this.reference = this.parse(referenceAsString, this.getAssociatedType());
      }
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return this.type;
   }

   @Override
   public void update(Object input) {
      if (input instanceof Numeric) {
         input = ((Numeric)input).getValue();
      }

      input = TypeDiscovery.getTypeObject(input);
      TypeDefinition.TYPE type = TypeDiscovery.objectToType(input);
      if (TypeDefinition.TYPE.SHORT.ordinal() <= type.ordinal() && type.ordinal() <= TypeDefinition.TYPE.DOUBLE.ordinal()) {
         List valueList = null;
         if (this.reference == null) {
            this.reference = input;
         } else if (this.reference instanceof List) {
            if (input instanceof List) {
               for (Object value : (List)input) {
                  if (!valueList.contains(value)) {
                     valueList = this.addToList((List)this.reference, type, value);
                  }
               }
            } else {
               valueList = this.addToList((List)this.reference, type, input);
            }
         } else if (this.operator == null || OPERATOR.EQUAL_TO == this.operator) {
            valueList = new ArrayList();
            valueList.add(this.reference);
            if (input instanceof List) {
               valueList.addAll((List)input);
            } else if (!valueList.contains(input)) {
               valueList = this.addToList(valueList, type, input);
            }

            this.referenceFormat = StringDefinition.STRING_REFERENCE_FORMAT.LIST;
            this.operator = OPERATOR.CONTAINS;
            this.reference = valueList;
         }
      } else {
         LOGGER.log(Level.WARNING, "Update input \"{0}\" type is not a numeric type", type);
      }
   }

   @Override
   public void mergeValueRule(ValueRule learnedRule) {
      List referenceList = this.castToList(this.reference);
      List learnedRuleReferenceList = this.castToList(learnedRule.reference);
      switch (this.operator) {
         case EQUAL_TO:
            switch (learnedRule.operator) {
               case EQUAL_TO:
                  if (!this.reference.equals(learnedRule.reference)) {
                     this.update(learnedRule.reference);
                  }

                  return;
               case CONTAINS:
                  this.update(learnedRuleReferenceList);
                  return;
               default:
                  return;
            }
         case CONTAINS:
            switch (learnedRule.operator) {
               case EQUAL_TO:
                  if (!referenceList.contains(learnedRule.reference)) {
                     this.update(learnedRule.reference);
                  }
                  break;
               case CONTAINS:
                  if (!referenceList.equals(learnedRuleReferenceList)) {
                     this.update(learnedRuleReferenceList);
                  }
            }
      }
   }

   private List addToList(List valueList, TypeDefinition.TYPE inputType, Object input) {
      if (this.getAssociatedType().ordinal() >= inputType.ordinal()) {
         if (this.getAssociatedType().ordinal() == inputType.ordinal()) {
            if (!valueList.contains(input)) {
               valueList.add(input);
            }
         } else {
            valueList.add(this.cast(input, inputType, this.getAssociatedType()));
         }

         return valueList;
      } else {
         List newTypeList = new ArrayList();
         this.type = inputType;

         for (Object value : valueList) {
            newTypeList.add(this.cast(value, this.getAssociatedType(), inputType));
         }

         newTypeList.add(input);
         return newTypeList;
      }
   }

   private Object parse(String value, TypeDefinition.TYPE type) throws RuleException {
      try {
         switch (type) {
            case SHORT:
               return Short.parseShort(value);
            case INT:
               return Integer.parseInt(value);
            case LONG:
               return Long.parseLong(value);
            case FLOAT:
               return Float.parseFloat(value);
            case DOUBLE:
               return Double.parseDouble(value);
            default:
               return null;
         }
      } catch (NumberFormatException var4) {
         LOGGER.log(Level.SEVERE, "Numeric reference parse failed. Rule Name: {0}, Type: {1}, Reference: {2}", new Object[]{this.getName(), type, value});
         throw new RuleException(RuleErrorCode.INVALID_RULE_REFERENCE);
      }
   }

   private Object cast(Object value, TypeDefinition.TYPE inputType, TypeDefinition.TYPE outputType) {
      switch (outputType) {
         case INT:
            switch (inputType) {
               case SHORT:
                  return ((Short)value).intValue();
               default:
                  return (Integer)value;
            }
         case LONG:
            switch (inputType) {
               case SHORT:
                  return ((Short)value).longValue();
               case INT:
                  return ((Integer)value).longValue();
               default:
                  return (Long)value;
            }
         case FLOAT:
            switch (inputType) {
               case SHORT:
                  return ((Short)value).floatValue();
               case INT:
                  return ((Integer)value).floatValue();
               case LONG:
                  return ((Long)value).floatValue();
               default:
                  return (Float)value;
            }
         case DOUBLE:
            switch (inputType) {
               case SHORT:
                  return ((Short)value).doubleValue();
               case INT:
                  return ((Integer)value).doubleValue();
               case LONG:
                  return ((Long)value).doubleValue();
               case FLOAT:
                  return ((Float)value).doubleValue();
               default:
                  return (Double)value;
            }
         default:
            return value;
      }
   }

   private List<Range<?>> removeRangeSubset(List<Range<?>> rangeList) {
      return RangeUtil.removeOverlappingRange(rangeList);
   }

   private String getRangefromList(List valueList) {
      Object min = Collections.min(valueList);
      Object max = Collections.max(valueList);
      return min + "-" + max;
   }

   private boolean containsNumber(Object number, List<Range<?>> ranges) {
      for (Range range : ranges) {
         if (range.contains((Comparable)number)) {
            return true;
         }
      }

      return false;
   }

   @Override
   public boolean isEmptyRule() {
      return this.operator == null;
   }
}
