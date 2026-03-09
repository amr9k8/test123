package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.type.def.DiskFileDefinition;
import com.zoho.waf.core.type.def.FileDefinition;
import com.zoho.waf.core.type.def.TypeDefinition;

public class DiskFileValidator extends FileValidator {
   private DiskFileDefinition fileDefinition;

   public DiskFileValidator(ValueRule rule, Object input) {
      super(rule, input);
      this.fileDefinition = (DiskFileDefinition)input;
   }

   @Override
   protected void parse() throws ParseException {
      if (this.input instanceof DiskFileDefinition) {
         this.fileDefinition = (DiskFileDefinition)this.input;
      }
   }

   public DiskFileDefinition getParsedObject() throws ParseException {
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
