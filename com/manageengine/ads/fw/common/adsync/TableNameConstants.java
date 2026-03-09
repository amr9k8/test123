package com.manageengine.ads.fw.common.adsync;

public class TableNameConstants {
   public class ADSADAttributeDetails {
      public static final String TABLE_NAME = "ADSADAttributeDetails";
      public static final String ATTRIB_ID = "ATTRIB_ID";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String SYNC_IN_MULTI_DC = "SYNC_IN_MULTI_DC";
      public static final String ATTRIB_COLUMN_NAME = "ATTRIB_COLUMN_NAME";
   }

   public class ADSADComputerGeneralDetails {
      public static final String TABLE_NAME = "ADSADComputerGeneralDetails";
   }

   public class ADSADContactGeneralDetails {
      public static final String TABLE_NAME = "ADSADContactGeneralDetails";
   }

   public class ADSADGroupGeneralDetails {
      public static final String TABLE_NAME = "ADSADGroupGeneralDetails";
      public static final String SID_STRING = "SID_STRING";
      public static final String OBJECT_GUID = "OBJECT_GUID";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String GROUP_NAME = "GROUP_NAME";
   }

   public class ADSADOUGeneralDetails {
      public static final String TABLE_NAME = "ADSADOUGeneralDetails";
      public static final String DOMAIN_ID = "DOMAIN_ID";
      public static final String IS_DELETED = "IS_DELETED";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String DISTINGUISHED_NAME = "DISTINGUISHED_NAME";
      public static final String OBJECT_GUID = "OBJECT_GUID";
      public static final String NAME = "NAME";
   }

   public class ADSADObjectMultiValueTables {
      public static final String OBJECT_ID = "OBJECT_ID";
      public static final String TABLE_NAME = "ADSADObjectMultiValueTables";
   }

   public class ADSADObjects {
      public static final String OBJECT_ID = "OBJECT_ID";
      public static final String TABLE_NAME = "ADSADObjects";
      public static final String OBJECT_CLASS = "OBJECT_CLASS";
      public static final String BASE_TABLE_NAME = "BASE_TABLE_NAME";
   }

   public class ADSADOtherObjectGeneralDetails {
      public static final String TABLE_NAME = "ADSADOtherObjectGeneralDetails";
   }

   public class ADSADSyncAudit {
      public static final String TABLE_NAME = "ADSADSyncAudit";
      public static final String DOMAIN_NAME = "DOMAIN_NAME";
      public static final String SYNC_START_TIME = "SYNC_START_TIME";
      public static final String SYNC_END_TIME = "SYNC_END_TIME";
      public static final String LAST_METHOD_USED = "LAST_METHOD_USED";
      public static final String IS_FULL_SYNC = "IS_FULL_SYNC";
      public static final String IS_OTHER_OBJS_SYNC = "IS_OTHER_OBJS_SYNC";
      public static final String STATUS_MESSAGE = "STATUS_MESSAGE";
   }

   public class ADSADSyncObjAttributes {
      public static final String TABLE_NAME = "ADSADSyncObjAttributes";
      public static final String OBJECT_ID = "OBJECT_ID";
      public static final String ATTRIB_LDAP_NAME = "ATTRIB_LDAP_NAME";
   }

   public class ADSADSyncObjVsReportTypes {
      public static final String TABLE_NAME = "ADSADSyncObjVsReportTypes";
      public static final String REPORT_TYPE = "REPORT_TYPE";
      public static final String OBJECT_ID = "OBJECT_ID";
   }

   public class ADSADSyncObjects {
      public static final String TABLE_NAME = "ADSADSyncObjects";
      public static final String PRIORITY_ID = "PRIORITY_ID";
      public static final String IS_FULL_REFRESEH_ENABLED = "IS_FULL_REFRESEH_ENABLED";
      public static final String IS_ENABLED = "IS_ENABLED";
      public static final String OBJECT_TYPE = "OBJECT_TYPE";
      public static final String DOMAIN_ID = "DOMAIN_ID";
      public static final String OBJECT_ID = "OBJECT_ID";
      public static final String SEARCH_STRING = "SEARCH_STRING";
      public static final String BASE_DN = "BASE_DN";
      public static final String SEARCH_PREFERENCE = "SEARCH_PREFERENCE";
      public static final String IS_FUNCTIONAL_LEVEL_BASED = "IS_FUNCTIONAL_LEVEL_BASED";
      public static final String OBJECT_CLASS = "OBJECT_CLASS";
   }

