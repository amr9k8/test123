package com.zoho.toolkit.commons.diskspace;

import com.google.auto.value.AutoValue;
import com.zoho.toolkit.commons.byteunits.BinaryByteUnit;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import lombok.NonNull;

@AutoValue
public abstract class MonitoringOptions {
   public static MonitoringOptions.Builder builder(@NonNull Path monitoringPath) {
      Objects.requireNonNull(monitoringPath, "monitoringPath is marked non-null but is null");
      return builder().monitoringPath(monitoringPath.toAbsolutePath());
   }

   protected static MonitoringOptions.Builder builder() {
      return new AutoValue_MonitoringOptions.Builder().period(30L, TimeUnit.MINUTES).byteType(BinaryByteUnit.BYTES);
   }

   public abstract Path monitoringPath();

   public abstract long lowerLimit();

   public abstract long upperLimit();

   public abstract long period();

   public abstract TimeUnit periodType();

   public abstract BinaryByteUnit byteType();

   @com.google.auto.value.AutoValue.Builder
   public abstract static class Builder {
      abstract MonitoringOptions.Builder monitoringPath(Path var1);

      abstract Path monitoringPath();

      abstract MonitoringOptions.Builder lowerLimit(long var1);

      abstract MonitoringOptions.Builder upperLimit(long var1);

      public MonitoringOptions.Builder limit(long lowerLimit, long upperLimit, @NonNull BinaryByteUnit byteUnit) {
         Objects.requireNonNull(byteUnit, "byteUnit is marked non-null but is null");
         return this.lowerLimit(lowerLimit).upperLimit(upperLimit).byteType(byteUnit);
      }

      public MonitoringOptions.Builder limitByPercentage(double lowerPercent, double upperPercent) {
         try {
            long totalSpace = Files.getFileStore(this.monitoringPath().toRealPath()).getTotalSpace();
            long lowerLimit = (long)((float)(lowerPercent / 100.0) * (float)totalSpace);
            long upperLimit = (long)((float)(upperPercent / 100.0) * (float)totalSpace);
            return this.lowerLimit(lowerLimit).upperLimit(upperLimit).byteType(BinaryByteUnit.BYTES);
         } catch (Exception var11) {
            throw new IllegalArgumentException("Error in getting diskspace in '" + this.monitoringPath() + "' path");
         }
      }

      abstract MonitoringOptions.Builder period(long var1);

      abstract MonitoringOptions.Builder periodType(TimeUnit var1);

      public MonitoringOptions.Builder period(long duration, TimeUnit timeUnit) {
         return this.period(duration).periodType(timeUnit);
      }

      abstract MonitoringOptions.Builder byteType(BinaryByteUnit var1);

      public MonitoringOptions build() {
         if (!Files.isDirectory(this.monitoringPath())) {
            throw new IllegalArgumentException("The path specified " + this.monitoringPath() + " is not valid");
         } else {
            return this.autoBuild();
         }
      }

      abstract MonitoringOptions autoBuild();
   }
}
