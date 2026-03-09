package com.adventnet.sym.adsm.common.server;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADAuthHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.adssp.server.domain.DomainTokenRegistry;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;

public class DomainUtil {
   public static Criteria getCritForLoggedInUser(Long loginId) {
      Criteria crit = null;
      if (ADMPRoleHandler.isADSSPUser(loginId)) {
         crit = getCriteriaForLicensedDomains();
      } else {
         Properties logonUserProps = ADAuthHandler.getLoginUserDetails(loginId);
         String domainName = logonUserProps.getProperty("LOGIN_DOMAIN_NAME");
         crit = new Criteria(Column.getColumn(DomainHandler.tableName, "DOMAIN_NAME"), domainName, 0);
      }

      return crit;
   }

   public static Criteria getCriteriaForLicensedDomains() {
      return new Criteria(Column.getColumn(DomainHandler.tableName, "DOMAIN_NAME"), "", 1);
   }

   public static Hashtable getContainersForExecuteReport(String domain) {
      Hashtable domainContainer = new Hashtable();

      try {
         Criteria criteria = getCriteriaForLicensedDomains();
         criteria = criteria.and(new Criteria(Column.getColumn(DomainHandler.tableName, "DOMAIN_NAME"), domain, 0));
         DataObject dataObj = CommonUtil.getPersistence().get(DomainHandler.tableName, criteria);
         Iterator it = dataObj.getRows(DomainHandler.tableName);
         Hashtable hash = new Hashtable();

         while (it.hasNext()) {
            ArrayList containerList = new ArrayList();
            Row r = (Row)it.next();
            String dn = (String)r.get("DEFAULT_NAMING_CONTEXT");
            String domainName = (String)r.get("DOMAIN_NAME");
            hash.put(dn, domainName);
            containerList.add(dn);
            domainContainer.put(domainName, containerList);
         }

         domainContainer.put("dnDomainNameMap", hash);
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return domainContainer;
   }

   public static void addUpdateLogonDomains(String domainName, String[] displayStatusKeys, int[] showStatus) {
      String tableName = "SSPLogonDomains";

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
         DataObject dObj = CommonUtil.getPersistence().get(tableName, crit);
         if (dObj.isEmpty()) {
            Row row = new Row(tableName);
            row.set("DOMAIN_NAME", domainName);

            for (int index = 0; index < displayStatusKeys.length; index++) {
               row.set(displayStatusKeys[index], showStatus[index]);
            }

            dObj.addRow(row);
         } else {
            Row row = dObj.getFirstRow(tableName);

            for (int index = 0; index < displayStatusKeys.length; index++) {
               row.set(displayStatusKeys[index], showStatus[index]);
            }

            dObj.updateRow(row);
         }

         CommonUtil.getPersistence().update(dObj);
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static ArrayList getDomainShowStatus() {
      ArrayList logonList = new ArrayList();
      String tableName = "SSPLogonDomains";
      Table baseTable = Table.getTable(DomainHandler.tableName);
      Table joinTable = Table.getTable(tableName);

      try {
         Join join = new Join(baseTable, joinTable, new String[]{"DOMAIN_NAME"}, new String[]{"DOMAIN_NAME"}, 2);
         SelectQuery sq = new SelectQueryImpl(baseTable);
         sq.addSelectColumn(Column.getColumn(DomainHandler.tableName, "DOMAIN_NAME"));
         sq.addSelectColumn(Column.getColumn(DomainHandler.tableName, "IS_DEFAULT_DOMAIN"));
         sq.addSelectColumn(Column.getColumn(DomainHandler.tableName, "DOMAIN_DISPLAY_NAME"));
         sq.addSelectColumn(Column.getColumn(DomainHandler.tableName, "DOMAIN_FLAT_NAME"));
         sq.addSelectColumn(Column.getColumn(DomainHandler.tableName, "DOMAIN_DNS_NAME"));
         sq.addSelectColumn(Column.getColumn(tableName, "DOMAIN_ID"));
         sq.addSelectColumn(Column.getColumn(tableName, "DOMAIN_NAME"));
         sq.addSelectColumn(Column.getColumn(tableName, "DISPLAY_STATUS"));
         sq.addSelectColumn(Column.getColumn(tableName, "MOBILE_DISPLAY_STATUS"));
         sq.addJoin(join);
         sq.addSortColumn(new SortColumn(Column.getColumn(DomainHandler.tableName, "DOMAIN_DISPLAY_NAME"), true));
         sq.setCriteria(getCriteriaForLicensedDomains());
         DataObject obj = CommonUtil.getPersistence().get(sq);
         Iterator it = obj.getRows(DomainHandler.tableName);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String domName = (String)r.get("DOMAIN_NAME");
            String domDisplayName = (String)r.get("DOMAIN_DISPLAY_NAME");
            String domFlatName = (String)r.get("DOMAIN_FLAT_NAME");
            String isDefault = (String)r.get("IS_DEFAULT_DOMAIN");
            String domDnsName = (String)r.get("DOMAIN_DNS_NAME");
            Criteria crit = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domName, 0);
            Row lR = obj.getRow(tableName, crit);
            if (lR != null) {
               Properties p = new Properties();
               p.put("DOMAIN_NAME", domName);
               p.put("DOMAIN_DISPLAY_NAME", domDisplayName);
               p.put("DOMAIN_FLAT_NAME", domFlatName);
               p.put("DOMAIN_DNS_NAME", domDnsName);
               p.put("DISPLAY_STATUS", (Integer)lR.get("DISPLAY_STATUS"));
               p.put("MOBILE_DISPLAY_STATUS", lR.get("MOBILE_DISPLAY_STATUS") == null ? 1 : (Integer)lR.get("MOBILE_DISPLAY_STATUS"));
               p.put("IS_DEFAULT_DOMAIN", isDefault);
               logonList.add(p);
            }
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      return logonList;
   }

   public static ArrayList getDropDownDomains() {
      return getDropDownDomains(false);
   }

   public static ArrayList getDropDownDomains(boolean isMobileShow, HttpServletRequest request) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      return getDropDownDomains(isMobileShow, rb);
   }

   public static ArrayList getDropDownDomains(boolean isMobileShow) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      return getDropDownDomains(isMobileShow, rb);
   }

