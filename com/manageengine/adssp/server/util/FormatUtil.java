package com.manageengine.adssp.server.util;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.NativeException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class FormatUtil {
   private static Logger logger = Logger.getLogger(FormatUtil.class.getName());
   public static String[] ldapNames = new String[]{
      "givenName", "sn", "initials", "displayName", "userPrincipalName", "sAMAccountName", "userName", "logonName", "mail", "distinguishedName"
   };
   public static String[] adsmUGDColumnNames = new String[]{
      "FIRST_NAME", "LAST_NAME", "INITIAL", "DISPLAY_NAME", "LOGON_NAME", "SAM_ACCOUNT_NAME", "FULL_NAME", "FULL_NAME", "EMAIL_ADDRESS", "DISTINGUISHED_NAME"
   };
   public static String[] customNames = new String[]{
      "noOfDays",
      "password",
      "userName",
      "confirmCode",
      "dateTime",
      "ipAddress",
      "hostName",
      "reportName",
      "secureLink",
      "accessURL",
      "action",
      "domainName",
      "scheduleTime",
      "actionPhrase",
      "accounts",
      "updatedAttributes",
      "linkExpireTime",
      "attemptedMachineCount",
      "successMachineCount",
      "failureMachineCount"
   };

   public static String getNameFormats(String domainName, String message, Hashtable customValues) {
      return getNameFormats(domainName, message, "", "", customValues);
   }

   public static String getNameFormats(String domainName, String message, String matchValue, String matchWith, Hashtable customValues) {
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      return getNameFormats(domainName, message, matchValue, matchWith, customValues, rb);
   }

   public static String getNameFormats(String domainName, String message, String matchValue, String matchWith, Hashtable customValues, String samAccName) {
      Long loginId = ADSSPUserHandler.getLoginId(samAccName, domainName);
      Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(loginId);
      if (localeId == -1L) {
         return getNameFormats(domainName, message, matchValue, matchWith, customValues);
      } else {
         Locale locale = ResourceBundleMgr.getInstance().getLocale(localeId);
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         return getNameFormats(domainName, message, matchValue, matchWith, customValues, rb);
      }
   }

   public static String getNameFormats(String domainName, String message, String matchValue, String matchWith, Hashtable customValues, ADSSPResourceBundle rb) {
      try {
         if (rb == null) {
            rb = ResourceBundleMgr.getInstance().getBundle();
         }

         String key = "";
         if (!customValues.isEmpty()) {
            for (String customName : customNames) {
               if (message.toLowerCase().indexOf(customName.toLowerCase()) != -1) {
                  key = "(?i)%" + customName + "%";
                  if (customName.equals("domainName")) {
                     if (domainName != null && !domainName.equals("")) {
                        String domainDispName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
                        message = message.replaceAll(key, StringUtil.escapeSplChars(StringUtil.htmlEscape(domainDispName)));
                     }
                  } else {
                     String customValue = (String)customValues.get(customName);
                     if (customValue != null && !customValue.equals("")) {
                        message = message.replaceAll(key, StringUtil.escapeSplChars(StringUtil.htmlEscape(customValue)));
                     }
                  }
               }
            }
         }

         if (matchValue != null && !matchValue.equals("")) {
            List<String> tempLDAP = new ArrayList<>(Arrays.asList(ldapNames));
            Hashtable customAttribDataTypeMap = ReportAttributeHandler.getCustomAttributesDataType();
            ArrayList CustomFieldList = new ArrayList(customAttribDataTypeMap.keySet());

            for (int i = 0; i < CustomFieldList.size(); i++) {
               tempLDAP.add((String)CustomFieldList.get(i));
            }

            ArrayList<String> LDAPList = new ArrayList<>();

            for (String ldapName : tempLDAP) {
               if (message.toLowerCase().indexOf(ldapName.toLowerCase()) != -1) {
                  if (ldapName.equalsIgnoreCase("userName") || ldapName.equalsIgnoreCase("logonName")) {
                     message = message.replaceAll("(?i)%" + ldapName + "%", "%name%");
                     ldapName = "name";
                  } else if (ldapName.equalsIgnoreCase("memberof")) {
                     ldapName = "memberOf";
                  }

                  LDAPList.add(ldapName);
               }
            }

            if (LDAPList.size() > 0) {
               Properties properties = new Properties();
               if (domainName != null && !domainName.equals("")) {
                  properties = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
               }

               Properties userDetails = getObjectString(matchWith, matchValue, properties, LDAPList);

               for (String ldapNamex : new ArrayList<>(userDetails.keySet())) {
                  key = "(?i)%" + ldapNamex + "%";
                  String ldapValue = "";
                  ArrayList disList = (ArrayList)userDetails.get(ldapNamex);
                  if (disList != null && !disList.isEmpty()) {
                     String strLDAP = disList.toString();
                     ldapValue = strLDAP.substring(1, strLDAP.length() - 1);
                     if ("DATETIME".equals((String)customAttribDataTypeMap.get(ldapNamex.toLowerCase()))) {
                        ldapValue = ReportAttributeHandler.getDefaultAdminCustomDate(ldapNamex, ldapValue, rb);
                        if (ldapValue == null) {
                           ldapValue = "";
                        }
                     }
                  }

                  message = message.replaceAll(key, StringUtil.escapeSplChars(StringUtil.htmlEscape(ldapValue)));
               }

               for (String ldapNamex : LDAPList) {
                  message = message.replaceAll("(?i)%" + ldapNamex + "%", "");
               }
            }
         }
      } catch (Exception var19) {
         logger.log(Level.SEVERE, var19.getMessage());
      }

      return message;
   }

   public static Properties getObjectString(String matchLDAP, String matchValue, Properties properties, ArrayList attrList) {
      Properties prop = new Properties();

      try {
         String searchString = "(&(objectClass=user)(objectCategory=person)(" + matchLDAP + "=" + StringUtil.ldapEscape(matchValue) + "))";
         logger.log(Level.INFO, "The search string :" + searchString);
         if ("objectGUID".equals(matchLDAP)) {
            matchValue = matchValue.substring(matchValue.indexOf("{") + 1, matchValue.lastIndexOf("}"));
            Properties userDetails = ADHandler.getObjectFromGUID(properties, matchValue, attrList);
            logger.log(Level.INFO, "The userDetails are ::: " + userDetails);
            return userDetails;
         }

         ArrayList list = new ArrayList();

         try {
            list = ADHandler.getObjectsWithOutListener(properties, properties.getProperty("DEFAULT_NAMING_CONTEXT"), attrList, searchString);
         } catch (NativeException var8) {
            logger.log(Level.SEVERE, var8.getMessage());
         } catch (Exception var9) {
            logger.log(Level.SEVERE, var9.getMessage());
         }

         if (!list.isEmpty()) {
            prop = (Properties)list.get(0);
            logger.log(Level.INFO, "The userDetails are ::: " + prop);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, var10.getMessage());
      }

      return prop;
   }

   public static HashMap getConfiguredMacros(String content) {
      HashMap<String, Properties> configuredMacros = new HashMap<>();

      try {
         for (int i = 0; i < ldapNames.length; i++) {
            if (content.toLowerCase().indexOf(ldapNames[i].toLowerCase()) != -1) {
               if (ldapNames[i].equalsIgnoreCase("userName") || ldapNames[i].equalsIgnoreCase("logonName")) {
                  content = content.replaceAll("(?i)%" + ldapNames[i] + "%", "%name%");
                  ldapNames[i] = "name";
               }

               Properties attrProp = new Properties();
               attrProp.put("COLUMN_NAME", adsmUGDColumnNames[i]);
               attrProp.put("DATA_TYPE", "CHAR");
               attrProp.put("DATA_VALUE", "");
               configuredMacros.put(ldapNames[i], attrProp);
            }
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage());
      }

      return configuredMacros;
   }

   public static HashMap getConfiguredCAMacros(String content) {
      HashMap<String, Properties> configuredCAMacros = new HashMap<>();

      try {
         JSONArray customFieldArr = ReportAttributeHandler.getInstance().getFieldList();

         for (int i = 0; i < customFieldArr.length(); i++) {
            JSONObject customField = customFieldArr.getJSONObject(i);
            String customLDAPAttr = (String)customField.get("LDAP_NAME");
            if (content.toLowerCase().indexOf(("%" + customLDAPAttr + "%").toLowerCase()) != -1) {
               if (customLDAPAttr.equalsIgnoreCase("userName") || customLDAPAttr.equalsIgnoreCase("logonName")) {
                  content = content.replaceAll("(?i)%" + customLDAPAttr + "%", "%name%");
                  customLDAPAttr = "name";
               }

               Properties attrProp = new Properties();
               attrProp.put("COLUMN_NAME", ReportAttributeHandler.getColumnName((String)customField.get("DISPLAY_NAME")));
               attrProp.put("DATA_TYPE", (String)customField.get("DATA_TYPE"));
               attrProp.put("DATA_VALUE", "");
               configuredCAMacros.put(customLDAPAttr, attrProp);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, var7.getMessage());
      }

      return configuredCAMacros;
   }

   public static String getNameFormats(String message, Hashtable customValues, ADSSPResourceBundle rb) {
      try {
         if (rb == null) {
            rb = ResourceBundleMgr.getInstance().getBundle();
         }

         message = message.replaceAll("((?i)%userName%|%logonName%)", "%name%");
         String key = "";
         if (!customValues.isEmpty()) {
            for (String customName : customValues.keySet()) {
               if (message.toLowerCase().indexOf(customName.toLowerCase()) != -1) {
                  JSONObject attrProp = customValues.containsKey(customName) ? (JSONObject)customValues.get(customName) : new JSONObject();
                  key = "(?i)%" + customName + "%";
                  if (customName.equals("domainName")) {
                     String domainName = attrProp.optString("DATA_VALUE", "");
                     if (domainName != null && !domainName.equals("")) {
                        String domainDispName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
                        message = message.replaceAll(key, StringUtil.escapeSplChars(StringUtil.htmlEscape(domainDispName)));
                     }
                  } else {
                     String customValue = attrProp.optString("DATA_VALUE", "");
                     if ("DATETIME".equals(attrProp.optString("DATA_TYPE", "CHAR"))) {
                        customValue = ReportAttributeHandler.getDefaultAdminCustomDate(customName, customValue, rb);
                        if (customValue == null) {
                           customValue = "";
                        }
                     }

                     if (customValue != null && !customValue.equals("") && !customValue.equals("-")) {
                        message = message.replaceAll(key, StringUtil.escapeSplChars(StringUtil.htmlEscape(customValue)));
                     }
                  }
               }
            }

            for (String customNamex : customValues.keySet()) {
               message = message.replaceAll("(?i)%" + customNamex + "%", "");
            }
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, var10.getMessage());
      }

      return message;
   }
}
