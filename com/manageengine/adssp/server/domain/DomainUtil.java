package com.manageengine.adssp.server.domain;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.NativeError;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class DomainUtil {
   private static final Logger LOGGER = Logger.getLogger(DomainUtil.class.getName());

   public static String getDomainData(String domainName, String domainData) {
      if ("".equals(domainName)) {
         domainName = DomainHandler.getDefaultDomain();
      }

      String domainDataValue = (String)DomainDatas.getInstance().getValue(domainName, domainData);
      if (domainDataValue == null) {
         domainDataValue = DomainHandler.getDomainData("DOMAIN_NAME", domainName, domainData);
         DomainDatas.getInstance().setValue(domainName, domainData, domainDataValue);
      }

      return domainDataValue;
   }

   public static Criteria getCriteriaForLicensedDomains() {
      Criteria criteria = null;
      return new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), "", 1);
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

   public static String getDomainFunctionalLevel(String domainName, Long loginId) {
      try {
         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, loginId, null);
         return domainDetails.getProperty("DOMAIN_FUNCTIONAL_LEVEL");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, ":: Exception :: " + var3.getMessage(), (Throwable)var3);
         return null;
      }
   }

   public static String updateDomainFunctionalLevel(String domainName, Long loginId) {
      String domainFnLevelFromAD = null;

      try {
         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, loginId, null);
         String domainFnLevelFromDB = domainDetails.getProperty("DOMAIN_FUNCTIONAL_LEVEL");
         NativeError nativeError = new NativeError();
         Properties details = ADHandler.GetDomainDetails(domainDetails, nativeError);
         domainFnLevelFromAD = (String)details.get("DOMAIN_FUNCTIONAL_LEVEL");
         if (!domainFnLevelFromDB.equalsIgnoreCase(domainFnLevelFromAD)) {
            Criteria criteria = new Criteria(new Column("ADSMDomainConfiguration", "DOMAIN_NAME"), domainName, 0, false);
            DataObject dbObj = DBUtil.getDataObject("ADSMDomainConfiguration", criteria);
            if (!dbObj.isEmpty()) {
               Row r = dbObj.getFirstRow("ADSMDomainConfiguration");
               r.set("DOMAIN_FUNCTIONAL_LEVEL", domainFnLevelFromAD);
               dbObj.updateRow(r);
               DBUtil.getPersistence().update(dbObj);
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, ":: Exception :: " + var10.getMessage(), (Throwable)var10);
      }

      return domainFnLevelFromAD;
   }

   public static Criteria getCritForLoggedInUser(Long loginId) {
      Criteria crit = null;
      if (ADSSPRoleHandler.isADSSPUser(loginId)) {
         crit = getCriteriaForLicensedDomains();
      } else {
         ArrayList<String> allowedDomainList = DomainHandler.getAllowedDomainList(loginId);
         crit = new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), allowedDomainList.toArray(), 8);
      }

      return crit;
   }

   public static JSONArray getDropDownDomains() {
      return getDropDownDomains(false);
   }

   public static JSONArray getDropDownDomains(boolean isMobileShow) {
      JSONArray logonDomainList = new JSONArray();

      try {
         JSONArray showList = getDomainShowStatus();
         String showSelectDom = isMobileShow ? String.valueOf(MobileUtil.getSelectDomainOption()) : ADSSPPersUtil.getSyMParameter("selectDomainOption");
         String showDomainSelection = isMobileShow ? String.valueOf(MobileUtil.showDomainList()) : ADSSPPersUtil.getSyMParameter("showDomainBox");
         if ("true".equalsIgnoreCase(showDomainSelection) && "true".equalsIgnoreCase(showSelectDom)) {
            JSONObject domObj = new JSONObject();
            domObj.put("DOMAIN_DISPLAY_NAME", "adssp.admin.general.custom_disp_settgs.select_domain_disp");
            domObj.put("SELECT_DOMAIN", "true");
            domObj.put("DOMAIN_NAME", "--");
            logonDomainList.put(domObj);
         }

         String displayStatus = "DISPLAY_STATUS";
         if (isMobileShow) {
            displayStatus = "MOBILE_DISPLAY_STATUS";
         }

         for (int i = 0; i < showList.length(); i++) {
            JSONObject obj = (JSONObject)showList.get(i);
            Boolean show = (Boolean)obj.get(displayStatus);
            if (show) {
               JSONObject domProps = new JSONObject();
               domProps.put("DOMAIN_DISPLAY_NAME", obj.get("DOMAIN_DISPLAY_NAME"));
               domProps.put("DOMAIN_NAME", DomainTokenRegistry.getTokenForDomain(obj.getString("DOMAIN_NAME")));
               String selectDomain = "true".equalsIgnoreCase(showSelectDom) ? "false" : (String)obj.get("IS_DEFAULT_DOMAIN");
               domProps.put("SELECT_DOMAIN", selectDomain);
               logonDomainList.put(domProps);
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, ":: Exception :: " + var11.getMessage(), (Throwable)var11);
      }

      return logonDomainList;
   }

   public static JSONArray getDomainShowStatus() {
      return getDomainShowStatus(null);
   }

   public static JSONArray getDomainShowStatus(Long loginId) {
      JSONArray logonList = new JSONArray();
      String tableName = "SSPLogonDomains";
      Table baseTable = Table.getTable("ADSMDomainConfiguration");
      Table joinTable = Table.getTable(tableName);

      try {
         Join join = new Join(baseTable, joinTable, new String[]{"DOMAIN_NAME"}, new String[]{"DOMAIN_NAME"}, 2);
         SelectQuery sq = new SelectQueryImpl(baseTable);
         sq.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "IS_DEFAULT_DOMAIN"));
         sq.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DISPLAY_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_FLAT_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DNS_NAME"));
         sq.addSelectColumn(Column.getColumn(tableName, "DOMAIN_ID"));
         sq.addSelectColumn(Column.getColumn(tableName, "DOMAIN_NAME"));
         sq.addSelectColumn(Column.getColumn(tableName, "DISPLAY_STATUS"));
         sq.addSelectColumn(Column.getColumn(tableName, "MOBILE_DISPLAY_STATUS"));
         sq.addJoin(join);
         sq.addSortColumn(new SortColumn(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_DISPLAY_NAME"), true));
         if (loginId != null) {
            sq.setCriteria(getCritForLoggedInUser(loginId));
         }

         DataObject dobj = DBUtil.getPersistence().get(sq);
         Iterator it = dobj.getRows("ADSMDomainConfiguration");

         while (it.hasNext()) {
            Row row = (Row)it.next();
            String domName = (String)row.get("DOMAIN_NAME");
            String domDisplayName = (String)row.get("DOMAIN_DISPLAY_NAME");
            String domFlatName = (String)row.get("DOMAIN_FLAT_NAME");
            String isDefault = (String)row.get("IS_DEFAULT_DOMAIN");
            String domDnsName = (String)row.get("DOMAIN_DNS_NAME");
            Criteria crit = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domName, 0);
            Row lR = dobj.getRow(tableName, crit);
            if (lR != null) {
               JSONObject obj = new JSONObject();
               obj.put("DOMAIN_NAME", domName);
               obj.put("DOMAIN_DISPLAY_NAME", domDisplayName);
               obj.put("DOMAIN_FLAT_NAME", domFlatName);
               obj.put("DOMAIN_DNS_NAME", domDnsName);
               obj.put("DISPLAY_STATUS", (Integer)lR.get("DISPLAY_STATUS") == 1);
               obj.put("MOBILE_DISPLAY_STATUS", lR.get("MOBILE_DISPLAY_STATUS") == null ? true : (Integer)lR.get("MOBILE_DISPLAY_STATUS") == 1);
               obj.put("IS_DEFAULT_DOMAIN", isDefault);
               logonList.put(obj);
            }
         }
      } catch (Exception var18) {
         LOGGER.log(Level.SEVERE, ":: Exception :: " + var18.getMessage(), (Throwable)var18);
      }

      return logonList;
   }

   public static void addUpdateLogonDomains(String domainName, String[] displayStatusKeys, int[] showStatus) {
      String tableName = "SSPLogonDomains";

      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
         DataObject dObj = DBUtil.getDataObject(tableName, crit);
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

         DBUtil.getPersistence().update(dObj);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, ":: Exception :: " + var8.getMessage(), (Throwable)var8);
      }
   }

   public static Hashtable getDomainGenDetails(String inputColumn, String inputValue, String[] outputColumns) {
      Hashtable outData = new Hashtable();

      try {
         String domGenTable = "ADSMDomainGeneralDetails";
         Criteria domGencrit = new Criteria(Column.getColumn(domGenTable, inputColumn), inputValue, 0);
         DataObject domGenDObj = DBUtil.getDataObject(domGenTable, domGencrit);
         if (!domGenDObj.isEmpty()) {
            Row domGenRow = domGenDObj.getFirstRow(domGenTable);

            for (String column : outputColumns) {
               outData.put(column, (String)domGenRow.get(column));
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, ":: Exception :: " + var12.getMessage(), (Throwable)var12);
      }

      return outData;
   }

   public static String getDomainTableName(String domainName) {
      String str = (String)DomainDatas.getInstance().getValue(domainName, "domainTableName");
      if (str == null) {
         String sidTableName = domainName.toUpperCase();
         StringBuffer buf = new StringBuffer();

         for (int i = 0; i < sidTableName.length(); i++) {
            if (sidTableName.charAt(i) != '-' && sidTableName.charAt(i) != '.') {
               buf.append(sidTableName.charAt(i));
            } else {
               buf.append("_");
            }
         }

         str = DBUtil.getValidDBObjectName(buf.toString());
         DomainDatas.getInstance().setValue(domainName, "domainTableName", str);
      }

      return str;
   }

   public static String getDomainComputerTableName(String domainName) {
      String str = (String)DomainDatas.getInstance().getValue(domainName, "domainComputerTableName");
      if (str == null) {
         str = getDomainTableName(domainName) + "_Computers";
         DomainDatas.getInstance().setValue(domainName, "domainComputerTableName", str);
      }

      return str;
   }

   public static String getDomainGroupTableName(String domainName) {
      String str = (String)DomainDatas.getInstance().getValue(domainName, "domainGroupTableName");
      if (str == null) {
         str = getDomainTableName(domainName) + "_Groups";
         DomainDatas.getInstance().setValue(domainName, "domainGroupTableName", str);
      }

      return str;
   }

   public static String getDomainUserTableName(String domainName) {
      String str = (String)DomainDatas.getInstance().getValue(domainName, "domainUserTableName");
      if (str == null) {
         str = getDomainTableName(domainName) + "_Users";
         DomainDatas.getInstance().setValue(domainName, "domainUserTableName", str);
      }

      return str;
   }

   public static JSONArray getLoginAttributeList() {
      JSONArray loginAttrList = new JSONArray();
      String tableName = "SSPLoginAttributes";
      Table baseTable = Table.getTable(tableName);

      try {
         SelectQuery sq = new SelectQueryImpl(baseTable);
         sq.addSelectColumn(Column.getColumn(tableName, "LDAP_NAME"));
         sq.addSelectColumn(Column.getColumn(tableName, "ENABLE_STATUS"));
         sq.addSelectColumn(Column.getColumn(tableName, "PREDEFINED"));
         DataObject obj = DBUtil.getPersistence().get(sq);
         Iterator it = obj.getRows(tableName);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            if (r != null) {
               String ldapName = (String)r.get("LDAP_NAME");
               Boolean enableStatus = (Boolean)r.get("ENABLE_STATUS");
               Boolean isPredefined = (Boolean)r.get("PREDEFINED");
               JSONObject loginAttribute = new JSONObject();
               loginAttribute.put("LDAP_NAME", ldapName);
               loginAttribute.put("ENABLE_STATUS", enableStatus);
               loginAttribute.put("PREDEFINED", isPredefined);
               loginAttrList.put(loginAttribute);
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, ":: Exception :: " + var11.getMessage(), (Throwable)var11);
      }

      return loginAttrList;
   }

   public static void setLoginAttributeList(JSONArray loginAttrList) {
      String tableName = "SSPLoginAttributes";
      ArrayList<String> ldapNameList = new ArrayList<>();
      DataObject dObj = null;

      try {
         for (int j = 0; j < loginAttrList.length(); j++) {
            JSONObject loginAttr = (JSONObject)loginAttrList.get(j);
            String ldapName = loginAttr.optString("LDAP_NAME", null);
            ldapNameList.add(ldapName);
         }

         if (ldapNameList.size() > 0) {
            String[] ldapNameArr = ldapNameList.toArray(new String[ldapNameList.size()]);
            Criteria crit = new Criteria(Column.getColumn(tableName, "LDAP_NAME"), ldapNameArr, 8);
            dObj = DBUtil.getDataObject(tableName, crit);
            if (!dObj.isEmpty()) {
               for (int j = 0; j < loginAttrList.length(); j++) {
                  JSONObject loginAttr = (JSONObject)loginAttrList.get(j);
                  String ldapName = loginAttr.optString("LDAP_NAME", null);
                  Boolean enableStatus = loginAttr.getBoolean("ENABLE_STATUS");
                  Boolean isPredefined = loginAttr.getBoolean("PREDEFINED");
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
               JSONObject loginAttrx = (JSONObject)loginAttrList.get(0);
               String ldapNamex = loginAttrx.optString("LDAP_NAME", null);
               Boolean enableStatusx = loginAttrx.getBoolean("ENABLE_STATUS");
               Boolean isPredefinedx = loginAttrx.getBoolean("PREDEFINED");
               Row row = new Row(tableName);
               row.set("LDAP_NAME", ldapNamex);
               row.set("ENABLE_STATUS", enableStatusx);
               row.set("PREDEFINED", isPredefinedx);
               dObj.addRow(row);
            }

            DBUtil.getPersistence().update(dObj);
         }
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, ":: Exception :: " + var14.getMessage(), (Throwable)var14);
      }
   }

   public static void deleteFromLoginAttributeList(JSONObject loginAttribute) {
      try {
         String tableName = "SSPLoginAttributes";
         String ldapName = loginAttribute.optString("LDAP_NAME", null);
         Criteria crit = new Criteria(Column.getColumn(tableName, "LDAP_NAME"), ldapName, 0);
         DataObject dObj = DBUtil.getDataObject(tableName, crit);
         if (!dObj.isEmpty()) {
            Row row = dObj.getFirstRow(tableName);
            dObj.deleteRow(row);
         }

         DBUtil.getPersistence().update(dObj);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception :: " + var6.getMessage(), (Throwable)var6);
      }
   }

   public static Boolean isCustomLoginAttribute(String ldapName) {
      Criteria crit = new Criteria(Column.getColumn("SSPLoginAttributes", "LDAP_NAME"), ldapName, 0);
      crit = crit.and(new Criteria(Column.getColumn("SSPLoginAttributes", "PREDEFINED"), false, 0));
      return isLoginAttributePresent(crit);
   }

   public static Boolean isLoginAttributePresent(String ldapName) {
      Criteria crit = new Criteria(Column.getColumn("SSPLoginAttributes", "LDAP_NAME"), ldapName, 0);
      return isLoginAttributePresent(crit);
   }

   public static Boolean isLoginAttributePresent(Criteria crit) {
      String tableName = "SSPLoginAttributes";

      try {
         DataObject dObj = DBUtil.getDataObject(tableName, crit);
         if (!dObj.isEmpty()) {
            return true;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, ":: Exception :: " + var3.getMessage(), (Throwable)var3);
      }

      return false;
   }

   public static JSONObject getDomainNameVSDomainDispNameMap() {
      JSONObject domNameVSDomDispName = new JSONObject();

      try {
         DataObject dataObject = CommonUtil.getCachedPersistence().get("ADSMDomainConfiguration", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("ADSMDomainConfiguration");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               domNameVSDomDispName.put((String)r.get("DOMAIN_NAME"), (String)r.get("DOMAIN_DISPLAY_NAME"));
            }
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, ":: Exception :: " + var4.getMessage(), (Throwable)var4);
      }

      return domNameVSDomDispName;
   }

   public static JSONObject getContainersForExecuteReport(String domain) {
      JSONObject domainContainer = new JSONObject();

      try {
         Criteria criteria = getCriteriaForLicensedDomains();
         criteria = criteria.and(new Criteria(Column.getColumn("ADSMDomainConfiguration", "DOMAIN_NAME"), domain, 0));
         DataObject dataObj = DBUtil.getDataObject("ADSMDomainConfiguration", criteria);
         Iterator it = dataObj.getRows("ADSMDomainConfiguration");
         Hashtable hash = new Hashtable();

         while (it.hasNext()) {
            ArrayList containerList = new ArrayList();
            Row r = (Row)it.next();
            String dn = (String)r.get("DEFAULT_NAMING_CONTEXT");
            String domainName = (String)r.get("DOMAIN_NAME");
            hash.put(dn, domainName);
            containerList.add(dn);
            domainContainer.putOpt(domainName, containerList);
         }

         domainContainer.putOpt("dnDomainNameMap", hash);
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, ":: Exception :: " + var10.getMessage(), (Throwable)var10);
      }

      return domainContainer;
   }

   public static void restrictZohoDomain(String domainName) throws Exception {
      boolean restrictZohoDomain = Boolean.valueOf(ADSSPPersUtil.getSyMParameter("RESTRICT_ZOHO_DOMAIN"));
      if (restrictZohoDomain && ("zohocorp".equalsIgnoreCase(domainName) || "csez.zohocorpin.com".equalsIgnoreCase(domainName))) {
         throw new ADSSPException("adssp.login.common.domain_add.error.zoho_domain");
      }
   }
}
