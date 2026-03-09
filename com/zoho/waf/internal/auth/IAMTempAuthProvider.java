package com.zoho.waf.internal.auth;

import com.adventnet.iam.IAMUtil;
import com.adventnet.iam.User;
import com.zoho.waf.api.auth.SessionToken;
import com.zoho.waf.api.auth.Token;
import com.zoho.waf.api.auth.UserPrincipal;
import com.zoho.waf.api.protection.AuthenticationRule;
import com.zoho.waf.internal.SecurityRequestWrapper;
import com.zoho.waf.internal.WAFAgentV0;
import com.zoho.waf.plugin.servlet.WAFRequestWrapper;
import com.zoho.waf.util.StringUtil;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class IAMTempAuthProvider {
   private static final Logger LOGGER = Logger.getLogger(IAMTempAuthProvider.class.getName());
   private static String configInitializerClassName = "com.adventnet.iam.security.SecurityFilterProperties";
   private static String authProviderClassName = "com.adventnet.iam.filter.AuthenticationProviderImpl";
   private static String securityRequestWrapperClassName = "com.adventnet.iam.security.SecurityRequestWrapper";
   private static String actionRuleClassName = "com.adventnet.iam.security.ActionRule";
   Class<?> secrequestWrapperClass;
   private HttpServletRequest secrequestWrapper;
   private String contextPath;
   private WAFRequestWrapper httpRequest;

   public IAMTempAuthProvider(WAFRequestWrapper httpRequest) {
      this.httpRequest = httpRequest;
   }

   public boolean authenticate(AuthenticationRule authenticationRule) {
      try {
         SecurityRequestWrapper requestWrapper = (SecurityRequestWrapper)this.httpRequest;
         WAFAgentV0 wafagentv0 = requestWrapper.getWafAgentV0();
         Object filterConfig = wafagentv0.getConfigInstance();
         if (filterConfig != null) {
            this.setContextPath(wafagentv0.getContextPath());
            Class<?> configInitializerClass = Class.forName(configInitializerClassName);
            Class<?> authImplClass = Class.forName(authProviderClassName);
            Object impl = configInitializerClass.getMethod("getAuthenticationProvider").invoke(filterConfig, null);
            boolean result = (Boolean)authImplClass.getMethod("authenticate", HttpServletRequest.class, HttpServletResponse.class)
               .invoke(impl, this.getWAFAgentV0Request(authenticationRule), this.getResponse());
            if (result) {
               this.setUserPrincipal();
               return true;
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception occurred in authentication :: {0} ", var9.getMessage());
      }

      return false;
   }

   public HttpServletRequest getWAFAgentV0Request(AuthenticationRule authenticationRule) throws Exception {
      if (this.secrequestWrapper != null) {
         return this.secrequestWrapper;
      } else {
         this.httpRequest.setAttribute("ZSEC_CONTEXT_PATH", this.contextPath);
         this.secrequestWrapperClass = Class.forName(securityRequestWrapperClassName);
         Constructor<HttpServletRequest> constructor = (Constructor<HttpServletRequest>)this.secrequestWrapperClass
            .getDeclaredConstructor(HttpServletRequest.class);
         constructor.setAccessible(true);
         this.secrequestWrapper = constructor.newInstance(this.httpRequest);
         Method method = this.secrequestWrapperClass.getDeclaredMethod("init", null);
         method.setAccessible(true);
         method.invoke(this.secrequestWrapper, null);
         this.secrequestWrapper.setAttribute("urlrule", this.getActionRule(authenticationRule));
         return this.secrequestWrapper;
      }
   }

   private Object getActionRule(AuthenticationRule authenticationRule) throws Exception {
      Class<?> actionRuleClass = Class.forName(actionRuleClassName);
      Object actionRule = actionRuleClass.getDeclaredConstructor().newInstance();
      actionRuleClass.getMethod("setAuthentication", String.class).invoke(actionRule, StringUtil.toLowerCase(authenticationRule.getAuthMode().name()));
      return actionRule;
   }

   public HttpServletResponse getResponse() {
      return (HttpServletResponse)this.httpRequest.getResponse();
   }

   public void setContextPath(String contextPath) {
      this.contextPath = contextPath;
   }

   public void setUserPrincipal() throws Exception {
      if (this.secrequestWrapper != null) {
         List roles = (List)this.secrequestWrapperClass.getMethod("getRoles", null).invoke(this.secrequestWrapper, null);
         String orgUser = (String)this.secrequestWrapperClass.getMethod("getOrgUser", null).invoke(this.secrequestWrapper, null);
         String userId = (String)this.secrequestWrapperClass.getMethod("getRemoteUser", null).invoke(this.secrequestWrapper, null);
         User user = IAMUtil.getCurrentUser();
         String ticket = IAMUtil.getCurrentTicket();
         SessionToken sessionToken = new SessionToken(ticket);
         IAMTempAuthProvider.IAMUserPrincipal principal = new IAMTempAuthProvider.IAMUserPrincipal(sessionToken, user, roles, userId);
         this.httpRequest.setUserPrincipal(principal);
      }
   }

   public static class IAMUserPrincipal extends UserPrincipal {
      private User user;
      private List roles;
      private String userId;

      public IAMUserPrincipal(Token token, User user, List roles, String userId) {
         super(token);
         this.user = user;
         this.roles = roles;
         this.userId = userId;
      }

      @Override
      public String getUserID() {
         return this.user.getZuid();
      }

      @Override
      public String getEmailAddress() {
         return this.user.getVerifiedPrimaryEmail();
      }

      @Override
      public long getUserRegisteredTime() {
         return this.user.getRegisteredTime();
      }

      @Override
      public String getOrgID() {
         return this.user.getZoid();
      }

      @Override
      public List<String> getRoles() {
         return this.roles;
      }

      @Override
      public String getName() {
         return this.userId;
      }
   }
}
