package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.IndexValuePairDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.Range;
import com.zoho.waf.util.RangeUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.Arrays;

public class IndexValuePairRule extends ValueRule {
   private static final int DEFAULT_RANGE_EXTENSION = 10;
   private static final String VALUE = "VALUE";
   private static final String INDEX = "INDEX";
   private ValueRule valueRule;
   private String indexStr;
   private Range<?> index;

   public IndexValuePairRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat ro) throws RuleException {
      super(ruleEngineManager, parent, ro);
   }

   public IndexValuePairRule(RuleEngineManager ruleEngineManager, Rule parent, Rule valueRule) throws RuleException {
      super(ruleEngineManager, parent, (DataFormat)null);
      if (valueRule != null) {
         this.valueRule = (ValueRule)valueRule;
      }
   }

   public IndexValuePairRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object object) throws RuleException {
      super(ruleEngineManager, parent, name, object);
   }

   @Override
   protected void initialize(DataFormat ro) throws RuleException {
      super.initialize(ro);
      DataFormat valueRO = ro.getFirstChildAsFormat("VALUE");
      if (valueRO != null) {
         this.valueRule = (ValueRule)this.getRuleEngineManager().getRuleInstance(this, valueRO);
         super.addComponentRule(IndexValuePairDefinition.INDEX_VALUE_PAIR_COMPONENT.VALUE, this.valueRule);
      }

      String rangeStr = ro.getString("INDEX");
      if (rangeStr != null) {
         this.indexStr = rangeStr;
         this.index = RangeUtil.createFixedRangeForInteger("INDEX", rangeStr, 10, false);
      }
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.INDEX_VALUE_PAIR;
   }

   public ValueRule getValueRule() {
      return this.valueRule;
   }

   public Range<?> getIndex() {
      return this.index;
   }

   public void setIndex(String rangeStr) {
      if (rangeStr != null) {
         this.indexStr = rangeStr;
         this.index = RangeUtil.createFixedRangeForInteger("INDEX", rangeStr, 10, false);
      }
   }

   public boolean isRangeSubset(IndexValuePairRule rule) {
      if (this.index != null && rule.getIndex() != null) {
         int lowerlimit = (Integer)rule.getIndex().getLowerLimit();
         int upperlimit = (Integer)rule.getIndex().getUpperLimit();
         return this.index.contains(lowerlimit) && this.index.contains(upperlimit);
      } else {
         return false;
      }
   }

   @Override
   public void setComponentRule(Component component, Rule rule) {
      if (component instanceof IndexValuePairDefinition.INDEX_VALUE_PAIR_COMPONENT) {
         IndexValuePairDefinition.INDEX_VALUE_PAIR_COMPONENT indexValuePairComponent = (IndexValuePairDefinition.INDEX_VALUE_PAIR_COMPONENT)component;
         switch (indexValuePairComponent) {
            case VALUE:
               this.valueRule = (ValueRule)rule;
         }
      } else {
         super.setComponentRule(component, rule);
      }
   }

   @Override
   public Rule getComponentRule(Component component) {
      if (component instanceof IndexValuePairDefinition.INDEX_VALUE_PAIR_COMPONENT) {
         IndexValuePairDefinition.INDEX_VALUE_PAIR_COMPONENT indexValuePairComponent = (IndexValuePairDefinition.INDEX_VALUE_PAIR_COMPONENT)component;
         switch (indexValuePairComponent) {
            case VALUE:
               return this.getValueRule();
            default:
               return null;
         }
      } else {
         return super.getComponentRule(component);
      }
   }

   @Override
   public boolean isEmptyRule() {
      return this.indexStr == null && (this.valueRule == null || this.valueRule.isEmptyRule());
   }

   @Override
   public void create() throws RuleException {
      IndexValuePairDefinition indexValuePairDef = (IndexValuePairDefinition)this.getReference();
      if (indexValuePairDef != null) {
         this.index = Range.createRange(indexValuePairDef.getIndex(), indexValuePairDef.getIndex(), null);
         this.indexStr = RangeUtil.convertRangeToString(Arrays.asList(this.index));
      }

      super.create();
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (this.valueRule != null) {
         data.putChildViaFormat("VALUE", this.valueRule.getData(formatter));
      }

      if (this.indexStr != null) {
         data.put("INDEX", this.indexStr);
      }

      return data;
   }
}
