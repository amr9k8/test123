package com.zoho.toolkit.commons.diskspace;

import com.zoho.toolkit.commons.byteunits.BinaryByteUnit;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

final class AutoValue_MonitoringOptions extends MonitoringOptions {
   private final Path monitoringPath;
   private final long lowerLimit;
   private final long upperLimit;
   private final long period;
   private final TimeUnit periodType;
   private final BinaryByteUnit byteType;

   private AutoValue_MonitoringOptions(Path monitoringPath, long lowerLimit, long upperLimit, long period, TimeUnit periodType, BinaryByteUnit byteType) {
      this.monitoringPath = monitoringPath;
      this.lowerLimit = lowerLimit;
      this.upperLimit = upperLimit;
      this.period = period;
      this.periodType = periodType;
      this.byteType = byteType;
   }

   @Override
   public Path monitoringPath() {
      return this.monitoringPath;
   }

   @Override
   public long lowerLimit() {
      return this.lowerLimit;
   }

   @Override
   public long upperLimit() {
      return this.upperLimit;
   }

   @Override
   public long period() {
      return this.period;
   }

   @Override
   public TimeUnit periodType() {
      return this.periodType;
   }

   @Override
   public BinaryByteUnit byteType() {
      return this.byteType;
   }

   @Override
   public String toString() {
      return "MonitoringOptions{monitoringPath="
         + this.monitoringPath
         + ", lowerLimit="
         + this.lowerLimit
         + ", upperLimit="
         + this.upperLimit
         + ", period="
         + this.period
         + ", periodType="
         + this.periodType
         + ", byteType="
         + this.byteType
         + "}";
   }

   @Override
   public boolean equals(Object o) {
      if (o == this) {
         return true;
      } else if (!(o instanceof MonitoringOptions)) {
         return false;
      } else {
         MonitoringOptions that = (MonitoringOptions)o;
         return this.monitoringPath.equals(that.monitoringPath())
            && this.lowerLimit == that.lowerLimit()
            && this.upperLimit == that.upperLimit()
            && this.period == that.period()
            && this.periodType.equals(that.periodType())
            && this.byteType.equals(that.byteType());
      }
   }

   @Override
   public int hashCode() {
      int h$ = 1;
      h$ *= 1000003;
      h$ ^= this.monitoringPath.hashCode();
      h$ *= 1000003;
      h$ ^= (int)(this.lowerLimit >>> 32 ^ this.lowerLimit);
      h$ *= 1000003;
      h$ ^= (int)(this.upperLimit >>> 32 ^ this.upperLimit);
      h$ *= 1000003;
      h$ ^= (int)(this.period >>> 32 ^ this.period);
      h$ *= 1000003;
      h$ ^= this.periodType.hashCode();
      h$ *= 1000003;
      return h$ ^ this.byteType.hashCode();
   }

   static final class Builder extends MonitoringOptions.Builder {
      private Path monitoringPath;
      private Long lowerLimit;
      private Long upperLimit;
      private Long period;
      private TimeUnit periodType;
      private BinaryByteUnit byteType;

      @Override
      MonitoringOptions.Builder monitoringPath(Path monitoringPath) {
         if (monitoringPath == null) {
            throw new NullPointerException("Null monitoringPath");
         } else {
            this.monitoringPath = monitoringPath;
            return this;
         }
      }

      @Override
      Path monitoringPath() {
         if (this.monitoringPath == null) {
            throw new IllegalStateException("Property \"monitoringPath\" has not been set");
         } else {
            return this.monitoringPath;
         }
      }

      @Override
      MonitoringOptions.Builder lowerLimit(long lowerLimit) {
         this.lowerLimit = lowerLimit;
         return this;
      }

      @Override
      MonitoringOptions.Builder upperLimit(long upperLimit) {
         this.upperLimit = upperLimit;
         return this;
      }

      @Override
      MonitoringOptions.Builder period(long period) {
         this.period = period;
         return this;
      }

      @Override
      MonitoringOptions.Builder periodType(TimeUnit periodType) {
         if (periodType == null) {
            throw new NullPointerException("Null periodType");
         } else {
            this.periodType = periodType;
            return this;
         }
      }

      @Override
      MonitoringOptions.Builder byteType(BinaryByteUnit byteType) {
         if (byteType == null) {
            throw new NullPointerException("Null byteType");
         } else {
            this.byteType = byteType;
            return this;
         }
      }

      @Override
      MonitoringOptions autoBuild() {
         if (this.monitoringPath != null
            && this.lowerLimit != null
            && this.upperLimit != null
            && this.period != null
            && this.periodType != null
            && this.byteType != null) {
            return new AutoValue_MonitoringOptions(this.monitoringPath, this.lowerLimit, this.upperLimit, this.period, this.periodType, this.byteType);
         } else {
            StringBuilder missing = new StringBuilder();
            if (this.monitoringPath == null) {
               missing.append(" monitoringPath");
            }

            if (this.lowerLimit == null) {
               missing.append(" lowerLimit");
            }

            if (this.upperLimit == null) {
               missing.append(" upperLimit");
            }

            if (this.period == null) {
               missing.append(" period");
            }

            if (this.periodType == null) {
               missing.append(" periodType");
            }

            if (this.byteType == null) {
               missing.append(" byteType");
            }

            throw new IllegalStateException("Missing required properties:" + missing);
         }
      }
   }
}
