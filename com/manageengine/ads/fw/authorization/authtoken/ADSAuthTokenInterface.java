package com.manageengine.ads.fw.authorization.authtoken;

import com.adventnet.authentication.Credential;
import java.util.Set;

public interface ADSAuthTokenInterface {
   String FEATURE_NAME = "API_EXPOSE";

   boolean isScopesRestricted();

   Set<Long> getScopeIDs();

   boolean canShowAllToken();

   Long getAccountID();

   Set<Long> getRoles(Long var1);

   boolean isAccountExists(Long var1);

   Set<String> getAccessAllowedRoles();

   Credential constructCredential(String var1, String var2, String var3);
}
