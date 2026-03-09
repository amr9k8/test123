package com.zoho.waf.api.auth;

import java.security.Principal;

public interface AuthenticateAPI {
   boolean isAuthenticated();

   void setUserPrincipal(Principal var1);

   Principal getUserPrincipal();
}
