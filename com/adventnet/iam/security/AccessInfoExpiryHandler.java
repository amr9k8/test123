package com.adventnet.iam.security;

import java.util.Iterator;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class AccessInfoExpiryHandler extends TimerTask {
   static final Logger LOGGER = Logger.getLogger(AccessInfoExpiryHandler.class.getName());
   public static final long INVALID_TIME_INTERVAL = -1L;
   public static final long MINIMUM_SCHEDULE_TIME_INTERVAL_MILLIS = 3600000L;
   static AccessInfoExpiryHandler accessInfoExpiryHandlerTask = null;
   static Timer timer = null;
   static boolean scheduled = false;
   boolean inProgress = false;

   public static synchronized void schedule(long timeInterValInMillis) {
      if (!scheduled) {
         if (timeInterValInMillis < 3600000L) {
            LOGGER.log(Level.WARNING, "Configured Time Interval {0} is less than MINIMUM INTERVAL {1}", new Object[]{timeInterValInMillis, 3600000L});
            timeInterValInMillis = 3600000L;
         }

         timer = new Timer();
         accessInfoExpiryHandlerTask = new AccessInfoExpiryHandler();
         timer.schedule(accessInfoExpiryHandlerTask, timeInterValInMillis, timeInterValInMillis);
         scheduled = true;
         LOGGER.log(Level.WARNING, "Scheduling for Time Interval {0}", new Object[]{timeInterValInMillis});
      }
   }

   public static boolean isScheduled() {
      return scheduled;
   }

   @Override
   public void run() {
      this.removeExpiredAccessInfoEntries(InMemCacheAccessInfo.ACCESSINFO_CACHE);
      this.removeExpiredDbCacheFixedAccessInfoEntries(DbCacheFixedAccessInfo.ACCESSINFO_CACHE);
   }

   public void removeExpiredAccessInfoEntries(LRUCacheMap<String, InMemCacheAccessInfo> accessInfoMap) throws UnsupportedOperationException {
      if (this.inProgress) {
         LOGGER.log(Level.WARNING, "Cannot reschedule when expiry is in progress");
      } else {
         Set<Entry<String, LRUCacheMap.ValueWrap<String, InMemCacheAccessInfo>>> set = accessInfoMap.getAllEntriesSet();
         if (set.size() != 0) {
            this.inProgress = true;
            int totalEntries = 0;
            int removedEntries = 0;
            long totalWeight = 0L;
            long removedWeight = 0L;
            Iterator<Entry<String, LRUCacheMap.ValueWrap<String, InMemCacheAccessInfo>>> it = set.iterator();
            long shedulerRunTime = System.currentTimeMillis();

            try {
               while (it.hasNext()) {
                  Entry<String, LRUCacheMap.ValueWrap<String, InMemCacheAccessInfo>> entry = it.next();
                  InMemCacheAccessInfo accessInfo = (InMemCacheAccessInfo)entry.getValue().value;
                  long tmpWeight = accessInfo.getWeight();
                  if (accessInfo.isExpired(shedulerRunTime) && accessInfoMap.remove(entry.getKey()) != null) {
                     removedEntries++;
                     removedWeight += tmpWeight;
                  }

                  totalEntries++;
                  totalWeight += tmpWeight;
               }
            } catch (ClassCastException var16) {
               LOGGER.log(Level.SEVERE, "Only AccessInfo entries supported {0}", new Object[]{var16.getMessage()});
               return;
            } catch (Exception var17) {
               LOGGER.log(Level.WARNING, "Expired AccessInfo Cleanup Error {0}", new Object[]{var17.getMessage()});
               return;
            }

            LOGGER.log(
               Level.INFO,
               "Total EntriesCount : {0} Weight : {1} , Removed EntriesCount : {2} , Weight : {3} ",
               new Object[]{totalEntries, totalWeight, removedEntries, removedWeight}
            );
            this.inProgress = false;
         }
      }
   }

   public void removeExpiredDbCacheFixedAccessInfoEntries(LRUCacheMap<String, DbCacheFixedAccessInfo> accessInfoMap) throws UnsupportedOperationException {
      if (this.inProgress) {
         LOGGER.log(Level.WARNING, "Cannot reschedule when expiry is in progress");
      } else {
         Set<Entry<String, LRUCacheMap.ValueWrap<String, DbCacheFixedAccessInfo>>> set = accessInfoMap.getAllEntriesSet();
         if (set.size() != 0) {
            this.inProgress = true;
            int totalEntries = 0;
            int removedEntries = 0;
            long totalWeight = 0L;
            long removedWeight = 0L;
            Iterator<Entry<String, LRUCacheMap.ValueWrap<String, DbCacheFixedAccessInfo>>> it = set.iterator();
            long shedulerRunTime = System.currentTimeMillis();

            try {
               while (it.hasNext()) {
                  Entry<String, LRUCacheMap.ValueWrap<String, DbCacheFixedAccessInfo>> entry = it.next();
                  DbCacheFixedAccessInfo accessInfo = (DbCacheFixedAccessInfo)entry.getValue().value;
                  long tmpWeight = accessInfo.getWeight();
                  if (accessInfo.isExpired(shedulerRunTime) && accessInfoMap.remove(entry.getKey()) != null) {
                     removedEntries++;
                     removedWeight += tmpWeight;
                  }

                  totalEntries++;
                  totalWeight += tmpWeight;
               }
            } catch (ClassCastException var16) {
               LOGGER.log(Level.SEVERE, "Only DB AccessInfo entries supported {0}", new Object[]{var16.getMessage()});
               return;
            } catch (Exception var17) {
               LOGGER.log(Level.WARNING, "Expired DB AccessInfo Cleanup Error {0}", new Object[]{var17.getMessage()});
               return;
            }

            LOGGER.log(
               Level.INFO,
               "Total EntriesCount : {0} Weight : {1} , Removed EntriesCount : {2} , Weight : {3} ",
               new Object[]{totalEntries, totalWeight, removedEntries, removedWeight}
            );
            this.inProgress = false;
         }
      }
   }

   public static void shutdown() {
      if (scheduled && accessInfoExpiryHandlerTask != null) {
         LOGGER.log(Level.WARNING, "Shutting down AccessInfoExpiryHandler Permanently");
         accessInfoExpiryHandlerTask.cancel();
      }
   }
}
