package com.adventnet.iam.security;

import com.zoho.security.ProxyInfo;
import com.zoho.security.cache.CacheConfiguration;
import com.zoho.security.cache.CacheConstants;
import com.zoho.security.cache.RedisCacheAPI;
import com.zoho.security.dos.Util;
import com.zoho.security.eventfw.ExecutionTimer;
import com.zoho.security.eventfw.pojos.log.ZSEC_PERFORMANCE_ANOMALY;
import com.zoho.security.scheduler.LiveWindowCleaner;
import com.zoho.waf.agent.ratelimiter.Window;
import com.zoho.waf.agent.ratelimiter.agent.AgentRollingWindowHipLock;
import com.zoho.waf.util.containers.Tuple;
import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public class DoSController {
   static final Logger LOGGER = Logger.getLogger(DoSController.class.getName());
   static final ThreadLocal<List<AccessInfo>> URL_ACCESSINFO_LIST = new ThreadLocal<>();
   static final ThreadLocal<AgentLiveWindowListThreadLocal> LIVE_WINDOW_LIST_THREAD_LOCAL = new ThreadLocal<>();
   static final ThreadLocal<Map<ThrottlesRule.Windows, List<ThrottlesRule>>> DYNAMIC_THROTTLES_RULE_MAP = new ThreadLocal<>();
   static final ThrottlesRule.Windows[] FRS_WINDOWS = new ThrottlesRule.Windows[]{
      ThrottlesRule.Windows.FIXED, ThrottlesRule.Windows.ROLLING, ThrottlesRule.Windows.SLIDING
   };
   static final ThrottlesRule.Windows[] LIVE_WINDOW = new ThrottlesRule.Windows[]{ThrottlesRule.Windows.LIVE};
   private static String host_local_address = null;
   private static boolean liveWindowThrottlesInitialized;
   private static boolean liveWindowCleanerTaskSchedulingCheckCompleted;

   public static String PRINT(Queue<Long> value) {
      String vv = "";

      for (long v : value) {
         vv = vv + " " + v;
      }

      return vv;
   }

   private static boolean hasDosCookie(HttpServletRequest request, String name) {
      Cookie[] cookies = request.getCookies();
      if (cookies != null) {
         for (Cookie cookie : cookies) {
            if (cookie.getName().equals(name)) {
               return true;
            }
         }
      }

      return false;
   }

   public static void setDosCookie(HttpServletRequest request, HttpServletResponse response) {
      if (request.getAttribute("dos-cookie") != null) {
         Cookie cookie = (Cookie)request.getAttribute("dos-cookie");
         cookie.setSecure(true);
         cookie.setHttpOnly(true);
         response.addCookie(cookie);
      }
   }

   private static void addDosCookie(
      HttpServletRequest request, HttpServletResponse response, String name, String value, String path, int remember, boolean secure
   ) {
      response.setHeader("P3P", "CP=\"CAO PSA OUR\"");
      String domain = null;
      if (SecurityFilterProperties.getInstance(request).isAuthenticationProviderConfigured()) {
         domain = SecurityFilterProperties.getInstance(request).getAuthenticationProvider().getIAMCookieDomain();
      }

      HttpCookie c = new HttpCookie(name, value);
      LOGGER.log(Level.FINE, "Domian : {0} Name : {1} Value : {2}  Secure : {3}", new Object[]{domain, name, value, secure});
      if (remember != -1) {
         c.setMaxAge(remember);
      }

      if (domain != null) {
         c.setDomain(domain);
      }

      c.setPath(path);
      c.setSecure(secure);
      response.addHeader("Set-Cookie", c.generateCookie());
      request.setAttribute("dos-cookie", c);
   }

   public static void controlDoS(HttpServletRequest request, HttpServletResponse response, ActionRule actionRule) throws IAMSecurityException {
      ExecutionTimer dosTimer = ExecutionTimer.startInstance();
      SecurityFilterProperties securityFilterProperties = SecurityFilterProperties.getInstance(request);
      if (actionRule.isThrottlingEnabled() && !securityFilterProperties.getSecurityProvider().isDOSControlDisabled(request, actionRule)) {
         long currentRequestArrivalTimeInMillis = System.currentTimeMillis();

         try {
            doThrottle((SecurityRequestWrapper)request, response, actionRule, currentRequestArrivalTimeInMillis);
            ZSEC_PERFORMANCE_ANOMALY.pushControlDos(request.getRequestURI(), dosTimer);
         } catch (IAMSecurityException var16) {
            ZSEC_PERFORMANCE_ANOMALY.pushControlDos(request.getRequestURI(), dosTimer);
            throw var16;
         } finally {
            List<AccessInfo> accessInfos = getAccessInfoListFromThreadLocal();
            if (actionRule.isAPI() && securityFilterProperties.isSetAPIRateLimitResponseHeader() && accessInfos != null) {
               addAPIRateLimitResponseHeader(request, response, securityFilterProperties, actionRule, accessInfos, currentRequestArrivalTimeInMillis);
            }

            long totalTime = System.currentTimeMillis() - currentRequestArrivalTimeInMillis;
            if (totalTime > 5000L) {
               LOGGER.log(Level.INFO, "Time taken for URL throttling is {0} ms.", new Object[]{totalTime});
            }
         }
      } else {
         ZSEC_PERFORMANCE_ANOMALY.pushControlDos(request.getRequestURI(), dosTimer);
      }
   }

   private static String getHostLocalAddress() {
      if (host_local_address == null) {
         try {
            host_local_address = InetAddress.getLocalHost().getHostAddress();
         } catch (UnknownHostException var1) {
            LOGGER.log(Level.SEVERE, "Exception occurred while getting localhost address. Exception: {0}", new Object[]{var1.getMessage()});
         }
      }

      return host_local_address;
   }

   protected static void initLiveWindowThrottles(SecurityFilterProperties filterProperties) {
      List<CacheConfiguration> cacheConfigurations = filterProperties.getCacheConfigurationList(CacheConstants.PoolNames.LIVE.name());
      if (SecurityUtil.isValidList(cacheConfigurations)) {
         if (!liveWindowThrottlesInitialized) {
            initLiveWindowThrottles(cacheConfigurations);
         }

         if (!liveWindowCleanerTaskSchedulingCheckCompleted) {
            scheduleLiveWindowCleaner(filterProperties.isStartLiveWindowCleanerScheduler(), cacheConfigurations);
         }
      }
   }

   private static void initLiveWindowThrottles(List<CacheConfiguration> cacheConfigurations) {
      try {
         LiveWindowCleaner.init(SecurityFilterProperties.getServiceName(), getHostLocalAddress(), cacheConfigurations);
      } catch (Exception var2) {
         LOGGER.log(Level.WARNING, "Exception occurred while initializing LiveWindowThrottles. Exception: {0}", new Object[]{var2.getMessage()});
         return;
      }

      liveWindowThrottlesInitialized = true;
   }

   private static void scheduleLiveWindowCleaner(boolean isStartLiveWindowCleanerScheduler, List<CacheConfiguration> cacheConfigurations) {
      if (isStartLiveWindowCleanerScheduler) {
         try {
            CacheConfiguration firstCacheConfiguration = cacheConfigurations.get(0);
            long status = RedisCacheAPI.putDataIntoMapIfNotExists(
               "LW_CSM", SecurityFilterProperties.getServiceName(), getHostLocalAddress(), firstCacheConfiguration
            );
            if (status == 1L
               || getHostLocalAddress().equals(RedisCacheAPI.getDataFromMap("LW_CSM", SecurityFilterProperties.getServiceName(), firstCacheConfiguration))) {
               long period = Util.TimeUnitInMillis.ONE_HOUR.getTime();
               long delay = Util.getFloorHours(Calendar.getInstance()).getTime() + period - System.currentTimeMillis();
               LiveWindowCleaner.schedule(delay, period, SecurityFilterProperties.getServiceName(), cacheConfigurations);
            }
         } catch (Exception var9) {
            LOGGER.log(Level.WARNING, "Exception occurred while scheduling LiveWindowCleaner timertask. Exception: {0}", new Object[]{var9.getMessage()});
            return;
         }
      }

      liveWindowCleanerTaskSchedulingCheckCompleted = true;
   }

   static void cleanLiveWindowCount(SecurityRequestWrapper sReqWrapper, SecurityResponseWrapper sResWrapper) throws IOException {
      String appHostIp = sReqWrapper.getParameter("app-host-ip");
      List<CacheConfiguration> cacheConfigurations = SecurityFilterProperties.getInstance(sReqWrapper)
         .getCacheConfigurationList(CacheConstants.PoolNames.LIVE.name());
      if (cacheConfigurations == null) {
         LOGGER.log(Level.INFO, "CacheConfiguration is null");
      } else {
         try {
            long cleanedLiveWindowCount = LiveWindowCleaner.cleanAppServerLiveWindowCountFromAllCache(
               SecurityFilterProperties.getServiceName(), appHostIp, cacheConfigurations
            );
            RedisCacheAPI.removeDataFromSet("LW_SAHS_" + SecurityFilterProperties.getServiceName(), new String[]{appHostIp}, cacheConfigurations.get(0));
            LOGGER.log(Level.INFO, "AppHostIp: {0}, CleanedLiveWindowCount: {1}", new Object[]{appHostIp, cleanedLiveWindowCount});
         } catch (Exception var6) {
            LOGGER.log(
               Level.WARNING,
               "Exception occurred while cleaning the live window count, Exception: {0}, AppHostIp: {1}",
               new Object[]{var6.getMessage(), appHostIp}
            );
            sResWrapper.getWriter().write("FAILED");
            return;
         }
      }

      sResWrapper.getWriter().write("SUCCESS");
   }

   public static void doLiveThrottle(HttpServletRequest request, boolean isRequestEnter) {
      SecurityFilterProperties filterProperties = SecurityFilterProperties.getInstance(request);
      ExecutionTimer lthrottleTimer = ExecutionTimer.startInstance();
      ActionRule actionRule = (ActionRule)request.getAttribute(SecurityRequestWrapper.ZsecAttributes.urlrule.name());
      if (isRequestEnter) {
         if (!liveWindowThrottlesInitialized || !liveWindowCleanerTaskSchedulingCheckCompleted) {
            initLiveWindowThrottles(SecurityFilterProperties.getInstance(request));
         }

         Map<String, ThrottlesRule> throttlesKeyVsRuleMap = getRequestThrottlesMapByWindow(request, LIVE_WINDOW);
         if (throttlesKeyVsRuleMap.isEmpty() || filterProperties.getSecurityProvider().isDOSControlDisabled(request, actionRule)) {
            ZSEC_PERFORMANCE_ANOMALY.pushLiveThrottle(request.getRequestURI(), lthrottleTimer);
            return;
         }

         ((SecurityRequestWrapper)request).setThrottledFlagAsTrue();

         for (Entry<String, ThrottlesRule> entry : throttlesKeyVsRuleMap.entrySet()) {
            String reqThrottlesKey = entry.getKey();
            ThrottlesRule throttlesRule = entry.getValue();
            LiveWindowThrottleRule liveWindowThrottleRule = (LiveWindowThrottleRule)throttlesRule.getThrottleRuleMap().get(0L);
            CacheConfiguration cacheConfiguration = null;
            AccessInfo accessInfo = null;
            AccessInfoLock accessInfoLock = null;
            int throttleCreditScore = getThrottleCreditScore(request, actionRule, throttlesRule, filterProperties.getSecurityProvider());
            if (throttlesRule.getScope() == ThrottlesRule.Scopes.APPSERVER) {
               if (filterProperties.enableNewThrottle()) {
                  List<Window> windows = WindowManager.processRequest(reqThrottlesKey, throttlesRule);

                  for (Window window : windows) {
                     if (window != null && window.preRequest(throttleCreditScore, System.currentTimeMillis())) {
                        throw new IAMSecurityException(
                           "URL_LIVE_THROTTLES_LIMIT_EXCEEDED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer")
                        );
                     }
                  }

                  addLiveWindowsToThreadLocal(windows, throttleCreditScore);
                  continue;
               }

               accessInfo = AccessInfo.getAppServerScopeLiveWindowInstance(reqThrottlesKey, throttlesRule);
               accessInfoLock = accessInfo.tryLock(throttleCreditScore);
            } else {
               cacheConfiguration = getCacheConfiguration(throttlesRule);

               try {
                  accessInfo = AccessInfo.getServiceScopeLiveWindowInstance(
                     SecurityFilterProperties.getServiceName(), getHostLocalAddress(), reqThrottlesKey, throttlesRule, cacheConfiguration
                  );
                  accessInfoLock = accessInfo.tryLock(throttleCreditScore);
               } catch (Exception var19) {
                  LOGGER.log(
                     Level.SEVERE,
                     "The throttles check is skipped due to the Exception. CacheConfiguration: {0}, ThrottlesRule: {1}",
                     new Object[]{((DbCacheAccessInfo)accessInfo).getCacheConfiguration(), accessInfo.getThrottlesRule()}
                  );
                  if (filterProperties.isBlockRequestOnDosCacheException()) {
                     throw var19;
                  }
                  continue;
               }
            }

            addAccessInfoToThreadLocal(accessInfo);
            if (accessInfoLock != null) {
               ZSEC_PERFORMANCE_ANOMALY.pushLiveThrottle(request.getRequestURI(), lthrottleTimer);
               LOGGER.log(
                  Level.SEVERE,
                  "The request is locked for throttle rule violation. ThrottlesRule:: {0}, ViolatedThrottleRule:: {1}",
                  new Object[]{throttlesRule, liveWindowThrottleRule}
               );
               throw new IAMSecurityException(
                  "URL_LIVE_THROTTLES_LIMIT_EXCEEDED",
                  request.getRequestURI(),
                  request.getRemoteAddr(),
                  request.getHeader("Referer"),
                  accessInfo,
                  accessInfo.getLock()
               );
            }
         }
      } else {
         List<AccessInfo> accessInfos = getAccessInfoListFromThreadLocal();
         AgentLiveWindowListThreadLocal liveWindowThreadLocal = getLiveWindowListFromThreadLocal();
         if (filterProperties.enableNewThrottle() && liveWindowThreadLocal != null) {
            List<Window> liveWindowList = liveWindowThreadLocal.getWindowList();
            int throttleCreditScorex = liveWindowThreadLocal.getThrottleCreditScore();

            for (Window liveWindow : liveWindowList) {
               if (liveWindow != null) {
                  liveWindow.postRequest(throttleCreditScorex);
               }
            }
         }

         if ((filterProperties.enableNewThrottle() ? liveWindowThreadLocal == null : accessInfos == null)
            || filterProperties.getSecurityProvider().isDOSControlDisabled(request, actionRule)) {
            ZSEC_PERFORMANCE_ANOMALY.pushLiveThrottle(request.getRequestURI(), lthrottleTimer);
            return;
         }

         if (accessInfos != null) {
            for (AccessInfo accessInfox : accessInfos) {
               if (accessInfox.getThrottlesWindow() == ThrottlesRule.Windows.LIVE) {
                  if (accessInfox.getThrottlesRule().getScope() == ThrottlesRule.Scopes.APPSERVER) {
                     ((LiveAccessInfo)accessInfox).accessExit();
                  } else {
                     try {
                        ((DbCacheLiveAccessInfo)accessInfox).accessExit();
                     } catch (Exception var18) {
                        LOGGER.log(
                           Level.SEVERE,
                           "The throttles check is skipped due to the exception. CacheConfiguration: {0}, ThrottlesRule: {1}",
                           new Object[]{((DbCacheAccessInfo)accessInfox).getCacheConfiguration(), accessInfox.getThrottlesRule()}
                        );
                        if (filterProperties.isBlockRequestOnDosCacheException()) {
                           throw var18;
                        }
                     }
                  }
               }
            }
         }
      }

      ZSEC_PERFORMANCE_ANOMALY.pushLiveThrottle(request.getRequestURI(), lthrottleTimer);
   }

   public static void putLiveWindowThrottlesKey(HttpServletRequest request, String throttlesKey, CacheConfiguration cacheConfiguration) {
      Object mapObj = request.getAttribute(SecurityRequestWrapper.ZsecAttributes.live_window_throttles_key_map.name());
      Map<String, CacheConfiguration> throttlesKeyVsCacheConfigurationMap = null;
      if (mapObj == null) {
         throttlesKeyVsCacheConfigurationMap = new HashMap<>();
         request.setAttribute(SecurityRequestWrapper.ZsecAttributes.live_window_throttles_key_map.name(), throttlesKeyVsCacheConfigurationMap);
      } else {
         throttlesKeyVsCacheConfigurationMap = (Map<String, CacheConfiguration>)mapObj;
      }

      throttlesKeyVsCacheConfigurationMap.put(throttlesKey, cacheConfiguration);
   }

   private static void doThrottle(HttpServletRequest request, HttpServletResponse response, ActionRule actionRule, long currentRequestArrivalTimeInMillis) throws IAMSecurityException {
      Map<String, ThrottlesRule> requestThrottlesKeyVsRuleMap = getRequestThrottlesMapByWindow(request, FRS_WINDOWS);
      if (!requestThrottlesKeyVsRuleMap.isEmpty()) {
         ((SecurityRequestWrapper)request).setThrottledFlagAsTrue();
         SecurityFilterProperties filterProperties = SecurityFilterProperties.getInstance(request);

         for (Entry<String, ThrottlesRule> entry : requestThrottlesKeyVsRuleMap.entrySet()) {
            String requestThrottlesKey = entry.getKey();
            ThrottlesRule throttlesRule = entry.getValue();
            ThrottlesRule.Windows throttlesRuleWindow = throttlesRule.getWindow();
            AccessInfo accessInfo = null;
            if (throttlesRule.getScope() == ThrottlesRule.Scopes.APPSERVER) {
               if (filterProperties.enableNewThrottle()) {
                  int throttleCreditScore = getThrottleCreditScore(request, actionRule, throttlesRule, filterProperties.getSecurityProvider());

                  for (Window window : WindowManager.processRequest(requestThrottlesKey, throttlesRule)) {
                     if (window.preRequest(throttleCreditScore, currentRequestArrivalTimeInMillis)) {
                        switch (throttlesRuleWindow) {
                           case FIXED:
                              throw new IAMSecurityException(
                                 "URL_FIXED_THROTTLES_LIMIT_EXCEEDED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer")
                              );
                           case ROLLING:
                              if (!(window instanceof AgentRollingWindowHipLock)) {
                                 throw new IAMSecurityException(
                                    "URL_ROLLING_THROTTLES_LIMIT_EXCEEDED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer")
                                 );
                              }

                              if (!window.verifyHip(
                                 ((SecurityRequestWrapper)request).getParameterForValidation(((AgentRollingWindowHipLock)window).getHipDigest())
                              )) {
                                 throw new IAMSecurityException(
                                    "HIP_REQUIRED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), window
                                 );
                              }
                              break;
                           case SLIDING:
                              throw new IAMSecurityException(
                                 "URL_THROTTLES_LIMIT_EXCEEDED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer")
                              );
                        }
                     }
                  }
                  continue;
               }

               accessInfo = AccessInfo.getAppServerScopeInstance(requestThrottlesKey, throttlesRule);
               scheduleAccessInfoExpiry(request);
            } else {
               accessInfo = AccessInfo.getServiceScopeInstance(requestThrottlesKey, throttlesRule, getCacheConfiguration(throttlesRule));
               if (throttlesRule.getWindow() == ThrottlesRule.Windows.FIXED) {
                  scheduleAccessInfoExpiry(request);
                  setRedisUpdateConfigurations(filterProperties, (DbCacheFixedAccessInfo)accessInfo);
               }
            }

            addAccessInfoToThreadLocal(accessInfo);
            AccessInfoLock cacheLock = null;

            try {
               AccessInfoLock lock = null;
               if (isEnabledLockInfoCache(request, throttlesRule)) {
                  cacheLock = LockInfoExpiryHandler.LOCKINFO_CACHE.get(requestThrottlesKey);
                  if (cacheLock != null) {
                     boolean isUnderLockControl = false;
                     if (throttlesRuleWindow == ThrottlesRule.Windows.SLIDING) {
                        isUnderLockControl = ((SlidingWindowAccessInfoLock)cacheLock).getViolatedTimeFrame().isTimeInRange(System.currentTimeMillis());
                     }

                     if (!isUnderLockControl) {
                        LockInfoExpiryHandler.LOCKINFO_CACHE.remove(requestThrottlesKey);
                     } else {
                        cacheLock.cacheHitsAfterViolation++;
                        if (throttlesRuleWindow == ThrottlesRule.Windows.SLIDING) {
                           SlidingWindowAccessInfoLock slCacheLock = (SlidingWindowAccessInfoLock)cacheLock;
                           double scaleFactorLockInfoBlock = throttlesRule.getScaleFactorLockInfoCache() > 0.0
                              ? throttlesRule.getScaleFactorLockInfoCache()
                              : filterProperties.getScaleFactorLockInfoBlock();
                           if (slCacheLock.getViolatedTimeFrame().getAccessCount() + scaleFactorLockInfoBlock * slCacheLock.cacheHitsAfterViolation
                              > slCacheLock.getViolatedThrottle().getThreshold()) {
                              lock = cacheLock;
                           }
                        }
                     }
                  }
               }

               if (lock == null) {
                  lock = accessInfo.getLock();
               }

               if (lock != null) {
                  if (filterProperties.getSecurityProvider().isThrottlesRuleUpdated(request, actionRule, throttlesRule)) {
                     accessInfo.unLock();
                     LOGGER.log(Level.INFO, "Release AccessInfo Lock and updating ThrottlesRule: {0}", new Object[]{accessInfo.getThrottlesRule()});
                     if (cacheLock != null) {
                        LockInfoExpiryHandler.LOCKINFO_CACHE.remove(requestThrottlesKey);
                     }
                  } else {
                     throwError(request, response, currentRequestArrivalTimeInMillis, accessInfo, lock, actionRule);
                  }
               }
            } catch (IAMSecurityException var21) {
               throw var21;
            } catch (Exception var22) {
               if (accessInfo instanceof DbCacheAccessInfo) {
                  LOGGER.log(
                     Level.SEVERE,
                     "The throttles check is skipped due to the exception. CacheConfiguration: {0}, ThrottlesRule: {1}",
                     new Object[]{((DbCacheAccessInfo)accessInfo).getCacheConfiguration(), accessInfo.getThrottlesRule()}
                  );
                  ((DbCacheAccessInfo)accessInfo).setCacheException(var22);
               }

               if (filterProperties.isBlockRequestOnDosCacheException()) {
                  throw var22;
               }
            }
         }

         if (getAccessInfoListFromThreadLocal() != null) {
            for (AccessInfo accessInfo : getAccessInfoListFromThreadLocal()) {
               try {
                  ThrottlesRule throttlesRule = accessInfo.getThrottlesRule();
                  ThrottlesRule.Windows throttlesRuleWindow = throttlesRule.getWindow();
                  int throttleCreditScore = getThrottleCreditScore(request, actionRule, throttlesRule, filterProperties.getSecurityProvider());
                  AccessInfoLock lockx = accessInfo.tryLock(currentRequestArrivalTimeInMillis, throttleCreditScore);
                  if (lockx != null) {
                     if (isEnabledLockInfoCache(request, throttlesRule) && LockInfoExpiryHandler.LOCKINFO_CACHE.get(accessInfo.actualThrottlesKey) == null) {
                        updateLockInfoInCache(accessInfo, request, lockx);
                     }

                     throwError(request, response, currentRequestArrivalTimeInMillis, accessInfo, lockx, actionRule);
                  }
               } catch (IAMSecurityException var19) {
                  throw var19;
               } catch (Exception var20) {
                  if (accessInfo instanceof DbCacheAccessInfo) {
                     LOGGER.log(
                        Level.SEVERE,
                        "The throttles check is skipped due to the exception. CacheConfiguration: {0}, ThrottlesRule: {1}",
                        new Object[]{((DbCacheAccessInfo)accessInfo).getCacheConfiguration(), accessInfo.getThrottlesRule()}
                     );
                     ((DbCacheAccessInfo)accessInfo).setCacheException(var20);
                  }

                  if (filterProperties.isBlockRequestOnDosCacheException()) {
                     throw var20;
                  }
               }
            }
         }
      }
   }

   private static void updateLockInfoInCache(AccessInfo accessInfo, HttpServletRequest request, AccessInfoLock lock) {
      LockInfoExpiryHandler.LOCKINFO_CACHE.put(accessInfo.actualThrottlesKey, lock);
      long lockInfoExpiryScheduleInterval = SecurityFilterProperties.getInstance(request).getLockInfoExpiryScheduleInterval();
      if (lockInfoExpiryScheduleInterval != -1L && !LockInfoExpiryHandler.isScheduled()) {
         LockInfoExpiryHandler.schedule(lockInfoExpiryScheduleInterval);
      }
   }

   private static int getThrottleCreditScore(HttpServletRequest request, ActionRule actionRule, ThrottlesRule throttlesRule, SecurityProvider securityProvider) {
      if (throttlesRule.isCreditBasedThrottleEnabled()) {
         if (throttlesRule.getThrottlesRuleCreditScore() > 0) {
            return throttlesRule.getThrottlesRuleCreditScore();
         } else if (actionRule.getThrottleCreditScore() > 0) {
            return actionRule.getThrottleCreditScore();
         } else {
            int dynamicCreditScore = securityProvider.getDynamicThrottlesRuleCreditScore(request, throttlesRule, actionRule);
            if (dynamicCreditScore <= 1) {
               Object throttleCreditScore = request.getAttribute(SecurityRequestWrapper.ZsecAttributes.waf_throttle_credit_score.name());
               if (throttleCreditScore != null) {
                  return (Integer)throttleCreditScore;
               }

               dynamicCreditScore = securityProvider.getDynamicThrottleCreditScore(request, actionRule);
               if (dynamicCreditScore < 1) {
                  dynamicCreditScore = 1;
               }

               request.setAttribute(SecurityRequestWrapper.ZsecAttributes.waf_throttle_credit_score.name(), dynamicCreditScore);
            }

            return dynamicCreditScore;
         }
      } else {
         return 1;
      }
   }

   private static CacheConfiguration getCacheConfiguration(ThrottlesRule throttlesRule) {
      CacheConstants.PoolNames poolName = CacheConstants.PoolNames.valueOf(throttlesRule.getWindow().name());
      HttpServletRequest request = SecurityUtil.getCurrentRequest();
      SecurityFilterProperties securityFilterProperties = SecurityFilterProperties.getInstance(request);
      CacheConfiguration cacheConfiguration = null;
      Tuple<String, String> cacheConfigTuple = new Tuple(poolName.name(), throttlesRule.getShardType());
      List<CacheConfiguration> cacheConfigurationList = securityFilterProperties.getCacheConfigurationShardList(cacheConfigTuple);
      String zidStr = null;
      if (!throttlesRule.getShardType().equals(ThrottlesRule.UserKeysName.ZUID.name())
         && !throttlesRule.getShardType().equals(ThrottlesRule.UserKeysName.ZOID.name())) {
         zidStr = securityFilterProperties.getSecurityProvider().getUserId((SecurityRequestWrapper)request, throttlesRule.getShardType());
      } else {
         zidStr = securityFilterProperties.getAuthenticationProvider() == null
            ? null
            : securityFilterProperties.getAuthenticationProvider()
               .getAuthenticatedUserId((SecurityRequestWrapper)request, ThrottlesRule.UserKeysName.valueOf(throttlesRule.getShardType()));
      }

      if (cacheConfigurationList.size() == 1
         || !Util.isValidString(zidStr)
         || (cacheConfiguration = getCacheConfiguration(cacheConfigurationList, Long.parseLong(zidStr))) == null) {
         cacheConfiguration = cacheConfigurationList.get(0);
      }

      return cacheConfiguration;
   }

   private static CacheConfiguration getCacheConfiguration(List<CacheConfiguration> cacheConfigurationList, long zid) {
      for (CacheConfiguration cacheConfiguration : cacheConfigurationList) {
         if (cacheConfiguration.isInRange(zid)) {
            return cacheConfiguration;
         }
      }

      return null;
   }

   private static Map<String, ThrottlesRule> getRequestThrottlesMapByWindow(HttpServletRequest request, ThrottlesRule.Windows[] windows) {
      Map<String, ThrottlesRule> resultMap = new LinkedHashMap<>();
      ActionRule actionRule = (ActionRule)request.getAttribute(SecurityRequestWrapper.ZsecAttributes.urlrule.name());
      if (actionRule.isDynamicThrottlesEnabled() && DYNAMIC_THROTTLES_RULE_MAP.get() == null) {
         try {
            SecurityFilterProperties filterProperties = SecurityFilterProperties.getInstance(request);
            List<ThrottlesRule> throttlesList = filterProperties.getSecurityProvider().getDynamicThrottlesRuleList(request, actionRule);
            if (SecurityUtil.isValidList(throttlesList)) {
               DYNAMIC_THROTTLES_RULE_MAP.set(sortAndValidateThrottlesByWindow(filterProperties, throttlesList));
            }
         } catch (Exception var9) {
            LOGGER.log(
               Level.WARNING,
               "Exception occurred while getting dynamic throttles rule list. Error-msg: \"{0}\", {1}",
               new Object[]{var9.getMessage(), actionRule}
            );
         }
      }

      for (ThrottlesRule.Windows window : windows) {
         List<ThrottlesRule> throttlesList = actionRule.getThrottlesRuleByWindow(window);
         if (SecurityUtil.isValidList(throttlesList)) {
            addRequestThrottlesToResultMap(request, actionRule, throttlesList, resultMap);
         }

         throttlesList = getDynamicThrottlesRuleFromThreadLocal(window);
         if (SecurityUtil.isValidList(throttlesList)) {
            addRequestThrottlesToResultMap(request, actionRule, throttlesList, resultMap);
         }
      }

      return resultMap;
   }

   private static void addRequestThrottlesToResultMap(
      HttpServletRequest request, ActionRule actionRule, List<ThrottlesRule> throttlesList, Map<String, ThrottlesRule> resultMap
   ) {
      SecurityFilterProperties securityFilterProperties = SecurityFilterProperties.getInstance(request);

      for (ThrottlesRule throttlesRule : throttlesList) {
         String requestThrottlesKey = constructRequestThrottleKey(request, throttlesRule);
         if (requestThrottlesKey != null) {
            if (throttlesRule.isDynamicThrottleEnabled()) {
               try {
                  List<ThrottleRule> dynamicThrottleRuleList = securityFilterProperties.getSecurityProvider()
                     .getDynamicThrottleRuleList(request, actionRule, throttlesRule, throttlesRule.getName());
                  if (SecurityUtil.isValidList(dynamicThrottleRuleList)) {
                     throttlesRule = ThrottlesRule.createDynamicThrottlesRule(throttlesRule);
                     throttlesRule.addThrottleRules(dynamicThrottleRuleList);
                  }
               } catch (Exception var9) {
                  LOGGER.log(
                     Level.WARNING,
                     "Exception occurred while getting dynamic throttle rule list. Error-msg: \"{0}\", {1}",
                     new Object[]{var9.getMessage(), throttlesRule}
                  );
               }
            }

            resultMap.put(requestThrottlesKey, throttlesRule);
         }
      }
   }

   private static Map<ThrottlesRule.Windows, List<ThrottlesRule>> sortAndValidateThrottlesByWindow(
      SecurityFilterProperties filterProperties, List<ThrottlesRule> throttlesList
   ) {
      Map<ThrottlesRule.Windows, List<ThrottlesRule>> dynamicThrottlesMap = new HashMap<>();

      for (ThrottlesRule throttles : throttlesList) {
         if (!SecurityUtil.isValidMap(throttles.getThrottleRuleMap())) {
            throw new RuntimeException("Dynamic Throttles rule must have Throttle configuration.");
         }

         if (throttles.getScope() == ThrottlesRule.Scopes.SERVICE) {
            if (filterProperties.isDisabledServiceURLThrottles()) {
               continue;
            }

            if (filterProperties.isConvertServiceScopeThrottlesIntoAppserverScope()) {
               throttles.setScope(ThrottlesRule.Scopes.APPSERVER);
            }
         }

         List<ThrottlesRule> windowThrottles = dynamicThrottlesMap.get(throttles.getWindow());
         if (windowThrottles == null) {
            dynamicThrottlesMap.put(throttles.getWindow(), windowThrottles = new ArrayList<>());
         }

         windowThrottles.add(throttles);
      }

      return dynamicThrottlesMap;
   }

   private static String constructRequestThrottleKey(HttpServletRequest request, ThrottlesRule throttlesRule) {
      StringBuilder requestThrottleKeyBuilder = new StringBuilder();
      if (throttlesRule.getScope() == ThrottlesRule.Scopes.SERVICE) {
         requestThrottleKeyBuilder.append(SecurityFilterProperties.getServiceName() + "_" + throttlesRule.getWindow().ordinal());
      }

      ActionRule actionRule = (ActionRule)request.getAttribute(SecurityRequestWrapper.ZsecAttributes.urlrule.name());
      SecurityFilterProperties securityFilterProperties = SecurityFilterProperties.getInstance(request);
      if (!Util.isValidString(throttlesRule.getKey())) {
         throw new RuntimeException("The null/empty throttle key value is not allowed.");
      } else {
         Map<ThrottlesRule.KeyType, List<String>> throttlesKeyMap = throttlesRule.getKeyMap();

         for (ThrottlesRule.KeyType keyType : ThrottlesRule.KeyType.values()) {
            List<String> keyNames = throttlesKeyMap.get(keyType);
            if (keyNames != null) {
               for (String keyName : throttlesKeyMap.get(keyType)) {
                  String requestThrottleKey;
                  requestThrottleKey = null;
                  requestThrottleKeyBuilder.append("_");
                  requestThrottleKeyBuilder.append(keyType.getAliasName());
                  requestThrottleKeyBuilder.append(".");
                  label107:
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
                        ThrottlesRule.URLKeysName urlKeyName = ThrottlesRule.URLKeysName.valueOf(keyName);
                        requestThrottleKeyBuilder.append(urlKeyName.getAliasName());
                        requestThrottleKeyBuilder.append("=");
                        switch (urlKeyName) {
                           case PATH:
                              if (actionRule.hasOldThrottleConfiguration) {
                                 try {
                                    requestThrottleKey = securityFilterProperties.getSecurityProvider().getURLUniqueString(request, actionRule);
                                 } catch (Exception var22) {
                                    LOGGER.log(Level.WARNING, "Exception occurred while getting dynamic unique url path, {0}", throttlesRule);
                                 }
                              }

                              if (!SecurityUtil.isValid(requestThrottleKey)) {
                                 requestThrottleKey = actionRule.getUrlUniquePath(SecurityUtil.getRequestPath(request));
                              }
                              break label107;
                           case DYNAMIC_KEY:
                              try {
                                 requestThrottleKey = securityFilterProperties.getSecurityProvider()
                                    .getDynamicThrottlesKey(request, actionRule, throttlesRule, throttlesRule.getName());
                              } catch (Exception var21) {
                                 LOGGER.log(Level.WARNING, "Exception occurred while getting dynamic throttle key, Throttle key: {0}", throttlesRule);
                              }
                           default:
                              break label107;
                        }
                     case USER:
                        ThrottlesRule.UserKeysName userKeyName = ThrottlesRule.UserKeysName.valueOf(keyName);
                        requestThrottleKeyBuilder.append(userKeyName.getAliasName());
                        requestThrottleKeyBuilder.append("=");
                        switch (userKeyName) {
                           case REMOTEIP:
                              String remoteIp = ((SecurityRequestWrapper)request).getRemoteUserIPAddr();
                              List<String> proxyIPList = securityFilterProperties.getSecurityProvider().getProxyIPList();
                              String xForwardedFor = request.getHeader("X-Forwarded-For");
                              if (proxyIPList != null && xForwardedFor != null && !xForwardedFor.isEmpty()) {
                                 if (!proxyIPList.contains(remoteIp)) {
                                    LOGGER.log(Level.SEVERE, "This is a proxy request. Remote IP '{0}' is not allowed", remoteIp);
                                    throw new IAMSecurityException(
                                       "UNAUTHORIZED_PROXY_REQUEST", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer")
                                    );
                                 }

                                 String[] xForwardedForIpArray = xForwardedFor.split(",");

                                 for (int i = 1; i < xForwardedForIpArray.length; i++) {
                                    String xForwardedForIp = xForwardedForIpArray[i].trim();
                                    if (!proxyIPList.contains(xForwardedForIp)) {
                                       LOGGER.log(
                                          Level.SEVERE, "This is a proxy request. Proxy IP '{0}' from 'X-Forwared-For' header is not allowed", xForwardedForIp
                                       );
                                       throw new IAMSecurityException(
                                          "UNAUTHORIZED_PROXY_REQUEST", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer")
                                       );
                                    }
                                 }

                                 requestThrottleKey = xForwardedForIpArray[0].trim();
                                 break label107;
                              }

                              requestThrottleKey = remoteIp;
                              break label107;
                           case AUTHTOKEN:
                           case OAUTHTOKEN:
                           case ZOID:
                           case ZUID:
                              requestThrottleKey = securityFilterProperties.isAuthenticationProviderConfigured()
                                 ? securityFilterProperties.getAuthenticationProvider().getAuthenticatedUserId((SecurityRequestWrapper)request, userKeyName)
                                 : null;
                              if (!SecurityUtil.isValid(requestThrottleKey) && actionRule.isOptionalURL()) {
                                 requestThrottleKey = ((SecurityRequestWrapper)request).getRemoteUserIPAddr();
                              }
                           default:
                              break label107;
                        }
                     case DYNAMICKEY:
                        requestThrottleKeyBuilder.append(keyName);
                        requestThrottleKeyBuilder.append("=");
                        requestThrottleKey = securityFilterProperties.getSecurityProvider()
                           .getDynamicThrottlesKey(request, actionRule, throttlesRule, keyName, keyType);
                        break;
                     case PROXY:
                        ThrottlesRule.ProxyKeysName proxyKeyName = ThrottlesRule.ProxyKeysName.valueOf(keyName);
                        requestThrottleKeyBuilder.append(proxyKeyName.getAliasName());
                        requestThrottleKeyBuilder.append("=");
                        ProxyInfo proxyInfo = ((SecurityRequestWrapper)request).getProxyInfo();
                        if (proxyInfo != null) {
                           switch (proxyKeyName) {
                              case IP:
                                 requestThrottleKey = proxyInfo.getProxyIP();
                                 break;
                              case NAME:
                                 requestThrottleKey = proxyInfo.getProxyName();
                           }
                        }
                  }

                  if (!SecurityUtil.isValid(requestThrottleKey)) {
                     return null;
                  }

                  requestThrottleKeyBuilder.append(requestThrottleKey);
               }
            }
         }

         return requestThrottleKeyBuilder.toString();
      }
   }

   private static List<ThrottlesRule> getDynamicThrottlesRuleFromThreadLocal(ThrottlesRule.Windows window) {
      return DYNAMIC_THROTTLES_RULE_MAP.get() != null ? DYNAMIC_THROTTLES_RULE_MAP.get().get(window) : null;
   }

   private static void addAccessInfoToThreadLocal(AccessInfo accessInfo) {
      if (accessInfo != null) {
         List<AccessInfo> urlAccessInfos = URL_ACCESSINFO_LIST.get();
         if (urlAccessInfos == null) {
            urlAccessInfos = new ArrayList<>();
         }

         urlAccessInfos.add(accessInfo);
         URL_ACCESSINFO_LIST.set(urlAccessInfos);
      }
   }

   private static void addLiveWindowsToThreadLocal(List<Window> windows, int throttleCreditScore) {
      if (windows != null) {
         LIVE_WINDOW_LIST_THREAD_LOCAL.set(new AgentLiveWindowListThreadLocal(windows, throttleCreditScore));
      }
   }

   public static List<AccessInfo> getAccessInfoListFromThreadLocal() {
      return URL_ACCESSINFO_LIST.get();
   }

   public static AgentLiveWindowListThreadLocal getLiveWindowListFromThreadLocal() {
      return LIVE_WINDOW_LIST_THREAD_LOCAL.get();
   }

   private static void addRequestThrottleKeyList(HttpServletRequest request, String throttleKey, String window) {
      Object throttleKeyObj = request.getAttribute(window);
      List<String> throttleKeys = (List<String>)(throttleKeyObj == null ? new ArrayList<>() : (List)throttleKeyObj);
      throttleKeys.add(throttleKey);
      request.setAttribute(window, throttleKeys);
   }

   private static void throwError(
      HttpServletRequest request,
      HttpServletResponse response,
      long currentRequestArrivalTimeInMillis,
      AccessInfo accessInfo,
      AccessInfoLock lock,
      ActionRule actionRule
   ) throws IAMSecurityException {
      if (hasDosCookie(request, "dck_" + SecurityUtil.getRequestPath(request))) {
         lock.logError(currentRequestArrivalTimeInMillis);
         throw new IAMSecurityException(
            "URL_ROLLING_THROTTLES_LIMIT_EXCEEDED", request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), accessInfo, lock
         );
      } else {
         if (actionRule.isDosCookieRequired() && lock.getLockType() == ThrottleRule.LockType.TIME) {
            int cookieMaxAge = lock.getViolatedThrottleWindow() == ThrottlesRule.Windows.FIXED
               ? (int)((FixedWindowAccessInfoLock)lock).getLockPeriodInMillis() / 1000
               : (int)((RollingWindowAccessInfoLock)lock).getLockPeriodInMillis() / 1000;
            addDosCookie(request, response, "dck_" + SecurityUtil.getRequestPath(request), "true", SecurityUtil.getRequestPath(request), cookieMaxAge, false);
         }

         switch (lock.getViolatedThrottleWindow()) {
            case FIXED:
               if (!accessInfo.isLockPeriodExpired(currentRequestArrivalTimeInMillis, lock)) {
                  logAndThrowError(request, accessInfo, lock, "URL_FIXED_THROTTLES_LIMIT_EXCEEDED", currentRequestArrivalTimeInMillis);
               }
               break;
            case ROLLING:
               if (lock.getLockType() == ThrottleRule.LockType.TIME) {
                  if (!accessInfo.isLockPeriodExpired(currentRequestArrivalTimeInMillis, lock)) {
                     logAndThrowError(request, accessInfo, lock, "URL_ROLLING_THROTTLES_LIMIT_EXCEEDED", currentRequestArrivalTimeInMillis);
                  }
               } else if (accessInfo.verifyHip(((SecurityRequestWrapper)request).getParameterForValidation(((RollingWindowAccessInfoLock)lock).getHipDigest()))
                  != null) {
                  logAndThrowError(request, accessInfo, lock, "HIP_REQUIRED", currentRequestArrivalTimeInMillis);
               }
               break;
            case SLIDING:
               logAndThrowError(request, accessInfo, lock, "URL_THROTTLES_LIMIT_EXCEEDED", currentRequestArrivalTimeInMillis);
         }

         accessInfo.unLock();
         if (hasDosCookie(request, "dck_" + SecurityUtil.getRequestPath(request))) {
            addDosCookie(request, response, "dck_" + SecurityUtil.getRequestPath(request), "true", SecurityUtil.getRequestPath(request), 0, false);
         }
      }
   }

   private static void logAndThrowError(
      HttpServletRequest request, AccessInfo accessInfo, AccessInfoLock lock, String errorCode, long currentRequestArrivalTimeInMillis
   ) throws IAMSecurityException {
      if (currentRequestArrivalTimeInMillis == lock.getViolatedTimeInMillis()) {
         lock.logError(currentRequestArrivalTimeInMillis);
      }

      throw new IAMSecurityException(errorCode, request.getRequestURI(), request.getRemoteAddr(), request.getHeader("Referer"), accessInfo, lock);
   }

   static long calculateLockFactor(int count, int limit, int lockFactor) {
      long factor = 1L;

      for (int i = 0; i < count - limit; i++) {
         factor *= lockFactor;
      }

      return factor;
   }

   public static String sha512Hex(String plainText) {
      MessageDigest md = null;

      try {
         md = MessageDigest.getInstance("SHA-512");
         md.update(plainText.getBytes());
      } catch (NoSuchAlgorithmException var3) {
      }

      return SecurityUtil.BASE16_ENCODE(md.digest());
   }

   private static void addAPIRateLimitResponseHeader(
      HttpServletRequest request,
      HttpServletResponse response,
      SecurityFilterProperties securityFilterProperties,
      ActionRule actionRule,
      List<AccessInfo> accessInfos,
      long currentRequestArrivalTime
   ) {
      JSONArray resultArray = new JSONArray();

      for (AccessInfo accessInfo : accessInfos) {
         try {
            ThrottlesRule throttles = accessInfo.getThrottlesRule();
            if (throttles.getWindow() != ThrottlesRule.Windows.LIVE) {
               for (ThrottleRule throttle : throttles.getThrottleRuleMap().values()) {
                  resultArray.put(getAPIRateLimitThrottleObject(request, response, accessInfo, throttle, throttles.getWindow(), currentRequestArrivalTime));
               }
            }
         } catch (Exception var13) {
            LOGGER.log(
               Level.SEVERE,
               "Exception occurred while adding rate limit response header. Exception: {0}, CacheConfiguration: {1}, ThrottlesRule: {2}",
               new Object[]{var13.getMessage(), ((DbCacheAccessInfo)accessInfo).getCacheConfiguration(), accessInfo.getThrottlesRule()}
            );
            if (securityFilterProperties.isBlockRequestOnDosCacheException()) {
               throw var13;
            }

            ((DbCacheAccessInfo)accessInfo).setCacheException(var13);
         }
      }

      response.addHeader("X-Rate-Limit", resultArray.toString());
   }

   private static JSONObject getAPIRateLimitThrottleObject(
      HttpServletRequest request,
      HttpServletResponse response,
      AccessInfo accessInfo,
      ThrottleRule throttle,
      ThrottlesRule.Windows throttlesWindow,
      long currentRequestArrivalTime
   ) {
      int remainingAccessCount = throttle.getThreshold() - accessInfo.getAccessCount(throttle);
      if (remainingAccessCount < accessInfo.getThrottleCreditScore()) {
         remainingAccessCount = 0;
      }

      long retryAfter = -1L;
      AccessInfoLock lock = accessInfo.getLock();
      if (remainingAccessCount == 0 && (lock == null || lock.getLockType() != ThrottleRule.LockType.HIP)) {
         if (lock != null && throttlesWindow != ThrottlesRule.Windows.SLIDING && lock.getViolatedThrottle() == throttle) {
            retryAfter = throttlesWindow == ThrottlesRule.Windows.FIXED
               ? ((FixedWindowAccessInfoLock)accessInfo.getLock()).getRemainingLockPeriodInMillis(currentRequestArrivalTime)
               : ((RollingWindowAccessInfoLock)accessInfo.getLock()).getRemainingLockPeriodInMillis(currentRequestArrivalTime);
         } else {
            retryAfter = throttle.getDuration();
         }
      }

      JSONObject resultObj = new JSONObject();
      resultObj.put(ThrottlesRule.ApiRateLimitResponseHeaderValueFields.duration.getHeader(), throttle.getDuration() / 1000L);
      resultObj.put(ThrottlesRule.ApiRateLimitResponseHeaderValueFields.remaining_count.getHeader(), remainingAccessCount);
      if (retryAfter != -1L) {
         resultObj.put(ThrottlesRule.ApiRateLimitResponseHeaderValueFields.retry_after.getHeader(), retryAfter / 1000L);
      }

      return resultObj;
   }

   static boolean isEnabledLockInfoCache(HttpServletRequest request, ThrottlesRule throttlesRule) {
      return throttlesRule.getScope() == ThrottlesRule.Scopes.SERVICE
         && throttlesRule.getWindow() == ThrottlesRule.Windows.SLIDING
         && (throttlesRule.isEnableLockInfoCache() || SecurityFilterProperties.getInstance(request).isEnabledLockInfoCache());
   }

   private static void scheduleAccessInfoExpiry(HttpServletRequest request) {
      long accessInfoExpiryScheduleInterval = SecurityFilterProperties.getInstance(request).getAccessInfoExpiryScheduleInterval();
      if (accessInfoExpiryScheduleInterval != -1L && !AccessInfoExpiryHandler.isScheduled()) {
         AccessInfoExpiryHandler.schedule(accessInfoExpiryScheduleInterval);
      }
   }

   private static void setRedisUpdateConfigurations(SecurityFilterProperties filterProperties, DbCacheFixedAccessInfo accessInfo) {
      ThrottlesRule throttlesRule = accessInfo.getThrottlesRule();
      if (accessInfo.getThrottlesRule().isEnableRedisUpdateConfig()) {
         accessInfo.setRedisTimeAndCountValues(
            throttlesRule.getRedisCacheUpdateTimeInterval(),
            throttlesRule.getRedisCacheUpdateCountLimit(),
            throttlesRule.getRedisCacheUpdateTimeFactor(),
            throttlesRule.getRedisCacheUpdateCountFactor()
         );
      } else {
         accessInfo.setRedisTimeAndCountValues(
            filterProperties.getRedisCacheUpdateTimeInterval(),
            filterProperties.getRedisCacheUpdateCountLimit(),
            filterProperties.getRedisCacheUpdateTimeFactor(),
            filterProperties.getRedisCacheUpdateCountFactor()
         );
      }

      accessInfo.setRedisUpdateThresholdPercent(filterProperties.getInitialThresholdPercent(), filterProperties.getSecondaryThresholdPercent());
   }
}
