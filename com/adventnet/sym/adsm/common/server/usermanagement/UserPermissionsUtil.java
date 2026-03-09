package com.adventnet.sym.adsm.common.server.usermanagement;

public class UserPermissionsUtil {
   public static final long PROTECTED_DACL_SECURITY_INFORMATION = 2147483648L;
   public static final long UNPROTECTED_DACL_SECURITY_INFORMATION = 536870912L;
   public static String ACCESS_MASK_TABLE = "ADSMAccessMasks";
   public static String INHERIT_FLAG_TABLE = "ADSMInheritFlags";
   public static String PERM_DETAILS_TABLE = "ADSMUTPermDetails";
   public static String USER_MGMT_ACL_TABLE = "ADSMUserMgmtACL";
   public static String USER_TEMPLATE_ACL_MAPPING_TABLE = "ADSMUTACLMapping";
   public static String ACCESS_MASK = "ACCESS_MASK";
   public static String ACCESS_MASK_STRING = "ACCESS_MASK_STRING";
   public static String INHERIT_TYPE_FLAG = "INHERIT_TYPE_FLAG";
   public static String APPLIES_TO_STRING = "APPLIES_TO_STRING";
   public static String OBJECT_NAME = "OBJECT_NAME";
   public static String DN = "DN";
   public static String ACE_TYPE = "ACE_TYPE";
   public static String ACE_TYPE_STRING = "ACE_TYPE_STRING";
   public static String OBJECT_TYPE = "OBJECT_TYPE";
   public static String[] folderACEProps = new String[]{
      "OBJECT_NAME", "DN", "ACCESS_MASK", "ACCESS_MASK_STRING", "INHERIT_TYPE_FLAG", "APPLIES_TO_STRING", "ACE_TYPE", "ACE_TYPE_STRING"
   };
   public static String[] shareACEProps = new String[]{"OBJECT_NAME", "DN", "ACCESS_MASK", "ACCESS_MASK_STRING", "ACE_TYPE", "ACE_TYPE_STRING"};
   public static String[] permsStringProps = new String[]{"SHARE_LOCAL_MASK", "SHARE_REMOTE_MASK", "TS_SHARE_LOCAL_MASK", "TS_SHARE_REMOTE_MASK"};
   public static String[] permsBooleanProps = new String[]{
      "HD_INHERIT_PERMISSIONS",
      "IS_HOME_DIR_SHARED",
      "PROF_INHERIT_PERMISSIONS",
      "CREATE_PROFILE",
      "TS_HD_INHERIT_PERMISSIONS",
      "TS_IS_HOME_DIR_SHARED",
      "TS_PROF_INHERIT_PERMISSIONS",
      "TS_CREATE_PROFILE"
   };
   public static Boolean[] permsBooleanPropsDefaultValues = new Boolean[]{true, false, true, false, true, false, true, false};
   public static String[] permsListProps = new String[]{
      "HOME_DIR_ACL", "SHARE_ACL", "PROF_DIR_ACL", "TS_HOME_DIR_ACL", "TS_SHARE_ACL", "TS_PROF_DIR_ACL", "MBR_ACL"
   };
   public static String[] permListStrings = new String[]{
      "homeFolder", "homeFolderShare", "profilePath", "tsHomeFolder", "tsHomeFolderShare", "tsProfilePath", "mailBoxRights"
   };
   public static String[][] permsListPropsArray = new String[][]{
      folderACEProps, shareACEProps, folderACEProps, folderACEProps, shareACEProps, folderACEProps, folderACEProps
   };
}
