package com.zoho.waf.core.attack.protection.error;

import com.zoho.waf.core.attack.AttackMeta;
import com.zoho.waf.util.error.ErrorCode;

public enum AttackProtectionErrorCode implements ErrorCode {
   INVALID_ATTACK_PROTECTION_TYPE,
   ATTACK_PROTECTION_FAILED,
   PATH_TRAVERSAL_ATTACK_BLOCKED(AttackMeta.PATH_TRAVERSAL),
   SQL_INJECTION_ATTACK_BLOCKED(AttackMeta.SQL_INJECTION),
   SSRF_ATTACK_BLOCKED(AttackMeta.SERVER_SIDE_REQUEST_FORGERY),
   XSS_ATTACK_BLOCKED(AttackMeta.CROSS_SITE_SCRIPTING),
   OS_COMMAND_INJECTION_ATTACK_BLOCKED(AttackMeta.OS_COMMAND_INJECTION),
   CODE_INJECTION_ATTACK_BLOCKED(AttackMeta.CODE_INJECTION);

   private final int statusCode;
   private final String message;
   private final String localizedMessage;
   private AttackMeta attackMeta;

   private AttackProtectionErrorCode() {
      this.statusCode = 400;
      this.localizedMessage = this.name();
      this.message = this.name();
   }

   private AttackProtectionErrorCode(AttackMeta attackMeta) {
      this();
      this.attackMeta = attackMeta;
   }

   private AttackProtectionErrorCode(int statusCode, AttackMeta attackMeta) {
      this.statusCode = statusCode;
      this.localizedMessage = this.name();
      this.message = this.name();
      this.attackMeta = attackMeta;
   }

   public AttackMeta getAttackMeta() {
      return this.attackMeta;
   }

   @Override
   public int getStatusCode() {
      return this.statusCode;
   }

   @Override
   public String getMessage() {
      return this.message;
   }

   @Override
   public String getLocalizedMessage() {
      return this.localizedMessage;
   }

   // $VF: synthetic method
   private static AttackProtectionErrorCode[] $values() {
      return new AttackProtectionErrorCode[]{
         INVALID_ATTACK_PROTECTION_TYPE,
         ATTACK_PROTECTION_FAILED,
         PATH_TRAVERSAL_ATTACK_BLOCKED,
         SQL_INJECTION_ATTACK_BLOCKED,
         SSRF_ATTACK_BLOCKED,
         XSS_ATTACK_BLOCKED,
         OS_COMMAND_INJECTION_ATTACK_BLOCKED,
         CODE_INJECTION_ATTACK_BLOCKED
      };
   }
}
