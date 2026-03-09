package com.manageengine.adssp.server.usermanagement;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import org.json.JSONObject;

public class UserMgmtUtil {
   public static final int ADS_GROUP_TYPE_GLOBAL_GROUP = 2;
   public static final int ADS_GROUP_TYPE_DOMAIN_LOCAL_GROUP = 4;
   public static final int ADS_GROUP_TYPE_LOCAL_GROUP = 4;
   public static final int ADS_GROUP_TYPE_UNIVERSAL_GROUP = 8;
   public static final int ADS_GROUP_TYPE_SECURITY_ENABLED = Integer.MIN_VALUE;
   public static final int ADS_UF_SCRIPT = 1;
   public static final int ADS_UF_ACCOUNTDISABLE = 2;
   public static final int ADS_UF_HOMEDIR_REQUIRED = 8;
   public static final int ADS_UF_LOCKOUT = 16;
   public static final int ADS_UF_PASSWD_NOTREQD = 32;
   public static final int ADS_UF_PASSWD_CANT_CHANGE = 64;
   public static final int ADS_UF_ENCRYPTED_TEXT_PASSWORD_ALLOWED = 128;
   public static final int ADS_UF_TEMP_DUPLICATE_ACCOUNT = 256;
   public static final int ADS_UF_NORMAL_ACCOUNT = 512;
   public static final int ADS_UF_INTERDOMAIN_TRUST_ACCOUNT = 2048;
   public static final int ADS_UF_WORKSTATION_TRUST_ACCOUNT = 4096;
   public static final int ADS_UF_SERVER_TRUST_ACCOUNT = 8192;
   public static final int ADS_UF_DONT_EXPIRE_PASSWD = 65536;
   public static final int ADS_UF_MNS_LOGON_ACCOUNT = 131072;
   public static final int ADS_UF_SMARTCARD_REQUIRED = 262144;
   public static final int ADS_UF_TRUSTED_FOR_DELEGATION = 524288;
   public static final int ADS_UF_NOT_DELEGATED = 1048576;
   public static final int ADS_UF_USE_DES_KEY_ONLY = 2097152;
   public static final int ADS_UF_DONT_REQUIRE_PREAUTH = 4194304;
   public static final int ADS_UF_PASSWORD_EXPIRED = 8388608;
   public static final int ADS_UF_TRUSTED_TO_AUTHENTICATE_FOR_DELEGATION = 16777216;
   public static final String MS_EXCH_POLICIES_EXCLUDED = "{26491CFC-9E50-4857-861B-0CB8DF22B5D7}";
   public static final String ATTRIBUTE_DETAILS = "ADSMAttributeDetails";
   public static final String ATTRIB_MODIFY_ID = "MODIFY_ID";
   public static final String ATTRIB_COL_NAME = "ATTRIB_COLUMN_NAME";
   public static final String COUNTRIES_LIST_TABLE = "ADSMCountriesList";
   public static final String NUMERIC_COUNTRY_CODE = "countryCode";
   public static final String COUNTRY_NAME = "co";
   public static final String TWO_LETTER_COUNTRY_CODE = "c";
   public static final int COUNTRY_CODE_ATTRIB_ID = 1072;
   public static final int COUNRTY_TWO_DIGIT_CODE_ATTRIB_ID = 1071;
   public static final int COUNTRY_ATTRIB_ID = 1055;
   public static final String[] USERNAME_ESCAPE_CHARECTERS = new String[]{"<", ">", "=", ",", ";", "#", "\"", "\\\\"};
   public static final String[] DN_ESCAPE_CHARECTERS = new String[]{"/"};
   public static final String[] SAMNAME_SPL_CHARECTERS = new String[]{"/", "\\", "[", "]", ":", ";", "|", "=", ",", "+", "*", "?", "<", ">", "@", "'", "#"};
   public static String[] profCheckboxes = new String[]{"CREATE_PROFILE", "PROF_INHERIT_PERMISSIONS"};
   public static String[] hfCheckboxes = new String[]{"HD_INHERIT_PERMISSIONS", "IS_HOME_DIR_SHARED"};
   public static String[] tsProfCheckboxes = new String[]{"TS_CREATE_PROFILE", "TS_PROF_INHERIT_PERMISSIONS"};
   public static String[] tsHfCheckboxes = new String[]{"TS_IS_HOME_DIR_SHARED", "TS_HD_INHERIT_PERMISSIONS"};
   public static String[][] permsCheckBoxes = new String[][]{profCheckboxes, hfCheckboxes, tsProfCheckboxes, tsHfCheckboxes};
   public static String[] permTypes = new String[]{"profilePath", "homeFolder", "tsProfilePath", "tsHomeFolder"};
   public static String[] userNamingProp = new String[]{
      "FIRST_NAME", "LAST_NAME", "INITIAL", "LOGON_NAME", "SAM_ACCOUNT_NAME", "DISPLAY_NAME", "FULL_NAME", "DESCRIPTION", "EMPLOYEE_ID", "EMPLOYEE_NUMBER"
   };
   public static String[] securityPropCheckEmpty = new String[]{"SCRIPT_PATH", "PROFILE_PATH", "HOME_DIRECTORY", "LOGON_TO"};
   public static String[] securityPropCheckDefault = new String[]{
      "PASSWORD_LAST_SET", "ACCOUNT_EXPIRY_DATE", "PRIMARY_GROUP_ID", "USER_FLAGS", "ACCOUNT_STATUS", "HOME_DRIVE"
   };
   public static Object[] securityPropDefaultValues = new Object[]{0L, 0L, "513", 0, 512, ""};
   public static String[] userContactProp = new String[]{
      "STREET_ADDRESS",
      "P_O_BOX",
      "CITY",
      "STATE_PROVINCE",
      "ZIP_POSTAL_CODE",
      "TELEPHONE_NUMBER",
      "HOME_PHONE",
      "PAGER",
      "MOBILE",
      "FAX",
      "IP_PHONE",
      "WEB_PAGE",
      "TITLE",
      "DEPARTMENT",
      "COMPANY",
      "OFFICE",
      "MANAGER",
      "NOTES"
   };
   public static String[] terminalPropCheckEmpty = new String[]{"TS_PROFILE_PATH", "TS_HOME_DIRECTORY", "TS_INITIAL_PROGRAM", "TS_WORKING_DIRECTORY"};
   public static String[] terminalPropCheckDefault = new String[]{
      "TS_ALLOW_LOGON",
      "TS_DC_DRIVES",
      "TS_DC_PRINTERS",
      "TS_DC_DEFAULT_PRINTER",
      "TS_END_DISCONNECTION",
      "TS_ACTIVE_SESSION",
      "TS_IDLE_SESSION",
      "TS_BROKEN_TIMEOUT",
      "TS_RECONNECT",
      "TS_SHADOWING",
      "TS_INHERIT_INITIAL_PROGRAM",
      "TS_HOME_DRIVE"
   };
   public static Object[] terminalPropDefaultValues = new Object[]{"1", "1", "1", "1", 0L, 0L, 0L, "0", "0", "1", "1", "Z:"};
   public static String[] exchangePropCheckEmpty = new String[]{
      "OUT_MESSAGE_SIZE",
      "IN_MESSAGE_SIZE",
      "RECIPIENT_LIMITS",
      "WARN_AT",
      "PROHIBIT_SEND_MESSAGES_AT",
      "PROHIBIT_SEND_REC_MESSAGES_AT",
      "SIMPLE_DISPLAY_NAME",
      "FORWARD_TO",
      "EMAIL_ADDRESS",
      "MAIL_ALIAS",
      "MS_EXCH_EXCLUDE_POLICIES"
   };
   public static String[] exchangePropCheckDefault = new String[]{
      "REQUIRE_AUTH", "PERMANENT_DELETION", "KEEP_DELETED_ITEMS", "HIDDEN_TO_ADDRESSLISTS", "OMA", "DELIVER_AND_REDIRECT"
   };
   public static Object[] exchangePropDefaultValues = new Object[]{false, "0", 0L, false, "0", false};
   public static String[] exchangePropNoCheck = new String[]{"USE_DEFAULT_STORAGE"};
   public static String[] exchangeServerAttributes = new String[]{"MAIL_SERVER", "MAIL_BOX_STORE"};
   public static String[] mailEnablePropCheckEmpty = new String[]{
      "ME_IN_MESSAGE_SIZE", "ME_SIMPLE_DISPLAY_NAME", "EMAIL_ADDRESS", "ME_MAIL_ALIAS", "TARGET_ADDRESS", "MS_EXCH_EXCLUDE_POLICIES"
   };
   public static String[] mailEnablePropCheckDefault = new String[]{"ME_REQUIRE_AUTH", "ME_HIDDEN_TO_ADDRESSLISTS"};
   public static String[] mailEnablePropNoCheck = new String[]{"INTERNET_ENCODING", "MAPI_RECIPIENT"};
   public static String[] mailEnablePropNoCheckValues = new String[]{"1310720", "FALSE"};
   public static Object[] mailEnablePropDefaultValues = new Object[]{false, false};
   public static String[] multiValuAttribs = new String[]{
      "MEMBER_OF", "REJECT_MESSAGES_FROM", "ACCEPT_MESSAGES_FROM", "SEND_ON_BEHALF", "PROTOCOL_SETTINGS", "EMAIL_PROXY_ADDRESSES"
   };
   public static String[] multiValuAttribsTables = new String[]{
      "ADSMAUMemberOf", "ADSMAUExchUnAuth", "ADSMAUExchAuth", "ADSMAUExchPublicDelegates", "ADSMAUProtocolSettings", "ADSMAUProxyAddresses"
   };
   public static String[][] attribsCheckEmpty = new String[][]{userNamingProp, securityPropCheckEmpty, userContactProp, terminalPropCheckEmpty};
   public static String[][] attribsCheckDefault = new String[][]{securityPropCheckDefault, terminalPropCheckDefault};
   public static Object[][] attribsDefaultValues = new Object[][]{securityPropDefaultValues, terminalPropDefaultValues};
   public static String[] drives = new String[]{
      "D:", "E:", "F:", "G:", "H:", "I:", "J:", "K:", "L:", "M:", "N:", "O:", "P:", "Q:", "R:", "S:", "T:", "U:", "V:", "W:", "X:", "Y:", "Z:"
   };
   public static Long[] sessionValues = new Long[]{
      0L, 60000L, 300000L, 600000L, 900000L, 1800000L, 3600000L, 7200000L, 10800000L, 14400000L, 18000000L, 36000000L, 86400000L, 172800000L
   };
   public static String[] sessionLabel = new String[]{
      "Never", "1 min", "5 min", "10 min", "15 min", "30 min", "1 hr", "2 hr", "3 hr", "4 hr", "5 hr", "10 hr", "1 day", "2 days"
   };
   public static String[] userListProps = new String[]{"SESSION_ID", "DOMAIN_NAME", "CONTAINER_NAME", "TEMPLATE_ID"};
   public static String[] attributeTableProps = new String[]{"ATTRIB_ID", "ATTRIB_COLUMN_NAME", "AU_TABLE_NAME"};
   public static String[] attributeProp = new String[]{
      "ATTRIB_ID",
      "ATTRIB_LDAP_NAME",
      "ATTRIB_COLUMN_NAME",
      "ATTRIB_DISP_NAME",
      "ATTRIB_DATA_TYPE",
      "AU_TABLE_NAME",
      "DATA_HANDLER_TYPE",
      "RELATIONAL_TYPE",
      "BULK_EDIT",
      "AJAX_SUPPORT",
      "ON_MOUSE_HELP",
      "ATTRIB_VALUE_COUNT",
      "HELP_TEXT",
      "ACTION_ID",
      "MODIFY_ID"
   };
   public static String[] attributeNativeProp = new String[]{"ATTRIB_LDAP_NAME", "DATA_HANDLER_TYPE", "ATTRIB_VALUE_COUNT"};
   public static String[] statusProp = new String[]{"USER_INDEX", "FULL_NAME", "SAM_ACCOUNT_NAME", "PASSWORD", "CREATION_STATUS", "CREATION_MESSAGE"};
   public static String[] customAttributeProps = new String[]{"CUSTOM_ATTRIB_NAME", "CUSTOM_ATTRIB_VALUE"};
   public static String[] passwordAttribs = new String[]{"PASSWORD_TYPE", "PASSWORD"};
   public static String[] generalProp = new String[]{"COUNTRY_CODE", "COUNTRY", "COUNRTY_TWO_DIGIT_CODE"};
   public static Long[] unMatchAccountColumn = new Long[]{1201L, 1202L, 1203L, 1208L, 1301L, 1302L, 1303L, 1304L, 1305L, 1306L};
   public static Long[] unMatchExchangeColumn = new Long[]{1252L, 1253L, 1254L};
   public static Long[][] unMatchColumn = new Long[][]{unMatchAccountColumn, unMatchExchangeColumn};
   public static ArrayList<String> homeDriveList = null;
   public static ArrayList<Long> sessionValuesList = null;
   public static ArrayList<String> sessionLabelList = null;
   public static String[] groupAttributesArray = new String[]{"distinguishedName", "name", "groupType", "objectSID"};
   private static final String USER_ATTRIBUTE_TABLE = "ADSMAUNamingAttributes";
   private static Hashtable idVsLdapName = null;
   private static String encoding = null;
   private static String special = "§";
   public static final String HTTP_ENABLE = "HTTP" + special + "1" + special + "1" + special + special + special + special + special + special;
   public static final String HTTP_DISABLE = "HTTP" + special + "0" + special + "1" + special + special + special + special + special + special;
   public static final String IMAP4_ENABLE;
   public static final String IMAP4_DISABLE;
   public static final String POP3_ENABLE;
   public static final String POP3_DISABLE;

