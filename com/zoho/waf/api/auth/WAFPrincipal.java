package com.zoho.waf.api.auth;

import java.security.Principal;

public abstract class WAFPrincipal implements Principal {
   private Token token;

   public WAFPrincipal(Token token) {
      this.token = token;
   }

   public Token getToken() {
      return this.token;
   }

   @Override
   public abstract String getName();
}
