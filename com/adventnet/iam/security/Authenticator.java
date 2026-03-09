package com.adventnet.iam.security;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public interface Authenticator {
   String ZSEC_AUTH_TYPE = "ZSEC_AUTH_TYPE";

   void init(FilterConfig var1) throws ServletException;

   void init(SecurityFilterProperties var1) throws ServletException;

   boolean authenticate(HttpServletRequest var1, HttpServletResponse var2) throws ServletException, IOException;

   void cleanupIAMCredentials(HttpServletRequest var1);

   String getRemoteAddr(HttpServletRequest var1, String var2);

   String getForwardedHost(HttpServletRequest var1);

   boolean isTrustedIP(HttpServletRequest var1);

   String GET_IAM_COOKIE(HttpServletRequest var1);

   String GET_IAM_STATELESS_COOKIE(HttpServletRequest var1);

   String getIAMCookieDomain();

   String getServicePublicKey(String var1);

   String getServicePublicKey(String var1, String var2);

   Map<String, String> getRequestComponentBlackListPatterns();

   boolean isTrustedDomain(String var1);

   boolean isClientOAuthTrustedDomain(String var1);

   @Deprecated
   List<String> getClientOAuthTrustedDomains();

   long getUserRegisteredTime(String var1);

   long getUserRegisteredTime(String var1, HttpServletRequest var2, HttpServletResponse var3);

   String encrypt(String var1, String var2, String var3);

   String decrypt(String var1, String var2) throws Exception;

   String sha512Hex(String var1);

   List<String> getAuthCommonConfigurationFiles();

   String getIAMAppSystemConfigurationValue(String var1);

   boolean isValidWebhookRequest(HttpServletRequest var1);

   boolean isWebhookAuthHeader(HttpServletRequest var1, ActionRule var2, String var3, String var4);

   boolean authenticateViaSecuritySystemSignature(HttpServletRequest var1);

   List<String> getDataSpacesForCurrentUser(HttpServletRequest var1);

   String getAuthenticatedUserId(SecurityRequestWrapper var1, ThrottlesRule.UserKeysName var2);

   String getCurrentUserId(SecurityRequestWrapper var1);

   boolean isUserInRole(SecurityRequestWrapper var1, String var2);

   boolean isUserInGroup(SecurityRequestWrapper var1, String var2);

   String getServiceNameForDomain(String var1);

   void handleClientPortalRequest(HttpServletRequest var1, HttpServletResponse var2);

   Object initAccountsAttributes(ActionRule var1);

   public static enum AUTH_TYPE {
      PASSWORD("password"),
      TOKEN("token");

      private String value;

      private AUTH_TYPE(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }
   }
}
