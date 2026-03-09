package com.zoho.waf.api.auth;

public class SessionToken implements Token {
   String token;

   public SessionToken(String token) {
      this.token = token;
   }

   @Override
   public String getValue() {
      return this.token;
   }

   @Override
   public boolean isValid() {
      return true;
   }
}
