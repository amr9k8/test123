package com.zoho.waf.api.auth;

import com.zoho.waf.api.http.WAFAppHttpAPI;
import com.zoho.waf.api.protection.AuthorizationRule;

public interface AuthorizationProvider {
   String getProviderName();

   boolean authorize(AuthorizationRule var1, AuthenticateAPI var2, WAFAppHttpAPI var3);
}
