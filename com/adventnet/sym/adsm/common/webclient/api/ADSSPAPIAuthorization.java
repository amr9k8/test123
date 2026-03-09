package com.adventnet.sym.adsm.common.webclient.api;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.manageengine.ads.fw.api.RestAPIAuthorization;
import com.manageengine.ads.fw.onpremise.delegation.util.TechnicianUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer.Handler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class ADSSPAPIAuthorization implements RestAPIAuthorization {
   private Logger logger = Logger.getLogger("ADSLogger");

   public boolean isAuthorized(HttpServletRequest request) throws Exception {
      String requestAPI = request.getRequestURI();
      String userName = request.getParameter("userName");
      String domainName = request.getParameter("domainName");
      String isProductUser = request.getParameter("isProductUser");
      if ("true".equalsIgnoreCase(isProductUser)) {
         domainName = "ADSelfService Plus Authentication";
      } else {
         JSONObject domainDetails = DomainHandler.getDomainDetails(domainName);
         if (domainDetails.length() != 0) {
            domainName = domainDetails.optString("DOMAIN_NAME", null);
         }
      }

      this.logger.log(Level.INFO, "Inside ADSSPAPIAuthorization - isAuthorized method");
      this.logger.log(Level.INFO, "requestAPI " + requestAPI);
      this.logger.log(Level.INFO, "userName " + userName);
      this.logger.log(Level.INFO, "domainName " + domainName);
      String userAgent = request.getHeader("User-Agent");
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
      Boolean restrictMobileAppFlag = false;
      if (userAgent != null) {
         restrictMobileAppFlag = userAgent.contains("NAPP") && loginId == null;
      }

      boolean isNativeApp = MobileUtil.isNativeApp(request);
      if (requestAPI.contains("GetDashboard")) {
         if (request.getParameter("params") == null) {
            throw new Exception("00000009");
         }

         JSONObject params = new JSONObject(request.getParameter("params"));
         this.logger.log(Level.INFO, "params = " + params);
         if (!params.has("domainName")) {
            throw new Exception("00000009");
         }

         String requestedDomain = params.optString("domainName", null);
         JSONObject domainDetailsx = DomainHandler.getDomainDetails(requestedDomain);
         if (domainDetailsx.length() != 0) {
            requestedDomain = domainDetailsx.optString("DOMAIN_NAME", null);
         }

         this.logger.log(Level.INFO, "requestedDomain = " + requestedDomain);
         this.isUserAuthorized(userName.trim(), domainName.trim(), requestedDomain.trim());
      }

      if ((!restrictMobileAppFlag || !MobileUtil.isMobileAppAccessRestricted()) && (!isNativeApp || !MobileUtil.isMobileAppAccessRestricted())) {
         if (restrictMobileAppFlag && !MobileUtil.isActionPermitted(request)) {
            throw new Exception("00001007");
         } else if (requestAPI.contains("/RestAPI/EmpSearch") && !LicenseUtil.isUserLicensedForSSPR(userName.trim(), domainName.trim())) {
            throw new Exception("00000008");
         } else if (!this.isAllowed(request)) {
            this.logger.log(Level.INFO, "Role level restriction");
            throw new Exception("00001002");
         } else {
            if (this.isParentAPIURLs(request)) {
               this.isUserAuthorized(userName.trim(), domainName.trim());
            }

            List<String> ad360Urls = Arrays.asList("/RestAPI/LicenseMgr", "/RestAPI/EmpSearch", "/RestAPI/GetDashboard", "/RestAPI/CentralisedTechnician");
            if (ad360Urls.contains(requestAPI)) {
               Long userLoginId = UserUtil.getLoginId(userName.trim(), domainName.trim());
               Long policyId = null;
               if ("true".equalsIgnoreCase(isProductUser)) {
                  policyId = PolicyHandler.getTechnicianPolicyID();
               } else if (userLoginId != null) {
                  policyId = PolicyHandler.getPolicyId(userLoginId);
               }

               if (userLoginId != null && policyId != null && MFAUtil.isUserBlocked(policyId, userLoginId)) {
                  this.logger.log(Level.INFO, "ADSSPAPIAuthorization :: isAuthorized : User Account is Blocked");
                  throw new Exception(requestAPI.contains("/RestAPI/GetDashboard") ? "00001008" : "00000008");
               }
            }

            return true;
         }
      } else {
         throw new Exception("00001006");
      }
   }

   private boolean isAllowed(HttpServletRequest request) throws Exception {
      String context = request.getContextPath();
      String path = request.getRequestURI();
      path = path.replaceFirst(context, "");
      if (this.isRestrctedURLs(path)) {
         if (MobileUtil.isNativeApp(request) && !ADSSPAPIUtil.isMobileAppURIAuthenticated(request)) {
            return false;
         } else {
            Long actionId = Handler.getURLActionId(path);
            return PrivilegeAuthorizer.isAuthorizedAccess(request, path, actionId);
         }
      } else {
         return true;
      }
   }

   public void cleanupTask(HttpServletRequest httpServletRequest, HttpServletResponse httpServletResponse) {
   }

   private boolean isRestrctedURLs(String path) {
      List restrictedURL = Arrays.asList("/RestAPI/ChangePasswordAPI", "/RestAPI/EnrollmentAPI", "/RestAPI/MFARecoveryAPI");
      return restrictedURL.contains(path);
   }

   private boolean isUserAuthorized(String userName, String domainName, String requestedDomain) throws Exception {
      boolean isUserAuthorized = true;
      this.logger.log(Level.INFO, "Inside ADSSPAPIAuthorization - isUserAuthorized method");

      try {
         Persistence per = CommonUtil.getPersistence(new boolean[0]);
         DataObject obj = per.get("ADSMDomainConfiguration", new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), requestedDomain, 0));
         if (obj.isEmpty()) {
            throw new Exception("00000010");
         }

         if (!ADSSPRoleHandler.isTechnician(userName, domainName)) {
            throw new Exception("00000008");
         }

         ArrayList<String> allowedDomainList = com.manageengine.adssp.server.domain.DomainHandler.getAllowedDomainList(
            UserUtil.getLoginId(userName, domainName)
         );
         if (!allowedDomainList.contains(requestedDomain)) {
            throw new Exception("00001001");
         }

         try {
            LicenseUtil.consumeDefaultUserLicenseIfNot(ADSSPUserHandler.getLoginId(userName, domainName));
         } catch (Exception var9) {
            throw new Exception("00001001");
         }
      } catch (DataAccessException var10) {
         var10.printStackTrace();
      }

      this.logger.log(Level.INFO, "isUserAuthorized = " + isUserAuthorized);
      return isUserAuthorized;
   }

   private boolean isParentAPIURLs(HttpServletRequest request) {
      String context = request.getContextPath();
      String path = request.getRequestURI();
      path = path.replaceFirst(context, "");
      List restrictedURL = Arrays.asList(
         "/RestAPI/SSLAction",
         "/RestAPI/CentralisedTechnician",
         "/RestAPI/SmartCard",
         "/RestAPI/IPRestriction",
         "/RestAPI/LogForwardConfig",
         "/RestAPI/LicenseMgr",
         "/RestAPI/UpgradeLicense",
         "/RestAPI/UpgradeBundledLicense"
      );
      return restrictedURL.contains(path);
   }

   private boolean isUserAuthorized(String userName, String domainName) throws Exception {
      boolean isUserAuthorized = true;
      this.logger.log(Level.INFO, "Inside ADSSPAPIAuthorization - isUserAuthorized method");
      Long loginId = ADSSPUserHandler.getLoginId(userName, domainName);
      if (loginId == null) {
         throw new Exception("00000004");
      } else if (!ADSSPRoleHandler.isAdminUser(loginId)) {
         throw new Exception("00000008");
      } else {
         Long userId = CommonUtil.getUserId(userName, domainName);
         if (!TechnicianUtil.isUserActive(userId)) {
            throw new Exception("00000013");
         } else {
            this.logger.log(Level.INFO, "isUserAuthorized = " + isUserAuthorized);
            return isUserAuthorized;
         }
      }
   }
}
