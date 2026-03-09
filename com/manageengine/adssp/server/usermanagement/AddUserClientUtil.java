package com.manageengine.adssp.server.usermanagement;

import com.manageengine.adssp.server.selfservice.UserAttributeHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Hashtable;
import java.util.List;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class AddUserClientUtil {
   private static Logger logger = Logger.getLogger(AddUserClientUtil.class.getName());

   public static void setAccountProperties(JSONObject suSessionObj, String domainName) throws Exception {
      Long ACCOUNT_EXPIRY_DATE = suSessionObj.optLong("ACCOUNT_EXPIRY_DATE");
      String dateString = new SimpleDateFormat("yyyy/MM/dd").format(new Date(System.currentTimeMillis()));
      String accountExpiresStatus = "never";
      if (!ACCOUNT_EXPIRY_DATE.equals(0L) && ACCOUNT_EXPIRY_DATE < 5223372036854775807L) {
         accountExpiresStatus = "endOf";
         dateString = new SimpleDateFormat("yyyy/MM/dd").format(new Date(CommonUtil.getSystemTimeFromFileTime(ACCOUNT_EXPIRY_DATE)));
      }

      suSessionObj.put("accountExpiresStatus", accountExpiresStatus);
      suSessionObj.put("accountExpiresValue", dateString);
      String logonTo = suSessionObj.optString("LOGON_TO");
      if (logonTo != null && !logonTo.equals("")) {
         suSessionObj.put("logonSystems", logonTo);
         suSessionObj.put("logonToPermission", "followingComputers");
      }
   }

   public static void initComboValues(JSONObject suSessionObj) throws Exception {
      suSessionObj.put("homeDriveList", UserMgmtUtil.homeDriveList);
      suSessionObj.put("tsHomeDriveList", UserMgmtUtil.homeDriveList);
      suSessionObj.put("disconnectionValues", UserMgmtUtil.sessionValuesList);
      suSessionObj.put("disconnectionLabel", UserMgmtUtil.sessionLabelList);
      suSessionObj.put("activeSessionValues", UserMgmtUtil.sessionValuesList);
      suSessionObj.put("activeSessionLabel", UserMgmtUtil.sessionLabelList);
      suSessionObj.put("idleSessionValues", UserMgmtUtil.sessionValuesList);
      suSessionObj.put("idleSessionLabel", UserMgmtUtil.sessionLabelList);
   }

   public static void setTSProperties(JSONObject suSessionProp) throws Exception {
      String homeTsDirectory = suSessionProp.optString("TS_HOME_DIRECTORY");
      if (homeTsDirectory.startsWith("\\")) {
         suSessionProp.put("TS_REMOTE_HOME_DIRECTORY", "1");
         suSessionProp.put("networkTsHomeDirectory", homeTsDirectory);
         suSessionProp.put("localTsHomeDirectory", "");
      } else {
         suSessionProp.put("TS_REMOTE_HOME_DIRECTORY", "0");
         suSessionProp.put("TS_HOME_DRIVE", UserMgmtUtil.homeDriveList.get(UserMgmtUtil.homeDriveList.size() - 1));
         suSessionProp.put("networkTsHomeDirectory", "");
         suSessionProp.put("localTsHomeDirectory", homeTsDirectory);
      }

      String TS_INHERIT_INITIAL_PROGRAM = suSessionProp.optString("TS_INHERIT_INITIAL_PROGRAM");
      if (TS_INHERIT_INITIAL_PROGRAM.equals("0")) {
         suSessionProp.put("tsInheritInitial", true);
      } else {
         suSessionProp.put("tsInheritInitial", false);
      }

      String TS_ALLOW_LOGON = suSessionProp.optString("TS_ALLOW_LOGON");
      if (TS_ALLOW_LOGON.equals("0")) {
         suSessionProp.put("tsAllowLogOn", false);
      }

      String TS_DC_DRIVES = suSessionProp.optString("TS_DC_DRIVES");
      if (TS_DC_DRIVES.equals("0")) {
         suSessionProp.put("tsDcDrives", false);
      }

      String TS_DC_PRINTERS = suSessionProp.optString("TS_DC_PRINTERS");
      if (TS_DC_PRINTERS.equals("0")) {
         suSessionProp.put("tsDcPrinters", false);
      }

      String TS_DC_DEFAULT_PRINTER = suSessionProp.optString("TS_DC_DEFAULT_PRINTER");
      if (TS_DC_DEFAULT_PRINTER.equals("0")) {
         suSessionProp.put("tsDcDedaultPrinter", false);
      }
   }

   public static void setExchangeAttributes(JSONObject suSessionProp, String domainName) throws Exception {
      String oma = suSessionProp.optString("OMA");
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

      suSessionProp.put("omaccess", omaccess);
      suSessionProp.put("uis", uis);
      suSessionProp.put("updNotify", updNotify);
      Long KEEP_DELETED_ITEMS = suSessionProp.optLong("KEEP_DELETED_ITEMS");
      Long days = KEEP_DELETED_ITEMS / 86400L;
      suSessionProp.put("keepDelItemsDays", days.toString());
      String forwardTo = suSessionProp.optString("FORWARD_TO");
      if (!forwardTo.equals("")) {
         suSessionProp.put("forwardToText", UserMgmtUtil.getMOBDisplayNameFromDN(domainName, forwardTo));
      }
   }

   public static void setProtocolSettings(ArrayList<String> list, JSONObject suSessionProp) throws Exception {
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

      suSessionProp.put("owaccess", owaccess);
      suSessionProp.put("pop", pop);
      suSessionProp.put("imap", imap);
   }

   public static ArrayList<String> getProtocolSettings(String owaccess, String pop, String imap, List checkList) {
      ArrayList<String> protocolSettings = new ArrayList<>();
      String encoding = System.getProperty("file.encoding");
      String special = "§";
      if (encoding.equalsIgnoreCase("cp1252")) {
         encoding = "ISO-8859-1";
      }

      if (checkList.contains(1252L)) {
         if (owaccess.equalsIgnoreCase("owaEnable")) {
            protocolSettings.add(
               "HTTP" + special + "1" + special + "1" + special + "" + special + "" + special + "" + special + "" + special + "" + special + ""
            );
         } else {
            protocolSettings.add(
               "HTTP" + special + "0" + special + "1" + special + "" + special + "" + special + "" + special + "" + special + "" + special + ""
            );
         }
      }

      if (checkList.contains(1254L)) {
         if (pop.equalsIgnoreCase("popEnable")) {
            protocolSettings.add(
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
            );
         } else {
            protocolSettings.add(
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
            );
         }
      }

      if (checkList.contains(1253L)) {
         if (imap.equalsIgnoreCase("imapEnable")) {
            protocolSettings.add(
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
            );
         } else {
            protocolSettings.add(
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
            );
         }
      }

      return protocolSettings;
   }

   public static void updateModifiedValues(String keyColumn, Object prevVal, Object currVal, List<Hashtable> propertiesList) {
      Hashtable h = UserAttributeHandler.getAttributeDetails("ATTRIB_COLUMN_NAME", keyColumn);
      if (!keyColumn.equalsIgnoreCase("LOGON_NAME") || !currVal.equals("")) {
         if (currVal instanceof JSONArray) {
            List<String> currList = CommonUtil.jsonArrayToArrayList((JSONArray)currVal);
            if (currList.isEmpty()) {
               if (!prevVal.equals("")) {
                  h.put("ATTRIB_VALUE", "");
                  propertiesList.add(h);
               }
            } else {
               if (currList.get(0).equalsIgnoreCase(prevVal.toString())) {
                  return;
               }

               h.put("ATTRIB_VALUE", currList.get(0));
               propertiesList.add(h);
            }
         } else if (!prevVal.equals(currVal)) {
            h.put("ATTRIB_VALUE", currVal);
            propertiesList.add(h);
         }
      }
   }
}
