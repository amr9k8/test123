package com.manageengine.ads.fw.notifications.browser;

public class TableNameConstants {
   public final class ADSBROWSERNOTIFICATION {
      public static final String TABLE = "ADSBrowserNotification";
      public static final String NOTIFICATION_ID = "NOTIFICATION_ID";
      public static final String USER_ID = "USER_ID";
      public static final String USER_ROLE = "USER_ROLE";
      public static final String NOTIFICATION_TITLE = "NOTIFICATION_TITLE";
      public static final String NOTIFICATION_CONTENT = "NOTIFICATION_CONTENT";
      public static final String ICON_ID = "ICON_ID";
      public static final String ONCLICK_URL = "ONCLICK_URL";
      public static final String EXPIRY_DATE = "EXPIRY_DATE";
      public static final String TYPE_ID = "TYPE_ID";
      public static final String EXTRA_PARAMS = "EXTRA_PARAMS";
      public static final String NOTIFICATION_CENTER_ID = "NOTIFICATION_CENTER_ID";
   }

   public final class ADSBROWSERNOTIFICATIONAUDIT {
      public static final String TABLE = "ADSBrowserNotificationAudit";
      public static final String AUDIT_ID = "AUDIT_ID";
      public static final String USER_ID = "USER_ID";
      public static final String STATUS = "STATUS";
      public static final String IS_SHOWN = "IS_SHOWN";
      public static final String IS_CLICKED = "IS_CLICKED";
      public static final String SHOWN_COUNT = "SHOWN_COUNT";
      public static final String AVAILABLE_TIME = "AVAILABLE_TIME";
      public static final String NOTIFICATION_ID = "NOTIFICATION_ID";
   }

   public final class ADSBROWSERNOTIFICATIONCENTER {
      public static final String TABLE = "ADSBrowserNotificationCenter";
      public static final String NOTIFICATION_NAME = "NOTIFICATION_NAME";
      public static final String NOTIFICATION_ID = "NOTIFICATION_ID";
      public static final String IMPL_CLASS = "IMPL_CLASS";
      public static final String IS_ENABLED = "IS_ENABLED";
   }

   public final class ADSBROWSERNOTIFICATIONTYPES {
      public static final String TABLE = "ADSBrowserNotificationTypes";
      public static final String TYPE_ID = "TYPE_ID";
      public static final String NOTIFICATION_TYPE = "NOTIFICATION_TYPE";
      public static final String IS_SILENT = "IS_SILENT";
      public static final String BUFFER_TIME = "BUFFER_TIME";
      public static final String IS_REPEATABLE = "IS_REPEATABLE";
      public static final String NOTIFICATION_START_TIME = "NOTIFICATION_START_TIME";
      public static final String NOTIFICATION_END_TIME = "NOTIFICATION_END_TIME";
   }

   public final class ADSNOTIFICATONICONINFO {
      public static final String TABLE = "ADSNotificationIconInfo";
      public static final String ICON_ID = "ICON_ID";
      public static final String ICON_TYPE = "ICON_TYPE";
      public static final String ICON_URL = "ICON_URL";
   }
}
