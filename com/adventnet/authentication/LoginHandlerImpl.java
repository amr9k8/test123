package com.adventnet.authentication;

import javax.security.auth.Subject;
import javax.servlet.http.HttpServletRequest;

public class LoginHandlerImpl implements LoginHandler {
   @Override
   public boolean authenticate(HttpServletRequest request, Subject subject, Credential credential) {
      return true;
   }
}
