package com.adventnet.sym.adsm.common.server.util;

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
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.DomainUtil;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.admin.SelfServiceHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPADAuthenticator;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.reports.UserAccountControl;
import com.adventnet.sym.adsm.common.server.reports.enrollment.EnrollUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.adssp.server.reports.querygenerator.AuditQueryGenerator;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.security.auth.login.LoginException;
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
         } catch (NativeException var9) {
            var9.printStackTrace();
         } catch (Exception var10) {
            var10.printStackTrace();
         }

         if (list != null && list.size() > 0) {
            Properties props = (Properties)list.get(0);
            ArrayList sidList = (ArrayList)props.get("objectSID");
            sid = (String)sidList.get(0);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return sid;
   }

   public static Row getSIDRow(String domainName, String logonName) {
      Row r = null;

      try {
         String tableName = CommonUtil.getDomainUserTableName(domainName);
         Criteria c = new Criteria(Column.getColumn(tableName, "SAM_ACCOUNT_NAME"), logonName, 0);
         DataObject obj1 = CommonUtil.getPersistence().get(tableName, c);
         if (!obj1.isEmpty()) {
            r = obj1.getFirstRow(tableName);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return r;
   }

   public static boolean isUserExistInDomain(String loginName, String domainName) {
      boolean usersava = false;

      try {
         Properties properties = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
         ArrayList attrList = new ArrayList();
         attrList.add("name");
         String searchString = "(&(objectClass=user)(objectCategory=person)(samAccountName=" + StringUtil.ldapEscape(loginName) + "))";
         ArrayList list = null;

         try {
            list = getLDAPValues(properties, properties.getProperty("DEFAULT_NAMING_CONTEXT"), attrList, searchString, loginName, false);
         } catch (NativeException var8) {
            var8.printStackTrace();
         } catch (Exception var9) {
            var9.printStackTrace();
         }

         if (list != null && list.size() != 0) {
            usersava = true;
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return usersava;
   }

   public static String getUserDNFrmAD(String domainName, String samAccName) {
      try {
         Properties properties = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
         return getObjectString(samAccName, properties, "distinguishedName").toLowerCase();
      } catch (Exception var3) {
         var3.printStackTrace();
         return null;
      }
   }

   public static Properties getUserData(String domainName, String samAccName) {
      Properties userPro = new Properties();

      try {
         String[] ldapNames = new String[]{"distinguishedName", "objectGUID", "displayName"};
         String[] colNames = new String[]{"DN_STRING", "OBJECT_GUID", "DISPLAY_NAME"};
         String tableName = CommonUtil.getDomainUserTableName(domainName);
         Criteria crit = new Criteria(Column.getColumn(tableName, "SAM_ACCOUNT_NAME"), samAccName, 0, false);
         DataObject obj = CommonUtil.getPersistence().get(tableName, crit);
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
         var10.printStackTrace();
         return userPro;
      }
   }

   public static String getUserDNFrmDB(String domainName, String samAccName) {
      logger.fine("Entering method: getUserDNFrmDB");

      String var7;
      try {
         String tableName = CommonUtil.getDomainUserTableName(domainName);
         Criteria crit = new Criteria(Column.getColumn(tableName, "SAM_ACCOUNT_NAME"), samAccName, 0, false);
         DataObject obj = CommonUtil.getPersistence().get(tableName, crit);
         if (obj.isEmpty()) {
            return getUserDNFrmAD(domainName, samAccName).toLowerCase();
         }

         Row r = obj.getFirstRow(tableName);
         String userDN = (String)r.get("DN_STRING");
         var7 = userDN.toLowerCase();
      } catch (Exception var11) {
         var11.printStackTrace();
         return null;
      } finally {
         logger.fine("Exiting method: getUserDNFrmDB");
      }

      return var7;
   }

   public static Properties getUserProps(DataObject usersDO, String tableName, String samAccName, String[] cols, String[] keys) {
      Properties props = new Properties();

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "SAM_ACCOUNT_NAME"), samAccName, 0, false);
         Row r = usersDO.getRow(tableName, crit);
         if (r != null) {
            for (int i = 0; i < cols.length; i++) {
               String val = String.valueOf(r.get(cols[i]));
               val = val == null ? "" : val;
               props.put(keys[i], val);
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return props;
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
         var6.printStackTrace();
      }

      return string;
   }

   public static Properties getObjValList(String loginName, Properties properties, ArrayList attrList) {
      return getObjValList(loginName, properties, attrList, "samAccountName");
   }

   public static Properties getObjValList(String loginName, Properties properties, ArrayList attrList, String uniqueAttribute) {
      logger.fine("Entering method: getObjValList(loginName, properties, attrList, uniqueAttribute)");
      Properties ret = new Properties();

      try {
         loginName = StringUtil.ldapEscape(loginName);
         String searchString = "(&(objectClass=user)(objectCategory=person)(" + uniqueAttribute + "=" + loginName + "))";
         ArrayList list = null;
         boolean realTime = false;

         try {
            if (properties.get("REAL_TIME") != null && (Boolean)properties.get("REAL_TIME")) {
               realTime = true;
            }

            list = getLDAPValues(properties, properties.getProperty("DEFAULT_NAMING_CONTEXT"), attrList, searchString, loginName, realTime);
         } catch (NativeException var14) {
            var14.printStackTrace();
         } catch (Exception var15) {
            var15.printStackTrace();
         }

         if (list != null && list.size() > 0) {
            ret = (Properties)list.get(0);
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      } finally {
         logger.fine("Exiting method: getObjValList(loginName, properties, attrList, uniqueAttribute)");
      }

      return ret;
   }

   public static String getReqUserAttribute(Long loginId, String columnName) {
      String ret = null;

      try {
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("AaaLogin", c);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("AaaLogin");
            String domainName = (String)r.get("DOMAINNAME");
            String samAccName = (String)r.get("NAME");
            ret = getReqUserAttribute(samAccName, domainName, columnName);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return ret;
   }

   public static String getReqUserAttribute(String samAccName, String domainName, String columnName) {
      String ret = null;

      try {
         String tableName = CommonUtil.getDomainUserTableName(domainName);
         Criteria cr = new Criteria(Column.getColumn(tableName, "SAM_ACCOUNT_NAME"), samAccName, 0);
         DataObject dObj = CommonUtil.getPersistence().get(tableName, cr);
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
         var12.printStackTrace();
      }

      return ret;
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
         ArrayList attributeList = new ArrayList();

         for (int i = 0; i < props.length; i++) {
            attributeList.add(props[i]);
         }

         loginName = StringUtil.ldapEscape(loginName);
         String searchString = "(&(objectClass=user)(objectCategory=person)(" + uniqueAttribute + "=" + loginName + "))";
         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, new Long(1L));
         if (needDN) {
            domainDetails.put("NEED_DN", "true");
         }

         ArrayList list = new ArrayList();

         try {
            list = getLDAPValues(domainDetails, domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"), attributeList, searchString, loginName, realTimeADValue);
         } catch (NativeException var19) {
            var19.printStackTrace();
            String errVal = var19.getExceptionCode();
            ret.put("ERR_CODE", errVal);
            String errMsg = var19.getExceptionMsg();
            ret.put("ERR_MSG", errMsg);
         } catch (Exception var20) {
            var20.printStackTrace();
         }

         if (list.size() > 0) {
            if (list.size() > 1) {
               ret.put("multipleAccountsMatched", true);
            } else {
               ret.put("multipleAccountsMatched", false);
            }

            Properties p = (Properties)list.get(0);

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
      } catch (Exception var21) {
         var21.printStackTrace();
      } finally {
         logger.fine("Exiting method: getUserObjectDetails(loginName, domainName, props, needDN, uniqueAttribute, realTimeADValue)");
      }

      return ret;
   }

   public static Hashtable getLogonNameFromUPN(String userName) {
      return getLogonNameFromUPN(userName, null);
   }

   public static Hashtable getLogonNameFromUPN(String userName, String preferedDomainName) {
      return com.manageengine.adssp.server.util.UserUtil.getLogonNameFromUPN(userName, preferedDomainName);
   }

   public static Hashtable getUserNameAndDomainNameFromDB(String name) {
      logger.fine("Entering method: getUserNameAndDomainNameFromDB");
      Hashtable names = new Hashtable();
      ArrayList joinTableList = new ArrayList();
      SelectQuery sq = new SelectQueryImpl(new Table("ADSMUserGeneralDetails"));
      Criteria criteria = null;
      boolean isOtherLoginAttrEnabled = ADSMPersUtil.getSyMParameter("otherLoginAttributes").equals("true");

      Hashtable var28;
      try {
         if (!isOtherLoginAttrEnabled) {
            criteria = new Criteria(new Column("ADSMUserGeneralDetails", "SAM_ACCOUNT_NAME"), name, 0);
         } else {
            new Hashtable();
            Hashtable<String, JSONArray> e = getLogonCustomAttributeMap();

            for (String tableName : e.keySet()) {
               if (!tableName.equalsIgnoreCase("ADSMUserGeneralDetails") && !joinTableList.contains(tableName)) {
                  Join join = new Join(new Table("ADSMUserGeneralDetails"), new Table(tableName), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
                  sq.addJoin(join);
                  joinTableList.add(tableName);
               }

               JSONArray colDetailsArr = (JSONArray)e.get(tableName);

               for (int i = 0; i < colDetailsArr.length(); i++) {
                  JSONObject colDet = colDetailsArr.getJSONObject(i);
                  String colLdapName = (String)colDet.get("LDAP_NAME");
                  String columnName = (String)colDet.get("COLUMN_NAME");
                  if (criteria == null) {
                     criteria = new Criteria(new Column(tableName, columnName), name, 0);
                  } else {
                     criteria = criteria.or(new Criteria(new Column(tableName, columnName), name, 0));
                  }
               }
            }
         }

         sq.setCriteria(criteria);
         sq.addSelectColumn(Column.getColumn("ADSMUserGeneralDetails", "*"));
         DataObject dobject = CommonUtil.getPersistence().get(sq);
         if (dobject.isEmpty()) {
            return names;
         }

         Iterator it = dobject.getRows("ADSMUserGeneralDetails");
         String prevDomainName = null;
         String prevUserName = null;
         Boolean isSameUser = true;
         Boolean isMultipleRowExist = false;

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String domainName = (String)r.get("DOMAIN_NAME");
            String userName = (String)r.get("SAM_ACCOUNT_NAME");
            if (prevDomainName != null) {
               isMultipleRowExist = true;
               if (!prevDomainName.equalsIgnoreCase(domainName) || !prevUserName.equalsIgnoreCase(userName)) {
                  isSameUser = false;
                  break;
               }
            } else {
               prevDomainName = domainName;
               prevUserName = userName;
            }
         }

         if (!isMultipleRowExist || !isSameUser) {
            names.put("domainName", prevDomainName);
            names.put("userName", prevUserName);
            Properties userProp = new Properties();
            if (isMultipleRowExist) {
               userProp.put("multipleAccountsMatched", true);
            } else {
               userProp.put("multipleAccountsMatched", false);
            }

            names.put("userProp", userProp);
            return names;
         }

         var28 = new Hashtable();
      } catch (Exception var18) {
         var18.printStackTrace();
         return names;
      } finally {
         logger.fine("Exiting method: getUserNameAndDomainNameFromDB");
      }

      return var28;
   }

   public static Properties getUserObjectDetails(String loginName, String domainName, String[] props, Boolean needDN, Boolean checkOtherLoginAttributes) {
      return getUserObjectDetails(loginName, domainName, props, needDN, checkOtherLoginAttributes, Boolean.valueOf(false));
   }

   public static Properties getUserObjectDetails(
      String loginName, String domainName, String[] props, Boolean needDN, Boolean checkOtherLoginAttributes, Boolean updateInDB
   ) {
      logger.fine("Entering method: getUserObjectDetails(loginName, domainName, props, needDN, checkOtherLoginAttributes, updateInDB)");
      Properties ret = new Properties();
      ret.put("multipleAccountsMatched", false);
      int backSlashindex = loginName.indexOf("\\");
      int atIndex = loginName.indexOf("@");
      String loginNameUPN = loginName;
      if (checkOtherLoginAttributes) {
         Boolean isUpnPresent = false;
         ArrayList list = new ArrayList();
         ArrayList ldapAttributes = DomainUtil.getEnabledLoginAttrLDAPList();
         if (ldapAttributes.contains("userPrincipalName")) {
            isUpnPresent = true;
         }

         ArrayList attributeList = new ArrayList(ldapAttributes);

         try {
            for (int i = 0; i < props.length; i++) {
               if (!attributeList.contains(props[i])) {
                  attributeList.add(props[i]);
               }
            }

            if (!attributeList.contains("samAccountName")) {
               attributeList.add("samAccountName");
            }

            Properties domainDetails = DomainHandler.getConfiguredValues(domainName, new Long(1L));
            if (needDN) {
               domainDetails.put("NEED_DN", "true");
            }

            if (ldapAttributes.size() > 0) {
               loginName = StrUtil.ldapEscape(loginName);
               String searchString = StrUtil.constructLDAPQuery("user", ldapAttributes, loginName);

               try {
                  list = getLDAPValues(domainDetails, domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"), attributeList, searchString, null, false);
                  if (list.size() > 0) {
                     ret.put("domainName", domainName);
                  }
               } catch (NativeException var24) {
                  var24.printStackTrace();
                  String errVal = var24.getExceptionCode();
                  ret.put("ERR_CODE", errVal);
                  String errMsg = var24.getExceptionMsg();
                  ret.put("ERR_MSG", errMsg);
               } catch (Exception var25) {
                  var25.printStackTrace();
               }

               if (updateInDB && list.size() > 0) {
                  for (int ix = 0; ix < list.size(); ix++) {
                     updateLoginValueInDB(domainName, (Properties)list.get(ix));
                  }
               }
            }

            if (isUpnPresent && (atIndex != -1 || backSlashindex != -1) && list.size() <= 1) {
               if (list.size() == 1 && StrUtil.getString((Properties)list.get(0), "userPrincipalName").equals(loginName)) {
                  logger.log(Level.INFO, "The loginName is same as the userPrincipalName");
               } else {
                  Hashtable names = getLogonNameFromUPN(loginNameUPN, domainName);
                  if (names.get("userName") != "" && names.get("domainName") != "" && domainName.equalsIgnoreCase((String)names.get("domainName"))) {
                     String loginNameFromUPN = StringUtil.ldapEscape((String)names.get("userName"));
                     String searchString = StrUtil.constructLDAPQuery("user", new ArrayList<>(Arrays.asList("samAccountName")), loginNameFromUPN);
                     new ArrayList();

                     try {
                        ArrayList var41 = getLDAPValues(
                           domainDetails, domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"), attributeList, searchString, loginName, false
                        );
                        if (list.size() == 0 && var41.size() > 0) {
                           ret.put("domainName", domainName);
                        }

                        String samAccNameList = "";
                        if (list.size() == 1) {
                           Properties p = (Properties)list.get(0);
                           ArrayList values = (ArrayList)p.get("samAccountName");
                           samAccNameList = (String)values.get(0);
                        }

                        for (int k = 0; k < var41.size(); k++) {
                           Properties pUPN = (Properties)var41.get(k);
                           ArrayList valuesUPN = (ArrayList)pUPN.get("samAccountName");
                           String samAccNameListUPN = (String)valuesUPN.get(0);
                           if (!samAccNameList.equals(samAccNameListUPN)) {
                              list.add(var41.get(k));
                           }
                        }
                     } catch (NativeException var26) {
                        var26.printStackTrace();
                     } catch (Exception var27) {
                        var27.printStackTrace();
                     }
                  }
               }
            }

            if (list.size() > 1) {
               ret.put("multipleAccountsMatched", true);
               String names = "";

               for (int ix = 0; ix < list.size(); ix++) {
                  Properties p = (Properties)list.get(ix);
                  ArrayList values = (ArrayList)p.get("samAccountName");
                  names = names + (String)values.get(0);
                  if (ix != list.size() - 1) {
                     names = names + ", ";
                  }
               }

               String logg = "Multiple accounts with the names : [ " + names + " ] matched with the entered criteria.";
               logger.log(Level.INFO, logg);
            }

            if (list.size() > 0) {
               Properties p = (Properties)list.get(0);

               for (int ixx = 0; ixx < props.length; ixx++) {
                  ArrayList values = (ArrayList)p.get(props[ixx]);
                  if (values != null && values.size() > 0) {
                     if (needDN) {
                        ret.put(props[ixx], values);
                     } else {
                        ret.put(props[ixx], values.get(0));
                     }
                  }
               }
            }
         } catch (Exception var28) {
            var28.printStackTrace();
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
         if (updateInDB && ret.size() > 0) {
            updateLoginValueInDB(domainName, ret);
         }

         ret.put("multipleAccountsMatched", false);
      }

      logger.fine("Exiting method: getUserObjectDetails(loginName, domainName, props, needDN, checkOtherLoginAttributes, updateInDB)");
      return ret;
   }

   public static Properties getUserObjectDetails(String loginName, String domainName, String[] props) {
      return getUserObjectDetails(loginName, domainName, props, false);
   }

   public static ArrayList getManagers(String domainName, String[] props, String ouDN, Long hideDisabledUsers) {
      ArrayList list = new ArrayList();

      try {
         String searchString = "(&(objectcategory=person)(objectClass=user)";
         if (hideDisabledUsers.equals(1L)) {
            searchString = searchString + "(!(userAccountControl:1.2.840.113556.1.4.803:=2))";
         }

         searchString = searchString + "(!(sAMAccountType=805306370))(directReports=*))";
         list = ouDN == null ? executeADQuery(domainName, props, searchString) : executeADQuery(domainName, props, searchString, ouDN);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return list;
   }

   public static ArrayList getUnManagedUsers(String domainName, String[] props, Boolean managerAlone, String ouDN, Long hideDisabledUsers) {
      ArrayList list = new ArrayList();

      try {
         String searchString = "(&(objectcategory=person)(objectClass=user)";
         if (hideDisabledUsers.equals(1L)) {
            searchString = searchString + "(!(userAccountControl:1.2.840.113556.1.4.803:=2))";
         }

         searchString = searchString + "(!(sAMAccountType=805306370))(!manager=*)(" + (managerAlone ? "" : "!") + "directReports=*))";
         list = ouDN == null ? executeADQuery(domainName, props, searchString) : executeADQuery(domainName, props, searchString, ouDN);
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return list;
   }

   public static Properties getUserAttValues(String domainName, String[] props, String searchString) {
      return getUserAttValues(domainName, props, searchString, null);
   }

   public static ArrayList executeADQuery(String domainName, String[] props, String searchQuery) {
      return executeADQuery(domainName, props, searchQuery, DomainHandler.getDefaultNamingContext(domainName));
   }

   public static Properties getUserTempPwd(Long loginId) {
      Properties userProps = new Properties();

      try {
         String tempPwd = "-";
         String pwdLastSet = "-";
         Criteria crit = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         DataObject o = CommonUtil.getPersistence().get("ADMPUsersPersonal", crit);
         if (!o.isEmpty()) {
            Row r = o.getFirstRow("ADMPUsersPersonal");
            tempPwd = r.get("TEMP_PWD") != null ? (String)r.get("TEMP_PWD") : "-";
            pwdLastSet = ((Long)r.get("PASSWORD_LAST_SET")).toString();
         }

         userProps.put("TEMP_PWD", tempPwd);
         userProps.put("PASSWORD_LAST_SET", pwdLastSet);
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return userProps;
   }

   public static Properties getUserAccountDetails(String objectGuid) {
      Properties ret = new Properties();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMUserAccountDetails", "OBJECT_GUID"), objectGuid, 0);
         DataObject o = CommonUtil.getPersistence().get("ADSMUserAccountDetails", crit);
         if (!o.isEmpty()) {
            Row r = o.getFirstRow("ADSMUserAccountDetails");

            for (Object object : r.getColumns()) {
               String colNam = (String)object;
               String val = "-";
               if (r.get(colNam) != null) {
                  val = r.get(colNam).toString();
               }

               ret.put(colNam, val);
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return ret;
   }

   public static void setUserTempPwd(String pwdLastSet, String tempPwd, Long loginId, String objectGuid) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         DataObject o = CommonUtil.getPersistence().get("ADMPUsersPersonal", crit);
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

         CommonUtil.getPersistenceLite().update(o);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static void setUserPersonal(Long loginId, Hashtable hash) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         DataObject o = CommonUtil.getPersistence().get("ADMPUsersPersonal", crit);
         if (!hash.containsKey("TEMP_PWD")) {
            hash.put("TEMP_PWD", "-");
         }

         if (!o.isEmpty()) {
            Row r = o.getFirstRow("ADMPUsersPersonal");
            Enumeration e = hash.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               String value = (String)hash.get(key);
               if (!key.equalsIgnoreCase("EMAIL_ADDRESSES") && !key.equalsIgnoreCase("MOBILE_NUMBERS")) {
                  r.set(key, value);
               } else {
                  com.manageengine.adssp.server.util.UserUtil.setMailMobileStringData(
                     loginId, "EMAIL_ADDRESSES".equalsIgnoreCase(key) ? "MAIL" : "MOBILE", new JSONArray(value.split(","))
                  );
               }
            }

            o.updateRow(r);
            CommonUtil.getPersistence().update(o);
         } else {
            Row r = new Row("ADMPUsersPersonal");
            Enumeration e = hash.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               String value = (String)hash.get(key);
               if (!key.equalsIgnoreCase("EMAIL_ADDRESSES") && !key.equalsIgnoreCase("MOBILE_NUMBERS")) {
                  r.set(key, value);
               } else {
                  com.manageengine.adssp.server.util.UserUtil.setMailMobileStringData(
                     loginId, "EMAIL_ADDRESSES".equalsIgnoreCase(key) ? "MAIL" : "MOBILE", new JSONArray(value.split(","))
                  );
               }
            }

            o.addRow(r);
            CommonUtil.getPersistence().add(o);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static Hashtable getUserPersonal(Long loginId, ArrayList list) {
      String[] elements = new String[list.size()];
      list.toArray(elements);
      return getUserPersonal(loginId, elements, false);
   }

   public static Hashtable getUserPersonal(Long loginId, String[] elements) {
      return getUserPersonal(loginId, elements, false);
   }

   public static Hashtable getUserPersonal(Long loginId, String[] elements, Boolean isFrmCache) {
      logger.fine("Entering method: getUserPersonal(loginId, elements, isFrmCache)");
      Hashtable hash = new Hashtable();

      try {
         String tN = "ADMPUsersPersonal";
         Long[] userIds = new Long[]{loginId, 1L};

         for (Long userId : userIds) {
            Criteria c = new Criteria(Column.getColumn(tN, "LOGIN_ID"), userId, 0);
            DataObject o = isFrmCache ? CommonUtil.getCachedPersistence().get(tN, c) : CommonUtil.getPersistence().get(tN, c);
            if (!o.isEmpty()) {
               Row r = o.getFirstRow(tN);
               JSONObject contactDetails = com.manageengine.adssp.server.util.UserUtil.getMailMobileData(loginId, isFrmCache);

               for (int i = 0; i < elements.length; i++) {
                  if (!elements[i].equalsIgnoreCase("EMAIL_ADDRESSES") && !elements[i].equalsIgnoreCase("MOBILE_NUMBERS")) {
                     Object val = r.get(elements[i]);
                     if (val != null) {
                        hash.put(elements[i], val.toString());
                     } else if ("FLAT_UI_CSS".equalsIgnoreCase(elements[i])) {
                        hash.put("FLAT_UI_CSS", "");
                     }
                  } else if ("EMAIL_ADDRESSES".equalsIgnoreCase(elements[i]) || "MOBILE_NUMBERS".equalsIgnoreCase(elements[i])) {
                     hash.put(elements[i], contactDetails.optString(elements[i], null));
                  }
               }
            }

            if (!hash.isEmpty() && userId != 1L || loginId.equals(1L)) {
               break;
            }
         }

         if (elements.length > 0 && "THEME_COLOR".equalsIgnoreCase(elements[0]) && hash.get("THEME_COLOR") == null) {
            hash.put(elements[0], "5499dd");
            hash.put(elements[1], "verdana");
            hash.put(elements[2], "10px");
         }

         if (Arrays.asList(elements).contains("TIME_ZONE") && hash.get("TIME_ZONE") == null || loginId > 0L && !ADMPRoleHandler.isAdminUser(loginId)) {
            hash = getUserPersonalForOperators(hash, tN);
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      } finally {
         logger.fine("Exiting method: getUserPersonal(loginId, elements, isFrmCache)");
      }

      return hash;
   }

   private static Hashtable getUserPersonalForOperators(Hashtable hash, String tN) {
      String[] formats = new String[]{"TIME_ZONE", "DATE_FORMAT", "TIME_FORMAT"};
      new Hashtable();

      try {
         Criteria crit = new Criteria(Column.getColumn(tN, "LOGIN_ID"), 1L, 0);
         DataObject obj = CommonUtil.getPersistence().get(tN, crit);
         if (!obj.isEmpty()) {
            Row ro = obj.getFirstRow(tN);

            for (int j = 0; j < formats.length; j++) {
               Object val = ro.get(formats[j]);
               if (val == null && formats[j].equalsIgnoreCase("TIME_ZONE")) {
                  Hashtable sysTimeZone = TimeZoneUtil.getSystemTimeZone();
                  val = sysTimeZone.get("TIME_ZONE");
               }

               hash.put(formats[j], val.toString());
            }
         }
      } catch (Exception var10) {
         hash = hash;
         var10.printStackTrace();
      }

      return hash;
   }

   public static Boolean isUserPermitted(HttpServletRequest request, String domainName, Properties userPro) {
      Boolean ret = false;

      try {
         String userDN = ((String)((ArrayList)userPro.get("distinguishedName")).get(0)).toLowerCase();
         String objGUID = (String)((ArrayList)userPro.get("objectGUID")).get(0);
         ArrayList userGroups = (ArrayList)userPro.get("memberOf");
         String primaryGroup = GroupUtil.getPrimaryGroup(domainName, (String)((ArrayList)userPro.get("primaryGroupID")).get(0));
         if (primaryGroup != null) {
            userGroups.add(primaryGroup);
         }

         Hashtable hash = PolicyHandler.checkUserPermission(domainName, userDN, userGroups);
         if (!(Boolean)hash.get("status")) {
            request.setAttribute("login_status", "adssp.login.common.error.permission_denied");
            return false;
         }

         if (PolicyHandler.isUserRestricted(objGUID)) {
            request.setAttribute("login_status", "adssp.login.common.error.permission_denied_restrict");
            return false;
         }

         ret = true;
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return ret;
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

   public static Boolean isRTLEnabled(HttpServletRequest request) {
      Long loginId = (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID");
      return isRTLEnabled(request, loginId);
   }

   public static Boolean isRTLEnabled(HttpServletRequest request, Long loginId) {
      Boolean value = false;

      try {
         Long localeId = ResourceBundleMgr.getInstance().getClientLocaleId(loginId);
         if (loginId == null) {
            localeId = ResourceBundleMgr.getInstance().getLocaleId(ResourceBundleMgr.getInstance().getUserLocale(request).toString());
         }

         Criteria crit = null;
         if (localeId != 0L && localeId != -1L) {
            crit = new Criteria(new Column("LocaleDetails", "LOCALE_ID"), localeId, 0);
         } else {
            String defaultBrowserLanguage = request.getLocale().toString();
            crit = new Criteria(new Column("LocaleDetails", "LOCALE_LANGUAGE"), defaultBrowserLanguage, 0);
            crit = crit.and(new Criteria(new Column("LocaleDetails", "LOCALE_ID"), 0, 1));
         }

         DataObject dObj = CommonUtil.getPersistence().get("LocaleDetails", crit);
         if (!dObj.isEmpty()) {
            Row r = dObj.getFirstRow("LocaleDetails");
            String direction = (String)r.get("DIRECTION");
            if (direction.equalsIgnoreCase("rtl")) {
               value = true;
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return value;
   }

   public static Properties getUserGeneralDetail(String samAccountName, String domainName, String[] reqPropName) {
      Properties prop = new Properties();

      try {
         String tableName = "ADSMUserGeneralDetails";
         Criteria crit = new Criteria(new Column("ADSMUserGeneralDetails", "SAM_ACCOUNT_NAME"), samAccountName, 0);
         crit = crit.and(new Column("ADSMUserGeneralDetails", "DOMAIN_NAME"), domainName, 0);
         DataObject dObj = CommonUtil.getPersistence().get("ADSMUserGeneralDetails", crit);
         if (!dObj.isEmpty()) {
            String colValue = null;
            Row r = dObj.getFirstRow("ADSMUserGeneralDetails");

            for (String propName : reqPropName) {
               colValue = r.get(propName) != null ? (String)r.get(propName) : "";
               prop.put(propName, colValue);
            }
         } else {
            prop = getUserObjectDetails(samAccountName, domainName, reqPropName);
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return prop;
   }

   public static ArrayList executeADQuery(String domainName, String[] props, String searchQuery, String ouDN) {
      ArrayList list = new ArrayList();

      try {
         ArrayList attributeList = new ArrayList();

         for (int i = 0; i < props.length; i++) {
            attributeList.add(props[i]);
         }

         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, new Long(1L));

         try {
            list = ADHandler.getObjectsWithOutListener(domainDetails, ouDN, attributeList, searchQuery);
         } catch (NativeException var8) {
            var8.printStackTrace();
         } catch (Exception var9) {
            var9.printStackTrace();
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return removeRestrictedUsers(list, domainName);
   }

   public static ArrayList getDirectReports(String domainName, String[] props, String managerDN, ArrayList<String> domainVsOus, Long hideDisabledUsers) {
      List list = new ArrayList();

      try {
         String searchString = "(&(objectcategory=person)(objectClass=user)";
         if (hideDisabledUsers.equals(1L)) {
            searchString = searchString + "(!(userAccountControl:1.2.840.113556.1.4.803:=2))";
         }

         searchString = searchString + "(!(sAMAccountType=805306370))(manager=" + CommonUtil.escapeSpecialCharacters(managerDN) + "))";
         if (domainVsOus != null) {
            for (String domainVsOu : domainVsOus) {
               list.addAll(executeADQuery(domainName, props, searchString, domainVsOu));
            }
         } else {
            list = executeADQuery(domainName, props, searchString);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return (ArrayList)list;
   }

   public static Properties getUserAttValues(String domainName, String[] props, String searchString, ArrayList<String> domainVsOus) {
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
         var12.printStackTrace();
      } finally {
         logger.fine("Exiting method: getUserAttValues(domainName, props, searchString, domainVsOus)");
      }

      return ret;
   }

   public static ArrayList removeRestrictedUsers(ArrayList list, String domainName) {
      try {
         String sidTableName = CommonUtil.getDomainUserTableName(domainName);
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
         var7.printStackTrace();
      }

      return list;
   }

   public static boolean isNewlyCreatedUser(String userName, String domainName) {
      try {
         String[] reqprops = new String[]{"LOGON_NAME"};
         Properties userProperties = getUserGeneralDetail(userName, domainName, reqprops);
         if (userProperties.getProperty("SAM_ACCOUNT_NAME") == null) {
            String[] attrList = new String[]{"whenCreated", "whenChanged"};
            Properties p = getUserObjectDetails(userName, domainName, attrList);
            Long whenCreatedAD = Long.parseLong(p.getProperty("whenCreated"));
            Long whenChangedAD = Long.parseLong(p.getProperty("whenChanged"));
            if (whenChangedAD - whenCreatedAD < 600000000L) {
               return true;
            }
         }

         return false;
      } catch (Exception var8) {
         return false;
      }
   }

   public static ArrayList removeRestrictedUsersByDN(String[] groupMembers, String domainName) {
      Connection connection = null;
      DataSet dataSet = null;
      ArrayList list = new ArrayList<>(Arrays.asList(groupMembers));

      try {
         RelationalAPI rapi = RelationalAPI.getInstance();
         connection = rapi.getConnection();
         ArrayList staleUsersList = new ArrayList();
         String usersTable = "ADSMUserGeneralDetails";
         SelectQuery selectQuery = new SelectQueryImpl(new Table(usersTable));
         selectQuery.addSelectColumn(Column.getColumn(usersTable, "DISTINGUISHED_NAME"));
         Join join = new Join(new Table(usersTable), new Table("StaleAccountUsers"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         selectQuery.addJoin(join);
         dataSet = rapi.executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            staleUsersList.add(dataSet.getString("DISTINGUISHED_NAME"));
         }

         list.removeAll(staleUsersList);
      } catch (Exception var13) {
         var13.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return list;
   }

   public static ArrayList getDomainList(String domainName) {
      ArrayList domainList = new ArrayList();

      try {
         Properties p = new Properties();
         if (domainName != null && !domainName.equals("")) {
            p.put("DOMAIN_NAME", domainName);
            domainList.add(p);
         } else {
            domainList = DomainHandler.getDomainList();
            p.put("DOMAIN_NAME", DomainHandler.getDefaultDomain());
            domainList.remove(p);
            domainList.add(0, p);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return domainList;
   }

   public static Hashtable getUserNameAndDomainName(String userName, String domainName) {
      return getUserNameAndDomainName(
         userName, domainName, new String[]{"distinguishedName", "memberOf", "primaryGroupID", "objectSID", "objectGUID", "samAccountName"}
      );
   }

   public static Hashtable getUserNameAndDomainName(String userName, String domainName, String[] attribs) {
      new ArrayList();
      if (domainName == null || domainName.equals("")) {
         new Hashtable();
         Hashtable names = getUserNameAndDomainNameFromDB(userName);
         Properties userProp = (Properties)names.get("userProp");
         if (userProp != null && userProp.containsKey("multipleAccountsMatched") && Boolean.valueOf((Boolean)userProp.get("multipleAccountsMatched"))) {
            return names;
         }

         if (names.get("domainName") != null && !((String)names.get("domainName")).equals("")) {
            domainName = (String)names.get("domainName");
         } else if (userName.indexOf("\\") != -1) {
            names = getLogonNameFromUPN(userName, domainName);
            if (names.get("domainName") != null && !names.get("domainName").equals("")) {
               domainName = (String)names.get("domainName");
            }
         }
      }

      ArrayList domainList = getDomainList(domainName);
      return getUserNameAndDomainName(userName, domainList, attribs);
   }

   public static Hashtable getUserNameAndDomainName(String userName, ArrayList domainList) {
      return getUserNameAndDomainName(
         userName, domainList, new String[]{"distinguishedName", "memberOf", "primaryGroupID", "objectSID", "objectGUID", "samAccountName"}
      );
   }

   public static Hashtable getUserNameAndDomainName(String inputUserName, ArrayList domainList, String[] attrib) {
      logger.fine("Entering method: getUserNameAndDomainName(inputUserName, domainList, attrib)");
      boolean isOtherLoginAttrEnabled = ADSMPersUtil.getSyMParameter("otherLoginAttributes").equals("true");
      Hashtable hash = new Hashtable();
      ArrayList list = new ArrayList();
      Properties userProp = new Properties();
      String userName = "";
      String domainName = null;
      boolean updateValueinDB = false;

      try {
         if (domainList.size() > 1) {
            updateValueinDB = true;
         }

         Boolean isMultiAccountMatched = false;

         for (int i = 0; i < domainList.size(); i++) {
            Properties domProp = (Properties)domainList.get(i);
            String domName = (String)domProp.get("DOMAIN_NAME");
            userProp = getUserObjectDetails(inputUserName, domName, attrib, true, isOtherLoginAttrEnabled, Boolean.valueOf(updateValueinDB));
            isMultiAccountMatched = isMultiAccountMatched || (Boolean)userProp.get("multipleAccountsMatched");
            if (userProp.containsKey("samAccountName")) {
               list.add(userProp);
               if (StrUtil.isEmpty(userName)) {
                  userName = (String)((ArrayList)userProp.get("samAccountName")).get(0);
                  domainName = domName;
               }
            }
         }

         if (list.size() >= 1) {
            userProp = (Properties)list.get(0);
            userProp.put("multipleAccountsMatched", list.size() > 1 || isMultiAccountMatched);
         }

         if (StrUtil.isEmpty(userName) && (inputUserName.indexOf("\\") != -1 || inputUserName.indexOf("@") != -1)) {
            Hashtable names = getLogonNameFromUPN(inputUserName);
            if (domainName == null || domainName.equals("")) {
               domainName = "";
               if (names.get("userName") != "" && names.get("domainName") != "") {
                  userName = (String)names.get("userName");
                  domainName = (String)names.get("domainName");
               }
            } else if (!userProp.containsKey("samAccountName") && names.get("userName") != "" && names.get("domainName") != "") {
               userName = (String)names.get("userName");
            }

            if (userName != null && !userName.equals("") && domainName != null && !domainName.equals("")) {
               userProp = getUserObjectDetails(userName, domainName, attrib, true);
               if (userProp.size() == 0) {
                  userName = "";
                  domainName = "";
               }

               userProp.put("multipleAccountsMatched", false);
            }
         }

         domainName = domainName == null ? "" : domainName;
         hash.put("userName", userName);
         hash.put("domainName", domainName);
         hash.put("userProp", userProp);
      } catch (Exception var17) {
         var17.printStackTrace();
      } finally {
         logger.fine("Exiting method: getUserNameAndDomainName(inputUserName, domainList, attrib)");
      }

      return hash;
   }

   public static Integer getUsersCount(Hashtable queryData) {
      Integer count = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String userTable = CommonUtil.getDomainUserTableName((String)queryData.get("DOMAIN_NAME"));
         queryData.put("IS_COUNT_QUERY", true);
         SelectQuery sq = getSQForUsersList(queryData);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            count = (Integer)dataSet.getValue(1);
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return count;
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
         var16.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return list;
   }

   public static SelectQuery getSQForUsersList(Hashtable queryData) {
      String userTable = CommonUtil.getDomainUserTableName((String)queryData.get("DOMAIN_NAME"));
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
         if (searchString != null && !"".equals(searchString)) {
            String[] searchColumns = queryData.get("SEARCH_COLUMNS") == null ? new String[]{"SAM_ACCOUNT_NAME"} : (String[])queryData.get("SEARCH_COLUMNS");
            Criteria searchCrit = null;

            for (String columnName : searchColumns) {
               Criteria crit = new Criteria(Column.getColumn(userTable, columnName), searchString, 12, false);
               searchCrit = searchCrit == null ? crit : searchCrit.or(crit);
            }

            criteria = criteria.and(searchCrit);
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
            DataObject ouObj = CommonUtil.getPersistence().get("ADSMOUDetails", ouGuidCrit);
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

         String groupTable = CommonUtil.getDomainGroupTableName((String)queryData.get("DOMAIN_NAME"));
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
            Column c = Column.createFunction("CONCAT", new Object[]{"%", Column.getColumn(userTable, "PRIMARY_GROUP_ID")});
            c.setType(-15);
            Join grpTableJoin = new Join(
               Table.getTable(userTable),
               Table.getTable("ADSMGroupGeneralDetails"),
               new Criteria(Column.getColumn("ADSMGroupGeneralDetails", "SID_STRING"), c, 2),
               1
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
      } catch (Exception var18) {
         var18.printStackTrace();
      }

      return sq;
   }

   public static String getUserObjectGUIDFromName(String name) {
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
         sQuery.setCriteria(c1);
         RelationalAPI relation = RelationalAPI.getInstance();
         connection = relation.getConnection();
         dataset = relation.executeQuery(sQuery, connection);
         if (dataset.next()) {
            objectGuid = dataset.getValue("OBJECT_GUID").toString();
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      } finally {
         if (dataset != null) {
            try {
               dataset.close();
            } catch (Exception var20) {
               var20.printStackTrace();
            }
         }

         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var19) {
               var19.printStackTrace();
            }
         }
      }

      return objectGuid;
   }

   public static JSONObject getUserAccountDetails(String name, String domainName) {
      JSONObject accountDO = null;

      try {
         accountDO = new JSONObject();
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "NAME"), name, 0);
         c = c.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
         DataObject dataObj = CommonUtil.getPersistence().get("AaaLogin", c);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getFirstRow("AaaLogin");

            for (String columnName : row.getColumns()) {
               Object colValue = row.get(columnName);
               accountDO.put(columnName, colValue);
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return accountDO;
   }

   public static JSONObject getUserDetailsFromLoginId(Long loginId, String[] columnNames, JSONObject userProps) {
      try {
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("AaaLogin", c);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getFirstRow("AaaLogin");
            int len = columnNames.length;

            while (len-- > 0) {
               userProps.put(columnNames[len], (String)r.get(columnNames[len]));
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return userProps;
   }

   public static String getPasswordLastset(Long loginId) throws Exception {
      JSONObject userObj = new JSONObject();
      getUserDetailsFromLoginId(loginId, new String[]{"DOMAINNAME", "NAME"}, userObj);
      Properties p = getUserObjectDetails(userObj.optString("NAME", null), userObj.optString("DOMAINNAME", null), new String[]{"pwdLastSet"});
      return (String)p.get("pwdLastSet");
   }

   public static ArrayList getLDAPValues(
      Properties domainDetails, String distinguishedName, ArrayList attributeList, String searchString, String loginName, boolean realTime
   ) throws Exception {
      Boolean needADCall = false;
      Properties prop = loginName != null
         ? (Properties)com.manageengine.adssp.server.util.UserUtil.getDomainUsersCache(domainDetails.getProperty("DOMAIN_NAME")).get(loginName)
         : null;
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
            com.manageengine.adssp.server.util.UserUtil.getDomainUsersCache(domainDetails.getProperty("DOMAIN_NAME")).put(loginName, prop);
         }

         return var13;
      }
   }

   public static ArrayList getUserSecondaryMailIds(String samAccName, String domainName) {
      return com.manageengine.adssp.server.util.UserUtil.getUserSecondaryMailIds(samAccName, domainName);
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
         DataObject obj = CommonUtil.getPersistence().get(selectQuery);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows(userTN);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String sAN = (String)r.get("SAM_ACCOUNT_NAME");
               usersList.add(sAN);
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return usersList;
   }

   public static boolean isValidToLogin(String loginName, String domainName) throws LoginException {
      String status = null;
      Boolean result = false;

      try {
         Properties props = getUserObjectDetails(
            loginName,
            domainName,
            new String[]{
               "pwdLastSet",
               "logonHours",
               "lockoutTime",
               "lockoutDuration",
               "accountExpires",
               "userAccountControl",
               "msDS-ResultantPSO",
               "userWorkstations",
               "distinguishedName"
            }
         );
         if (props.isEmpty()) {
            throw new LoginException("adssp.login.common.error.invalid_saml_login");
         }

         boolean accDisabled = SelfServiceHandler.isUserAccountDisabled(loginName, domainName);
         boolean accLocked = com.manageengine.adssp.server.util.UserUtil.isUserLockedOut(domainName, 1L, (String)props.get("distinguishedName"));
         boolean pwdExpired = SelfServiceHandler.isUserPasswordExpired(props, domainName, 1L);
         boolean accExpired = SelfServiceHandler.isUserAccountExpired(loginName, domainName);
         Long pwdLastSet = Long.parseLong((String)props.get("pwdLastSet"));
         int uacValue = Integer.parseInt((String)props.get("userAccountControl"));
         String uacStr = UserAccountControl.getPasswordStatus(uacValue);
         result = !accExpired && !accDisabled && !accLocked;
         if (accExpired) {
            status = "adssp.error.native.user_account_expired";
         } else if (accDisabled) {
            status = "adssp.error.native.user_account_disabled";
         } else if (accLocked) {
            status = "adssp.error.native.user_account_locked";
         } else if (pwdLastSet != 0L && props.get("logonHours") != null && !SelfServiceHandler.isUserLogonPermitted(props)) {
            result = false;
            status = "adssp.error.native.user_logon_hrs_restricted";
         } else if (!uacStr.contains("user.password_status.never_expires") && (pwdExpired || pwdLastSet == 0L)) {
            status = "adssp.login.common.error.must_change_pwd";
         }

         if (!result) {
            throw new LoginException(status == null ? "adssp.login.common.error.invalid_saml_login" : ADMPADAuthenticator.getLoginStatusMsg(status));
         }

         if (result && status != null) {
            throw new LoginException(
               status.contains("adssp.login.common.error.must_change_pwd")
                  ? "adssp.login.common.error.must_change_pwd"
                  : ADMPADAuthenticator.getLoginStatusMsg(status)
            );
         }
      } catch (LoginException var12) {
         var12.printStackTrace();
         throw new LoginException(var12.getMessage());
      } catch (Exception var13) {
         var13.printStackTrace();
         throw new LoginException(var13.getMessage());
      }

      return result;
   }

   public static boolean isUserDisclaimerAccepted(Long loginId) {
      boolean isUserDisclaimerAccepted = false;

      try {
         Criteria crit = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         DataObject o = CommonUtil.getPersistence().get("ADMPUsersPersonal", crit);
         if (!o.isEmpty()) {
            Row r = o.getFirstRow("ADMPUsersPersonal");
            isUserDisclaimerAccepted = (Boolean)r.get("IS_DISCLAIMER_ACCEPTED");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return isUserDisclaimerAccepted;
   }

   public static void updateUserDislaimerStatus(Long loginId, boolean isDisclaimerAccepted) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         DataObject o = CommonUtil.getPersistence().get("ADMPUsersPersonal", crit);
         if (!o.isEmpty()) {
            Row r = o.getRow("ADMPUsersPersonal");
            r.set("IS_DISCLAIMER_ACCEPTED", isDisclaimerAccepted);
            o.updateRow(r);
         }

         CommonUtil.getPersistenceLite().update(o);
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static void resetAllUserDisclaimerStatus() {
      try {
         UpdateQuery updateQuery = new UpdateQueryImpl("ADMPUsersPersonal");
         Criteria criteria1 = new Criteria(Column.getColumn("ADMPUsersPersonal", "IS_DISCLAIMER_ACCEPTED"), true, 0);
         updateQuery.setCriteria(criteria1);
         updateQuery.setUpdateColumn("IS_DISCLAIMER_ACCEPTED", false);
         CommonUtil.getPersistence().update(updateQuery);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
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
         DataObject o = CommonUtil.getPersistence().get(selectQuery);
         Iterator It = o.getRows("ADMPUsersPersonal");

         while (It.hasNext()) {
            Row row = (Row)It.next();
            row.set("IS_DISCLAIMER_ACCEPTED", false);
            o.updateRow(row);
         }

         CommonUtil.getPersistence().update(o);
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static Hashtable<String, JSONArray> getLogonCustomAttributeMap() {
      Hashtable<String, JSONArray> LogonCustomAttributeMap = new Hashtable<>();

      try {
         ArrayList<String> ldapAttributes = DomainUtil.getEnabledLoginAttrLDAPList();
         AuditQueryGenerator columnExistObj = com.manageengine.adssp.server.db.api.QueryGeneratorFactory.getInstance();
         String[] tableList = new String[]{"ADSMUserGeneralDetails", "ADSMUserAccountDetails", "ADSMUserCustomDetails"};
         String[] ldapStringArr = ldapAttributes.toArray(new String[ldapAttributes.size()]);
         SelectQuery q = new SelectQueryImpl(new Table("ADSMAttributeDetails"));
         Criteria c = new Criteria(new Column("ADSMAttributeDetails", "ATTRIB_LDAP_NAME"), ldapStringArr, 8);
         c = c.and(new Criteria(new Column("ADSMAttributeDetails", "TABLE_NAME"), tableList, 8));
         q.setCriteria(c);
         q.addSortColumn(new SortColumn("ADSMAttributeDetails", "ATTRIB_ID", false));
         q.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "*"));
         DataObject dobj = CommonUtil.getPersistence().get(q);
         if (!dobj.isEmpty()) {
            Iterator iter = dobj.getRows("ADSMAttributeDetails");

            while (iter.hasNext()) {
               Row row = (Row)iter.next();
               String attrTableName = (String)row.get("TABLE_NAME");
               String attrColumnName = (String)row.get("ATTRIB_COLUMN_NAME");
               String attrLDAPName = (String)row.get("ATTRIB_LDAP_NAME");
               boolean isColExist = AuditQueryGenerator.isColumnExist(columnExistObj.getColumnExistQuery(attrTableName, attrColumnName));
               if (isColExist) {
                  if (LogonCustomAttributeMap.containsKey(attrTableName)) {
                     JSONArray colDetails = LogonCustomAttributeMap.get(attrTableName);
                     JSONObject jobj = new JSONObject();
                     jobj.put("LDAP_NAME", attrLDAPName);
                     jobj.put("COLUMN_NAME", attrColumnName);
                     colDetails.put(jobj);
                  } else {
                     JSONArray colDetails = new JSONArray();
                     JSONObject jobj = new JSONObject();
                     jobj.put("LDAP_NAME", attrLDAPName);
                     jobj.put("COLUMN_NAME", attrColumnName);
                     colDetails.put(jobj);
                     LogonCustomAttributeMap.put(attrTableName, colDetails);
                  }
               }
            }
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      return LogonCustomAttributeMap;
   }

   public static void updateLoginValueInDB(String domainName, Properties p) {
      try {
         Hashtable<String, JSONArray> logonCustomAttributeMap = getLogonCustomAttributeMap();
         Criteria critUserGeneralDetails = new Criteria(new Column("ADSMUserGeneralDetails", "OBJECT_GUID"), StrUtil.getString(p, "objectGUID"), 0);
         DataObject objectUserGeneralDetails = CommonUtil.getPersistence().get("ADSMUserGeneralDetails", critUserGeneralDetails);
         String samAccName = StrUtil.getString(p, "sAMAccountName");
         if (samAccName == null || samAccName.equals("")) {
            samAccName = StrUtil.getString(p, "samAccountName");
         }

         Row row = null;
         if (objectUserGeneralDetails.isEmpty()) {
            row = new Row("ADSMUserGeneralDetails");
            row.set("OBJECT_GUID", StrUtil.getString(p, "objectGUID"));
         } else {
            Criteria deletedUserDetailsCriteria = new Criteria(new Column("ADSMUserGeneralDetails", "SAM_ACCOUNT_NAME"), samAccName, 0);
            deletedUserDetailsCriteria = deletedUserDetailsCriteria.and(new Criteria(new Column("ADSMUserGeneralDetails", "DOMAIN_NAME"), domainName, 0));
            deletedUserDetailsCriteria = deletedUserDetailsCriteria.and(
               new Criteria(new Column("ADSMUserGeneralDetails", "OBJECT_GUID"), StrUtil.getString(p, "objectGUID"), 1)
            );
            CommonUtil.getPersistence().delete(deletedUserDetailsCriteria);
            row = objectUserGeneralDetails.getFirstRow("ADSMUserGeneralDetails");
         }

         row.set("SAM_ACCOUNT_NAME", samAccName);
         row.set("DOMAIN_NAME", domainName);
         row.set("SID_STRING", StrUtil.getString(p, "objectSid"));
         row.set("DISTINGUISHED_NAME", StrUtil.getString(p, "distinguishedName"));
         if (StrUtil.getString(p, "userPrincipalName") != null) {
            row.set("LOGON_NAME", StrUtil.getString(p, "userPrincipalName"));
         }

         if (StrUtil.getString(p, "mail") != null) {
            row.set("EMAIL_ADDRESS", StrUtil.getString(p, "mail"));
         }

         if (objectUserGeneralDetails.isEmpty()) {
            DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
            dataObject.addRow(row);
            CommonUtil.getPersistence().add(dataObject);
         } else {
            objectUserGeneralDetails.updateRow(row);
            CommonUtil.getPersistence().update(objectUserGeneralDetails);
         }

         for (String tableName : logonCustomAttributeMap.keySet()) {
            if (!tableName.equalsIgnoreCase("ADSMUserGeneralDetails")) {
               Criteria crit = new Criteria(new Column(tableName, "OBJECT_GUID"), StrUtil.getString(p, "objectGUID"), 0);
               DataObject object = CommonUtil.getPersistence().get(tableName, crit);
               JSONArray colDetailsArr = logonCustomAttributeMap.get(tableName);
               if (object.isEmpty()) {
                  Row r = new Row(tableName);
                  r.set("OBJECT_GUID", StrUtil.getString(p, "objectGUID"));

                  for (int i = 0; i < colDetailsArr.length(); i++) {
                     JSONObject colDet = colDetailsArr.getJSONObject(i);
                     String colLdapName = (String)colDet.get("LDAP_NAME");
                     String columnName = (String)colDet.get("COLUMN_NAME");
                     if (StrUtil.getString(p, colLdapName) != null) {
                        r.set(columnName, StrUtil.getString(p, colLdapName));
                     }
                  }

                  DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
                  dataObject.addRow(r);
                  CommonUtil.getPersistence().add(dataObject);
               } else {
                  Row r = object.getFirstRow(tableName);

                  for (int ix = 0; ix < colDetailsArr.length(); ix++) {
                     JSONObject colDet = colDetailsArr.getJSONObject(ix);
                     String colLdapName = (String)colDet.get("LDAP_NAME");
                     String columnName = (String)colDet.get("COLUMN_NAME");
                     if (StrUtil.getString(p, colLdapName) != null) {
                        r.set(columnName, StrUtil.getString(p, colLdapName));
                     }
                  }

                  object.updateRow(r);
                  CommonUtil.getPersistence().update(object);
               }
            }
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }
   }
}
