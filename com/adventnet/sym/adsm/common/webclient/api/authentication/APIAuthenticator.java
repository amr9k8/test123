package com.adventnet.sym.adsm.common.webclient.api.authentication;

import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPADAuthenticator;
import javax.servlet.http.HttpServletRequest;

public class APIAuthenticator extends ADMPADAuthenticator {
   public void init(String loginName, String password, String domainName, HttpServletRequest request) {
      this.loginName = loginName;
      this.password = password;
      this.domainName = domainName;
      this.request = request;
      this.session = request.getSession();
      this.isAPIAuthentication = true;
      this.isSessionNeedToSet = true;
      this.serviceName = "System";
   }

   public String getLoginName() {
      return this.loginName;
   }
}
