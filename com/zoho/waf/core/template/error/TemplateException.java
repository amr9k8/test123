package com.zoho.waf.core.template.error;

import com.zoho.waf.util.error.GeneralException;

public class TemplateException extends GeneralException {
   public TemplateException(TemplateErrorCode code) {
      super(code);
   }

   public TemplateException(TemplateErrorCode code, Throwable cause) {
      super(code, cause);
   }
}
