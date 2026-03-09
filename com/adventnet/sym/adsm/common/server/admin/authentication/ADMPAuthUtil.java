package com.adventnet.sym.adsm.common.server.admin.authentication;

public class ADMPAuthUtil {
   public static final String ADMP_USER_OU_MAPPING_TABLE = "ADMPUsersOUMapping";
   public static final String ADMP_USER_ROLE_MAPPING_TABLE = "ADMPUsersRoleMapping";
   public static final String[] ADMP_USER_PROPS = new String[]{"LOGIN_ID", "NAME", "FULL_NAME", "DOMAINNAME"};
   public static final String ADMP_ROLE_TABLE = "ADMPRoles";
   public static final String ADMP_ROLE_PERMISSION_TABLE = "ADMPRolePermissions";
   public static final String ADSSP_ROLE_PERMISSION_TABLE = "ADSSPRolePermissions";
   public static final String ADMP_ACTIONS_TABLE = "ADMPActionDetails";
   public static final String ADMP_USER_PERSONAL_TABLE = "ADMPUsersPersonal";
   public static final String ADMP_TOTAL_TABS_TABLE = "ADMPTotalTabs";
   public static final String ADMP_LOGIN_ID = "ADMP_LOGIN_ID";
   public static final String ADMP_ROLE_ID = "ADMP_ROLE_ID";
   public static final String ACTION_ID = "ACTION_ID";
   public static final String METHOD_ID = "METHOD_ID";
   public static final String PARENT_ID = "PARENT_ID";
   public static final String ACTION_NAME = "ACTION_NAME";
   public static final String[] MODULE_DETAILS_COLUMNS = new String[]{"MODULE_ID", "MODULE_NAME", "MODULE_BASE_URL", "MODULE_TAB_NAME"};
   public static final String[] TOTAL_METHODS_COLUMNS = new String[]{
      "METHOD_ID", "METHOD_NAME", "METHOD_ACTION_URL", "METHOD_TO_CALL", "METHOD_PARAMS", "MODULE_ID", "SELECTION_STATUS"
   };
   public static final String[] ADMP_USER_LDAP_ATTRIBUTES = new String[]{"sAMAccountName", "givenName", "sn", "initials", "mail", "name", "displayName"};
}
