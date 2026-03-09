package com.zoho.waf.agent.ratelimiter;

import com.github.benmanes.caffeine.cache.Cache;
import com.zoho.waf.agent.ratelimiter.agent.AgentFixedWindow;
import com.zoho.waf.agent.ratelimiter.agent.AgentLiveWindow;
import com.zoho.waf.agent.ratelimiter.agent.AgentRollingWindow;
import com.zoho.waf.agent.ratelimiter.agent.AgentRollingWindowHipLock;
import com.zoho.waf.agent.ratelimiter.agent.AgentRollingWindowProgressiveLock;
import com.zoho.waf.agent.ratelimiter.agent.AgentSlidingWindow;
import com.zoho.waf.agent.ratelimiter.server.ServerFixedWindow;
import com.zoho.waf.agent.ratelimiter.server.ServerLiveWindow;
import com.zoho.waf.agent.ratelimiter.server.ServerRollingWindow;
import com.zoho.waf.agent.ratelimiter.server.ServerScopeWindow;
import com.zoho.waf.agent.ratelimiter.server.ServerSlidingWindow;
import com.zoho.waf.api.protection.RateLimitProtectionRule;
import com.zoho.waf.api.protection.rateLimitRule.RateLimitRule;
import com.zoho.waf.api.protection.rateLimitRule.RollingWindowRateLimitRule;
import com.zoho.waf.util.cache.CacheManager;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.function.Supplier;

public class WindowManager {
   private static final Cache<String, List<Window>> APPSERVER_FIXED_THROTTLES_CACHE = CacheManager.createCache("AppserverFixedThrottles");
   private static final Cache<String, List<Window>> APPSERVER_SLIDING_THROTTLES_CACHE = CacheManager.createCache("AppserverSlidingThrottles");
   private static final Cache<String, List<Window>> APPSERVER_ROLLING_THROTTLES_CACHE = CacheManager.createCache("AppserverRollingThrottles");
   private static final Cache<String, List<Window>> APPSERVER_LIVE_THROTTLES_CACHE = CacheManager.createCache("AppserverLiveThrottles");
   private static final Cache<String, ServerScopeWindow> SERVICE_FIXED_THROTTLES_CACHE = CacheManager.createCache("ServiceFixedThrottles");
   private static final Cache<String, ServerScopeWindow> SERVICE_SLIDING_THROTTLES_CACHE = CacheManager.createCache("ServiceSlidingThrottles");
   private static final Cache<String, ServerScopeWindow> SERVICE_ROLLING_THROTTLES_CACHE = CacheManager.createCache("ServiceRollingThrottles");
   private static final Cache<String, ServerScopeWindow> SERVICE_LIVE_THROTTLES_CACHE = CacheManager.createCache("ServiceLiveThrottles");

   private static Window addWindowToCache(Cache<String, List<Window>> cache, String key, Supplier<Window> newWindowFn) {
      List<Window> windows = (List<Window>)cache.get(key, k -> {
         return new ArrayList();
      });
      Window newWindow = newWindowFn.get();
      if (newWindow == null) {
         return null;
      } else {
         for (Window window : windows) {
            if (window instanceof TimedWindow && ((TimedWindow)window).getDuration() == ((TimedWindow)newWindow).getDuration()) {
               break;
            }
         }

         windows.add(newWindow);
         return newWindow;
      }
   }

   private static ServerScopeWindow addWindowToCache(Cache<String, ServerScopeWindow> cache, String requestRateLimitKey, ServerScopeWindow serverScopeWindow) throws Exception {
      if (serverScopeWindow != null) {
         cache.put(requestRateLimitKey, serverScopeWindow);
         return serverScopeWindow;
      } else {
         return null;
      }
   }

   public static List<Window> processRequest(String requestRateLimitKey, RateLimitProtectionRule rateLimitProtectionRule) {
      RateLimitProtectionRule.Scope scope = rateLimitProtectionRule.getScope();
      RateLimitProtectionRule.WindowType type = rateLimitProtectionRule.getWindow();
      TreeMap<Integer, RateLimitRule> rateLimitRuleMap = rateLimitProtectionRule.getRateLimitRuleMap();
      List<Window> windows = getCachedAgentWindow(scope, type, requestRateLimitKey);
      if (windows != null && !windows.isEmpty()) {
         return windows;
      } else {
         for (RateLimitRule rateLimitRule : rateLimitRuleMap.values()) {
            addWindowToCache(scope, type, requestRateLimitKey, rateLimitRule);
         }

         return getCachedAgentWindow(scope, type, requestRateLimitKey);
      }
   }

   public static ServerScopeWindow getServerWindowInstance(String requestRateLimitKey, RateLimitProtectionRule rateLimitProtectionRule) throws Exception {
      ServerScopeWindow serverScopeWindow = getCachedServerWindow(requestRateLimitKey, rateLimitProtectionRule);
      return serverScopeWindow == null ? addWindowToCache(requestRateLimitKey, rateLimitProtectionRule) : serverScopeWindow;
   }

