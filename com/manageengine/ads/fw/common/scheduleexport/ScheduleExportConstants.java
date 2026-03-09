package com.manageengine.ads.fw.common.scheduleexport;

import com.manageengine.ads.fw.common.util.ObjectFactory;

public class ScheduleExportConstants {
   public static final String SCHEDULE_EXPORT_IMPL_CLASS = "SCHEDULE_EXPORT_IMPL_CLASS";
   public static final String SCHEDULE_HISTORY_TABLE = "SCHEDULE_HISTORY_TABLE";
   public static final String FEATURE_SCHEDULE_EXPORT = "SCHEDULE_EXPORT";
   public static final int MAX_SCHEDULE_EXPORT_HISTORY_LIMIT = Integer.parseInt(
      ObjectFactory.getServiceProperty("ads.schedule_export.history.max_limit", String.valueOf(Integer.MAX_VALUE))
   );
   public static final int MAX_SCHEDULE_EXPORT_HISTORY_LIMIT_PER_FREQUENCY = Integer.parseInt(
      ObjectFactory.getServiceProperty("ads.schedule_export.history.max_limit_per_frequency", String.valueOf(Integer.MAX_VALUE))
   );
   public static final String SCHEDULE_IDS = "SCHEDULE_IDS";
   public static final String USER_ID = "userId";
   public static final String UNIQUE_ID = "uniqueId";
   public static final String LOCALE = "locale";
   public static final String STATUS = "STATUS";
   public static final String SCHEDULE_CONFIGURATION_PARAMS = "SCHEDULE_CONFIGURATION_PARAMS";
   public static final String SCHEDULE_EXPORT_PARAMS = "SCHEDULE_EXPORT_PARAMS";
   public static final String NEXT_SCHEDULE = "NEXT_SCHEDULE";
   public static final String MODULE = "MODULE";
   public static final String SERVER_VALUE = "SERVER_VALUE";
   public static final String CLIENT_VALUE = "CLIENT_VALUE";
   public static final String SCHEDULE_AT = "SCHEDULE_AT";
   public static final String REQUEST = "request";

   public static class ColumnNameConstants {
      public static final String HISTORY_ID = "HISTORY_ID";
      public static final String EXPORT_START_TIME = "EXPORT_START_TIME";
      public static final String EXPORT_END_TIME = "EXPORT_END_TIME";
      public static final String DOWNLOAD_PATH = "DOWNLOAD_PATH";
      public static final String EXPORT_ID = "EXPORT_ID";
      public static final String SCHEDULE_ID = "SCHEDULE_ID";
      public static final String SCHEDULE_DISPLAY_NAME = "SCHEDULE_DISPLAY_NAME";
      public static final String EXPORT_FREQUENCY = "EXPORT_FREQUENCY";
      public static final String EXPORT_TIME_TYPE = "EXPORT_TIME_TYPE";
      public static final String TABLE_NAME = "TABLE_NAME";
      public static final String REQ_UNIQUE_ID = "REQ_UNIQUE_ID";
      public static final String EXPORT_FORMAT = "EXPORT_FORMAT";
      public static final String ADDITIONAL_PARAMS = "ADDITIONAL_PARAMS";
      public static final String USER_ID = "USER_ID";
      public static final String KEY = "KEY";
      public static final String VALUE = "VALUE";
      public static final String NOTIFICATION_TEMPLATE_ID = "NOTIFICATION_TEMPLATE_ID";
      public static final String REPORT_ID = "REPORT_ID";
      public static final String NOTIF_STATUS = "NOTIFICATION_STATUS";
      public static final String EXPORT_STATUS = "EXPORT_STATUS";
      public static final String EXPORT_DETAILS = "EXPORT_DETAILS";
      public static final String PARAM_ID = "PARAM_ID";
      public static final String UNIQUE_ID = "UNIQUE_ID";
   }

   public static enum Days {
      SUNDAY("ads.common.text.sunday"),
      MONDAY("ads.common.text.monday"),
      TUESDAY("ads.common.text.tuesday"),
      WEDNESDAY("ads.common.text.wednesday"),
      THURSDAY("ads.common.text.thursday"),
      FRIDAY("ads.common.text.friday"),
      SATURDAY("ads.common.text.saturday");

      public final String day;

      private Days(String day) {
         this.day = day;
      }
   }

   public static enum ExportFormat {
      PDF("ads.pdf"),
      CSV("ads.csv");

      public final String format;

      private ExportFormat(String format) {
         this.format = format;
      }
   }

   public static enum ExportFrequency {
      ONLY_ONCE("ads.schedule_export.frequency.once"),
      HOURLY("ads.schedule_export.frequency.hourly"),
      DAILY("ads.schedule_export.frequency.daily"),
      WEEKLY("ads.schedule_export.frequency.weekly"),
      MONTHLY("ads.schedule_export.frequency.monthly");

      public final String frequency;

      private ExportFrequency(String frequency) {
         this.frequency = frequency;
      }

      public static ScheduleExportConstants.ExportFrequency getReadableExportFrequency(int ordinal) {
         for (ScheduleExportConstants.ExportFrequency exportFrequency : values()) {
            if (exportFrequency.ordinal() == ordinal) {
               return exportFrequency;
            }
         }

         return null;
      }
   }

   public static enum ExportStatus {
      INPROGRESS("ads_schedule_export_export_status_in_progress"),
      COMPLETED("ads_schedule_export_export_status_completed"),
      FAILED("ads_schedule_export_export_status_failed");

      public final String exportStatus;

      private ExportStatus(String exportStatus) {
         this.exportStatus = exportStatus;
      }

      public static ScheduleExportConstants.ExportStatus getExportStatus(long ordinal) {
         for (ScheduleExportConstants.ExportStatus exportStatus : values()) {
            if (exportStatus.ordinal() == ordinal) {
               return exportStatus;
            }
         }

         return null;
      }
   }

   public static enum ExportTimeRange {
      PREVIOUS_HOUR("ads.schedule_export.timerange.previous_hour"),
      LAST_1_HOUR("ads.schedule_export.timerange.last_one_hour"),
      PREVIOUS_DAY("ads.schedule_export.timerange.previous_day"),
      LAST_24_HOURS("ads.schedule_export.timerange.last_24_hours"),
      PREVIOUS_WEEK("ads.schedule_export.timerange.previous_week"),
      LAST_7_DAYS("ads.schedule_export.timerange.last_7_days"),
      PREVIOUS_MONTH("ads.schedule_export.timerange.previous_month"),
      LAST_30_DAYS("ads.schedule_export.timerange.last_30_days");

      public final String exportTimeRange;

      private ExportTimeRange(String exportTimeRange) {
         this.exportTimeRange = exportTimeRange;
      }

      public static ScheduleExportConstants.ExportTimeRange getExportTimeType(int ordinal) {
         for (ScheduleExportConstants.ExportTimeRange exportTimeType : values()) {
            if (exportTimeType.ordinal() == ordinal) {
               return exportTimeType;
            }
         }

         return null;
      }
   }

   public static class TableNameConstants {
      public static final String EXPORT_SCHEDULE_PARAMS = "ExportScheduleParams";
      public static final String EXPORT_SCHEDULE_CONFIGURATIONS = "ExportScheduleConfigurations";
      public static final String EXPORT_SCHEDULE_HISTORY = "ExportScheduleHistory";
      public static final String SCHEDULE_VS_NOTIFICATION = "ExportScheduleVsNotificationTemplates";
   }
}
