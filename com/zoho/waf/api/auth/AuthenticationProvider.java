package com.zoho.waf.api.auth;

import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.protection.AuthenticationRule;

public interface AuthenticationProvider {
   String getProviderName();

   boolean authenticate(AuthenticationRule var1, AuthenticateAPI var2) throws APIValidationException;
}
