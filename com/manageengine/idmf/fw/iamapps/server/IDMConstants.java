package com.manageengine.idmf.fw.iamapps.server;

import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class IDMConstants {
   private static final Logger LOGGER = Logger.getLogger(IDMConstants.class.getName());
   public static final String IDM_MODULES = "IDMFModules";
   public static final String IDM_APPLICATIONS_TABLE = "IDMFApplications";
   public static final String IDM_APPLICATIONS_PROP_TABLE = "IDMFApplicationProps";
   public static final String IDM_APPLICATIONS_CONF_TABLE = "IDMFAppConfig";
   public static final String IDM_APPLICATIONS_CONF_PARAMS_TABLE = "IDMFAppConfigParams";
   public static final String IDM_APPLICATIONS_CATEGORY_TABLE = "IDMFApplicationsCategory";
   public static final String IDM_APPLICATIONS_UI_FIELD_TABLE = "IDMFApplicationsUIFields";
   public static final String IDM_SAML_PROPS_TABLE = "IDMFSamlProps";
   public static final String IDM_PWD_SYNC_PROPS_TABLE = "IDMFPasswordSyncProps";
   public static final String IDM_SAML_CONFIG_PROPS_TABLE = "IDMFSamlConfigProps";
   public static final String IDM_DIR_ATTRIB_MAPPING = "IDMFDirectoryAttributeMapping";
   public static final String IDM_APP_ACC_MAPPING = "IDMFAppConfigAccLinkSettings";
   public static final String IDM_SAML_RESPONSE_ATTR_TABLE = "IDMFSAMLResponseAttributeMapping";
   public static final String IDM_APP_USER_CONFIG = "IDMFAppUserConfig";
   public static final String IDM_DIRECTORY_TYPES_TABLE = "IDMFDirectoryTypes";
   public static final String IDM_USER_PROVISIONING_MAPPING_TABLE = "IDMFUserProvisioningMapping";
   public static final String IDM_SCIM_CONFIG_PROPS_TABLE = "IDMFSCIMConfig";
   public static final String IDM_ATTRIBUTES = "IDMFAttributes";
   public static final String SSO_REQ_ID = "SSO_REQ_ID";
   public static final String SSO_MODULE = "SSO_MODULE";
   public static final String IDM_MODULE_SAML_SSO = "SAML_SSO";
   public static final String IDM_MODULE_PASSWORD_SYNC = "PASSWORD_SYNC";
   public static final String IDM_MODULE_SCIM = "SCIM";
   public static final String IDM_MODULE_OAUTH_SSO = "OAUTH_SSO";
   public static final String IDM_MODULE_BOOKMARK = "BOOKMARK";
   public static final String IDM_APP_CONFIG_ID = "APP_CONFIG_ID";
   public static final String IDM_APP_ID = "APP_ID";
   public static final String IDM_APP_NAME = "APP_NAME";
   public static final String IDM_MODULE_ID = "MODULE_ID";
   public static final String IDM_MODULE_NAME = "MODULE_NAME";
   public static final String IDM_MODULE_DISPLAY_NAME = "MODULE_DISPLAY_NAME";
   public static final String IDM_MODULE_BIT = "MODULE_BIT";
   public static final String IDM_MODULE_PRIORITY = "MODULE_PRIORITY";
   public static final String IDM_MODULE_COMPONENT_PATH = "MODULE_COMPONENT_PATH";
   public static final String ENFORCE_AUTO_LINKING = "ENFORCE_AUTO_LINKING";
   public static final String IDM_PROPS_TABLE = "PROPS_TABLE_NAME";
   public static final String IDM_CATEGORY_ID = "CATEGORY_ID";
   public static final String IDM_APP_FIELD_ID = "FIELD_ID";
   public static final String IDM_APP_FIELD_NAME = "FIELD_NAME";
   public static final String IDM_APP_FIELD_DISPLAY_NAME = "FIELD_DISPLAY_NAME";
   public static final String IDM_APP_FIELD_TYPE = "FIELD_TYPE";
   public static final String IDM_APP_FIELD_FOR = "FIELD_FOR";
   public static final String IDM_APP_FIELD_VALUE = "FIELD_VALUE";
   public static final String IDM_APP_FIELD_IS_ENABLED = "IS_ENABLED";
   public static final String IDM_APP_FIELD_IS_MANDATORY = "IS_MANDATORY";
   public static final String IDM_APP_FIELD_IS_SECURED = "IS_SECURED";
   public static final String IDM_APP_FIELD_TOOL_TIP = "FIELD_TOOL_TIP";
   public static final String IDM_APP_FIELD_PLACE_HOLDER = "FIELD_PLACE_HOLDER";
   public static final String FREEZE_CONTAINER = "FREEZE_CONTAINER";
   public static final String IDM_ICON_STYLE = "ICON_STYLE";
   public static final String IDM_APPLICATION_NAME = "APPLICATION_NAME";
   public static final String IDM_DESC = "DESCRIPTION";
   public static final String IDM_IS_ENABLED = "IS_ENABLED";
   public static final String IDM_DISPLAY_NAME = "DISPLAY_NAME";
   public static final String IDM_APP_CONFIG_CREATION_TIME = "CREATION_TIME";
   public static final String IDM_APP_CONFIG_MODIFIED_TIME = "MODIFIED_TIME";
   public static final String IDM_SP_BIG_ICON = "SP_BIG_ICON";
   public static final String IDM_SP_SMALL_ICON = "SP_SMALL_ICON";
   public static final String IS_NEW_APP = "IS_NEW_APP";
   public static final String IDM_PARAM_NAME = "PARAM_NAME";
   public static final String IDM_PARAM_VALUE = "PARAM_VALUE";
   public static final String IDM_FIELD_SUPPORTED_FOR = "SUPPORTED_FOR";
   public static final String IDM_IS_CUSTOM_APP = "IS_CUSTOM_APP";
   public static final String IDM_IS_FORMATTED_FINGERPRINT = "IS_FORMATTED_FINGERPRINT";
   public static final String IDM_SAML_URL = "SAML_URL";
   public static final String SUPPORTED_MODULES_BIT = "SUPPORTED_MODULES_BIT";
   public static final String IDM_DOMAIN_NAME = "DOMAIN_NAME";
   public static final String IDM_HOST_NAME = "HOST_NAME";
   public static final String EXCLUDE_DOMAIN_NAME = "EXCLUDE_DOMAIN_NAME_BY_DEF";
   public static final String MODULES = "MODULES";
   public static final String ATTRIB_REQ_SAML_RESPONSE = "ATTRIB_REQ_SAML_RESPONSE";
   public static final String SHA_METHOD = "SHA_METHOD";
   public static final String SIGNED_SAML_RESPONSE = "SIGNED_SAML_RESPONSE";
   public static final String SIGNED_SAML_ASSERTION = "SIGNED_SAML_ASSERTION";
   public static final String IS_IDP_INITIATED_FLOW = "IS_IDP_INITIATED_FLOW";
   public static final String DEF_DIR_ATTRIB_MAPPING = "DEFAULT_DIR_ATTRIB_MAPPING";
   public static final String DEF_APP_ATTRIB_LIST = "DEF_APP_ATTRIB_LIST";
   public static final String IDM_FORM_FIELDS = "FORM_FIELDS";
   public static final String IDM_FORM_SECTIONS = "FORM_SECTIONS";
   public static final String IDM_DIRECTORY_TYPE_ID = "DIRECTORY_TYPE_ID";
   public static final String IDM_DIRECTORY_TAG_NAME = "TAG_NAME";
   public static final String IDM_ATTRIBUTE_HANDLER_CLASS = "ATTRIBUTE_HANDLER_CLASS";
   public static final String IDM_ATTRIBUTE_ID = "ATTRIBUTE_ID";
   public static final String IDM_ATTRIBUTE_NAME = "ATTRIBUTE_NAME";
   public static final String IDM_ATTRIBUTE_DISPLAY_NAME = "DISPLAY_NAME";
   public static final String IDM_ATTR_DATA_TYPE = "DATA_TYPE";
   public static final String IDM_ATTR_OBJECT_TYPE = "OBJECT_TYPE";
   public static final String IDM_APP_ATTRIBUTE_NAME = "APP_ATTRIBUTE_NAME";
   public static final String PRIORITY = "PRIORITY";
   public static final String IDM_TARGET_ATTRIBUTE_NAME = "TARGET_ATTRIBUTE_NAME";
   public static final String IS_AUTO_LINKING_ENABLED = "IS_AUTO_LINKING_ENABLED";
   public static final String INCLUDE_DOMAIN_NAME = "INCLUDE_DOMAIN_NAME";
   public static final String[] APP_CONFIG_PARAMS = new String[]{
      "MODULES",
      "IS_CUSTOM_APP",
      "DOMAIN_NAME",
      "UNIQUE_ID",
      "ADDED_TIME",
      "SAML_IDENTIFIER_1",
      "SAML_IDENTIFIER_2",
      "AUTH_IDENTIFIER_1",
      "AUTH_IDENTIFIER_2",
      "AUTH_IDENTIFIER_3",
      "SCIM_API_KEY"
   };
   public static final String[] APP_CONFIG_BLACK_LISTED_CLIENT_PARAMS = new String[]{
      "PASSWORD",
      "SERVICE_ACC_EMAIL",
      "P12_KEY",
      "AUTH_TOKEN",
      "AUTH_IDENTIFIER_1",
      "AUTH_IDENTIFIER_2",
      "AUTH_IDENTIFIER_3",
      "SCIM_API_KEY",
      "CLIENT_SECRET",
      "ACCESS_TOKEN_EXP",
      "ACCESS_TOKEN"
   };
   public static final String PROVIDER_NAME = "PROVIDER_NAME";
   public static final String IDM_AUTH_MODE = "AUTH_MODE";
   public static final String INVALID_PROXY_SETTINGS = "INVALID_PROXY_SETTINGS";
   public static final String PWD_SYNC_APPS_TYPE = "pwdsync";
   public static final String SSO_APPS_TYPE = "sso";
   public static final String ALL_APPS = "all";
   public static final String CUSTOM_SSO_TYPE = "customSSO";
   public static final String TITLE = "TITLE";
   public static final String DESCRIPTION = "DESCRIPTION";
   public static final String IS_ENABLED = "IS_ENABLED";
   public static final String ENABLE_DISP_TXT = "ENABLE_DISP_TXT";
   public static final String DEFAULT_SSO_FORM_SECTION = "1";
   public static final String DEFAULT_PASSWORD_SYNC_FORM_SECTION = "2";
   public static final String DEFAULT_APPLICATION_FORM_SECTION = "0";
   public static final String DEFAULT_SCIM_FORM_SECTION = "4";
   public static final String DEFAULT_OAUTH_FORM_SECTION = "8";
   public static final String ALLOW_PS_FOR_MULTI_MATCHED_USER_ACC = "ALLOW_PS_FOR_MULTI_MATCHED_USER_ACC";
   public static final String MULTI_MATCHED_USER_ACC_LIMIT = "MULTI_MATCHED_USER_ACC_LIMIT";
   public static final String USER_NAME = "DOMAIN_USER_NAME";
   public static final String ACTIVE_DIRECTRY = "ad";
   public static final Long DEFAULT_MULTI_MATCHED_USER_ACC_LIMIT = 10L;
   public static final String DEFAULT_ATTRIBUTE_FOR_BOOKMARK = "[{\"ATTRIBUTE_NAME\":\"sAMAccountName\",\"DIRECTORY_TAG_NAME\":\"ActiveDirectory\"}]";
   public static JSONObject defaultFormFieldSection = null;
   public static final HashMap<String, String> MICROSOFT_OAUTH_DEFAULT_SCOPE = new HashMap<String, String>() {
      {
         this.put("AzureCloud", "https://graph.microsoft.com/.default");
         this.put("AzureChinaCloud", "https://microsoftgraph.chinacloudapi.cn/.default");
         this.put("AzureUSGovernment", "https://graph.microsoft.us/.default");
      }
   };
   public static final HashMap<String, String> MICROSOFT_OAUTH_USER_ENDPOINT = new HashMap<String, String>() {
      {
         this.put("AzureCloud", "https://graph.microsoft.com/v1.0/users");
         this.put("AzureChinaCloud", "https://microsoftgraph.chinacloudapi.cn/v1.0/users");
         this.put("AzureUSGovernment", "https://graph.microsoft.us/v1.0/users");
      }
   };

   static {
      try {
         defaultFormFieldSection = new JSONObject(
            "{\"0\":{\"IS_ENABLED\":true,},\"1\":{\"TITLE\":\"idm.iamapps.app_config.title.sso\",\"DESCRIPTION\":\"idm.iamapps.app_config.title.sso_desc\",\"IS_ENABLED\":false,\"MODULE_NAME\":\"SAML_SSO\",\"ENABLE_DISP_TXT\":\"idm.iamapps.app_config.enable.sso_text\",},\"8\":{\"TITLE\":\"idm.iamapps.app_config.title.oauth\",\"DESCRIPTION\":\"idm.iamapps.app_config.title.oauth_desc\",\"IS_ENABLED\":false,\"MODULE_NAME\":\"OAUTH_SSO\",\"ENABLE_DISP_TXT\":\"idm.iamapps.app_config.enable.oauth_text\",},\"2\":{\"TITLE\":\"idm.iamapps.app_config.title.pwdsync\",\"DESCRIPTION\":\"idm.iamapps.app_config.title.sync_desc\",\"IS_ENABLED\":false,\"MODULE_NAME\":\"PASSWORD_SYNC\",\"ENABLE_DISP_TXT\":\"idm.iamapps.app_config.enable.sync_text\",},\"4\":{\"TITLE\":\"idm.iamapps.app_config.title.scim\",\"DESCRIPTION\":\"idm.iamapps.app_config.title.scim_desc\",\"IS_ENABLED\":false,\"MODULE_NAME\":\"SCIM\",\"ENABLE_DISP_TXT\":\"idm.iamapps.app_config.enable.scim_text\",},}"
         );
      } catch (JSONException var1) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting default form fields :: " + var1.getMessage(), (Throwable)var1);
      }
   }

   public static class AppUser {
      public static final String LOGIN_ID = "LOGIN_ID";
      public static final String USERNAME = "USERNAME";
      public static final String USER_DISPLAY_NAME = "USER_DISPLAY_NAME";
      public static final String ENTITY_ID = "ENTITY_ID";
      public static final String FIRST_NAME = "FIRST_NAME";
      public static final String LAST_NAME = "LAST_NAME";
      public static final String LOGON_NAME = "LOGON_NAME";
   }
}
