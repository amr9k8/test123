package com.manageengine.ads.fw.common.technicianaudit.constants;

public class TableNameConstants {
   public static class ADSActionTypes {
      public static final String TABLE = "ADSActionTypes";
      public static final String TYPE_ID = "TYPE_ID";
      public static final String TYPE_NAME = "TYPE_NAME";
   }

   public static class ADSActionVsAPI {
      public static final String TABLE = "ADSActionVsAPI";
      public static final String ACTION_ID = "ACTION_ID";
      public static final String API_ID = "API_ID";
   }

   public static class ADSActions {
      public static final String TABLE = "ADSActions";
      public static final String ACTION_ID = "ACTION_ID";
      public static final String ACTION_NAME = "ACTION_NAME";
      public static final String ACTION_TYPE_ID = "ACTION_TYPE_ID";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
   }

   public static class ADSProductAPIs {
      public static final String TABLE = "ADSProductAPIs";
      public static final String API_ID = "API_ID";
      public static final String API_URL = "API_URL";
      public static final String MTCALL_NAME = "MTCALL_NAME";
      public static final String MTCALL_VALUE = "MTCALL_VALUE";
   }

   public static class ADSTechnicianAuditActionParams {
      public static final String TABLE = "ADSTechnicianAuditActionParams";
      public static final String PARAM_ID = "PARAM_ID";
      public static final String ACTION_ID = "ACTION_ID";
      public static final String PARAM_NAME = "PARAM_NAME";
      public static final String REQUEST_PARAM_NAMES = "REQUEST_PARAM_NAMES";
      public static final String METHOD = "METHOD";
      public static final String METHOD_ARGS = "METHOD_ARGS";
      public static final String IS_INSTANCE_METHOD = "IS_INSTANCE_METHOD";
   }

   public static class ADSTechnicianAuditActionStatus {
      public static final String TABLE = "ADSTechnicianAuditActionStatus";
      public static final String STATUS_ID = "STATUS_ID";
      public static final String ACTION_ID = "ACTION_ID";
      public static final String STATUS = "STATUS";
      public static final String RESPONSE_KEY = "RESPONSE_KEY";
      public static final String RESPONSE_VALUE = "RESPONSE_VALUE";
      public static final String STATUS_MESSAGE = "STATUS_MESSAGE";
   }

   public static class ADSTechnicianAuditModuleVsActions {
      public static final String TABLE = "ADSTechnicianAuditModuleVsActions";
      public static final String MODULE_ID = "MODULE_ID";
      public static final String ACTION_ID = "ACTION_ID";
   }

   public static class ADSTechnicianAuditModules {
      public static final String TABLE = "ADSTechnicianAuditModules";
      public static final String MODULE_ID = "MODULE_ID";
      public static final String MODULE_NAME = "MODULE_NAME";
      public static final String HANDLER_CLASS_NAME = "HANDLER_CLASS_NAME";
   }

   public static class ADSTechnicianAuditUserVsFields {
      public static final String TABLE = "ADSTechnicianAuditUserVsFields";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String USER_ID = "USER_ID";
      public static final String SELECTED_FIELDS = "SELECTED_FIELDS";
   }
}