   public static ArrayList getDropDownDomains(boolean isMobileShow, AdventNetResourceBundle rb) {
      ArrayList logonDomainList = new ArrayList();

      try {
         ArrayList showList = getDomainShowStatus();
         String showSelectDom = isMobileShow ? String.valueOf(MobileUtil.getSelectDomainOption()) : ADSMPersUtil.getSyMParameter("selectDomainOption");
         if ("true".equalsIgnoreCase(showSelectDom)) {
            Properties domProps = new Properties();
            domProps.put("DOMAIN_DISPLAY_NAME", rb.getString("adssp.admin.general.custom_disp_settgs.select_domain_disp"));
            domProps.put("SELECT_DOMAIN", "true");
            domProps.put("DOMAIN_NAME", "--");
            logonDomainList.add(domProps);
         }

         String displayStatus = "DISPLAY_STATUS";
         if (isMobileShow) {
            displayStatus = "MOBILE_DISPLAY_STATUS";
         }

         for (int i = 0; i < showList.size(); i++) {
            Properties p = (Properties)showList.get(i);
            String domName = (String)p.get("DOMAIN_NAME");
            int show = (Integer)p.get(displayStatus);
            if (show != 0) {
               Properties domProps = new Properties();
               domProps.put("DOMAIN_DISPLAY_NAME", p.get("DOMAIN_DISPLAY_NAME"));
               domProps.put("DOMAIN_NAME", DomainTokenRegistry.getTokenForDomain(domName));
               String selectDomain = "true".equalsIgnoreCase(showSelectDom) ? "false" : (String)p.get("IS_DEFAULT_DOMAIN");
               domProps.put("SELECT_DOMAIN", selectDomain);
               logonDomainList.add(domProps);
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return logonDomainList;
   }

   public static String getDnFlatName(String domainName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), domainName, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADSMDomainConfiguration", crit);
         Row r = obj.getFirstRow("ADSMDomainConfiguration");
         return (String)r.get("DOMAIN_FLAT_NAME");
      } catch (Exception var4) {
         var4.printStackTrace();
         return null;
      }
   }

   public static String getDomainDN(ArrayList domainList, String domainName) {
      for (int i = 0; i < domainList.size(); i++) {
         Properties p = (Properties)domainList.get(i);
         String domain = p.getProperty("DOMAIN_NAME");
         if (domainName.equalsIgnoreCase(domain)) {
            return p.getProperty("DEFAULT_NAMING_CONTEXT");
         }
      }

      return null;
   }

   public static String getDomainData(String domainName, String domainData) {
      String domainDataValue = (String)DomainDatas.getInstance().getValue(domainName, domainData);
      if (domainDataValue == null) {
         domainDataValue = DomainHandler.getDomainData("DOMAIN_NAME", domainName, domainData);
         DomainDatas.getInstance().setValue(domainName, domainData, domainDataValue);
      }

      return domainDataValue;
   }

   public static Hashtable getDomainGenDetails(String inputColumn, String inputValue, String[] outputColumns) {
      Hashtable outData = new Hashtable();

      try {
         String domGenTable = "ADSMDomainGeneralDetails";
         Criteria domGencrit = new Criteria(Column.getColumn(domGenTable, inputColumn), inputValue, 0);
         DataObject domGenDObj = CommonUtil.getPersistence().get(domGenTable, domGencrit);
         if (!domGenDObj.isEmpty()) {
            Row domGenRow = domGenDObj.getFirstRow(domGenTable);

            for (String column : outputColumns) {
               outData.put(column, (String)domGenRow.get(column));
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return outData;
   }

   public static void changeGuidFormat(Properties userProp) {
      ArrayList guidList = (ArrayList)userProp.get("objectGUID");
      int listSize = guidList.size();
      String objectGUID = (String)guidList.remove(listSize - 1);
      int length = objectGUID.length() - 1;
      if (objectGUID.charAt(0) == '{' && objectGUID.charAt(length) == '}') {
         guidList.add(listSize - 1, objectGUID.substring(1, length));
      }
   }

   public static ArrayList getLoginAttrPropList() {
      ArrayList loginAttrList = new ArrayList();

      try {
         DataObject obj = CommonUtil.getPersistence().get("SSPLoginAttributes", (Criteria)null);
         Iterator it = obj.getRows("SSPLoginAttributes");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Properties p = new Properties();
            p.put("LDAP_NAME", (String)r.get("LDAP_NAME"));
            p.put("ENABLE_STATUS", (Boolean)r.get("ENABLE_STATUS"));
            p.put("PREDEFINED", (Boolean)r.get("PREDEFINED"));
            loginAttrList.add(p);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return loginAttrList;
   }

   public static ArrayList<String> getEnabledLoginAttrLDAPList() {
      ArrayList<String> loginAttrLDAPList = new ArrayList<>();
      String tableName = "SSPLoginAttributes";

      try {
         Criteria crit = new Criteria(new Column(tableName, "ENABLE_STATUS"), true, 0);
         DataObject obj = CommonUtil.getPersistence().get(tableName, crit);
         Iterator it = obj.getRows(tableName);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            loginAttrLDAPList.add((String)r.get("LDAP_NAME"));
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return loginAttrLDAPList;
   }

   public static Boolean isLoginAttributePresent(Criteria crit) {
      String tableName = "SSPLoginAttributes";

      try {
         DataObject dObj = CommonUtil.getPersistence().get(tableName, crit);
         if (!dObj.isEmpty()) {
            return true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }

   public static Boolean isLoginAttributePresent(String ldapName, Boolean enableStatus, Boolean isPredefined) {
      Criteria crit = new Criteria(Column.getColumn("SSPLoginAttributes", "LDAP_NAME"), ldapName, 0);
      crit = crit.and(new Criteria(Column.getColumn("SSPLoginAttributes", "PREDEFINED"), isPredefined, 0));
      crit = crit.and(new Criteria(Column.getColumn("SSPLoginAttributes", "ENABLE_STATUS"), enableStatus, 0));
      return isLoginAttributePresent(crit);
   }

   public static Boolean isLoginAttributePresent(String ldapName) {
      Criteria crit = new Criteria(Column.getColumn("SSPLoginAttributes", "LDAP_NAME"), ldapName, 0);
      return isLoginAttributePresent(crit);
   }

   public static Boolean isCustomLoginAttribute(String ldapName) {
      Criteria crit = new Criteria(Column.getColumn("SSPLoginAttributes", "LDAP_NAME"), ldapName, 0);
      crit = crit.and(new Criteria(Column.getColumn("SSPLoginAttributes", "PREDEFINED"), false, 0));
      return isLoginAttributePresent(crit);
   }

   public static void setLoginAttributeList(ArrayList loginAttrList) {
      String tableName = "SSPLoginAttributes";
      ArrayList<String> ldapNameList = new ArrayList<>();
      DataObject dObj = null;

      for (int j = 0; j < loginAttrList.size(); j++) {
         Properties p = (Properties)loginAttrList.get(j);
         String ldapName = (String)p.get("LDAP_NAME");
         ldapNameList.add(ldapName);
      }

      if (ldapNameList.size() > 0) {
         try {
            String[] ldapNameArr = ldapNameList.toArray(new String[ldapNameList.size()]);
            Criteria crit = new Criteria(Column.getColumn(tableName, "LDAP_NAME"), ldapNameArr, 8);
            dObj = CommonUtil.getPersistence().get(tableName, crit);
            if (!dObj.isEmpty()) {
               for (int j = 0; j < loginAttrList.size(); j++) {
                  Properties p = (Properties)loginAttrList.get(j);
                  String ldapName = (String)p.get("LDAP_NAME");
                  Boolean enableStatus = (Boolean)p.get("ENABLE_STATUS");
                  Boolean isPredefined = (Boolean)p.get("PREDEFINED");
                  if (ldapName.equals("sAMAccountName")) {
                     enableStatus = true;
                  }

                  Criteria crit1 = new Criteria(Column.getColumn(tableName, "LDAP_NAME"), ldapName, 0);
                  Row row = dObj.getRow(tableName, crit1);
                  if (row == null) {
                     Row newRow = new Row(tableName);
                     newRow.set("LDAP_NAME", ldapName);
                     newRow.set("ENABLE_STATUS", enableStatus);
                     newRow.set("PREDEFINED", isPredefined);
                     dObj.addRow(newRow);
                  } else {
                     row.set("ENABLE_STATUS", enableStatus);
                     dObj.updateRow(row);
                  }
               }
            } else {
               Properties px = (Properties)loginAttrList.get(0);
               String ldapNamex = (String)px.get("LDAP_NAME");
               Boolean enableStatusx = (Boolean)px.get("ENABLE_STATUS");
               Boolean isPredefinedx = (Boolean)px.get("PREDEFINED");
               Row row = new Row(tableName);
               row.set("LDAP_NAME", ldapNamex);
               row.set("ENABLE_STATUS", enableStatusx);
               row.set("PREDEFINED", isPredefinedx);
               dObj.addRow(row);
            }

            CommonUtil.getPersistence().update(dObj);
         } catch (Exception var14) {
            var14.printStackTrace();
         }
      }
   }

   public static void deleteFromLoginAttributeList(Properties attrProperty) {
      String tableName = "SSPLoginAttributes";
      String ldapName = (String)attrProperty.get("LDAP_NAME");

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "LDAP_NAME"), ldapName, 0);
         DataObject dObj = CommonUtil.getPersistence().get(tableName, crit);
         if (!dObj.isEmpty()) {
            Row row = dObj.getFirstRow(tableName);
            dObj.deleteRow(row);
         }

         CommonUtil.getPersistence().update(dObj);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }
}
