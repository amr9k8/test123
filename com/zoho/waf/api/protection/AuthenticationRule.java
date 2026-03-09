package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class AuthenticationRule extends HttpAPIProtectionRule {
   private AuthenticationRule.AUTH_MODE authMode;
   private AuthenticationRule.AUTH_TYPE authType;
   private String authenticationProvider;

   public AuthenticationRule(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
      Object authMode = data.get(AuthenticationRule.DATA_FIELD_NAME.AUTH_MODE.name());
      if (authMode instanceof String) {
         this.authMode = AuthenticationRule.AUTH_MODE.valueOf(StringUtil.toUpperCase((String)authMode));
      }

      Object authType = data.get(AuthenticationRule.DATA_FIELD_NAME.AUTH_TYPE.name());
      if (authType instanceof String) {
         this.authType = AuthenticationRule.AUTH_TYPE.valueOf(StringUtil.toUpperCase((String)authType));
      }

      this.authenticationProvider = data.getString(AuthenticationRule.DATA_FIELD_NAME.AUTHENTICATION_PROVIDER.name());
   }

   @Override
   public void update(DataFormat data) throws RuleException, APIException {
      super.update(data);
      Object authMode = data.get(AuthenticationRule.DATA_FIELD_NAME.AUTH_MODE.name());
      if (authMode instanceof String) {
         this.authMode = AuthenticationRule.AUTH_MODE.valueOf(StringUtil.toUpperCase((String)authMode));
      } else {
         this.authMode = null;
      }

      Object authType = data.get(AuthenticationRule.DATA_FIELD_NAME.AUTH_TYPE.name());
      if (authType instanceof String) {
         this.authType = AuthenticationRule.AUTH_TYPE.valueOf(StringUtil.toUpperCase((String)authType));
      } else {
         this.authType = null;
      }

      this.authenticationProvider = data.getString(AuthenticationRule.DATA_FIELD_NAME.AUTHENTICATION_PROVIDER.name());
   }

   public AuthenticationRule.AUTH_MODE getAuthMode() {
      return this.authMode;
   }

   public AuthenticationRule.AUTH_TYPE getAuthType() {
      return this.authType;
   }

   public String getAuthenticationProvider() {
      return this.authenticationProvider;
   }

   @Override
   public void create() {
   }

   @Override
   public void update(Object input) {
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      if (this.getAuthMode() != null) {
         ro.put(AuthenticationRule.DATA_FIELD_NAME.AUTH_MODE.name(), this.getAuthMode().name());
      }

      if (this.getAuthType() != null) {
         ro.put(AuthenticationRule.DATA_FIELD_NAME.AUTH_TYPE.name(), this.getAuthType().name());
      }

      if (this.getAuthenticationProvider() != null) {
         ro.put(AuthenticationRule.DATA_FIELD_NAME.AUTHENTICATION_PROVIDER.name(), this.getAuthenticationProvider());
      }

      return ro;
   }

   public static enum AUTH_MODE {
      REQUIRED,
      OPTIONAL,
      PUBLIC;

      // $VF: synthetic method
      private static AuthenticationRule.AUTH_MODE[] $values() {
         return new AuthenticationRule.AUTH_MODE[]{REQUIRED, OPTIONAL, PUBLIC};
      }
   }

   public static enum AUTH_TYPE {
      SESSION,
      TOKEN;

      // $VF: synthetic method
      private static AuthenticationRule.AUTH_TYPE[] $values() {
         return new AuthenticationRule.AUTH_TYPE[]{SESSION, TOKEN};
      }
   }

   private static enum DATA_FIELD_NAME {
      AUTH_MODE,
      AUTH_TYPE,
      AUTHENTICATION_PROVIDER;

      // $VF: synthetic method
      private static AuthenticationRule.DATA_FIELD_NAME[] $values() {
         return new AuthenticationRule.DATA_FIELD_NAME[]{AUTH_MODE, AUTH_TYPE, AUTHENTICATION_PROVIDER};
      }
   }
}
