package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.admin.LayoutHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.util.StringUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.List;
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
      "authenticatorName",
      "EnrollmentAction",
      "unlockStatus",
      "blockingDuration",
      "technicianName"
   };

   public static String getNameFormats(String domainName, String message, Hashtable customValues) {
      return getNameFormats(domainName, message, "", "", customValues);
   }

   public static String getNameFormats(String domainName, String message, String matchValue, String matchWith, Hashtable customValues) {
      return getNameFormats(domainName, message, matchValue, matchWith, customValues, true);
   }

   public static String getNameFormats(
      String domainName, String message, String matchValue, String matchWith, Hashtable customValues, boolean isHtmlEscapeNeeded
   ) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      return getNameFormats(domainName, message, matchValue, matchWith, customValues, rb, isHtmlEscapeNeeded);
   }

   public static String getNameFormats(
      String domainName, String message, String matchValue, String matchWith, Hashtable customValues, AdventNetResourceBundle rb, boolean isHtmlEscapeNeeded
   ) {
      try {
         if (rb == null) {
            rb = ResourceBundleMgr.getInstance().getBundle();
         }

         message = rb.getString(message);
         String key = "";
         if (!customValues.isEmpty()) {
            for (String customName : customNames) {
               if (message.toLowerCase().indexOf(customName.toLowerCase()) != -1) {
                  key = "(?i)%" + customName + "%";
                  if (!customName.equals("updatedAttributes")) {
                     if (customName.equals("domainName")) {
                        if (domainName != null && !domainName.equals("")) {
                           String domainDispName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DISPLAY_NAME");
                           message = message.replaceAll(
                              key, StringUtil.escapeSplChars(isHtmlEscapeNeeded ? StringUtil.htmlEscape(domainDispName) : domainDispName)
                           );
                        }
                     } else {
                        String customValue = (String)customValues.get(customName);
                        if (customName.equalsIgnoreCase("accessURL")) {
                           message = message.replaceAll("%accessURL%&nbsp;", "%accessURL% ");
                        }

                        if (customValue != null && !customValue.equals("")) {
                           message = message.replaceAll(key, StringUtil.escapeSplChars(isHtmlEscapeNeeded ? StringUtil.htmlEscape(customValue) : customValue));
                        } else {
                           message = message.replaceAll(key, "");
                        }
                     }
                  } else {
                     JSONArray customValuex = (JSONArray)customValues.get(customName);
                     if (customValuex != null && customValuex.length() > 0) {
                        JSONObject json = (JSONObject)customValuex.get(0);
                        String attributeNames = "";
                        String displayName = "";
                        String ldapName = "";
                        int sNo = 0;
                        attributeNames = "<br><table border='1'><tr><td><b>S.No</b></td><td><b>Attribute Name</b></td><td><b>Updated Value</b></td></tr>";

                        for (int i = 0; i < customValuex.length(); i++) {
                           json = (JSONObject)customValuex.get(i);
                           displayName = "";
                           if (!json.has("isWorkFlow") || !json.getBoolean("isWorkFlow")) {
                              displayName = rb.getString((String)json.get("DISP_NAME"));
                              ldapName = rb.getString((String)json.get("LDAP_NAME"));
                              Long modifyId = (Long)json.get("MODIFY_ID");
                              Long layoutId = (Long)json.get("LAYOUT_ID");
                              if (modifyId < 1350L && (ldapName.equalsIgnoreCase("c") || ldapName.equalsIgnoreCase("countryCode"))) {
                                 continue;
                              }

                              if (modifyId != 0L && layoutId != 0L) {
                                 String displayNameFromLayout = rb.getString(LayoutHandler.getAttributeDisplayText(modifyId, layoutId, true));
                                 displayName = "".equals(displayNameFromLayout) ? displayName : displayNameFromLayout;
                              }
                           } else if ("<br><table border='1'><tr><td><b>S.No</b></td><td><b>Attribute Name</b></td><td><b>Updated Value</b></td></tr>"
                              .equals(attributeNames)) {
                              attributeNames = "<br><table border='1'><tr><td><b>S.No</b></td><td><b>LDAP Name</b></td><td><b>Updated Value</b></td></tr>";
                           }

                           displayName = "".equals(displayName) ? rb.getString((String)json.get("LDAP_NAME")) : displayName;
                           sNo++;
                           String value = rb.getString((String)json.get("VALUE"));
                           attributeNames = attributeNames
                              + "<tr><td>"
                              + sNo
                              + ".</td><td>"
                              + StringUtil.htmlEscape(displayName)
                              + "</td><td>"
                              + StringUtil.htmlEscape(value)
                              + "</td></tr>";
                        }

                        attributeNames = attributeNames + "</table>";
                        if (attributeNames != null && !attributeNames.equals("")) {
                           message = message.replaceAll(key, StringUtil.escapeSplChars(attributeNames));
                        }
                     } else {
                        message = message.replaceAll(key, "");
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
                        ldapValue = ReportAttributeHandler.getCustomAttribDate(ldapNamex, ldapValue, null, rb);
                        if (ldapValue == null) {
                           ldapValue = "";
                        }
                     }
                  }

                  message = message.replaceAll(key, StringUtil.escapeSplChars(isHtmlEscapeNeeded ? StringUtil.htmlEscape(ldapValue) : ldapValue));
               }

               for (String ldapNamex : LDAPList) {
                  message = message.replaceAll("(?i)%" + ldapNamex + "%", "");
               }
            }
         }
      } catch (Exception var22) {
         logger.log(Level.SEVERE, ":: Exception in the getNameFormats :: " + var22.getMessage(), (Throwable)var22);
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
            logger.log(Level.SEVERE, ":: Exception in the getObjectString :: " + var8.getMessage(), (Throwable)var8);
         } catch (Exception var9) {
            logger.log(Level.SEVERE, ":: Exception in the getObjectString :: " + var9.getMessage(), (Throwable)var9);
         }

         if (!list.isEmpty()) {
            prop = (Properties)list.get(0);
            logger.log(Level.INFO, "The userDetails are ::: " + prop);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, ":: Exception in the getObjectString :: " + var10.getMessage(), (Throwable)var10);
      }

      return prop;
   }
}
