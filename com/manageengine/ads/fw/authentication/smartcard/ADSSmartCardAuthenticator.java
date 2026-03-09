package com.manageengine.ads.fw.authentication.smartcard;

import com.manageengine.ads.fw.authentication.ADSAuthenticator;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import java.util.Hashtable;
import java.util.logging.Level;
import javax.security.auth.login.LoginException;

public class ADSSmartCardAuthenticator extends ADSAuthenticator {
   public boolean authenticate() throws LoginException {
      ADSResourceBundle rb = null;
      boolean result = false;

      try {
         rb = I18N.getInstance().getBundle(this.request);
         if (!SmartCardHandler.isSmartCardEnabled()) {
            throw new LoginException(rb.getString("ads.login.smartcard_authentication_error.smart_card_login_is_disabled"));
         }

         if (SmartCardHandler.getIsRestartRequired()) {
            throw new LoginException(rb.getString("ads.login.smartcard_authentication_error.restart_product_for_smartcard_changes_to_reflect"));
         }

         Hashtable hash = SmartCardHandler.authorizeUsingCertificates(this.request);
         Boolean isAuthorized = (Boolean)hash.get("IS_AUTHORIZED");
         if (!isAuthorized) {
            String errorMsg = (String)hash.get("ErrorMessage");
            if (errorMsg == "") {
               throw new LoginException("ads.login.smartcard_authentication_error.unable_to_login_using_smart_card");
            }

            throw new LoginException(errorMsg);
         }

         this.loginName = (String)hash.get("LOGIN_NAME");
         this.domainName = (String)hash.get("DOMAIN_NAME");
         if (ADSDomainHandler.checkDomainExists(this.domainName)) {
            result = true;
         }
      } catch (LoginException var6) {
         logger.log(Level.INFO, "LoginException with loginName " + this.loginName + " error Message" + var6.getMessage());
         logger.log(Level.INFO, "", (Throwable)var6);
         throw new LoginException(rb.getString(var6.getMessage()));
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return result;
   }
}
