package com.manageengine.ads.fw.util;

public class TableNameConstants {
   public static class ADSFEATURES {
      public static final String TABLE = "ADSFeatures";
      public static final String PRODUCT_ID = "PRODUCT_ID";
      public static final String FEATURE_NAME = "FEATURE_NAME";
      public static final String IS_ENABLED = "IS_ENABLED";
      public static final String DB_SYNC_MODULE_NAME = "DB_SYNC_MODULE_NAME";
      public static final String IS_DB_SYNC_ENABLED = "IS_DB_SYNC_ENABLED";

      public static class MSSP_SUPPORT {
         public static final String FEATURE = "MSSP_SUPPORT";
      }
   }

   public static final class ADSFEATUREVERSIONS {
      public static final String TABLE = "ADSFeatureVersions";
      public static final String FEATURE_NAME = "FEATURE_NAME";
   }

   public static final class ADSPRODUCTDETAILS {
      public static final String TABLE = "ADSProductDetails";
      public static final String IS_INTEGRATED = "IS_INTEGRATED";
   }

   public static final class ADSPRODUCTINFOS {
      public static final String TABLE = "ADSProductInfos";
      public static final String IS_ACTIVATED = "IS_ACTIVATED";
      public static final String PRODUCT_ID = "PRODUCT_ID";
      public static final String GUID = "GUID";
   }

   public static final class FW_PRODUCT_ACCESS_HOST_DETAILS {
      public static final String TABLE = "FwProductAccessHostDetails";
      public static final String PRODUCT_ID = "PRODUCT_ID";
      public static final String HOST_NAME = "HOST_NAME";
      public static final String LAST_USED_TIME = "LAST_USED_TIME";
      public static final String IS_CUSTOM = "IS_CUSTOM";
      public static final String SYNC_FEATURE_NAME = "FW_PRODUCT_ACCESS_HOSTS_SYNC";
   }
}
