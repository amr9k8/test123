package com.manageengine.ads.fw.dbsync;

public class TableNameConstants {
   public static final String BATCH_UPDATE = "BATCH_UPDATE";
   public static final String IS_ENABLED = "IS_ENABLED";

   public static final class ADSDBSYNCDISTRIBUTION {
      public static final String TABLE = "ADSDBSyncDistribution";
      public static final String DISTRIBUTION_ID = "DISTRIBUTION_ID";
   }

   public final class ADSDBSYNCEVENTS {
      public static final String TABLE = "ADSDBSyncEvents";
      public static final String EVENT_ID = "EVENT_ID";
      public static final String EVENT = "EVENT";
      public static final String ROW = "ROW";
      public static final String ROW_ID = "ROW_ID";
   }

   public final class ADSDBSYNCPARAMS {
      public static final String TABLE = "ADSDBSYNCPARAMS";
      public static final String BATCH_SYNC_EVENT_COUNT = "BATCH_SYNC_EVENT_COUNT";
      public static final String BATCH_SYNC_ROW_COUNT = "BATCH_SYNC_ROW_COUNT";
      public static final String BATCH_SYNC_MODULES = "BATCH_SYNC_MODULES";
   }

   public final class ADSDBSYNCROWUNIQUECOLUMNS {
      public static final String TABLE = "ADSDBSyncRowUniqueColumns";
      public static final String PARAM_NAME = "PARAM_NAME";
      public static final String PARAM_VALUE = "PARAM_VALUE";
      public static final String ROW_ID = "ROW_ID";
   }

   public static final class ADSDBSyncDistribution {
      public static final String TABLE = "ADSDBSyncDistribution";
      public static final String DISTRIBUTION_ID = "DISTRIBUTION_ID";
      public static final String PRODUCT_ID = "PRODUCT_ID";
      public static final String LAST_EVENT_ID = "LAST_EVENT_ID";
   }

   public static final class ADSDBSyncSubscription {
      public static final String TABLE = "ADSDBSyncSubscription";
      public static final String SUBSCRIPTION_ID = "SUBSCRIPTION_ID";
      public static final String PRODUCT_ID = "PRODUCT_ID";
      public static final String LAST_EVENT_ID = "LAST_EVENT_ID";
   }
}
