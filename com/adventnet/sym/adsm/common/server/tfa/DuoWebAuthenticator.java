package com.adventnet.sym.adsm.common.server.tfa;

import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPADAuthenticator;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.Authenticator;
import com.adventnet.sym.adsm.common.server.configuration.APCModuleHandler;
import com.duosecurity.duoweb.DuoWeb;
import com.duosecurity.duoweb.DuoWebException;
import com.manageengine.adssp.server.audit.AuditAPI;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import java.io.IOException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Hashtable;
import javax.security.auth.login.LoginException;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class DuoWebAuthenticator extends Authenticator {
   public boolean authenticate() throws LoginException {
      String localLoginName = this.request.getParameter("LOGIN_NAME");
      String localDomainName = this.request.getParameter("DOMAIN_NAME");
      localLoginName = localLoginName == null ? this.loginName : localLoginName;
      localDomainName = localDomainName == null ? this.domainName : localDomainName;
      Long loginId = ADMPUserHandler.getLoginId(localLoginName, localDomainName);
      Long policyId = 0L;
      Boolean isEnrolPermitted = false;
      String userDN = (String)this.session.getAttribute("USER_DN");
      ArrayList userGroups = (ArrayList)this.session.getAttribute("userGroups");
      String messageType = "success";
      this.auditType = "adssp.reports.audit_report.user_attempts.type_duoweb_login_text";

      try {
         String signRequest = "";
         String authUser = "";
         if (this.authStatus != null && (this.authStatus == null || this.authStatus.has(this.authRule))) {
            JSONObject tfaProviderProps = this.authStatus.getJSONObject(this.authRule);
            JSONArray tfaProviderModesNames = tfaProviderProps.getJSONArray("MODE_NAMES");
            String modeName = tfaProviderModesNames.getString(0);
            JSONObject tfaProviderMode = tfaProviderProps.getJSONObject("MODES").getJSONObject(modeName);
            JSONObject tfaProviderModeParams = tfaProviderMode.getJSONObject("PARAMS");
            String ikey = tfaProviderModeParams.getJSONObject("I_KEY").optString("PARAM_VALUE", null);
            String skey = tfaProviderModeParams.getJSONObject("S_KEY").optString("PARAM_VALUE", null);
            String akey = tfaProviderModeParams.getJSONObject("A_KEY").optString("PARAM_VALUE", null);
            authUser = verifyDuoResponse(this.request, ikey, skey, akey);
            if (authUser != null && authUser != "") {
               Hashtable polPermission = ADMPADAuthenticator.isValidDomainUser(this.loginName, this.domainName);
               policyId = (Long)polPermission.get("policyId");
               if (loginId != null && policyId != null) {
                  isEnrolPermitted = PolicyHandler.isEnrollAllowed(policyId);
                  Boolean isDuoEnrolledPreviously = EnrollmentHandler.isDuoEnrollmentRegistered(loginId);
                  JSONObject json = APCModuleHandler.getModuleFlagValues(policyId, "ID_VERIFICATIONS");
                  Boolean isDuoEnabled = "1".equals(json.optString("DUO_WEB", null));
                  EnrollmentHandler.setEnrolledforDuo(loginId, true);
                  if (!EnrollmentHandler.getForceEnrollStatus(loginId, this.request) && isEnrolPermitted && !isDuoEnrolledPreviously && isDuoEnabled) {
                     PolicyNotifications.sendEnrolledAcknowledgement(this.request, policyId, localDomainName, localLoginName);
                  }
               }

               return true;
            } else {
               return false;
            }
         } else {
            this.needAudit = false;
            return false;
         }
      } catch (Exception var24) {
         if (this.authStatus != null) {
            try {
               this.authStatus.put("AUTH_STATE", 2);
               if (this.authStatus.has(this.authRule)) {
                  this.authStatus.getJSONObject(this.authRule).put("AUTH_STATE", 2);
               }
            } catch (Exception var23) {
               var23.printStackTrace();
            }
         }

         if (!"TWO_FACTOR".equals(var24.getMessage())) {
            messageType = "error";
            this.request.setAttribute("message", var24.getMessage());
            this.request.setAttribute("messageType", messageType);
            int status = 0;
            this.errMsg = var24.getMessage();
            if (this.session.getAttribute("isWinLogTFA") != null) {
               this.auditType = "adssp.reports.audit_report.user_attempts.type_windows_login_text";
            }

            AuditAPI.getInstance().addUserAttemptsAuditLog(this.request, localLoginName, localDomainName, this.auditType, this.errMsg, status, policyId);
         }

         this.needAudit = false;
         throw new LoginException("TWO_FACTOR");
      }
   }

   public static String verifyDuoResponse(HttpServletRequest request, String ikey, String skey, String akey) throws LoginException {
      String authUser = "";

      try {
         if (request.getParameter("sig_response") != null) {
            authUser = DuoWeb.verifyResponse(ikey, skey, akey, request.getParameter("sig_response"));
         }

         return authUser;
      } catch (DuoWebException var6) {
         throw new LoginException(var6.getMessage());
      } catch (NoSuchAlgorithmException var7) {
         throw new LoginException(var7.getMessage());
      } catch (InvalidKeyException var8) {
         throw new LoginException(var8.getMessage());
      } catch (IOException var9) {
         throw new LoginException(var9.getMessage());
      }
   }
}
