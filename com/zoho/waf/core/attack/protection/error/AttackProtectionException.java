package com.zoho.waf.core.attack.protection.error;

import com.zoho.waf.core.validator.error.ValidationException;

public class AttackProtectionException extends ValidationException {
   public AttackProtectionException(AttackProtectionErrorCode code) {
      super(code);
   }

   public AttackProtectionException(AttackProtectionErrorCode code, Throwable cause) {
      super(code, cause);
   }
}
