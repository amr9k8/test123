package com.manageengine.ads.fw.authorization.authtoken;

import com.adventnet.authentication.util.AuthUtil;
import com.manageengine.ads.fw.api.RestAPIAuthorization;
import com.manageengine.ads.fw.api.RestAPIUtil;
import java.util.HashSet;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONObject;

public class ADSAuthTokenAuthorization implements RestAPIAuthorization {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public boolean isAuthorized(HttpServletRequest httpServletRequest) throws Exception {
      String authtokenStr = null;

      try {
         authtokenStr = this.getAuthorizationBearer(httpServletRequest);
      } catch (IllegalArgumentException var4) {
         logger.log(Level.INFO, var4.getMessage());
      }

      if (StringUtils.isEmpty(authtokenStr)) {
         throw new Exception("AT001");
      } else {
         ADSAuthToken authtoken = ADSAuthTokenHandler.getInstance(authtokenStr);
         if (!authtoken.isValid()) {
            throw new Exception("AT001");
         } else {
            this.checkScopeAndRole(httpServletRequest, authtoken);
            ADSAuthTokenHandler.updateAudits(httpServletRequest, authtoken.getId());
            httpServletRequest.setAttribute("ACCOUNT_ID", authtoken.getAccountId());
            return true;
         }
      }
   }

   @Override
   public void cleanupTask(HttpServletRequest request, HttpServletResponse response) {
      try {
         String requestURI = request.getRequestURI().replaceFirst(request.getContextPath(), "").replaceAll("//", "/");
         Properties parameters = RestAPIUtil.getParameters(request);
         JSONObject apiDetails = RestAPIUtil.getAPIDetails(requestURI, parameters);
         if (apiDetails != null && apiDetails.optBoolean("IS_API_EXPOSED")) {
            AuthUtil.flushCredentials();
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Failed to flush credentials for exposed API request", (Throwable)var6);
      }
   }

   private void checkScopeAndRole(HttpServletRequest httpServletRequest, ADSAuthToken authtoken) throws Exception {
      long apiId = (Long)httpServletRequest.getAttribute("API_ID");

      for (ADSAuthScope scope : authtoken.getScopes()) {
         if (scope.getMappedAPIs().contains(apiId)) {
            if (ADSAuthScopeHandler.getADSAuthTokenInterface().isScopesRestricted() && !scope.getMappedRoles().isEmpty()) {
               Set<Long> commonRoles = new HashSet<>(scope.getMappedRoles());
               commonRoles.retainAll(ADSAuthTokenHandler.getADSAuthTokenInterface().getRoles(authtoken.getAccountId()));
               if (commonRoles.isEmpty()) {
                  throw new Exception("AT004");
               }
            }

            return;
         }
      }

      throw new Exception("AT002");
   }

   private String getAuthorizationBearer(HttpServletRequest request) throws IllegalArgumentException {
      String authzType = "Bearer ";
      String authz = request.getHeader("Authorization");
      if (authz == null) {
         throw new IllegalArgumentException("Authorization header not found.");
      } else if (!authz.startsWith("Bearer ")) {
         throw new IllegalArgumentException("Authorization type must be Bearer.");
      } else {
         return authz.substring("Bearer ".length());
      }
   }
}
