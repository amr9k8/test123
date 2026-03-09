package com.zoho.waf.core.rule;

import com.zoho.waf.core.type.Component;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.type.def.UploadedFileDefinition;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class UploadFileRule extends FileRule {
   private Rule detectedContentTypeRule;
   private Rule uploadContentTypeRule;

   public UploadFileRule(RuleEngineManager ruleEngineManager, Rule parent, DataFormat object) throws RuleException {
      super(ruleEngineManager, parent, object);
   }

   public UploadFileRule(RuleEngineManager ruleEngineManager, Rule parent, String name, Object value) throws RuleException {
      super(ruleEngineManager, parent, name, value);
   }

   @Override
   protected void initComponentRules(DataFormat object) throws RuleException {
      super.initComponentRules(object);
      String uploadContentType = object.getString(UploadedFileDefinition.UPLOADED_FILE_COMPONENT.UPLOAD_CONTENT_TYPE.getName());
      if (uploadContentType != null) {
         this.uploadContentTypeRule = new ValueRule(this.getRuleEngineManager(), this, null, uploadContentType);
         this.addComponentRule(UploadedFileDefinition.UPLOADED_FILE_COMPONENT.UPLOAD_CONTENT_TYPE, this.uploadContentTypeRule);
      } else {
         this.uploadContentTypeRule = this.initComponentRule(UploadedFileDefinition.UPLOADED_FILE_COMPONENT.UPLOAD_CONTENT_TYPE, object);
      }

      String detectedContentType = object.getString(UploadedFileDefinition.UPLOADED_FILE_COMPONENT.DETECTED_CONTENT_TYPE.getName());
      if (detectedContentType != null) {
         this.detectedContentTypeRule = new ValueRule(this.getRuleEngineManager(), this, null, detectedContentType);
         this.addComponentRule(UploadedFileDefinition.UPLOADED_FILE_COMPONENT.DETECTED_CONTENT_TYPE, this.detectedContentTypeRule);
      } else {
         this.detectedContentTypeRule = this.initComponentRule(UploadedFileDefinition.UPLOADED_FILE_COMPONENT.DETECTED_CONTENT_TYPE, object);
      }
   }

   public Rule getDetectedContentTypeRule() {
      return this.detectedContentTypeRule;
   }

   public Rule getUploadContentTypeRule() {
      return this.uploadContentTypeRule;
   }

   @Override
   public TypeDefinition.TYPE getAssociatedType() {
      return TypeDefinition.TYPE.UPLOADED_FILE;
   }

   @Override
   public Rule getComponentRule(Component component) {
      if (component instanceof UploadedFileDefinition.UPLOADED_FILE_COMPONENT) {
         UploadedFileDefinition.UPLOADED_FILE_COMPONENT fileRequestComponent = (UploadedFileDefinition.UPLOADED_FILE_COMPONENT)component;
         switch (fileRequestComponent) {
            case DETECTED_CONTENT_TYPE:
               return this.detectedContentTypeRule;
            case UPLOAD_CONTENT_TYPE:
               return this.uploadContentTypeRule;
         }
      }

      return super.getComponentRule(component);
   }

   @Override
   public void setComponentRule(Component component, Rule subComponentRule) {
      if (component instanceof UploadedFileDefinition.UPLOADED_FILE_COMPONENT) {
         UploadedFileDefinition.UPLOADED_FILE_COMPONENT partComponent = (UploadedFileDefinition.UPLOADED_FILE_COMPONENT)component;
         switch (partComponent) {
            case DETECTED_CONTENT_TYPE:
               this.detectedContentTypeRule = subComponentRule;
               break;
            case UPLOAD_CONTENT_TYPE:
               this.uploadContentTypeRule = subComponentRule;
         }
      }

      super.setComponentRule(component, subComponentRule);
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      if (this.detectedContentTypeRule != null) {
         ro.putChildViaFormat(UploadedFileDefinition.UPLOADED_FILE_COMPONENT.DETECTED_CONTENT_TYPE.name(), this.detectedContentTypeRule.getData(formatter));
      }

      if (this.uploadContentTypeRule != null) {
         ro.putChildViaFormat(UploadedFileDefinition.UPLOADED_FILE_COMPONENT.UPLOAD_CONTENT_TYPE.name(), this.uploadContentTypeRule.getData(formatter));
      }

      return ro;
   }
}