   public static ServerScopeWindow getServerLiveWindowInstance(
      String serviceID, String appServerID, String requestRateLimitKey, RateLimitProtectionRule rateLimitProtectionRule
   ) throws Exception {
      ServerScopeWindow serverScopeWindow = getCachedServerWindow(requestRateLimitKey, rateLimitProtectionRule);
      return serverScopeWindow == null
         ? addWindowToCache(
            SERVICE_LIVE_THROTTLES_CACHE, requestRateLimitKey, new ServerLiveWindow(serviceID, appServerID, requestRateLimitKey, rateLimitProtectionRule)
         )
         : serverScopeWindow;
   }

   private static Window addWindowToCache(RateLimitProtectionRule.Scope scope, RateLimitProtectionRule.WindowType type, String key, RateLimitRule rateLimitRule) {
      switch (type) {
         case FIXED:
            return addWindowToCache(APPSERVER_FIXED_THROTTLES_CACHE, key, () -> {
               return new AgentFixedWindow(rateLimitRule);
            });
         case SLIDING:
            return addWindowToCache(APPSERVER_SLIDING_THROTTLES_CACHE, key, () -> {
               return new AgentSlidingWindow(rateLimitRule);
            });
         case ROLLING:
            RollingWindowRateLimitRule rollingWindowRateLimitRule = (RollingWindowRateLimitRule)rateLimitRule;
            if (rollingWindowRateLimitRule.getLockType() == RateLimitRule.LockType.HIP) {
               return addWindowToCache(APPSERVER_ROLLING_THROTTLES_CACHE, key, () -> {
                  return new AgentRollingWindowHipLock(rollingWindowRateLimitRule);
               });
            } else {
               if (rollingWindowRateLimitRule.getWatchTime() != -1) {
                  return addWindowToCache(APPSERVER_ROLLING_THROTTLES_CACHE, key, () -> {
                     return new AgentRollingWindowProgressiveLock(rollingWindowRateLimitRule);
                  });
               }

               return addWindowToCache(APPSERVER_ROLLING_THROTTLES_CACHE, key, () -> {
                  return new AgentRollingWindow(rollingWindowRateLimitRule);
               });
            }
         case LIVE:
            return addWindowToCache(APPSERVER_LIVE_THROTTLES_CACHE, key, () -> {
               return new AgentLiveWindow(rateLimitRule);
            });
         default:
            return null;
      }
   }

   private static List<Window> getCachedAgentWindow(RateLimitProtectionRule.Scope scope, RateLimitProtectionRule.WindowType type, String key) {
      switch (type) {
         case FIXED:
            return (List<Window>)APPSERVER_FIXED_THROTTLES_CACHE.getIfPresent(key);
         case SLIDING:
            return (List<Window>)APPSERVER_SLIDING_THROTTLES_CACHE.getIfPresent(key);
         case ROLLING:
            return (List<Window>)APPSERVER_ROLLING_THROTTLES_CACHE.getIfPresent(key);
         case LIVE:
            return (List<Window>)APPSERVER_LIVE_THROTTLES_CACHE.getIfPresent(key);
         default:
            return null;
      }
   }

   private static ServerScopeWindow addWindowToCache(String requestRateLimitKey, RateLimitProtectionRule rateLimitProtectionRule) throws Exception {
      switch (rateLimitProtectionRule.getWindow()) {
         case FIXED:
            return addWindowToCache(SERVICE_FIXED_THROTTLES_CACHE, requestRateLimitKey, new ServerFixedWindow(requestRateLimitKey, rateLimitProtectionRule));
         case SLIDING:
            return addWindowToCache(SERVICE_SLIDING_THROTTLES_CACHE, requestRateLimitKey, new ServerSlidingWindow(requestRateLimitKey, rateLimitProtectionRule));
         case ROLLING:
            return addWindowToCache(SERVICE_ROLLING_THROTTLES_CACHE, requestRateLimitKey, new ServerRollingWindow(requestRateLimitKey, rateLimitProtectionRule));
         default:
            return null;
      }
   }

   private static ServerScopeWindow getCachedServerWindow(String key, RateLimitProtectionRule rateLimitProtectionRule) {
      switch (rateLimitProtectionRule.getWindow()) {
         case FIXED:
            return (ServerScopeWindow)SERVICE_FIXED_THROTTLES_CACHE.getIfPresent(key);
         case SLIDING:
            return (ServerScopeWindow)SERVICE_SLIDING_THROTTLES_CACHE.getIfPresent(key);
         case ROLLING:
            return (ServerScopeWindow)SERVICE_ROLLING_THROTTLES_CACHE.getIfPresent(key);
         case LIVE:
            return (ServerScopeWindow)SERVICE_LIVE_THROTTLES_CACHE.getIfPresent(key);
         default:
            return null;
      }
   }
}
