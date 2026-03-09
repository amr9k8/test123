package com.zoho.waf.api.protection;

import com.zoho.waf.agent.WAFAPITransaction;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.ratelimiter.RollingWindowRateLimitLockInfo;
import com.zoho.waf.agent.ratelimiter.Window;
import com.zoho.waf.agent.ratelimiter.WindowManager;
import com.zoho.waf.agent.ratelimiter.server.ServerLiveWindow;
import com.zoho.waf.agent.ratelimiter.server.ServerRollingWindow;
import com.zoho.waf.agent.ratelimiter.server.ServerScopeWindow;
import com.zoho.waf.api.error.APIParseException;
import com.zoho.waf.api.error.APIValidationErrorCode;
import com.zoho.waf.api.error.APIValidationException;
import com.zoho.waf.api.protection.rateLimitRule.RateLimitRule;
import com.zoho.waf.api.type.HttpAPIDefinition;
import com.zoho.waf.core.rule.RuleException;
import com.zoho.waf.util.NetworkUtil;
import com.zoho.waf.util.WAFCommonUtil;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RateLimitProtectionValidator extends APIProtectionValidator {
   private static final Logger LOGGER = Logger.getLogger(RateLimitProtectionValidator.class.getName());
   private final WAFAgentProxy agentProxy;
   private final RateLimitProtectionRule rateLimitProtectionRule;

   public RateLimitProtectionValidator(WAFAgentProxy agentProxy, RateLimitProtectionRule config, HttpAPIDefinition apiDefinition) {
      super(config, apiDefinition);
      this.agentProxy = agentProxy;
      this.rateLimitProtectionRule = config;
   }

   @Override
   public boolean checkProtection() throws APIValidationException, APIParseException, RuleException {
      String requestRateLimitKey = this.constructRequestThrottleKey(this.apiDefinition, this.rateLimitProtectionRule);
      if (requestRateLimitKey == null) {
         return false;
      } else {
         int rateLimitCreditScore = this.rateLimitProtectionRule.getRateLimitCreditScore();
         long currentRequestArrivalTimeInMillis = System.currentTimeMillis();
         WAFAPITransaction wafapiTransaction = WAFAPITransaction.getInstance();
         wafapiTransaction.setRateLimitCreditScore(rateLimitCreditScore);

         try {
            if (this.rateLimitProtectionRule.getScope() == RateLimitProtectionRule.Scope.APPSERVER) {
               List<Window> windowList = WindowManager.processRequest(requestRateLimitKey, this.rateLimitProtectionRule);
               if (this.rateLimitProtectionRule.isLiveWindow()) {
                  wafapiTransaction.setRateLimitAgentLiveWindowList(windowList);
               }

               for (Window window : windowList) {
                  if (window.preRequest(rateLimitCreditScore, currentRequestArrivalTimeInMillis)) {
                     if (currentRequestArrivalTimeInMillis == window.getLock().getViolatedTimeInMillis()) {
                        window.getLock().logError(currentRequestArrivalTimeInMillis, this.rateLimitProtectionRule.toString());
                     }

                     throw new APIValidationException(APIValidationErrorCode.REQUEST_EXCEEDED_THROTTLE_LIMIT);
                  }
               }
            } else {
               ServerScopeWindow serverScopeWindow = null;
               if (!this.rateLimitProtectionRule.isLiveWindow()) {
                  serverScopeWindow = WindowManager.getServerWindowInstance(requestRateLimitKey, this.rateLimitProtectionRule);
               } else {
                  serverScopeWindow = WindowManager.getServerLiveWindowInstance(
                     this.agentProxy.getWAFApp().getName(), NetworkUtil.getAppServerIP(), requestRateLimitKey, this.rateLimitProtectionRule
                  );
                  wafapiTransaction.setRateLimitServerLiveWindow((ServerLiveWindow)serverScopeWindow);
               }

               if (serverScopeWindow != null && serverScopeWindow.preRequest(rateLimitCreditScore, currentRequestArrivalTimeInMillis)) {
                  if (!(serverScopeWindow instanceof ServerRollingWindow)
                     || ((RollingWindowRateLimitLockInfo)serverScopeWindow.getLock()).getLockType() != RateLimitRule.LockType.HIP) {
                     if (currentRequestArrivalTimeInMillis == serverScopeWindow.getLock().getViolatedTimeInMillis()) {
                        serverScopeWindow.getLock().logError(currentRequestArrivalTimeInMillis, this.rateLimitProtectionRule.toString());
                     }

                     throw new APIValidationException(APIValidationErrorCode.REQUEST_EXCEEDED_THROTTLE_LIMIT);
                  }

                  if (!((ServerRollingWindow)serverScopeWindow)
                     .verifyHip(this.apiDefinition.getParameter("captcha_digest"), this.apiDefinition.getParameter("captcha_text"))) {
                     LOGGER.log(
                        Level.SEVERE,
                        "Invalid Captcha. Rate-limit key: {0}. Request blocked for URI : {1}, Remote Addr : {2}, Referrer: {3}",
                        new Object[]{
                           requestRateLimitKey, this.apiDefinition.getURI(), this.apiDefinition.getRemoteAddr(), this.apiDefinition.getHeader("Referer")
                        }
                     );
                     throw new APIValidationException(APIValidationErrorCode.HIP_REQUIRED);
                  }
               }
            }

            return true;
         } catch (APIValidationException var9) {
            throw var9;
         } catch (Exception var10) {
            LOGGER.log(
               Level.INFO,
               "Ratelimit check has been skipped due to exception. RateLimitProtectionRule: {0}. Error-msg: {1}",
               new Object[]{this.rateLimitProtectionRule, var10}
            );
            return true;
         }
      }
   }

   private String constructRequestThrottleKey(HttpAPIDefinition request, RateLimitProtectionRule rule) {
      StringBuilder requestThrottleKeyBuilder = new StringBuilder();
      if (rule.getScope() == RateLimitProtectionRule.Scope.SERVICE) {
         requestThrottleKeyBuilder.append(this.agentProxy.getWAFApp().getName() + "_" + rule.getWindow().ordinal());
      }

      Map<RateLimitProtectionRule.KeyType, List<String>> throttlesKeyMap = rule.getKeyMap();

      for (RateLimitProtectionRule.KeyType keyType : RateLimitProtectionRule.KeyType.values()) {
         List<String> keyNames = throttlesKeyMap.get(keyType);
         if (keyNames != null) {
            for (String keyName : throttlesKeyMap.get(keyType)) {
               String requestThrottleKey;
               requestThrottleKey = null;
               requestThrottleKeyBuilder.append("_");
               requestThrottleKeyBuilder.append(keyType.getAliasName());
               requestThrottleKeyBuilder.append(".");
               label35:
               switch (keyType) {
                  case PARAM:
                     requestThrottleKey = request.getParameter(keyName);
                     requestThrottleKeyBuilder.append(keyName);
                     requestThrottleKeyBuilder.append("=");
                     break;
                  case HEADER:
                     requestThrottleKey = request.getHeader(keyName);
                     requestThrottleKeyBuilder.append(keyName);
                     requestThrottleKeyBuilder.append("=");
                     break;
                  case URL:
                     RateLimitProtectionRule.URLKeysName urlKeyName = RateLimitProtectionRule.URLKeysName.valueOf(keyName);
                     requestThrottleKeyBuilder.append(urlKeyName.getAliasName());
                     requestThrottleKeyBuilder.append("=");
                     switch (urlKeyName) {
                        case PATH:
                           if (!WAFCommonUtil.isValid(requestThrottleKey)) {
                              requestThrottleKey = this.apiDefinition.getPath();
                           }
                        default:
                           break label35;
                     }
                  case USER:
                     RateLimitProtectionRule.UserKeysName userKeyName = RateLimitProtectionRule.UserKeysName.valueOf(keyName);
                     requestThrottleKeyBuilder.append(userKeyName.getAliasName());
                     requestThrottleKeyBuilder.append("=");
                     switch (userKeyName) {
                        case REMOTEIP:
                           String remoteIp = this.apiDefinition.getRemoteAddr();
                           requestThrottleKey = remoteIp;
                     }
               }

               if (requestThrottleKey == null) {
                  return null;
               }

               requestThrottleKeyBuilder.append(requestThrottleKey);
            }
         }
      }

      return requestThrottleKeyBuilder.toString();
   }
}
