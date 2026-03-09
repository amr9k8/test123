package com.zoho.me.security.alert.common;

import java.net.Authenticator;
import java.net.PasswordAuthentication;

public class ProxyAuthenticator extends Authenticator {
   private String username;
   private String password;

   public ProxyAuthenticator(String username, String password) {
      this.username = username;
      this.password = password;
   }

   @Override
   protected PasswordAuthentication getPasswordAuthentication() {
      return new PasswordAuthentication(this.username, this.password.toCharArray());
   }
}
