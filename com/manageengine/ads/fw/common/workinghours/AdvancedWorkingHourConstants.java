package com.manageengine.ads.fw.common.workinghours;

public class AdvancedWorkingHourConstants {
   public static final class CommonConstants {
      public static final String WORKING_HOURS_IMPL_CLASS = "WORKING_HOURS_IMPL_CLASS";
      public static final String FW_ADVANCED_WORKING_HOURS_TYPE = "FW_ADVANCED_WORKING_HOURS_TYPE";
      public static final String FW_ADVANCED_WORKING_HOURS_IS_OPTIMISATION_NEEDED = "FW_ADVANCED_WORKING_HOURS_IS_OPTIMISATION_NEEDED";
      public static final String FW_ADVANCED_WORKING_HOURS_I18N_SAME_KEY = "ads.working_hour_settings.errmsg.same_entry";
   }

   public static final class Request {
      public static final String REQUEST_PARAM = "request";
      public static final String UNIQUE_ID = "unique_id";
      public static final String USER_ID = "USER_ID";
      public static final String NAME = "NAME";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
      public static final String WORKING_HOURS = "WORKING_HOURS";
      public static final String WORKING_DAYS = "WORKING_DAYS";
      public static final String IS_ENABLED = "IS_ENABLED";
      public static final String IS_DEFAULT = "IS_DEFAULT";
      public static final String IS_UPDATE_RESPONSE_REQUIRED = "isUpdateResponseRequired";
      public static final String ENABLE_STATUS = "enableStatus";
   }

   public static final class Response {
      public static final String WORKING_HOURS = "workingHours";
      public static final String WORKING_DAYS = "workingDays";
      public static final String AUDIT_WORKING_HOURS = "WorkingHours";
      public static final String AUDIT_NEW_VALUE = "newValue";
      public static final String AUDIT_WORKING_DAYS = "WorkingDays";
      public static final String WORKING_HOURS_TYPE = "workingHoursType";
      public static final String WORKING_HOURS_SETTINGS = "workingHoursSettings";
      public static final String NON_WORKING_HOURS = "nonWorkingHours";
      public static final String NON_WORKING_DAYS = "nonWorkingDays";
      public static final String WORKHOUR_BEGIN = "WORKHOUR_BEGIN";
      public static final String WORKHOUR_END = "WORKHOUR_END";
   }
}
