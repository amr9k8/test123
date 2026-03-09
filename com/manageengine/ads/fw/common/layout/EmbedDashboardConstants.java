package com.manageengine.ads.fw.common.layout;

public class EmbedDashboardConstants {
   public static enum TimeRange {
      Today(1),
      Yesterday(2),
      Last24hours(3),
      Last7Days(4),
      Last30Days(5),
      Thismonth(6),
      Lastmonth(7);

      private int value;

      private TimeRange(int value) {
         this.value = value;
      }

      private int getValue() {
         return this.value;
      }

      public static EmbedDashboardConstants.TimeRange getType(int value) {
         for (EmbedDashboardConstants.TimeRange type : EmbedDashboardConstants.TimeRange.class.getEnumConstants()) {
            if (type.getValue() == value) {
               return type;
            }
         }

         throw new IllegalArgumentException("Invalid type");
      }
   }
}
