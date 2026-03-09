package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.def.FileDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;

public class FileValidator extends ValueValidator {
   private FileDefinition fileDefinition;

   public FileValidator(ValueRule rule, Object input) {
      super(rule, input);
      this.fileDefinition = (FileDefinition)input;
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof FileDefinition) {
         this.fileDefinition = (FileDefinition)this.input;
      }
   }

   public FileDefinition getParsedObject() throws ParseException {
      if (this.fileDefinition != null) {
         this.parse();
      }

      return this.fileDefinition;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public TypeDefinition getParsedObject() throws ParseException {
      return this.getParsedObject();
   }
}
