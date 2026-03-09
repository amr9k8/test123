package com.adventnet.sym.adsm.common.webclient.util;

public class CustomUtil {
   public static String getCustomizedError(String statusMessage) {
      String errorMessage = null;
      if (statusMessage.equalsIgnoreCase("adssp.error.native.useradmin.set_attribute")) {
         errorMessage = "adssp.error.native.self_update.constraint_violation";
      } else if (statusMessage.equalsIgnoreCase("adssp.error.native.no_reset_priviledge")
         || statusMessage.equalsIgnoreCase("adssp.error.native.domain_settgs_credential_incorrect")) {
         errorMessage = "adssp.custom.error.text.reset_pwd_failed";
      } else if (statusMessage.equalsIgnoreCase("adssp.error.native.minimum_password_age_set")) {
         errorMessage = "adssp.custom.error.text.reset_min_pwd_age_set";
      } else if (statusMessage.equalsIgnoreCase("adssp.error.native.nosuch_object_on_the_server")) {
         errorMessage = "adssp.custom.error.text.nosuch_object_on_the_server";
      } else if (statusMessage.equalsIgnoreCase("specified_network_password_not_correct")) {
         errorMessage = "adssp.custom.error.text.specified_network_password_not_correct";
      } else if (statusMessage.equalsIgnoreCase("user_cannot_change_password_flag_on_ad")) {
         errorMessage = "adssp.custom.error.text.user_cannot_change_pwd";
      } else if (statusMessage.equalsIgnoreCase("adssp.error.native.change_password_policy")) {
         errorMessage = "adssp.custom.error.text.change_password_policy";
      } else if (statusMessage.equalsIgnoreCase("adssp.error.native.change_pwd_min_pwd_age_set")) {
         errorMessage = "adssp.custom.error.text.change_min_pwd_age_set";
      } else if (statusMessage.equalsIgnoreCase("adssp.native.err.old_pwd_wrong_or_domainsettings_wrong")) {
         errorMessage = "adssp.custom.error.text.domain_admin_credentials_incorrect";
      } else if (statusMessage.equalsIgnoreCase("adssp.error.native.domainutil.servers_not_operational")) {
         errorMessage = "adssp.custom.error.text.servers_not_operational";
      } else if (statusMessage.equalsIgnoreCase("adssp.error.native.referenced_acc_locked_out")) {
         errorMessage = "adssp.login.common.error.referenced_acc_has_locked";
      } else if (statusMessage.equalsIgnoreCase("adssp.error.native.no_unlock_priviledge")) {
         errorMessage = "adssp.custom.error.text.no_unlock_priviledge";
      } else {
         errorMessage = statusMessage;
      }

      return errorMessage;
   }
}
