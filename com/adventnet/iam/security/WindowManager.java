package com.adventnet.iam.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.zoho.waf.agent.ratelimiter.Window;
import com.zoho.waf.agent.ratelimiter.agent.AgentFixedWindow;
import com.zoho.waf.agent.ratelimiter.agent.AgentLiveWindow;
import com.zoho.waf.agent.ratelimiter.agent.AgentRollingWindow;
import com.zoho.waf.agent.ratelimiter.agent.AgentRollingWindowHipLock;
import com.zoho.waf.agent.ratelimiter.agent.AgentRollingWindowProgressiveLock;
import com.zoho.waf.agent.ratelimiter.agent.AgentSlidingWindow;
import com.zoho.waf.util.cache.CacheManager;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class WindowManager {
   private static final Cache<String, List<Window>> APPSERVER_FIXED_THROTTLES_CACHE = CacheManager.createCache("AppserverFixedThrottles", new String[0]);
   private static final Cache<String, List<Window>> APPSERVER_SLIDING_THROTTLES_CACHE = CacheManager.createCache("AppserverSlidingThrottles", new String[0]);
   private static final Cache<String, List<Window>> APPSERVER_ROLLING_THROTTLES_CACHE = CacheManager.createCache("AppserverRollingThrottles", new String[0]);
   private static final Cache<String, List<Window>> APPSERVER_LIVE_THROTTLES_CACHE = CacheManager.createCache("AppserverLiveThrottles", new String[0]);

   public static List<Window> processRequest(String key, ThrottlesRule throttlesRule) {
      ThrottlesRule.Scopes scope = throttlesRule.getScope();
      ThrottlesRule.Windows type = throttlesRule.getWindow();
      List<Window> windows = getCachedWindow(scope, type, key);
      if (windows != null) {
         return windows;
      } else {
         for (ThrottleRule throttleRule : throttlesRule.getThrottleRuleMap().values()) {
            addWindowToCache(scope, type, key, throttleRule);
         }

         return getCachedWindow(scope, type, key);
      }
   }

   private static Window addWindowToCache(Cache<String, List<Window>> cache, String key, Supplier<Window> newWindowFn) {
      List<Window> windows = (List<Window>)cache.get(key, k -> {
         return new ArrayList();
      });
      Window newWindow = newWindowFn.get();
      if (newWindow != null && !windows.contains(newWindow)) {
         windows.add(newWindow);
         return newWindow;
      } else {
         return null;
      }
   }

   private static Window addWindowToCache(ThrottlesRule.Scopes scope, ThrottlesRule.Windows type, String key, ThrottleRule throttleRule) {
      switch (type) {
         case FIXED:
            if (scope == ThrottlesRule.Scopes.APPSERVER) {
               return addWindowToCache(APPSERVER_FIXED_THROTTLES_CACHE, key, () -> {
                  return new AgentFixedWindow(throttleRule.getThreshold(), (int)throttleRule.getDuration());
               });
            }

            return null;
         case SLIDING:
            if (scope == ThrottlesRule.Scopes.APPSERVER) {
               return addWindowToCache(APPSERVER_SLIDING_THROTTLES_CACHE, key, () -> {
                  return new AgentSlidingWindow(throttleRule.getThreshold(), (int)throttleRule.getDuration());
               });
            }

            return null;
         case ROLLING:
            if (scope == ThrottlesRule.Scopes.APPSERVER) {
               RollingWindowThrottleRule rollingThrottleRule = (RollingWindowThrottleRule)throttleRule;
               if (rollingThrottleRule.getLockType() == ThrottleRule.LockType.HIP) {
                  return addWindowToCache(
                     APPSERVER_ROLLING_THROTTLES_CACHE,
                     key,
                     () -> {
                        return new AgentRollingWindowHipLock(
                           rollingThrottleRule.getThreshold(), (int)rollingThrottleRule.getDuration(), (int)rollingThrottleRule.getLockPeriod()
                        );
                     }
                  );
               }

               if (rollingThrottleRule.isProgressiveLockDefined()) {
                  return addWindowToCache(
                     APPSERVER_ROLLING_THROTTLES_CACHE,
                     key,
                     () -> {
                        return new AgentRollingWindowProgressiveLock(
                           rollingThrottleRule.getThreshold(),
                           (int)throttleRule.getDuration(),
                           (int)rollingThrottleRule.getLockPeriod(),
                           (int)rollingThrottleRule.getWatchTime(),
                           rollingThrottleRule.getViolationLimit(),
                           rollingThrottleRule.getLockFactor()
                        );
                     }
                  );
               }

               return addWindowToCache(
                  APPSERVER_ROLLING_THROTTLES_CACHE,
                  key,
                  () -> {
                     return new AgentRollingWindow(
                        rollingThrottleRule.getThreshold(), (int)rollingThrottleRule.getDuration(), (int)rollingThrottleRule.getLockPeriod()
                     );
                  }
               );
            }

            return null;
         case LIVE:
            if (scope == ThrottlesRule.Scopes.APPSERVER) {
               return addWindowToCache(APPSERVER_LIVE_THROTTLES_CACHE, key, () -> {
                  return new AgentLiveWindow(throttleRule.getThreshold());
               });
            }

            return null;
         default:
            return null;
      }
   }

   private static List<Window> getCachedWindow(ThrottlesRule.Scopes scope, ThrottlesRule.Windows type, String key) {
      switch (type) {
         case FIXED:
            if (scope == ThrottlesRule.Scopes.APPSERVER) {
               return (List<Window>)APPSERVER_FIXED_THROTTLES_CACHE.getIfPresent(key);
            }

            return null;
         case SLIDING:
            if (scope == ThrottlesRule.Scopes.APPSERVER) {
               return (List<Window>)APPSERVER_SLIDING_THROTTLES_CACHE.getIfPresent(key);
            }

            return null;
         case ROLLING:
            if (scope == ThrottlesRule.Scopes.APPSERVER) {
               return (List<Window>)APPSERVER_ROLLING_THROTTLES_CACHE.getIfPresent(key);
            }

            return null;
         case LIVE:
            if (scope == ThrottlesRule.Scopes.APPSERVER) {
               return (List<Window>)APPSERVER_LIVE_THROTTLES_CACHE.getIfPresent(key);
            }

            return null;
         default:
            return null;
      }
   }
}
