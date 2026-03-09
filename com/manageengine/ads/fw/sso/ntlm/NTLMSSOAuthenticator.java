package com.manageengine.ads.fw.sso.ntlm;

import com.manageengine.ads.fw.authentication.ADSAuthenticator;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import java.util.logging.Level;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpSession;
import jespa.http.HttpSecurityServletRequest;
import jespa.security.SecurityPrincipal;

public class NTLMSSOAuthenticator extends ADSAuthenticator {
   public boolean authenticate() throws LoginException {
      boolean result = false;
      HttpSession session = this.request.getSession();

      try {
         HttpSecurityServletRequest jespaReq = (HttpSecurityServletRequest)session.getAttribute("JESPA_REQUEST");
         SecurityPrincipal jespaPrincipal = (SecurityPrincipal)jespaReq.getUserPrincipal();
         this.loginName = jespaPrincipal.getUsername();
         this.domainName = jespaPrincipal.getDomain();
         logger.log(Level.INFO, "NTLMSSOAuthenticator invoked with loginName '{0}' and domainName '{1}'", new String[]{this.loginName, this.domainName});

         try {
            String status = (String)session.getAttribute("ntlm");
            if (!"success".equals(status)) {
               return false;
            }

            if (!ADSDomainHandler.checkDomainExists(this.domainName)) {
               throw new LoginException("ads.login.authentication_error_invalid_domain");
            }

            session.setAttribute("IS_NTLM_SSO_AUTHENTICATED", true);
            session.removeAttribute("JESPA_REQUEST");
         } catch (Exception var6) {
            throw new LoginException(var6.getMessage());
         }

         return true;
      } catch (Exception var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
         throw new LoginException(var7.getMessage());
      }
   }
}
