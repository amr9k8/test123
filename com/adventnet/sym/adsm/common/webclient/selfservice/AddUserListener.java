package com.adventnet.sym.adsm.common.webclient.selfservice;

import com.adventnet.sym.adsm.common.server.usermanagement.UserMgmtUtil;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Logger;

public class AddUserListener {
   protected static Logger mgmtLog = Logger.getLogger("ADMangLogger");
   protected String keyLdapName = "";
   protected String keyLdapValue = "";
   protected ArrayList userCreationGroupList = null;

   public AddUserListener() {
   }

   public AddUserListener(ArrayList userCreationGroupList) {
      this.userCreationGroupList = userCreationGroupList;
   }

   public void getProperties(
      ArrayList<Hashtable> valuesList,
      ArrayList<Hashtable> propList,
      ArrayList<Hashtable> modifyList,
      ArrayList<Hashtable> tsList,
      ArrayList<Hashtable> winNTAttributeList,
      ArrayList<String> groupList,
      Properties props
   ) {
      Integer nandAccountStatus = new Integer(-3);
      this.getProperties(false, valuesList, propList, modifyList, tsList, winNTAttributeList, groupList, props, nandAccountStatus);
   }

   public void getProperties(
      boolean modifyUser,
      ArrayList<Hashtable> valuesList,
      ArrayList<Hashtable> propList,
      ArrayList<Hashtable> modifyList,
      ArrayList<Hashtable> tsList,
      ArrayList<Hashtable> winNTAttributeList,
      ArrayList<String> groupList,
      Properties props,
      Integer nandAccountStatus
   ) {
      try {
         String mailAlias = "";

         for (Hashtable hashtable2 : valuesList) {
            String attributeName = (String)hashtable2.get("ATTRIB_LDAP_NAME");
            if (attributeName.equalsIgnoreCase("mailNickName") && hashtable2.get("ATTRIB_VALUE") != null) {
               mailAlias = (String)hashtable2.get("ATTRIB_VALUE");
            }
         }

         for (Hashtable hashtable2x : valuesList) {
            String attributeName = (String)hashtable2x.get("ATTRIB_LDAP_NAME");
            Integer attribID = (Integer)hashtable2x.get("ATTRIB_ID");
            if (attributeName.equals(this.keyLdapName)) {
               this.keyLdapValue = (String)hashtable2x.get("ATTRIB_VALUE");
            }

            if (attribID > 1500 && attribID <= 2000) {
               if (!attributeName.equalsIgnoreCase(this.keyLdapName)) {
                  Object object = hashtable2x.get("ATTRIB_VALUE");
                  if (object != null && !object.toString().equals("")) {
                     String stringObj = object.toString();
                     if (!stringObj.equals("")) {
                        Long type = new Long(hashtable2x.get("DATA_HANDLER_TYPE").toString());
                        if (type == 10L) {
                           hashtable2x.put("ATTRIB_VALUE", new BigInteger(stringObj).longValue());
                        } else {
                           long attribValueCount = (Long)hashtable2x.get("ATTRIB_VALUE_COUNT");
                           if (attribValueCount == 1L) {
                              hashtable2x.put("ATTRIB_VALUE", stringObj);
                           }
                        }

                        if (hashtable2x.get("DW_CONTROL_CODE") != null) {
                           hashtable2x.remove("DW_CONTROL_CODE");
                        }

                        if (attributeName.equals("homeDirectory")) {
                           props.put("remoteHomeDir", object.toString());
                        } else if (attributeName.equals("profilePath")) {
                           props.put("profilePath", object.toString());
                        } else if (attributeName.equals("homeMDB")) {
                           props.put("homeMDB", object.toString());
                        }

                        propList.add(hashtable2x);
                     }
                  } else if (modifyUser) {
                     hashtable2x.put("ATTRIB_VALUE", "");
                     hashtable2x.put("DW_CONTROL_CODE", new Long(1L));
                     propList.add(hashtable2x);
                  }
               }
            } else if (attributeName.equalsIgnoreCase("name")) {
               if (hashtable2x != null && hashtable2x.get("ATTRIB_VALUE") != null) {
                  props.put("userName", (String)hashtable2x.get("ATTRIB_VALUE"));
               }
            } else if (attributeName.equalsIgnoreCase("sAMAccountName")) {
               if (hashtable2x != null && hashtable2x.get("ATTRIB_VALUE") != null) {
                  String samName = (String)hashtable2x.get("ATTRIB_VALUE");
                  if (samName.length() > 19) {
                     samName = samName.substring(0, 19);
                  }

                  props.put("samAccountName", samName);
                  if (modifyUser) {
                     hashtable2x.put("ATTRIB_VALUE", samName);
                     propList.add(hashtable2x);
                  }
               }
            } else if ("userPrincipalName".equals(attributeName)) {
               if (hashtable2x != null && hashtable2x.get("ATTRIB_VALUE") != null) {
                  String uPN = (String)hashtable2x.get("ATTRIB_VALUE");
                  if (uPN.indexOf("@") == -1) {
                     uPN = uPN + "@" + props.get("domainDNS");
                  }

                  if (modifyUser) {
                     hashtable2x.put("ATTRIB_VALUE", uPN);
                     propList.add(hashtable2x);
                  }
               }
            } else if (attributeName.equalsIgnoreCase("distinguishedName")) {
               if (hashtable2x != null && hashtable2x.get("ATTRIB_VALUE") != null) {
                  props.put("distinguishedName", (String)hashtable2x.get("ATTRIB_VALUE"));
               }
            } else if (attributeName.equalsIgnoreCase("userAccountControl")) {
               Integer integer = AddUserClientUtil.getIntegerValue(hashtable2x.get("ATTRIB_COLUMN_NAME").toString(), hashtable2x.get("ATTRIB_VALUE").toString());
               if (modifyUser) {
                  hashtable2x.put("ATTRIB_AND_VALUE", nandAccountStatus.toString());
               } else if ((integer & 2) == 2) {
                  hashtable2x.put("ATTRIB_AND_VALUE", String.valueOf(-1));
               } else {
                  hashtable2x.put("ATTRIB_AND_VALUE", String.valueOf(-3));
               }

               hashtable2x.put("ATTRIB_VALUE", integer.toString());
               modifyList.add(hashtable2x);
            } else if (attributeName.equalsIgnoreCase("memberOf")) {
               ArrayList<String> list = (ArrayList<String>)hashtable2x.get("ATTRIB_VALUE");
               if (!list.isEmpty()) {
                  for (String string : list) {
                     if ((modifyUser || !string.contains("Domain Users")) && !groupList.contains(string)) {
                        Properties properties = UserMgmtUtil.getPropertiesfromDN(string.trim(), this.userCreationGroupList);
                        if (properties != null) {
                           String dn = (String)properties.get("Distinguished_Name");
                           if (dn != null) {
                              groupList.add(dn);
                           }
                        } else {
                           groupList.add(string);
                        }
                     }
                  }
               }
            } else if (attributeName.startsWith("ts")) {
               Object object = hashtable2x.get("ATTRIB_VALUE");
               if (object != null) {
                  String attribValue = object.toString();
                  if (!attribValue.equals("")) {
                     if (hashtable2x.get("DW_CONTROL_CODE") != null) {
                        hashtable2x.remove("DW_CONTROL_CODE");
                     }

                     hashtable2x.put("ATTRIB_VALUE", attribValue);
                     tsList.add(hashtable2x);
                  } else if (modifyUser) {
                     hashtable2x.put("ATTRIB_VALUE", " ");
                     tsList.add(hashtable2x);
                  }

                  if (attributeName.equals("tsHomeDir")) {
                     props.put("tsRemoteHomeDir", object.toString());
                  } else if (attributeName.equals("tsProfilePath")) {
                     props.put("tsProfilePath", object.toString());
                  }
               }
            } else if (attributeName.equalsIgnoreCase("pwdLastSet") || attributeName.equalsIgnoreCase("accountExpires")) {
               String stringx = (String)hashtable2x.get("ATTRIB_VALUE");
               if (stringx != null) {
                  hashtable2x.put("ATTRIB_VALUE", AddUserClientUtil.getLongValue(stringx));
                  propList.add(hashtable2x);
               }
            } else if (attributeName.equalsIgnoreCase("userFlags")) {
               Object object = hashtable2x.get("ATTRIB_VALUE");
               if (object != null) {
                  object = object.toString();
                  if (modifyUser && object.equals("0")) {
                     hashtable2x.put("ATTRIB_VALUE", object);
                     hashtable2x.put("ATTRIB_AND_VALUE", String.valueOf(-65));
                  } else {
                     hashtable2x.put("ATTRIB_VALUE", object);
                     hashtable2x.put("ATTRIB_AND_VALUE", String.valueOf(-1));
                  }

                  winNTAttributeList.add(hashtable2x);
               }
            } else if (attributeName.equalsIgnoreCase("password")) {
               if (hashtable2x != null && hashtable2x.get("ATTRIB_VALUE") != null) {
                  props.put("password", (String)hashtable2x.get("ATTRIB_VALUE"));
               }
            } else if (attributeName.equalsIgnoreCase("passwordType")) {
               props.put("passwordType", (String)hashtable2x.get("ATTRIB_VALUE"));
            } else if (attributeName.equalsIgnoreCase("msExchRequireAuthToSendTo")
               || attributeName.equalsIgnoreCase("msExchHideFromAddressLists")
               || attributeName.equalsIgnoreCase("deliverAndRedirect")) {
               Object object = hashtable2x.get("ATTRIB_VALUE");
               if (object != null) {
                  String value = object.toString();
                  if (value.equalsIgnoreCase("1")) {
                     value = "true";
                  } else if (value.equalsIgnoreCase("0")) {
                     value = "false";
                  }

                  hashtable2x.put("ATTRIB_VALUE", value.toUpperCase());
                  if (modifyUser) {
                     propList.add(hashtable2x);
                  } else if (value.equalsIgnoreCase("true")) {
                     propList.add(hashtable2x);
                  }
               }
            } else if (attributeName.equalsIgnoreCase("deletedItemFlags")) {
               Object object = hashtable2x.get("ATTRIB_VALUE");
               if (object != null) {
                  String valuex = object.toString();
                  if (!valuex.equals("")) {
                     hashtable2x.put("ATTRIB_VALUE", valuex);
                     propList.add(hashtable2x);
                  }
               }
            } else if (attributeName.equalsIgnoreCase("mDBuseDefaults")) {
               Object object = hashtable2x.get("ATTRIB_VALUE");
               if (object != null) {
                  String valuex = object.toString();
                  if (valuex.equalsIgnoreCase("1")) {
                     valuex = "true";
                  } else if (valuex.equalsIgnoreCase("0")) {
                     valuex = "false";
                  }

                  hashtable2x.put("ATTRIB_VALUE", valuex.toUpperCase());
                  propList.add(hashtable2x);
               }
            } else if (attributeName.equalsIgnoreCase("msExchOmaAdminWirelessEnable")) {
               String stringx = (String)hashtable2x.get("ATTRIB_VALUE");
               if (modifyUser) {
                  hashtable2x.put("ATTRIB_VALUE", stringx);
                  propList.add(hashtable2x);
               } else if (stringx != null && !stringx.equals("0")) {
                  hashtable2x.put("ATTRIB_VALUE", stringx);
                  propList.add(hashtable2x);
               }
            } else if (attributeName.equalsIgnoreCase("publicDelegates")
               || attributeName.equalsIgnoreCase("proxyAddresses")
               || attributeName.equalsIgnoreCase("protocolSettings")) {
               ArrayList list = new ArrayList();
               Object attrValueObj = hashtable2x.get("ATTRIB_VALUE");
               if (attrValueObj.getClass().equals(String.class)) {
                  list.add((String)attrValueObj);
               } else if (attrValueObj.getClass().equals(ArrayList.class)) {
                  list = (ArrayList)attrValueObj;
               }

               ArrayList trimmedList = new ArrayList();

               for (Object object : list) {
                  String stringx = (String)object;
                  stringx = stringx.trim();
                  trimmedList.add(stringx);
               }

               if (attributeName.equalsIgnoreCase("proxyAddresses") && modifyUser) {
                  hashtable2x.put("DW_CONTROL_CODE", new Long(3L));
               }

               hashtable2x.put("ATTRIB_VALUE_COUNT", trimmedList.size());
               if (!trimmedList.isEmpty() && trimmedList.size() == 1) {
                  hashtable2x.put("ATTRIB_VALUE", trimmedList.get(0));
               } else {
                  hashtable2x.put("ATTRIB_VALUE", trimmedList);
               }

               if (modifyUser) {
                  if (trimmedList.isEmpty()) {
                     hashtable2x.put("ATTRIB_VALUE", "");
                     hashtable2x.put("DW_CONTROL_CODE", new Long(1L));
                     propList.add(hashtable2x);
                  } else if (hashtable2x.get("DW_CONTROL_CODE") != null) {
                     hashtable2x.remove("DW_CONTROL_CODE");
                  }
               }

               if (!trimmedList.isEmpty()) {
                  propList.add(hashtable2x);
               }
            } else if (attributeName.equalsIgnoreCase("unauthOrig") || attributeName.equalsIgnoreCase("authOrig")) {
               Hashtable dLTable = (Hashtable)hashtable2x.clone();
               ArrayList listx = (ArrayList)hashtable2x.get("ATTRIB_VALUE");
               ArrayList<String> dLMemRejectList = new ArrayList<>();
               ArrayList<String> unauthOrigList = new ArrayList<>();
               if (!listx.isEmpty()) {
                  for (Object object : listx) {
                     String dn = (String)object;
                     dn = dn.trim();
                     unauthOrigList.add(dn);
                  }
               }

               if (!unauthOrigList.isEmpty()) {
                  hashtable2x.put("ATTRIB_VALUE_COUNT", unauthOrigList.size());
                  if (unauthOrigList.size() == 1) {
                     hashtable2x.put("ATTRIB_VALUE", unauthOrigList.get(0));
                  } else if (listx.size() > 1) {
                     hashtable2x.put("ATTRIB_VALUE", unauthOrigList);
                  }

                  propList.add(hashtable2x);
               }

               if (!dLMemRejectList.isEmpty()) {
                  if (attributeName.equalsIgnoreCase("authOrig")) {
                     dLTable.put("ATTRIB_LDAP_NAME", "dLMemSubmitPerms");
                  } else {
                     dLTable.put("ATTRIB_LDAP_NAME", "dLMemRejectPerms");
                  }

                  dLTable.put("ATTRIB_VALUE_COUNT", dLMemRejectList.size());
                  if (dLMemRejectList.size() == 1) {
                     dLTable.put("ATTRIB_VALUE", dLMemRejectList.get(0));
                  } else if (dLMemRejectList.size() > 1) {
                     dLTable.put("ATTRIB_VALUE", dLMemRejectList);
                  }

                  propList.add(dLTable);
               }

               if (modifyUser) {
                  if (unauthOrigList.isEmpty()) {
                     hashtable2x.put("ATTRIB_VALUE", "");
                     hashtable2x.put("DW_CONTROL_CODE", new Long(1L));
                     propList.add(hashtable2x);
                  } else if (hashtable2x.get("DW_CONTROL_CODE") != null) {
                     hashtable2x.remove("DW_CONTROL_CODE");
                  }
               }
            } else if (attributeName.equalsIgnoreCase("description") || attributeName.equalsIgnoreCase("sn") || attributeName.equalsIgnoreCase("mailNickName")) {
               String stringx = (String)hashtable2x.get("ATTRIB_VALUE");
               if (stringx != null && !stringx.equals("")) {
                  hashtable2x.put("ATTRIB_VALUE", stringx);
                  hashtable2x.put("DATA_HANDLER_TYPE", 3L);
                  propList.add(hashtable2x);
               } else if (modifyUser) {
                  hashtable2x.put("ATTRIB_VALUE", "");
                  hashtable2x.put("DW_CONTROL_CODE", new Long(1L));
                  propList.add(hashtable2x);
               }
            } else if (attributeName.equalsIgnoreCase("initials")) {
               String stringx = (String)hashtable2x.get("ATTRIB_VALUE");
               if (stringx != null && !stringx.equals("")) {
                  if (stringx.length() > 6) {
                     stringx = stringx.substring(0, 6);
                  }

                  hashtable2x.put("ATTRIB_VALUE", stringx);
                  hashtable2x.put("DATA_HANDLER_TYPE", 3L);
                  propList.add(hashtable2x);
               } else if (modifyUser) {
                  hashtable2x.put("ATTRIB_VALUE", "");
                  hashtable2x.put("DW_CONTROL_CODE", new Long(1L));
                  propList.add(hashtable2x);
               }
            } else if (attributeName.equalsIgnoreCase("primaryGroupID")) {
               String stringx = (String)hashtable2x.get("ATTRIB_VALUE");
               if (modifyUser) {
                  if (stringx != null) {
                     Properties properties = UserMgmtUtil.getPropertiesfromRID(stringx, this.userCreationGroupList);
                     if (properties != null) {
                        String groupDN = properties.getProperty("Distinguished_Name");
                        if (!groupList.contains(groupDN)) {
                           groupList.add(groupDN);
                        }
                     }
                  }
               } else if (stringx != null && !stringx.equals("513") && !stringx.equals("")) {
                  Properties properties = UserMgmtUtil.getPropertiesfromRID(stringx, this.userCreationGroupList);
                  if (properties != null) {
                     String groupDN = properties.getProperty("Distinguished_Name");
                     if (!groupList.contains(groupDN)) {
                        groupList.add(groupDN);
                     }
                  }
               }

               if (stringx != null && !stringx.equals("")) {
                  hashtable2x.put("ATTRIB_VALUE", stringx);
                  propList.add(hashtable2x);
               }
            } else if (attributeName.equals("msExchAdminGroup")) {
               String stringxx = (String)hashtable2x.get("ATTRIB_VALUE");
               if (stringxx != null && !stringxx.equals("")) {
                  stringxx = stringxx + "/cn=Recipients/cn=" + mailAlias;
                  hashtable2x.put("ATTRIB_LDAP_NAME", "legacyExchangeDN");
                  hashtable2x.put("ATTRIB_VALUE", stringxx);
                  propList.add(hashtable2x);
               }
            } else if (!attributeName.equalsIgnoreCase(this.keyLdapName)) {
               Object object = hashtable2x.get("ATTRIB_VALUE");
               if (object != null && !object.toString().equals("")) {
                  String stringObj = object.toString();
                  if (!stringObj.equals("")) {
                     Long typex = new Long(hashtable2x.get("DATA_HANDLER_TYPE").toString());
                     if (typex == 10L) {
                        hashtable2x.put("ATTRIB_VALUE", new BigInteger(stringObj).longValue());
                     } else {
                        long attribValueCount = (Long)hashtable2x.get("ATTRIB_VALUE_COUNT");
                        if (attribValueCount == 1L) {
                           hashtable2x.put("ATTRIB_VALUE", stringObj);
                        }
                     }

                     if (hashtable2x.get("DW_CONTROL_CODE") != null) {
                        hashtable2x.remove("DW_CONTROL_CODE");
                     }

                     if (attributeName.equals("homeDirectory")) {
                        props.put("remoteHomeDir", object.toString());
                     } else if (attributeName.equals("profilePath")) {
                        props.put("profilePath", object.toString());
                     } else if (attributeName.equals("homeMDB")) {
                        props.put("homeMDB", object.toString());
                     }

                     propList.add(hashtable2x);
                  }
               } else if (modifyUser) {
                  hashtable2x.put("ATTRIB_VALUE", "");
                  hashtable2x.put("DW_CONTROL_CODE", new Long(1L));
                  propList.add(hashtable2x);
               }
            }
         }
      } catch (Exception var22) {
         var22.printStackTrace();
      }
   }
}
