package com.manageengine.ads.fw.authentication;

import com.adventnet.persistence.DataObject;
import java.util.List;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;

public interface ADSAuthInterface {
   boolean isValidUser(String var1, String var2) throws LoginException;

   List<ADSAuthDO> getAuthenticatorsList(Long var1, List<ADSAuthDO> var2, String var3, String var4);

   DataObject createUserPrincipal(HttpServletRequest var1, String var2, String var3, String var4) throws LoginException;
}
