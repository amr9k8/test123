package com.adventnet.iam.security;

import com.zoho.security.cache.CacheConfiguration;
import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.w3c.dom.Element;

public interface SecurityProvider {
   String ZOHO_CSRFTOKEN_HEADER = "X-ZCSRF-TOKEN";

   void init(SecurityProvider var1);

   default Properties getWAFProperties() {
      return null;
   }

   List<ParameterRule> getDynamicParameterRules(HttpServletRequest var1);

   UploadFileRule getDynamicFileRule(HttpServletRequest var1, ActionRule var2, UploadedFileItem var3);

   UploadFileRule getUpdatedFileRule(HttpServletRequest var1, UploadFileRule var2);

   ParameterRule getDynamicInputStreamRule(HttpServletRequest var1, ActionRule var2);

   String getUserRoleForResource(HttpServletRequest var1, HttpServletResponse var2, ActionRule var3);

   ActionRule getActionRule(SecurityFilterProperties var1, Element var2);

   void authorize(HttpServletRequest var1, HttpServletResponse var2, ActionRule var3);

   boolean isAuthenticationRequired(HttpServletRequest var1, ActionRule var2);

   long getMaximumUploadSize(HttpServletRequest var1, ActionRule var2);

   String getCSRFParameter(HttpServletRequest var1, ActionRule var2);

   String getUploadedFileContent(HttpServletRequest var1, String var2, File var3) throws Exception;

   String getCompleteContent(HttpServletRequest var1, String var2, String var3);

   long getMaxMultiPartRequestSize(HttpServletRequest var1, ActionRule var2);

   /** @deprecated */
   String getURLUniqueString(HttpServletRequest var1, ActionRule var2);

   List<CacheConfiguration> getCacheConfigurations();

   String getUserId(SecurityRequestWrapper var1, String var2);

   boolean isThrottlesRuleUpdated(HttpServletRequest var1, ActionRule var2, ThrottlesRule var3);

   String getCacheUsername(String var1);

   String getCachePassword(String var1);

   List<ThrottlesRule> getDynamicThrottlesRuleList(HttpServletRequest var1, ActionRule var2);

   default void setAccessLogCustomFields(SecurityRequestWrapper securityRequestWrapper) {
   }

   boolean isDOSControlDisabled(HttpServletRequest var1, ActionRule var2);

   String getDynamicThrottlesKey(HttpServletRequest var1, ActionRule var2, ThrottlesRule var3, String var4);

   default String getDynamicThrottlesKey(HttpServletRequest request, ActionRule rule, ThrottlesRule throttles, String keyName, ThrottlesRule.KeyType keyType) {
      return null;
   }

   default int getDynamicThrottlesRuleCreditScore(HttpServletRequest request, ThrottlesRule throttlesRule, ActionRule rule) {
      return 1;
   }

   default int getDynamicThrottleCreditScore(HttpServletRequest request, ActionRule rule) {
      return 1;
   }

   List<ThrottleRule> getDynamicThrottleRuleList(HttpServletRequest var1, ActionRule var2, ThrottlesRule var3, String var4);

   boolean isTrusted(HttpServletRequest var1, String var2, int var3);

   String decrypt(HttpServletRequest var1, String var2, String var3, String var4) throws Exception;

   List<String> getTrustedDomainList(String var1);

   List<String> getProxyIPList();

   void setCORSResponseHeaders(HttpServletRequest var1, HttpServletResponse var2, ActionRule var3);

   void verifyRequest(HttpServletRequest var1, ActionRule var2);

   Map<String, List<String>> getParsedParamsFromRequestBody(HttpServletRequest var1);

   boolean enableXFrameTrustedCheck(HttpServletRequest var1);

   String getDynamicRedirectURL(HttpServletRequest var1, ActionRule var2);

   JSONTemplateRule getDynamicJSONTemplateRule(HttpServletRequest var1, String var2, Set<String> var3);

   String getPayloadEncryptionKeyId(HttpServletRequest var1, String var2);

   boolean isEnabledPayloadEncryption(HttpServletRequest var1, String var2);

   void handlePayloadEncryptionRequest(HttpServletRequest var1) throws Exception;

   String getEncryptionKeyId(HttpServletRequest var1, String var2, ZSecConstants.ENCRYPTION_TYPE var3);
}
