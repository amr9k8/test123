package com.manageengine.idmf.fw.error;

import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.util.logging.Logger;

public enum IDMErrorCode {
   USER_ACCESS_DENIED("USER_ACCESS_DENIED", "idmf.exception.common.access_denied"),
   USER_LIMIT_REACHED("USER_LIMIT_REACHED", "idmf.exception.license.limit_reached"),
   USER_NOT_UPDATED("USER_UPDATE_DENIED", "idmf.directory.users.cannot_update_user.status_msg"),
   POLICY_NAME_EXISTS("POLICY_NAME_EXISTS", "idmf.exception.conditional_access.configuration.policy_name_exists"),
   NO_CAP_MATCH("NO_MATCH_FOUND", "idmf.exception.conditional_access.no_policy_matched"),
   INVALID_CAP_ID("INVALID_CAP_ID", "idmf.exception.conditional_access.invalid_policy_id"),
   INVALID_FACTORS("INVALID_FACTORS", "idmf.exception.conditional_access.invalid_factors"),
   INVALID_EXPRESSION("INVALID_EXPRESSION", "idmf.exception.conditional_access.expression_parsing.invalid"),
   UPDATE_PERMISSION("UPDATE_PERMISSION", "idmf.exception.conditional_access.update_permission.denied"),
   ACCESS_DENIED("ACCESS_DENIED", "idmf.exception.conditional_access.access.denied"),
   INVALID_POLICY("INVALID_POLICY", "idmf.exception.conditional_access.invalid_policy_general"),
   GEO_SERVER_ERROR("GEO_SERVER_ERROR", "idmf.conditional_access.configuration.policy.geo_location_server_unreachable");

   private static Logger logger = Logger.getLogger(IDMErrorCode.class.getName());
   private final String message;
   private final String i18nMsg;

   private IDMErrorCode(String message) {
      this.message = message;
      this.i18nMsg = null;
   }

   private IDMErrorCode(String message, String i18nMsg) {
      this.message = message;
      this.i18nMsg = i18nMsg;
   }

   public String getMessage() {
      return this.message;
   }

   public String getI18nMsg() throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      if (this.i18nMsg == null) {
         throw new Exception("No Message Found.");
      } else {
         return rb.getString(this.i18nMsg);
      }
   }
}
