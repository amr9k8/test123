package com.manageengine.ads.fw.common.logtypefields;

public class TableNameConstants {
   public final class ADSFIELDS {
      public static final String TABLE = "ADSFields";
      public static final String FIELD_ID = "FIELD_ID";
      public static final String NAME = "NAME";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
      public static final String IS_PREDEFINED = "IS_PREDEFINED";
      public static final String FIELD_TYPE_ID = "FIELD_TYPE_ID";
      public static final String RUN_TIME_TYPE_ID = "RUN_TIME_TYPE_ID";
      public static final String FIELD_TYPE = "FIELD_TYPE";
      public static final String RUN_TIME_TYPE = "RUN_TIME_TYPE";
   }

   public final class ADSFIELDTYPES {
      public static final String TABLE = "ADSFieldTypes";
      public static final String FIELD_TYPE_ID = "FIELD_TYPE_ID";
      public static final String FIELD_TYPE = "FIELD_TYPE";
      public static final String FIELD_TYPE_CLIENT_ID = "FIELD_TYPE_CLIENT_ID";
   }

   public final class ADSFIELD_COMPARATORS {
      public static final String TABLE = "ADSFieldComparators";
      public static final String COMPARATOR_ID = "COMPARATOR_ID";
      public static final String COMPARATOR_CLIENT_ID = "COMPARATOR_CLIENT_ID";
      public static final String COMPARATOR = "COMPARATOR";
      public static final String COMPARATOR_TEXT = "COMPARATOR_TEXT";
      public static final String ORDER = "ORDER";
   }

   public final class ADSFIELD_RUNTIME_TYPES {
      public static final String TABLE = "ADSFieldRunTimeTypes";
      public static final String RUN_TIME_TYPE_ID = "RUN_TIME_TYPE_ID";
      public static final String RUN_TIME_TYPE = "RUN_TIME_TYPE";
      public static final String RUN_TIME_TYPE_CLIENT_ID = "RUN_TIME_TYPE_CLIENT_ID";
   }

   public final class ADSFIELD_RUNTIME_TYPES_VS_COMPARATOR {
      public static final String TABLE = "ADSFieldRunTimeTypeVsComparator";
   }

   public final class ADSFIELD_VALUE_PROVIDERS {
      public static final String TABLE = "ADSFieldsVsValueProviders";
      public static final String VALUE_PROVIDER_ID = "VALUE_PROVIDER_ID";
      public static final String FIELD_ID = "FIELD_ID";
      public static final String VALUE_PROVIDER_CLASS = "VALUE_PROVIDER_CLASS";
   }

   public final class ADSLOGTYPEFIELDVALUEOPTIONS {
      public static final String TABLE = "ADSLogTypeFieldValueOptions";
      public static final String MAP_ID = "MAP_ID";
      public static final String INDEX_VALUE = "INDEX_VALUE";
      public static final String VIEW_VALUE = "VIEW_VALUE";
      public static final String PRIORITY = "PRIORITY";
   }

   public final class ADSLOGTYPES {
      public static final String TABLE = "ADSLogTypes";
      public static final String LOGTYPE_ID = "LOGTYPE_ID";
      public static final String NAME = "NAME";
      public static final String IS_PREDEFINED = "IS_PREDEFINED";
      public static final String PRIORITY = "PRIORITY";
      public static final String SERVER_VALUE = "SERVER_VALUE";
   }

   public final class ADSLOGTYPEVSFIELDS {
      public static final String TABLE = "ADSLogTypeVsFields";
      public static final String MAP_ID = "MAP_ID";
      public static final String LOGTYPE_ID = "LOGTYPE_ID";
      public static final String FIELD_ID = "FIELD_ID";
      public static final String IS_VIEW_FIELD = "IS_VIEW_FIELD";
      public static final String PRIORITY = "PRIORITY";
      public static final String IS_INDEXED_FIELD = "IS_INDEXED_FIELD";
   }
}
