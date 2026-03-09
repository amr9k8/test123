package com.manageengine.ads.fw.authorization;

import javax.servlet.http.HttpServletRequest;

public interface ModuleAuthProvider {
   boolean isReverseProxyConfigAllowed(HttpServletRequest var1, String var2) throws Exception;

   boolean isTFAModeAllowed(HttpServletRequest var1, String var2) throws Exception;
}
