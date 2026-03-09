package com.zoho.waf.api.auth;

import java.util.List;

public class UserPrincipal extends WAFPrincipal {
   protected String userID;
   protected String emailAddress;
   protected String orgID;
   protected long userRegisteredTime;
   protected List<String> roles;

   public UserPrincipal(Token token) {
      super(token);
   }

   @Override
   public String getName() {
      return PRINCIPAL_TYPE.USER.name();
   }

   public String getUserID() {
      return this.userID;
   }

   public String getEmailAddress() {
      return this.emailAddress;
   }

   public String getOrgID() {
      return this.orgID;
   }

   public long getUserRegisteredTime() {
      return this.userRegisteredTime;
   }

   public List<String> getRoles() {
      return this.roles;
   }
}
