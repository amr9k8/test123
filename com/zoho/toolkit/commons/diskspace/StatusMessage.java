package com.zoho.toolkit.commons.diskspace;

import java.nio.file.Path;
import java.time.LocalDateTime;
import lombok.Generated;

public class StatusMessage {
   private Path monitoringPath;
   private long lowerLimit;
   private long upperLimit;
   private StatusMessage.Status statusMessage;
   private LocalDateTime monitoredTime;
   private long diskSpace;

   @Generated
   public Path monitoringPath() {
      return this.monitoringPath;
   }

   @Generated
   public long lowerLimit() {
      return this.lowerLimit;
   }

   @Generated
   public long upperLimit() {
      return this.upperLimit;
   }

   @Generated
   public StatusMessage.Status statusMessage() {
      return this.statusMessage;
   }

   @Generated
   public LocalDateTime monitoredTime() {
      return this.monitoredTime;
   }

   @Generated
   public long diskSpace() {
      return this.diskSpace;
   }

   @Generated
   @Override
   public boolean equals(Object o) {
      if (o == this) {
         return true;
      } else if (!(o instanceof StatusMessage)) {
         return false;
      } else {
         StatusMessage other = (StatusMessage)o;
         if (!other.canEqual(this)) {
            return false;
         } else if (this.lowerLimit() != other.lowerLimit()) {
            return false;
         } else if (this.upperLimit() != other.upperLimit()) {
            return false;
         } else if (this.diskSpace() != other.diskSpace()) {
            return false;
         } else {
            Object this$monitoringPath = this.monitoringPath();
            Object other$monitoringPath = other.monitoringPath();
            if (this$monitoringPath == null ? other$monitoringPath == null : this$monitoringPath.equals(other$monitoringPath)) {
               Object this$statusMessage = this.statusMessage();
               Object other$statusMessage = other.statusMessage();
               if (this$statusMessage == null ? other$statusMessage == null : this$statusMessage.equals(other$statusMessage)) {
                  Object this$monitoredTime = this.monitoredTime();
                  Object other$monitoredTime = other.monitoredTime();
                  return this$monitoredTime == null ? other$monitoredTime == null : this$monitoredTime.equals(other$monitoredTime);
               } else {
                  return false;
               }
            } else {
               return false;
            }
         }
      }
   }

   @Generated
   protected boolean canEqual(Object other) {
      return other instanceof StatusMessage;
   }

   @Generated
   @Override
   public int hashCode() {
      int PRIME = 59;
      int result = 1;
      long $lowerLimit = this.lowerLimit();
      result = result * 59 + (int)($lowerLimit >>> 32 ^ $lowerLimit);
      long $upperLimit = this.upperLimit();
      result = result * 59 + (int)($upperLimit >>> 32 ^ $upperLimit);
      long $diskSpace = this.diskSpace();
      result = result * 59 + (int)($diskSpace >>> 32 ^ $diskSpace);
      Object $monitoringPath = this.monitoringPath();
      result = result * 59 + ($monitoringPath == null ? 43 : $monitoringPath.hashCode());
      Object $statusMessage = this.statusMessage();
      result = result * 59 + ($statusMessage == null ? 43 : $statusMessage.hashCode());
      Object $monitoredTime = this.monitoredTime();
      return result * 59 + ($monitoredTime == null ? 43 : $monitoredTime.hashCode());
   }

   @Generated
   protected StatusMessage(
      Path monitoringPath, long lowerLimit, long upperLimit, StatusMessage.Status statusMessage, LocalDateTime monitoredTime, long diskSpace
   ) {
      this.monitoringPath = monitoringPath;
      this.lowerLimit = lowerLimit;
      this.upperLimit = upperLimit;
      this.statusMessage = statusMessage;
      this.monitoredTime = monitoredTime;
      this.diskSpace = diskSpace;
   }

   @Generated
   @Override
   public String toString() {
      return "StatusMessage(monitoringPath="
         + this.monitoringPath()
         + ", lowerLimit="
         + this.lowerLimit()
         + ", upperLimit="
         + this.upperLimit()
         + ", statusMessage="
         + this.statusMessage()
         + ", monitoredTime="
         + this.monitoredTime()
         + ", diskSpace="
         + this.diskSpace()
         + ")";
   }

   public static enum Status {
      THRESHOLD_NOT_REACHED,
      CRITICAL_LIMIT_REACHED,
      CRITICAL_LIMIT_EXCEEDED;
   }
}
