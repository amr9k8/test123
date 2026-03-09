package com.manageengine.ads.fw.common.adsync.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.cache.CacheHandler;
import com.manageengine.ads.fw.common.domain.ADSDomainHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import org.json.JSONObject;

public class RowUtil {
   public static String special = "§";
   public static final String IMAP4_DISABLE_PREFIX = "IMAP4" + special + "0";
   public static final String HTTP_DISABLE_X07 = "OWA" + special + "0";
   public static final String HTTP_DISABLE = "HTTP" + special + "0" + special + "1" + special + special + special + special + special + special;
   public static final String POP3_DISABLE_PREFIX = "POP3" + special + "0";
   public static final String MAPI_DISABLE_PREFIX = "MAPI" + special + "0";
   public static final int ADS_UF_DONT_EXPIRE_PASSWD = 65536;
   public static final int ADS_UF_WORKSTATION_TRUST_ACCOUNT = 4096;
   private static AttributesValueHandler attributesValueHandler = null;
   private static final Logger LOGGER;
   public static final int ADS_GROUP_TYPE_GLOBAL_GROUP = 2;
   public static final int ADS_GROUP_TYPE_DOMAIN_LOCAL_GROUP = 4;
   public static final int ADS_GROUP_TYPE_UNIVERSAL_GROUP = 8;
   public static final int ADS_GROUP_TYPE_SECURITY_ENABLED = Integer.MIN_VALUE;

   public static ArrayList getDBCustomizedValues(String domainName, String columnName, String ldapName, JSONObject attrInJson) throws Exception {
      Properties prop = JSONUtil.getPropFromJson(attrInJson);
      return getDBCustomizedValues(domainName, columnName, ldapName, prop);
   }

