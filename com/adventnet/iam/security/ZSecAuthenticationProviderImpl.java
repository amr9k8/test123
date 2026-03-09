package com.adventnet.iam.security;

import com.zoho.security.util.HashUtil;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

public class ZSecAuthenticationProviderImpl extends DefaultAuthenticationProviderImpl {
   private static final long USER_REGISTERD_TIME = 1523015887877L;
   private static final Logger LOGGER = Logger.getLogger(ZSecAuthenticationProviderImpl.class.getName());

   @Override
   public void init(FilterConfig filterConfig) throws ServletException {
   }

   @Override
   public final void init(SecurityFilterProperties secFilterProps) throws ServletException {
   }

   @Override
   public boolean authenticate(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      if (this.isAuthenticated(request, response)) {
         return true;
      } else {
         throw new IAMSecurityException("AUTHENTICATION_FAILED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"));
      }
   }

   public boolean isAuthenticated(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
      return false;
   }

   @Override
   public void cleanupIAMCredentials(HttpServletRequest request) {
   }

   @Override
   public String getRemoteAddr(HttpServletRequest request, String remoteIp) {
      return remoteIp;
   }

   @Override
   public boolean isTrustedIP(HttpServletRequest request) {
      return SecurityFilterProperties.isTrustedIP(request.getRemoteAddr());
   }

   @Override
   public String GET_IAM_COOKIE(HttpServletRequest request) {
      return SecurityUtil.getCookie(request, this.getSessionCookieName(request));
   }

   public String getSessionCookieName(HttpServletRequest request) {
      return "JSESSIONID";
   }

   @Override
   public String getIAMCookieDomain() {
      return null;
   }

   @Override
   public final String decrypt(String decrypt_label, String parameterValue) throws Exception {
      return null;
   }

   @Override
   public String sha512Hex(String input) {
      return HashUtil.SHA512(input);
   }

   @Override
   public String getServicePublicKey(String serviceName) {
      return null;
   }

   @Override
   public String getServicePublicKey(String serviceName, String dcLocation) {
      return null;
   }

   @Override
   public final Map<String, String> getRequestComponentBlackListPatterns() {
      return null;
   }

   @Override
   public long getUserRegisteredTime(String iamTicket) {
      return 1523015887877L;
   }

   @Override
   public final String encrypt(String password, String salt, String algorithm) {
      return HashUtil.hash(password, salt, algorithm);
   }

   @Override
   public boolean isTrustedDomain(String domain) {
      return false;
   }

   @Override
   public boolean isClientOAuthTrustedDomain(String domain) {
      return false;
   }

   @Override
   public List<String> getAuthCommonConfigurationFiles() {
      return new ArrayList<>();
   }

   @Override
   public final String getIAMAppSystemConfigurationValue(String key) {
      return "";
   }

   @Override
   public final boolean isValidWebhookRequest(HttpServletRequest request) {
      return false;
   }

   @Deprecated
   @Override
   public List<String> getClientOAuthTrustedDomains() {
      return null;
   }

   @Override
   public final boolean authenticateViaSecuritySystemSignature(HttpServletRequest request) {
      return false;
   }

   @Override
   public List getDataSpacesForCurrentUser(HttpServletRequest request) {
      return null;
   }

   @Override
   public String getAuthenticatedUserId(SecurityRequestWrapper request, ThrottlesRule.UserKeysName userkeyName) {
      return null;
   }

   @Override
   public String getServiceNameForDomain(String domain) {
      return "";
   }
}
