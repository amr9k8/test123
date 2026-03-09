package com.manageengine.ads.fw.onpremise.export.constants;

public class ExportConstants {
   public static class ExportColumnNameConstants {
      public static final String EXPORT_ID = "EXPORT_ID";
      public static final String ADDITIONAL_PARAMS = "ADDITIONAL_PARAMS";
      public static final String EXPORT_FREQUENCY = "EXPORT_FREQUENCY";
      public static final String EXPORT_TIME_TYPE = "EXPORT_TIME_TYPE";
      public static final String EXPORT_FORMAT = "EXPORT_FORMAT";
      public static final String HISTORY_ID = "HISTORY_ID";
      public static final String DOWNLOAD_PATH = "DOWNLOAD_PATH";
      public static final String EXPORT_START_TIME = "EXPORT_START_TIME";
      public static final String EXPORT_END_TIME = "EXPORT_END_TIME";
   }

   public static class ExportModules {
      public static final String COMPLIANCE = "COMPLIANCE";
      public static final String REPORT = "REPORT";
      public static final String COMPLIANCE_ANALYZER = "COMPLIANCE_ANALYZER";
   }

   public static class ExportReportType {
      public static final String EXPORT_REPORT_TYPE = "EXPORT_TYPE";
      public static final String REPORT_DETAILS = "REPORT_DETAILS";
      public static final String REPORT_SUMMARY = "REPORT_SUMMARY";
      public static final String EXPORTED_REPORTS = "EXPORTED_REPORTS";
   }

   public static class ExportTableNameConstants {
      public static final String EXPORT_SCHEDULE_CONFIGURATIONS = "ExportScheduleConfigurations";
      public static final String EXPORT_SCHEDULE_HISTORY = "ExportScheduleHistory";
   }

   public static class ExportTimeType {
      public static final int PREVIOUS_HOUR = 0;
      public static final int LAST_HOUR = 1;
      public static final int PREVIOUS_DAY = 2;
      public static final int LAST_DAY = 3;
      public static final int PREVIOUS_WEEK = 4;
      public static final int LAST_WEEK = 5;
      public static final int PREVIOUS_MONTH = 6;
      public static final int LAST_MONTH = 7;
   }

   public static class Request {
      public static final String REQUEST_PARAMETER = "params";
      public static final String REQUEST_OPERATION = "mTCall";
      public static final String EXPORT_REPORT_OPERATION = "EXPORT_REPORT";
      public static final String EXPORT_HISTORY_OPERATION = "EXPORT_HISTORY";
      public static final String REMOVE_EXPORT_OPERATION = "REMOVE_EXPORT";
      public static final String REMOVE_ALL_EXPORT_OPERATION = "REMOVE_ALL_EXPORT";
      public static final String DOWNLOAD_EXPORT_FILE = "DOWNLOAD_EXPORT";
   }

   public static class ScheduleConstants {
      public static final String SCHEDULE_REQUEST_PARAMS = "SCHEDULE_REQUEST_PARAMS";
      public static final String EMAIL_ADDRESS = "EMAIL_ADDRESS";
      public static final String EMAIL_SUBJECT = "EMAIL_SUBJECT";
      public static final String UNIQUE_ID = "UNIQUE_ID";
   }

   public static class Strings {
      public static final String EXPORT_MODULE = "EXPORT_MODULE";
      public static final String EXPORT_MODE = "EXPORT_MODE";
      public static final String COMPLETED_ENTRIES = "COMPLETED_ENTRIES";
      public static final String TOTAL_ENTRIES = "TOTAL_ENTRIES";
      public static final String EXPORT_ID = "EXPORT_ID";
      public static final String EXPORT_OPERATION = "EXPORT_OPERATION";
      public static final String EXPORT_STATUS = "EXPORT_STATUS";
      public static final String GET_STATUS_OPERATION = "GET_STATUS";
      public static final String EXPORT_LINK = "EXPORT_LINK";
      public static final String EXPORT_NAME = "EXPORT_NAME";
      public static final String FORMAT = "FORMAT";
      public static final String EXPORT_SCHEDULE_HISTORY = "EXPORT_HISTORY";
      public static final String PERCENTAGE_COMPLETED = "PERCENTAGE_COMPLETED";
      public static final String IS_STARTED = "IS_STARTED";
      public static final String IS_COMPLETED = "IS_COMPLETED";
      public static final String IS_SCHEDULED = "IS_SCHEDULED";
      public static final String IS_ERROR_OCCURRED = "IS_ERROR_OCCURRED";
      public static final String TIME_ZONE = "Timezone";
      public static final String EXPORTED_FILES = "EXPORTED_FILES";
      public static final String IS_EMPTY_REPORT = "IS_EMPTY_REPORT";
   }
}
