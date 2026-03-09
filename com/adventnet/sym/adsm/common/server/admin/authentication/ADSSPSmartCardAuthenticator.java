package com.adventnet.sym.adsm.common.server.admin.authentication;

import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.manageengine.ads.fw.authentication.smartcard.SmartCardHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.license.LicenseComponentUtil.LICENSE_COMPONENT;
import java.util.Hashtable;
import java.util.logging.Level;
import javax.security.auth.login.LoginException;

public class ADSSPSmartCardAuthenticator extends Authenticator {
   public boolean authenticate() throws LoginException {
      boolean result = false;
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(this.request);

      try {
         this.auditType = "adssp.reports.audit_report.user_attempts.type_smartcard_text";
         if (this.sessionHash == null) {
            this.sessionHash = new Hashtable();
         }

         if (LicenseUtil.isFreeToolModule()) {
            throw new LoginException(rb.getString("adssp.login.error.invalid_user"));
         }

         if (!SmartCardHandler.isSmartCardEnabled()) {
            this.needAudit = false;
            throw new LoginException(rb.getString("ads.login.smartcard_authentication_error.smart_card_login_is_disabled"));
         }

         if (SmartCardHandler.getIsRestartRequired()) {
            this.needAudit = false;
            throw new LoginException(rb.getString("ads.login.smartcard_authentication_error.unable_to_login_using_smart_card_contact_administrator"));
         }

         Hashtable hash = SmartCardHandler.authorizeUsingCertificates(this.request);
         result = (Boolean)hash.get("IS_AUTHORIZED");
         if (!result) {
            if (!hash.contains("LOGIN_NAME")) {
               this.needAudit = false;
            }

            String errorMsg = (String)hash.get("ErrorMessage");
            if (errorMsg.equalsIgnoreCase("")) {
               throw new LoginException("ads.login.smartcard_authentication_error.unable_to_login_using_smart_card");
            }

            if (errorMsg.contains("ads.login.smartcard_authentication_error")) {
               throw new LoginException(errorMsg);
            }

            throw new LoginException(errorMsg == null ? "adssp.login.common.error.invalid_login" : ADMPADAuthenticator.getLoginStatusMsg(errorMsg));
         }

         this.loginName = (String)hash.get("LOGIN_NAME");
         String domainDNSName = (String)hash.get("DOMAIN_DNS_NAME");
         this.domainName = DomainHandler.getDomainDetails(domainDNSName).optString("DOMAIN_NAME", null);
         if (this.domainName == null || this.domainName.equalsIgnoreCase("")) {
            throw new LoginException("adssp.login.common.error.invalid_login");
         }

         boolean isSSOLogin = MFAUtil.hasSSOAPPSMFASession(this.request);
         this.accountDO = ADAuthHandler.getAccountDO(this.loginName, this.domainName, this.serviceName);
         if (this.accountDO.isEmpty()) {
            try {
               ADSSPUserHandler.addDomainUser(this.loginName, this.domainName, isSSOLogin ? LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId() : null);
               this.accountDO = ADAuthHandler.getAccountDO(this.loginName, this.domainName, this.serviceName);
            } catch (ADSSPException var9) {
               this.errMsg = var9.getMessage();
               throw new LoginException(var9.getMessage(this.request));
            } catch (Exception var10) {
               throw new LoginException(var10.getMessage());
            }
         } else {
            Row row = this.accountDO.getRow("AaaLogin");
            Long loginId = (Long)row.get("LOGIN_ID");
            Long policyId = PolicyHandler.getPolicyId(loginId);
            if (MFAUtil.isUserBlocked(policyId, loginId)) {
               throw new LoginException("adssp.security.que.rp.ua.page.account.blocked_state");
            }

            try {
               LicenseUtil.consumeDefaultUserLicenseIfNot(loginId, isSSOLogin ? LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId() : null);
            } catch (Exception var8) {
               throw new LoginException("adssp.exception.java.license.license_exceeded_contact_admin");
            }
         }
      } catch (LoginException var11) {
         logger.log(Level.INFO, "LoginException with loginName " + this.loginName + " error Message" + var11.getMessage());
         throw new LoginException(rb.getString(var11.getMessage()));
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return result;
   }
}
