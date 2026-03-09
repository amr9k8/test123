package com.zoho.security.scheduler;

import com.adventnet.iam.security.SecurityUtil;
import com.zoho.security.api.HttpConnection;
import com.zoho.security.cache.CacheConfiguration;
import com.zoho.security.cache.RedisCacheAPI;
import com.zoho.security.cache.RedisLuaScript;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Timer;
import java.util.TimerTask;
import java.util.logging.Level;
import java.util.logging.Logger;
import redis.clients.jedis.exceptions.JedisException;

public class LiveWindowCleaner extends TimerTask {
   private static final Logger LOGGER = Logger.getLogger(LiveWindowCleaner.class.getName());
   private static Timer timer;
   private static boolean scheduled;
   private final String serviceId;
   private final List<CacheConfiguration> cacheConfigurations;
   private final String serviceAppHostSetName;

   private LiveWindowCleaner(String serviceId, List<CacheConfiguration> cacheConfigurations) {
      this.serviceId = serviceId;
      this.cacheConfigurations = cacheConfigurations;
      this.serviceAppHostSetName = "LW_SAHS_" + serviceId;
   }

   public static synchronized LiveWindowCleaner.ScheduleState schedule(
      long delay, long period, String serviceId, List<CacheConfiguration> liveWindowCacheConfigurations
   ) {
      if (scheduled) {
         return LiveWindowCleaner.ScheduleState.SCHEDULED_ALREADY;
      } else {
         timer = new Timer();
         timer.schedule(new LiveWindowCleaner(serviceId, liveWindowCacheConfigurations), delay, period);
         LOGGER.log(
            Level.INFO, "TimerTask: {0}, State: Scheduled, Delay (ms): {1}, Period (ms): {2}", new Object[]{LiveWindowCleaner.class.getName(), delay, period}
         );
         return LiveWindowCleaner.ScheduleState.SCHEDULED_NOW;
      }
   }

   @Override
   public void run() {
      LOGGER.log(Level.INFO, "TimerTask: {0}, State: started", new Object[]{LiveWindowCleaner.class.getName()});
      long startTime = System.currentTimeMillis();

      try {
         this.runTask();
      } catch (JedisException var4) {
         LOGGER.log(
            Level.SEVERE,
            "JedisException occurred while running the {0} TimerTask. Exception: {1}",
            new Object[]{LiveWindowCleaner.class.getName(), var4.getMessage()}
         );
      } catch (Exception var5) {
         LOGGER.log(
            Level.SEVERE,
            "Exception occurred while running the {0} TimerTask. Exception: {1}",
            new Object[]{LiveWindowCleaner.class.getName(), var5.getMessage()}
         );
      }

      LOGGER.log(
         Level.INFO,
         "TimerTask: {0}, State: completed, ProcessingTime (ms): {1}",
         new Object[]{LiveWindowCleaner.class.getName(), System.currentTimeMillis() - startTime}
      );
   }

