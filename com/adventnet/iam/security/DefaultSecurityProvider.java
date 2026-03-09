package com.adventnet.iam.security;

import com.zoho.security.cache.CacheConfiguration;
import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.w3c.dom.Element;

public class DefaultSecurityProvider implements SecurityProvider {
   @Override
   public void init(SecurityProvider defualtProvider) {
   }

   @Override
   public List<ParameterRule> getDynamicParameterRules(HttpServletRequest request) {
      return null;
   }

   @Override
   public UploadFileRule getDynamicFileRule(HttpServletRequest request, ActionRule actionRule, UploadedFileItem fileItem) {
      return null;
   }

   @Override
   public UploadFileRule getUpdatedFileRule(HttpServletRequest request, UploadFileRule uploadRule) {
      return uploadRule;
   }

   @Override
   public ParameterRule getDynamicInputStreamRule(HttpServletRequest request, ActionRule actionRule) {
      return null;
   }

   @Override
   public String getUserRoleForResource(HttpServletRequest request, HttpServletResponse response, ActionRule rule) {
      return null;
   }

   @Override
   public ActionRule getActionRule(SecurityFilterProperties securityFilterProperties, Element el) {
      return new ActionRule(securityFilterProperties, el);
   }

   @Override
   public void authorize(HttpServletRequest request, HttpServletResponse response, ActionRule rule) {
   }

   @Override
   public boolean isAuthenticationRequired(HttpServletRequest request, ActionRule rule) {
      return rule.isAuthenticationRequired();
   }

   @Override
   public long getMaximumUploadSize(HttpServletRequest request, ActionRule rule) {
      return -1L;
   }

   @Override
   public String getCSRFParameter(HttpServletRequest request, ActionRule rule) {
      return SecurityUtil.isValid(((SecurityRequestWrapper)request).getParameterForValidation(SecurityUtil.getCSRFParamName(request)))
         ? ((SecurityRequestWrapper)request).getParameterForValidation(SecurityUtil.getCSRFParamName(request))
         : this.getCsrfHeaderParamValue(request);
   }

   private String getCsrfHeaderParamValue(HttpServletRequest request) {
      String csrfHeader = ((SecurityRequestWrapper)request).getHeader("X-ZCSRF-TOKEN");
      if (SecurityUtil.isValid(csrfHeader)) {
         String[] csrfSubStrings = csrfHeader.split("=");
         if (csrfSubStrings != null && csrfSubStrings.length == 2) {
            String csrfParamName = csrfSubStrings[0];
            String csrfParamValue = csrfSubStrings[1];
            if (csrfParamName.equals(SecurityUtil.getCSRFParamName(request)) && SecurityUtil.isValid(csrfParamValue)) {
               return csrfParamValue;
            }
         }
      }

      return null;
   }

   @Override
   public String getUploadedFileContent(HttpServletRequest request, String fileName, File uploadedFile) throws Exception {
      return SecurityUtil.getFileAsString(uploadedFile);
   }

   @Override
   public String getCompleteContent(HttpServletRequest request, String paramName, String paramValue) {
      return paramValue;
   }

   @Override
   public long getMaxMultiPartRequestSize(HttpServletRequest request, ActionRule rule) {
      return rule.getMaxRequestSize();
   }

   @Override
   public boolean isTrusted(HttpServletRequest request, String origin, int type) {
      return false;
   }

   @Override
   public String getURLUniqueString(HttpServletRequest request, ActionRule rule) {
      return rule.getUrlUniquePath(SecurityUtil.getRequestPath(request));
   }

   @Override
   public String decrypt(HttpServletRequest request, String paramName, String paramValue, String decryptKeyLabel) throws Exception {
      return null;
   }

   @Override
   public List<CacheConfiguration> getCacheConfigurations() {
      return null;
   }

   @Override
   public String getUserId(SecurityRequestWrapper request, String shardType) {
      return null;
   }

   @Override
   public boolean isDOSControlDisabled(HttpServletRequest request, ActionRule rule) {
      return rule.isDoSControlDisabled();
   }

   @Override
   public boolean isThrottlesRuleUpdated(HttpServletRequest request, ActionRule rule, ThrottlesRule throttlesRule) {
      return false;
   }

   @Override
   public String getCacheUsername(String redisHost) {
      return null;
   }

   @Override
   public String getCachePassword(String redisHost) {
      return null;
   }

   @Override
   public List<ThrottlesRule> getDynamicThrottlesRuleList(HttpServletRequest request, ActionRule rule) {
      return null;
   }

   @Override
   public String getDynamicThrottlesKey(HttpServletRequest request, ActionRule rule, ThrottlesRule throttles, String throttlesName) {
      return null;
   }

   @Override
   public List<ThrottleRule> getDynamicThrottleRuleList(HttpServletRequest request, ActionRule actionRule, ThrottlesRule throttlesRule, String throttlesName) {
      return null;
   }

   @Override
   public List<String> getTrustedDomainList(String host) {
      return null;
   }

   @Override
   public void setCORSResponseHeaders(HttpServletRequest request, HttpServletResponse response, ActionRule rule) {
   }

   @Override
   public void verifyRequest(HttpServletRequest request, ActionRule actionRule) {
   }

   @Override
   public boolean enableXFrameTrustedCheck(HttpServletRequest request) {
      return true;
   }

   @Override
   public String getDynamicRedirectURL(HttpServletRequest request, ActionRule actionRule) {
      return null;
   }

   @Override
   public List<String> getProxyIPList() {
      return null;
   }

   @Override
   public JSONTemplateRule getDynamicJSONTemplateRule(HttpServletRequest request, String paramName, Set<String> keyNames) {
      return null;
   }

   @Override
   public Map<String, List<String>> getParsedParamsFromRequestBody(HttpServletRequest request) {
      return null;
   }

   @Override
   public String getPayloadEncryptionKeyId(HttpServletRequest request, String scope) {
      return "common".equalsIgnoreCase(scope) ? "3ff8ab8e30889ee7851eecad7809fea9" : null;
   }

   @Override
   public boolean isEnabledPayloadEncryption(HttpServletRequest request, String paramName) {
      return SecurityUtil.isPayloadEncryptionHeaderExist(request);
   }

   @Override
   public void handlePayloadEncryptionRequest(HttpServletRequest request) throws Exception {
   }

   @Override
   public String getEncryptionKeyId(HttpServletRequest request, String scope, ZSecConstants.ENCRYPTION_TYPE type) {
      switch (type) {
         case PAYLOAD:
            return this.getPayloadEncryptionKeyId(request, scope);
         case CLIENT:
            return null;
         default:
            return null;
      }
   }
}
