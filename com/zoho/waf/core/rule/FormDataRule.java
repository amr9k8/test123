package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.type.def.FormDataDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class FormDataRule extends ValueRule {
   private static final int DEFAULT_LIMIT = 10;
   private String fieldName;
   private String fileName;
   private Rule fieldNameRule;
   private Rule headerRule;
   private Rule fileNameRule;
   private Rule contentRule;

   public FormDataRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public FormDataRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object value) throws RuleException {
      super(ruleEngineManager, parent, name, value);
   }

   @Override
   protected void initComponentRules(DataFormat object) throws RuleException {
      super.initComponentRules(object);
      this.fieldName = object.getString(FormDataDefinition.FORM_DATA_COMPONENT.FIELD_NAME.getName());
      if (this.fieldName != null) {
         this.fieldNameRule = new ValueRule(this.getRuleEngineManager(), this, null, this.fieldName);
         this.addComponentRule(FormDataDefinition.FORM_DATA_COMPONENT.FIELD_NAME, this.fieldNameRule);
      } else {
         this.fieldNameRule = this.initComponentRule(FormDataDefinition.FORM_DATA_COMPONENT.FIELD_NAME, object);
      }

      this.fileName = object.getString(FormDataDefinition.FORM_DATA_COMPONENT.FILE_NAME.name());
      if (this.fileName != null) {
         this.fileNameRule = new ValueRule(this.getRuleEngineManager(), this, null, this.fileName);
         this.addComponentRule(FormDataDefinition.FORM_DATA_COMPONENT.FILE_NAME, this.fileNameRule);
      } else {
         this.fieldNameRule = this.initComponentRule(FormDataDefinition.FORM_DATA_COMPONENT.FILE_NAME, object);
      }

      this.headerRule = this.initComponentRule(FormDataDefinition.FORM_DATA_COMPONENT.HEADER, object);
      this.contentRule = this.initComponentRule(FormDataDefinition.FORM_DATA_COMPONENT.CONTENT, object);
   }

   public void setFieldNameRule(Rule directoryRule) {
      this.fieldNameRule = directoryRule;
   }

   public Rule getFieldNameRule() {
      return this.fieldNameRule;
   }

   public void setHeaderRule(Rule headerRule) {
      this.headerRule = headerRule;
   }

   public Rule getHeaderRule() {
      return this.headerRule;
   }

   public void setFileNameRule(Rule fileNameRule) {
      this.fileNameRule = fileNameRule;
   }

   public Rule getFileNameRule() {
      return this.fileNameRule;
   }

   public void setContentRule(Rule contentRule) {
      this.contentRule = contentRule;
   }

   public Rule getContentRule() {
      return this.contentRule;
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.FORM_DATA;
   }

   public int getLimit() {
      return 10;
   }

   @Override
   public Rule getComponentRule(Component component) {
      if (component instanceof FormDataDefinition.FORM_DATA_COMPONENT) {
         FormDataDefinition.FORM_DATA_COMPONENT fileRequestComponent = (FormDataDefinition.FORM_DATA_COMPONENT)component;
         switch (fileRequestComponent) {
            case FIELD_NAME:
               return this.fieldNameRule;
            case HEADER:
               return this.headerRule;
            case FILE_NAME:
               return this.fileNameRule;
            case CONTENT:
               return this.contentRule;
         }
      }

      return null;
   }

   @Override
   public void setComponentRule(Component component, Rule subComponentRule) {
      if (component instanceof FormDataDefinition.FORM_DATA_COMPONENT) {
         FormDataDefinition.FORM_DATA_COMPONENT partComponent = (FormDataDefinition.FORM_DATA_COMPONENT)component;
         switch (partComponent) {
            case FIELD_NAME:
               this.fieldNameRule = subComponentRule;
               break;
            case HEADER:
               this.headerRule = subComponentRule;
               break;
            case FILE_NAME:
               this.fileNameRule = subComponentRule;
               break;
            case CONTENT:
               this.contentRule = subComponentRule;
         }

         this.addComponentRule(partComponent, subComponentRule);
      }
   }

   @Override
   public void create() {
      if (this.getReference() instanceof FormDataDefinition) {
         FormDataDefinition typedef = (FormDataDefinition)this.getReference();

         for (Property property : typedef.getProperties().values()) {
            if (property.isAllowedForLearn()) {
               Object propertyObject = typedef.getProperty(property);
               if (propertyObject != null) {
                  ValueRule propertyRule = (ValueRule)this.getRuleEngineManager().getRuleWithLearning(this, propertyObject);
                  this.setPropertyRule(property, propertyRule);
               }
            }
         }

         for (Component component : typedef.getComponents().values()) {
            Object componentValue = typedef.getParsedComponentValue(component).getValue();
            if (componentValue != null) {
               if (component.isAllowedForLearn() && componentValue != null) {
                  ValueRule componentRule = (ValueRule)this.getRuleEngineManager().getRuleWithLearning(this, componentValue);
                  this.setComponentRule(component, componentRule);
               }

               typedef.setValidatedComponentValue(component, componentValue);
            }
         }
      }
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      if (this.fieldNameRule != null) {
         ro.putChildViaFormat(FormDataDefinition.FORM_DATA_COMPONENT.FIELD_NAME.name(), this.fieldNameRule.getData(formatter));
      }

      if (this.headerRule != null) {
         ro.putChildViaFormat(FormDataDefinition.FORM_DATA_COMPONENT.HEADER.name(), this.headerRule.getData(formatter));
      }

      if (this.fileNameRule != null) {
         ro.putChildViaFormat(FormDataDefinition.FORM_DATA_COMPONENT.FILE_NAME.name(), this.fileNameRule.getData(formatter));
      }

      if (this.contentRule != null) {
         ro.putChildViaFormat(FormDataDefinition.FORM_DATA_COMPONENT.CONTENT.name(), this.contentRule.getData(formatter));
      }

      return ro;
   }
}
