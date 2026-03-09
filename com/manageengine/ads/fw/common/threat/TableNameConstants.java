package com.manageengine.ads.fw.common.threat;

public class TableNameConstants {
   public static class ADSThreatAnalyticsFeeds {
      public static final String TABLE = "ADSThreatAnalyticsFeeds";
      public static final String ANALYTICS_FEED_ID = "ANALYTICS_FEED_ID";
      public static final String ANALYTICS_FEED_SERVER_ID = "ANALYTICS_SERVER_ID";
      public static final String ANALYTICS_FEED_TYPE = "ANALYTICS_FEED_TYPE";
      public static final String ANALYTICS_FEED_VERSION = "ANALYTICS_FEED_VERSION";
      public static final String ANALYTICS_FEED_CURRENT_FULL_VERSION = "ANALYTICS_FEED_CURRENT_FULL_VERSION";
      public static final String ANALYTICS_FEED_LOADED_PART_FILES = "ANALYTICS_FEED_LOADED_PART_FILES";
      public static final String ANALYTICS_FEED_FILE_META = "ANALYTICS_FEED_FILE_META";
   }

   public static class ADSThreatAnalyticsServers {
      public static final String TABLE = "ADSThreatAnalyticsServers";
      public static final String ANALYTICS_SERVER_ID = "ANALYTICS_SERVER_ID";
      public static final String ANALYTICS_SERVER_PROVIDER_ID = "ANALYTICS_SERVER_PROVIDER_ID";
      public static final String ANALYTICS_SERVER_STATUS = "ANALYTICS_SERVER_STATUS";
   }

   public static class ADSThreatCreatorFileInfo {
      public static final String TABLE = "ADSThreatCreatorFileInfo";
      public static final String FILE_ID = "FILE_ID";
      public static final String FILE_NAME = "FILE_NAME";
      public static final String FILE_TIME = "FILE_TIME";
   }
}
