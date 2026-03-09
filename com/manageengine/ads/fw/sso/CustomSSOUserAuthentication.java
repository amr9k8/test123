package com.manageengine.ads.fw.sso;

import com.manageengine.ads.fw.sso.cookie.Ticket;
import javax.servlet.http.HttpServletRequest;

public interface CustomSSOUserAuthentication {
   void setUserDomainNamePattern(Ticket var1, HttpServletRequest var2);
}
