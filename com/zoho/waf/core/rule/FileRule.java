package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.Property;
import com.zoho.waf.core.type.def.FileDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class FileRule extends ValueRule {
   private static final int DEFAULT_LIMIT = 10;
   private String fileName;
   private Rule fileNameRule;
   private Rule fileExtensionRule;
   private Rule contentRule;
   private Rule hashRule;
   private BooleanRule maliciousRule;

   public FileRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public FileRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object value) throws RuleException {
      super(ruleEngineManager, parent, name, value);
   }

   @Override
   protected void initComponentRules(DataFormat object) throws RuleException {
      super.initComponentRules(object);
      this.fileName = object.getString(FileDefinition.FILE_COMPONENT.FILE_NAME.name());
      if (this.fileName != null) {
         this.fileNameRule = new ValueRule(this.getRuleEngineManager(), this, null, this.fileName);
         this.addComponentRule(FileDefinition.FILE_COMPONENT.FILE_NAME, this.fileNameRule);
      } else {
         this.fileNameRule = this.initComponentRule(FileDefinition.FILE_COMPONENT.FILE_NAME, object);
      }

      this.fileExtensionRule = this.initComponentRule(FileDefinition.FILE_COMPONENT.FILE_EXTENSION, object);
      this.contentRule = this.initComponentRule(FileDefinition.FILE_COMPONENT.CONTENT, object);
      this.hashRule = this.initComponentRule(FileDefinition.FILE_COMPONENT.HASH, object);
   }

   @Override
   protected void initialize(DataFormat object) throws RuleException {
      super.initialize(object);
      this.maliciousRule = this.getBooleanPropertyRule(FileDefinition.FILE_PROPERTY.MALICIOUS, object);
   }

   public Rule getFileNameRule() {
      return this.fileNameRule;
   }

   public Rule getFileExtensionRule() {
      return this.fileExtensionRule;
   }

   public Rule getContentRule() {
      return this.contentRule;
   }

   public Rule getHashRule() {
      return this.hashRule;
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.FILE;
   }

   public int getLimit() {
      return 10;
   }

   @Override
   public Rule getComponentRule(Component component) {
      if (component instanceof FileDefinition.FILE_COMPONENT) {
         FileDefinition.FILE_COMPONENT fileRequestComponent = (FileDefinition.FILE_COMPONENT)component;
         switch (fileRequestComponent) {
            case FILE_NAME:
               return this.fileNameRule;
            case FILE_EXTENSION:
               return this.fileExtensionRule;
            case CONTENT:
               return this.contentRule;
            case HASH:
               return this.hashRule;
         }
      }

      return null;
   }

   @Override
   public void setComponentRule(Component component, Rule subComponentRule) {
      if (component instanceof FileDefinition.FILE_COMPONENT) {
         FileDefinition.FILE_COMPONENT partComponent = (FileDefinition.FILE_COMPONENT)component;
         switch (partComponent) {
            case FILE_NAME:
               this.fileNameRule = subComponentRule;
               break;
            case FILE_EXTENSION:
               this.fileExtensionRule = subComponentRule;
               break;
            case CONTENT:
               this.contentRule = subComponentRule;
               break;
            case HASH:
               this.hashRule = subComponentRule;
         }

         this.addComponentRule(partComponent, subComponentRule);
      }
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      if (this.fileNameRule != null) {
         ro.putChildViaFormat(FileDefinition.FILE_COMPONENT.FILE_NAME.name(), this.fileNameRule.getData(formatter));
      }

      if (this.fileExtensionRule != null) {
         ro.putChildViaFormat(FileDefinition.FILE_COMPONENT.FILE_EXTENSION.name(), this.fileExtensionRule.getData(formatter));
      }

      if (this.contentRule != null) {
         ro.putChildViaFormat(FileDefinition.FILE_COMPONENT.CONTENT.name(), this.contentRule.getData(formatter));
      }

      if (this.hashRule != null) {
         ro.putChildViaFormat(FileDefinition.FILE_COMPONENT.HASH.name(), this.hashRule.getData(formatter));
      }

      if (this.maliciousRule != null) {
         ro.putChildViaFormat(FileDefinition.FILE_PROPERTY.MALICIOUS.name(), this.maliciousRule.getData(formatter));
      }

      return ro;
   }

   @Override
   public Rule getPropertyRule(Property property) {
      if (property instanceof FileDefinition.FILE_PROPERTY) {
         FileDefinition.FILE_PROPERTY ipProperty = (FileDefinition.FILE_PROPERTY)property;
         switch (ipProperty) {
            case MALICIOUS:
               return this.maliciousRule;
         }
      }

      return super.getPropertyRule(property);
   }
}
