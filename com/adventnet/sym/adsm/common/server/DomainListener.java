package com.adventnet.sym.adsm.common.server;

import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.SecondaryAttributesHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.GinaReportUtil;
import com.adventnet.sym.adsm.common.server.util.GinaUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.manageengine.adssp.server.db.PersistenceFactory.SSPPersistenceBean;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.listener.AbstractListener;
import com.manageengine.adssp.server.util.OUUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DomainListener implements NativeListener {
   public static final String USER = "user";
   public static final String CUSTOM_USER = "custom_user";
   public static final String GROUP = "group";
   public static final String COMPUTER = "computer";
   public static final String OU = "organizationalUnit";
   public static final String GROUP_MEMBER = "groupMember";
   public static String[] adsADSyncObjAttribs = new String[]{
      "objectGUID",
      "objectSID",
      "displayName",
      "distinguishedName",
      "sAMAccountName",
      "whenCreated",
      "whenChanged",
      "homeMDB",
      "msExchHomeServerName",
      "mailnickname",
      "name",
      "mail",
      "msDS-ResultantPSO",
      "primaryGroupID",
      "mobile",
      "otherMobile",
      "userAccountControl",
      "accountExpires",
      "lastLogonTimestamp",
      "isDeleted"
   };
   public ArrayList changedOUList = null;
   public static String[] userColumns = new String[]{
      "OBJECT_GUID",
      "SID_STRING",
      "DISPLAY_NAME",
      "DN_STRING",
      "OU_NAME",
      "SAM_ACCOUNT_NAME",
      "CREATION_TIME",
      "MODIFIED_TIME",
      "MAILBOX_STORE",
      "MAILBOX_SERVER",
      "MAIL_NICK_NAME",
      "NAME",
      "E_MAIL",
      "PSO_RESULTANT",
      "PRIMARY_GROUP_ID",
      "MOBILE_NUMBER",
      "OTHER_MOBILE",
      "USER_ACCOUNT_CONTROL",
      "ACCOUNT_EXPIRY_DATE",
      "LAST_LOGON_TIMESTAMP"
   };
   public static String[] userAttribs = new String[]{
      "objectGUID",
      "objectSID",
      "displayName",
      "distinguishedName",
      "distinguishedName",
      "sAMAccountName",
      "whenCreated",
      "whenChanged",
      "homeMDB",
      "msExchHomeServerName",
      "mailnickname",
      "name",
      "mail",
      "msDS-ResultantPSO",
      "primaryGroupID",
      "mobile",
      "otherMobile",
      "userAccountControl",
      "accountExpires",
      "lastLogonTimestamp"
   };
   public static String[] userDesc = new String[]{
      "Column to Store Guid",
      "Column to Store SID",
      "Column to Store SID Name",
      "Column to Store Distinguished Name",
      "Column to Store Fully Qualified Display Name",
      "Column to Store Fully Qualified Display Name",
      "Column to Store Fully Qualified Display Name",
      "Column to Store Fully Qualified Display Name",
      "Column to Store MailBox Store",
      "Column to Store MailBox Server",
      "Column to Store Mail Nick Name",
      "Column to Store Full Name",
      "Email Address of the User",
      "Resultant PSO of the user",
      "Column to Store PrimaryGroupId",
      "Column to Store Mobile Number",
      "Column to Store Other Mobile",
      "User Account Control",
      "Account Expires",
      "Last Logon Time Stamp"
   };
   public static String[] userDataType = new String[]{
      "NCHAR",
      "NCHAR",
      "NCHAR",
      "NCHAR",
      "NCHAR",
      "NCHAR",
      "BIGINT",
      "BIGINT",
      "NCHAR",
      "NCHAR",
      "NCHAR",
      "NCHAR",
      "NCHAR",
      "NCHAR",
      "NCHAR",
      "NCHAR",
      "NCHAR",
      "INTEGER",
      "BIGINT",
      "BIGINT"
   };
   public static int[] userLen = new int[]{100, 100, 300, 1000, 1000, 255, -1, -1, 500, 500, 255, 255, 255, 1000, 50, 500, 500, -1, -1, -1};
   public static boolean[] userNullable = new boolean[]{
      false, false, true, true, true, false, true, true, true, true, true, true, true, true, true, true, true, true, true, true
   };
   public static String[] groupColumns = new String[]{
      "OBJECT_GUID",
      "SID_STRING",
      "DISPLAY_NAME",
      "DN_STRING",
      "OU_NAME",
      "CREATION_TIME",
      "MODIFIED_TIME",
      "GROUP_TYPE",
      "GROUP_SCOPE",
      "DESCRIPTION",
      "E_MAIL",
      "OBJECT_CLASS",
      "DOMAIN_NAME",
      "GROUP_ID"
   };
   public static String[] groupAttribs = new String[]{
      "objectGUID",
      "objectSID",
      "cn",
      "distinguishedName",
      "distinguishedName",
      "whenCreated",
      "whenChanged",
      "groupType",
      "groupType",
      "description",
      "mail",
      "objectClass",
      "domainName",
      "objectSID"
   };
   public static String[] groupDesc = new String[]{
      "Column to Store Guid",
      "Column to Store SID",
      "Column to Store SID Name",
      "Column to Store Distinguished Name",
      "Column to Store Fully Qualified Display Name",
      "Column to Store Fully Qualified Display Name",
      "Column to Store Fully Qualified Display Name",
      "Column to Store Group Type",
      "Column to Store Group Scope",
      "Description about the group",
      "mail ID of the group",
      "objClass attribute specified in AD",
      "Domain name",
      "Group IDs for Groups"
   };
   public static String[] groupDataType = new String[]{
      "NCHAR", "NCHAR", "NCHAR", "NCHAR", "NCHAR", "BIGINT", "BIGINT", "NCHAR", "NCHAR", "NCHAR", "NCHAR", "NCHAR", "NCHAR", "NCHAR"
   };
   public static int[] groupLen = new int[]{100, 100, 255, 1000, 1000, -1, -1, 50, 50, 1024, 256, 100, 100, 100};
   public static boolean[] groupNullable = new boolean[]{false, false, true, true, true, true, true, true, true, true, true, true, false, false};
   public static String[] computerColumns = new String[]{"OBJECT_GUID", "DN_STRING", "OU_NAME", "NAME", "DNS_NAME", "OS", "OS_VERSION", "LOCATION"};
   public static String[] computerAttribs = new String[]{
      "objectGUID", "distinguishedName", "distinguishedName", "name", "dNSHostName", "operatingSystem", "operatingSystemVersion", "canonicalName"
   };
   public static String[] computerDesc = new String[]{
      "Column to Store Guid",
      "Column to Store Distinguished Name",
      "Column to Store Fully Qualified Display Name",
      "Column to Store Full Name",
      "Column to Store DNS_NAME",
      "operatingSystem of the computer",
      "operatingSystem version of the computer",
      "Column to Store Location"
   };
   public static String[] computerDataType = new String[]{"NCHAR", "NCHAR", "NCHAR", "NCHAR", "NCHAR", "NCHAR", "NCHAR", "NCHAR"};
   public static int[] computerLen = new int[]{100, 1000, 1000, 255, 255, 255, 255, 1000};
   public static boolean[] computerNullable = new boolean[]{false, false, false, false, true, true, true, true};
   public static String[] groupMembersColumns = new String[]{"MEMBERS", "DISPLAY_MEMBERS", "GROUP_MEMBER_OBJECTGUID", "FULL_NAME"};
   public static String[] groupMembersAttribs1 = new String[]{"member", "member", "member", "name"};
   public static String[] groupMembersAttribs = new String[]{"objectGUID", "member", "name", "objectSID"};
   public static String[] ouAttribs = new String[]{
      "name", "distinguishedName", "objectGUID", "canonicalName", "whenCreated", "whenChanged", "managedBy", "description", "domainName", "distinguishedName"
   };
   public static String[] ouColumns = new String[]{
      "NAME", "DISTINGUISHED_NAME", "OBJECT_GUID", "CANONICAL_NAME", "WHEN_CREATED", "WHEN_CHANGED", "MANAGED_BY", "DESCRIPTION", "DOMAIN_NAME", "PARENT_OU_DN"
   };
   public static String[] groupGenColumns = new String[]{
      "OBJECT_GUID",
      "GROUP_NAME",
      "DESCRIPTION",
      "DISTINGUISHED_NAME",
      "e_MAIL",
      "GROUP_TYPE",
      "GROUP_SCOPE",
      "NOTES",
      "CREATED_ON",
      "CHANGED_ON",
      "MANAGED_BY",
      "SID_STRING",
      "DOMAIN_NAME",
      "OU_NAME",
      "OBJECT_CLASS"
   };
   public static String[] groupGenAttribs = new String[]{
      "objectGUID",
      "cn",
      "description",
      "distinguishedName",
      "mail",
      "groupType",
      "groupType",
      "info",
      "whenCreated",
      "whenChanged",
      "managedBy",
      "objectSID",
      "domainName",
      "distinguishedName",
      "objectClass"
   };
   public static String[] customUserColumns = new String[]{"OBJECT_GUID", "SID_STRING", "DN_STRING", "E_MAIL", "MOBILE_NUMBER"};
   public static String[] customUserAttribs = new String[]{"objectGUID", "objectSID", "distinguishedName", "mail", "mobile"};
   public static final int ADS_GROUP_TYPE_GLOBAL_GROUP = 2;
   public static final int ADS_GROUP_TYPE_DOMAIN_LOCAL_GROUP = 4;
   public static final int ADS_GROUP_TYPE_LOCAL_GROUP = 4;
   public static final int ADS_GROUP_TYPE_UNIVERSAL_GROUP = 8;
   public static final int ADS_GROUP_TYPE_SECURITY_ENABLED = Integer.MIN_VALUE;
   private String tableName = null;
   private String domainName = null;
   private String groupMemberTable = "ADSMGroupMembers";
   private String key = null;
   private String type = null;
   private String[] columns = null;
   private String[] attribs = null;
   private String[] attribs1 = null;
   private String[] mobAttribs = null;
   private String[] mailAttribs = null;
   private String errorMessage = null;
   private String lmUsed = null;
   private int attribLen = 0;
   private boolean isADSADSync = true;
   private boolean isFullSync;
   protected AdventNetResourceBundle rb = null;
   protected Long loginId = 1L;
   private static Logger logger = Logger.getLogger(DomainListener.class.getName());

   public DomainListener(String domainName, boolean isFullSync) {
      this.domainName = domainName;
      this.isFullSync = isFullSync;
      this.changedOUList = new ArrayList();
   }

   public void setProps(boolean isFullSync) {
      this.isFullSync = isFullSync;
   }

   @Override
   public boolean isCompleted() {
      return false;
   }

   public void deRegister() {
      TableUpdate.getInstance().deRegister(this.key, this.tableName);
   }

   public void waitForCompletion() {
      while (!TableUpdate.getInstance().isCompleted(this.key)) {
         try {
            Thread.sleep(100L);
         } catch (Exception var2) {
            var2.printStackTrace();
         }
      }
   }

   private Long getLong(String s) {
      Long t = System.currentTimeMillis();

      try {
         t = new Long(s);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return t;
   }

   public void getMemberValues(Properties prop) {
      ArrayList dbValues = new ArrayList();
      if (prop.get("member;range=0-0") != null) {
         ArrayList removedMembersList = (ArrayList)prop.get("member;range=0-0");
         this.fillList(dbValues, removedMembersList, "0", prop);
      }

      if (prop.get("member;range=1-1") != null) {
         ArrayList addedMembersList = (ArrayList)prop.get("member;range=1-1");
         this.fillList(dbValues, addedMembersList, "1", prop);
      }

      if (prop.get("member") != null) {
         ArrayList allMembersList = (ArrayList)prop.get("member");
         this.fillList(dbValues, allMembersList, "1", prop);
      }

      if (dbValues.size() != 0) {
         prop.put("member", dbValues);
      }
   }

   public void fillList(ArrayList dbValues, ArrayList membersList, String isDeleted, Properties prop) {
      try {
         for (int i = 0; i < membersList.size(); i++) {
            String memberDN = (String)membersList.get(i);
            if (memberDN != null && memberDN.indexOf("CN=Deleted Objects,") == -1) {
               if (isDeleted.equals("0")) {
                  Properties p = this.getMemberProps(this.domainName, memberDN);
                  if (p != null) {
                     String GUID = (String)((ArrayList)prop.get("objectGUID")).get(0);
                     Criteria crit1 = new Criteria(new Column(this.tableName, "OBJECT_GUID"), GUID, 0);
                     crit1 = crit1.and(new Criteria(new Column(this.tableName, "GROUP_MEMBER_OBJECTGUID"), p.getProperty("objectGUID"), 0));
                     CommonUtil.getPersistenceLite().delete(crit1);
                  }
               } else {
                  Properties memberProps = new Properties();
                  memberProps.put("distinguishedName", memberDN);
                  memberProps.put("cn", memberDN);
                  dbValues.add(memberProps);
               }
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public Properties getMemberProps(String domainName, String distinguishedName) {
      Properties memberProps = null;
      String userTableName = CommonUtil.getDomainUserTableName(domainName);
      String groupTableName = CommonUtil.getDomainGroupTableName(domainName);

      try {
         Criteria cr = new Criteria(new Column(userTableName, "DN_STRING"), distinguishedName, 0);
         DataObject dataObj = CommonUtil.getPersistenceLite().get(userTableName, cr);
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows(userTableName);
            if (it.hasNext()) {
               Row r = (Row)it.next();
               memberProps = new Properties();
               memberProps.put("objectGUID", r.get("OBJECT_GUID"));
               memberProps.put("distinguishedName", distinguishedName);
               memberProps.put("cn", r.get("NAME"));
            }
         } else {
            Criteria cr1 = new Criteria(new Column(groupTableName, "DN_STRING"), distinguishedName, 0);
            DataObject dataObj1 = CommonUtil.getPersistenceLite().get(groupTableName, cr1);
            if (!dataObj1.isEmpty()) {
               Iterator it = dataObj1.getRows(groupTableName);
               if (it.hasNext()) {
                  Row r = (Row)it.next();
                  memberProps = new Properties();
                  memberProps.put("objectGUID", r.get("OBJECT_GUID"));
                  memberProps.put("distinguishedName", distinguishedName);
                  memberProps.put("cn", r.get("DISPLAY_NAME"));
               }
            } else {
               memberProps = new Properties();
               memberProps.put("objectGUID", "-");
               memberProps.put("distinguishedName", distinguishedName);
               memberProps.put("cn", distinguishedName);
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return memberProps;
   }

   public ArrayList getDBCustomizedValues(String columnName, String ldapName, Properties prop) {
      ArrayList values = (ArrayList)prop.get(ldapName);
      ArrayList ret = new ArrayList();
      if (values != null && values.size() != 0) {
         if (ldapName.equalsIgnoreCase("member")) {
            for (int j = 0; j < values.size(); j++) {
               Properties p = (Properties)values.get(j);
               if (p != null) {
                  String cn = p.getProperty("cn");
                  if (columnName.equalsIgnoreCase("MEMBERS")) {
                     String dn = p.getProperty("distinguishedName");
                     String ouName = StrUtil.getCanonicalName(dn, 1);
                     if (ouName != null && !ouName.equals("")) {
                        ret.add(cn + "[" + ouName + "]");
                     } else if (cn != null) {
                        ret.add(cn + "[ Users ]");
                     }
                  } else if (columnName.equalsIgnoreCase("DISPLAY_MEMBERS")) {
                     ret.add(cn);
                  } else if (columnName.equalsIgnoreCase("GROUP_MEMBER_OBJECTGUID")) {
                     String guid = p.getProperty("objectGUID");
                     ret.add(guid);
                  }
               }
            }
         } else {
            ret = values;
         }
      } else {
         if (!columnName.equalsIgnoreCase("DOMAIN_NAME")) {
            return null;
         }

         ret.add(this.domainName);
      }

      return ret;
   }

   public void addGroupMembersRows(Properties prop) {
      ArrayList multipleTableRowList = new ArrayList();
      Row r = null;
      String tableKey = null;
      ArrayList objectGUID = (ArrayList)prop.get("objectGUID");
      if (!((String)objectGUID.get(0)).startsWith("{") && !((String)objectGUID.get(0)).endsWith("}")) {
         String guid = "{" + (String)objectGUID.get(0) + "}";
         guid = guid.toUpperCase();
         ArrayList resultGuid = new ArrayList();
         resultGuid.add(guid);
         prop.put("objectGUID", resultGuid);
      }

      String GUID = (String)((ArrayList)prop.get("objectGUID")).get(0);

      try {
         if (GUID != null && !GUID.equals("") && !GUID.equals("null")) {
            tableKey = GUID;
            if (this.lmUsed != null && this.lmUsed.equalsIgnoreCase("usn") || !this.isADSADSync || this.isFullSync) {
               Criteria crit1 = new Criteria(new Column(this.tableName, "OBJECT_GUID"), GUID, 0);
               CommonUtil.getPersistenceLite().delete(crit1);
            }

            if (this.lmUsed != null && !this.lmUsed.equalsIgnoreCase("usn") && !this.isFullSync) {
               Criteria crit2 = new Criteria(new Column(this.tableName, "OBJECT_GUID"), GUID, 0);
               crit2 = crit2.and(new Criteria(new Column(this.tableName, "GROUP_MEMBER_OBJECTGUID"), "-", 0));
               CommonUtil.getPersistenceLite().delete(crit2);
            }

            if (this.isADSADSync) {
               this.getMemberValues(prop);
            }

            for (int i = 0; i < this.columns.length - 1; i++) {
               ArrayList list = (ArrayList)prop.get(this.attribs1[i]);
               list = this.getDBCustomizedValues(this.columns[i], this.attribs1[i], prop);
               if (list != null && !list.isEmpty()) {
                  for (int k = 0; k < list.size(); k++) {
                     String value = (String)list.get(k);
                     Row r1 = null;
                     if (multipleTableRowList.size() > k) {
                        r1 = (Row)multipleTableRowList.get(k);
                     } else {
                        r1 = new Row(this.tableName);
                        multipleTableRowList.add(k, r1);
                     }

                     r1.set(this.columns[i], value);
                     r1.set("OBJECT_GUID", GUID);
                     if (prop.get("name") != null) {
                        r1.set("FULL_NAME", ((ArrayList)prop.get("name")).get(0));
                     } else if (prop.get("cn") != null) {
                        r1.set("FULL_NAME", ((ArrayList)prop.get("cn")).get(0));
                     } else {
                        r1.set("FULL_NAME", "-");
                     }
                  }
               } else {
                  Criteria crit = new Criteria(new Column(this.tableName, "OBJECT_GUID"), GUID, 0);
                  DataObject dataObj = CommonUtil.getPersistence().get(this.tableName, crit);
                  if (dataObj.isEmpty()) {
                     if (r == null) {
                        r = new Row(this.tableName);
                     }

                     r.set(this.columns[i], "-");
                  }
               }
            }

            if (r != null) {
               r.set("OBJECT_GUID", GUID);
               if (prop.get("name") != null) {
                  r.set("FULL_NAME", ((ArrayList)prop.get("name")).get(0));
               } else if (prop.get("cn") != null) {
                  r.set("FULL_NAME", ((ArrayList)prop.get("cn")).get(0));
               } else {
                  r.set("FULL_NAME", "-");
               }

               TableUpdate.getInstance().add(this.key, GUID, r);
            }

            for (int k = 0; k < multipleTableRowList.size(); k++) {
               TableUpdate.getInstance().add(this.key, tableKey, (Row)multipleTableRowList.get(k));
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public Row isNewRow(String tableName, String objectGUID) {
      Row r = null;

      try {
         Column col = Column.getColumn(tableName, "OBJECT_GUID");
         Criteria crit = new Criteria(col, objectGUID, 0);
         DataObject dataObj = CommonUtil.getPersistence().get(tableName, crit);
         if (!dataObj.isEmpty()) {
            r = dataObj.getFirstRow(tableName);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return r;
   }

   @Override
   public void addRow(Properties prop) {
      try {
         Row r = new Row(this.tableName);
         String matchValue = "";
         if (this.tableName.equals("ADSMGroupMembers")) {
            if (prop.get("isDeleted") == null) {
               this.addGroupMembersRows(prop);
            }

            return;
         }

         String tableKey = null;
         ArrayList objectGUID = (ArrayList)prop.get("objectGUID");
         if (!this.tableName.equals("ADSMOUDetails") && !((String)objectGUID.get(0)).startsWith("{") && !((String)objectGUID.get(0)).endsWith("}")) {
            String guid = "{" + (String)objectGUID.get(0) + "}";
            guid = guid.toUpperCase();
            ArrayList resultGuid = new ArrayList();
            resultGuid.add(guid);
            prop.put("objectGUID", resultGuid);
         }

         String GUID = (String)((ArrayList)prop.get("objectGUID")).get(0);
         this.attribLen = 0;
         if (GUID != null && !GUID.equals("") && !GUID.equals("null")) {
            ArrayList isDeletedList = (ArrayList)prop.get("isDeleted");
            if (isDeletedList != null && isDeletedList.size() != 0 && ((String)isDeletedList.get(0)).equals("1")) {
               DataObject dataObj = CommonUtil.getPersistenceLite().get(this.tableName, (Criteria)null);
               dataObj.deleteRows(this.tableName, new Criteria(Column.getColumn(this.tableName, "OBJECT_GUID"), GUID, 0));
               CommonUtil.getPersistenceLite().update(dataObj);
               logger.log(Level.INFO, "DeleteRow-" + GUID);
               if (this.type.equals("computer")) {
                  DBUtil.delete("AgentComputerDetails", "OBJECT_GUID", GUID, 0, new SSPPersistenceBean[0]);
               }

               return;
            }

            boolean isNewRow = true;
            if (!this.isFullSync) {
               Row r1 = this.isNewRow(this.tableName, GUID);
               if (r1 != null) {
                  isNewRow = false;
                  r = r1;
                  if (this.tableName.equalsIgnoreCase("ADSMOUDetails")
                     && !((String)r1.get("DISTINGUISHED_NAME")).equals((String)((ArrayList)prop.get("distinguishedName")).get(0))) {
                     Properties changedOUProp = new Properties();
                     Properties previousOUProp = new Properties();
                     previousOUProp.put("OBJECT_GUID", r1.get("OBJECT_GUID"));
                     previousOUProp.put("DISTINGUISHED_NAME", r1.get("DISTINGUISHED_NAME"));
                     previousOUProp.put("CANONICAL_NAME", r1.get("CANONICAL_NAME"));
                     previousOUProp.put("NAME", r1.get("NAME"));
                     changedOUProp.put("PREVIOUS_OU_PROP", previousOUProp);
                     changedOUProp.put("CURRENT_OU_ROW", r1);
                     this.changedOUList.add(changedOUProp);
                  }
               }
            }

            for (int i = 0; i < this.columns.length; i++) {
               ArrayList list = (ArrayList)prop.get(this.attribs[i]);
               if (this.attribs[i].equals("objectSID") && list == null) {
                  list = (ArrayList)prop.get("objectSid");
               }

               if (this.type != null
                  && this.type.equalsIgnoreCase("group")
                  && (this.columns[i].equals("DISPLAY_NAME") || this.columns[i].equals("GROUP_NAME"))
                  && prop.get("cn") == null
                  && prop.get("name") != null) {
                  list = (ArrayList)prop.get("name");
               }

               if (list != null
                  || isNewRow
                  || this.columns[i].equals("E_MAIL")
                  || this.columns[i].equals("MOBILE_NUMBER")
                  || this.columns[i].equals("CANONICAL_NAME")
                  || this.columns[i].equals("LOCATION")) {
                  if ((list == null || list.size() == 0) && !this.columns[i].equals("E_MAIL") && !this.columns[i].equals("MOBILE_NUMBER")) {
                     if (this.columns[i].equals("CREATION_TIME")
                        || this.columns[i].equals("MODIFIED_TIME")
                        || this.columns[i].equals("CREATED_ON")
                        || this.columns[i].equals("CHANGED_ON")
                        || this.columns[i].equalsIgnoreCase("LAST_LOGON_TIMESTAMP")
                        || this.columns[i].equalsIgnoreCase("ACCOUNT_EXPIRY_DATE")) {
                        r.set(this.columns[i], new Long(0L));
                     } else if (this.columns[i].equals("DOMAIN_NAME")) {
                        r.set(this.columns[i], this.domainName);
                     } else if (this.type.equalsIgnoreCase("organizationalUnit")
                        && this.columns[i].equals("CANONICAL_NAME")
                        && prop.get("distinguishedName") != null) {
                        String dn = (String)((ArrayList)prop.get("distinguishedName")).get(0);
                        r.set(this.columns[i], StrUtil.getCanonicalName(dn, 0));
                     } else if (this.type.equalsIgnoreCase("computer") && this.columns[i].equals("LOCATION") && prop.get("distinguishedName") != null) {
                        String dn = (String)((ArrayList)prop.get("distinguishedName")).get(0);
                        r.set(this.columns[i], StrUtil.getCanonicalName(dn, 1));
                     } else if (this.columns[i].equals("WHEN_CREATED") || this.columns[i].equals("WHEN_CHANGED")) {
                        r.set(this.columns[i], new Long(0L));
                     } else if (this.tableName.equals("ADSMGroupGeneralDetails")) {
                        r.set(this.columns[i], "-");
                     }
                  } else if (this.columns[i].equals("MOBILE_NUMBER") || this.columns[i].equals("OTHER_MOBILE")) {
                     String value = "";
                     if (this.mobAttribs != null) {
                        for (int j = this.attribLen; j < this.mobAttribs.length; j++) {
                           String mobStr = "";
                           ArrayList mobList = (ArrayList)prop.get(this.mobAttribs[j]);
                           if (mobList == null) {
                              this.attribLen++;
                           } else {
                              for (int k = 0; k < mobList.size(); k++) {
                                 String attrVal = mobList.get(k).toString().trim();
                                 if ((!value.equals("") || !mobStr.equals("")) && !attrVal.equals("")) {
                                    mobStr = mobStr + ",";
                                 }

                                 mobStr = mobStr + attrVal;
                              }

                              if (value.length() + mobStr.length() > userLen[i]) {
                                 break;
                              }

                              value = value + mobStr;
                              this.attribLen++;
                           }
                        }

                        if (value.equals("")) {
                           value = "-";
                        }

                        r.set(this.columns[i], value);
                     }
                  } else if ((this.type.equalsIgnoreCase("user") || this.type.equalsIgnoreCase("custom_user")) && this.columns[i].equals("E_MAIL")) {
                     String value = "";
                     if (this.mailAttribs != null) {
                        for (int jx = 0; jx < this.mailAttribs.length; jx++) {
                           String mailStr = "";
                           ArrayList mailList = (ArrayList)prop.get(this.mailAttribs[jx]);
                           if (mailList != null) {
                              for (int k = 0; k < mailList.size(); k++) {
                                 String attrVal = mailList.get(k).toString().trim();
                                 if ((!value.equals("") || !mailStr.equals("")) && !attrVal.equals("")) {
                                    mailStr = mailStr + ",";
                                 }

                                 mailStr = mailStr + attrVal;
                              }

                              if (value.length() + mailStr.length() > userLen[i]) {
                                 break;
                              }

                              value = value + mailStr;
                           }
                        }

                        if (value.equals("")) {
                           value = "-";
                        }

                        r.set(this.columns[i], value);
                     }
                  } else if (this.type.equalsIgnoreCase("group") && this.columns[i].equals("GROUP_ID")) {
                     list = (ArrayList)prop.get("objectSID");
                     String value = (String)list.get(0);
                     r.set(this.columns[i], value.substring(value.lastIndexOf("-") + 1, value.length()));
                  } else if (list != null && list.size() != 0) {
                     if (this.columns[i].equals("CREATION_TIME")
                        || this.columns[i].equals("MODIFIED_TIME")
                        || this.columns[i].equals("CREATED_ON")
                        || this.columns[i].equals("CHANGED_ON")
                        || this.columns[i].equalsIgnoreCase("LAST_LOGON_TIMESTAMP")
                        || this.columns[i].equalsIgnoreCase("ACCOUNT_EXPIRY_DATE")) {
                        Long time = this.getLong((String)list.get(list.size() - 1));
                        if (this.columns[i].equalsIgnoreCase("ACCOUNT_EXPIRY_DATE") && time >= 5223372036854775807L) {
                           time = new Long(0L);
                        }

                        r.set(this.columns[i], time);
                     } else if (this.columns[i].equals("OU_NAME")) {
                        String dn = (String)list.get(list.size() - 1);
                        r.set(this.columns[i], StrUtil.getCanonicalName(dn, 1));
                     } else if (this.columns[i].equals("OBJECT_CLASS")) {
                        String objClass = (String)list.get(list.size() - 1);
                        r.set(this.columns[i], objClass);
                     } else if (this.columns[i].equals("OS")) {
                        String osName = (String)list.get(0);
                        if ("redhat-linux-gnu".equalsIgnoreCase(osName)) {
                           osName = "Red Hat Distro";
                        }

                        r.set(this.columns[i], osName);
                     } else if (this.columns[i].equals("OS_VERSION")) {
                        String osVersion = (String)list.get(0);
                        ArrayList osList = (ArrayList)prop.get("operatingSystem");
                        String osName = (String)osList.get(0);
                        if (GinaUtil.isMac(osName)) {
                           osVersion = osVersion.split(" ")[0];
                           int first = osVersion.indexOf(".");
                           String majorOsVersion = osVersion.substring(0, first);
                           int second = osVersion.indexOf(".", first + 1);
                           if (second > first) {
                              osVersion = osVersion.substring(0, second);
                           }

                           String osVerNam = GinaReportUtil.getOSName(GinaReportUtil.MAC_OS_TYPE, osVersion);
                           if ("".equalsIgnoreCase(osVerNam)) {
                              osVerNam = GinaReportUtil.getOSName(GinaReportUtil.MAC_OS_TYPE, majorOsVersion);
                           }

                           if (osVerNam != null && !"".equals(osVerNam)) {
                              osVersion = osVerNam;
                           }
                        }

                        r.set(this.columns[i], osVersion);
                     } else if (this.columns[i].equals("LOCATION")) {
                        String canonicalName = (String)list.get(0);
                        if (canonicalName != null && canonicalName.lastIndexOf("/") != -1) {
                           canonicalName = canonicalName.substring(0, canonicalName.lastIndexOf("/"));
                        }

                        r.set(this.columns[i], canonicalName);
                     } else if (this.columns[i].equalsIgnoreCase("USER_ACCOUNT_CONTROL")) {
                        Integer obj = new Integer((String)list.get(0));
                        int val = obj;
                        r.set(this.columns[i], val);
                     } else if (this.tableName.equals("ADSMGroupGeneralDetails") && this.columns[i].equalsIgnoreCase("GROUP_TYPE")) {
                        String bitwtype = (String)list.get(0);
                        int bitopt = Integer.parseInt(bitwtype);
                        if ((bitopt & -2147483648) == Integer.MIN_VALUE) {
                           r.set(this.columns[i], "adssp.common.text.security");
                        } else {
                           r.set(this.columns[i], "adssp.reports.adreport.status.distribution");
                        }
                     } else if (this.tableName.equals("ADSMGroupGeneralDetails") && this.columns[i].equalsIgnoreCase("GROUP_SCOPE")) {
                        String bitws = (String)list.get(0);
                        int bitops = Integer.parseInt(bitws);
                        if ((bitops & 2) == 2) {
                           r.set(this.columns[i], "adssp.reports.adreport.status.global");
                        } else if ((bitops & 4) == 4) {
                           r.set(this.columns[i], "adssp.reports.adreport.status.domainLocal");
                        } else if ((bitops & 8) == 8) {
                           r.set(this.columns[i], "adssp.reports.adreport.status.universal");
                        }
                     } else if (this.tableName.equals("ADSMOUDetails") && this.columns[i].equalsIgnoreCase("PARENT_OU_DN")) {
                        r.set(this.columns[i], OUUtil.getParentOUDN((String)list.get(0)));
                     } else {
                        r.set(this.columns[i], (String)list.get(0));
                        if (this.columns[i].equals("OBJECT_GUID")) {
                           tableKey = (String)list.get(0);
                        }
                     }
                  }
               }
            }

            TableUpdate.getInstance().add(this.key, tableKey, r);
         }
      } catch (Exception var18) {
         logger.log(Level.INFO, "Exception in  addRow  ", (Throwable)var18);
      }
   }

   public void addRowForGina(Properties prop, String str) {
      logger.log(Level.INFO, "AddRowForGina in DomainListener");
   }

   public AbstractListener getCustomAttribListener() {
      AbstractListener listener = null;

      try {
         Integer reportId = 308;
         DataObject dO = ReportHandler.getReportDetails(reportId);
         Row row = dO.getFirstRow("ADSMReports");
         String className = (String)row.get("CLASS_NAME");
         Class classToInvoke = Class.forName(className.trim());
         listener = (AbstractListener)classToInvoke.newInstance();
         listener.init(row);
         listener.domainName = this.domainName;
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception in  getCustomAttribListener  ", (Throwable)var7);
      }

      return listener;
   }

   public String addUsers() {
      try {
         this.tableName = CommonUtil.getDomainUserTableName(this.domainName);
         this.key = this.tableName + new Long(System.currentTimeMillis()).toString();
         this.columns = userColumns;
         this.attribs = userAttribs;
         this.type = "user";
         ArrayList mobileAttr = SecondaryAttributesHandler.getAttributes(this.domainName, "MOBILE");
         String[] mobAttribs = new String[mobileAttr.size()];

         for (int i = 0; i < mobileAttr.size(); i++) {
            mobAttribs[i] = (String)mobileAttr.get(i);
         }

         this.mobAttribs = mobAttribs;
         ArrayList mailAttr = SecondaryAttributesHandler.getAttributes(this.domainName, "MAIL");
         String[] mailAttribs = new String[mailAttr.size()];

         for (int i = 0; i < mailAttr.size(); i++) {
            mailAttribs[i] = (String)mailAttr.get(i);
         }

         this.mailAttribs = mailAttribs;
         logger.log(Level.INFO, "Domain Sync Adding users for the domain " + this.domainName + " started...............");
         TableUpdate.getInstance().registerForUpdation(this.tableName, this.key);
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in  addUsers  ", (Throwable)var6);
      }

      return this.key;
   }

   public String addCustomUsers() {
      try {
         this.tableName = CommonUtil.getDomainUserTableName(this.domainName);
         this.key = this.tableName + Long.toString(System.currentTimeMillis());
         this.columns = customUserColumns;
         this.attribs = customUserAttribs;
         this.type = "custom_user";
         ArrayList mobileAttr = SecondaryAttributesHandler.getAttributes(this.domainName, "MOBILE");
         String[] mobAttribs = new String[mobileAttr.size()];

         for (int i = 0; i < mobileAttr.size(); i++) {
            mobAttribs[i] = (String)mobileAttr.get(i);
         }

         this.mobAttribs = mobAttribs;
         ArrayList mailAttr = SecondaryAttributesHandler.getAttributes(this.domainName, "MAIL");
         String[] mailAttribs = new String[mailAttr.size()];

         for (int i = 0; i < mailAttr.size(); i++) {
            mailAttribs[i] = (String)mailAttr.get(i);
         }

         this.mailAttribs = mailAttribs;
         logger.log(Level.INFO, "Domain Sync Adding custom_users for the domain " + this.domainName + " started...............");
         TableUpdate.getInstance().registerForUpdation(this.tableName, this.key);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return this.key;
   }

   public String addComputers() {
      try {
         this.tableName = CommonUtil.getDomainComputerTableName(this.domainName);
         this.key = this.tableName + new Long(System.currentTimeMillis()).toString();
         this.columns = computerColumns;
         this.attribs = computerAttribs;
         this.type = "computer";
         logger.log(Level.INFO, "Domain Sync Adding computers for the domain " + this.domainName + " started...............");
         TableUpdate.getInstance().registerForUpdation(this.tableName, this.key);
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return this.key;
   }

   public String addOUs() {
      try {
         this.tableName = "ADSMOUDetails";
         this.key = this.tableName + Long.toString(System.currentTimeMillis());
         this.columns = ouColumns;
         this.attribs = ouAttribs;
         this.type = "organizationalUnit";
         logger.log(Level.INFO, "Domain Sync Adding OUs for the domain " + this.domainName + " started...............");
         TableUpdate.getInstance().registerForUpdation(this.tableName, this.key);
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return this.key;
   }

   public void addDomainComputerTable(String domainName) {
      try {
         this.tableName = CommonUtil.getDomainComputerTableName(domainName);
         String[] computerDesc = new String[]{
            "Column to Store Guid",
            "Column to Store Distinguished Name",
            "Column to Store Fully Qualified Display Name",
            "Column to Store Full Name",
            "Column to Store DNS_NAME"
         };
         String[] computerDataType = new String[]{"NCHAR", "NCHAR", "NCHAR", "NCHAR", "NCHAR"};
         int[] computerLen = new int[]{100, 1000, 1000, 255, 255};
         boolean[] computerNullable = new boolean[]{false, false, false, false, true};
         TableDefinition tableDef = new TableDefinition();
         tableDef.setTableName(this.tableName);

         for (int i = 0; i < computerColumns.length; i++) {
            ColumnDefinition coldef = new ColumnDefinition();
            coldef.setColumnName(computerColumns[i]);
            coldef.setDescription(computerDesc[i]);
            coldef.setDataType(computerDataType[i]);
            if (computerLen[i] != -1) {
               coldef.setMaxLength(computerLen[i]);
            }

            if (computerDataType[i] == "BIGINT") {
               coldef.setDefaultValue(0L);
            }

            coldef.setNullable(computerNullable[i]);
            tableDef.addColumnDefinition(coldef);
         }

         PrimaryKeyDefinition pkDef = new PrimaryKeyDefinition();
         pkDef.setName(this.tableName + "_PK");
         pkDef.addColumnName("OBJECT_GUID");
         pkDef.setTableName(this.tableName);
         tableDef.setPrimaryKey(pkDef);
         CommonUtil.getPersistence().createTable("adssp", tableDef);
         DomainAction.addComputers(domainName, 1L, true);
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public String addGroupGeneral() {
      try {
         this.tableName = "ADSMGroupGeneralDetails";
         this.key = this.tableName + Long.toString(System.currentTimeMillis());
         this.columns = groupGenColumns;
         this.attribs = groupGenAttribs;
         this.type = "group";
         logger.log(Level.INFO, "Domain Sync Adding groupGeneral for the domain " + this.domainName + " started...............");
         TableUpdate.getInstance().registerForUpdation(this.tableName, this.key);
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return this.key;
   }

   public String addGroups() {
      try {
         this.tableName = CommonUtil.getDomainGroupTableName(this.domainName);
         this.key = this.tableName + new Long(System.currentTimeMillis()).toString();
         this.columns = groupColumns;
         this.attribs = groupAttribs;
         this.type = "group";
         logger.log(Level.INFO, "Domain Sync Adding groups for the domain " + this.domainName + " started...............");
         TableUpdate.getInstance().registerForUpdation(this.tableName, this.key);
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return this.key;
   }

   public String addGroupMembers(boolean isADSADSync) {
      try {
         this.tableName = this.groupMemberTable;
         this.key = this.tableName + Long.toString(System.currentTimeMillis());
         this.columns = groupMembersColumns;
         this.attribs1 = groupMembersAttribs1;
         this.attribs = groupMembersAttribs;
         this.type = "groupMember";
         logger.log(Level.INFO, "Domain Sync Adding groupsMembers for the domain " + this.domainName + " started...............");
         TableUpdate.getInstance().registerForUpdation(this.tableName, this.key);
         new Hashtable();
         Properties domainDetails = DomainHandler.getConfiguredValues(this.domainName, this.loginId);
         String dN = (String)domainDetails.get("DEFAULT_NAMING_CONTEXT");
         Hashtable e = DomainAction.getADSyncResults("group", dN);
         this.lmUsed = (String)e.get("LAST_METHOD_USED");
         if (!isADSADSync) {
            this.isADSADSync = isADSADSync;
            String searchString = "(&(objectCategory=Group)(objectClass=group))";
            DomainListener.Action action = new DomainListener.Action(this.domainName, searchString, this.loginId, this);
            action.start();
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return this.key;
   }

   private ArrayList getAttributeList(String searchString) {
      ArrayList list = new ArrayList();

      for (int i = 0; i < this.attribs.length; i++) {
         if (!list.contains(this.attribs[i])) {
            if (searchString.indexOf("(objectClass=user)") == -1 || !this.attribs[i].equals("mobile") && !this.attribs[i].equals("otherMobile")) {
               if (searchString.indexOf("(objectClass=user)") != -1 && this.attribs[i].equals("mail")) {
                  ArrayList mailAttr = SecondaryAttributesHandler.getAttributes(this.domainName, "MAIL");

                  for (int j = 0; j < mailAttr.size(); j++) {
                     if (!list.contains((String)mailAttr.get(j))) {
                        list.add((String)mailAttr.get(j));
                     }
                  }
               } else {
                  list.add(this.attribs[i]);
               }
            } else {
               ArrayList mobileAttr = SecondaryAttributesHandler.getAttributes(this.domainName, "MOBILE");

               for (int jx = 0; jx < mobileAttr.size(); jx++) {
                  if (!list.contains((String)mobileAttr.get(jx))) {
                     list.add((String)mobileAttr.get(jx));
                  }
               }
            }
         }
      }

      return list;
   }

   public String getErrorMessage() {
      return this.errorMessage;
   }

   @Override
   public String getPrimaryGroupToken(String domainName, String groupDn) {
      return null;
   }

   private class Action extends Thread {
      private String searchString = null;
      private Long loginId = null;
      private String domainName = null;
      private NativeListener listener = null;

      public Action(String s1, String s2, Long l, NativeListener list) throws Exception {
         this.domainName = s1;
         this.searchString = s2;
         this.loginId = l;
         this.listener = list;
      }

      @Override
      public void run() {
         try {
            Properties domainDetails = DomainHandler.getConfiguredValues(this.domainName, this.loginId);
            domainDetails.put("NEED_DN", "true");
            Properties searchFilters = new Properties();
            if (DomainListener.this.type.equalsIgnoreCase("groupMember")) {
               ADHandler.getObjects(
                  this.domainName,
                  this.loginId,
                  domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"),
                  DomainListener.this.getAttributeList(this.searchString),
                  this.searchString,
                  this.listener,
                  searchFilters
               );
            } else {
               ADHandler.getObjects(
                  domainDetails,
                  domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"),
                  DomainListener.this.getAttributeList(this.searchString),
                  this.searchString,
                  this.listener,
                  searchFilters
               );
            }
         } catch (NativeException var7) {
            DomainListener.this.errorMessage = var7.getExceptionMsg();
            var7.printStackTrace();
            TableUpdate.getInstance().deRegister(DomainListener.this.key, DomainListener.this.tableName);
         } catch (Exception var8) {
            DomainListener.this.errorMessage = var8.getMessage();
            var8.printStackTrace();
            TableUpdate.getInstance().deRegister(DomainListener.this.key, DomainListener.this.tableName);
         } finally {
            DomainListener.this.waitForCompletion();
            TableUpdate.getInstance().deRegister(DomainListener.this.key, DomainListener.this.tableName);
            if (this.searchString.equalsIgnoreCase("(&(objectCategory=person)(objectClass=user))")) {
               DomainListener.logger.log(Level.INFO, "Domain Sync Adding Users for the domain " + this.domainName + " completed...............");
            } else if (this.searchString.equalsIgnoreCase("(&(objectCategory=Group)(objectClass=group))")) {
               DomainListener.logger.log(Level.INFO, "Domain Sync Adding GroupMembers for the domain " + this.domainName + " completed...............");
            } else if (this.searchString.equalsIgnoreCase("(&(objectCategory=computer)(objectClass=computer))")) {
               DomainListener.logger.log(Level.INFO, "Domain Sync Adding Computers for the domain " + this.domainName + " completed...............");
            }
         }
      }
   }
}
