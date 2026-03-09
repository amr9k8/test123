package com.zoho.toolkit.commons.diskspace;

import com.zoho.toolkit.commons.byteunits.BinaryByte;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.logging.Level;
import java.util.logging.Logger;
import lombok.NonNull;

public final class DiskSpaceMonitor {
   private final Map<String, ScheduledFuture<?>> scheduledFutures = new ConcurrentHashMap<>();
   private final ScheduledExecutorService scheduler;

   private DiskSpaceMonitor(int noOfThreads) {
      this.scheduler = Executors.newScheduledThreadPool(noOfThreads);
   }

   public static DiskSpaceMonitor newInstanceWithThreads(int noOfThreads) {
      return new DiskSpaceMonitor(noOfThreads);
   }

   public static DiskSpaceMonitor newInstance() {
      return new DiskSpaceMonitor(1);
   }

   public StatusMessage getDiskSpaceStatus(MonitoringOptions options) {
      try {
         long diskSpace = Files.getFileStore(options.monitoringPath().toRealPath()).getUsableSpace();
         long lowerLimit = BinaryByte.toBytes(options.lowerLimit(), options.byteType()).longValue();
         long upperLimit = BinaryByte.toBytes(options.upperLimit(), options.byteType()).longValue();
         StatusMessage.Status status = this.checkDiskSpaceLimit(options.monitoringPath(), lowerLimit, upperLimit);
         return new StatusMessage(options.monitoringPath(), options.lowerLimit(), options.upperLimit(), status, LocalDateTime.now(), diskSpace);
      } catch (IOException var9) {
         throw new UncheckedIOException(var9);
      }
   }

   public void createDiskSpaceSchedule(String scheduleName, MonitoringOptions options, DiskSpaceMonitorHandler diskSpaceMonitorHandler) {
      ScheduledFuture<?> scheduledFuture = this.scheduler.scheduleAtFixedRate(() -> {
         StatusMessage status = this.getDiskSpaceStatus(options);

         try {
            diskSpaceMonitorHandler.monitoredDiskUsage(status, this);
         } catch (Exception var5) {
            Logger.getLogger(DiskSpaceMonitor.class.getName()).log(Level.WARNING, var5.getMessage(), (Throwable)var5);
         }
      }, 0L, options.period(), options.periodType());
      this.scheduledFutures.put(scheduleName, scheduledFuture);
   }

   private StatusMessage.Status checkDiskSpaceLimit(Path pathToCheck, long lowerLimit, long upperLimit) {
      try {
         long freeSpace = Files.getFileStore(pathToCheck.toRealPath()).getUsableSpace();
         if (freeSpace > lowerLimit && freeSpace < upperLimit) {
            return StatusMessage.Status.CRITICAL_LIMIT_REACHED;
         } else {
            return freeSpace < lowerLimit ? StatusMessage.Status.CRITICAL_LIMIT_EXCEEDED : StatusMessage.Status.THRESHOLD_NOT_REACHED;
         }
      } catch (IOException var8) {
         throw new UncheckedIOException(var8);
      }
   }

   public void cancelDiskSpaceScheduler(@NonNull String scheduleName) {
      Objects.requireNonNull(scheduleName, "scheduleName is marked non-null but is null");
      ScheduledFuture<?> scheduledFuture = this.scheduledFutures.remove(scheduleName);
      if (scheduledFuture == null) {
         throw new IllegalArgumentException("Provided schedule [" + scheduleName + "] doesn't exists");
      } else {
         scheduledFuture.cancel(true);
      }
   }

   public void destroyMonitor() {
      this.scheduler.shutdown();
   }
}
