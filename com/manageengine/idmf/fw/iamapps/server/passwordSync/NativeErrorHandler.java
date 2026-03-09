package com.manageengine.idmf.fw.iamapps.server.passwordSync;

public class NativeErrorHandler {
   public static String findNonADNativeError(String errorCode, String error) {
      if (error.equals("idm.native.error.adlds")) {
         if (errorCode.equals("0x8007203a")) {
            return "idm.nonad.pwdsync.adlds.host_unreachable";
         }

         if (errorCode.equals("0x8007052e")) {
            return "idm.nonad.pwdsync.adlds.user_password_invalid";
         }

         if (errorCode.equals("0x31")) {
            return "idm.nonad.pwdsync.adlds.invalid_oldpassword";
         }

         if (errorCode.equals("0x80005009") || errorCode.equals("0x8007202f")) {
            return "idm.nonad.pwdsync.adlds.invalid_password";
         }

         if (errorCode.equals("0x80070005")) {
            return "idm.nonad.pwdsync.adlds.insufficient_rights";
         }

         if (errorCode.equals("User Not Locked")) {
            return "idm.nonad.pwdsync.adlds.user_not_locked";
         }
      } else if (error.equals("idm.native.error.openldap")) {
         if (errorCode.equals("0x51")) {
            return "idm.nonad.pwdsync.openldap.host_unreachable";
         }

         if (errorCode.equals("0x31_admin") || errorCode.equals("0x22")) {
            return "idm.nonad.pwdsync.openldap.user_password_invalid";
         }

         if (errorCode.equals("0x31_user")) {
            return "idm.nonad.pwdsync.openldap.invalid_oldpassword";
         }

         if (errorCode.equals("0x31_newpass")) {
            return "idm.nonad.pwdsync.openldap.invalid_password";
         }

         if (errorCode.equals("0x32")) {
            return "idm.nonad.pwdsync.openldap.insufficient_rights";
         }

         if (errorCode.equals("PWD_MOD_EXT_NOT_SUPPORTED")) {
            return "idm.nonad.pwdsync.openldap.extended_password_modify.not_supported";
         }
      }

      return errorCode;
   }
}
