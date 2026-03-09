package com.adventnet.sym.adsm.common.webclient.selfservice;

import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.usermanagement.UserMgmtUtil;
import com.adventnet.sym.adsm.common.server.util.ExchangeUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class UserAttributeHandler {
   private static Logger logger = Logger.getLogger(UserAttributeHandler.class.getName());

   public static void modifyMultipleValuedAttributes(
      SelfServiceBean bean, String domainName, Long loginId, String column, ArrayList<String> valueList, ArrayList groupList, String mailEnabled
   ) {
      try {
         ArrayList<Properties> arrayList = new ArrayList<>();
         if (valueList != null && !valueList.isEmpty()) {
            if (column.equalsIgnoreCase("MEMBER_OF")) {
               for (String str : valueList) {
                  Properties prop = UserMgmtUtil.getPropertiesfromDN(str, groupList);
                  if (prop != null) {
                     arrayList.add(prop);
                  }
               }

               bean.set(column, arrayList);
            } else if (column.equalsIgnoreCase("REJECT_MESSAGES_FROM") || column.equalsIgnoreCase("ACCEPT_MESSAGES_FROM")) {
               ArrayList<Properties> list = new ArrayList<>();
               if (!valueList.isEmpty()) {
                  ArrayList mRrecipientsDNList = new ArrayList();
                  ArrayList mRrecipientsDisplayList = new ArrayList();

                  for (Object object : valueList) {
                     String string = (String)object;
                     mRrecipientsDNList.add(string);
                     mRrecipientsDisplayList.add(UserMgmtUtil.getMOBDisplayNameFromDN(domainName, string));
                     Properties properties = new Properties();
                     properties.setProperty("Distinguished_Name", string);
                     list.add(properties);
                  }

                  if (mailEnabled.equalsIgnoreCase("MailBox")) {
                     bean.set("mRrecipientsDNList", mRrecipientsDNList);
                     bean.set("mRrecipientsDisplayList", mRrecipientsDisplayList);
                     bean.set("mRrecipientsSelect", mRrecipientsDNList.get(0));
                     bean.set("meMRrecipientsDNList", new ArrayList());
                     bean.set("meMRrecipientsDisplayList", new ArrayList());
                     bean.set("meMRrecipientsSelect", "");
                     if (column.equalsIgnoreCase("REJECT_MESSAGES_FROM")) {
                        bean.set("msgRestriction", "fromExcept");
                        bean.set("meMsgRestriction", "all");
                     } else if (column.equalsIgnoreCase("ACCEPT_MESSAGES_FROM")) {
                        bean.set("msgRestriction", "onlyFrom");
                        bean.set("meMsgRestriction", "all");
                     } else {
                        bean.set("msgRestriction", "all");
                     }
                  } else if (mailEnabled.equalsIgnoreCase("Mail")) {
                     bean.set("meMRrecipientsDNList", mRrecipientsDNList);
                     bean.set("meMRrecipientsDisplayList", mRrecipientsDisplayList);
                     bean.set("meMRrecipientsSelect", mRrecipientsDNList.get(0));
                     bean.set("mRrecipientsDNList", new ArrayList());
                     bean.set("mRrecipientsDisplayList", new ArrayList());
                     bean.set("mRrecipientsSelect", "");
                     if (column.equalsIgnoreCase("REJECT_MESSAGES_FROM")) {
                        bean.set("meMsgRestriction", "fromExcept");
                        bean.set("msgRestriction", "all");
                     } else if (column.equalsIgnoreCase("ACCEPT_MESSAGES_FROM")) {
                        bean.set("meMsgRestriction", "onlyFrom");
                        bean.set("msgRestriction", "all");
                     } else {
                        bean.set("meMsgRestriction", "all");
                     }
                  }

                  bean.set(column, list);
               }
            } else if (column.equalsIgnoreCase("SEND_ON_BEHALF")) {
               ArrayList<Properties> list = new ArrayList<>();
               if (!valueList.isEmpty()) {
                  ArrayList sobDNList = new ArrayList();
                  ArrayList sobDisplayList = new ArrayList();

                  for (String string : valueList) {
                     sobDNList.add(string);
                     sobDisplayList.add(UserMgmtUtil.getMOBDisplayNameFromDN(domainName, string));
                     Properties properties = new Properties();
                     properties.setProperty("Distinguished_Name", string);
                     list.add(properties);
                  }

                  bean.set("sobDNList", sobDNList);
                  bean.set("sobDisplayList", sobDisplayList);
                  bean.set("sobSelect", sobDNList.get(0));
               }

               bean.set(column, list);
            } else if (column.equalsIgnoreCase("PROTOCOL_SETTINGS")) {
               AddUserClientUtil.setProtocolSettings(valueList, bean);
            } else if (column.equalsIgnoreCase("EMAIL_PROXY_ADDRESSES")) {
               ArrayList resultList = new ArrayList();

               for (String string : valueList) {
                  if (string.startsWith("smtp") || string.startsWith("SMTP")) {
                     resultList.add(string);
                  }
               }

               if (!resultList.isEmpty()) {
                  if (mailEnabled.equalsIgnoreCase("MailBox")) {
                     bean.set("proxyAddress", resultList);
                     bean.set("emailProxyAddresses", resultList.get(0));
                  } else if (mailEnabled.equalsIgnoreCase("Mail")) {
                     bean.set("meProxyAddress", resultList);
                     bean.set("meEmailProxyAddresses", resultList.get(0));
                  }
               }

               bean.set(column, resultList);
            }
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }
   }

   public static void modifySingleValuedAttributes(SelfServiceBean bean, String domainName, String column, Object value, String mailEnabled) {
      if (column.equalsIgnoreCase("PASSWORD_LAST_SET")
         || column.equalsIgnoreCase("ACCOUNT_EXPIRY_DATE")
         || column.equalsIgnoreCase("KEEP_DELETED_ITEMS")
         || column.equalsIgnoreCase("TS_END_DISCONNECTION")
         || column.equalsIgnoreCase("TS_ACTIVE_SESSION")
         || column.equalsIgnoreCase("TS_IDLE_SESSION")) {
         value = AddUserClientUtil.getLongValue(value.toString());
      } else if (column.equalsIgnoreCase("COUNTRY_CODE") || column.equalsIgnoreCase("ACCOUNT_STATUS") || column.equalsIgnoreCase("USER_FLAGS")) {
         value = AddUserClientUtil.getIntegerValue(column, value.toString());
      } else if (column.equalsIgnoreCase("ME_REQUIRE_AUTH")
         || column.equalsIgnoreCase("ME_HIDDEN_TO_ADDRESSLISTS")
         || column.equalsIgnoreCase("HIDDEN_TO_ADDRESSLISTS")
         || column.equalsIgnoreCase("USE_DEFAULT_STORAGE")
         || column.equalsIgnoreCase("DELIVER_AND_REDIRECT")
         || column.equalsIgnoreCase("REQUIRE_AUTH")) {
         value = AddUserClientUtil.getBooleanValue(value.toString());
      } else if (column.equalsIgnoreCase("MS_EXCH_EXCLUDE_POLICIES")) {
         if (value != null && ((String)value).equalsIgnoreCase("{26491CFC-9E50-4857-861B-0CB8DF22B5D7}")) {
            if (mailEnabled.equalsIgnoreCase("MailBox")) {
               bean.set("INCLUDE_POLICIES", false);
            } else if (mailEnabled.equalsIgnoreCase("mail")) {
               bean.set("ME_INCLUDE_POLICIES", false);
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

            managerText = StrUtil.getCNFromDN(managerDN);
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
            managerText = ((String)p.get("DISPLAY_NAME")).equals("-") ? (String)p.get("SAM_ACCOUNT_NAME") : (String)p.get("DISPLAY_NAME");
         }

         bean.set("managerText", managerText);
      }

      bean.set(column, value);
   }

   public static void modifyGeneralValuedAttributes(SelfServiceBean bean, String domainName, Long loginId, Properties domainProps, ArrayList groupList) {
      try {
         String LOGON_NAME = (String)bean.get("LOGON_NAME");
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

         bean.set("LOGON_NAME", upnPrefix);
         bean.set("UPN_SUFFIX", upnSuffix);
         String primaryGroupRID = null;
         Properties PRIMARY_GROUP = new Properties();
         ArrayList<Properties> MEMBER_OF = (ArrayList<Properties>)bean.get("MEMBER_OF");
         if (primaryGroupRID != null && !primaryGroupRID.equals("")) {
            PRIMARY_GROUP = UserMgmtUtil.getPropertiesfromRID(primaryGroupRID, groupList);
            Properties groupProps = (Properties)PRIMARY_GROUP.clone();
            MEMBER_OF.add(groupProps);
         } else {
            bean.set("PRIMARY_GROUP_ID", "513");
         }

         bean.set("MEMBER_OF", MEMBER_OF);
         bean.set("PRIMARY_GROUP", PRIMARY_GROUP);
         if (!((String)bean.get("HOME_DRIVE")).equals("")) {
            bean.set("homeFolder", "connect");
            bean.set("networkHomeDirectory", (String)bean.get("HOME_DIRECTORY"));
         } else {
            bean.set("HOME_DRIVE", UserMgmtUtil.homeDriveList.get(UserMgmtUtil.homeDriveList.size() - 1));
            bean.set("localHomeDirectory", (String)bean.get("HOME_DIRECTORY"));
         }

         AddUserClientUtil.setAccountProperties(bean, domainName);
         AddUserClientUtil.initComboValues(bean);
         AddUserClientUtil.setTSProperties(bean);
         AddUserClientUtil.setExchangeAttributes(bean, domainName);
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

         bean.set("msExchAdminGroupDisplayList", msExchAdminGroupDisplayList);
         bean.set("msExchAdminGroupDNList", msExchAdminGroupDNList);
      } catch (Exception var15) {
         var15.printStackTrace();
      }
   }
}
