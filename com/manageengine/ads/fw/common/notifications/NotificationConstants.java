package com.manageengine.ads.fw.common.notifications;

public interface NotificationConstants {
   String NOTIFICATION_MESSAGE = "MESSAGE";
   String NOTIFICATION_ICON = "ICON";
   String NOTIFICATION_ICON_URL = "ICON_URL";
   String NOTIFICATION_ACTION_TEXT = "ACTION_TEXT";
   String NOTIFICATION_ACTION = "ACTION";
   String NOTIFICATION_ACTION_PARAM = "PARAM";
   String NOTIFICATION_PARAMS = "NOTIFICATION_PARAMS";
   String NOTIFICATION_DISABLE_IF_EXIST = "DISABLE_IF_EXIST";
   String NOTIFICATION_IS_DISMISSABLE = "IS_DISMISSABLE";
   String NOTIFICATION_DISABLE_MESSAGE_ENCODE = "DISABLE_MSG_ENCODE";
   String MAIL_SETTINGS = "ADSMailSettings";
   String DISKSPACE_CONFIGURATION = "ADSProductParams";
   String ADSPRODUCTPARAMS = "ADSProductParams";
   String NOTIFICATION_CENTER = "ADSNotificationCenter";
   String USER_MAPPING = "ADSUserVsNotification";
   String ROLE_MAPPING = "ADSRoleVsNotification";
   String USER_ROLE_MAPPING = "ADSUserRoleVsNotification";
   String ADS_ACTION_NOTIFICATION_MAPPING = "ADSActionVsNotification";
   String ADS_ROLES = "ADSRoles";
   String ADS_ROLE_VS_ACTIONS = "ADSRoleVsActions";
   String RUMTABLE = "ADSRUMPatchDetails";
   String ADS_NOTIFICATION_ICON_INFO = "ADSNotificationIconInfo";
   String ICON_ID = "ICON_ID";
   String ICON_URL = "ICON_URL";
   String ICON_TYPE = "ICON_TYPE";
   String TYPE = "TYPE";
   String IS_BROWSER_NOTIFICATION_ENABLED = "IS_BROWSER_NOTIFICATION_ENABLED";
   String USER_ID = "USER_ID";
   String ROLE_ID = "ROLE_ID";
   String ACTION_ID = "ACTION_ID";
   String NOTIFICATION_ID = "NOTIFICATION_ID";
   String PRODUCT_ID = "PRODUCT_ID";
   String DOWN_STATUS = "DOWN_STATUS";
   String TRESHOLD_VALUE = "DISK_SPACE_THRESHOLD_VALUE";
   String ENABLE_STATUS = "IS_ENABLED";
   String IS_CRITICAL = "IS_CRITICAL";
   String NOTIFICATION_NAME = "NOTIFICATION_NAME";
   String IMPLEMENTATION_CLASS = "IMPL_CLASS";
   String SYSTEM_NOTIFICATION = "SYSTEM_NOTIFICATION";
   String ACTION_MTCALL = "ACTION_MTCALL";
   String NOTIFICATION_HEADER = "NOTIFICATION_HEADER";
   String HTTP_SESSION = "HTTP_SESSION";
   String LAST_SHOWN_DOWNTIME_NOTIFICATION = "LAST_SHOWN_DOWNTIME_NOTIFICATION";
   String IS_NOTIFICATION_AVAILABLE = "isNotificationAvailable";
   String GET_NOTIFICATION = "getNotification";
   String SET_NOTIFICATION = "setNotification";
   String NOTIFICATION_ACTION_METHOD = "notificationAction";
   String INSTANCE_METHOD = "getInstance";
   int GLOBAL_NOTIFICATION_TYPE = 1;

   public static enum Icon {
      NORMAL,
      WARNING,
      CRITICAL;
   }

   public static enum Priority {
      LOW,
      NORMAL,
      HIGH;
   }
}
