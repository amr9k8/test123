package com.manageengine.ads.fw.authentication.smartcard;

import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;

public interface SmartCardAuthenticator {
   boolean authenticate() throws LoginException;

   boolean isValidAccount() throws Exception;

   void setSessionAttributes(HttpServletRequest var1) throws LoginException;
}
