package com.manageengine.idmf.fw.iamapps.server.scim;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class IDMSCIMConstants {
   public static final Long BEARER_AUTH_TYPE = 1L;
   public static final Long BASIC_AUTH_TYPE = 2L;
   public static final Long KEY_VAL_PAIR_AUTH_TYPE = 3L;
   public static final Long CREATE_USER_BIT = 1L;
   public static final Long DELETE_USER_BIT = 8L;
   public static final Long UPDATE_USER_BIT = 2L;
   public static final String IS_SCIM_ENABLED = "IS_SCIM_ENABLED";
   public static final String IS_SCIM_VERIFIED = "IS_SCIM_VERIFIED";
   public static final String SCIM_SUPPORTED_OPERATIONS_BIT = "SUPPORTED_SCIM_OPERATIONS_BIT";
   public static final String IS_CREATE_USER = "IS_CREATE_USER";
   public static final String IS_DELETE_USER = "IS_DELETE_USER";
   public static final String SCIM_API_URL = "SCIM_API_URL";
   public static final String SCIM_API_KEY = "SCIM_API_KEY";
   public static final String SCIM_VERSION = "SCIM_VERSION";
   public static final String SUPPORTED_SCIM_OPERATIONS_BIT = "SUPPORTED_SCIM_OPERATIONS_BIT";
   public static final String AUTH_METHOD_TYPE = "AUTH_METHOD_TYPE";
   public static final String CONTENT_TYPE = "CONTENT_TYPE";
   public static final String ACCEPT_TYPE = "ACCEPT_TYPE";
   public static final String SCIM_DEFAULT_ATTRIBUTE = "SCIM_DEFAULT_ATTRIBUTE";
   public static final String SCIM_IDENTIFIER = "SCIM_IDENTIFIER";
   public static final String REQUEST_END_POINT = "REQUEST_END_POINT";
   public static final String REQUEST_JSON_DATA = "REQUEST_JSON_DATA";
   public static final String REQUEST_ID = "REQUEST_ID";
   public static final String START_INDEX_PARAM = "START_INDEX_PARAM";
   public static final String USERS_END_POINT = "Users";
   public static final String GROUPS_END_POINT = "Groups";
   public static final String FORWARD_SLASH = "/";
   public static final String SCIM_VERSION_1 = "V1";
   public static final String SCIM_VERSION_11 = "V11";
   public static final String SCIM_VERSION_2 = "V2";
   public static final String SCHEMAS_V1 = "urn:scim:schemas:core:1.0";
   public static final String SCHEMAS_V11 = "urn:scim:schemas:core:1.1";
   public static final String SCHEMAS_V2 = "urn:ietf:params:scim:schemas:core:2.0:User";
   public static final String FILTER_USER_NAME = "FILTER_USER_NAME";
   public static final String DEFAULT = "DEFAULT";
   public static final String SCIM_ERROR = "SCIM_ERROR_";
   public static final Integer RATE_LIMIT = 429;
   public static final Long SERVER_DOWN = 500L;
   public static final String MAX_LICENSE_COUNT = "MAX_LICENSE_COUNT";
   public static final String[] SCIM_CONFIG_PROPS = new String[]{
      "IS_SCIM_VERIFIED", "IS_SCIM_ENABLED", "SCIM_API_URL", "AUTH_METHOD_TYPE", "SCIM_VERSION", "SUPPORTED_SCIM_OPERATIONS_BIT", "MAX_LICENSE_COUNT"
   };
   public static final String[] SCIM_EDITABLE_CONFIG_PROPS = new String[]{
      "SCIM_API_URL", "AUTH_METHOD_TYPE", "SCIM_VERSION", "SCIM_DEFAULT_ATTRIBUTE", "IS_SCIM_VERIFIED", "IS_SCIM_ENABLED", "MAX_LICENSE_COUNT"
   };
   public static final String[] SCIM_CLIENT_CONFIG_PROPS = new String[]{"MAX_LICENSE_COUNT"};
   public static final String[] SCIM_DEFAULT_REPLACEABLE_PROPS = new String[]{"SCIM_API_URL", "AUTH_METHOD_TYPE", "SCIM_VERSION", "SCIM_DEFAULT_ATTRIBUTE"};
   public static final Long[] SCIM_DEFAULT_PROVISIONING_VALUE = new Long[]{CREATE_USER_BIT, UPDATE_USER_BIT, DELETE_USER_BIT};
   public static final List<Integer> SCIM_POSSIBLE_ERRORS = new ArrayList<>(Arrays.asList(400, 401, 408, 409, RATE_LIMIT, 500));
   public static final String SCIM_JSON_CONTENT_TYPE = "application/scim+json";

   public static class ProvisioningStatus {
      public static final Long PENDING = 1L;
      public static final Long SUCCESS = 2L;
      public static final Long FAILURE = 3L;
      public static final Long CREATE_OPTION_DISABLED = 4L;
      public static final Long USER_EXISTS = 5L;
      public static final Long INVALID_EMAIL_ID = 6L;
   }
}
