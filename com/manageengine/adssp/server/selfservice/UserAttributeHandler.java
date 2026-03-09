package com.manageengine.adssp.server.selfservice;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.usermanagement.AddUserClientUtil;
import com.manageengine.adssp.server.usermanagement.UserMgmtUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.ExchangeUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class UserAttributeHandler {
   private static Logger logger = Logger.getLogger(UserAttributeHandler.class.getName());
   private static ArrayList<Hashtable> attributeDetailsMap = null;
   protected static String ATTRIB_TABLE = "ADSMAttributeDetails";

   public static ArrayList<Hashtable> getAttributeList() {
      if (attributeDetailsMap == null) {
         attributeDetailsMap = getAttributeDetailsFromDB();
      }

      return attributeDetailsMap;
   }

   public static ArrayList<Hashtable> getAttributeDetailsFromDB() {
      ArrayList<Hashtable> arrayList = new ArrayList<>();

      try {
         Criteria criteria = new Criteria(new Column(ATTRIB_TABLE, "ATTRIB_ID"), 2000, 7);
         criteria = criteria.and(new Criteria(new Column(ATTRIB_TABLE, "AU_TABLE_NAME"), null, 1));
         DataObject dataObject = CommonUtil.getPersistence().get(ATTRIB_TABLE, criteria);
         Iterator iterator = dataObject.getRows(ATTRIB_TABLE);

         while (iterator.hasNext()) {
            Hashtable attributesdetailsTable = new Hashtable();
            Row row = (Row)iterator.next();

            for (String string : UserMgmtUtil.attributeProp) {
               Object object = row.get(string);
               if (object != null) {
                  attributesdetailsTable.put(string, object);
               }
            }

            arrayList.add(attributesdetailsTable);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return arrayList;
   }

   public static void modifyMultipleValuedAttributes(
      JSONObject suSessionProp, String domainName, Long loginId, String column, ArrayList<String> valueList, ArrayList groupList, String mailEnabled
   ) {
      try {
         if (valueList != null && !valueList.isEmpty()) {
            if (column.equalsIgnoreCase("MEMBER_OF")) {
               ArrayList<JSONObject> arrayList = new ArrayList<>();

               for (String str : valueList) {
                  JSONObject prop = UserMgmtUtil.getPropertiesfromDN(str, groupList);
                  if (prop != null) {
                     arrayList.add(prop);
                  }
               }

               suSessionProp.put(column, arrayList);
            } else if (column.equalsIgnoreCase("REJECT_MESSAGES_FROM") || column.equalsIgnoreCase("ACCEPT_MESSAGES_FROM")) {
               ArrayList<JSONObject> list = new ArrayList<>();
               if (!valueList.isEmpty()) {
                  ArrayList mRrecipientsDNList = new ArrayList();
                  ArrayList mRrecipientsDisplayList = new ArrayList();

                  for (Object object : valueList) {
                     String string = (String)object;
                     mRrecipientsDNList.add(string);
                     mRrecipientsDisplayList.add(UserMgmtUtil.getMOBDisplayNameFromDN(domainName, string));
                     JSONObject properties = new JSONObject();
                     properties.put("Distinguished_Name", string);
                     list.add(properties);
                  }

                  if (mailEnabled.equalsIgnoreCase("MailBox")) {
                     suSessionProp.put("mRrecipientsDNList", mRrecipientsDNList);
                     suSessionProp.put("mRrecipientsDisplayList", mRrecipientsDisplayList);
                     suSessionProp.put("mRrecipientsSelect", mRrecipientsDNList.get(0));
                     suSessionProp.put("meMRrecipientsDNList", new ArrayList());
                     suSessionProp.put("meMRrecipientsDisplayList", new ArrayList());
                     suSessionProp.put("meMRrecipientsSelect", "");
                     if (column.equalsIgnoreCase("REJECT_MESSAGES_FROM")) {
                        suSessionProp.put("msgRestriction", "fromExcept");
                        suSessionProp.put("meMsgRestriction", "all");
                     } else if (column.equalsIgnoreCase("ACCEPT_MESSAGES_FROM")) {
                        suSessionProp.put("msgRestriction", "onlyFrom");
                        suSessionProp.put("meMsgRestriction", "all");
                     } else {
                        suSessionProp.put("msgRestriction", "all");
                     }
                  } else if (mailEnabled.equalsIgnoreCase("Mail")) {
                     suSessionProp.put("meMRrecipientsDNList", mRrecipientsDNList);
                     suSessionProp.put("meMRrecipientsDisplayList", mRrecipientsDisplayList);
                     suSessionProp.put("meMRrecipientsSelect", mRrecipientsDNList.get(0));
                     suSessionProp.put("mRrecipientsDNList", new ArrayList());
                     suSessionProp.put("mRrecipientsDisplayList", new ArrayList());
                     suSessionProp.put("mRrecipientsSelect", "");
                     if (column.equalsIgnoreCase("REJECT_MESSAGES_FROM")) {
                        suSessionProp.put("meMsgRestriction", "fromExcept");
                        suSessionProp.put("msgRestriction", "all");
                     } else if (column.equalsIgnoreCase("ACCEPT_MESSAGES_FROM")) {
                        suSessionProp.put("meMsgRestriction", "onlyFrom");
                        suSessionProp.put("msgRestriction", "all");
                     } else {
                        suSessionProp.put("meMsgRestriction", "all");
                     }
                  }

                  suSessionProp.put(column, list);
               }
            } else if (column.equalsIgnoreCase("SEND_ON_BEHALF")) {
               ArrayList<JSONObject> list = new ArrayList<>();
               if (!valueList.isEmpty()) {
                  ArrayList sobDNList = new ArrayList();
                  ArrayList sobDisplayList = new ArrayList();

                  for (String string : valueList) {
                     sobDNList.add(string);
                     sobDisplayList.add(UserMgmtUtil.getMOBDisplayNameFromDN(domainName, string));
                     JSONObject properties = new JSONObject();
                     properties.put("Distinguished_Name", string);
                     list.add(properties);
                  }

                  suSessionProp.put("sobDNList", sobDNList);
                  suSessionProp.put("sobDisplayList", sobDisplayList);
                  suSessionProp.put("sobSelect", sobDNList.get(0));
               }

               suSessionProp.put(column, list);
            } else if (column.equalsIgnoreCase("PROTOCOL_SETTINGS")) {
               AddUserClientUtil.setProtocolSettings(valueList, suSessionProp);
            } else if (column.equalsIgnoreCase("EMAIL_PROXY_ADDRESSES")) {
               ArrayList resultList = new ArrayList();

               for (String string : valueList) {
                  if (string.startsWith("smtp") || string.startsWith("SMTP")) {
                     resultList.add(string);
                  }
               }

               if (!resultList.isEmpty()) {
                  if (mailEnabled.equalsIgnoreCase("MailBox")) {
                     suSessionProp.put("proxyAddress", resultList);
                     suSessionProp.put("emailProxyAddresses", resultList.get(0));
                  } else if (mailEnabled.equalsIgnoreCase("Mail")) {
                     suSessionProp.put("meProxyAddress", resultList);
                     suSessionProp.put("meEmailProxyAddresses", resultList.get(0));
                  }
               }

               suSessionProp.put(column, resultList);
            }
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }
   }

   public static void modifySingleValuedAttributes(JSONObject suSessionProp, String domainName, String column, Object value, String mailEnabled) throws Exception {
      if (column.equalsIgnoreCase("PASSWORD_LAST_SET")
         || column.equalsIgnoreCase("ACCOUNT_EXPIRY_DATE")
         || column.equalsIgnoreCase("KEEP_DELETED_ITEMS")
         || column.equalsIgnoreCase("TS_END_DISCONNECTION")
         || column.equalsIgnoreCase("TS_ACTIVE_SESSION")
         || column.equalsIgnoreCase("TS_IDLE_SESSION")) {
         value = new Long(0L);

         try {
            value = Long.valueOf(value.toString());
         } catch (Exception var18) {
            var18.printStackTrace();
         }
      } else if (column.equalsIgnoreCase("USER_FLAGS")) {
         value = new Integer(0);

         try {
            value = Integer.valueOf(value.toString());
         } catch (Exception var17) {
            var17.printStackTrace();
         }
      } else if (column.equalsIgnoreCase("ACCOUNT_STATUS")) {
         value = new Integer(512);
      } else if (column.equalsIgnoreCase("ME_REQUIRE_AUTH")
         || column.equalsIgnoreCase("ME_HIDDEN_TO_ADDRESSLISTS")
         || column.equalsIgnoreCase("HIDDEN_TO_ADDRESSLISTS")
         || column.equalsIgnoreCase("USE_DEFAULT_STORAGE")
         || column.equalsIgnoreCase("DELIVER_AND_REDIRECT")
         || column.equalsIgnoreCase("REQUIRE_AUTH")) {
         value = false;

         try {
            value = Boolean.valueOf(value.toString());
         } catch (Exception var16) {
            var16.printStackTrace();
         }
      } else if (column.equalsIgnoreCase("MS_EXCH_EXCLUDE_POLICIES")) {
         if (value != null && ((String)value).equalsIgnoreCase("{26491CFC-9E50-4857-861B-0CB8DF22B5D7}")) {
            if (mailEnabled.equalsIgnoreCase("MailBox")) {
               suSessionProp.put("INCLUDE_POLICIES", false);
            } else if (mailEnabled.equalsIgnoreCase("mail")) {
               suSessionProp.put("ME_INCLUDE_POLICIES", false);
            }
         }
      } else if (column.equalsIgnoreCase("MANAGER")) {
         String managerDN = value.toString();
         String managerText = managerDN;
         String getDNCfromManagerDN = null;
         String dName = null;
         logger.log(Level.INFO, "mangerDN is ::: " + managerDN);

         try {
            if (managerDN != null && managerDN.indexOf("DC=") != -1) {
               getDNCfromManagerDN = managerDN.substring(managerDN.indexOf("DC="), managerDN.length());
               dName = DomainHandler.getDomainName(getDNCfromManagerDN);
            }
         } catch (Exception var15) {
            var15.printStackTrace();
         }

         logger.log(Level.INFO, "Get getDNfrommanagerDN ::  " + getDNCfromManagerDN);
         logger.log(Level.INFO, " domain Name ( from DN ) : " + dName);
         if (dName != null) {
            String critCol = "SAM_ACCOUNT_NAME";
            if (managerDN.indexOf("DC=") != -1) {
               critCol = "DN_STRING";
            }

            managerText = StringUtil.getCNFromDN(managerDN);
            if ("".equals(managerText)) {
               managerText = UserMgmtUtil.getDisplayName(dName, critCol, managerDN);
            }
         }

         Hashtable queryDetails = new Hashtable();
         String[] columns = new String[]{"OBJECT_GUID", "OU_NAME", "SAM_ACCOUNT_NAME", "DN_STRING", "DISPLAY_NAME", "NAME"};
         String[] searchColumns = new String[]{"DN_STRING"};
         String sortColumn = "DISPLAY_NAME";
         queryDetails.put("SEARCH_STRING", managerDN);
         queryDetails.put("DOMAIN_NAME", domainName);
         queryDetails.put("SELECT_COLUMNS", columns);
         queryDetails.put("SEARCH_COLUMNS", searchColumns);
         queryDetails.put("SORT_COLUMN", sortColumn);
         ArrayList arr = UserUtil.getUsersList(queryDetails);
         if (!arr.isEmpty()) {
            Properties p = (Properties)arr.get(0);
            managerText = p.get("DISPLAY_NAME").equals("-") ? (String)p.get("SAM_ACCOUNT_NAME") : (String)p.get("DISPLAY_NAME");
         }

         suSessionProp.put("managerText", managerText);
      }

      suSessionProp.put(column, value);
   }

   public static void modifyGeneralValuedAttributes(JSONObject suSessionProp, String domainName, Long loginId, Properties domainProps, ArrayList groupList) {
      try {
         String LOGON_NAME = suSessionProp.optString("LOGON_NAME", AuthUtil.getUserCredential().getLoginName());
         String upnPrefix = "";
         String upnSuffix = "";
         int dnsNameIndex = LOGON_NAME.lastIndexOf("@");
         if (dnsNameIndex > 0) {
            upnPrefix = LOGON_NAME.substring(0, dnsNameIndex);
            upnSuffix = LOGON_NAME.substring(dnsNameIndex + 1);
         } else {
            upnPrefix = LOGON_NAME;
            upnSuffix = domainProps.getProperty("DOMAIN_DNS_NAME");
         }

         suSessionProp.put("LOGON_NAME", upnPrefix);
         suSessionProp.put("UPN_SUFFIX", upnSuffix);
         String primaryGroupRID = null;
         JSONObject PRIMARY_GROUP = new JSONObject();
         JSONArray MEMBER_OF = suSessionProp.getJSONArray("MEMBER_OF");
         if (primaryGroupRID != null && !primaryGroupRID.equals("")) {
            PRIMARY_GROUP = UserMgmtUtil.getPropertiesfromRID(primaryGroupRID, groupList);
            JSONObject groupProps = new JSONObject(PRIMARY_GROUP.toString());
            MEMBER_OF.put(groupProps);
         } else {
            suSessionProp.put("PRIMARY_GROUP_ID", "513");
         }

         suSessionProp.put("MEMBER_OF", MEMBER_OF);
         suSessionProp.put("PRIMARY_GROUP", PRIMARY_GROUP);
         if (!suSessionProp.optString("HOME_DRIVE").equals("")) {
            suSessionProp.put("homeFolder", "connect");
            suSessionProp.put("networkHomeDirectory", suSessionProp.optString("HOME_DIRECTORY"));
         } else {
            suSessionProp.put("HOME_DRIVE", UserMgmtUtil.homeDriveList.get(UserMgmtUtil.homeDriveList.size() - 1));
            suSessionProp.put("localHomeDirectory", suSessionProp.optString("HOME_DIRECTORY"));
         }

         AddUserClientUtil.setAccountProperties(suSessionProp, domainName);
         AddUserClientUtil.initComboValues(suSessionProp);
         AddUserClientUtil.setTSProperties(suSessionProp);
         AddUserClientUtil.setExchangeAttributes(suSessionProp, domainName);
         new ArrayList();
         ArrayList msExchAdminGroupDisplayList = new ArrayList();
         ArrayList msExchAdminGroupDNList = new ArrayList();
         ArrayList var18 = ExchangeUtil.getExchangeAdminGroups(domainName);
         if (!var18.isEmpty()) {
            msExchAdminGroupDisplayList = (ArrayList)var18.get(0);
            msExchAdminGroupDNList = (ArrayList)var18.get(1);
            if (msExchAdminGroupDNList.isEmpty()) {
               msExchAdminGroupDisplayList = new ArrayList();
               msExchAdminGroupDisplayList.add("No Exchange Administrative Groups Available");
               msExchAdminGroupDNList = new ArrayList();
               msExchAdminGroupDNList.add("0");
            }
         }

         suSessionProp.put("msExchAdminGroupDisplayList", msExchAdminGroupDisplayList);
         suSessionProp.put("msExchAdminGroupDNList", msExchAdminGroupDNList);
      } catch (Exception var15) {
         var15.printStackTrace();
      }
   }

   public static Hashtable getAttributeDetailsFromMap(String columnName, Object value) {
      String string = value.toString();

      for (Hashtable hashtable : getAttributeList()) {
         if (string.equalsIgnoreCase((String)hashtable.get(columnName))) {
            return (Hashtable)hashtable.clone();
         }
      }

      return new Hashtable();
   }

   public static Hashtable getAttributeDetails(Hashtable hash) {
      return getAttributeDetailsFromMap(hash);
   }

   public static Hashtable getAttributeDetails(String columnName, Object value) {
      return getAttributeDetailsFromMap(columnName, value);
   }

   public static Hashtable getAttributeDetailsFromMap(Hashtable colValHash) {
      for (Hashtable hashtable : getAttributeList()) {
         boolean isMatched = true;
         Enumeration e = colValHash.keys();

         while (e.hasMoreElements()) {
            String key = (String)e.nextElement();
            String val = colValHash.get(key).toString();
            if (!val.equalsIgnoreCase(hashtable.get(key).toString())) {
               isMatched = false;
               break;
            }
         }

         if (isMatched) {
            return (Hashtable)hashtable.clone();
         }
      }

      return new Hashtable();
   }

   public static void resetAttributes() {
      attributeDetailsMap = getAttributeDetailsFromDB();
   }
}
