package com.manageengine.ads.fw.common.export.constants;

public class ExportConstants {
   public static class ExportColumnNameConstants {
      public static final String EXPORT_ID = "EXPORT_ID";
      public static final String USER_ID = "USER_ID";
      public static final String EXPORT_TYPE = "EXPORT_TYPE";
      public static final String EXPORT_NAME = "EXPORT_NAME";
      public static final String EXPORTED_ENTRIES = "EXPORTED_ENTRIES";
      public static final String TOTAL_ENTRIES = "TOTAL_ENTRIES";
      public static final String STATUS = "STATUS";
      public static final String STARTED_TIME = "STARTED_TIME";
      public static final String CREATED_TIME = "CREATED_TIME";
      public static final String FILE_NAME = "FILE_NAME";
      public static final String KEY = "KEY";
      public static final String VALUE = "VALUE";
      public static final String PASSWORD = "PASSWORD";
      public static final String COMPLIANCE_EXPORT_ID = "COMPLIANCE_EXPORT_ID";
      public static final String REPORT_EXPORT_ID = "REPORT_EXPORT_ID";
      public static final String IS_CHILD_EXPORT = "IS_CHILD_EXPORT";
      public static final String ADDITIONAL_PARAMS = "ADDITIONAL_PARAMS";
      public static final String EXPORT_ENTITY_ID = "EXPORT_ENTITY_ID";
   }

   public static class ExportMode {
      public static final String INLINE = "inline";
      public static final String ATTACHMENT = "attachment";
   }

   public static class ExportModules {
      public static final String REPORT = "REPORT";
      public static final String SEARCH = "SEARCH";
   }

   public static class ExportRequestStatus {
      public static final int FAILED = 0;
      public static final int REQUESTED = 1;
      public static final int THRESHOLD_REACHED = 2;
      public static final int PASSWORD_NOT_SET = 3;
   }

   public static class ExportStatus {
      public static final String STARTED = "STARTED";
      public static final String SCHEDULED = "SCHEDULED";
      public static final String FAILED = "FAILED";
      public static final String EXPORTING = "EXPORTING";
      public static final String COMPLETED = "COMPLETED";
      public static final String CANCELLING = "CANCELLING";
      public static final String STOPPED = "STOPPED";
      public static final String INITIALIZING = "INITIALIZING";
   }

   public static class ExportTableNameConstants {
      public static final String EXPORT_HISTORY = "ADSExportHistory";
      public static final String EXPORT_PARAMS = "ADSExportParams";
      public static final String EXPORT_PASSWORDS = "ADSExportPasswords";
      public static final String EXPORT_SCHEDULE_CONFIGURATIONS = "ExportScheduleConfigurations";
      public static final String COMPLIANCE_EXPORT_MAPPING = "ADSComplianceExportIDMapping";
   }

   public static class ExportType {
      public static final String PDF = "pdf";
      public static final String CSV = "csv";
   }

   public static class Request {
      public static final String REQUEST_PARAMETER = "params";
      public static final String REQUEST_OPERATION = "mTCall";
      public static final String EXPORT_DATA_OPERATION = "EXPORT_DATA";
      public static final String EXPORT_HISTORY_OPERATION = "EXPORT_HISTORY";
      public static final String REMOVE_EXPORT_OPERATION = "REMOVE_EXPORT";
      public static final String REMOVE_ALL_EXPORT_OPERATION = "REMOVE_ALL_EXPORT";
      public static final String CANCEL_EXPORT_OPERATION = "CANCEL_EXPORT";
      public static final String EXPORT_ID = "EXPORT_ID";
      public static final String EXPORT_MODE = "EXPORT_MODE";
      public static final String DOWNLOAD_EXPORT_FILE = "DOWNLOAD_EXPORT";
      public static final String GET_EXPORT_SETTINGS = "GET_EXPORT_SETTINGS";
      public static final String SAVE_EXPORT_SETTING = "SAVE_EXPORT_SETTING";
      public static final String OPERATION_TYPE_PARAM = "operationType";
      public static final String START_FROM_PARAM = "startFrom";
      public static final String EXPORT_STATUS_PARAM = "exportStatus";
   }

   public static class Strings {
      public static final String EXPORT_MODULE = "EXPORT_MODULE";
      public static final String COMPLETED_ENTRIES = "COMPLETED_ENTRIES";
      public static final String TOTAL_ENTRIES = "TOTAL_ENTRIES";
      public static final String EXPORT_ID = "EXPORT_ID";
      public static final String USER_ID = "USER_ID";
      public static final String STATUS = "STATUS";
      public static final String STATUS_MSG = "STATUS_MSG";
      public static final String STATUS_SUCCESS = "SUCCESS";
      public static final String STATUS_FAILED = "FAILED";
      public static final String LIMIT = "limit";
      public static final String EXPORT_NAME = "EXPORT_NAME";
      public static final String EXPORT_TYPE = "EXPORT_TYPE";
      public static final String PATH_FIXED_EXPORT_SEARCH_API = "/searchexportV2";
      public static final String PERCENTAGE_COMPLETED = "PERCENTAGE_COMPLETED";
      public static final String IS_STARTED = "IS_STARTED";
      public static final String IS_COMPLETED = "IS_COMPLETED";
      public static final String FORCE_STOPPED = "FORCE_STOPPED";
      public static final String IS_ERROR_OCCURRED = "IS_ERROR_OCCURRED";
      public static final String CANCELLING = "CANCELLING";
      public static final String TIME_REMAINING = "TIME_REMAINING";
      public static final String FILE_NAME = "FILE_NAME";
      public static final String EXPORT_MODE = "EXPORT_MODE";
      public static final String IS_SCHEDULED = "IS_SCHEDULED";
      public static final String LOCALE = "LOCALE";
      public static final String TIME_ZONE = "TIME_ZONE";
      public static final String DATE = "DATE";
      public static final String INITIALIZING = "INITIALIZING";
      public static final String FETCH_DETAILS = "FETCH_DETAILS";
      public static final String USER_CREDENTIAL = "USER_CREDENTIAL";
      public static final String IS_CHILD_EXPORT = "IS_CHILD_EXPORT";
      public static final String IS_REPORT_SCHEDULE_EXPORT = "IS_REPORT_SCHEDULE_EXPORT";
      public static final String EXPORT_HISTORY = "EXPORT_HISTORY";
      public static final String EXPORT_SETTING = "EXPORT_SETTING";
      public static final String TOTAL_COUNT_PARAM = "totalCount";
      public static final String GET_PAGED_HISTORY = "GET_PAGED_HISTORY";
      public static final String STATUS_ALL = "ALL";
      public static final String START_TIME = "startTime";
      public static final String END_TIME = "endTime";
      public static final String START_DATE = "startDate";
      public static final String END_DATE = "endDate";
      public static final String DATE_TIME_FILTER = "dateTimeFilter";
      public static final String TIME_FILTER = "TIME_FILTER";
      public static final String CUSTOM_STATUS_MESSAGE = "CUSTOM_STATUS_MESSAGE";
      public static final String LOADING_MESSAGE = "LOADING_MESSAGE";
   }
}
