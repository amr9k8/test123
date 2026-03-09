package com.manageengine.ads.fw.common.api;

import java.util.Properties;

public class RestAPIErrorHandlerImpl implements RestAPIErrorHandler {
   public static final String NO_PRODUCT_CONFIGURED = "00000001";
   public static final String SERVICE_UNAVILABLE = "00000002";
   public static final String HSKEY_AUTH_FAILED = "00000003";
   public static final String NO_USER_FOUND = "00000004";
   public static final String NO_DOMAIN_ACCESS = "00000005";
   public static final String API_NOT_FOUND = "00000006";
   public static final String INVALID_PARAMS = "00000007";
   public static final String USER_NOT_AUTH = "00000008";
   public static final String API_NOT_AUTH = "00000009";
   public static final String DOMAIN_NOT_FOUND = "00000010";
   public static final String CONNECTION_TIMED_OUT = "00000011";
   public static final String SSL_HANDSHAKE_EXCEPTION = "00000012";
   public static final String USER_IS_DISABLED = "00000013";
   public static final String URL_RESTRICTED_FOR_DEMO = "00000014";
   public static final String ORG_NOT_FOUND = "00000015";
   public static final String ORG_NOT_INITIALIZED = "00000016";

   @Override
   public Properties getErrorProperties(String errorCode) {
      return null;
   }

   @Override
   public Properties getErrorProperties(String errorCode, Properties params) {
      return null;
   }
}
