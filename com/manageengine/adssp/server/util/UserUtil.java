package com.manageengine.adssp.server.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.reports.enrollment.EnrollUtil;
import com.adventnet.sym.adsm.common.server.usermanagement.UserMgmtUtil;
import com.manageengine.adssp.server.admin.SecondaryAttributesHandler;
import com.manageengine.adssp.server.authentication.ADAuthHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.util.CustomPolicyUtil;
import com.manageengine.adssp.server.db.PersistenceFactory;
import com.manageengine.adssp.server.db.api.QueryGeneratorFactory;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.reports.querygenerator.AuditQueryGenerator;
import com.manageengine.adssp.server.reports.util.PasswordAgeUtil;
import com.manageengine.adssp.server.selfservice.layout.PhotoUploadHandler;
import com.zoho.toolkit.cache.Cache;
import com.zoho.toolkit.cache.CacheOptions;
import java.io.File;
import java.sql.Connection;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class UserUtil {
   private static Logger logger = Logger.getLogger(UserUtil.class.getName());
   private static String[] usersListProp = new String[]{"SAM_ACCOUNT_NAME", "DN_STRING", "OU_NAME", "OBJECT_GUID"};
   private static final String AAA_LOGIN = "AaaLogin";
   private static final String ADSM_USER_GENERAL_DETAILS = "ADSMUserGeneralDetails";
   public static final String LOGIN_ID = "LOGIN_ID";
   public static final String DOMAINNAME = "DOMAINNAME";
   public static final String NAME = "NAME";
   private static final CacheOptions<String, Properties> CACHE_OPTIONS = CacheOptions.builder()
      .initialCapacity(500)
      .maximumSize(5000L)
      .expireAfter(Duration.ofSeconds(30L))
      .build();
   private static final HashMap<String, Cache> DOMAIN_NAME_VS_CACHE = new HashMap<>();
   protected static String ATTRIB_TABLE = "ADSMAttributeDetails";
   private static final int MAXIMUM_USERS_SEARCH_LIMIT = 20;
   private static final String VC_REGISTERED_CONTACT_VALUE = "REGISTERED_CONTACT_VALUE";
   private static final String VC_CONTACT_MODE = "CONTACT_MODE";

   public static String getUserObjectGUIDFromName(String name, String domainName) {
      DataSet dataset = null;
      Connection connection = null;
      String objectGuid = null;

      try {
         Table pnRegAppTable = Table.getTable("AaaLogin");
         SelectQuery sQuery = new SelectQueryImpl(pnRegAppTable);
         Join join2 = new Join(
            Table.getTable("AaaLogin"),
            Table.getTable("ADSMUserGeneralDetails"),
            new String[]{"DOMAINNAME", "NAME"},
            new String[]{"DOMAIN_NAME", "SAM_ACCOUNT_NAME"},
            2
         );
         sQuery.addJoin(join2);
         sQuery.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "OBJECT_GUID"));
         Criteria c1 = new Criteria(Column.getColumn("AaaLogin", "NAME"), name, 0);
         c1 = c1.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
         sQuery.setCriteria(c1);
         RelationalAPI relation = RelationalAPI.getInstance();
         connection = relation.getConnection();
         dataset = relation.executeQuery(sQuery, connection);
         if (dataset.next()) {
            objectGuid = dataset.getValue("OBJECT_GUID").toString();
         }
      } catch (Exception var22) {
         logger.log(Level.SEVERE, "Exception in getUserObjectGUIDFromName", (Throwable)var22);
      } finally {
         if (dataset != null) {
            try {
               dataset.close();
            } catch (Exception var21) {
               logger.log(Level.SEVERE, "Exception in getUserObjectGUIDFromName", (Throwable)var21);
            }
         }

         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var20) {
               logger.log(Level.SEVERE, "Exception in getUserObjectGUIDFromName", (Throwable)var20);
            }
         }
      }

      return objectGuid;
   }

   public static JSONObject getUserPersonal(Long loginId, ArrayList list) {
      String[] elements = new String[list.size()];
      list.toArray(elements);
      return getUserPersonal(loginId, elements, false);
   }

   public static JSONObject getUserPersonal(Long loginId, String[] elements) {
      return getUserPersonal(loginId, elements, false);
   }

   public static JSONObject getUserPersonal(Long loginId, String[] elements, Boolean isFrmCache) {
      logger.fine("Entering method: getUserPersonal(loginId, elements, isFrmCache)");
      JSONObject hash = null;

      try {
         String tN = "ADMPUsersPersonal";
         Long[] userIds = new Long[]{loginId, 1L};

         for (Long userId : userIds) {
            Criteria c = new Criteria(Column.getColumn(tN, "LOGIN_ID"), userId, 0);
            DataObject o = isFrmCache ? CommonUtil.getCachedPersistence().get(tN, c) : CommonUtil.getPersistence().get(tN, c);
            if (!o.isEmpty()) {
               Row r = o.getFirstRow(tN);

               for (int i = 0; i < elements.length; i++) {
                  Object val = r.get(elements[i]);
                  if (val != null) {
                     if (hash == null) {
                        hash = new JSONObject();
                     }

                     hash.put(elements[i], val.toString());
                  }
               }
            }

            if (hash != null && userId != 1L || loginId.equals(1L)) {
               break;
            }
         }

         if ("THEME_COLOR".equalsIgnoreCase(elements[0]) && hash.optString("THEME_COLOR", null) == null) {
            hash.put(elements[0], "5499dd");
            hash.put(elements[1], "verdana");
            hash.put(elements[2], "10px");
         }

         if (Arrays.asList(elements).contains("TIME_ZONE") && hash.optString("TIME_ZONE", null) == null || !ADSSPRoleHandler.isAdminUser(loginId)) {
            hash = getUserPersonalForOperators(hash, tN);
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception in getUserPersonal", (Throwable)var18);
      } finally {
         logger.fine("Exiting method: getUserPersonal(loginId, elements, isFrmCache)");
      }

      return hash;
   }

   private static JSONObject getUserPersonalForOperators(JSONObject hash, String tN) {
      String[] formats = new String[]{"TIME_ZONE", "DATE_FORMAT", "TIME_FORMAT"};
      new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn(tN, "LOGIN_ID"), 1L, 0);
         DataObject obj = CommonUtil.getPersistence().get(tN, crit);
         if (!obj.isEmpty()) {
            Row ro = obj.getFirstRow(tN);

            for (int j = 0; j < formats.length; j++) {
               Object val = ro.get(formats[j]);
               if (val == null && formats[j].equalsIgnoreCase("TIME_ZONE")) {
                  JSONObject sysTimeZone = TimeZoneUtil.getSystemTimeZone();
                  val = sysTimeZone.get("TIME_ZONE");
               }

               hash.put(formats[j], val.toString());
            }
         }
      } catch (Exception var10) {
         hash = hash;
         logger.log(Level.SEVERE, "Exception in getUserPersonalForOperators", (Throwable)var10);
      }

      return hash;
   }

   public static ArrayList getUserObjectList(
      String loginName, String domainName, ArrayList attributeList, Boolean needDN, String uniqueAttribute, boolean realTimeADValue
   ) {
      logger.fine("Entering method: getUserObjectList(loginName, domainName, attributeList, needDN, uniqueAttribute, realTimeADValue)");
      ArrayList list = new ArrayList();

      try {
         Properties ret = new Properties();
         loginName = StringUtil.ldapEscape(loginName);
         String searchString = "(&(objectClass=user)(objectCategory=person)(" + uniqueAttribute + "=" + loginName + "))";
         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, new Long(1L));
         if (needDN) {
            domainDetails.put("NEED_DN", "true");
         }

         try {
            list = getLDAPValues(domainDetails, domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"), attributeList, searchString, loginName, realTimeADValue);
         } catch (NativeException var17) {
            logger.log(Level.SEVERE, "Exception in getUserObjectList", (Throwable)var17);
            String errVal = var17.getExceptionCode();
            ret.put("ERR_CODE", errVal);
            String errMsg = var17.getExceptionMsg();
            ret.put("ERR_MSG", errMsg);
            list.add(ret);
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception in getUserObjectList", (Throwable)var18);
      } finally {
         logger.fine("Exiting method: getUserObjectList(loginName, domainName, attributeList, needDN, uniqueAttribute, realTimeADValue)");
      }

      return list;
   }

   public static Properties getUserObjectDetails(String loginName, String domainName, String[] props) {
      return getUserObjectDetails(loginName, domainName, props, false);
   }

   public static Properties getUserObjectDetails(String loginName, String domainName, String[] props, Boolean needDN) {
      return getUserObjectDetails(loginName, domainName, props, needDN, "samAccountName");
   }

   public static Properties getUserObjectDetails(String loginName, String domainName, String[] props, Boolean needDN, String uniqueAttribute) {
      return getUserObjectDetails(loginName, domainName, props, needDN, uniqueAttribute, false);
   }

   public static Properties getUserObjectDetails(
      String loginName, String domainName, String[] props, Boolean needDN, String uniqueAttribute, boolean realTimeADValue
   ) {
      logger.fine("Entering method: getUserObjectDetails(loginName, domainName, props, needDN, uniqueAttribute, realTimeADValue)");
      Properties ret = new Properties();

      try {
         new ArrayList();
         ArrayList attributeList = new ArrayList();

         for (int i = 0; i < props.length; i++) {
            attributeList.add(props[i]);
         }

         ArrayList e = getUserObjectList(loginName, domainName, attributeList, needDN, uniqueAttribute, realTimeADValue);
         if (e.size() > 0) {
            Properties p = (Properties)e.get(0);

            for (int i = 0; i < props.length; i++) {
               ArrayList values = (ArrayList)p.get(props[i]);
               if (values != null && values.size() > 0) {
                  if (needDN) {
                     ret.put(props[i], values);
                  } else {
                     ret.put(props[i], values.get(0));
                  }
               }
            }
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in getUserObjectDetails", (Throwable)var15);
      } finally {
         logger.fine("Exiting method: getUserObjectDetails(loginName, domainName, props, needDN, uniqueAttribute, realTimeADValue)");
      }

      return ret;
   }

   public static ArrayList getUsersObjectDetails(
      String[] loginNames, String domainName, String[] props, Boolean needDN, String uniqueAttribute, boolean realTimeADValue
   ) {
      logger.fine("Entering method: getUsersObjectDetails(loginNames, domainName, props, needDN, uniqueAttribute, realTimeADValue)");
      ArrayList list = new ArrayList();

      try {
         ArrayList attributeList = new ArrayList();

         for (int i = 0; i < props.length; i++) {
            attributeList.add(props[i]);
         }

         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, new Long(1L));
         if (needDN) {
            domainDetails.put("NEED_DN", "true");
         }

         try {
            int i = 0;

            while (i < loginNames.length) {
               String searchString = "(&(objectClass=user)(objectCategory=person)";
               String orQuery = "";

               for (int j = 0; j < 20 && i < loginNames.length; j++) {
                  String loginName = StringUtil.ldapEscape(loginNames[i]);
                  orQuery = orQuery + "(" + uniqueAttribute + "=" + loginName + ")";
                  i++;
               }

               searchString = searchString + "(|" + orQuery + "))";
               list.addAll(
                  getLDAPValues(domainDetails, domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"), attributeList, searchString, null, realTimeADValue)
               );
            }

            return list;
         } catch (NativeException var19) {
            String errVal = var19.getExceptionCode();
            String errMsg = var19.getExceptionMsg();
            logger.log(Level.SEVERE, "Error while geting users policyId with error code" + errVal + " error msg: " + errMsg);
         } catch (Exception var20) {
            logger.log(Level.SEVERE, "Error while geting users policyId with error " + var20);
         }
      } catch (Exception var21) {
         logger.log(Level.SEVERE, "Error while geting users policyId with error code" + var21);
      } finally {
         logger.fine("Exiting method: getUsersObjectDetails(loginNames, domainName, props, needDN, uniqueAttribute, realTimeADValue)");
      }

      return null;
   }

   public static Properties getUserObjectDetails(String loginName, String domainName, String[] props, Boolean needDN, Boolean checkOtherLoginAttributes) throws Exception {
      logger.fine("Entering method: getUserObjectDetails(loginName, domainName, props, needDN, checkOtherLoginAttributes)");
      Properties ret = new Properties();
      ret.put("multipleAccountsMatched", false);
      int backSlashindex = loginName.indexOf("\\");
      int atIndex = loginName.indexOf("@");
      String loginNameUPN = loginName;
      if (checkOtherLoginAttributes) {
         Boolean isUpnPresent = false;
         Boolean isSamAccountNamePresent = false;
         ArrayList ldapAttributes = new ArrayList();
         ArrayList list = new ArrayList();
         JSONArray loginAttrList = DomainUtil.getLoginAttributeList();

         for (int j = 0; j < loginAttrList.length(); j++) {
            JSONObject p = loginAttrList.getJSONObject(j);
            String ldapName = p.optString("LDAP_NAME");
            Boolean enableStatus = p.optBoolean("ENABLE_STATUS");
            if (ldapName.equals("userPrincipalName") && !isUpnPresent) {
               if (enableStatus) {
                  isUpnPresent = true;
               } else {
                  isUpnPresent = false;
               }
            } else if (enableStatus) {
               ldapAttributes.add(ldapName);
            }
         }

         try {
            ArrayList attributeList = new ArrayList();

            for (int i = 0; i < props.length; i++) {
               if (props[i].equalsIgnoreCase("samAccountName")) {
                  isSamAccountNamePresent = true;
               }

               attributeList.add(props[i]);
            }

            if (!isSamAccountNamePresent) {
               attributeList.add("samAccountName");
            }

            if (ldapAttributes.size() > 0) {
               loginName = StringUtil.ldapEscape(loginName);
               StringBuilder query = new StringBuilder();
               query.append("(&(objectClass=user)(objectCategory=person)");

               for (int index = 0; index < ldapAttributes.size(); index++) {
                  if (index == 0) {
                     query.append("(|");
                  }

                  String ldpStr = "(" + ldapAttributes.get(index) + "=" + loginName + ")";
                  query.append(ldpStr);
                  if (index == ldapAttributes.size() - 1) {
                     query.append("))");
                  }
               }

               String searchString = query.toString();
               Properties domainDetails = DomainHandler.getConfiguredValues(domainName, new Long(1L));
               if (needDN) {
                  domainDetails.put("NEED_DN", "true");
               }

               try {
                  list = getLDAPValues(domainDetails, domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"), attributeList, searchString, null, false);
                  if (list.size() > 0) {
                     ret.put("domainName", domainName);
                  }
               } catch (NativeException var26) {
                  String errVal = var26.getExceptionCode();
                  ret.put("ERR_CODE", errVal);
                  String errMsg = var26.getExceptionMsg();
                  ret.put("ERR_MSG", errMsg);
                  logger.log(Level.SEVERE, "Exception in getUserObjectDetails", (Throwable)var26);
               } catch (Exception var27) {
                  logger.log(Level.SEVERE, "Exception in getUserObjectDetails", (Throwable)var27);
               }
            }

            if (isUpnPresent && (atIndex != -1 || backSlashindex != -1) && list.size() <= 1) {
               Hashtable names = getLogonNameFromUPN(loginNameUPN);
               if (names.get("userName") != "" && names.get("domainName") != "" && domainName.equalsIgnoreCase((String)names.get("domainName"))) {
                  loginName = (String)names.get("userName");
                  domainName = (String)names.get("domainName");
                  StringBuilder query = new StringBuilder();
                  query.append("(&(objectClass=user)(objectCategory=person)");
                  String ldpStr = "(samAccountName=" + StringUtil.ldapEscape(loginName) + "))";
                  query.append(ldpStr);
                  String searchString = query.toString();
                  Properties domainDetailsUPN = DomainHandler.getConfiguredValues(domainName, new Long(1L));
                  if (needDN) {
                     domainDetailsUPN.put("NEED_DN", "true");
                  }

                  new ArrayList();

                  try {
                     ArrayList var54 = getLDAPValues(
                        domainDetailsUPN, domainDetailsUPN.getProperty("DEFAULT_NAMING_CONTEXT"), attributeList, searchString, loginName, false
                     );
                     if (list.size() == 0 && var54.size() > 0) {
                        ret.put("domainName", domainName);
                     }

                     String samAccNameList = "";
                     if (list.size() > 0) {
                        Properties p = (Properties)list.get(0);
                        ArrayList values = (ArrayList)p.get("samAccountName");
                        samAccNameList = (String)values.get(0);
                     }

                     for (int k = 0; k < var54.size(); k++) {
                        Properties pUPN = (Properties)var54.get(k);
                        ArrayList valuesUPN = (ArrayList)pUPN.get("samAccountName");
                        String samAccNameListUPN = (String)valuesUPN.get(0);
                        if (!samAccNameList.equals(samAccNameListUPN)) {
                           list.add(var54.get(k));
                        }
                     }
                  } catch (NativeException var28) {
                     String errVal = var28.getExceptionCode();
                     ret.put("ERR_CODE", errVal);
                     String errMsg = var28.getExceptionMsg();
                     ret.put("ERR_MSG", errMsg);
                     logger.log(Level.SEVERE, "Exception in getUserObjectDetails", (Throwable)var28);
                  } catch (Exception var29) {
                     logger.log(Level.SEVERE, "Exception in getUserObjectDetails", (Throwable)var29);
                  }
               }
            }

            if (list.size() > 1) {
               ret.put("multipleAccountsMatched", true);
               String names = "";

               for (int i = 0; i < list.size(); i++) {
                  Properties p = (Properties)list.get(i);
                  ArrayList values = (ArrayList)p.get("samAccountName");
                  names = names + (String)values.get(0);
                  if (i != list.size() - 1) {
                     names = names + ", ";
                  }
               }

               String logg = "Multiple accounts with the names : [ " + names + " ] matched with the entered criteria.";
               logger.log(Level.INFO, logg);
            }

            if (list.size() > 0) {
               Properties p = (Properties)list.get(0);

               for (int ix = 0; ix < props.length; ix++) {
                  ArrayList values = (ArrayList)p.get(props[ix]);
                  if (values != null && values.size() > 0) {
                     if (needDN) {
                        ret.put(props[ix], values);
                     } else {
                        ret.put(props[ix], values.get(0));
                     }
                  }
               }
            }
         } catch (Exception var30) {
            logger.log(Level.SEVERE, "Exception in getUserObjectDetails", (Throwable)var30);
         }
      } else {
         if (atIndex != -1 || backSlashindex != -1) {
            Hashtable names = getLogonNameFromUPN(loginName);
            if (names.get("userName") != "" && names.get("domainName") != "" && domainName.equalsIgnoreCase((String)names.get("domainName"))) {
               loginName = (String)names.get("userName");
               domainName = (String)names.get("domainName");
            }
         }

         ret = getUserObjectDetails(loginName, domainName, props, needDN);
         ret.put("multipleAccountsMatched", false);
      }

      logger.fine("Exiting method: getUserObjectDetails(loginName, domainName, props, needDN, checkOtherLoginAttributes)");
      return ret;
   }

   public static Properties getObjValList(String loginName, Properties properties, ArrayList attrList) {
      return getObjValList(loginName, properties, attrList, "samAccountName");
   }

   public static Properties getObjValList(String loginName, Properties properties, ArrayList attrList, String uniqueAttribute) {
      logger.fine("Entering method: getObjValList(loginName, properties, attrList, uniqueAttribute)");
      Properties ret = new Properties();

      try {
         loginName = StringUtil.ldapEscape(loginName);
         String searchString = "(&(|(objectClass=user) (objectClass=contact))(objectCategory=person)(" + uniqueAttribute + "=" + loginName + "))";
         ArrayList list = null;
         boolean realTime = false;

         try {
            if (properties.get("REAL_TIME") != null && (Boolean)properties.get("REAL_TIME")) {
               realTime = true;
            }

            list = getLDAPValues(properties, properties.getProperty("DEFAULT_NAMING_CONTEXT"), attrList, searchString, loginName, realTime);
         } catch (NativeException var14) {
            logger.log(Level.SEVERE, "Exception in getObjValList", (Throwable)var14);
            ret.put("eSTATUS", var14.getExceptionMsg());
         } catch (Exception var15) {
            logger.log(Level.SEVERE, "Exception in getObjValList", (Throwable)var15);
         }

         if (list != null && list.size() > 0) {
            ret = (Properties)list.get(0);
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, "Exception in getObjValList", (Throwable)var16);
      } finally {
         logger.fine("Exiting method: getObjValList(loginName, properties, attrList, uniqueAttribute)");
      }

      return ret;
   }

   public static Long getUserId(String samAccountName, String domainName) throws Exception {
      Long authorizedId = null;
      Criteria crit = new Criteria(new Column("AaaLogin", "NAME"), samAccountName, 0, false);
      crit = crit.and(new Criteria(new Column("AaaLogin", "DOMAINNAME"), domainName, 0));
      DataObject obj = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", crit);
      if (obj.isEmpty()) {
         ADSSPUserHandler.addDomainUser(samAccountName, domainName);
         DataObject accountDO = ADAuthHandler.getAccountDO(samAccountName, domainName, "System");
         Row r = accountDO.getRow("AaaLogin");
         authorizedId = (Long)r.get("USER_ID");
      } else {
         Row r = obj.getFirstRow("AaaLogin");
         authorizedId = (Long)r.get("USER_ID");
      }

      return authorizedId;
   }

   public static Long getUserId(Long loginId) throws Exception {
      Criteria crit = new Criteria(new Column("AaaLogin", "LOGIN_ID"), loginId, 0, false);
      Long authorizedId = null;
      DataObject obj = CommonUtil.getPersistence().get("AaaLogin", crit);
      if (!obj.isEmpty()) {
         Row r = obj.getFirstRow("AaaLogin");
         authorizedId = (Long)r.get("USER_ID");
      }

      return authorizedId;
   }

   public static void setUserPersonal(Long loginId, Hashtable hash) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         DataObject o = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("ADMPUsersPersonal", crit);
         if (!hash.containsKey("TEMP_PWD")) {
            hash.put("TEMP_PWD", "-");
         }

         if (!o.isEmpty()) {
            Row r = o.getFirstRow("ADMPUsersPersonal");
            Enumeration e = hash.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               String value = (String)hash.get(key);
               r.set(key, value);
            }

            o.updateRow(r);
            com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).update(o);
         } else {
            Row r = new Row("ADMPUsersPersonal");
            Enumeration e = hash.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               String value = (String)hash.get(key);
               r.set(key, value);
            }

            o.addRow(r);
            com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).add(o);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in setUserPersonal", (Throwable)var8);
      }
   }

   public static JSONObject getUserAccountDetails(String name, String domainName) {
      JSONObject accountDO = null;

      try {
         accountDO = new JSONObject();
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "NAME"), name, 0);
         c = c.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
         DataObject dataObj = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", c);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("AaaLogin");

            for (String columnName : row.getColumns()) {
               Object colValue = row.get(columnName);
               accountDO.put(columnName, colValue);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getUserAccountDetails", (Throwable)var9);
      }

      return accountDO;
   }

   public static String getReqUserAttribute(Long loginId, String columnName) {
      String ret = null;

      try {
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         DataObject obj = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", c);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("AaaLogin");
            String domainName = (String)r.get("DOMAINNAME");
            String samAccName = (String)r.get("NAME");
            ret = getReqUserAttribute(samAccName, domainName, columnName);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getReqUserAttribute", (Throwable)var8);
      }

      return ret;
   }

   public static String getReqUserAttribute(String samAccName, String domainName, String columnName) {
      String ret = null;

      try {
         String tableName = DomainUtil.getDomainUserTableName(domainName);
         Criteria cr = new Criteria(Column.getColumn(tableName, "SAM_ACCOUNT_NAME"), samAccName, 0);
         DataObject dObj = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get(tableName, cr);
         if (!dObj.isEmpty()) {
            Row row = dObj.getFirstRow(tableName);
            String mailNickName = (String)row.get(columnName);
            if (mailNickName != null) {
               ret = mailNickName;
            }
         }

         if (ret == null && columnName.equalsIgnoreCase("PSO_RESULTANT")) {
            Properties domainDetails = DomainHandler.getConfiguredValues(domainName, new Long(1L));
            ArrayList<String> attrList = new ArrayList<>();
            attrList.add("objectSID");
            attrList.add("samAccountName");
            attrList.add("msDS-ResultantPSO");
            String searchString = "(&(objectClass=user)(objectCategory=person)(samAccountName=" + StringUtil.ldapEscape(samAccName) + "))";
            ArrayList list = ADHandler.getObjectsWithOutListener(domainDetails, domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"), attrList, searchString);
            Properties p = (Properties)list.get(0);
            if (p.get("msDS-ResultantPSO") != null) {
               ret = (String)((ArrayList)p.get("msDS-ResultantPSO")).get(0);
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in getReqUserAttribute", (Throwable)var12);
      }

      return ret;
   }

   public static String getReqUserAttributeWithDn(String dnString, String domainName, String columnName) {
      String ret = null;

      try {
         String tableName = DomainUtil.getDomainUserTableName(domainName);
         Criteria cr = new Criteria(Column.getColumn(tableName, "DN_STRING"), dnString, 0);
         DataObject dObj = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get(tableName, cr);
         if (!dObj.isEmpty()) {
            Row row = dObj.getFirstRow(tableName);
            String colVal = (String)row.get(columnName);
            if (colVal != null) {
               ret = colVal;
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getReqUserAttributeWithDn", (Throwable)var9);
      }

      return ret;
   }

   public static Properties getObjectDetails(String objectGUID, String domainName, ArrayList attrList, boolean needDN) {
      Properties objDetails = null;

      try {
         Properties domainProps = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
         objDetails = ADHandler.getObjectFromGUID(domainProps, objectGUID.substring(objectGUID.indexOf("{") + 1, objectGUID.lastIndexOf("}")), attrList, needDN);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getObjectDetails", (Throwable)var6);
      }

      return objDetails;
   }

   public static ArrayList getLDAPValues(
      Properties domainDetails, String distinguishedName, ArrayList attributeList, String searchString, String loginName, boolean realTime
   ) throws Exception {
      Boolean needADCall = false;
      Properties prop = loginName != null ? (Properties)getDomainUsersCache(domainDetails.getProperty("DOMAIN_NAME")).get(loginName) : null;
      if (prop != null && !realTime) {
         long time = (Long)prop.get("TIME");
         if (time + 30000L > System.currentTimeMillis()) {
            for (int i = 0; i < attributeList.size(); i++) {
               if (prop.get(((String)attributeList.get(i)).toLowerCase()) == null) {
                  needADCall = true;
                  break;
               }
            }
         } else {
            prop = null;
            needADCall = true;
         }

         if (!needADCall) {
            Properties newProp = new Properties();

            for (int ix = 0; ix < attributeList.size(); ix++) {
               ArrayList list = new ArrayList();
               list.addAll((ArrayList)prop.get(((String)attributeList.get(ix)).toLowerCase()));
               if (list.size() > 0) {
                  newProp.put(attributeList.get(ix), list);
               }
            }

            ArrayList LDAPValueList = new ArrayList();
            LDAPValueList.add(newProp);
            return LDAPValueList;
         }
      }

      if (prop != null && !needADCall && !realTime) {
         return null;
      } else {
         if (prop == null) {
            prop = new Properties();
            prop.put("TIME", System.currentTimeMillis());
         }

         new ArrayList();
         ArrayList var13 = ADHandler.getObjectsWithOutListener(domainDetails, domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"), attributeList, searchString);
         if (var13.size() > 0) {
            Properties p = (Properties)var13.get(0);

            for (int ixx = 0; ixx < attributeList.size(); ixx++) {
               ArrayList values = (ArrayList)p.get(attributeList.get(ixx));
               if (values != null && values.size() > 0) {
                  prop.put(((String)attributeList.get(ixx)).toLowerCase(), values);
               } else {
                  prop.put(((String)attributeList.get(ixx)).toLowerCase(), new ArrayList());
               }
            }
         }

         if (loginName != null) {
            getDomainUsersCache(domainDetails.getProperty("DOMAIN_NAME")).put(loginName, prop);
         }

         return var13;
      }
   }

   public static synchronized Cache getDomainUsersCache(String domainName) {
      if (DOMAIN_NAME_VS_CACHE.containsKey(domainName)) {
         return DOMAIN_NAME_VS_CACHE.get(domainName);
      } else {
         Cache<String, Properties> cache = Cache.createCache(domainName + "_Cache", CACHE_OPTIONS);
         DOMAIN_NAME_VS_CACHE.put(domainName, cache);
         return cache;
      }
   }

   public static void removeUsersCache(String domainName) {
      try {
         if (DOMAIN_NAME_VS_CACHE.containsKey(domainName)) {
            DOMAIN_NAME_VS_CACHE.get(domainName).destroy();
            DOMAIN_NAME_VS_CACHE.remove(domainName);
         }
      } catch (Exception var2) {
         logger.log(
            Level.SEVERE,
            ":: Unable to clear cache for the " + domainName + " domain :: Exception while clearing the cache::" + var2.getMessage(),
            (Throwable)var2
         );
      }
   }

   public static ArrayList getUsersArrayFromGUID(ArrayList selectedUsers, String domainName) {
      ArrayList usersList = new ArrayList();

      try {
         String[] users = selectedUsers.toArray(new String[selectedUsers.size()]);
         String userTN = "ADSMUserGeneralDetails";
         Criteria criteria = new Criteria(Column.getColumn(userTN, "OBJECT_GUID"), users, 8, false);
         SelectQuery selectQuery = new SelectQueryImpl(new Table(userTN));
         selectQuery.addSelectColumn(Column.getColumn(userTN, "OBJECT_GUID"));
         selectQuery.addSelectColumn(Column.getColumn(userTN, "SAM_ACCOUNT_NAME"));
         selectQuery.setCriteria(criteria);
         DataObject obj = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows(userTN);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String sAN = (String)r.get("SAM_ACCOUNT_NAME");
               usersList.add(sAN);
            }
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in getUsersArrayFromGUID", (Throwable)var11);
      }

      return usersList;
   }

   public static String getSID(String domainName, String logonName) {
      String sid = null;

      try {
         Properties properties = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
         ArrayList attrList = new ArrayList();
         attrList.add("objectSID");
         String searchString = "(&(objectClass=user)(objectCategory=person)(samAccountName=" + StringUtil.ldapEscape(logonName) + "))";
         ArrayList list = null;

         try {
            list = getLDAPValues(properties, properties.getProperty("DEFAULT_NAMING_CONTEXT"), attrList, searchString, logonName, false);
         } catch (com.manageengine.adssp.server.exception.NativeException var9) {
            logger.log(Level.SEVERE, "Exception in getSID", (Throwable)var9);
         } catch (Exception var10) {
            logger.log(Level.SEVERE, "Exception in getSID", (Throwable)var10);
         }

         if (list != null && list.size() > 0) {
            Properties props = (Properties)list.get(0);
            ArrayList sidList = (ArrayList)props.get("objectSID");
            sid = (String)sidList.get(0);
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in getSID", (Throwable)var11);
      }

      return sid;
   }

   public static Row getSIDRow(String domainName, String logonName) {
      Row r = null;

      try {
         String tableName = DomainUtil.getDomainUserTableName(domainName);
         Criteria c = new Criteria(Column.getColumn(tableName, "SAM_ACCOUNT_NAME"), logonName, 0);
         DataObject obj1 = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get(tableName, c);
         if (!obj1.isEmpty()) {
            r = obj1.getFirstRow(tableName);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getSIDRow", (Throwable)var6);
      }

      return r;
   }

   public static String getObjectString(String loginName, Properties properties, String ldapName) {
      String string = null;

      try {
         ArrayList attList = new ArrayList();
         attList.add(ldapName);
         ArrayList disList = (ArrayList)getObjValList(loginName, properties, attList).get(ldapName);
         if (!disList.isEmpty()) {
            string = (String)disList.get(0);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getObjectString", (Throwable)var6);
      }

      return string;
   }

   public static String getUserDNFrmAD(String domainName, String samAccName) {
      try {
         Properties properties = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
         return getObjectString(samAccName, properties, "distinguishedName").toLowerCase();
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getUserDNFrmAD", (Throwable)var3);
         return null;
      }
   }

   public static String getUserDNFrmDB(String domainName, String samAccName) {
      logger.log(Level.FINE, "Entering method: getUserDNFrmDB");

      String var7;
      try {
         String tableName = DomainUtil.getDomainUserTableName(domainName);
         Criteria crit = new Criteria(Column.getColumn(tableName, "SAM_ACCOUNT_NAME"), samAccName, 0, false);
         DataObject obj = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get(tableName, crit);
         if (obj.isEmpty()) {
            return getUserDNFrmAD(domainName, samAccName).toLowerCase();
         }

         Row r = obj.getFirstRow(tableName);
         String userDN = (String)r.get("DN_STRING");
         var7 = userDN.toLowerCase();
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in getUserDNFrmDB", (Throwable)var11);
         return null;
      } finally {
         logger.log(Level.FINE, "Exiting method: getUserDNFrmDB");
      }

      return var7;
   }

   public static Properties getUserData(String domainName, String samAccName) {
      Properties userPro = new Properties();

      try {
         String[] ldapNames = new String[]{"distinguishedName", "objectGUID", "displayName"};
         String[] colNames = new String[]{"DN_STRING", "OBJECT_GUID", "DISPLAY_NAME"};
         String tableName = DomainUtil.getDomainUserTableName(domainName);
         Criteria crit = new Criteria(Column.getColumn(tableName, "SAM_ACCOUNT_NAME"), samAccName, 0, false);
         DataObject obj = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get(tableName, crit);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow(tableName);

            for (int i = 0; i < colNames.length; i++) {
               if (r.get(colNames[i]) != null) {
                  userPro.setProperty(ldapNames[i], (String)r.get(colNames[i]));
               }
            }

            return userPro;
         } else {
            return getUserObjectDetails(samAccName, domainName, ldapNames);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in getUserData", (Throwable)var10);
         return userPro;
      }
   }

   public static JSONObject getMailMobileData(Long loginId, Boolean isFromCache) throws Exception {
      JSONObject contactDetails = new JSONObject();
      String mailIds = "";
      String mobileNumbers = "";

      try {
         Criteria c = new Criteria(Column.getColumn("SSPVerificationCodeEnrollment", "LOGIN_ID"), loginId, 0);
         DataObject dataObject = isFromCache
            ? (DataObject)CommonUtil.getCachedPersistence().get("SSPVerificationCodeEnrollment", c).clone()
            : CommonUtil.getPersistence().get("SSPVerificationCodeEnrollment", c);
         dataObject.sortRows("SSPVerificationCodeEnrollment", new SortColumn[]{new SortColumn("SSPVerificationCodeEnrollment", "ENROLLED_TIME", false)});
         if (!dataObject.isEmpty()) {
            Iterator rowsIterator = dataObject.getRows("SSPVerificationCodeEnrollment");

            while (rowsIterator.hasNext()) {
               Row row = (Row)rowsIterator.next();
               if (((String)row.get("CONTACT_MODE")).equalsIgnoreCase("MAIL")) {
                  mailIds = mailIds + row.get("REGISTERED_CONTACT_VALUE") + ",";
               } else if (((String)row.get("CONTACT_MODE")).equalsIgnoreCase("MOBILE")) {
                  mobileNumbers = mobileNumbers + row.get("REGISTERED_CONTACT_VALUE") + ",";
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getMailMobileData", (Throwable)var9);
      }

      contactDetails.put("EMAIL_ADDRESSES", mailIds);
      contactDetails.put("MOBILE_NUMBERS", mobileNumbers);
      return contactDetails;
   }

   public static JSONArray getMailMobileData(Long loginId, String type, Boolean isFromCache) {
      JSONArray contactDetails = new JSONArray();

      try {
         Criteria c = new Criteria(Column.getColumn("SSPVerificationCodeEnrollment", "LOGIN_ID"), loginId, 0);
         c = c.and(new Criteria(Column.getColumn("SSPVerificationCodeEnrollment", "CONTACT_MODE"), type, 0));
         DataObject dataObject = isFromCache
            ? (DataObject)com.manageengine.ads.fw.util.CommonUtil.getCachedPersistence().get("SSPVerificationCodeEnrollment", c).clone()
            : CommonUtil.getPersistence().get("SSPVerificationCodeEnrollment", c);
         dataObject.sortRows("SSPVerificationCodeEnrollment", new SortColumn[]{new SortColumn("SSPVerificationCodeEnrollment", "ENROLLED_TIME", false)});
         if (!dataObject.isEmpty()) {
            Iterator rowsIterator = dataObject.getRows("SSPVerificationCodeEnrollment");

            while (rowsIterator.hasNext()) {
               Row row = (Row)rowsIterator.next();
               JSONObject contactDetail = new JSONObject();
               contactDetail.put("REGISTERED_CONTACT_VALUE", row.get("REGISTERED_CONTACT_VALUE"));
               contactDetail.put("ENROLLED_TIME", row.get("ENROLLED_TIME"));
               contactDetail.put("CONTACT_MODE", row.get("CONTACT_MODE"));
               contactDetail.put("IS_VERIFIED", row.get("IS_VERIFIED"));
               contactDetails.put(contactDetail);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getMailMobileData", (Throwable)var9);
      }

      return contactDetails;
   }

   public static void removeMailMobData(Long loginId, String type, String[] data, boolean removeAll) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPVerificationCodeEnrollment", "LOGIN_ID"), loginId, 0);
         c = c.and(new Criteria(Column.getColumn("SSPVerificationCodeEnrollment", "CONTACT_MODE"), type, 0));
         if (data != null && data.length > 0) {
            c = c.and(new Criteria(Column.getColumn("SSPVerificationCodeEnrollment", "REGISTERED_CONTACT_VALUE"), data, 8));
         }

         if (data != null || removeAll) {
            CommonUtil.getPersistence().delete(c);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in removeMailMobData", (Throwable)var5);
      }
   }

   public static void setMailMobileStringData(Long loginId, String type, JSONArray stringData) {
      try {
         if (stringData != null && stringData.length() > 0) {
            DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
            Long time = System.currentTimeMillis();

            for (int i = 0; i < stringData.length(); i++) {
               if (stringData.optString(i, "").trim().length() > 0) {
                  Row row = new Row("SSPVerificationCodeEnrollment");
                  row.set("LOGIN_ID", loginId);
                  row.set("REGISTERED_CONTACT_VALUE", stringData.opt(i));
                  row.set("CONTACT_MODE", type);
                  row.set("ENROLLED_TIME", time);
                  row.set("IS_VERIFIED", true);
                  dataObject.addRow(row);
               }
            }

            CommonUtil.getPersistence().update(dataObject);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in setMailMobileStringData", (Throwable)var7);
      }
   }

   public static void setMailMobileData(Long loginId, String type, JSONArray data) {
      try {
         if (data != null && data.length() > 0) {
            DataObject dataObject = CommonUtil.getPersistence().constructDataObject();

            for (int i = 0; i < data.length(); i++) {
               JSONObject id = data.optJSONObject(i);
               Row row = new Row("SSPVerificationCodeEnrollment");
               row.set("LOGIN_ID", loginId);
               row.set("REGISTERED_CONTACT_VALUE", id.optString("REGISTERED_CONTACT_VALUE"));
               row.set("CONTACT_MODE", type);
               row.set("ENROLLED_TIME", System.currentTimeMillis());
               row.set("IS_VERIFIED", id.optBoolean("IS_VERIFIED"));
               dataObject.addRow(row);
            }

            CommonUtil.getPersistence().update(dataObject);
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in setMailMobileData", (Throwable)var7);
      }
   }

   public static boolean isDuplicateContactRegistrationAllowed(Long policyId, String contactMode) {
      String contactModeColumn = "MAIL".equalsIgnoreCase(contactMode) ? "DENY_DUPLICATE_EMAILID_ENROLLMENT" : "DENY_DUPLICATE_MOBILENO_ENROLLMENT";
      return !Boolean.parseBoolean(MFAUtil.getRequiredPCValue(policyId, contactModeColumn, "SSPSecurity"));
   }

   public static boolean isContactAlreadyExists(String contactValue, String contactMode) {
      Criteria contactCrit = new Criteria(
         Column.getColumn("SSPVerificationCodeEnrollment", "REGISTERED_CONTACT_VALUE"), contactValue.trim().replaceAll("  +", " "), 0
      );
      contactCrit = contactCrit.and(new Criteria(Column.getColumn("SSPVerificationCodeEnrollment", "CONTACT_MODE"), contactMode, 0));
      return DBUtil.isRowExist("SSPVerificationCodeEnrollment", contactCrit);
   }

   public static DataObject fetchVCBulkEnrollmentDO(String contactMode, List<String> modeDataList) {
      try {
         Criteria contactCrit = new Criteria(Column.getColumn("SSPVerificationCodeEnrollment", "REGISTERED_CONTACT_VALUE"), modeDataList.toArray(), 8);
         contactCrit = contactCrit.and(new Criteria(Column.getColumn("SSPVerificationCodeEnrollment", "CONTACT_MODE"), contactMode, 0));
         return DBUtil.getDataObject("SSPVerificationCodeEnrollment", contactCrit);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception while getting verificationCode DataObject for the mode:: " + contactMode, (Throwable)var3);
         return null;
      }
   }

   public static Hashtable getUserNameAndDomainName(String userName, String domainName) {
      return getUserNameAndDomainName(
         userName, domainName, new String[]{"distinguishedName", "memberOf", "primaryGroupID", "objectSID", "objectGUID", "samAccountName"}
      );
   }

   public static Hashtable getUserNameAndDomainName(String inputUserName, String inputDomainName, String[] attrib) {
      logger.fine("Entering method: getUserNameAndDomainName(inputUserName, inputDomainName, attrib)");
      boolean isOtherLoginAttrEnabled = ADSSPPersUtil.getSyMParameter("otherLoginAttributes").equals("true");
      Hashtable hash = new Hashtable();
      ArrayList list = new ArrayList();
      Properties userProp = new Properties();
      String userName = "";
      String domainName = "";

      try {
         ArrayList domainList = new ArrayList();
         Properties p = new Properties();
         if (StringUtil.isEmpty(inputDomainName) && (inputUserName.contains("\\") || !isOtherLoginAttrEnabled && inputUserName.contains("@"))) {
            Hashtable names = getLogonNameFromUPN(inputUserName);
            if (!StringUtil.isEmpty((String)names.get("userName")) && !StringUtil.isEmpty((String)names.get("domainName"))) {
               userName = (String)names.get("userName");
               domainName = (String)names.get("domainName");
            }

            if (!StringUtil.isEmpty(userName) && !StringUtil.isEmpty(domainName)) {
               userProp = getUserObjectDetails(userName, domainName, attrib, true);
               userProp.put("multipleAccountsMatched", false);
            }
         }

         if (StringUtil.isEmpty(userName)) {
            if (!StringUtil.isEmpty(inputDomainName)) {
               p.put("DOMAIN_NAME", inputDomainName);
               domainList.add(p);
            } else {
               domainList = DomainHandler.getDomainList();
               p.put("DOMAIN_NAME", DomainHandler.getDefaultDomain());
               domainList.remove(p);
               domainList.add(0, p);
            }

            Boolean isMultiAccountMatched = false;

            for (int i = 0; i < domainList.size(); i++) {
               Properties domProp = (Properties)domainList.get(i);
               String domName = (String)domProp.get("DOMAIN_NAME");
               userProp = getUserObjectDetails(inputUserName, domName, attrib, true, isOtherLoginAttrEnabled);
               isMultiAccountMatched = isMultiAccountMatched || (Boolean)userProp.get("multipleAccountsMatched");
               if (userProp.containsKey("samAccountName")) {
                  list.add(userProp);
                  if (StringUtil.isEmpty(userName)) {
                     userName = (String)((ArrayList)userProp.get("samAccountName")).get(0);
                     domainName = domName;
                  }
               }
            }

            if (list.size() >= 1) {
               userProp = (Properties)list.get(0);
               userProp.put("multipleAccountsMatched", isMultiAccountMatched || list.size() > 1);
            }

            if (StringUtil.isEmpty(userName) && inputUserName.indexOf("@") != -1) {
               Hashtable namesx = getLogonNameFromUPN(inputUserName);
               if (!StringUtil.isEmpty((String)namesx.get("userName")) && !StringUtil.isEmpty((String)namesx.get("domainName"))) {
                  userName = (String)namesx.get("userName");
                  domainName = (String)namesx.get("domainName");
               }

               if (!StringUtil.isEmpty(userName) && !StringUtil.isEmpty(domainName)) {
                  userProp = getUserObjectDetails(userName, domainName, attrib, true);
                  userProp.put("multipleAccountsMatched", false);
               }
            }
         }

         hash.put("userName", userName);
         hash.put("domainName", domainName);
         hash.put("userProp", userProp);
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception in getUserNameAndDomainName", (Throwable)var18);
      } finally {
         logger.fine("Exiting method: getUserNameAndDomainName(inputUserName, inputDomainName, attrib)");
      }

      return hash;
   }

   public static Hashtable getLogonNameFromUPN(String userName) {
      return getLogonNameFromUPN(userName, null);
   }

   public static Hashtable getLogonNameFromUPN(String userName, String preferedDomainName) {
      int backSlashindex = userName.indexOf("\\");
      int atIndex = userName.indexOf("@");
      String domainName = "";
      String loginName = "";
      Hashtable hash = new Hashtable();
      if (backSlashindex != -1 && atIndex == -1) {
         domainName = getMatchingDomainName(userName.substring(0, backSlashindex));
         loginName = userName.substring(backSlashindex + 1);
      } else if (atIndex != -1) {
         Properties loginUserProp = ADAuthHandler.getLoginUserDetails(userName, preferedDomainName);
         if (loginUserProp != null && !loginUserProp.isEmpty()) {
            domainName = DomainHandler.getDomainData("DOMAIN_NAME", (String)loginUserProp.get("DOMAIN_NAME"), "DOMAIN_NAME");
            if (loginUserProp.get("SAM_ACCOUNT_NAME") != null) {
               loginName = (String)loginUserProp.get("SAM_ACCOUNT_NAME");
            }
         } else {
            String atDomainName = userName.substring(atIndex + 1);
            if (!StringUtil.isEmpty(atDomainName)) {
               JSONObject domainDetails = DomainHandler.getDomainDetails(atDomainName);
               if (domainDetails.has("DOMAIN_NAME")) {
                  domainName = domainDetails.optString("DOMAIN_NAME", null);
                  loginName = userName.substring(0, atIndex);
               }
            }
         }
      }

      domainName = domainName == null ? "" : domainName;
      hash.put("userName", loginName);
      hash.put("domainName", domainName);
      return hash;
   }

   public static String getMatchingDomainName(String dnsOrFlatName) {
      Criteria crit = new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_FLAT_NAME"), dnsOrFlatName, 0);
      crit = crit.or(new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DNS_NAME"), dnsOrFlatName, 0));
      return (String)DBUtil.getColumnValue("ADSMDomainConfiguration", "DOMAIN_NAME", crit, PersistenceFactory.SSPPersistenceBean.Cached);
   }

   public static Properties getUserTempPwd(Long loginId) {
      Properties userProps = new Properties();

      try {
         String tempPwd = "-";
         String pwdLastSet = "-";
         Criteria crit = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         DataObject o = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("ADMPUsersPersonal", crit);
         if (!o.isEmpty()) {
            Row r = o.getFirstRow("ADMPUsersPersonal");
            tempPwd = r.get("TEMP_PWD") != null ? (String)r.get("TEMP_PWD") : "-";
            pwdLastSet = ((Long)r.get("PASSWORD_LAST_SET")).toString();
         }

         userProps.put("TEMP_PWD", tempPwd);
         userProps.put("PASSWORD_LAST_SET", pwdLastSet);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getLogonNameFromUPN", (Throwable)var7);
      }

      return userProps;
   }

   public static void setUserTempPwd(String pwdLastSet, String tempPwd, Long loginId, String objectGuid) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         DataObject o = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("ADMPUsersPersonal", crit);
         if (!o.isEmpty()) {
            Row r = o.getRow("ADMPUsersPersonal");
            r.set("TEMP_PWD", tempPwd);
            r.set("PASSWORD_LAST_SET", pwdLastSet);
            o.updateRow(r);
         } else {
            Row r = new Row("ADMPUsersPersonal");
            r.set("LOGIN_ID", loginId);
            r.set("TEMP_PWD", tempPwd);
            r.set("PASSWORD_LAST_SET", pwdLastSet);
            o.addRow(r);
         }

         com.manageengine.ads.fw.util.CommonUtil.getPersistenceLite().update(o);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in setUserTempPwd", (Throwable)var7);
      }
   }

   public static String getCookieValue(HttpServletRequest request, String name) {
      Cookie[] cookie = request.getCookies();
      String value = "";
      if (cookie != null) {
         for (int i = 0; i < cookie.length; i++) {
            String param = cookie[i].getName();
            if (param.equalsIgnoreCase(name)) {
               value = cookie[i].getValue();
            }
         }
      }

      return value;
   }

   public static Boolean isUserPasswordExpired(String loginName, String domainName) {
      Boolean ret = false;

      try {
         if (getPwdExpireDays(loginName, domainName) < 0L) {
            ret = true;
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in isUserPasswordExpired", (Throwable)var4);
      }

      return ret;
   }

   public static Boolean isUserAccountExpired(String loginName, String domainName) {
      Boolean ret = false;

      try {
         String[] props = new String[]{"accountExpires"};
         Properties p = getUserObjectDetails(loginName, domainName, props);
         if (!p.isEmpty()) {
            Long accExpTime = Long.parseLong((String)p.get("accountExpires"));
            ret = isUserAccountExpired(accExpTime);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in isUserAccountExpired", (Throwable)var6);
      }

      return ret;
   }

   public static Boolean isUserAccountExpired(Long accExpTime) {
      Boolean ret = false;

      try {
         Long curTime = CommonUtil.getFileTimeFromSystemTime(System.currentTimeMillis());
         if (accExpTime != 0L && accExpTime != Long.MAX_VALUE && accExpTime <= curTime) {
            ret = true;
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in isUserAccountExpired", (Throwable)var3);
      }

      return ret;
   }

   public static Boolean isUserAccountDisabled(String loginName, String domainName) {
      Boolean ret = false;

      try {
         String[] props = new String[]{"userAccountControl"};
         Properties p = getUserObjectDetails(loginName, domainName, props);
         if (!p.isEmpty()) {
            Long uAC = Long.parseLong((String)p.get("userAccountControl"));
            ret = isUserAccountDisabled(uAC);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in isUserAccountDisabled", (Throwable)var6);
      }

      return ret;
   }

   public static Boolean isUserAccountDisabled(Long userAccControl) {
      Boolean ret = false;

      try {
         Long uAC = userAccControl & 2L;
         if (uAC == 2L) {
            ret = true;
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in isUserAccountDisabled", (Throwable)var3);
      }

      return ret;
   }

   public static Boolean isUserLogonPermitted(Properties p) {
      Boolean isPermitted = false;

      try {
         Date date = new Date(System.currentTimeMillis());
         SimpleDateFormat sdf = new SimpleDateFormat("E", new Locale("en", "US"));
         sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
         String dateOfWeek = sdf.format(date);
         sdf = new SimpleDateFormat("k", new Locale("en", "US"));
         sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
         int hourInDay = Integer.parseInt(sdf.format(date));
         hourInDay = TimeZone.getDefault().observesDaylightTime() ? hourInDay + 1 : hourInDay;
         logger.log(
            Level.INFO,
            "TimeZone: "
               + TimeZone.getDefault()
               + " Is in DST Time: "
               + TimeZone.getDefault().observesDaylightTime()
               + " & hourInDay : "
               + hourInDay
               + " & dateOfWeek : "
               + dateOfWeek
         );
         if (!p.isEmpty()) {
            String logonHours = (String)p.get("logonHours");
            if (!logonHours.equalsIgnoreCase("-") && !logonHours.equalsIgnoreCase("ffffffffffffffffffffffffffffffffffffffffff")) {
               JSONObject daysVsStartBytes = new JSONObject("{\"Sun\":0, \"Mon\":6, \"Tue\":12, \"Wed\":18, \"Thu\":24, \"Fri\":30, \"Sat\":36}");
               int dayStartBytes = daysVsStartBytes.getInt(dateOfWeek);
               String dayBytes = logonHours.substring(dayStartBytes, dayStartBytes + 6);
               int hrByte = hourInDay / 8;
               String hourBytes = dayBytes.substring(hrByte * 2, hrByte * 2 + 2);
               int hrByteToInt = Integer.parseInt(hourBytes, 16);
               if ((hrByteToInt >> hourInDay % 8 & 1) > 0) {
                  isPermitted = true;
               }

               logger.log(Level.INFO, "Current UTC Day & Hr: " + dateOfWeek + " & " + hourInDay + " - isPermitted :" + isPermitted);
            } else {
               isPermitted = true;
            }
         }
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception in isUserLogonPermitted", (Throwable)var13);
      }

      return isPermitted;
   }

   public static Long getPwdExpireDays(String loginName, String domainName) {
      Long days = 0L;

      try {
         String[] props = new String[]{"pwdLastSet", "msDS-ResultantPSO"};
         Properties p = getUserObjectDetails(loginName, domainName, props);
         days = getPwdExpireDays(loginName, domainName, p);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getPwdExpireDays", (Throwable)var5);
      }

      return days;
   }

   public static Long getPwdExpireDays(String loginName, String domainName, Properties p) {
      Long days = 0L;

      try {
         if (!p.isEmpty()) {
            String resPSO = (String)p.get("msDS-ResultantPSO");
            ArrayList pso = null;
            if (resPSO != null) {
               pso = new ArrayList();
               pso.add(resPSO);
            }

            String pwdLSStr = (String)p.get("pwdLastSet");
            Long pwdLastSet = !pwdLSStr.equals("0") ? PasswordAgeUtil.getNoOfDays(Long.parseLong(pwdLSStr)) : 0L;
            long maxPwdDays = CustomPolicyUtil.getMaxPwdAge(pso, domainName) / 86400000L;
            if (maxPwdDays != 0L && pwdLastSet != 0L) {
               days = maxPwdDays - pwdLastSet;
            }

            logger.log(Level.INFO, "pwdLastSet = " + pwdLastSet + ". maxPwdDays = " + maxPwdDays + ". Soon-to-Expire in  = " + days);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in getPwdExpireDays", (Throwable)var10);
      }

      return days;
   }

   public static Boolean isUserPwdNeverExpire(String domainName, String loginName) {
      Boolean isPwdNevExp = false;

      try {
         String sid = getSID(domainName, loginName);
         if (sid == null) {
            String errMsg = !ADHandler.CheckServerStatus(domainName, new Long(1L))
               ? "adssp.error.native.domainutil.servers_not_operational"
               : "adssp.reset_unlock.accounts.rp_ua.error_incomplete_data";
            throw new ADSSPException(errMsg);
         } else {
            isPwdNevExp = ADHandler.checkPasswordNeverExpires(domainName, 1L, sid);
            logger.log(Level.INFO, "isUserPwdNeverExpire - isPwdNevExp is :: " + isPwdNevExp);
            return isPwdNevExp;
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in isUserPwdNeverExpire", (Throwable)var5);
         return isPwdNevExp;
      }
   }

   public static Boolean isUserPwdExpired(String domainName, Long loginId, Properties p) {
      Boolean isPwdExpired = false;

      try {
         Long pwdLastSetAD = Long.valueOf((String)p.get("pwdLastSet"));
         logger.log(Level.INFO, "isUserPwdExpired - pwdLastSetAD is :: " + pwdLastSetAD);
         if (pwdLastSetAD.equals(0L)) {
            isPwdExpired = true;
         } else {
            Long currentDCTime = ADHandler.getDcCurrentTime(domainName, loginId);
            logger.log(Level.INFO, "isUserPwdExpired - currentDCTime is :: " + currentDCTime);
            String resultantPSO = (String)p.get("msDS-ResultantPSO");
            if (resultantPSO != null && !"".equalsIgnoreCase(resultantPSO)) {
               Long maxPwdAgeTime = DomainHandler.getPSOProp(domainName, resultantPSO, "MAX_PWD_AGE");
               maxPwdAgeTime = -1L * maxPwdAgeTime;
               logger.log(Level.INFO, "isUserPwdExpired From PSO - currentDCTime :: " + currentDCTime + " maxPwdAgeTime::" + maxPwdAgeTime);
               if (maxPwdAgeTime != Long.MIN_VALUE && pwdLastSetAD + maxPwdAgeTime <= currentDCTime) {
                  isPwdExpired = true;
               }
            } else {
               JSONObject policy = DomainHandler.getPolicies(domainName, 1L);
               Long maxPwdAgeTime = Long.parseLong(policy.optString("maxPwdAge"));
               maxPwdAgeTime = maxPwdAgeTime * 24L * 60L * 60L * 1000L * 10000L;
               logger.log(Level.INFO, "isUserPwdExpired From Default domain policy - currentDCTime :: " + currentDCTime + " maxPwdAgeTime::" + maxPwdAgeTime);
               if (maxPwdAgeTime != 0L && pwdLastSetAD + maxPwdAgeTime <= currentDCTime) {
                  isPwdExpired = true;
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in isUserPwdExpired", (Throwable)var9);
      }

      return isPwdExpired;
   }

   public static boolean getLockoutStatus(String domainName, Long loginId, Properties valuesList) {
      String lockOutTimeS = (String)valuesList.get("lockoutTime");
      Long userLockOutTime = lockOutTimeS != null && !"".equalsIgnoreCase(lockOutTimeS) ? Long.parseLong(lockOutTimeS) : 0L;
      if (userLockOutTime != 0L) {
         Long currentDCTime = ADHandler.getDcCurrentTime(domainName, loginId);
         logger.log(Level.INFO, "getLockoutStatus - currentDCTime is :: " + currentDCTime);
         String resultantPSO = (String)valuesList.get("msDS-ResultantPSO");
         if (resultantPSO != null && !"".equalsIgnoreCase(resultantPSO)) {
            Long psoLockOutDuration = 0L;
            ArrayList psoList = DomainHandler.getPSObjects(domainName);
            if (psoList != null && psoList.size() > 0) {
               for (int ii = 0; ii < psoList.size(); ii++) {
                  Properties po = (Properties)psoList.get(ii);
                  String resultantDomainPSO = (String)po.get("PSO_DIS_NAME");
                  if (resultantDomainPSO.equalsIgnoreCase(resultantPSO)) {
                     String lockOutDurationStr = (String)po.get("LOCK_OUT_DURATION");
                     if (lockOutDurationStr != null) {
                        psoLockOutDuration = Long.parseLong(lockOutDurationStr);
                        psoLockOutDuration = psoLockOutDuration * -1L;
                        break;
                     }
                  }
               }
            }

            logger.log(
               Level.INFO,
               "getLockoutStatus From PSO - currentTime :: "
                  + currentDCTime
                  + " userLockOutTime::"
                  + userLockOutTime
                  + " psoLockOutDuration::"
                  + psoLockOutDuration
            );
            if (psoLockOutDuration == Long.MIN_VALUE || currentDCTime >= userLockOutTime && currentDCTime < userLockOutTime + psoLockOutDuration) {
               return true;
            }
         } else {
            Long domPolicyLockDuration = -1L;
            domPolicyLockDuration = Long.parseLong(DomainHandler.getPolicyProp(domainName, loginId, "lockoutDuration"));
            logger.log(
               Level.INFO,
               "getLockoutStatus From Default domain policy - currentTime :: "
                  + currentDCTime
                  + " userLockOutTime::"
                  + userLockOutTime
                  + " domPolicyLockDuration::"
                  + domPolicyLockDuration
            );
            if (domPolicyLockDuration != -1L
               && (domPolicyLockDuration == 0L || currentDCTime >= userLockOutTime && currentDCTime < userLockOutTime + domPolicyLockDuration)) {
               return true;
            }
         }
      }

      return false;
   }

   public static boolean isUserLockedOut(String domainName, Long loginId, String userDN) throws Exception {
      boolean lockedOut = false;
      ArrayList attributeList = new ArrayList();
      attributeList.add("lockoutTime");
      attributeList.add("msDS-ResultantPSO");
      Properties prop = ADHandler.getObjectProperties(domainName, 1L, userDN, attributeList);
      ArrayList lockoutTimelist = (ArrayList)prop.get("lockoutTime");
      ArrayList psoList = (ArrayList)prop.get("msDS-ResultantPSO");
      Properties userProp = new Properties();
      if (lockoutTimelist != null && lockoutTimelist.size() != 0) {
         userProp.put("lockoutTime", lockoutTimelist.get(0));
         userProp.put("msDS-ResultantPSO", psoList != null && psoList.size() != 0 ? psoList.get(0) : "");
         lockedOut = getLockoutStatus(domainName, 1L, userProp);
      }

      return lockedOut;
   }

   public static Boolean isUserAccountActive(JSONObject requestObject, JSONObject responseObject, Properties p) {
      Boolean ret = true;

      try {
         Long accExpTime = p.get("accountExpires") != null ? Long.parseLong((String)p.get("accountExpires")) : 0L;
         Long uAC = p.get("userAccountControl") != null ? Long.parseLong((String)p.get("userAccountControl")) & 2L : 0L;
         Long pwdLastSet = p.get("pwdLastSet") != null ? Long.parseLong((String)p.get("pwdLastSet")) : 0L;
         Long previousDay = TimeZoneUtil.getDateInMillis(new Date(System.currentTimeMillis()), -1);
         Long curTime = CommonUtil.getFileTimeFromSystemTime(previousDay);
         if (getLockoutStatus(requestObject.optString("DOMAIN_NAME"), 1L, p)) {
            logger.log(Level.INFO, "User account locked out");
            responseObject.put("login_status", "adssp.login.common.error.acc_has_locked");
            ret = false;
         }

         if (accExpTime != 0L && accExpTime != Long.MAX_VALUE && accExpTime <= curTime) {
            logger.log(Level.INFO, "Account Expired - accExpTime : " + accExpTime + " : current time : " + curTime);
            responseObject.put("login_status", "adssp.login.common.error.acc_has_expired");
            ret = false;
         } else if (uAC == 2L) {
            logger.log(Level.INFO, "Account Expired - uAC : " + uAC);
            responseObject.put("login_status", "adssp.login.common.error.acc_has_disabled");
            ret = false;
         } else if (pwdLastSet != 0L && p.get("logonHours") != null && !isUserLogonPermitted(p)) {
            logger.log(Level.INFO, "The user account is restricted");
            responseObject.put("login_status", "adssp.login.common.error.acc_has_restricted");
            ret = false;
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in isUserAccountActive", (Throwable)var9);
      }

      return ret;
   }

   public static boolean isPSSLimitExceeded(String samAccountName, String domain, String auditType, Long policyId) {
      long endtime = 0L;
      long startime = 0L;
      long preventRpUaLimit = 0L;
      int preventRpUaDays = 0;
      int preventRpUa = 0;
      boolean ret = false;

      try {
         Calendar cal = Calendar.getInstance();
         Criteria crit = new Criteria(Column.getColumn("SSPBlocking", "POLICY_ID"), policyId, 0);
         DataObject d = DataAccess.get("SSPBlocking", crit);
         if (!d.isEmpty()) {
            Row r = d.getRow("SSPBlocking");
            preventRpUa = Integer.parseInt(r.get("PREVENT_RU").toString());
            if (auditType.equals("reset") && (preventRpUa & 2) == 2) {
               preventRpUaLimit = Long.parseLong(r.get("PREVENT_RP_LIMIT").toString());
               preventRpUaDays = Integer.parseInt(r.get("PREVENT_RP_DAYS").toString());
            } else if (auditType.equals("unlock") && (preventRpUa & 4) == 4) {
               preventRpUaLimit = Long.parseLong(r.get("PREVENT_UA_LIMIT").toString());
               preventRpUaDays = Integer.parseInt(r.get("PREVENT_UA_DAYS").toString());
            }

            if (preventRpUaLimit > 0L && preventRpUaDays > 0) {
               endtime = cal.getTimeInMillis();
               cal.add(5, -preventRpUaDays + 1);
               cal.set(11, 0);
               cal.set(12, 0);
               cal.set(13, 0);
               cal.set(14, 0);
               startime = cal.getTimeInMillis();
               Long userId = getUserId(samAccountName, domain);
               Map countQueryMap = new HashMap();
               countQueryMap.put("domain", domain);
               countQueryMap.put("startTime", startime);
               countQueryMap.put("endTime", endtime);
               countQueryMap.put("userId", userId);
               new QueryGeneratorFactory();
               AuditQueryGenerator cntObj = QueryGeneratorFactory.getInstance();
               long cnt = cntObj.getResetUnlockCount(countQueryMap, auditType);
               if (cnt >= preventRpUaLimit) {
                  ret = true;
               }
            }
         }
      } catch (Exception var24) {
         logger.log(Level.SEVERE, "Exception in isPSSLimitExceeded", (Throwable)var24);
      }

      return ret;
   }

   public static ArrayList getUsersList(Hashtable queryData) {
      ArrayList list = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQuery sq = getSQForUsersList(queryData);
         RelationalAPI relApi = RelationalAPI.getInstance();
         connection = relApi.getConnection();
         dataSet = relApi.executeQuery(sq, connection);

         while (dataSet.next()) {
            String[] columns = (String[])queryData.get("SELECT_COLUMNS");
            if (columns == null) {
               columns = usersListProp;
            }

            Properties p = new Properties();

            for (String str : columns) {
               String val = dataSet.getString(str);
               if (val == null) {
                  val = "-";
               }

               p.put(str, val);
            }

            list.add(p);
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, "Exception in getUsersList", (Throwable)var16);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return list;
   }

   public static SelectQuery getSQForUsersList(Hashtable queryData) {
      String userTable = DomainUtil.getDomainUserTableName((String)queryData.get("DOMAIN_NAME"));
      SelectQuery sq = new SelectQueryImpl(Table.getTable(userTable));

      try {
         Join join = new Join(Table.getTable(userTable), Table.getTable("StaleAccountUsers"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         sq.addJoin(join);
         Join grpJoin = new Join(
            Table.getTable(userTable), Table.getTable("ADSMGroupMembers"), new String[]{"OBJECT_GUID"}, new String[]{"GROUP_MEMBER_OBJECTGUID"}, 1
         );
         sq.addJoin(grpJoin);
         Criteria criteria = new Criteria(Column.getColumn("StaleAccountUsers", "OBJECT_GUID"), null, 0);
         String searchString = QueryUtil.mickeyCriteriaEscape((String)queryData.get("SEARCH_STRING"));
         Boolean isColumnWiseSearchString = (Boolean)queryData.get("IS_COLUMN_SEARCH");
         if (searchString != null && !"".equals(searchString)) {
            if (isColumnWiseSearchString != null && isColumnWiseSearchString) {
               JSONObject searchData = new JSONObject((String)queryData.get("SEARCH_STRING"));
               String[] searchColumns = queryData.get("SEARCH_COLUMNS") == null ? new String[]{"SAM_ACCOUNT_NAME"} : (String[])queryData.get("SEARCH_COLUMNS");
               Criteria searchCrit = null;

               for (String columnName : searchColumns) {
                  if (searchData.has(columnName) && searchData.optString(columnName).length() > 0) {
                     Criteria crit = new Criteria(
                        Column.getColumn(userTable, columnName), QueryUtil.mickeyCriteriaEscape(searchData.optString(columnName)), 12, false
                     );
                     searchCrit = searchCrit == null ? crit : searchCrit.and(crit);
                  }
               }

               criteria = criteria.and(searchCrit);
            } else {
               String[] searchColumns = queryData.get("SEARCH_COLUMNS") == null ? new String[]{"SAM_ACCOUNT_NAME"} : (String[])queryData.get("SEARCH_COLUMNS");
               Criteria searchCrit = null;

               for (String columnNamex : searchColumns) {
                  Criteria crit = new Criteria(Column.getColumn(userTable, columnNamex), searchString, 12, false);
                  searchCrit = searchCrit == null ? crit : searchCrit.or(crit);
               }

               criteria = criteria.and(searchCrit);
            }
         }

         ArrayList ouList = (ArrayList)queryData.get("OU_LIST");
         Set<String> ouDNSet = new HashSet<>();
         if (ouList != null && !ouList.isEmpty()) {
            ouDNSet.addAll(ouList);
         }

         Criteria containerCrit = null;
         ArrayList ouGuidList = (ArrayList)queryData.get("OU_GUID_LIST");
         if (ouGuidList != null && !ouGuidList.isEmpty()) {
            Criteria ouGuidCrit = new Criteria(Column.getColumn("ADSMOUDetails", "OBJECT_GUID"), ouGuidList.toArray(), 8, false);
            DataObject ouObj = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("ADSMOUDetails", ouGuidCrit);
            if (!ouObj.isEmpty()) {
               Iterator ouItr = ouObj.getRows("ADSMOUDetails");

               while (ouItr.hasNext()) {
                  Row ouRow = (Row)ouItr.next();
                  ouDNSet.add((String)ouRow.get("DISTINGUISHED_NAME"));
               }
            }
         }

         if (ouDNSet != null && !ouDNSet.isEmpty()) {
            ouList = OUUtil.getParentOUs(new ArrayList<>(ouDNSet));
            Criteria ouCrit = null;

            for (int i = 0; i < ouList.size(); i++) {
               String ouDN = (String)ouList.get(i);
               Criteria crite = new Criteria(Column.getColumn(userTable, "DN_STRING"), QueryUtil.mickeyCriteriaEscape(ouDN), 11, false);
               ouCrit = ouCrit == null ? crite : ouCrit.or(crite);
            }

            containerCrit = ouCrit;
         }

         String groupTable = DomainUtil.getDomainGroupTableName((String)queryData.get("DOMAIN_NAME"));
         ArrayList grpList = (ArrayList)queryData.get("GROUP_GUID_LIST");
         if (grpList != null && !grpList.isEmpty()) {
            DataObject obj = DataAccess.get(groupTable, new Criteria(Column.getColumn(groupTable, "OBJECT_GUID"), grpList.toArray(), 8, false));
            grpList = new ArrayList();
            if (!obj.isEmpty()) {
               Iterator it = obj.getRows(groupTable);

               while (it.hasNext()) {
                  Row r = (Row)it.next();
                  grpList.add(r.get("OBJECT_GUID"));
               }
            }
         }

         if (grpList != null && !grpList.isEmpty()) {
            Criteria grpCrit = new Criteria(Column.getColumn("ADSMGroupMembers", "OBJECT_GUID"), grpList.toArray(), 8, false);
            containerCrit = containerCrit == null ? grpCrit : containerCrit.or(grpCrit);
            Criteria grpTableCrit = new Criteria(Column.getColumn("ADSMGroupGeneralDetails", "OBJECT_GUID"), grpList.toArray(), 8, false);
            grpTableCrit = grpTableCrit.and(
               new Criteria(Column.getColumn("ADSMGroupGeneralDetails", "DOMAIN_NAME"), (String)queryData.get("DOMAIN_NAME"), 0, false)
            );
            containerCrit = containerCrit == null ? grpTableCrit : containerCrit.or(grpTableCrit);
            Column col = Column.createFunction(
               "REVERSE",
               new Object[]{
                  Column.createFunction(
                     "SUBSTRING",
                     new Object[]{
                        Column.createFunction("REVERSE", new Object[]{Column.getColumn("ADSMGroupGeneralDetails", "SID_STRING")}),
                        0,
                        Column.createFunction(
                           "CHARINDEX",
                           new Object[]{"-", Column.createFunction("REVERSE", new Object[]{Column.getColumn("ADSMGroupGeneralDetails", "SID_STRING")})}
                        )
                     }
                  )
               }
            );
            col.setType(-15);
            Join grpTableJoin = new Join(
               Table.getTable(userTable), Table.getTable("ADSMGroupGeneralDetails"), new Criteria(Column.getColumn(userTable, "PRIMARY_GROUP_ID"), col, 0), 1
            );
            sq.addJoin(grpTableJoin);
         }

         criteria = criteria.and(containerCrit);
         sq.setCriteria(criteria);
         if (queryData.get("IS_COUNT_QUERY") != null && (Boolean)queryData.get("IS_COUNT_QUERY")) {
            sq.addSelectColumn(Column.getColumn(userTable, "SAM_ACCOUNT_NAME").distinct().count());
            return sq;
         }

         if (queryData.get("DISTINCT_COLUMN") != null) {
            String colName = queryData.get("DISTINCT_COLUMN").toString();
            sq.addSelectColumn(Column.getColumn(userTable, colName, colName));
            sq.setDistinct(true);
         } else {
            if (!sq.getSelectColumns().contains(Column.getColumn(userTable, "SAM_ACCOUNT_NAME"))) {
               sq.addSelectColumn(Column.getColumn(userTable, "SAM_ACCOUNT_NAME"));
            }

            sq.setDistinct(true);
         }

         String[] columns = (String[])queryData.get("SELECT_COLUMNS");
         if (columns == null) {
            columns = usersListProp;
         }

         for (int i = 0; i < columns.length; i++) {
            if (!sq.getSelectColumns().contains(Column.getColumn(userTable, columns[i]))) {
               sq.addSelectColumn(Column.getColumn(userTable, columns[i]));
            }
         }

         String sortColumnName = (String)queryData.get("SORT_COLUMN");
         Boolean ascending = (Boolean)queryData.get("ASCENDING");
         if (sortColumnName == null) {
            sortColumnName = "SAM_ACCOUNT_NAME";
         }

         if (ascending == null) {
            ascending = true;
         }

         sq.addSortColumn(new SortColumn(userTable, sortColumnName, ascending));
         int startIndex = queryData.get("START_INDEX") != null ? (Integer)queryData.get("START_INDEX") : -1;
         int numOfObjects = queryData.get("NUM_OF_OBJECTS") != null ? (Integer)queryData.get("NUM_OF_OBJECTS") : 0;
         if (startIndex != -1) {
            sq.setRange(new Range(startIndex, numOfObjects));
         }
      } catch (Exception var19) {
         logger.log(Level.SEVERE, "Exception in getSQForUsersList", (Throwable)var19);
      }

      return sq;
   }

   public static ArrayList<Hashtable> getAttributeDetailsForActionIds(ArrayList<Long> actionList) {
      ArrayList<Hashtable> attrList = new ArrayList<>();

      try {
         for (Long actionId : actionList) {
            Criteria criteria = new Criteria(new Column(ATTRIB_TABLE, "MODIFY_ID"), actionId, 0);
            DataObject dataObject = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get(ATTRIB_TABLE, criteria);
            Iterator iterator = dataObject.getRows(ATTRIB_TABLE, criteria);

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               Hashtable attributesdetailsTable = new Hashtable();

               for (String string : UserMgmtUtil.attributeProp) {
                  Object object = row.get(string);
                  if (object != null) {
                     attributesdetailsTable.put(string, object);
                  }
               }

               attrList.add(attributesdetailsTable);
            }
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, "Exception in getAttributeDetailsForActionIds", (Throwable)var14);
      }

      return attrList;
   }

   public static Integer getUsersCount(Hashtable queryData) {
      Integer count = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String userTable = DomainUtil.getDomainUserTableName((String)queryData.get("DOMAIN_NAME"));
         queryData.put("IS_COUNT_QUERY", true);
         SelectQuery sq = getSQForUsersList(queryData);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            count = (Integer)dataSet.getValue(1);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in getUsersCount", (Throwable)var10);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return count;
   }

   public static Integer getUsersCount(SelectQuery sq) {
      Integer count = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            count = (Integer)dataSet.getValue(1);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getUsersCount", (Throwable)var8);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return count;
   }

   public static ArrayList getDirectReports(String domainName, String[] props, String managerDN, ArrayList<String> domainVsOus, Long hideDisabledUsers) throws Exception {
      List list = new ArrayList();

      try {
         String searchString = "(&(objectcategory=person)(objectClass=user)";
         if (hideDisabledUsers.equals(1L)) {
            searchString = searchString + "(!(userAccountControl:1.2.840.113556.1.4.803:=2))";
         }

         searchString = searchString + "(!(sAMAccountType=805306370))(manager=" + StringUtil.ldapEscape(managerDN) + "))";
         if (domainVsOus != null) {
            for (String domainVsOu : domainVsOus) {
               list.addAll(executeADQuery(domainName, props, searchString, domainVsOu));
            }
         } else {
            list = executeADQuery(domainName, props, searchString);
         }
      } catch (Exception var9) {
         if (var9 instanceof com.manageengine.adssp.server.exception.NativeException) {
            logger.log(Level.INFO, "some user data will be missing due to dc problems");
         }

         logger.log(Level.SEVERE, "Exception in getDirectReports", (Throwable)var9);
      }

      return (ArrayList)list;
   }

   public static ArrayList executeADQuery(String domainName, String[] props, String searchQuery) throws Exception {
      return executeADQuery(domainName, props, searchQuery, DomainHandler.getDefaultNamingContext(domainName), false);
   }

   public static ArrayList executeADQuery(String domainName, String[] props, String searchQuery, String ouDN) throws Exception {
      return executeADQuery(domainName, props, searchQuery, ouDN, false);
   }

   public static ArrayList executeADQuery(String domainName, String[] props, String searchQuery, String ouDN, Boolean isContact) throws Exception {
      ArrayList list = new ArrayList();

      try {
         ArrayList attributeList = new ArrayList();

         for (int i = 0; i < props.length; i++) {
            attributeList.add(props[i]);
         }

         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, 1L);

         try {
            list = ADHandler.getObjectsWithOutListener(domainDetails, ouDN, attributeList, searchQuery);
         } catch (com.manageengine.adssp.server.exception.NativeException var9) {
            logger.log(Level.SEVERE, "Exception in executeADQuery", (Throwable)var9);
            throw var9;
         } catch (NativeException var10) {
            logger.log(Level.SEVERE, "Exception in executeADQuery", (Throwable)var10);
            throw new com.manageengine.adssp.server.exception.NativeException(
               var10.getExceptionSeverity(), var10.getExceptionCode(), var10.getExceptionMsg(), var10.getExceptionKey()
            );
         } catch (Exception var11) {
            logger.log(Level.SEVERE, "Exception in executeADQuery", (Throwable)var11);
         }
      } catch (Exception var12) {
         if (var12 instanceof com.manageengine.adssp.server.exception.NativeException) {
            throw var12;
         }

         logger.log(Level.SEVERE, "Exception in executeADQuery", (Throwable)var12);
      }

      return isContact ? list : removeRestrictedUsers(list, domainName);
   }

   public static ArrayList removeRestrictedUsers(ArrayList list, String domainName) {
      try {
         String sidTableName = DomainUtil.getDomainUserTableName(domainName);
         String[] staleUsers = EnrollUtil.getStaleUsers(sidTableName);
         ArrayList staleUsersList = new ArrayList<>(Arrays.asList(staleUsers));

         for (int i = 0; i < list.size(); i++) {
            String guid = (String)((ArrayList)((Properties)list.get(i)).get("objectGUID")).get(0);
            if (staleUsersList.contains(guid)) {
               list.remove(i);
               i--;
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in removeRestrictedUsers", (Throwable)var7);
      }

      return list;
   }

   public static ArrayList getManagers(String domainName, String[] props, String ouDN, Long hideDisabledUsers) throws Exception {
      ArrayList list = new ArrayList();

      try {
         String searchString = "(&(objectcategory=person)(objectClass=user)";
         if (hideDisabledUsers.equals(1L)) {
            searchString = searchString + "(!(userAccountControl:1.2.840.113556.1.4.803:=2))";
         }

         searchString = searchString + "(!(sAMAccountType=805306370))(directReports=*))";
         list = ouDN == null ? executeADQuery(domainName, props, searchString) : executeADQuery(domainName, props, searchString, ouDN);
      } catch (Exception var6) {
         if (var6 instanceof com.manageengine.adssp.server.exception.NativeException) {
            throw var6;
         }

         logger.log(Level.SEVERE, "Exception in getManagers", (Throwable)var6);
      }

      return list;
   }

   public static ArrayList getUnManagedUsers(String domainName, String[] props, Boolean managerAlone, String ouDN, Long hideDisabledUsers) throws Exception {
      ArrayList list = new ArrayList();

      try {
         String searchString = "(&(objectcategory=person)(objectClass=user)";
         if (hideDisabledUsers.equals(1L)) {
            searchString = searchString + "(!(userAccountControl:1.2.840.113556.1.4.803:=2))";
         }

         searchString = searchString + "(!(sAMAccountType=805306370))(!manager=*)(" + (managerAlone ? "" : "!") + "directReports=*))";
         list = ouDN == null ? executeADQuery(domainName, props, searchString) : executeADQuery(domainName, props, searchString, ouDN);
      } catch (Exception var7) {
         if (var7 instanceof com.manageengine.adssp.server.exception.NativeException) {
            throw var7;
         }

         logger.log(Level.SEVERE, "Exception in getUnManagedUsers", (Throwable)var7);
      }

      return list;
   }

   public static Properties getUserAttValues(String domainName, String[] props, String searchString) throws Exception {
      return getUserAttValues(domainName, props, searchString, null);
   }

   public static Properties getUserAttValues(String domainName, String[] props, String searchString, ArrayList<String> domainVsOus) throws Exception {
      logger.fine("Entering method: getUserAttValues(domainName, props, searchString, domainVsOus)");
      Properties ret = new Properties();

      try {
         searchString = "(&(objectcategory=person)(objectClass=user)" + searchString + ")";
         List list = new ArrayList();
         if (domainVsOus != null) {
            for (String domainVsOu : domainVsOus) {
               list.addAll(executeADQuery(domainName, props, searchString, domainVsOu));
            }
         } else {
            list = executeADQuery(domainName, props, searchString);
         }

         if (list.size() > 0) {
            Properties p = (Properties)list.get(0);

            for (int i = 0; i < props.length; i++) {
               ArrayList values = (ArrayList)p.get(props[i]);
               if (values != null && values.size() > 0) {
                  ret.put(props[i], values);
               }
            }
         }
      } catch (Exception var12) {
         if (var12 instanceof com.manageengine.adssp.server.exception.NativeException) {
            throw var12;
         }

         logger.log(Level.SEVERE, "Exception in getUserAttValues", (Throwable)var12);
      } finally {
         logger.fine("Exiting method: getUserAttValues(domainName, props, searchString, domainVsOus)");
      }

      return ret;
   }

   public static Properties getUserObjectDetails(String userDN, String domainName, ArrayList attributes) {
      logger.fine("Entering method: getUserObjectDetails(userDN, domainName, attributes)");
      Properties userProps = new Properties();

      try {
         Properties domainProperties = DomainHandler.getConfiguredValues(domainName, 1L);
         String rootDomainDN = (String)domainProperties.get("ROOT_DOMAIN_NAMING_CONTEXT");

         for (Object domainProps : DomainHandler.getForestDomains(rootDomainDN, 1L)) {
            Properties dProps = (Properties)domainProps;
            String domName = (String)dProps.get("DOMAIN_NAME");
            Properties domProperties = DomainHandler.getConfiguredValues(domName, 1L);
            userProps = getObjValList(userDN, domProperties, attributes, "distinguishedName");
            if (userProps.size() > 0) {
               userProps.put("domainName", domName);
               break;
            }
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in getUserObjectDetails", (Throwable)var15);
      } finally {
         logger.fine("Exiting method: getUserObjectDetails(userDN, domainName, attributes)");
      }

      return userProps;
   }

   public static Long getLoginId(String userName, String domainName) {
      Long loginId = null;

      try {
         DataObject accountDO = ADAuthHandler.getAccountDO(userName, domainName, "System");
         if (accountDO != null && !accountDO.isEmpty()) {
            loginId = (Long)accountDO.getFirstRow("AaaLogin").get("LOGIN_ID");
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in getLoginId", (Throwable)var4);
      }

      return loginId;
   }

   public static ArrayList getContactsWithManagers(String domainName, String ouDN) throws Exception {
      ArrayList list = new ArrayList();

      try {
         String searchString = "(&(objectcategory=person)(objectClass=contact)(manager=*))";
         String[] props = new String[]{"distinguishedName"};
         list = ouDN == null
            ? executeADQuery(domainName, props, searchString, DomainHandler.getDefaultNamingContext(domainName), true)
            : executeADQuery(domainName, props, searchString, ouDN, true);
      } catch (Exception var5) {
         if (var5 instanceof com.manageengine.adssp.server.exception.NativeException) {
            throw var5;
         }

         logger.log(Level.SEVERE, "Exception in getContactsWithManagers", (Throwable)var5);
      }

      return list;
   }

   public static ArrayList getDisabledUsers(String domainName) throws Exception {
      ArrayList list = new ArrayList();

      try {
         String searchString = "(|(&(objectCategory=person)(objectClass=user)(userAccountControl:1.2.840.113556.1.4.803:=2))(&(objectCategory=Computer)(userAccountControl:1.2.840.113556.1.4.803:=2)))";
         String[] props = new String[]{"distinguishedName"};
         list = executeADQuery(domainName, props, searchString, DomainHandler.getDefaultNamingContext(domainName), true);
      } catch (Exception var4) {
         if (var4 instanceof com.manageengine.adssp.server.exception.NativeException) {
            throw var4;
         }

         logger.log(Level.SEVERE, "Exception in getDisabledUsers", (Throwable)var4);
      }

      return list;
   }

   public static boolean isUserDisclaimerAccepted(Long loginId) {
      boolean isUserDisclaimerAccepted = false;

      try {
         Criteria crit = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         DataObject o = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("ADMPUsersPersonal", crit);
         if (!o.isEmpty()) {
            Row r = o.getFirstRow("ADMPUsersPersonal");
            isUserDisclaimerAccepted = (Boolean)r.get("IS_DISCLAIMER_ACCEPTED");
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in isUserDisclaimerAccepted", (Throwable)var5);
      }

      return isUserDisclaimerAccepted;
   }

   public static void updateUserDislaimerStatus(Long loginId, boolean isDisclaimerAccepted) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         DataObject o = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("ADMPUsersPersonal", crit);
         if (!o.isEmpty()) {
            Row r = o.getRow("ADMPUsersPersonal");
            r.set("IS_DISCLAIMER_ACCEPTED", isDisclaimerAccepted);
            o.updateRow(r);
         }

         com.manageengine.ads.fw.util.CommonUtil.getPersistenceLite().update(o);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in updateUserDislaimerStatus", (Throwable)var5);
      }
   }

   public static String getManagerMailId(String objectGUID, String domainName) {
      try {
         String managerDN = getManagerDN(objectGUID, domainName);
         if (managerDN != null) {
            String[] attrs = new String[]{"mail"};
            Properties managerProps = getUserObjectDetails(managerDN, domainName, new ArrayList<>(Arrays.asList(attrs)));
            List managerList = (ArrayList)managerProps.get("mail");
            if (managerList != null) {
               return (String)managerList.get(0);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getManagerMailId", (Throwable)var6);
      }

      return null;
   }

   public static ArrayList getManagerMailIds(String objectGUID, String domainName, boolean considerSecondaryMails) {
      ArrayList mailIds = new ArrayList();

      try {
         String managerDN = getManagerDN(objectGUID, domainName);
         if (managerDN != null) {
            ArrayList mailAttributes = SecondaryAttributesHandler.getAttributes(domainName, "MAIL");
            Properties managerProps = getUserObjectDetails(managerDN, domainName, mailAttributes);

            for (int i = 0; i < mailAttributes.size(); i++) {
               String attributeKey = (String)mailAttributes.get(i);
               ArrayList attributeValue = (ArrayList)managerProps.get(attributeKey);
               if (attributeValue != null) {
                  for (int j = 0; j < attributeValue.size(); j++) {
                     String value = (String)attributeValue.get(j);
                     if (StringUtil.isValidEmailID(value) && !mailIds.contains(value)) {
                        mailIds.add(value);
                     } else if (!StringUtil.isValidEmailID(value)) {
                        logger.log(Level.INFO, "Getting Invalid Mail Address for the manager in the attribute: " + attributeKey);
                     }
                  }
               }
            }

            if (!considerSecondaryMails && !mailIds.isEmpty()) {
               return new ArrayList<>(Arrays.asList(mailIds.get(0)));
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in getManagerData", (Throwable)var12);
      }

      return mailIds;
   }

   public static String getManagerDN(String objectGUID, String domainName) {
      try {
         String[] attrs = new String[]{"manager", "objectGUID"};
         Properties managerProps = getObjectDetails(objectGUID, domainName, new ArrayList<>(Arrays.asList(attrs)), true);
         List managerList = (ArrayList)managerProps.get("manager");
         if (managerList != null) {
            return (String)managerList.get(0);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in getManagerDN", (Throwable)var5);
      }

      return null;
   }

   public static JSONObject getManagerData(String objectGUID, String domainName, String photoAttrib, String contextPath) {
      JSONObject managerData = new JSONObject();

      try {
         String managerDN = getManagerDN(objectGUID, domainName);
         setManagerData(managerData, managerDN, domainName, photoAttrib, contextPath);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getManagerData", (Throwable)var6);
      }

      return managerData;
   }

   public static void setManagerData(JSONObject managerData, String managerDN, String domainName, String photoAttrib, String contextPath) {
      try {
         String[] attrs = new String[]{"title", "department", "displayName", "company", "objectGUID", "distinguishedName", "domainName"};
         String managerName = StringUtil.getCNFromDN(managerDN);
         Properties managerProps = getUserObjectDetails(managerDN, domainName, new ArrayList<>(Arrays.asList(attrs)));
         List guidList = (ArrayList)managerProps.get("objectGUID");
         if (guidList != null && !guidList.isEmpty()) {
            String objGUID = (String)guidList.get(0);
            if (photoAttrib != null) {
               PhotoUploadHandler.createPhoto(objGUID, managerDN, (String)managerProps.get("domainName"), 1L, photoAttrib);
            }

            String managerTitle = "-";
            if (managerProps.get("title") != null) {
               managerTitle = (String)((ArrayList)managerProps.get("title")).get(0);
            }

            managerData.put("MANAGER_TITLE", managerTitle);
            managerData.put("MANAGER_DOMAIN", managerProps.get("domainName"));
            boolean isPhotoExists = new File("../webapps/adssp/temp/profilephotos/" + objGUID + ".jpeg").exists();
            if (isPhotoExists) {
               managerData.put(
                  "MANAGER_PHOTO",
                  contextPath
                     + "../webapps/adssp/temp/profilephotos/".replace("../webapps/adssp", "")
                     + objGUID
                     + ".jpeg"
                     + "?cT="
                     + System.currentTimeMillis()
               );
            }
         }

         if (!managerData.has("MANAGER_PHOTO")) {
            managerData.put("MANAGER_PHOTO", contextPath + "/webclient/images/default-user-photo.png?cT=" + System.currentTimeMillis());
         }

         managerData.put("MANAGER_NAME", managerName);
         managerData.put("MANAGER_DN", managerDN);
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "Exception in setManagerData", (Throwable)var12);
      }
   }

   public static Boolean isUserRestrictedFromDn(String dnString, String domainName) {
      try {
         String objGuid = getReqUserAttributeWithDn(dnString, domainName, "OBJECT_GUID");
         String sidTableName = DomainUtil.getDomainUserTableName(domainName);
         String[] staleUsers = EnrollUtil.getStaleUsers(sidTableName);
         ArrayList staleUsersList = new ArrayList<>(Arrays.asList(staleUsers));
         if (staleUsersList.contains(objGuid)) {
            return true;
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in isUserRestrictedFromDn", (Throwable)var6);
      }

      return false;
   }

   public static Boolean isRTLEnabled(HttpServletRequest request) {
      Long loginId = (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID");
      return isRTLEnabled(request, loginId);
   }

   public static Boolean isRTLEnabled(HttpServletRequest request, Long loginId) {
      Boolean value = false;

      try {
         Long localeId = ResourceBundleMgr.getInstance().getClientLocaleId(loginId);
         if (loginId == null) {
            if (request.getSession().getAttribute("USER_LOCALE") != null) {
               localeId = ResourceBundleMgr.getInstance().getLocaleId(request.getSession().getAttribute("USER_LOCALE").toString());
            } else {
               localeId = ResourceBundleMgr.getInstance().getLocaleId(ResourceBundleMgr.getInstance().getUserLocale(request).toString());
            }

            if (localeId == null) {
               localeId = ResourceBundleMgr.getInstance().getLocaleId(ResourceBundleMgr.getInstance().getUserLocale(request).toString());
            }
         }

         Criteria crit = null;
         if (localeId != 0L && localeId != -1L) {
            crit = new Criteria(new Column("LocaleDetails", "LOCALE_ID"), localeId, 0);
         } else {
            String defaultBrowserLanguage = request.getLocale().toString();
            crit = new Criteria(new Column("LocaleDetails", "LOCALE_LANGUAGE"), defaultBrowserLanguage, 0);
            crit = crit.and(new Criteria(new Column("LocaleDetails", "LOCALE_ID"), 0, 1));
         }

         DataObject dObj = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("LocaleDetails", crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("LocaleDetails");
            String direction = (String)r.get("DIRECTION");
            if (direction.equalsIgnoreCase("rtl")) {
               value = true;
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in isRTLEnabled", (Throwable)var8);
      }

      return value;
   }

   public static JSONObject getUserDetailsFromLoginId(Long loginId, String[] columnNames, JSONObject userProps) {
      try {
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         DataObject dataObj = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", c);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getFirstRow("AaaLogin");
            int len = columnNames.length;

            while (len-- > 0) {
               userProps.put(columnNames[len], (String)r.get(columnNames[len]));
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getUserDetailsFromLoginId", (Throwable)var7);
      }

      return userProps;
   }

   public static String getSamAccountNameByLoginId(Long loginId) {
      String samAccountName = "";

      try {
         JSONObject userProps = new JSONObject();
         userProps = getUserDetailsFromLoginId(loginId, new String[]{"NAME"}, userProps);
         samAccountName = (String)userProps.get("NAME");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception in getSamAccountNameByLoginId", (Throwable)var3);
      }

      return samAccountName;
   }

   public static Long getLoginId(HttpServletRequest request) {
      Long loginId = (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID");
      if (loginId == null) {
         try {
            String domainName = request.getParameter("domainName");
            String userName = request.getParameter("userName");
            JSONObject userProps = getUserAccountDetails(userName, domainName);
            if (userProps.has("LOGIN_ID")) {
               loginId = (Long)userProps.get("LOGIN_ID");
            }
         } catch (Exception var5) {
            logger.log(Level.SEVERE, "Exception in getLoginId", (Throwable)var5);
         }
      }

      return loginId;
   }

   public static void resetUserDisclaimerStatus(String[] usersToReset, String domainName) {
      try {
         Criteria crt = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0);
         crt = crt.and(new Criteria(Column.getColumn("AaaLogin", "NAME"), usersToReset, 8));
         crt = crt.and(new Criteria(Column.getColumn("ADMPUsersPersonal", "IS_DISCLAIMER_ACCEPTED"), true, 0));
         Join join = new Join(new Table("AaaLogin"), new Table("ADMPUsersPersonal"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
         SelectQuery selectQuery = new SelectQueryImpl(new Table("AaaLogin"));
         selectQuery.addSelectColumn(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"));
         selectQuery.setCriteria(crt);
         selectQuery.addJoin(join);
         DataObject o = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
         Iterator It = o.getRows("ADMPUsersPersonal");

         while (It.hasNext()) {
            Row row = (Row)It.next();
            row.set("IS_DISCLAIMER_ACCEPTED", false);
            o.updateRow(row);
         }

         com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).update(o);
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in resetUserDisclaimerStatus", (Throwable)var8);
      }
   }

   public static ArrayList getUserSecondaryMailIds(String samAccName, String domainName) {
      ArrayList secMailIds = new ArrayList();

      try {
         Long loginId = ADMPUserHandler.getLoginId(samAccName, domainName);
         if (loginId != null) {
            Hashtable secondaryMailHash = com.adventnet.sym.adsm.common.server.util.UserUtil.getUserPersonal(loginId, new String[]{"EMAIL_ADDRESSES"});
            String allSecMails = (String)secondaryMailHash.get("EMAIL_ADDRESSES");
            String[] mails = allSecMails != null ? allSecMails.split(",") : new String[0];

            for (int i = 0; i < mails.length && mails[i] != ""; i++) {
               secMailIds.add(mails[i]);
            }
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getUserSecondaryMailIds", (Throwable)var8);
      }

      return secMailIds;
   }

   public static JSONObject getUserDetails(String loginName, String domainName) throws Exception {
      JSONObject userDetails = new JSONObject();
      if (loginName.contains("@") || loginName.contains("\\")) {
         Hashtable h = getLogonNameFromUPN(loginName);
         loginName = (String)h.get("userName");
         domainName = (String)h.get("domainName");
         if (loginName.contains("@")) {
            int atIndex = loginName.indexOf("@");
            domainName = loginName.substring(atIndex + 1);
            loginName = loginName.substring(0, atIndex);
         }
      }

      JSONObject domainDetails = DomainHandler.getDomainDetails(domainName);
      String domain = domainDetails.has("DOMAIN_NAME") ? domainDetails.getString("DOMAIN_NAME") : "";
      DataObject accountDO = ADAuthHandler.getAccountDO(loginName, domain, "system");
      LicenseManager licenseMgr = LicenseManager.getInstance();
      boolean isMFAModLicensed = licenseMgr.isModuleLicensed("ENDPOINT_MFA");
      if (!accountDO.isEmpty() && isMFAModLicensed) {
         Row row = accountDO.getRow("AaaLogin");
         userDetails.put("LOGIN_ID", (Long)row.get("LOGIN_ID"));
         userDetails.put("LOGIN_NAME", loginName);
         userDetails.put("DOMAIN_NAME", domain);
         return userDetails;
      } else {
         return null;
      }
   }

   public static JSONObject getComputerObjectDetails(String computerName, String domainName, String[] props) {
      JSONObject computerObjectDetails = new JSONObject();
      String searchString = "(&(objectClass=computer)(objectCategory=computer)(samAccountName=" + StringUtil.ldapEscape(computerName) + "$))";

      try {
         ArrayList list = executeADQuery(domainName, props, searchString);
         if (list.size() > 0) {
            Properties p = (Properties)list.get(0);

            for (int i = 0; i < props.length; i++) {
               ArrayList values = (ArrayList)p.get(props[i]);
               if (values != null && values.size() > 0) {
                  computerObjectDetails.put(props[i], (String)values.get(0));
               } else {
                  computerObjectDetails.put(props[i], "");
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getComputerObjectDetails : " + var9.getMessage());
      }

      return computerObjectDetails;
   }

   public static Long[] getLoginIds(String[] users, String domainName) {
      Long[] loginIds = new Long[users.length];
      int index = 0;

      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), users, 8);
         crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
         DataObject o = com.manageengine.ads.fw.util.CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", crit);

         for (Iterator it = o.getRows("AaaLogin"); it.hasNext(); index++) {
            Row r = (Row)it.next();
            loginIds[index] = (Long)r.get("LOGIN_ID");
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getLoginIds : " + var8.getMessage());
      }

      return loginIds;
   }

   public static ArrayList getUserSecondaryMobileNos(String samAccName, String domainName) {
      ArrayList mobileNList = new ArrayList();
      Long loginId = ADMPUserHandler.getLoginId(samAccName, domainName);
      JSONArray secMobileNos = getMailMobileData(loginId, "MOBILE", false);

      for (int index = 0; index < secMobileNos.length(); index++) {
         JSONObject contactDetail = (JSONObject)secMobileNos.get(index);
         mobileNList.add(contactDetail.opt("REGISTERED_CONTACT_VALUE"));
      }

      return mobileNList;
   }
}
