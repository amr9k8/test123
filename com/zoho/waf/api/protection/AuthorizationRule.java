package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.api.error.APIException;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.Arrays;
import java.util.List;

public class AuthorizationRule extends HttpAPIProtectionRule {
   private String authorizationProvider;
   private String permissionAsString;
   private List<String> permissions;
   private AuthorizationRule.OPERATION operation;
   private String principal;

   public AuthorizationRule(WAFApp app, DataFormat data) throws RuleException, APIException {
      super(app, data);
      String authorizationProvider = data.getString(AuthorizationRule.DATA_FIELD_NAME.AUTHORIZATION_PROVIDER.name());
      if (authorizationProvider != null) {
         this.authorizationProvider = authorizationProvider;
      }

      this.permissionAsString = data.getString(AuthorizationRule.DATA_FIELD_NAME.PERMISSIONS.name());
      if (this.permissionAsString != null) {
         this.permissions = Arrays.asList(this.permissionAsString.split(","));
      }

      String operatn = data.getString(AuthorizationRule.DATA_FIELD_NAME.OPERATION.name());
      if (operatn != null) {
         this.operation = AuthorizationRule.OPERATION.valueOf(StringUtil.toUpperCase(operatn));
      }

      String principal = data.getString(AuthorizationRule.DATA_FIELD_NAME.PRINCIPAL.name());
      if (principal != null) {
         this.principal = StringUtil.toUpperCase(principal);
      }
   }

   @Override
   public void update(DataFormat data) throws RuleException, APIException {
      super.update(data);
      this.authorizationProvider = data.getString(AuthorizationRule.DATA_FIELD_NAME.AUTHORIZATION_PROVIDER.name());
      this.permissionAsString = data.getString(AuthorizationRule.DATA_FIELD_NAME.PERMISSIONS.name());
      if (this.permissionAsString != null) {
         this.permissions = Arrays.asList(this.permissionAsString.split(","));
      } else {
         this.permissions = null;
      }

      String operatn = data.getString(AuthorizationRule.DATA_FIELD_NAME.OPERATION.name());
      if (operatn != null) {
         this.operation = AuthorizationRule.OPERATION.valueOf(StringUtil.toUpperCase(operatn));
      } else {
         this.operation = null;
      }

      String principal = data.getString(AuthorizationRule.DATA_FIELD_NAME.PRINCIPAL.name());
      if (principal != null) {
         this.principal = StringUtil.toUpperCase(principal);
      } else {
         this.principal = null;
      }
   }

   public String getAuthorizationProvider() {
      return this.authorizationProvider;
   }

   public List<String> getPermissions() {
      return this.permissions;
   }

   public String getPrincipal() {
      return this.principal;
   }

   public AuthorizationRule.OPERATION getFieldNameOperation() {
      return this.operation;
   }

   @Override
   public DataFormat getData(FormatFactory format) {
      DataFormat ro = super.getData(format);
      if (this.authorizationProvider != null) {
         ro.put(AuthorizationRule.DATA_FIELD_NAME.AUTHORIZATION_PROVIDER.name(), this.authorizationProvider);
      }

      if (this.operation != null) {
         ro.put(AuthorizationRule.DATA_FIELD_NAME.OPERATION.name(), this.operation.name());
      }

      if (this.permissionAsString != null) {
         ro.put(AuthorizationRule.DATA_FIELD_NAME.PERMISSIONS.name(), this.permissionAsString);
      }

      if (this.principal != null) {
         ro.put(AuthorizationRule.DATA_FIELD_NAME.PRINCIPAL.name(), this.principal);
      }

      return ro;
   }

   public static enum DATA_FIELD_NAME {
      AUTHORIZATION_PROVIDER,
      OPERATION,
      PERMISSIONS,
      PRINCIPAL;

      // $VF: synthetic method
      private static AuthorizationRule.DATA_FIELD_NAME[] $values() {
         return new AuthorizationRule.DATA_FIELD_NAME[]{AUTHORIZATION_PROVIDER, OPERATION, PERMISSIONS, PRINCIPAL};
      }
   }

   public static enum OPERATION {
      READ,
      CREATE,
      UPDATE,
      DELETE;

      // $VF: synthetic method
      private static AuthorizationRule.OPERATION[] $values() {
         return new AuthorizationRule.OPERATION[]{READ, CREATE, UPDATE, DELETE};
      }
   }
}
