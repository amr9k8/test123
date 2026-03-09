package com.manageengine.adssp.server.authentication;

public interface ADSSPAuthConstants {
   String ADMP_USER_OU_MAPPING_TABLE = "ADMPUsersOUMapping";
   String ADMP_USER_ROLE_MAPPING_TABLE = "ADMPUsersRoleMapping";
   String[] ADMP_USER_PROPS = new String[]{"LOGIN_ID", "NAME", "FULL_NAME", "DOMAINNAME"};
   String ADMP_ROLE_TABLE = "ADMPRoles";
   String ADMP_ROLE_PERMISSION_TABLE = "ADMPRolePermissions";
   String ADSSP_ROLE_PERMISSION_TABLE = "ADSSPRolePermissions";
   String ADMP_ACTIONS_TABLE = "ADMPActionDetails";
   String ADMP_USER_PERSONAL_TABLE = "ADMPUsersPersonal";
   String ADMP_TOTAL_TABS_TABLE = "ADMPTotalTabs";
   String ADMP_LOGIN_ID = "ADMP_LOGIN_ID";
   String ADMP_ROLE_ID = "ADMP_ROLE_ID";
   String ADMP_ROLE_NAME = "ADMP_ROLE_NAME";
   String ACTION_ID = "ACTION_ID";
   String METHOD_ID = "METHOD_ID";
   String PARENT_ID = "PARENT_ID";
   String ACTION_NAME = "ACTION_NAME";
   String[] MODULE_DETAILS_COLUMNS = new String[]{"MODULE_ID", "MODULE_NAME", "MODULE_BASE_URL", "MODULE_TAB_NAME"};
   String[] TOTAL_METHODS_COLUMNS = new String[]{
      "METHOD_ID", "METHOD_NAME", "METHOD_ACTION_URL", "METHOD_TO_CALL", "METHOD_PARAMS", "MODULE_ID", "SELECTION_STATUS"
   };
   String[] ADMP_USER_LDAP_ATTRIBUTES = new String[]{"sAMAccountName", "givenName", "sn", "initials", "mail", "name", "displayName"};
}
