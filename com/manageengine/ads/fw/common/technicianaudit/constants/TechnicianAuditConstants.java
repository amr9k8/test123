package com.manageengine.ads.fw.common.technicianaudit.constants;

public class TechnicianAuditConstants {
   public static final String TECHNICIAN_AUDIT_UI_TABLE_NAME = "ADSTechnicianAuditTable";
   public static final String KEY_TECHNICIAN_AUDIT_DEFAULT_SELECTED_FIELDS = "ads.technician_audit.default_fields";
   public static final String KEY_TECHNICIAN_AUDIT_ALL_FIELDS = "ads.technician_audit.all_fields";
   public static final String KEY_SEARCH_EXCLUDE_FIELDS = "ads.technician_audit.search_exclude_fields";
   public static final String KEY_TRUNCATABLE_FIELDS = "ads.technician_audit.truncatable_fields";
   public static final String KEY_TIME_FIELD = "ads.technician_audit.time_field";
   public static final String KEY_DEFAULT_SUCCESS_MESSAGE = "ads.technician_audit.message.success";
   public static final String KEY_DEFAULT_FAILURE_MESSAGE = "ads.technician_audit.message.failure";
   public static final String KEY_DEFAULT_ACCESS_DENIED_MESSAGE = "ads.technician_audit.message.access_denied";
   public static final String KEY_IS_TECHNICIAN_AUDIT_ENABLED = "ads.technician_audit.enabled";
   public static final String PARAM_REQUEST = "request";
   public static final String PARAM_FIELDS = "FIELDS";
   public static final String COUNT = "COUNT";
   public static final String AVAILABLE_FIELDS = "AVAILABLE_FIELDS";
   public static final String SELECTED_FIELDS = "SELECTED_FIELDS";
   public static final String USER_ROLES = "USER_ROLES";
   public static final String USERS_INFO = "USERS_INFO";
   public static final String OPERATION_PARAM_KEY = "OPERATION_PARAM_KEY";
   public static final String OPERATION_PARAM_VALUE = "OPERATION_PARAM_VALUE";
   public static final String MODULE = "MODULE";
   public static final String OPERATION_NAME = "OPERATION_NAME";
   public static final String ACTION = "ACTION";
   public static final String HANDLER_CLASS_NAME = "HANDLER_CLASS_NAME";
   public static final String STATUS = "STATUS";
   public static final String RESPONSE_KEY = "RESPONSE_KEY";
   public static final String RESPONSE_VALUE = "RESPONSE_VALUE";
   public static final String STATUS_MESSAGE = "STATUS_MESSAGE";
   public static final String PARAMS = "PARAMS";
   public static final String PARAM_NAME = "PARAM_NAME";
   public static final String REQUEST_PARAM_NAMES = "REQUEST_PARAM_NAMES";
   public static final String METHOD = "METHOD";
   public static final String METHOD_ARGS = "METHOD_ARGS";
   public static final String IS_INSTANCE_METHOD = "IS_INSTANCE_METHOD";

   public class Field {
      public static final String USER_NAME = "username";
      public static final String TIME = "time";
      public static final String PROCESS_TIME = "processtime";
      public static final String MODULE = "module";
      public static final String OPERATION = "operation";
      public static final String ACTION = "action";
      public static final String STATUS = "status";
      public static final String OLD_VALUE = "oldvalue";
      public static final String NEW_VALUE = "newvalue";
      public static final String MESSAGE = "message";
   }

   public class RequestAttribute {
      public static final String IGNORE_CURRENT_OPERATION = "ignoreCurrentOperation";
   }

   public class Status {
      public static final String SUCCESS = "Success";
      public static final String FAILURE = "Failure";
      public static final String ACCESS_DENIED = "Access Denied";
   }
}