   private void runTask() throws JedisException {
      List<String> invalidAppHostIPs = new ArrayList<>();
      CacheConfiguration firstCacheConfiguration = this.cacheConfigurations.get(0);

      for (String appHostIP : RedisCacheAPI.getDataSet(this.serviceAppHostSetName, firstCacheConfiguration)) {
         HttpConnection conn = null;

         try {
            conn = new HttpConnection("http://" + appHostIP + ":8080" + "/getzsecservicename", "GET");
            conn.connect();
            String serviceName = SecurityUtil.convertInputStreamAsString(conn.getInputStream(), -1L);
            if (!this.serviceId.equals(serviceName)) {
               invalidAppHostIPs.add(appHostIP);
            }
         } catch (SocketTimeoutException var12) {
            if (var12.getMessage().contains("connect timed out")) {
               invalidAppHostIPs.add(appHostIP);
            }

            LOGGER.log(
               Level.INFO, "SocketTimeoutException occurred while connecting the app host IP: {0}, Exception: {1}", new Object[]{appHostIP, var12.getMessage()}
            );
         } catch (Exception var13) {
            LOGGER.log(Level.INFO, "Exception occurred while connecting the app host IP: {0}, Exception: {1}", new Object[]{appHostIP, var13.getMessage()});
         } finally {
            if (conn != null) {
               conn.disconnect();
            }
         }
      }

      long cleanedLWCount = 0L;

      for (String invalidAppHostIP : invalidAppHostIPs) {
         cleanedLWCount += cleanAppServerLiveWindowCountFromAllCache(this.serviceId, invalidAppHostIP, this.cacheConfigurations);
      }

      if (invalidAppHostIPs.size() > 0) {
         String[] invalidAppHostIPsArray = new String[invalidAppHostIPs.size()];
         int i = 0;

         for (String invalidAppHostIP : invalidAppHostIPs) {
            invalidAppHostIPsArray[i++] = invalidAppHostIP;
         }

         RedisCacheAPI.removeDataFromSet(this.serviceAppHostSetName, invalidAppHostIPsArray, firstCacheConfiguration);
      }

      LOGGER.log(Level.INFO, "CleanedLiveWindowCount: {0}, InvalidAppHostIPs: {1}", new Object[]{cleanedLWCount, invalidAppHostIPs});
   }

   public static void init(String serviceID, String appServerID, List<CacheConfiguration> cacheConfigurations) throws JedisException {
      long startTime = System.currentTimeMillis();
      long cleanedLWCount = 0L;
      registerAppServer(serviceID, appServerID, cacheConfigurations.get(0));
      cleanedLWCount = cleanAppServerLiveWindowCountFromAllCache(serviceID, appServerID, cacheConfigurations);
      LOGGER.log(
         Level.INFO,
         "Live window initialization completed. ServiceID: {0}, AppServerID: {1}, CleanedLiveWindowCount: {2}, ProcessingTime (ms): {3}",
         new Object[]{serviceID, appServerID, cleanedLWCount, System.currentTimeMillis() - startTime}
      );
   }

   private static void registerAppServer(String serviceID, String appServerID, CacheConfiguration cacheConfiguration) throws JedisException {
      String serviceAppRegistrationSetName = "LW_SAHS_" + serviceID;
      RedisCacheAPI.addDataIntoSet(serviceAppRegistrationSetName, new String[]{appServerID}, cacheConfiguration);
   }

   public static long cleanAppServerLiveWindowCountFromAllCache(String serviceID, String appServerID, List<CacheConfiguration> cacheConfigurations) throws JedisException {
      long cleanedLiveWindowCount = 0L;

      for (CacheConfiguration cacheConfiguration : cacheConfigurations) {
         cleanedLiveWindowCount += cleanLiveWindowCount(serviceID, appServerID, cacheConfiguration);
      }

      return cleanedLiveWindowCount;
   }

   private static long cleanLiveWindowCount(String serviceID, String appServerID, CacheConfiguration cacheConfiguration) throws JedisException {
      String serviceLWMapName = "LW_SM_" + serviceID;
      String appServerLWMapName = "LW_SAM_" + serviceID + "_" + appServerID;
      Map<String, String> appServerLWMap = RedisCacheAPI.getDataMap(appServerLWMapName, cacheConfiguration);
      if (appServerLWMap.isEmpty()) {
         return 0L;
      } else {
         long cleanedLWCount = 0L;

         for (String throttlesKey : appServerLWMap.keySet()) {
            long count = Long.parseLong(appServerLWMap.get(throttlesKey));
            RedisCacheAPI.evalSHA(
               RedisLuaScript.LIVE_WINDOW_APP_SERVER_COUNT_CLEANER_SCRIPT,
               3,
               new String[]{serviceLWMapName, throttlesKey, String.valueOf(count - count - count)},
               cacheConfiguration
            );
            cleanedLWCount += count;
         }

         RedisCacheAPI.removeData(appServerLWMapName, cacheConfiguration);
         return cleanedLWCount;
      }
   }

   private static enum ScheduleState {
      SCHEDULED_NOW,
      SCHEDULED_ALREADY;
   }
}
