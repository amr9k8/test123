package com.zoho.waf.core.validator;

import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.rule.BlobRule;
import com.zoho.waf.core.rule.Rule;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.core.rule.ValueRule;
import com.zoho.waf.core.validator.error.ValidationException;
import com.zoho.waf.util.error.GeneralErrorCode;
import com.zoho.waf.util.stream.LimitedInputStream;
import java.io.InputStream;

public class BlobValidator extends Validator {
   private BlobRule blobRule;
   protected Object input;
   private InputStream parsedInputStream;

   public BlobValidator(Rule rule, Object input) {
      super(rule);
      this.blobRule = (BlobRule)rule;
      this.input = input;
   }

   protected void parse() throws ParseException {
      if (this.input instanceof InputStream) {
         if (this.blobRule.getMaxSize() != -1L) {
            this.parsedInputStream = new LimitedInputStream((InputStream)this.input, this.blobRule.getMaxSize());
         } else {
            this.parsedInputStream = (InputStream)this.input;
         }
      }
   }

   public Object getParsedObject() throws ParseException {
      if (this.parsedInputStream == null) {
         this.parse();
      }

      return this.parsedInputStream;
   }

   @Override
   public void validate() throws ValidationException, ParseException, RuleException {
      this.result = new ValidationResult(this.rule, false);
      boolean isMatched = this.validateInput();
      if (isMatched) {
         if (this.result.getValidatedObject() == null) {
            this.result.setValidatedObject(this.getParsedObject());
         }

         this.result.setMatched(true);
      } else if (this.rule.isLearningModeEnabled()) {
         if (this.getParsedObject() != null) {
            ((ValueRule)this.rule).update(this.getParsedObject());
         }

         this.result.setMatched(true);
         this.result.setValidatedObject(this.getParsedObject());
      }

      super.validate();
   }

   private boolean validateInput() throws ValidationException, ParseException {
      if (this.blobRule.getMimeTypeRule() != null) {
         throw new ValidationException(GeneralErrorCode.UNSUPPORTED_OPERATION);
      } else {
         return true;
      }
   }
}
