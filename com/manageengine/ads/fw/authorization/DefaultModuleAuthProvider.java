package com.manageengine.ads.fw.authorization;

import javax.servlet.http.HttpServletRequest;

public class DefaultModuleAuthProvider implements ModuleAuthProvider {
   @Override
   public boolean isReverseProxyConfigAllowed(HttpServletRequest request, String scope) throws Exception {
      return true;
   }

   @Override
   public boolean isTFAModeAllowed(HttpServletRequest request, String scope) throws Exception {
      return true;
   }
}
