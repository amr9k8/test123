package com.zoho.waf.agent;

import com.zoho.waf.agent.call.error.WAFAgentServerCallException;
import com.zoho.waf.agent.error.WAFAgentException;
import com.zoho.waf.agent.store.WAFLocalCacheStore;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import com.zoho.waf.util.format.JSONDataFormat;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class HeartBeatScheduler extends WAFAgentPeriodicScheduleTask {
   private static final Logger LOGGER = Logger.getLogger(HeartBeatScheduler.class.getName());
   private static final long DELAY_1_MIN_30_SEC = TimeUnit.MINUTES.toMillis(1L) + TimeUnit.SECONDS.toMillis(30L);
   private static final long DELAY_2_MIN_30_SEC = TimeUnit.MINUTES.toMillis(2L) + TimeUnit.SECONDS.toMillis(30L);
   private static final long DELAY_3_MIN_30_SEC = TimeUnit.MINUTES.toMillis(3L) + TimeUnit.SECONDS.toMillis(30L);
   private static final long DELAY_5_MINS = TimeUnit.MINUTES.toMillis(5L);
   private static final long DELAY_1_HOUR = TimeUnit.HOURS.toMillis(1L);
   private WAFAgentProxy agentProxy;
   private WAFLocalCacheStore localCacheStore;
   private boolean instantSync = false;

   HeartBeatScheduler(WAFAgentProxy agentProxy, WAFLocalCacheStore localCacheStore, long delayTime, boolean instantSync) {
      super("waf_agent_heart_beat", 300000L, delayTime);
      this.agentProxy = agentProxy;
      this.localCacheStore = localCacheStore;
      this.instantSync = instantSync;
   }

   @Override
   protected void process() {
      if (!this.instantSync) {
         if (this.agentProxy.getIsPushActive()) {
            LOGGER.log(Level.SEVERE, "PUSHIN PROGRESS so skipped");
            return;
         }
      } else {
         LOGGER.log(Level.SEVERE, "IMMEDIATE sync is being triggered");
         this.instantSync = false;
      }

      synchronized (this.agentProxy.getHeartBeatLockObj()) {
         LOGGER.log(Level.FINE, "DATA SYNC started");
         long startTime = System.currentTimeMillis();

         try {
            WAFAppDataFetcher configurationFetcher = new WAFAppDataFetcher(this.agentProxy);
            JSONObject data = configurationFetcher.fetchData();
            if (this.agentProxy.getHeartBeat().getControlMessageStatus() != null) {
               this.removeSendCommandStatus();
            }

            if (data.has("sync_data") || data.has("heart_beat_data")) {
               DataFormat fetchedData = new JSONDataFormat(data);
               WAFDeltaDataSync deltaSync = new WAFDeltaDataSync(this.agentProxy, this.localCacheStore);
               deltaSync.updateData(fetchedData);
            }

            if (this.agentProxy.getHeartBeat().getRetry() != 0) {
               this.updateHeartBeatRetry(0);
            }

            if (this.agentProxy.getHeartBeat().getControlMessageStatus() != null) {
               this.agentProxy.reIniHeartBeatScheduler(0L, true);
            }
         } catch (WAFAgentServerCallException var11) {
            LOGGER.log(
               Level.SEVERE,
               "DATA SYNC FAILED with exception. Errocode:{0}. Exception: {1}. Timetaken :{2}ms",
               new Object[]{var11.getErrorCode(), var11, System.currentTimeMillis() - startTime}
            );

            try {
               this.increaseHeartBeatRetry();
               long delayTime = this.getDelayTime();
               this.agentProxy.reIniHeartBeatScheduler(delayTime, false);
               LOGGER.log(Level.SEVERE, "Heartbeat scheduled with a delay of {0} ms", delayTime);
            } catch (Throwable var10) {
               long timeTaken = System.currentTimeMillis() - startTime;
               LOGGER.log(Level.SEVERE, "Increase heartBeat retry failed .Timetaken :" + timeTaken + "ms", var10);
            }
         } catch (Throwable var12) {
            long timeTaken = System.currentTimeMillis() - startTime;
            LOGGER.log(Level.SEVERE, "Updating heartBeat data failed .Timetaken :" + timeTaken + "ms", var12);
         }

         LOGGER.log(Level.FINE, "DATA SYNC ended");
      }
   }

   private long getDelayTime() {
      int retryCount = this.agentProxy.getHeartBeat().getRetry();
      long delayTime = 300000L;
      if (retryCount <= 3) {
         delayTime += 0L;
      } else if (retryCount <= 10) {
         delayTime += DELAY_1_MIN_30_SEC;
      } else if (retryCount <= 20) {
         delayTime += DELAY_2_MIN_30_SEC;
      } else if (retryCount <= 30) {
         delayTime += DELAY_3_MIN_30_SEC;
      } else if (retryCount <= 35) {
         delayTime += DELAY_5_MINS;
      } else {
         delayTime = DELAY_1_HOUR;
      }

      return delayTime;
   }

   private void updateHeartBeatRetry(int count) throws WAFAgentException {
      this.agentProxy.getHeartBeat().setRetry(count);
      DataFormat heartBeatData = this.agentProxy.getHeartBeat().getData(FormatFactory.JSON);
      this.localCacheStore.storeHeartBeat(heartBeatData);
      LOGGER.log(Level.SEVERE, "Retry has been updated to {0}", this.agentProxy.getHeartBeat().getRetry());
   }

   private void increaseHeartBeatRetry() throws WAFAgentException {
      this.agentProxy.getHeartBeat().increaseRetry();
      DataFormat heartBeatData = this.agentProxy.getHeartBeat().getData(FormatFactory.JSON);
      this.localCacheStore.storeHeartBeat(heartBeatData);
      LOGGER.log(Level.SEVERE, "Retry has been increased to {0}", this.agentProxy.getHeartBeat().getRetry());
   }

   private void removeSendCommandStatus() throws WAFAgentException {
      this.agentProxy.getHeartBeat().cleanControlMessageData();
      DataFormat dataSync = this.agentProxy.getHeartBeat().getData(FormatFactory.JSON);
      this.localCacheStore.storeHeartBeat(dataSync);
   }
}