   public class ADSADSyncResults {
      public static final String TABLE_NAME = "ADSADSyncResults";
      public static final String MULTI_DC_TABLE_NAME = "ADSADSyncMultiDCResults";
      public static final String AD_SYNC_ID = "AD_SYNC_ID";
      public static final String OBJECT_ID = "OBJECT_ID";
      public static final String OBJECT_TYPE = "OBJECT_TYPE";
      public static final String DC_NAME = "DC_NAME";
      public static final String BASE_DN = "BASE_DN";
      public static final String COOKIE_VALUE = "COOKIE_VALUE";
      public static final String COOKIE_DC_NAME = "COOKIE_DC_NAME";
      public static final String USN_DC_NAME = "USN_DC_NAME";
      public static final String USN_VALUE = "USN_VALUE";
      public static final String LAST_METHOD_USED = "LAST_METHOD_USED";
      public static final String INVOCATION_ID = "INVOCATION_ID";
      public static final String FULL_REFRESHED_TIME = "FULL_REFRESHED_TIME";
      public static final String TEMP_TABLE_NAME = "TABLE_NAME";
   }

   public class ADSADSyncSettings {
      public static final String TABLE_NAME = "ADSADSyncSettings";
      public static final String DATA_SYNC_ID = "DATA_SYNC_ID";
      public static final String SYNC_RETRIEVAL_METHOD = "SYNC_RETRIEVAL_METHOD";
      public static final String FULL_REFRESH_INTERVAL = "FULL_REFRESH_INTERVAL";
      public static final String FULL_REFRESH_UNIT_OF_TIME = "FULL_REFRESH_UNIT_OF_TIME";
      public static final String OTHER_OBJ_REFRESH_INTERVAL = "OTHER_OBJ_REFRESH_INTERVAL";
      public static final String OTHER_OBJ_UNIT_OF_TIME = "OTHER_OBJ_UNIT_OF_TIME";
      public static final String LISTENER_IMPL_CLASS_NAME = "LISTENER_IMPL_CLASS_NAME";
      public static final String ENABLE_AUDIT = "ENABLE_AUDIT";
   }

   public class ADSADSynchronization {
      public static final String TABLE_NAME = "ADSADSynchronization";
      public static final String DOMAIN_NAME = "DOMAIN_NAME";
      public static final String DATA_SYNC_ID = "DATA_SYNC_ID";
      public static final String AD_SYNC_ID = "AD_SYNC_ID";
      public static final String DEFAULT_OBJS_REFRESHED_TIME = "DEFAULT_OBJS_REFRESHED_TIME";
      public static final String OTHER_OBJS_REFRESHED_TIME = "OTHER_OBJS_REFRESHED_TIME";
      public static final String FULL_REFRESHED_TIME = "FULL_REFRESHED_TIME";
   }

   public class ADSADUserGeneralDetails {
      public static final String TABLE_NAME = "ADSADUserGeneralDetails";
   }

   public class RangedAttrTableName {
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String MEMBERS_TABLE = "ADSADLinkedAttrMemberDetails";
      public static final String FRNT_LINK_OBJ_ID = "FRONTLINK_OBJECT_ID";
      public static final String BACK_LINK_OBJ_ID = "BACKLINK_OBJECT_ID";
      public static final String IS_PRIMARY_GROUP_LINK = "IS_PRIMARY_GROUP_LINK";
      public static final String BACKLINK_OBJECT_TYPE_ID = "BACKLINK_OBJECT_TYPE_ID";
      public static final String FRONTLINK_OBJECT_TYPE_ID = "FRONTLINK_OBJECT_TYPE_ID";
      public static final String BACKLINK_OBJECT_DN = "BACKLINK_OBJECT_DN";
      public static final String PRIMARY_GROUP_ID = "primaryGroupID";
      public static final String ADS_LINKTYPE_TABLE = "ADSADLinkTypeVsLinkTableName";
   }
}
