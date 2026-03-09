package com.manageengine.ads.fw.security;

import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.iam.security.ZSecAuthenticationProviderImpl;
import com.adventnet.iam.security.ThrottlesRule.UserKeysName;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.reverseproxy.ReverseProxyHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.HashMap;
import javax.servlet.http.HttpServletRequest;

public class SecurityAuthenticationImpl extends ZSecAuthenticationProviderImpl {
   private HashMap<String, String> clientUUIDMap = new HashMap<>();

   public String getRemoteAddr(HttpServletRequest request, String remoteIp) {
      String clientUniqueId = CommonUtil.getCookie(request, "CLIENT_UNIQUE_ID");
      if (clientUniqueId != null) {
         if (this.clientUUIDMap.containsKey(clientUniqueId)) {
            remoteIp = this.clientUUIDMap.get(clientUniqueId);
         } else {
            String rpClientIp = ReverseProxyHandler.getRPClientIP(clientUniqueId);
            if (rpClientIp != null) {
               this.clientUUIDMap.put(clientUniqueId, rpClientIp);
               remoteIp = rpClientIp;
            }
         }
      }

      return remoteIp;
   }

   public String getAuthenticatedUserId(SecurityRequestWrapper request, UserKeysName userkeyName) {
      String userId = null;
      if (request.getUserPrincipal() != null) {
         userId = String.valueOf(UserHandler.getUserId());
      } else {
         String loginName = (String)request.getSession().getAttribute("TFA_LOGIN_NAME");
         String domainName = (String)request.getSession().getAttribute("TFA_DOMAIN_NAME");
         userId = String.valueOf(CommonUtil.getUserId(loginName, domainName));
      }

      return userId;
   }

   public String GET_IAM_COOKIE(HttpServletRequest request) {
      String sessionIdName = System.getProperty("org.apache.catalina.authenticator.Constants.SSO_SESSION_COOKIE_NAME", "JSESSIONIDADS");
      return CommonUtil.getCookie(request, sessionIdName);
   }
}
