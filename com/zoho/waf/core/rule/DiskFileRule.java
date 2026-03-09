package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.type.def.DiskFileDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class DiskFileRule extends FileRule {
   private Rule directoryRule;
   private BooleanRule readRule;
   private BooleanRule createRule;
   private BooleanRule updateRule;
   private BooleanRule deleteRule;

   public DiskFileRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public DiskFileRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object value) throws RuleException {
      super(ruleEngineManager, parent, name, value);
   }

   @Override
   protected void initialize(DataFormat data) throws RuleException {
      super.initialize(data);
      this.readRule = this.getBooleanPropertyRule(DiskFileDefinition.DISK_FILE_PROPERTY.READ, data);
      if (this.readRule == null) {
         this.readRule = new BooleanRule(this.getRuleEngineManager(), this, null, true);
         this.addPropertyRule(DiskFileDefinition.DISK_FILE_PROPERTY.READ, this.readRule);
      }

      this.createRule = this.getBooleanPropertyRule(DiskFileDefinition.DISK_FILE_PROPERTY.CREATE, data);
      this.updateRule = this.getBooleanPropertyRule(DiskFileDefinition.DISK_FILE_PROPERTY.UPDATE, data);
      this.deleteRule = this.getBooleanPropertyRule(DiskFileDefinition.DISK_FILE_PROPERTY.DELETE, data);
   }

   @Override
   protected void initComponentRules(DataFormat object) throws RuleException {
      super.initComponentRules(object);
      String directory = object.getString(DiskFileDefinition.DISK_FILE_COMPONENT.DIRECTORY.getName());
      if (directory != null) {
         this.directoryRule = new ValueRule(this.getRuleEngineManager(), this, null, directory);
         this.addComponentRule(DiskFileDefinition.DISK_FILE_COMPONENT.DIRECTORY, this.directoryRule);
      } else {
         this.directoryRule = this.initComponentRule(DiskFileDefinition.DISK_FILE_COMPONENT.DIRECTORY, object);
      }
   }

   public Rule getDirectoryRule() {
      return this.directoryRule;
   }

   public BooleanRule getReadRule() {
      return this.readRule;
   }

   public BooleanRule getCreateRule() {
      return this.createRule;
   }

   public BooleanRule getUpdateRule() {
      return this.updateRule;
   }

   public BooleanRule getDeleteRule() {
      return this.deleteRule;
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.DISK_FILE;
   }

   @Override
   public Rule getPropertyRule(Property property) {
      if (property instanceof DiskFileDefinition.DISK_FILE_PROPERTY) {
         DiskFileDefinition.DISK_FILE_PROPERTY fileProperty = (DiskFileDefinition.DISK_FILE_PROPERTY)property;
         switch (fileProperty) {
            case READ:
               return this.getReadRule();
            case CREATE:
               return this.getCreateRule();
            case UPDATE:
               return this.getUpdateRule();
            case DELETE:
               return this.getDeleteRule();
         }
      }

      return super.getPropertyRule(property);
   }

   @Override
   public Rule getComponentRule(Component component) {
      if (component instanceof DiskFileDefinition.DISK_FILE_COMPONENT) {
         DiskFileDefinition.DISK_FILE_COMPONENT fileRequestComponent = (DiskFileDefinition.DISK_FILE_COMPONENT)component;
         switch (fileRequestComponent) {
            case DIRECTORY:
               return this.directoryRule;
         }
      }

      return null;
   }

   @Override
   public void setComponentRule(Component component, Rule subComponentRule) {
      if (component instanceof DiskFileDefinition.DISK_FILE_COMPONENT) {
         DiskFileDefinition.DISK_FILE_COMPONENT partComponent = (DiskFileDefinition.DISK_FILE_COMPONENT)component;
         switch (partComponent) {
            case DIRECTORY:
               this.directoryRule = subComponentRule;
         }
      }
   }

   @Override
   public void create() {
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (this.directoryRule != null) {
         data.putChildViaFormat(DiskFileDefinition.DISK_FILE_COMPONENT.DIRECTORY.name(), this.directoryRule.getData(formatter));
      }

      if (!Boolean.TRUE.equals(this.readRule.getReference())) {
         data.putChildViaFormat(DiskFileDefinition.DISK_FILE_PROPERTY.READ.name(), this.readRule.getData(formatter));
      }

      if (this.createRule != null) {
         this.putBooleanProperty(DiskFileDefinition.DISK_FILE_PROPERTY.CREATE, this.createRule, data);
      }

      if (this.updateRule != null) {
         this.putBooleanProperty(DiskFileDefinition.DISK_FILE_PROPERTY.UPDATE, this.updateRule, data);
      }

      if (this.deleteRule != null) {
         this.putBooleanProperty(DiskFileDefinition.DISK_FILE_PROPERTY.DELETE, this.deleteRule, data);
      }

      return data;
   }
}
