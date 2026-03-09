package com.manageengine.ads.fw.sso;

import com.adventnet.authentication.lm.ADAuthenticator;
import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.sso.cookie.Ticket;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpSession;
import jespa.http.HttpSecurityServletRequest;
import jespa.security.SecurityPrincipal;

public class CustomSSOAuthHandler extends ADAuthenticator {
   private static Logger out = Logger.getLogger("ADSLogger");

   public boolean authenticate() throws LoginException {
      logger.log(Level.INFO, "CustomSSOAuthenticator invoked with loginName '{0}' and domainName '{1}'", new String[]{this.loginName, this.domainName});
      boolean result = false;
      HttpSession session = this.request.getSession();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(this.request);
         if (session.getAttribute("sso_type") != null && session.getAttribute("sso_type").equals("cookie")) {
            Ticket e = (Ticket)session.getAttribute("CUSTOM_SSO_TICKET_DETAILS");
            String authClass = (String)session.getAttribute("CUSTOM_SSO_AUTH_CLASS");
            session.setAttribute("IS_CUSTOM_SSO_AUTHENTICATED", "false");
            if (e != null) {
               CustomSSOAuthenticator authenticator = (CustomSSOAuthenticator)AuthUtil.createInstance(authClass);
               authenticator.init(e);
               this.accountDO = authenticator.getDataObject();
               if (!authenticator.isValidAccount()) {
                  throw new LoginException(rb.getString("ads.login.authentication_error_invalid_account"));
               } else if (authenticator.authenticate()) {
                  this.accountDO = authenticator.getDataObject();
                  authenticator.setSessionAttributes(this.request);
                  result = true;
                  session.setAttribute("IS_CUSTOM_SSO_AUTHENTICATED", "true");
                  this.request.setAttribute("AUTHENTICATE_BYEPASS", Boolean.TRUE);
                  return result;
               } else {
                  throw new LoginException(rb.getString("ads.login.authentication_error_auth_failed_invalid_ticket"));
               }
            } else {
               throw new LoginException(rb.getString("ads.login.authentication_error_auth_failed_invalid_ticket"));
            }
         } else {
            if (session.getAttribute("sso_type") != null && session.getAttribute("sso_type").equals("ntlm")) {
               Properties ntlmProperties = new Properties();
               HttpSecurityServletRequest jespaReq = (HttpSecurityServletRequest)session.getAttribute("JESPA_REQUEST");
               SecurityPrincipal jespaPrincipal = (SecurityPrincipal)jespaReq.getUserPrincipal();
               String username = jespaPrincipal.getUsername();
               String domain = jespaPrincipal.getDomain();

               try {
                  String status = (String)session.getAttribute("ntlm");
                  if ("success".equals(status)) {
                     ntlmProperties.put("loginName", username);
                     ntlmProperties.put("domainName", domain);
                     ntlmProperties.put("serviceName", "System");
                  }

                  session.removeAttribute("JESPA_REQUEST");
               } catch (Exception var11) {
                  var11.printStackTrace();
                  out.log(Level.INFO, var11.getMessage());
               }

               try {
                  String authClass = (String)session.getAttribute("CUSTOM_SSO_AUTH_CLASS");
                  out.log(Level.INFO, "authClass=" + authClass);
                  CustomSSOAuthenticator authenticator = (CustomSSOAuthenticator)AuthUtil.createInstance(authClass);
                  authenticator.init(ntlmProperties);
                  authenticator.ntlmAuthenticate();
                  this.accountDO = authenticator.getDataObject();
                  authenticator.setSessionAttributes(this.request);
                  return true;
               } catch (Exception var12) {
                  this.request.setAttribute("NTLM_ERROR_STATUS", var12.getMessage());
                  var12.printStackTrace();
                  result = true;
               }
            }

            return result;
         }
      } catch (Exception var13) {
         var13.printStackTrace();
         throw new LoginException(var13.getMessage());
      }
   }
}
