package com.manageengine.ads.fw.util;

import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ldap.ad.ADSADInterface;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class FormatUtil {
   private static Logger logger = Logger.getLogger(FormatUtil.class.getName());
   private static final String ADS_AUTHENTICATION = CommonUtil.getApplicationDomainName();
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
      "mail",
      "logonName"
   };

   public static String getNameFormats(String domainName, String message, Hashtable customValues) {
      return getNameFormats(domainName, message, "", "", customValues);
   }

   public static Properties getPropertiesFromJSONObject(JSONObject jsonObj) {
      Properties prop = new Properties();

      try {
         Iterator itr = jsonObj.keys();

         while (itr.hasNext()) {
            String key = (String)itr.next();
            prop.put(key, jsonObj.optString(key, null));
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return prop;
   }

   public static String getNameFormats(String domainName, String message, String matchValue, String matchWith, Hashtable customValues) {
      try {
         Properties properties = new Properties();
         boolean isAppDomain = false;
         if (domainName.equals(ADS_AUTHENTICATION)) {
            isAppDomain = true;
         }

         if (domainName != null && !domainName.equals("") && !isAppDomain) {
            properties = ADSDomainHandler.getDomainCredentialValues(domainName);
         }

         String key = "";
         if (!customValues.isEmpty()) {
            for (String customName : customNames) {
               if (message.indexOf(customName) != -1) {
                  key = "%" + customName + "%";
                  String customValue = (String)customValues.get(customName);
                  if (customValue != null && !customValue.equals("")) {
                     message = message.replaceAll(key, StrUtil.escapeSplChars(customValue));
                  } else if (customName.equals("domainName")) {
                     message = message.replaceAll(key, StrUtil.escapeSplChars(domainName));
                  }
               }
            }
         }

         if (matchValue != null && !matchValue.equals("") && !isAppDomain) {
            for (String ldapName : ldapNames) {
               if (message.indexOf(ldapName) != -1) {
                  key = "%" + ldapName + "%";
                  String ldapValue = "";
                  if (!ldapName.equals("userName") && !ldapName.equals("logonName")) {
                     ldapValue = getObjectString(matchWith, matchValue, properties, ldapName);
                  } else {
                     ldapName = "name";
                     ldapValue = getObjectString(matchWith, matchValue, properties, ldapName);
                  }

                  if (ldapValue == null) {
                     ldapValue = "";
                  }

                  message = message.replaceAll(key, StrUtil.escapeSplChars(ldapValue));
               }
            }
         } else if (isAppDomain) {
            for (String ldapNamex : ldapNames) {
               if (message.indexOf(ldapNamex) != -1) {
                  key = "%" + ldapNamex + "%";
                  String ldapValuex = "";
                  message = message.replaceAll(key, ldapValuex);
               }
            }
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, "", (Throwable)var13);
      }

      return message;
   }

   public static String getObjectString(String matchLDAP, String matchValue, Properties properties, String ldapName) {
      String returnValue = null;

      try {
         String ldapImplClass = CommonUtil.getProductParamValue("ADS_LDAP_IMPL_CLASS");
         if (ldapImplClass != null) {
            Thread currentThread = Thread.currentThread();
            ClassLoader loader = currentThread.getContextClassLoader();
            Class klass = loader.loadClass(ldapImplClass);
            ADSADInterface userHandler = (ADSADInterface)klass.newInstance();
            returnValue = userHandler.getObjectValue(properties, matchLDAP, matchValue, ldapName);
         } else {
            ArrayList attrList = new ArrayList();
            attrList.add(ldapName);
            String searchString = "(&(objectClass=user)(objectCategory=person)(" + matchLDAP + "=" + matchValue + "))";
            logger.log(Level.INFO, "The search string :" + searchString);
            if ("objectGUID".equals(matchLDAP)) {
               matchValue = matchValue.substring(matchValue.indexOf("{") + 1, matchValue.lastIndexOf("}"));
               Properties userDetails = ADSNativeHandler.getObjectFromGUID(properties, matchValue, attrList);
               logger.log(Level.INFO, "The userDetails are ::: " + userDetails);
               ArrayList disList = (ArrayList)userDetails.get(ldapName);
               if (disList != null && !disList.isEmpty()) {
                  returnValue = (String)disList.get(0);
               }

               return returnValue;
            }

            ArrayList list = ADSNativeHandler.getObjectsWithOutListener(properties, properties.getProperty("DEFAULT_NAMING_CONTEXT"), attrList, searchString);
            if (!list.isEmpty()) {
               new Properties();
               Properties var17 = (Properties)list.get(0);
               ArrayList disList = (ArrayList)var17.get(ldapName);
               if (disList != null && !disList.isEmpty()) {
                  returnValue = (String)disList.get(0);
               }
            }
         }
      } catch (Exception var11) {
         logger.log(Level.INFO, "", (Throwable)var11);
      }

      return returnValue;
   }
}
