package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.def.FileDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;
import com.zoho.waf.core.type.def.UploadedFileDefinition;

public class UploadFileValidator extends FileValidator {
   private UploadedFileDefinition fileDefinition;

   public UploadFileValidator(ValueRule rule, Object input) {
      super(rule, input);
      this.fileDefinition = (UploadedFileDefinition)input;
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof UploadedFileDefinition) {
         this.fileDefinition = (UploadedFileDefinition)this.input;
      }
   }

   public UploadedFileDefinition getParsedObject() throws ParseException {
      if (this.fileDefinition != null) {
         this.parse();
      }

      return this.fileDefinition;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public FileDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
