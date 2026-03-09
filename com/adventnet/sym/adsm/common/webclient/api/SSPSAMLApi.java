package com.adventnet.sym.adsm.common.webclient.api;

import com.adventnet.sym.adsm.common.webclient.api.authentication.AuthHandler;
import com.manageengine.ads.fw.sso.ADSSAMLImpl;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.mfa.authenticators.SAMLAuthenticator;
import javax.servlet.ServletContext;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class SSPSAMLApi extends ADSSAMLImpl {
   public String getProductAccessUrl() {
      return AccessURLHandler.getCustomAccessUrl();
   }

   public void logout(HttpServletRequest request, HttpServletResponse response) {
      AuthHandler.logout(request, response);
   }

   public void samlMFADispatch(HttpServletRequest request, HttpServletResponse response, ServletContext context) throws Exception {
      SAMLAuthenticator.samlMFADispatch(request, response, context);
   }
}
