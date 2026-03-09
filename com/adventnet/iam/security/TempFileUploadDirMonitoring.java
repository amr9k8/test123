package com.adventnet.iam.security;

import com.zoho.security.eventfw.pojos.log.ZSEC_CONSUMPTION_ANOMALY;
import com.zoho.waf.util.StringUtil;
import java.io.File;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class TempFileUploadDirMonitoring implements Runnable {
   private static final Logger LOGGER = Logger.getLogger(TempFileUploadDirMonitoring.class.getName());
   private ScheduledFuture<?> handle;
   private long thresholdSize;
   private long scheduleTime;
   private boolean enable;
   private static final Pattern SINGLE_SIZE_PATTERN = Pattern.compile("([0-9]+)(kb|mb|gb|tb)?");

   public TempFileUploadDirMonitoring(boolean enable, long thresholdSize, long scheduleTime) {
      this.enable = enable;
      this.thresholdSize = thresholdSize;
      this.scheduleTime = scheduleTime;
   }

   public static long getSizeInBytes(String sizeAsString) {
      TempFileUploadDirMonitoring.SIZE_UNIT unit = TempFileUploadDirMonitoring.SIZE_UNIT.b;

      try {
         Matcher matcher = SINGLE_SIZE_PATTERN.matcher(sizeAsString);
         if (matcher.matches()) {
            long size = Long.parseLong(matcher.group(1));
            String sizeUnit = matcher.group(2);
            if (sizeUnit != null) {
               unit = TempFileUploadDirMonitoring.SIZE_UNIT.valueOf(StringUtil.toLowerCase(sizeUnit));
            }

            return size * unit.value();
         } else {
            LOGGER.log(Level.SEVERE, " The given size unit  : {0} is invalid", new Object[]{sizeAsString});
            throw new RuntimeException(String.format(" The given size unit : %s is invalid", sizeAsString));
         }
      } catch (IllegalArgumentException var6) {
         LOGGER.log(Level.SEVERE, " The given size unit  : {0} is invalid , exception {1} ", new Object[]{sizeAsString, var6.getMessage()});
         throw new RuntimeException(String.format("The given size unit  : %s is invalid", sizeAsString), var6);
      }
   }

   public void setThresholdSize(long thresholdSize) {
      this.thresholdSize = thresholdSize;
   }

   public void setScheduleTime(long time) {
      this.scheduleTime = time;
   }

   public void setEnable(boolean enable) {
      this.enable = enable;
   }

   public long getThresholdSize() {
      return this.thresholdSize;
   }

   public long getScheduleTime() {
      return this.scheduleTime;
   }

   public boolean isEnable() {
      return this.enable;
   }

   void init() {
      if (this.isEnable()) {
         this.handle = SecurityUtil.getWafScheduler().scheduleWithFixedDelay(this, 0L, this.getScheduleTime(), TimeUnit.MILLISECONDS);
      }
   }

   void reinit() {
      this.handle.cancel(false);
      this.init();
   }

   @Override
   public void run() {
      try {
         File tempFileUploadDir = SecurityFilterProperties.getTempFileUploadDir();
         long consumedSize = SecurityUtil.sizeOfDirectory(tempFileUploadDir);
         if (consumedSize >= this.thresholdSize) {
            long totalDiskSize = tempFileUploadDir.getTotalSpace();
            long availableDiskSize = tempFileUploadDir.getFreeSpace();
            long usedDiskSize = totalDiskSize - availableDiskSize;
            ZSEC_CONSUMPTION_ANOMALY.pushFileUploadDiskConsumptionAlert(
               tempFileUploadDir.getAbsolutePath(), totalDiskSize, availableDiskSize, usedDiskSize, consumedSize, this.thresholdSize, null
            );
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occured during monitoring of the temporary fileupload directory", (Throwable)var10);
      } catch (Throwable var11) {
         LOGGER.log(Level.SEVERE, "Throwable occured during monitoring of the temporary fileupload directory", var11);
      }
   }

   private static enum SIZE_UNIT {
      b(1L),
      kb(1024L),
      mb(1048576L),
      gb(1073741824L);

      private long value;

      private SIZE_UNIT(long converstionValue) {
         this.value = converstionValue;
      }

      public long value() {
         return this.value;
      }
   }
}
