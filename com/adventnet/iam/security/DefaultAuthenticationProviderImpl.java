package com.adventnet.iam.security;

import com.adventnet.iam.IAMUtil;
import com.adventnet.iam.User;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.KeyManagementException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSession;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class DefaultAuthenticationProviderImpl implements Authenticator {
   private static final Logger LOGGER = Logger.getLogger(DefaultAuthenticationProviderImpl.class.getName());
   private static final String OPERATION_NOT_ALLOWED = "Operation Not Allowed";

   @Override
   public void init(FilterConfig filterConfig) throws ServletException {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public void init(SecurityFilterProperties secFilterProps) throws ServletException {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public boolean authenticate(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public void cleanupIAMCredentials(HttpServletRequest request) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public String getRemoteAddr(HttpServletRequest request, String remoteIp) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public String getForwardedHost(HttpServletRequest request) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public boolean isTrustedIP(HttpServletRequest request) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public String GET_IAM_COOKIE(HttpServletRequest request) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public String GET_IAM_STATELESS_COOKIE(HttpServletRequest request) {
      return null;
   }

   @Override
   public String getIAMCookieDomain() {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public String decrypt(String decrypt_label, String parameterValue) throws Exception {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public String sha512Hex(String input) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public String getServicePublicKey(String serviceName) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public String getServicePublicKey(String serviceName, String dcLocation) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public Map<String, String> getRequestComponentBlackListPatterns() {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public long getUserRegisteredTime(String iamTicket) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public long getUserRegisteredTime(String iamTicket, HttpServletRequest request, HttpServletResponse response) {
      return this.getUserRegisteredTime(iamTicket);
   }

   @Override
   public String encrypt(String password, String salt, String algorithm) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public boolean isTrustedDomain(String domain) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public List<String> getAuthCommonConfigurationFiles() {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public String getIAMAppSystemConfigurationValue(String key) {
      throw new UnsupportedOperationException("Operation Not Allowed");
   }

   @Override
   public boolean isValidWebhookRequest(HttpServletRequest request) {
      return false;
   }

   @Override
   public boolean isWebhookAuthHeader(HttpServletRequest request, ActionRule rule, String headerName, String headerValue) {
      if ("authorization".equalsIgnoreCase(headerName) || "Z-Authorization".equalsIgnoreCase(headerName)) {
         String customHeader = rule.getCustomAttribute("customapi-header");
         if (headerValue.contains("zapikey") || headerValue.contains("encapikey") || customHeader != null && headerValue.contains(customHeader)) {
            return true;
         }

         if (rule.isWebhookAccessAllowed() && headerValue.contains("oauthtoken")) {
            return true;
         }
      }

      return false;
   }

   @Override
   public boolean isClientOAuthTrustedDomain(String domain) {
      List<String> clientOAuthTrustedDomainList = this.getClientOAuthTrustedDomains();
      return clientOAuthTrustedDomainList != null && clientOAuthTrustedDomainList.contains(domain);
   }

   @Deprecated
   @Override
   public List<String> getClientOAuthTrustedDomains() {
      return null;
   }

   @Override
   public boolean authenticateViaSecuritySystemSignature(HttpServletRequest request) {
      ActionRule rule = (ActionRule)request.getAttribute("urlrule");
      if (!((SecurityRequestWrapper)request).isProxyRequest()) {
         return rule.checkForSystemAuthentication(request);
      } else {
         LOGGER.log(
            Level.SEVERE,
            "\" scoped-services / dc-system-auth \"  enabled  url cannot be invoked via security proxy ::  the request uri   \"{0}\"",
            request.getRequestURI()
         );
         return false;
      }
   }

   @Override
   public List getDataSpacesForCurrentUser(HttpServletRequest request) {
      return null;
   }

   @Override
   public String getAuthenticatedUserId(SecurityRequestWrapper request, ThrottlesRule.UserKeysName userkeyName) {
      String userId = null;
      switch (userkeyName) {
         case ZUID:
            if (SecurityUtil.isValid(request.getOrgUser())) {
               userId = request.getOrgUser();
            } else if (request.getUserPrincipal() != null) {
               userId = request.getUserPrincipal().getName();
            }
            break;
         case ZOID:
            User user = IAMUtil.getCurrentUser();
            if (user != null && SecurityUtil.isValid(user.getZoid())) {
               userId = user.getZoid();
            }
            break;
         case AUTHTOKEN:
            userId = request.getHeader("Authorization") != null ? request.getHeader("Authorization") : request.getHeader("Z-Authorization");
            if (userId != null) {
               int index = userId.trim().indexOf(32);
               boolean authScheme = index != -1 ? userId.substring(0, index).equalsIgnoreCase("Zoho-authtoken") : false;
               userId = authScheme ? userId.substring(index + 1).trim() : null;
            } else {
               userId = request.getParameter("authtoken") != null ? request.getParameter("authtoken") : request.getParameter("AUTHTOKEN");
            }
            break;
         case OAUTHTOKEN:
            userId = request.getHeader("Authorization") != null ? request.getHeader("Authorization") : request.getHeader("Z-Authorization");
            if (userId != null) {
               int index = userId.trim().indexOf(32);
               boolean authScheme = index != -1 ? userId.substring(0, index).equalsIgnoreCase("Zoho-oauthtoken") : false;
               userId = authScheme ? userId.substring(index + 1).trim() : null;
            }
      }

      return userId;
   }

   @Override
   public String getCurrentUserId(SecurityRequestWrapper request) {
      return (String)request.getAttribute("IAM_ZUID");
   }

   @Override
   public boolean isUserInRole(SecurityRequestWrapper request, String roleName) {
      return request.isUserInRole(roleName);
   }

   @Override
   public boolean isUserInGroup(SecurityRequestWrapper request, String groupName) {
      return false;
   }

   @Override
   public String getServiceNameForDomain(String domain) {
      try {
         URL urlObj = new URL(domain + "/getzsecservicename");
         HttpURLConnection conn = (HttpURLConnection)urlObj.openConnection();
         conn.setConnectTimeout(10000);
         conn.setReadTimeout(10000);
         conn.setRequestMethod("GET");
         conn.setRequestProperty("zsec_iframe_verification_request", "true");
         if (conn instanceof HttpsURLConnection && SecurityFilterProperties.getInstance(SecurityUtil.getCurrentRequest()).isDevelopmentMode()) {
            skipSSLValidation((HttpsURLConnection)conn);
         }

         conn.connect();
         if (conn.getResponseCode() == 200) {
            return SecurityUtil.convertInputStreamAsString(conn.getInputStream(), 100L);
         }
      } catch (Exception var4) {
         LOGGER.log(
            Level.WARNING,
            "Error occurred while getting service name for this domain : {0} in XFrame trusted service verification, Exception : {1} ",
            new Object[]{domain, var4}
         );
      }

      return null;
   }

   private static void skipSSLValidation(HttpsURLConnection conn) throws NoSuchAlgorithmException, KeyManagementException {
      TrustManager[] trustAllCerts = new TrustManager[]{new X509TrustManager() {
         @Override
         public X509Certificate[] getAcceptedIssuers() {
            return null;
         }

         @Override
         public void checkClientTrusted(X509Certificate[] certs, String authType) {
         }

         @Override
         public void checkServerTrusted(X509Certificate[] certs, String authType) {
         }
      }};
      SSLContext sc = SSLContext.getInstance("SSL");
      sc.init(null, trustAllCerts, new SecureRandom());
      conn.setSSLSocketFactory(sc.getSocketFactory());
      conn.setHostnameVerifier(new HostnameVerifier() {
         @Override
         public boolean verify(String urlHostName, SSLSession session) {
            return true;
         }
      });
   }

   @Override
   public void handleClientPortalRequest(HttpServletRequest request, HttpServletResponse response) {
   }

   @Override
   public Object initAccountsAttributes(ActionRule rule) {
      return null;
   }
}
