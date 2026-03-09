package com.manageengine.ads.fw.integration;

import com.manageengine.ads.fw.util.CommonUtil;

public interface IntegrationConstants {
   String ADSPRODUCTS_TABLE = "ADSProducts";
   String ADSPRODUCTSDETAILS_TABLE = "ADSProductDetails";
   String ADSDBSYNCSUBSCRIPTION_TABLE = "ADSDBSyncSubscription";
   String ADSPRODUCTPROMOTION_TABLE = "ADSProductPromotions";
   String ADSPRODUCTPROMOTIONLINKS_TABLE = "ADSProductPromotionLinks";
   String ADSPRODUCTINFOS_TABLE = "ADSProductInfos";
   String PRODUCT_ID = "PRODUCT_ID";
   String PROMOTION_ID = "PROMOTION_ID";
   String INTEGRATED_PRODUCT_NAME = CommonUtil.getProductName();
   String CUSTOM_LOGO_LOCATION = "images/custom_logos/";
   String PRIORITY_ID = "PRIORITY_ID";
   String DEFAULT_CUSTOM_ICON_STYLE = "myapp";
   String DEFAULT_CONTEXT = "DEFAULT_CONTEXT";
   String CONTEXT = "CONTEXT";
   String PRODUCT_NAME = "PRODUCT_NAME";
   String IS_PRIMARY_PRODUCT = "IS_PRIMARY_PRODUCT";
   String IS_CUSTOM_APP = "IS_CUSTOM_APP";
   Integer MAX_LOGO_LENGTH = 250;
   String REMIND_LATER = "REMIND_LATER";
   String DO_NOT_RECOMMEND = "DO_NOT_RECOMMEND";
   String DEFAULT_USERNAME = "admin";
   String DEFAULT_PASSWORD = "admin";
   String ERROR_NO_PRODUCT_CONFIGURED = "ads.admin.integration_settings.sync_now.no_product_configured";
   String ERROR_SERVICE_UNAVAILABLE = "ads.admin.integration_settings.sync_now.service_unavailable";
   String ERROR_HSKEY_AUTHFAILED = "ads.admin.integration_settings.sync_now.hskey_auth_failed";
   String ERROR_NO_USER_FOUND = "ads.admin.integration_settings.sync_now.no_user_found";
   String ERROR_NO_DOMAIN_ACCESS = "ads.admin.integration_settings.sync_now.no_domain_access";
   String ERROR_API_NOT_FOUND = "ads.admin.integration_settings.sync_now.api_not_found";
   String ERROR_API_INVALID_PARAMS = "ads.admin.integration_settings.sync_now.invalid_params";
   String ERROR_USER_NOT_AUTHORIZED = "ads.admin.integration_settings.sync_now.user_not_authorized";
   String ERROR_API_NOT_AUTHORIZED = "ads.admin.integration_settings.sync_now.api_not_authorized";
   String ERROR_DOMAIN_NOT_FOUND = "ads.admin.integration_settings.sync_now.domain_not_found";
   String ERROR_CONNECTION_TIMEOUT = "ads.admin.integration_settings.sync_now.connection_problem";
   String ERROR_SYNC_NOW_UNEXPECTED = "ads.admin.integration_settings.sync_now.unexpected_error";
   String ERROR_NETWORK_ERROR = "ads.admin.integration_settings.sync_now.connection_problem";
   String ERROR_INTEGRATION_FAILED = "ads.admin.integration_settings.message.failed_integrate";

   public static final class HEALTH_DATA {
      public static final String BUILD_NO = "BUILD_NUMBER";
      public static final String ERROR_BUILD_NO = "-";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
      public static final String PRODUCT_NAME = "PRODUCT_NAME";
      public static final String STATUS = "STATUS";

      public static final class COMPONENT_STATUS {
         public static final String UP = "UP";
         public static final String DOWN = "DOWN";
      }
   }

   public static final class ProductSettings {
      public static final String HOST = "HOST";
      public static final String PORT = "PORT";
      public static final String PROTOCOL = "PROTOCOL";
      public static final String CONTEXT = "CONTEXT";
      public static final String UPDATE_TYPE = "UPDATE_TYPE";
      public static final String IS_ENABLED = "IS_ENABLED";
      public static final String USERNAME = "USERNAME";
      public static final String PASSWORD = "PASSWORD";
      public static final String INTEGRATED_PRODUCT_NAME = "INTEGRATED_PRODUCT_NAME";
      public static final String REQUEST_SCHEME = "REQUEST_SCHEME";
      public static final String REQUEST_PORT = "REQUEST_PORT";
      public static final String REQUEST_SERVER_NAME = "REQUEST_SERVER_NAME";
      public static final String REQUEST_CONTEXT = "REQUEST_CONTEXT";
      public static final String PRODUCT_ID = "PRODUCT_ID";
      public static final String MTCALL = "mTCall";
      public static final String VERSION_DETAILS = "VERSION_DETAILS";
      public static final String SEQUENCE_ID = "SEQUENCE_ID";
      public static final String ADDITIONAL_PARAMS = "ADDITIONAL_PARAMS";
   }

   public static final class STATUS {
      public static final String ERROR_STATUS = "eSTATUS";
      public static final String SUCCESS_STATUS = "sSTATUS";
      public static final String MESSAGE = "STATUS_MESSAGE";
   }

   public static final class UPDATE_TYPE {
      public static final String SAVE = "save";
      public static final String UDPATE = "update";
      public static final String REMOVE = "remove";
   }
}
