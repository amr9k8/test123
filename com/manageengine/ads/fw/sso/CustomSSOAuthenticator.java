package com.manageengine.ads.fw.sso;

import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.sso.cookie.Ticket;
import java.util.Properties;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;

public interface CustomSSOAuthenticator {
   boolean authenticate() throws LoginException;

   DataObject getDataObject();

   void init(Properties var1);

   void init(Ticket var1);

   boolean isValidAccount() throws LoginException;

   boolean ntlmAuthenticate() throws LoginException;

   void setSessionAttributes(HttpServletRequest var1) throws LoginException;

   default String getAuthenticationUrl() throws Exception {
      return null;
   }
}
