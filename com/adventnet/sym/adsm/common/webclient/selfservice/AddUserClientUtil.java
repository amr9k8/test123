package com.adventnet.sym.adsm.common.webclient.selfservice;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.usermanagement.AddUserHandler;
import com.adventnet.sym.adsm.common.server.usermanagement.UserMgmtUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;

public class AddUserClientUtil {
   private static Logger logger = Logger.getLogger(AddUserClientUtil.class.getName());

   public static Integer getIntegerValue(String attribute, String value) {
      Integer integer = 0;

      try {
         if (attribute.equalsIgnoreCase("ACCOUNT_STATUS")) {
            integer = 512;
         }

         return Integer.valueOf(value);
      } catch (Exception var4) {
         var4.printStackTrace();
         return integer;
      }
   }

   public static Long getLongValue(String value) {
      Long long1 = 0L;

      try {
         return Long.valueOf(value);
      } catch (Exception var3) {
         var3.printStackTrace();
         return long1;
      }
   }

   public static Boolean getBooleanValue(String value) {
      Boolean boolean1 = false;

      try {
         if (!value.equals("1")) {
            return Boolean.valueOf(value);
         }

         boolean1 = true;
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return boolean1;
   }

   public static void initComboValues(SelfServiceBean userBean) {
      userBean.set("homeDriveList", UserMgmtUtil.homeDriveList);
      userBean.set("tsHomeDriveList", UserMgmtUtil.homeDriveList);
      userBean.set("disconnectionValues", UserMgmtUtil.sessionValuesList);
      userBean.set("disconnectionLabel", UserMgmtUtil.sessionLabelList);
      userBean.set("activeSessionValues", UserMgmtUtil.sessionValuesList);
      userBean.set("activeSessionLabel", UserMgmtUtil.sessionLabelList);
      userBean.set("idleSessionValues", UserMgmtUtil.sessionValuesList);
      userBean.set("idleSessionLabel", UserMgmtUtil.sessionLabelList);
   }

   public static void setProtocolSettings(ArrayList<String> list, SelfServiceBean userBean) {
      String encoding = System.getProperty("file.encoding");
      if (encoding.equalsIgnoreCase("cp1252")) {
         encoding = "ISO-8859-1";
      }

      String owaccess = "owaEnable";
      String pop = "popEnable";
      String imap = "imapEnable";
      String special = "§";
      if (!list.isEmpty()) {
         for (String string : list) {
            if (string.equalsIgnoreCase(
               "HTTP" + special + "1" + special + "1" + special + "" + special + "" + special + "" + special + "" + special + "" + special + ""
            )) {
               owaccess = "owaEnable";
            } else if (string.equalsIgnoreCase(
               "HTTP" + special + "0" + special + "1" + special + "" + special + "" + special + "" + special + "" + special + "" + special + ""
            )) {
               owaccess = "owaDisable";
            } else if (string.equalsIgnoreCase(
               "POP3"
                  + special
                  + "1"
                  + special
                  + "1"
                  + special
                  + "4"
                  + special
                  + ""
                  + encoding
                  + ""
                  + special
                  + "0"
                  + special
                  + ""
                  + special
                  + ""
                  + special
                  + ""
            )) {
               pop = "popEnable";
            } else if (string.equalsIgnoreCase(
               "POP3"
                  + special
                  + "0"
                  + special
                  + "1"
                  + special
                  + "4"
                  + special
                  + ""
                  + encoding
                  + ""
                  + special
                  + "0"
                  + special
                  + ""
                  + special
                  + ""
                  + special
                  + ""
            )) {
               pop = "popDisable";
            } else if (string.equalsIgnoreCase(
               "IMAP4"
                  + special
                  + "1"
                  + special
                  + "1"
                  + special
                  + "4"
                  + special
                  + ""
                  + encoding
                  + ""
                  + special
                  + "0"
                  + special
                  + "1"
                  + special
                  + "0"
                  + special
                  + "0"
            )) {
               imap = "imapEnable";
            } else if (string.equalsIgnoreCase(
               "IMAP4"
                  + special
                  + "0"
                  + special
                  + "1"
                  + special
                  + "4"
                  + special
                  + " "
                  + encoding
                  + ""
                  + special
                  + "0"
                  + special
                  + "1"
                  + special
                  + "0"
                  + special
                  + "0"
            )) {
               imap = "imapDisable";
            }
         }
      }

      userBean.set("owaccess", owaccess);
      userBean.set("pop", pop);
      userBean.set("imap", imap);
   }

   public static void setExchangeAttributes(SelfServiceBean userBean, String domainName) {
      String oma = (String)userBean.get("OMA");
      String omaccess = "omaEnable";
      String uis = "uisEnable";
      String updNotify = "updNotifyEnable";
      if (oma != null && !oma.equals("")) {
         if (oma.equals("0")) {
            omaccess = "omaEnable";
            uis = "uisEnable";
            updNotify = "updNotifyEnable";
         } else if (oma.equals("2")) {
            omaccess = "omaDisable";
            uis = "uisEnable";
            updNotify = "updNotifyEnable";
         } else if (oma.equals("5")) {
            omaccess = "omaEnable";
            uis = "uisDisable";
            updNotify = "updNotifyDisable";
         } else if (oma.equals("1")) {
            omaccess = "omaEnable";
            uis = "uisEnable";
            updNotify = "updNotifyDisable";
         } else if (oma.equals("3")) {
            omaccess = "omaDisable";
            uis = "uisEnable";
            updNotify = "updNotifyDisable";
         } else if (oma.equals("7")) {
            omaccess = "omaDisable";
            uis = "uisDisable";
            updNotify = "updNotifyDisable";
         }
      }

      userBean.set("omaccess", omaccess);
      userBean.set("uis", uis);
      userBean.set("updNotify", updNotify);
      Long KEEP_DELETED_ITEMS = (Long)userBean.get("KEEP_DELETED_ITEMS");
      Long days = KEEP_DELETED_ITEMS / 86400L;
      userBean.set("keepDelItemsDays", days.toString());
      String forwardTo = (String)userBean.get("FORWARD_TO");
      if (!forwardTo.equals("")) {
         userBean.set("forwardToText", UserMgmtUtil.getMOBDisplayNameFromDN(domainName, forwardTo));
      }
   }

   public static void setAccountProperties(SelfServiceBean userBean, String domainName) {
      Long ACCOUNT_EXPIRY_DATE = (Long)userBean.get("ACCOUNT_EXPIRY_DATE");
      String dateString = new SimpleDateFormat("yyyy/MM/dd").format(new Date(System.currentTimeMillis()));
      String accountExpiresStatus = "never";
      if (!ACCOUNT_EXPIRY_DATE.equals(0L) && ACCOUNT_EXPIRY_DATE < 5223372036854775807L) {
         accountExpiresStatus = "endOf";
         dateString = new SimpleDateFormat("yyyy/MM/dd").format(new Date(CommonUtil.getSystemTimeFromFileTime(ACCOUNT_EXPIRY_DATE)));
      }

      userBean.set("accountExpiresStatus", accountExpiresStatus);
      userBean.set("accountExpiresValue", dateString);
      String logonTo = (String)userBean.get("LOGON_TO");
      if (logonTo != null && !logonTo.equals("")) {
         userBean.set("logonSystems", logonTo);
         userBean.set("logonToPermission", "followingComputers");
      }
   }

   public static void setTSProperties(SelfServiceBean userBean) {
      String homeTsDirectory = (String)userBean.get("TS_HOME_DIRECTORY");
      if (homeTsDirectory.startsWith("\\")) {
         userBean.set("TS_REMOTE_HOME_DIRECTORY", "1");
         userBean.set("networkTsHomeDirectory", homeTsDirectory);
         userBean.set("localTsHomeDirectory", "");
      } else {
         userBean.set("TS_REMOTE_HOME_DIRECTORY", "0");
         userBean.set("TS_HOME_DRIVE", UserMgmtUtil.homeDriveList.get(UserMgmtUtil.homeDriveList.size() - 1));
         userBean.set("networkTsHomeDirectory", "");
         userBean.set("localTsHomeDirectory", homeTsDirectory);
      }

      String TS_INHERIT_INITIAL_PROGRAM = (String)userBean.get("TS_INHERIT_INITIAL_PROGRAM");
      if (TS_INHERIT_INITIAL_PROGRAM.equals("0")) {
         userBean.set("tsInheritInitial", true);
      } else {
         userBean.set("tsInheritInitial", false);
      }

      String TS_ALLOW_LOGON = (String)userBean.get("TS_ALLOW_LOGON");
      if (TS_ALLOW_LOGON.equals("0")) {
         userBean.set("tsAllowLogOn", false);
      }

      String TS_DC_DRIVES = (String)userBean.get("TS_DC_DRIVES");
      if (TS_DC_DRIVES.equals("0")) {
         userBean.set("tsDcDrives", false);
      }

      String TS_DC_PRINTERS = (String)userBean.get("TS_DC_PRINTERS");
      if (TS_DC_PRINTERS.equals("0")) {
         userBean.set("tsDcPrinters", false);
      }

      String TS_DC_DEFAULT_PRINTER = (String)userBean.get("TS_DC_DEFAULT_PRINTER");
      if (TS_DC_DEFAULT_PRINTER.equals("0")) {
         userBean.set("tsDcDedaultPrinter", false);
      }
   }

   public static void setCustomAttributes(SelfServiceBean userBean, ArrayList<Properties> arrayList) {
      if (!arrayList.isEmpty()) {
         String[] ldapNames = new String[arrayList.size()];
         String[] ldapValues = new String[arrayList.size()];

         for (Properties properties : arrayList) {
            int i = arrayList.indexOf(properties);
            ldapNames[i] = properties.getProperty("CUSTOM_ATTRIB_NAME");
            ldapValues[i] = properties.getProperty("CUSTOM_ATTRIB_VALUE");
         }

         userBean.set("CUSTOM_ATTRIB_NAME", ldapNames);
         userBean.set("CUSTOM_ATTRIB_VALUE", ldapValues);
      }
   }

   public static ArrayList getUpdatedBean(
      SelfServiceBean amBean, SelfServiceBean bmBean, String distinguishedName, Long policyId, String domainName, Long[] ids
   ) {
      ArrayList<Hashtable> list = new ArrayList<>();
      new ArrayList();
      ArrayList<Hashtable> userList = new ArrayList<>();
      Hashtable hash = new Hashtable();
      Map amMap = amBean.getMap();
      Map bmMap = bmBean.getMap();
      String[][] multiPassProps = new String[][]{UserMgmtUtil.multiValuAttribs, UserMgmtUtil.passwordAttribs};
      String[][] mailBoxProps = new String[][]{
         UserMgmtUtil.exchangePropCheckEmpty, UserMgmtUtil.exchangePropCheckDefault, UserMgmtUtil.exchangeServerAttributes, UserMgmtUtil.exchangePropNoCheck
      };
      String[][] mailEnabledProps = new String[][]{
         UserMgmtUtil.mailEnablePropCheckEmpty, UserMgmtUtil.mailEnablePropCheckDefault, UserMgmtUtil.mailEnablePropNoCheck
      };
      String[][][] genAttributes = new String[][][]{UserMgmtUtil.attribsCheckEmpty, UserMgmtUtil.attribsCheckDefault};
      ArrayList authList = getAuthList(ids);
      String homeFolder = (String)amMap.get("homeFolder");
      int uac = (Integer)amMap.get("ACCOUNT_STATUS");
      amMap.put("ACCOUNT_STATUS", uac);
      if (homeFolder.equalsIgnoreCase("local")) {
         String localHomeDirectory = (String)amMap.get("localHomeDirectory");
         amMap.put("HOME_DIRECTORY", localHomeDirectory);
      } else if (homeFolder.equalsIgnoreCase("connect")) {
         String networkHomeDirectory = (String)amMap.get("networkHomeDirectory");
         amMap.put("HOME_DIRECTORY", (String)amMap.get("networkHomeDirectory"));
      }

      Hashtable currentCustomIds = (Hashtable)amMap.get("CUSTOM_ID_VS_VALUE");
      Hashtable previousCustomIds = (Hashtable)bmMap.get("CUSTOM_ID_VS_VALUE");
      ArrayList keyList = new ArrayList();
      Hashtable valueHash = new Hashtable();
      Enumeration e = currentCustomIds.keys();

      while (e.hasMoreElements()) {
         String currKey = (String)e.nextElement();
         String[] curValArr = (String[])currentCustomIds.get(currKey);
         String prevVal = (String)previousCustomIds.get(currKey);
         logger.log(Level.INFO, "Current Key :" + currKey + "---" + Arrays.<String>asList(curValArr) + "---" + prevVal);
         if (curValArr.length == 1) {
            String currVal = curValArr[0];
            if (!currVal.equalsIgnoreCase(prevVal)) {
               keyList.add(new Long(currKey));
               valueHash.put(currKey, curValArr);
            }
         } else {
            ArrayList list1 = new ArrayList<>(Arrays.asList(curValArr));
            ArrayList list2 = new ArrayList<>(Arrays.asList(prevVal.split(",")));
            if (list1.size() == list2.size()) {
               int size = list1.size();

               for (int s = 0; s < size; s++) {
                  String list2Val = (String)list2.get(s);
                  if (list1.contains(list2Val.trim())) {
                     list1.remove(list2Val.trim());
                     list2.remove(s);
                     s--;
                     size--;
                  }
               }
            }

            if (list1.size() > 0 || list2.size() > 0) {
               keyList.add(new Long(currKey));
               valueHash.put(currKey, curValArr);
            }
         }
      }

      Hashtable nameHash = UserMgmtUtil.getColValueForModifyId(keyList.toArray(new Long[keyList.size()]), "ATTRIB_COLUMN_NAME");
      logger.log(Level.INFO, "Custom column headers:- :::" + nameHash);
      Enumeration ex = nameHash.keys();

      while (ex.hasMoreElements()) {
         String key = (String)ex.nextElement();
         String columnName = (String)nameHash.get(key);
         Hashtable colValHash = new Hashtable();
         colValHash.put("ATTRIB_COLUMN_NAME", columnName);
         colValHash.put("MODIFY_ID", key);
         Hashtable h = AddUserHandler.getInstance().getAttributeDetails(colValHash);
         String[] valArray = (String[])valueHash.get(key);
         if (valArray.length == 1) {
            h.put("ATTRIB_VALUE", valArray[0]);
         } else {
            long count = valArray.length;
            h.put("ATTRIB_VALUE", new ArrayList<>(Arrays.asList(valArray)));
            h.put("ATTRIB_VALUE_COUNT", count);
         }

         list.add(h);
      }

      for (String[][] generalAttributes : genAttributes) {
         for (String[] strings : generalAttributes) {
            for (String string : strings) {
               if ((
                     string.equals("HOME_DIRECTORY")
                        || string.equals("PROFILE_PATH")
                        || string.equals("TS_PROFILE_PATH")
                        || string.equals("TS_HOME_DIRECTORY")
                        || string.equals("TS_WORKING_DIRECTORY")
                  )
                  && !amMap.get(string).equals(bmMap.get(string))) {
                  String value = getFormatValue(domainName, amMap.get(string).toString(), amBean);
                  if (!value.equals("")) {
                     amMap.put(string, value);
                  }
               }

               assignModifiedValues(string, amMap, bmMap, list, authList);
            }
         }
      }

      String mailEnabled = (String)amMap.get("mailEnabled");
      if (mailEnabled.equalsIgnoreCase("mailBox")) {
         for (String[] mailBox : mailBoxProps) {
            for (String string : mailBox) {
               assignModifiedValues(string, amMap, bmMap, list, authList);
            }
         }
      } else if (mailEnabled.equalsIgnoreCase("mail")) {
         for (String[] mailEnable : mailEnabledProps) {
            for (String string : mailEnable) {
               assignModifiedValues(string, amMap, bmMap, list, authList);
            }
         }
      } else {
         assignModifiedValues("EMAIL_ADDRESS", amMap, bmMap, list, authList);
      }

      Integer COUNTRY_CODE = (Integer)amMap.get("COUNTRY_CODE");
      if (COUNTRY_CODE != null && !COUNTRY_CODE.equals(-1)) {
         for (String string : UserMgmtUtil.generalProp) {
            assignModifiedValues(string, amMap, bmMap, list, authList);
         }
      }

      for (String[] props : multiPassProps) {
         for (String string : props) {
            assignModifiedValues(string, amMap, bmMap, list, authList);
         }
      }

      Hashtable h = AddUserHandler.getInstance().getAttributeDetails("ATTRIB_COLUMN_NAME", "DISTINGUISHED_NAME");
      h.put("ATTRIB_VALUE", distinguishedName);
      list.add(h);
      JSONArray readOnlyArray = getReadOnlyAttributes(policyId);
      if (readOnlyArray != null && readOnlyArray.length() != 0) {
         removeReadOnlyAttributes(readOnlyArray, list);
      }

      hash.put("USER_VALUES", list);
      hash.put("USER_INDEX", 0L);
      userList.add(hash);
      return userList;
   }

   private static void removeReadOnlyAttributes(JSONArray jsonArray, ArrayList<Hashtable> list) {
      try {
         for (int i = 0; i < jsonArray.length(); i++) {
            for (int index = 0; index < list.size(); index++) {
               Hashtable hash = list.get(index);
               String attribName = (String)hash.get("ATTRIB_COLUMN_NAME");
               if (attribName.equalsIgnoreCase(jsonArray.getString(i))) {
                  list.remove(index);
                  break;
               }
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static void assignModifiedValues(String keyColumn, Map amMap, Map bmMap, ArrayList<Hashtable> list, ArrayList authList) {
      Hashtable h = AddUserHandler.getInstance().getAttributeDetails("ATTRIB_COLUMN_NAME", keyColumn);
      Long modifyId = (Long)h.get("MODIFY_ID");
      boolean authorized = false;
      if (authList.contains(modifyId)) {
         authorized = true;
      } else if ("ACCOUNT_STATUS".equalsIgnoreCase(keyColumn)) {
         for (Long columnId : UserMgmtUtil.unMatchAccountColumn) {
            if (authList.contains(columnId)) {
               authorized = true;
            }
         }
      } else if ("PROTOCOL_SETTINGS".equalsIgnoreCase(keyColumn)) {
         for (Long columnIdx : UserMgmtUtil.unMatchExchangeColumn) {
            if (authList.contains(columnIdx)) {
               authorized = true;
            }
         }
      }

      if (authorized) {
         if (keyColumn.equals("MEMBER_OF")
            || keyColumn.equals("REJECT_MESSAGES_FROM")
            || keyColumn.equals("ACCEPT_MESSAGES_FROM")
            || keyColumn.equals("SEND_ON_BEHALF")) {
            ArrayList<String> bufList = new ArrayList<>();
            ArrayList amList = (ArrayList)amMap.get(keyColumn);
            ArrayList bmList = (ArrayList)bmMap.get(keyColumn);
            if (!amList.equals(bmList)) {
               for (int i = 0; i < amList.size(); i++) {
                  Properties p = (Properties)amList.get(i);
                  String dn = (String)p.get("Distinguished_Name");
                  if (keyColumn.equals("MEMBER_OF")) {
                     if (!bmList.contains(p)) {
                        bufList.add(dn);
                     }
                  } else {
                     bufList.add(dn);
                  }
               }

               h.put("ATTRIB_VALUE", bufList);
               list.add(h);
            }
         } else if (keyColumn.equals("PROTOCOL_SETTINGS") || keyColumn.equals("EMAIL_PROXY_ADDRESSES")) {
            ArrayList<String> bufList = new ArrayList<>();
            ArrayList amList = (ArrayList)amMap.get(keyColumn);
            ArrayList bmList = (ArrayList)bmMap.get(keyColumn);
            if (!amList.equals(bmList)) {
               for (int ix = 0; ix < amList.size(); ix++) {
                  String dn = (String)amList.get(ix);
                  bufList.add(dn);
               }

               h.put("ATTRIB_VALUE", bufList);
               list.add(h);
            }
         } else if (keyColumn.equals("PASSWORD")) {
            String password = (String)amMap.get(keyColumn);
            if (password != null && !password.equals("")) {
               h.put("ATTRIB_VALUE", password);
               list.add(h);
            }
         } else if (keyColumn.equalsIgnoreCase("HOME_DRIVE")) {
            String homeFolder = (String)amMap.get("homeFolder");
            String keyValue = (String)amMap.get(keyColumn);
            if (homeFolder.equals("local") && bmMap.get("homeFolder").toString().equals("connect")) {
               h.put("ATTRIB_VALUE", keyValue);
               list.add(h);
            } else if (homeFolder.equals("connect")
               && (keyValue.equalsIgnoreCase("Z:") && bmMap.get("homeFolder").toString().equals("local") || !keyValue.equals((String)bmMap.get(keyColumn)))) {
               h.put("ATTRIB_VALUE", keyValue);
               list.add(h);
            }
         } else if (keyColumn.equalsIgnoreCase("LOGON_NAME")) {
            String preLogon = (String)bmMap.get(keyColumn) + "@" + (String)bmMap.get("UPN_SUFFIX");
            String postLogon = (String)amMap.get(keyColumn);
            if (!postLogon.equals("") && !preLogon.equalsIgnoreCase(postLogon)) {
               h.put("ATTRIB_VALUE", postLogon);
               list.add(h);
            }
         } else if (keyColumn.equals("ACCOUNT_EXPIRY_DATE")) {
            Long accountPostExpires = (Long)amMap.get(keyColumn);
            Long accountPreExpires = (Long)bmMap.get(keyColumn);
            if (accountPreExpires.equals(Long.MAX_VALUE)) {
               accountPreExpires = 0L;
            }

            if (accountPostExpires.equals(Long.MAX_VALUE)) {
               accountPostExpires = 0L;
            }

            if (!accountPostExpires.equals(accountPreExpires)) {
               h.put("ATTRIB_VALUE", amMap.get(keyColumn).toString());
               list.add(h);
            }
         } else if (keyColumn.equals("PASSWORD_LAST_SET")) {
            Long readPwdLast = (Long)bmMap.get(keyColumn);
            Long setPwdLast = (Long)amMap.get(keyColumn);
            if (!setPwdLast.equals(readPwdLast) && (!readPwdLast.equals(0L) && !setPwdLast.equals(-1L) || readPwdLast.equals(0L) && setPwdLast.equals(-1L))) {
               h.put("ATTRIB_VALUE", amMap.get(keyColumn).toString());
               list.add(h);
            }
         } else if (keyColumn.equals("ACCOUNT_STATUS")) {
            int postuac = (Integer)amMap.get("ACCOUNT_STATUS");
            int preuac = (Integer)bmMap.get("ACCOUNT_STATUS");
            int diff = 0;
            if (preuac > postuac) {
               diff = preuac - postuac;
            } else if (postuac > preuac) {
               diff = postuac - preuac;
            }

            if (diff != 0 && diff != 32) {
               h.put("ATTRIB_VALUE", amMap.get(keyColumn).toString());
               list.add(h);
            }
         } else if (!amMap.get(keyColumn).equals(bmMap.get(keyColumn))) {
            h.put("ATTRIB_VALUE", amMap.get(keyColumn).toString());
            list.add(h);
         }
      } else {
         String logLevel = ADSMPersUtil.getSyMParameter("LogLevel");
         if (logLevel.equalsIgnoreCase("DEBUG")) {
            logger.log(Level.INFO, "UnAuthorized User to Modify the property : " + keyColumn);
         }
      }
   }

   public static JSONArray getReadOnlyAttributes(Long policyId) {
      DataObject dObj = null;
      JSONArray list = null;

      try {
         new ArrayList();
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("PolicySULayout"));
         Join j = new Join(Table.getTable("PolicySULayout"), Table.getTable("SUSections"), new String[]{"LAYOUT_ID"}, new String[]{"LAYOUT_ID"}, 2);
         sq.addJoin(j);
         j = new Join(Table.getTable("SUSections"), Table.getTable("SUFields"), new String[]{"SECTION_ID"}, new String[]{"SECTION_ID"}, 2);
         sq.addJoin(j);
         j = new Join(Table.getTable("SUFields"), Table.getTable("ADSMAttributeDetails"), new String[]{"ATTRIB_ACTION_ID"}, new String[]{"MODIFY_ID"}, 2);
         sq.addJoin(j);
         Criteria cri = new Criteria(Column.getColumn("PolicySULayout", "POLICY_ID"), policyId, 0);
         cri = cri.and(new Criteria(Column.getColumn("SUFields", "ISREADONLY"), true, 0));
         sq.setCriteria(cri);
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "*"));
         dObj = CommonUtil.getPersistence(new boolean[0]).get(sq);
         if (!dObj.isEmpty()) {
            Iterator it = dObj.getRows("ADSMAttributeDetails");
            list = new JSONArray();

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String columnName = (String)r.get("ATTRIB_COLUMN_NAME");
               list.put(columnName);
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return list;
   }

   public static String getFormatValue(String domainName, String format, SelfServiceBean userBean) {
      int prevIndex = 0;
      int index = format.indexOf("%");
      int length = format.length();
      StringBuffer value = new StringBuffer();
      boolean validLdapName = true;

      while (index != -1) {
         int nextIndex = format.indexOf("%", index + 1);
         String prevStr = format.substring(prevIndex, index);
         prevStr = prevStr.replaceAll("\"", "");
         value.append(prevStr);
         if (nextIndex != -1) {
            String noOfLetters = "";
            if (length > nextIndex + 1 && Character.isDigit(format.charAt(nextIndex + 1))) {
               noOfLetters = new Character(format.charAt(nextIndex + 1)).toString();
               if (length > nextIndex + 2 && Character.isDigit(format.charAt(nextIndex + 2))) {
                  noOfLetters = noOfLetters + new Character(format.charAt(nextIndex + 2)).toString();
               }
            }

            String ldapName = format.substring(index + 1, nextIndex);
            Hashtable properties = AddUserHandler.getInstance().getAttributeDetails("ATTRIB_LDAP_NAME", ldapName);
            String str = null;
            if (!properties.isEmpty()) {
               String columnString = (String)properties.get("ATTRIB_COLUMN_NAME");
               Map map = userBean.getMap();
               if (map.containsKey(columnString)) {
                  str = (String)userBean.get(columnString);
               }
            }

            if (str != null) {
               if (!noOfLetters.equals("")) {
                  int letters = Integer.parseInt(noOfLetters);
                  if (str.length() >= letters) {
                     value.append(str.substring(0, letters));
                  } else {
                     value.append(str);
                  }
               } else {
                  value.append(str);
               }

               nextIndex += noOfLetters.length();
            } else if (ldapName.equalsIgnoreCase("userName") || ldapName.equalsIgnoreCase("LogonName")) {
               value.append((String)userBean.get("SAM_ACCOUNT_NAME"));
            } else if (!ldapName.equalsIgnoreCase("domainName") && !ldapName.equalsIgnoreCase("domainDNSName")) {
               validLdapName = false;
               value.append(format.substring(index, nextIndex + 1));
            } else {
               value.append(DomainHandler.getDomainDNSName(domainName));
            }

            prevIndex = nextIndex + 1;
            index = format.indexOf("%", nextIndex + 1);
         } else {
            prevIndex = index;
            index = nextIndex;
         }
      }

      String lastStr = format.substring(prevIndex).replaceAll("\"", "");
      value.append(lastStr);
      String s = value.toString();
      int index1 = s.indexOf("%");
      if (index1 > 0 && validLdapName) {
         int lastIndex1 = s.lastIndexOf("%", index1 + 1);
         if (lastIndex1 > 0) {
            s = getFormatValue(domainName, s, userBean);
         }
      }

      return s;
   }

   public static ArrayList getAuthList(Long[] ids) {
      ArrayList authList = new ArrayList();

      try {
         for (Long id : ids) {
            authList.add(id);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return authList;
   }
}