   public static Long getActionId(String columnName, String mgmtType) {
      Long id = 0L;

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMAttributeDetails", "ATTRIB_COLUMN_NAME"), columnName, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"), new Integer(2000), 7));
         crit = crit.and(new Criteria(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"), new Integer(1500), 5));
         DataObject dataObject = CommonUtil.getPersistence().get("ADSMAttributeDetails", crit);
         if (!dataObject.isEmpty() && !mgmtType.equalsIgnoreCase("")) {
            Iterator it = dataObject.getRows("ADSMAttributeDetails");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String column = "";
               if (mgmtType.equalsIgnoreCase("userCreation") || mgmtType.equalsIgnoreCase("template")) {
                  column = "ACTION_ID";
               } else if (mgmtType.equalsIgnoreCase("userModify")) {
                  column = "MODIFY_ID";
               }

               id = (Long)r.get(column);
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return id;
   }

   public static String getDisplayName(String domainName, String critCol, String critVal) {
      String displayName = null;

      try {
         String tableName = DomainUtil.getDomainUserTableName(domainName);
         Table table = Table.getTable(tableName);
         SelectQuery selectQuery = new SelectQueryImpl(table);
         Criteria criteria = new Criteria(Column.getColumn(tableName, critCol), StringUtil.queryEscape(critVal), 0);
         selectQuery.setCriteria(criteria);
         selectQuery.addSelectColumn(Column.getColumn(tableName, "DISPLAY_NAME"));
         selectQuery.addSelectColumn(Column.getColumn(tableName, "OBJECT_GUID"));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getRow(tableName);
            displayName = (String)row.get("DISPLAY_NAME");
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return displayName;
   }

   public static String getMOBDisplayNameFromDN(String domainName, String dn) {
      String displayName = null;
      String tableName = DomainUtil.getDomainUserTableName(domainName);

      try {
         Table table = Table.getTable(tableName);
         SelectQuery selectQuery = new SelectQueryImpl(table);
         Criteria criteria = new Criteria(Column.getColumn(tableName, "DN_STRING"), StringUtil.queryEscape(dn.trim()), 0);
         selectQuery.setCriteria(criteria);
         selectQuery.addSelectColumn(Column.getColumn(tableName, "DN_STRING"));
         selectQuery.addSelectColumn(Column.getColumn(tableName, "NAME"));
         selectQuery.addSelectColumn(Column.getColumn(tableName, "OBJECT_GUID"));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject != null && !dataObject.isEmpty()) {
            Row row = dataObject.getRow(tableName);
            displayName = (String)row.get("NAME");
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return displayName;
   }

   public static JSONObject getPropertiesfromRID(String rid, ArrayList groupList) throws Exception {
      for (Object object : groupList) {
         JSONObject properties = (JSONObject)object;
         String objectRID = properties.optString("objectSID");
         objectRID = objectRID.substring(objectRID.lastIndexOf("-") + 1, objectRID.length());
         if (objectRID.equalsIgnoreCase(rid)) {
            JSONObject properties2 = new JSONObject();
            properties2.put("Display_Name", properties.optString("name"));
            properties2.put("Distinguished_Name", properties.optString("distinguishedName"));
            properties2.put("objectRID", objectRID);
            properties2.put("groupType", properties.optString("groupType"));
            return properties2;
         }
      }

      return null;
   }

   public static JSONObject getPropertiesfromDN(String dn, ArrayList groupList) throws Exception {
      for (Object object : groupList) {
         JSONObject properties = (JSONObject)object;
         String dnString = properties.optString("distinguishedName");
         String displayName = properties.optString("name");
         JSONObject properties2 = new JSONObject();
         String objectRID = properties.optString("objectSID");
         objectRID = objectRID.substring(objectRID.lastIndexOf("-") + 1, objectRID.length());
         properties2.put("objectRID", objectRID);
         properties2.put("groupType", properties.optString("groupType"));
         if (dnString.equalsIgnoreCase(dn)) {
            properties2.put("Display_Name", displayName);
            properties2.put("Distinguished_Name", dn);
            return properties2;
         }

         if (displayName.equalsIgnoreCase(dn)) {
            properties2.put("Display_Name", dn);
            properties2.put("Distinguished_Name", dnString);
            return properties2;
         }
      }

      return null;
   }

   public static String getGroupDNfromRID(String domainName, String groupRID) {
      String groupDN = null;
      String tableName = DomainUtil.getDomainGroupTableName(domainName);

      try {
         Table table = Table.getTable(tableName);
         SelectQuery selectQuery = new SelectQueryImpl(table);
         selectQuery.setCriteria(new Criteria(Column.getColumn(tableName, "SID_STRING"), "*-" + groupRID, 2));
         selectQuery.addSelectColumn(Column.getColumn(tableName, "SID_STRING"));
         selectQuery.addSelectColumn(Column.getColumn(tableName, "DN_STRING"));
         DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
         if (dataObject != null && !dataObject.isEmpty()) {
            Row row = dataObject.getRow(tableName);
            groupDN = (String)row.get("DN_STRING");
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return groupDN;
   }

   public static String getGroupSIDfromRID(String rid, ArrayList groupList) {
      for (Object object : groupList) {
         JSONObject properties = (JSONObject)object;
         String objectSID = properties.optString("objectSID");
         if (objectSID.endsWith("-" + rid)) {
            return objectSID;
         }
      }

      return null;
   }

   public static DataObject getAttributeDetailsDataObject() {
      DataObject obj = null;

      try {
         obj = CommonUtil.getPersistence().get("ADSMAttributeDetails", (Criteria)null);
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return obj;
   }

   public static Hashtable getColValueForModifyId(Long[] ids, String retColumn) {
      Hashtable valueHash = new Hashtable();

      try {
         if (ids != null && ids.length > 0) {
            Criteria crit = new Criteria(Column.getColumn("ADSMAttributeDetails", "MODIFY_ID"), ids, 8);
            DataObject dataObject = CommonUtil.getPersistence().get("ADSMAttributeDetails", crit);
            if (!dataObject.isEmpty()) {
               Iterator it = dataObject.getRows("ADSMAttributeDetails");

               while (it.hasNext()) {
                  Row r = (Row)it.next();
                  valueHash.put(r.get("MODIFY_ID").toString(), r.get(retColumn));
               }
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return valueHash;
   }

   public static ArrayList getCountriesList() {
      ArrayList coList = new ArrayList();

      try {
         Criteria crit = null;
         DataObject obj = CommonUtil.getPersistence().get("ADSMCountriesList", crit);
         Iterator it = obj.getRows("ADSMCountriesList");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Properties p = new Properties();
            p.put("countryCode", r.get("countryCode"));
            p.put("co", r.get("co"));
            p.put("c", r.get("c"));
            coList.add(p);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return coList;
   }

   static {
      IMAP4_ENABLE = "IMAP4"
         + special
         + "1"
         + special
         + "1"
         + special
         + "4"
         + special
         + encoding
         + special
         + "0"
         + special
         + "1"
         + special
         + "0"
         + special
         + "0";
      IMAP4_DISABLE = "IMAP4"
         + special
         + "0"
         + special
         + "1"
         + special
         + "4"
         + special
         + encoding
         + special
         + "0"
         + special
         + "1"
         + special
         + "0"
         + special
         + "0";
      POP3_ENABLE = "POP3" + special + "1" + special + "1" + special + "4" + special + encoding + special + "0" + special + special + special;
      POP3_DISABLE = "POP3" + special + "0" + special + "1" + special + "4" + special + encoding + special + "0" + special + special + special;
      encoding = "ISO-8859-1";
      homeDriveList = new ArrayList<>();

      for (String string : drives) {
         homeDriveList.add(string);
      }

      sessionValuesList = new ArrayList<>();

      for (Long value : sessionValues) {
         sessionValuesList.add(value);
      }

      sessionLabelList = new ArrayList<>();

      for (String string : sessionLabel) {
         sessionLabelList.add(string);
      }
   }
}