   public static ArrayList getDBCustomizedValues(String domainName, String columnName, String ldapName, Properties prop) throws Exception {
      ArrayList values = (ArrayList)prop.get(ldapName);
      ArrayList ret = new ArrayList();
      if (values == null) {
         if (columnName.equalsIgnoreCase("IS_DELETED")) {
            ret.add(1);
         } else {
            if (!ldapName.equalsIgnoreCase("canonicalName")) {
               return null;
            }

            if (prop.get("distinguishedName") != null) {
               values = (ArrayList)prop.get("distinguishedName");
               if (values.size() > 0) {
                  String dn = (String)values.get(0);
                  ret.add(AttributeChangesUtil.getContainerFlowFromDN(dn));
               }
            }
         }
      } else if (values.size() == 0) {
         if (columnName.equalsIgnoreCase("WHEN_CREATED")
            || columnName.equalsIgnoreCase("WHEN_CHANGED")
            || columnName.equalsIgnoreCase("LAST_LOGON_TIME")
            || columnName.equalsIgnoreCase("LAST_LOGON_TIMESTAMP")
            || columnName.equalsIgnoreCase("DAYS_SINCE_LAST_LOGON")
            || columnName.equalsIgnoreCase("LAST_LOGOFF_TIME")
            || columnName.equalsIgnoreCase("BAD_PASSWORD_TIME")
            || columnName.equalsIgnoreCase("ACCOUNT_LOCK_ON_TIME")
            || columnName.equalsIgnoreCase("CHANGED_ON")
            || columnName.equalsIgnoreCase("CREATED_ON")
            || columnName.equalsIgnoreCase("MESSAGE_SIZE")
            || columnName.equalsIgnoreCase("CREATION_TIME")
            || columnName.equalsIgnoreCase("MODIFIED_TIME")
            || columnName.equalsIgnoreCase("LOCK_OUT_TIME")
            || columnName.equalsIgnoreCase("LOGON_COUNT")
            || columnName.equalsIgnoreCase("PASSWORD_EXPIRY_DATE")
            || columnName.equalsIgnoreCase("DAYS_TO_EXPIRE_PASSWORD")
            || columnName.equalsIgnoreCase("DAYS_SINCE_PASSWORD_SET")
            || columnName.equalsIgnoreCase("PASSWORD_LAST_SET")
            || columnName.equalsIgnoreCase("EXCHANGE_SERVER_VERSION")
            || columnName.equalsIgnoreCase("MOBILE_SERVICE_FLAG")) {
            ret.add(0L);
            return ret;
         }

         if (columnName.equalsIgnoreCase("HIDDEN_TO_ADDRESSLISTS")
            || columnName.equalsIgnoreCase("DELIVER_AND_REDIRECT")
            || columnName.equalsIgnoreCase("REQUIRE_AUTH")
            || columnName.equalsIgnoreCase("PERMANENT_DELETION")
            || columnName.equalsIgnoreCase("ALLOW_DIALIN")) {
            ret.add("No");
         } else if (columnName.equalsIgnoreCase("HTTP_PROTOCOL")
            || columnName.equalsIgnoreCase("IMAP4_PROTOCOL")
            || columnName.equalsIgnoreCase("POP3_PROTOCOL")
            || columnName.equalsIgnoreCase("OMA")
            || columnName.equalsIgnoreCase("MAPI_PROTOCOL")
            || columnName.equalsIgnoreCase("ACTIVESYNC")) {
            ret.add("Enabled");
         } else if (columnName.equalsIgnoreCase("DOMAIN_NAME")) {
            ret.add(domainName);
         } else if (columnName.equalsIgnoreCase("LOGON_TO")) {
            ret.add("All Workstations");
         } else if (columnName.equalsIgnoreCase("IS_DELETED")) {
            ret.add(1);
         } else {
            if (!columnName.equalsIgnoreCase("ACCOUNT_EXPIRY_DATE")) {
               return null;
            }

            ret.add(-2L);
         }
      } else if (columnName.equalsIgnoreCase("WARN_AT")
         || columnName.equalsIgnoreCase("PROHIBIT_SEND_MESSAGES_AT")
         || columnName.equalsIgnoreCase("PROHIBIT_SEND_REC_MESSAGES_AT")) {
         String val = (String)values.get(0);
         StringBuilder ans = new StringBuilder();

         for (int i = 0; i < val.length() && val.charAt(i) != ' '; i++) {
            ans.append(val.charAt(i));
         }

         ret.add(ans.toString());
      } else if (ldapName.equalsIgnoreCase("LitigationHoldDuration")) {
         String val = (String)values.get(0);
         if (!val.equalsIgnoreCase("unlimited") && val.indexOf(46) != -1) {
            val = val.substring(0, val.indexOf(46));
         }

         ret.add(val);
      } else if (ldapName.equalsIgnoreCase("objectclass") || ldapName.equalsIgnoreCase("directReports")) {
         ret.add(values.get(values.size() - 1));
      } else if (columnName.equalsIgnoreCase("ACCOUNT_STATUS") || columnName.equalsIgnoreCase("COMPUTER_STATUS")) {
         int val = Integer.parseInt((String)values.get(0));
         ret.add(AttributeChangesUtil.getAccountStatus(val));
      } else if (columnName.equalsIgnoreCase("TRUSTED_FOR_DELEGATION")) {
         int val = Integer.parseInt((String)values.get(0));
         ret.add(AttributeChangesUtil.delegationTrust(val));
      } else if (columnName.equalsIgnoreCase("PWD_NEV_EXP_FLAG")) {
         int val = Integer.parseInt((String)values.get(0));
         if ((val & 65536) == 65536) {
            ret.add("True");
         } else {
            ret.add("False");
         }
      } else if (columnName.equalsIgnoreCase("Role")) {
         int val = Integer.valueOf((String)values.get(0));
         if ((val & 4096) == 4096) {
            ret.add("Workstation or Server");
         } else {
            ret.add("Domain Controller");
         }
      } else if (columnName.equalsIgnoreCase("GROUP_TYPE")) {
         String bitwtype = (String)values.get(0);
         int bitopt = Integer.parseInt(bitwtype);
         if ((bitopt & -2147483648) == Integer.MIN_VALUE) {
            ret.add("Security");
         } else {
            ret.add("Distribution");
         }
      } else if (columnName.equalsIgnoreCase("GROUP_SCOPE")) {
         String bitws = (String)values.get(0);
         int bitops = Integer.parseInt(bitws);
         if ((bitops & 2) == 2) {
            ret.add("Global");
         } else if ((bitops & 4) == 4) {
            ret.add("Domain Local");
         } else if ((bitops & 8) == 8) {
            ret.add("Universal");
         }
      } else if (columnName.equalsIgnoreCase("TYPE")) {
         String fileType = (String)values.get(0);
         if (fileType.equalsIgnoreCase("Folder")) {
            ret.add("Folder");
         } else {
            ret.add("File");
         }
      } else if (columnName.equalsIgnoreCase("DOMAIN_NAME")) {
         String domain = getDomainName((String)values.get(0), domainName);
         ret.add(domain);
      } else if (ldapName.equals("canonicalName")) {
         ret = values;
      } else if (columnName.equalsIgnoreCase("MAPI_RECIPIENT")) {
         if (values.get(0) != null) {
            ret.add(values.get(0).equals("1") ? "True" : "False");
         } else {
            ret.add("-");
         }
      } else if (columnName.equalsIgnoreCase("OU_NAME")) {
         String domain = getDomainName((String)values.get(0), domainName);
         String ouName = getOUName(domain, (String)values.get(0));
         if (!ouName.equals("")) {
            ret.add(ouName);
         } else {
            ret.add("-");
         }
      } else if (columnName.equalsIgnoreCase("OU_DN_NAME")) {
         String ouName = AttributeChangesUtil.getContainerDNFromDN((String)values.get(0));
         if (!ouName.equals("")) {
            ret.add(ouName);
         } else {
            ret.add("-");
         }
      } else if (ldapName.equalsIgnoreCase("msExchHideFromAddressLists")
         || ldapName.equalsIgnoreCase("deliverAndReDirect")
         || ldapName.equalsIgnoreCase("msExchRequireAuthToSendTo")
         || ldapName.equalsIgnoreCase("printDuplexSupported")
         || ldapName.equalsIgnoreCase("printKeepPrintedJobs")
         || ldapName.equalsIgnoreCase("printColor")
         || ldapName.equalsIgnoreCase("printCollate")
         || ldapName.equalsIgnoreCase("printStaplingSupported")
         || ldapName.equalsIgnoreCase("msNPAllowDialin")
         || ldapName.equalsIgnoreCase("mDBuseDefaults")) {
         if (values.get(0).equals("1")) {
            ret.add("Yes");
         } else {
            ret.add("No");
         }
      } else if (ldapName.equalsIgnoreCase("deletedItemFlags")) {
         if (values.get(0).equals("3")) {
            ret.add("No");
         } else {
            ret.add("Yes");
         }
      } else if (ldapName.equalsIgnoreCase("garbageCollPeriod")) {
         long l = Long.parseLong((String)values.get(0));
         l /= 86400L;
         ret.add(Long.valueOf(l).toString());
      } else if (columnName.equalsIgnoreCase("OMA")) {
         if (!values.get(0).equals("0") && !values.get(0).equals("1") && !values.get(0).equals("4") && !values.get(0).equals("5")) {
            ret.add("Disabled");
         } else {
            ret.add("Enabled");
         }
      } else if (columnName.equalsIgnoreCase("LCS_ENABLED")) {
         if (values.get(0).equals("1")) {
            ret.add("Enabled");
         } else if (values.get(0).equals("0")) {
            ret.add("Disabled");
         }
      } else if (columnName.equalsIgnoreCase("HTTP_PROTOCOL")) {
         if (values.contains(HTTP_DISABLE)) {
            ret.add("Disabled");
         } else if (values.contains(HTTP_DISABLE_X07)) {
            ret.add("Disabled");
         } else {
            ret.add("Enabled");
         }
      } else if (columnName.equalsIgnoreCase("IMAP4_PROTOCOL")) {
         String status = "Enabled";

         for (Object o : values) {
            String value = (String)o;
            if (value.startsWith(IMAP4_DISABLE_PREFIX)) {
               status = "Disabled";
               break;
            }
         }

         ret.add(status);
      } else if (columnName.equalsIgnoreCase("POP3_PROTOCOL")) {
         String status = "Enabled";

         for (Object ox : values) {
            String value = (String)ox;
            if (value.startsWith(POP3_DISABLE_PREFIX)) {
               status = "Disabled";
               break;
            }
         }

         ret.add(status);
      } else if (columnName.equalsIgnoreCase("MAPI_PROTOCOL")) {
         String status = "Enabled";

         for (Object oxx : values) {
            String value = (String)oxx;
            if (value.startsWith(MAPI_DISABLE_PREFIX)) {
               status = "Disabled";
               break;
            }
         }

         ret.add(status);
      } else if (columnName.equalsIgnoreCase("ACTIVESYNC")) {
         if (!values.get(0).equals("0") && !values.get(0).equals("1") && !values.get(0).equals("2") && !values.get(0).equals("3")) {
            ret.add("Disabled");
         } else {
            ret.add("Enabled");
         }
      } else if (columnName.equalsIgnoreCase("WHEN_CREATED")
         || columnName.equalsIgnoreCase("WHEN_CHANGED")
         || columnName.equalsIgnoreCase("LAST_LOGON_TIME")
         || columnName.equalsIgnoreCase("LAST_LOGON_TIMESTAMP")
         || columnName.equalsIgnoreCase("DAYS_SINCE_LAST_LOGON")
         || columnName.equalsIgnoreCase("LAST_LOGOFF_TIME")
         || columnName.equalsIgnoreCase("BAD_PASSWORD_TIME")
         || columnName.equalsIgnoreCase("ACCOUNT_EXPIRY_DATE")
         || columnName.equalsIgnoreCase("ACCOUNT_LOCK_ON_TIME")
         || columnName.equalsIgnoreCase("PASSWORD_LAST_SET")
         || columnName.equalsIgnoreCase("CHANGED_ON")
         || columnName.equalsIgnoreCase("CREATED_ON")
         || columnName.equalsIgnoreCase("MESSAGE_SIZE")
         || columnName.equalsIgnoreCase("CREATION_TIME")
         || columnName.equalsIgnoreCase("LAST_ACCESS_TIME")
         || columnName.equalsIgnoreCase("LAST_WRITE_TIME")
         || columnName.equalsIgnoreCase("MODIFIED_TIME")
         || columnName.equalsIgnoreCase("LOCK_OUT_TIME")) {
         long l = System.currentTimeMillis();

         try {
            l = Long.parseLong((String)values.get(0));
            if (columnName.equalsIgnoreCase("ACCOUNT_EXPIRY_DATE") && l >= 5223372036854775807L) {
               l = 0L;
            }
         } catch (Exception var14) {
            LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var14);
         }

         ret.add(l);
      } else if (columnName.equalsIgnoreCase("SIZE")) {
         long l = Long.parseLong((String)values.get(0));
         ret.add(l);
      } else if (columnName.equalsIgnoreCase("DAYS_SINCE_PASSWORD_SET")) {
         long longObj = Long.parseLong((String)values.get(0));
         long noDays = -1L;
         if (longObj != 0L) {
            noDays = AttributeChangesUtil.getNoOfDays(longObj);
         }

         ret.add(noDays);
      } else if (columnName.equalsIgnoreCase("LOCK_OUT_DURATION") || columnName.equalsIgnoreCase("LOCK_OUT_OBS_WINDOW")) {
         long l = Long.parseLong((String)values.get(0));
         l /= 600000000L;
         ret.add(Long.valueOf(l).toString());
      } else if (columnName.equalsIgnoreCase("PWD_PROPS")) {
         Integer integer = Integer.parseInt((String)values.get(0));
         if (integer.equals(0)) {
            ret.add("Disabled");
         } else {
            ret.add("Enabled");
         }
      } else if (columnName.equalsIgnoreCase("COMP_CONFIG")) {
         Integer integer = Integer.parseInt((String)values.get(0));
         if (integer.equals(0)) {
            ret.add("Enabled");
         } else if (integer.equals(1)) {
            ret.add("Enabled");
         } else if (integer.equals(2)) {
            ret.add("Disabled");
         } else if (integer.equals(3)) {
            ret.add("Disabled");
         } else {
            ret.add("Enabled");
         }
      } else if (columnName.equalsIgnoreCase("USER_CONFIG")) {
         Integer integer = Integer.parseInt((String)values.get(0));
         if (integer.equals(0)) {
            ret.add("Enabled");
         } else if (integer.equals(1)) {
            ret.add("Disabled");
         } else if (integer.equals(2)) {
            ret.add("Enabled");
         } else if (integer.equals(3)) {
            ret.add("Disabled");
         } else {
            ret.add("Enabled");
         }
      } else if (columnName.equalsIgnoreCase("USER_VERSION")) {
         int ver = Integer.parseInt((String)values.get(0));
         ret.add(ver / 65536);
      } else if (columnName.equalsIgnoreCase("COMPUTER_VERSION")) {
         int ver = Integer.parseInt((String)values.get(0));
         ret.add(ver % 65536);
      } else if (ldapName.equalsIgnoreCase("member")) {
         for (Object value : values) {
            Properties p = (Properties)value;
            String cn = p.getProperty("cn");
            if (columnName.equalsIgnoreCase("MEMBERS")) {
               ret.add(cn);
            } else if (columnName.equalsIgnoreCase("DISPLAY_MEMBERS")) {
               String dn = p.getProperty("distinguishedName");
               ret.add(dn);
            } else if (columnName.equalsIgnoreCase("GROUP_MEMBER_OBJECTGUID") || columnName.equalsIgnoreCase("MR_MEMBER_OBJECTGUID")) {
               String guid = p.getProperty("objectGUID");
               ret.add(guid);
            } else if (columnName.equalsIgnoreCase("IS_DELETED")) {
               ret.add("1");
            }
         }
      } else if (ldapName.equalsIgnoreCase("memberOf")) {
         for (Object valuex : values) {
            Properties p = (Properties)valuex;
            String guid = p.getProperty("objectGUID");
            String cn = p.getProperty("cn");
            if (columnName.equalsIgnoreCase("MEMBER_OF")) {
               ret.add(cn);
            }

            if (columnName.equalsIgnoreCase("MEMBEROF_LOCATION")) {
               String dn = p.getProperty("distinguishedName");
               String objectDomain = getDomainNamefromDN(dn);
               String ouName = getLocation(objectDomain, dn);
               if (!ouName.equals("")) {
                  if (cn != null) {
                     ret.add(cn + "[" + ouName + "]");
                  } else {
                     ret.add("-");
                  }
               } else {
                  ret.add(cn + "[ Users ]");
               }
            } else if (columnName.equalsIgnoreCase("GROUP_OBJECT_GUID")
               || columnName.equalsIgnoreCase("COMPUTERS_GROUP_GUID")
               || columnName.equalsIgnoreCase("MAILRECIPIENTS_GROUP_GUID")
               || columnName.equalsIgnoreCase("GROUP_MEMBEROF_OBJECTGUID")
               || columnName.equalsIgnoreCase("CONTACTS_GROUP_GUID")) {
               ret.add(guid);
            }
         }
      } else if ((columnName.equalsIgnoreCase("MANAGED_BY_DN") || !ldapName.equalsIgnoreCase("managedBy"))
         && !ldapName.equalsIgnoreCase("authOrig")
         && !ldapName.equalsIgnoreCase("unauthOrig")) {
         if (ldapName.equalsIgnoreCase("msRADIUSFramedIPAddress")) {
            int objValue = Integer.parseInt((String)values.get(0));
            String[] res = new String[4];
            String binaryVal = Integer.toBinaryString(objValue);
            StringBuilder tempStr = new StringBuilder("00000000000000000000000000000000");
            tempStr.replace(tempStr.length() - binaryVal.length(), tempStr.length(), binaryVal);
            int j = 0;
            StringBuilder result = new StringBuilder();

            for (int i = 0; i <= 3; j += 8) {
               res[i] = tempStr.substring(j, j + 8);
               result.append(Integer.parseInt(res[i], 2));
               if (i < 3) {
                  result.append(".");
               }

               i++;
            }

            ret.add(result.toString());
         } else if (ldapName.equalsIgnoreCase("channelDetails")) {
            for (Object valuex : values) {
               Properties px = (Properties)valuex;
               String displayName = px.getProperty("channelDisplayName");
               String membershipType = px.getProperty("MembershipType");
               String description = px.getProperty("channelDescription");
               String channelId = px.getProperty("channelId");
               Long waadDomainId = (Long)px.get("waadDomainId");
               if (columnName.equalsIgnoreCase("DISPLAY_NAME")) {
                  ret.add(displayName);
               }

               if (columnName.equalsIgnoreCase("CHANNEL_ID")) {
                  ret.add(channelId);
               }

               if (columnName.equalsIgnoreCase("DESCRIPTION")) {
                  ret.add(description);
               }

               if (columnName.equalsIgnoreCase("MEMBERSHIP_TYPE")) {
                  ret.add(membershipType);
               }

               if (columnName.equalsIgnoreCase("IS_DELETED")) {
                  ret.add("1");
               }

               if (columnName.equalsIgnoreCase("WAAD_DOMAIN_ID")) {
                  ret.add(Long.toString(waadDomainId));
               }
            }
         } else if (columnName.equalsIgnoreCase("TS_INHERIT_INITIAL_PROGRAM")) {
            if (values.get(0).equals("0")) {
               ret.add("Enabled");
            } else {
               ret.add("Disabled");
            }
         } else if (columnName.equalsIgnoreCase("TS_DC_DRIVES")
            || columnName.equalsIgnoreCase("TS_DC_PRINTERS")
            || columnName.equalsIgnoreCase("TS_DC_DEFAULT_PRINTER")
            || columnName.equalsIgnoreCase("TS_REMOTE_HOME_DIRECTORY")
            || columnName.equalsIgnoreCase("TS_ALLOW_LOGON")) {
            if (values.get(0).equals("0")) {
               ret.add("Disabled");
            } else {
               ret.add("Enabled");
            }
         } else if (columnName.equalsIgnoreCase("TS_END_DISCONNECTION")
            || columnName.equalsIgnoreCase("TS_ACTIVE_SESSION")
            || columnName.equalsIgnoreCase("TS_IDLE_SESSION")) {
            if (values.get(0).equals("0")) {
               ret.add("Never");
            } else {
               int duration = Integer.parseInt((String)values.get(0));
               duration /= 60000;
               String durationStr = Integer.valueOf(duration).toString();
               if (duration < 60) {
                  if (duration == 1) {
                     ret.add(MessageFormat.format("{0} minute", durationStr));
                  } else {
                     ret.add(MessageFormat.format("{0} minutes", durationStr));
                  }
               } else if (duration < 1440) {
                  duration /= 60;
                  if (duration == 1) {
                     ret.add(MessageFormat.format("{0} hour", durationStr));
                  }

                  ret.add(MessageFormat.format("{0} hours", durationStr));
               } else {
                  duration /= 1440;
                  if (duration == 1) {
                     ret.add(MessageFormat.format("{0} day", durationStr));
                  }

                  ret.add(MessageFormat.format("{0} days", durationStr));
               }
            }
         } else if (columnName.equalsIgnoreCase("TS_BROKEN_TIMEOUT")) {
            if (values.get(0).equals("0")) {
               ret.add("Session Disconnected");
            } else {
               ret.add("Session Terminated");
            }
         } else if (columnName.equalsIgnoreCase("TS_RECONNECT")) {
            if (values.get(0).equals("0")) {
               ret.add("Any Client");
            } else {
               ret.add("Originating Client");
            }
         } else if (columnName.equalsIgnoreCase("TS_SHADOWING")) {
            if (values.get(0).equals("0")) {
               ret.add("Disabled");
            } else if (values.get(0).equals("1")) {
               ret.add("Enabled");
            } else if (values.get(0).equals("2")) {
               ret.add("Enabled");
            } else if (values.get(0).equals("3")) {
               ret.add("Enabled");
            } else if (values.get(0).equals("4")) {
               ret.add("Enabled");
            }
         } else if (columnName.equalsIgnoreCase("TS_HOME_DRIVE")) {
            ArrayList tsHomeDir = (ArrayList)prop.get("tsServerRemoteHomeDir");
            if (tsHomeDir.get(0).equals("0")) {
               ret.add("Disabled");
            } else {
               ret = values;
            }
         } else if (columnName.equalsIgnoreCase("TS_HOME_DIRECTORY") || columnName.equalsIgnoreCase("TS_PROFILE_PATH")) {
            if (values.get(0).equals("")) {
               ret.add("-");
            } else {
               ret = values;
            }
         } else if (columnName.equalsIgnoreCase("TS_INITIAL_PROGRAM") || columnName.equalsIgnoreCase("TS_WORKING_DIRECTORY")) {
            ArrayList tsInheritInitial = (ArrayList)prop.get("tsInheritInitialProgram");
            if (!tsInheritInitial.get(0).equals("1") && !values.get(0).equals("")) {
               ret = values;
            } else {
               ret.add("-");
            }
         } else if (columnName.equalsIgnoreCase("IS_DELETED")) {
            String isDeleted = (String)values.get(0);
            if (isDeleted.equals("1")) {
               ret.add(0);
            } else {
               ret.add(1);
            }
         } else if (prop.get("isCMA") != null && (Boolean)prop.get("isCMA")) {
            if (!columnName.equalsIgnoreCase("OBJECT_GUID") && !columnName.equalsIgnoreCase("INDEX")) {
               return values;
            }
         } else if (attributesValueHandler != null) {
            ret = attributesValueHandler.getDBCustomizedValues(domainName, columnName, ldapName, prop);
            if (ret == null || ret.size() == 0) {
               ret = values;
            }
         } else {
            ret = values;
         }
      } else {
         for (Object obj : values) {
            if (obj instanceof Properties) {
               Properties pxx = (Properties)obj;
               String cnx = pxx.getProperty("cn");
               ret.add(cnx);
            } else if (obj instanceof String) {
               String cnx = (String)obj;
               if (ldapName.equalsIgnoreCase("managedBy")) {
                  cnx = AttributeChangesUtil.getNameFromDN(cnx);
               }

               ret.add(cnx);
            }
         }
      }

