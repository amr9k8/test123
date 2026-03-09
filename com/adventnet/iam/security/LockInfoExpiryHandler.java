package com.adventnet.iam.security;

import java.util.Iterator;
import java.util.Set;
import java.util.Timer;
import java.util.TimerTask;
import java.util.Map.Entry;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LockInfoExpiryHandler extends TimerTask {
   static final Logger LOGGER = Logger.getLogger(LockInfoExpiryHandler.class.getName());
   public static final long INVALID_TIME_INTERVAL = -1L;
   public static final long MINIMUM_SCHEDULE_TIME_INTERVAL_MILLIS = 3600000L;
   static LockInfoExpiryHandler lockInfoExpiryHandler = null;
   static Timer timer = null;
   static boolean scheduled = false;
   boolean inProgress = false;
   public static final LRUCacheMap<String, AccessInfoLock> LOCKINFO_CACHE = new LRUCacheMap<>(1000000, 100000, 1, TimeUnit.HOURS);

   public static synchronized void schedule(long timeInterValInMillis) {
      if (!scheduled) {
         if (timeInterValInMillis < 3600000L) {
            LOGGER.log(Level.WARNING, "Configured Time Interval {0} is less than MINIMUM INTERVAL {1}", new Object[]{timeInterValInMillis, 3600000L});
            timeInterValInMillis = 3600000L;
         }

         timer = new Timer();
         lockInfoExpiryHandler = new LockInfoExpiryHandler();
         timer.schedule(lockInfoExpiryHandler, timeInterValInMillis, timeInterValInMillis);
         scheduled = true;
         LOGGER.log(Level.WARNING, "Scheduling for Time Interval {0}", new Object[]{timeInterValInMillis});
      }
   }

   public static boolean isScheduled() {
      return scheduled;
   }

   @Override
   public void run() {
      this.removeExpiredEntries(LOCKINFO_CACHE);
   }

   public void removeExpiredEntries(LRUCacheMap<String, AccessInfoLock> accessInfoLockMap) throws UnsupportedOperationException {
      if (this.inProgress) {
         LOGGER.log(Level.WARNING, "Cannot reschedule this as one is in progress aleady.");
      } else {
         Set<Entry<String, LRUCacheMap.ValueWrap<String, AccessInfoLock>>> set = accessInfoLockMap.getAllEntriesSet();
         if (set.size() != 0) {
            this.inProgress = true;
            int totalEntries = 0;
            int removedEntries = 0;
            Iterator<Entry<String, LRUCacheMap.ValueWrap<String, AccessInfoLock>>> it = set.iterator();
            long shedulerRunTime = System.currentTimeMillis();

            try {
               for (; it.hasNext(); totalEntries++) {
                  Entry<String, LRUCacheMap.ValueWrap<String, AccessInfoLock>> entry = it.next();
                  AccessInfoLock accessInfoLock = (AccessInfoLock)entry.getValue().value;
                  boolean isUnderLockControl = false;
                  if (accessInfoLock.getViolatedThrottleWindow() == ThrottlesRule.Windows.SLIDING) {
                     isUnderLockControl = ((SlidingWindowAccessInfoLock)accessInfoLock).getViolatedTimeFrame().isTimeInRange(System.currentTimeMillis());
                  }

                  if (!isUnderLockControl && accessInfoLockMap.remove(entry.getKey()) != null) {
                     removedEntries++;
                  }
               }
            } catch (ClassCastException var11) {
               LOGGER.log(Level.SEVERE, "Only  AccessInfoLock entries supported {0}", new Object[]{var11.getMessage()});
               return;
            } catch (Exception var12) {
               LOGGER.log(Level.WARNING, "Expired  AccessInfoLock Cleanup Error {0}", new Object[]{var12.getMessage()});
               return;
            }

            LOGGER.log(Level.INFO, "Total EntriesCount : {0} Removed EntriesCount  : {1} ", new Object[]{totalEntries, removedEntries});
            this.inProgress = false;
         }
      }
   }

   public static void shutdown() {
      if (scheduled && lockInfoExpiryHandler != null) {
         LOGGER.log(Level.WARNING, "Shutting down LockInfoExpiryHandler Permanently");
         lockInfoExpiryHandler.cancel();
      }
   }
}
