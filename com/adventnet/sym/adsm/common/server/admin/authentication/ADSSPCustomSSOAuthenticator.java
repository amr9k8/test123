package com.adventnet.sym.adsm.common.server.admin.authentication;

import com.adventnet.authentication.PAMException;
import com.adventnet.authentication.util.AuthDBUtil;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.manageengine.ads.fw.authentication.ADSAuthenticatorUtil;
import com.manageengine.ads.fw.sso.CustomSSOAuthenticator;
import com.manageengine.ads.fw.sso.cookie.Ticket;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class ADSSPCustomSSOAuthenticator implements CustomSSOAuthenticator {
   private static Logger out = Logger.getLogger(ADSSPCustomSSOAuthenticator.class.getName());
   private Ticket ticketObj = null;
   private DataObject accountDO = null;
   private Hashtable policyPermissions = null;
   private String domainName = null;

   public void init(Ticket ticketObj) {
      try {
         if (ticketObj.isDomainAuthentication) {
            JSONObject domainDetails = DomainHandler.getDomainDetails(this.domainName);
            if (domainDetails.length() != 0) {
               ticketObj.domainName = domainDetails.optString("DOMAIN_NAME", null);
            }

            this.domainName = ticketObj.domainName;
         } else {
            this.domainName = "ADSelfService Plus Authentication";
            this.accountDO = AuthDBUtil.getAccountDO(ticketObj.loginName, ticketObj.serviceName, this.domainName);
         }

         this.ticketObj = ticketObj;
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public boolean isValidAccount() throws LoginException {
      boolean isValid = true;
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         Long policyId = null;
         Long loginId = null;
         if (this.ticketObj.isDomainAuthentication) {
            this.domainName = this.ticketObj.domainName;
            JSONObject domainDetails = DomainHandler.getDomainDetails(this.domainName);
            if (domainDetails.length() != 0) {
               this.domainName = domainDetails.optString("DOMAIN_NAME", null);
            }

            Properties properties = ADAuthHandler.getDomainDetails(this.domainName, "DOMAIN_NAME");
            if (properties == null || properties.isEmpty()) {
               throw new LoginException(rb.getString("adssp.login.common.error.no_such_account"));
            }

            Authenticator auth = new Authenticator();
            if (auth.userLoggedOnCount(this.ticketObj.loginName, this.ticketObj.domainName) > 0) {
               throw new LoginException("adssp.login.common.error.user_already_loggedin");
            }

            this.policyPermissions = ADMPADAuthenticator.isValidDomainUser(this.ticketObj.loginName, this.ticketObj.domainName);
            this.accountDO = AuthDBUtil.getAccountDO(this.ticketObj.loginName, this.ticketObj.serviceName, this.domainName);
            policyId = (Long)this.policyPermissions.get("policyId");
         } else {
            if (this.accountDO == null) {
               throw new PAMException("adssp.login.common.error.dataobject_null");
            }

            if (!this.accountDO.containsTable("AaaAccount")) {
               throw new LoginException("adssp.login.common.error.no_such_account_for_choosen_domain");
            }

            if (!this.accountDO.containsTable("AaaPassword")) {
               throw new LoginException("adssp.login.common.error.no_password_configured");
            }

            policyId = PolicyHandler.getTechnicianPolicyID();
         }

         try {
            ADSAuthenticatorUtil.isValidAccount(this.accountDO);
         } catch (LoginException var8) {
            if (var8.getMessage().equals("ads.login.authentication_error_user_is_disabled")) {
               throw var8;
            }
         }

         loginId = (Long)this.accountDO.getRow("AaaLogin").get("LOGIN_ID");
         if (loginId != null && policyId != null && MFAUtil.isUserBlocked(policyId, loginId)) {
            throw new LoginException("adssp.security.que.rp.ua.page.account.blocked_state");
         } else {
            return isValid;
         }
      } catch (Exception var9) {
         var9.printStackTrace();
         throw new LoginException(rb.getString(var9.getMessage()));
      }
   }

   public boolean authenticate() throws LoginException {
      boolean isValid = true;

      try {
         if (!this.ticketObj.isValidTicket) {
            throw new LoginException("ads.login.authentication_error_invalid_ticket");
         } else if (new Authenticator().userLoggedOnCount(this.ticketObj.loginName, this.domainName) > 0) {
            throw new LoginException("adssp.login.common.error.user_already_loggedin");
         } else {
            if (this.ticketObj.isDomainAuthentication && (this.accountDO == null || this.accountDO.isEmpty())) {
               try {
                  out.log(
                     Level.INFO, "New User! Creating the domain user {0} in {1} domain.", new Object[]{this.ticketObj.loginName, this.ticketObj.domainName}
                  );
                  ADMPUserHandler.addDomainUser(this.ticketObj.loginName, this.ticketObj.domainName);
                  this.accountDO = AuthDBUtil.getAccountDO(this.ticketObj.loginName, this.ticketObj.serviceName, this.domainName);
               } catch (Exception var6) {
                  throw new LoginException(var6.getMessage());
               }
            } else {
               Row row = this.accountDO.getRow("AaaLogin");
               Long loginId = (Long)row.get("LOGIN_ID");

               try {
                  LicenseUtil.consumeDefaultUserLicenseIfNot(loginId);
               } catch (Exception var5) {
                  throw new LoginException("adssp.exception.java.license.license_exceeded_contact_admin");
               }
            }

            return isValid;
         }
      } catch (Exception var7) {
         var7.printStackTrace();
         throw new LoginException(var7.getMessage());
      }
   }

   public void setSessionAttributes(HttpServletRequest request) throws LoginException {
      HttpSession session = request.getSession();
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         Long policyId = 1L;
         Hashtable sessionHash = new Hashtable();
         if (this.policyPermissions != null) {
            policyId = (Long)this.policyPermissions.get("policyId");
            sessionHash.put("USER_DN", (String)this.policyPermissions.get("distinguishedName"));
            sessionHash.put("userGroups", this.policyPermissions.get("userGroups"));
         } else {
            Row row = this.accountDO.getRow("AaaLogin");
            String domainName = (String)row.get("DOMAINNAME");
            if (CommonUtil.isADSSPDomain(domainName)) {
               policyId = PolicyHandler.getTechnicianPolicyID();
            }
         }

         AuditAPI.getInstance()
            .addUserAttemptsAuditLog(
               CommonUtil.getIPAddress(request),
               ReportUtil.getSSPAccessMode(request),
               this.ticketObj.loginName,
               this.domainName,
               "adssp.reports.audit_report.user_attempts.type_ad360_login_text",
               "",
               -1,
               policyId
            );
         new ADMPADAuthenticator().setSessionAttributes(this.accountDO, session, sessionHash, policyId, request);
      } catch (Exception var8) {
         throw new LoginException(var8.getMessage());
      }
   }

   public DataObject getDataObject() {
      return this.accountDO;
   }

   public void init(Properties ntlmProperties) {
   }

   public boolean ntlmAuthenticate() throws LoginException {
      return false;
   }
}