      return ret;
   }

   public static ArrayList getBooleanFieldValues(ArrayList values) {
      try {
         if (values != null && values.size() != 0) {
            String val = values.remove(0).toString();
            if (!val.equals("1") && !val.equalsIgnoreCase("true") && !val.equalsIgnoreCase("Yes")) {
               values.add("0");
            } else {
               values.add("1");
            }
         } else {
            values = new ArrayList();
            values.add("0");
         }
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var2);
      }

      return values;
   }

   public static String getOUName(String domainName, String distinguishedName) throws DataAccessException {
      String dn = distinguishedName.toLowerCase();
      StringBuilder sb = new StringBuilder();

      for (Object o : loadDomainList()) {
         Properties domainProp = (Properties)o;
         if (((String)domainProp.get("DOMAIN_NAME")).equalsIgnoreCase(domainName)) {
            String defaultNamingContext = domainProp.getProperty("DEFAULT_NAMING_CONTEXT");
            if (!dn.contains(defaultNamingContext.toLowerCase())) {
               return "";
            }

            try {
               if (!defaultNamingContext.equalsIgnoreCase(distinguishedName)) {
                  String ouDNString = distinguishedName.substring(0, distinguishedName.length() - defaultNamingContext.length() - 1);
                  LdapName name = new LdapName(ouDNString);
                  List rdns = name.getRdns();

                  for (int i1 = 0; i1 < rdns.size() - 1; i1++) {
                     Rdn rdn = (Rdn)rdns.get(i1);
                     if (sb.length() != 0) {
                        sb.append("/");
                     }

                     sb.append(rdn.getValue());
                  }
               }
            } catch (Exception var14) {
               LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var14);
            }
         }
      }

      return sb.toString();
   }

   private static ArrayList loadDomainList() throws DataAccessException {
      ArrayList domainList = (ArrayList)CacheHandler.get("domainInfo", false, true);
      if (domainList == null || domainList.isEmpty()) {
         domainList = new ArrayList();

         try {
            for (Object o : getDomainsList()) {
               Properties domainProp = new Properties();
               String domainName = (String)o;
               Properties p = getDomainDataAsProps(domainName);
               domainProp.put("DOMAIN_NAME", domainName);
               domainProp.put("DEFAULT_NAMING_CONTEXT", p.get("DEFAULT_NAMING_CONTEXT"));
               domainProp.put("IS_DEFAULT_DOMAIN", p.get("IS_DEFAULT_DOMAIN"));
               domainProp.put("DOMAIN_FLAT_NAME", p.get("DOMAIN_FLAT_NAME"));
               ArrayList ouList = new ArrayList();
               Criteria c = new Criteria(Column.getColumn("ADSADOUGeneralDetails", "DOMAIN_ID"), p.getProperty("DOMAIN_ID"), 0);
               c = c.and(new Criteria(Column.getColumn("ADSADOUGeneralDetails", "IS_DELETED"), 1, 0));
               SelectQuery query = new SelectQueryImpl(Table.getTable("ADSADOUGeneralDetails"));
               query.addSelectColumn(Column.getColumn("ADSADOUGeneralDetails", "UNIQUE_ID"));
               query.addSelectColumn(Column.getColumn("ADSADOUGeneralDetails", "DISTINGUISHED_NAME"));
               query.addSelectColumn(Column.getColumn("ADSADOUGeneralDetails", "NAME"));
               query.addSelectColumn(Column.getColumn("ADSADOUGeneralDetails", "OBJECT_GUID"));
               query.setCriteria(c);
               query.addSortColumn(new SortColumn(Column.getColumn("ADSADOUGeneralDetails", "NAME"), true));
               DataObject ouObj = CommonUtil.getPersistence().get(query);
               Iterator ouIterations = ouObj.getRows("ADSADOUGeneralDetails");

               while (ouIterations.hasNext()) {
                  Properties ouProp = new Properties();
                  Row ou = (Row)ouIterations.next();
                  String dn = (String)ou.get("DISTINGUISHED_NAME");
                  String name = (String)ou.get("NAME");
                  if (dn == null) {
                     dn = "";
                  }

                  if (name == null) {
                     name = "";
                  }

                  ouProp.put("DISTINGUISHED_NAME", dn);
                  ouProp.put("OU_NAME", name);
                  ouList.add(ouProp);
               }

               domainProp.put("ouList", ouList);
               domainList.add(domainProp);
            }

            CacheHandler.put("domainInfo", domainList, 1800L, false, true);
         } catch (Exception var16) {
            LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var16);
            throw var16;
         }
      }

      return domainList;
   }

   private static Properties getDomainDataAsProps(String domainName) {
      String cacheName = domainName + "_properties";
      String domainId = "";
      String forestId = "";
      Properties domainProps = (Properties)CacheHandler.get(cacheName);
      if (domainProps == null) {
         try {
            domainProps = new Properties();
            Criteria domainCriteria = new Criteria(Column.getColumn(ADSDomainHandler.tableName, "DOMAIN_NAME"), domainName, 0, false);
            domainCriteria = domainCriteria.or(new Criteria(Column.getColumn(ADSDomainHandler.tableName, "DOMAIN_FLAT_NAME"), domainName, 0, false));
            domainCriteria = domainCriteria.or(new Criteria(Column.getColumn(ADSDomainHandler.tableName, "DOMAIN_DNS_NAME"), domainName, 0, false));
            DataObject dataObj = CommonUtil.getPersistence().get(ADSDomainHandler.tableName, domainCriteria);
            Row domainRow = dataObj.getRow(ADSDomainHandler.tableName);
            if (domainRow == null) {
               return domainProps;
            }

            for (Object name : domainRow.getColumns()) {
               String columnName = (String)name;
               if (columnName.equals("DOMAIN_NAME")) {
                  domainName = (String)domainRow.get(columnName);
               }

               if (columnName.equals("DOMAIN_ID")) {
                  domainId = Long.toString((Long)domainRow.get(columnName));
               }

               if (columnName.equals("FOREST_ID")) {
                  forestId = Long.toString((Long)domainRow.get(columnName));
               }

               if (domainRow.get(columnName) != null) {
                  domainProps.put(columnName, domainRow.get(columnName));
               }
            }

            Criteria dcCriteria = new Criteria(Column.getColumn(ADSDomainHandler.tableDCName, "DOMAIN_ID"), domainId, 0);
            dataObj = CommonUtil.getPersistence().get(ADSDomainHandler.tableDCName, dcCriteria);
            Iterator iter = dataObj.getRows(ADSDomainHandler.tableDCName, dcCriteria);
            ArrayList dcNames = new ArrayList();
            ArrayList dcDetails = new ArrayList();

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               String dcName = (String)row.get("DOMAIN_CONTROLLER_NAME");
               String msg = (String)row.get("MESSAGE");
               Properties dcProps = new Properties();
               dcProps.put("DOMAIN_CONTROLLER_NAME", dcName);
               if (msg != null) {
                  dcProps.put("MESSAGE", msg);
               }

               dcProps.put("PRIORITY_ID", row.get("PRIORITY_ID"));
               dcDetails.add(dcProps);
               dcNames.add(dcName);
            }

            domainProps.put("DC_DETAILS", dcDetails);
            domainProps.put("DOMAIN_CONTROLLER_LIST", dcNames);
            CacheHandler.put(cacheName, domainProps, 1800L);
         } catch (Exception var17) {
            LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var17);
         }
      }

      return domainProps;
   }

   private static void getCustomRowUtil() throws Exception {
      ObjectFactory.getInstance();
      String className = ObjectFactory.getImplClass("ADSYNC_ROW_HANDLER");
      if (className != null && !className.equals("")) {
         attributesValueHandler = (AttributesValueHandler)ObjectFactory.getInstance().getImpl("ADSYNC_ROW_HANDLER", true);
      }
   }

   private static ArrayList getDomainsList() throws DataAccessException {
      ArrayList domainList = (ArrayList)CacheHandler.get("domainList", false, true);
      if (domainList == null || domainList.isEmpty()) {
         domainList = new ArrayList();
         DataObject dataObject = CommonUtil.getPersistence().get(ADSDomainHandler.tableName, (Criteria)null);
         Iterator iterator = dataObject.getRows(ADSDomainHandler.tableName);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String domainName = (String)row.get("DOMAIN_NAME");
            if (!domainList.contains(domainName)) {
               domainList.add(domainName);
            }
         }

         CacheHandler.put("domainList", domainList, 1800L, false, true);
      }

      return domainList;
   }

   private static String getDomainNamefromDN(String distinguishedName) {
      String domainName = "";

      try {
         LdapName ldapDn = new LdapName(distinguishedName);
         List rdnslist = ldapDn.getRdns();

         int ind;
         for (ind = rdnslist.size() - 1; ind >= 0; ind--) {
            Rdn rdn = (Rdn)rdnslist.get(ind);
            if (rdn.getType().equalsIgnoreCase("dc")) {
               break;
            }
         }

         String defaultNC = ldapDn.getPrefix(ind + 1).toString();
         Hashtable domainList = DomainCache.getDefaultNamingContextVsDomainName();

         for (Object o : domainList.keySet()) {
            String defNC = (String)o;
            if (defNC.equalsIgnoreCase(defaultNC)) {
               return (String)domainList.get(defNC);
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception occured with e : ", (Throwable)var10);
      }

      return domainName;
   }

   public static String getLocation(String domainName, String distinguishedName) throws DataAccessException {
      String domainDNSName = AttributeChangesUtil.getDomainDNSName(domainName);
      StringBuilder location = new StringBuilder(domainDNSName);
      String ouname = getOUName(domainName, distinguishedName);
      if (!ouname.equals("")) {
         location.append("/");
         location.append(ouname);
      }

      return location.toString();
   }

   private static String getDomainName(String valueFromSync, String domainName) throws DataAccessException {
      String dn = valueFromSync.substring(valueFromSync.indexOf("DC=")).toLowerCase();

      for (Object object : loadDomainList()) {
         Properties prop = (Properties)object;
         String defaultName = prop.getProperty("DEFAULT_NAMING_CONTEXT");
         if (defaultName.equalsIgnoreCase(dn)) {
            return prop.getProperty("DOMAIN_NAME");
         }
      }

      return domainName;
   }

   static {
      try {
         getCustomRowUtil();
      } catch (Exception var1) {
         throw new RuntimeException(var1);
      }

      LOGGER = Logger.getLogger(RowUtil.class.getName());
   }
}
