package com.manageengine.ads.fw.sso.cookie;

import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.authentication.ADSAuthenticator;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpSession;

public abstract class CookieSSOAuthenticator extends ADSAuthenticator {
   public Ticket ticketObj = null;
   public DataObject accountDO = null;

   public abstract void init(Ticket var1);

   public abstract boolean isValidAccount() throws LoginException;

   public boolean preAuthenticate() throws Exception {
      return true;
   }

   public final boolean authenticate() throws LoginException {
      logger.log(Level.INFO, "CookieSSOAuthenticator invoked with loginName '{0}' and domainName '{1}'", new String[]{this.loginName, this.domainName});
      boolean result = false;
      HttpSession session = this.request.getSession();

      try {
         boolean perAuth = this.preAuthenticate();
         if (!perAuth) {
            return perAuth;
         } else {
            ADSResourceBundle rb = I18N.getInstance().getBundle(this.request);
            Ticket ticketObj = (Ticket)session.getAttribute("CUSTOM_SSO_TICKET_DETAILS");
            if (ticketObj != null) {
               session.setAttribute("IS_COOKIE_SSO_AUTHENTICATED", false);
               this.init(ticketObj);
               if (this.isValidAccount()) {
                  result = ticketObj.isValidTicket;
                  if (result) {
                     session.setAttribute("IS_COOKIE_SSO_AUTHENTICATED", true);
                     this.request.setAttribute("AUTHENTICATE_BYEPASS", Boolean.TRUE);
                     this.loginName = ticketObj.loginName;
                     if (ticketObj.isDomainAuthentication) {
                        this.domainName = ticketObj.domainName;
                     } else {
                        this.domainName = CommonUtil.getApplicationDomainName();
                     }

                     this.postAuthenticate();
                     return result;
                  } else {
                     throw new LoginException(rb.getString("ads.login.authentication_error_auth_failed_invalid_ticket"));
                  }
               } else {
                  throw new LoginException(rb.getString("ads.login.authentication_error_invalid_account"));
               }
            } else {
               throw new LoginException(rb.getString("ads.login.authentication_error_auth_failed_invalid_ticket"));
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
         throw new LoginException(var6.getMessage());
      }
   }

   public void postAuthenticate() throws Exception {
   }
}
