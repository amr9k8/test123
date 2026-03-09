package com.manageengine.adssp.server.directorysearch;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.model.DirectoryObject;
import com.adventnet.sym.adsm.common.server.model.DirectoryObjectAPI;
import com.adventnet.sym.adsm.common.server.model.ObjectClass;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.authorization.PrivilegeAuthorizer;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.OUUtil;
import java.io.File;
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
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class DirectorySearchHandler implements DirectorySearchConstants {
   private static Logger logger = Logger.getLogger(DirectorySearchHandler.class.getName());
   private static volatile DirectorySearchHandler handler = null;
   HttpSession session = null;
   public static String[] supportedObjClass = new String[]{"user", "contact", "group"};
   public static String[] supportedObjClassDisp = new String[]{
      "adssp.admin.common.text.users", "adssp.admin.common.text.contacts", "adssp.admin.common.text.groups"
   };
   public static JSONObject searchType = new JSONObject();

   private DirectorySearchHandler() {
   }

   public static DirectorySearchHandler getInstance() {
      if (handler == null) {
         synchronized (DirectorySearchHandler.class) {
            if (handler == null) {
               handler = new DirectorySearchHandler();
            }
         }
      }

      return handler;
   }

   public Boolean isSearchProfileEnabled(Long spId) {
      Boolean isEnabledBool = false;

      try {
         String isEnabled = "";
         if (LicenseUtil.isDirUpdPurchased()) {
            isEnabled = this.getReqValues("IS_ENABLED", spId);
         }

         isEnabledBool = "1".equals(isEnabled);
         if (AuthUtil.getUserCredential() != null
            && !CommonUtil.isADSSPDomain(AuthUtil.getUserCredential().getDomainName())
            && isEnabledBool
            && this.getReqValues("SHOW_SAME_FOREST_USERS_ONLY", spId).equals("1")) {
            isEnabledBool = this.isUserDomainEligible(spId);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in isSearchProfileEnabled" + var4.getMessage(), (Throwable)var4);
      }

      return isEnabledBool;
   }

   public boolean isSearchProfileEnabled(Long policyId, Long loginId) {
      Long searchProfileId = this.getSearchProfileId(policyId, loginId);
      return searchProfileId != null && this.isSearchProfileEnabled(searchProfileId);
   }

   public boolean isDirSearchEnabled(HttpServletRequest request, Long loginId) {
      if (request.getSession() != null) {
         HttpSession session = request.getSession();
         ArrayList roles = (ArrayList)session.getAttribute("ROLES");
         Hashtable aaaDetails = (Hashtable)session.getAttribute("ADMP_AAA_DETAILS");
         if (aaaDetails != null) {
            ArrayList actionsIdList = null;
            if (ADSSPRoleHandler.isDomainUser(roles)) {
               actionsIdList = aaaDetails.containsKey("FEATURE_BASED_ACTION_ID") ? (ArrayList)aaaDetails.get("FEATURE_BASED_ACTION_ID") : null;
            } else {
               actionsIdList = aaaDetails.containsKey("ACTION_IDS_OF_USER") ? (ArrayList)aaaDetails.get("ACTION_IDS_OF_USER") : null;
            }

            return actionsIdList != null
               && actionsIdList.size() > 0
               && PrivilegeAuthorizer.isAllowedAction(actionsIdList, PrivilegeAuthorizer.PERMISSION.DIR_SEARCH);
         }
      }

      return false;
   }

   public boolean isOrgChartEnabled(Long policyId, Long loginId) {
      Long searchProfileId = this.getSearchProfileId(policyId, loginId);
      return searchProfileId != null && this.isOrgChartEnabled(searchProfileId);
   }

   public Long getSearchProfileId(Long policyId, Long loginId) {
      Long searchProfileId = this.getPolicySearchProfileId(policyId);
      if (searchProfileId == null && ADSSPRoleHandler.isADSSPUser(loginId)) {
         searchProfileId = 1L;
      } else if (loginId == null && this.isAnanomousESearchEnabled(1L)) {
         searchProfileId = 1L;
      }

      return searchProfileId;
   }

   public Boolean isOrgChartEnabled(Long spId) {
      boolean isEnabled = false;

      try {
         if (LicenseUtil.isDirUpdPurchased()) {
            String isEnabledStr = this.getReqValues("ENABLE_OU_CHART", spId);
            isEnabled = "1".equals(isEnabledStr);
         }

         if (AuthUtil.getUserCredential() != null
            && !CommonUtil.isADSSPDomain(AuthUtil.getUserCredential().getDomainName())
            && isEnabled
            && this.getReqValues("SHOW_SAME_FOREST_USERS_ONLY", spId).equals("1")) {
            isEnabled = this.isUserDomainEligible(spId);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in isOrgChartEnabled" + var4.getMessage(), (Throwable)var4);
      }

      return isEnabled;
   }

   public Boolean isAnanomousESearchEnabled(Long spId) {
      boolean isAnanomousESearchEnabled = false;

      try {
         if (LicenseUtil.isDirUpdPurchased()) {
            String showOnLoginPage = this.getReqValues("SHOW_ON_LOGIN_PAGE", spId);
            String isEnabledStr = this.getReqValues("IS_ENABLED", spId);
            isAnanomousESearchEnabled = "1".equals(isEnabledStr) && "1".equals(showOnLoginPage);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in isAnanomousESearchEnabled" + var5.getMessage(), (Throwable)var5);
      }

      return isAnanomousESearchEnabled;
   }

   public Boolean isPhotoEnabled(Long spId) {
      return LicenseUtil.isDirUpdPurchased() ? this.getReqValues("DISABLE_PHOTO", spId).equals("0") : true;
   }

   public String getPhotoAttrib(Long spId) {
      String disablePhoto = this.getReqValues("DISABLE_PHOTO", spId);
      if ("0".equals(disablePhoto)) {
         String jpegPhoto = this.getReqValues("SHOW_JPEGPHOTO", spId);
         return "1".equals(jpegPhoto) ? "jpegPhoto" : "thumbnailPhoto";
      } else {
         return null;
      }
   }

   public String getReqValues(String columnName, Long spId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSMSearchProfile", "SEARCH_PROFILE_ID"), spId, 0);
         return (String)DBUtil.getColumnValue("ADSMSearchProfile", columnName, criteria);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception in getReqValues" + var4.getMessage(), (Throwable)var4);
         return null;
      }
   }

   public JSONObject getSearchProfileDetails(Long spId) {
      return this.getSearchProfileDetails(spId, true);
   }

   public JSONObject getSearchProfileDetails(Long spId, HttpServletRequest request) {
      this.session = request.getSession(false);
      return this.getSearchProfileDetails(spId, true);
   }

   public JSONObject getSearchProfileDetails(Long spId, Boolean isFullDetailsNeeded) {
      JSONObject searchProfProp = new JSONObject();

      try {
         ArrayList tablesList = new ArrayList();
         tablesList.add("ADSMSearchProfile");
         tablesList.add("SSPSPObjects");
         Criteria givenSearchProfileCrit = new Criteria(Column.getColumn("ADSMSearchProfile", "SEARCH_PROFILE_ID"), spId, 0);
         DataObject dataObject = DBUtil.getPersistence().get(tablesList, givenSearchProfileCrit);
         DBUtil.getRowData(dataObject, "ADSMSearchProfile", searchProfProp);
         DataObject sCDObj = this.getSearchProfileCriteriaObject(spId);
         DataObject dCDObj = this.getSearchProfileDisplayObject(spId);
         Iterator iterator = dataObject.getRows("SSPSPObjects");

         while (iterator.hasNext()) {
            JSONObject objProp = new JSONObject();
            Row objRow = (Row)iterator.next();
            String isObjEn = (String)objRow.get("IS_ENABLED");
            objProp.put("OBJECT_LDAP_CRITERIA", objRow.get("LDAP_CRITERIA"));
            objProp.put("IS_OBJECT_ENABLED", isObjEn);
            String objectClass = (String)objRow.get("OBJECT_CLASS");
            Long objId = (Long)objRow.get("OBJECT_ID");
            objProp.put("OBJECT_ID", objId);
            List domainObjectList = new ArrayList();
            domainObjectList.add(dCDObj);
            domainObjectList.add(sCDObj);
            String[] tableName = new String[]{"SSPSPDisplayColumn", "SSPSPSearchCriteria"};
            String[] columnListKey = new String[]{"SEL_DIS_COLS", "SEL_SEA_CRIS"};
            String[] columnDetailsKey = new String[]{"SEL_DIS_COLS_DET", "SEL_SEA_CRIS_DET"};

            for (int i = 0; i < tableName.length; i++) {
               ArrayList dCs = new ArrayList();
               ArrayList dCDetails = new ArrayList();
               Criteria c = new Criteria(Column.getColumn(tableName[i], "OBJECT_ID"), objId, 0);
               DataObject columnListObject = (DataObject)domainObjectList.get(i);
               Iterator it = columnListObject.getRows(tableName[i], c);

               while (it.hasNext()) {
                  Row row = (Row)it.next();
                  JSONObject eachProp = DBUtil.getRowAsJSON(row);
                  String disName = eachProp.optString("ATTRIB_DISP_NAME", null);
                  dCs.add(disName);
                  dCDetails.add(eachProp);
               }

               objProp.put(columnListKey[i], dCs);
               objProp.put(columnDetailsKey[i], dCDetails);
            }

            searchProfProp.put(objectClass, objProp);
         }

         if (!isFullDetailsNeeded) {
            return searchProfProp;
         }

         searchProfProp.put("ALL_OBJECT_ATTRIBUTES", this.getAllAttributes(new String[]{"user", "contact", "group"}));
         searchProfProp.put("MAPPED_POLICY", this.getSearchProfilePolicyId(spId));
         this.getSearchDomainsAndOus(searchProfProp, spId);
      } catch (Exception var28) {
         logger.log(Level.SEVERE, "Exception in getSearchProfileDetails" + var28.getMessage(), (Throwable)var28);
      }

      return searchProfProp;
   }

   private DataObject getSearchProfileCriteriaObject(Long spId) throws Exception {
      Criteria colCri = new Criteria(Column.getColumn("SSPSPSearchCriteria", "SEARCH_PROFILE_ID"), spId, 0);
      colCri = colCri.and(new Criteria(Column.getColumn("SSPSPSearchCriteria", "ATTRIB_LDAP_NAME"), "msDS-ResultantPSO", 1));
      SelectQueryImpl sq = new SelectQueryImpl(new Table("SSPSPSearchCriteria"));
      sq.addSelectColumn(Column.getColumn("SSPSPSearchCriteria", "*"));
      sq.addSortColumn(new SortColumn(Column.getColumn("SSPSPSearchCriteria", "PRIORITY"), true));
      sq.setCriteria(colCri);
      return DBUtil.getPersistence().get(sq);
   }

   private DataObject getSearchProfileDisplayObject(Long spId) throws Exception {
      Criteria colCri = new Criteria(Column.getColumn("SSPSPDisplayColumn", "SEARCH_PROFILE_ID"), spId, 0);
      SelectQueryImpl sq = new SelectQueryImpl(new Table("SSPSPDisplayColumn"));
      sq.addSelectColumn(Column.getColumn("SSPSPDisplayColumn", "*"));
      sq.addSortColumn(new SortColumn(Column.getColumn("SSPSPDisplayColumn", "PRIORITY"), true));
      sq.setCriteria(colCri);
      return DBUtil.getPersistence().get(sq);
   }

   public Hashtable getAllAttributes(String[] objClasses) {
      Hashtable objAttributes = new Hashtable();

      try {
         for (int j = 0; j < objClasses.length; j++) {
            ObjectClass obj = DirectoryObjectAPI.getInstance().getObjectClass(objClasses[j]);
            Integer startRange = obj.getStartRange();
            Integer endRange = obj.getEndRange();
            objAttributes.put(objClasses[j], this.getReportDisplayNames(startRange, endRange));
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getAllAttributes" + var7.getMessage(), (Throwable)var7);
      }

      return objAttributes;
   }

   public void getSearchDomainsAndOus(JSONObject searchProfProp, Long spId) {
      try {
         JSONObject domainVsOus = new JSONObject();
         JSONObject domainVsOusDetails = new JSONObject();
         new ArrayList();
         Criteria crit = new Criteria(Column.getColumn("SSPSPDomainOUs", "SEARCH_PROFILE_ID"), spId, 0);
         String showOnlyForestUsers = searchProfProp.optString("SHOW_SAME_FOREST_USERS_ONLY", null);
         Boolean isFromEmpSearchConfig = false;

         try {
            isFromEmpSearchConfig = this.session != null && this.session.getAttribute("IS_FROM_SEARCH") != null;
         } catch (Exception var28) {
            isFromEmpSearchConfig = false;
         }

         if (showOnlyForestUsers.equals("1") && !isFromEmpSearchConfig) {
            ArrayList forestDomains = DomainHandler.getForestDomainNames();
            if (!forestDomains.isEmpty()) {
               crit = crit.and(new Criteria(Column.getColumn("SSPSPDomainOUs", "DOMAIN_NAME"), forestDomains.toArray(new String[forestDomains.size()]), 8));
            }
         }

         SelectQueryImpl sq = new SelectQueryImpl(new Table("SSPSPDomainOUs"));
         sq.addSelectColumn(Column.getColumn("SSPSPDomainOUs", "*"));
         sq.addSelectColumn(Column.getColumn("ADSMOUDetails", "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("SSPSPDomainOUs", "DOMAIN_NAME"), true));
         sq.addJoin(new Join("SSPSPDomainOUs", "ADSMOUDetails", new String[]{"OU_DISTINGUISHED_NAME"}, new String[]{"DISTINGUISHED_NAME"}, 1));
         if (AuthUtil.getUserCredential() == null) {
            sq.addJoin(new Join("SSPSPDomainOUs", "SSPDirSearchUnauthEnabledDomains", new String[]{"DOMAIN_NAME"}, new String[]{"DOMAIN_NAME"}, 2));
         }

         sq.setCriteria(crit);
         DataObject obj = DBUtil.getPersistence().get(sq);
         if (!obj.isEmpty()) {
            Iterator iterator = obj.getRows("ADSMOUDetails");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               String domainName = (String)r.get("DOMAIN_NAME");
               String ouDN = (String)r.get("DISTINGUISHED_NAME");
               String ouName = (String)r.get("NAME");
               String objGUID = (String)r.get("OBJECT_GUID");
               if (!domainVsOusDetails.has(domainName)) {
                  domainVsOusDetails.put(domainName, new JSONArray());
               }

               JSONArray prevList = (JSONArray)domainVsOusDetails.get(domainName);
               JSONObject jObj = new JSONObject();
               jObj.put("DISTINGUISHED_NAME", ouDN);
               jObj.put("NAME", ouName);
               jObj.put("OBJECT_GUID", objGUID);
               prevList.put(jObj);
            }

            Hashtable domainDNMap = new Hashtable();
            Iterator iteratorx = obj.getRows("SSPSPDomainOUs");

            while (iteratorx.hasNext()) {
               Row r = (Row)iteratorx.next();
               String domainName = (String)r.get("DOMAIN_NAME");
               String ouDN = (String)r.get("OU_DISTINGUISHED_NAME");
               if (!domainDNMap.containsKey(domainName)) {
                  String domainDN = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DEFAULT_NAMING_CONTEXT");
                  domainDNMap.put(domainName, domainDN);
               }

               String domainDN = (String)domainDNMap.get(domainName);
               if (ouDN.equalsIgnoreCase(domainDN)) {
                  if (!domainVsOusDetails.has(domainName)) {
                     domainVsOusDetails.putOpt(domainName, new JSONArray());
                  }

                  JSONArray prevList = (JSONArray)domainVsOusDetails.get(domainName);
                  JSONObject jObj = new JSONObject();
                  jObj.put("DISTINGUISHED_NAME", ouDN);
                  prevList.put(jObj);
               }

               if (!domainVsOus.has(domainName)) {
                  domainVsOus.putOpt(domainName, new ArrayList());
               }

               ArrayList prevList = (ArrayList)domainVsOus.get(domainName);
               prevList.add(ouDN);
            }
         }

         searchProfProp.putOpt("DOMAIN_VS_OUS_DETAILS", domainVsOusDetails);
         searchProfProp.putOpt("DOMAIN_VS_OUS", domainVsOus);
      } catch (Exception var29) {
         logger.log(Level.SEVERE, "Exception in getSearchDomainsAndOus", (Throwable)var29);
      } finally {
         try {
            if (this.session != null && this.session.getAttribute("IS_FROM_SEARCH") != null) {
               this.session.removeAttribute("IS_FROM_SEARCH");
            }
         } catch (Exception var27) {
            logger.log(Level.WARNING, var27.getMessage());
         }
      }
   }

   public static void checkAndDisableSearchProfile(Long spId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSMSearchProfile", "SEARCH_PROFILE_ID"), spId, 0);
         DataObject upDO = DBUtil.getDataObject("ADSMSearchProfile", c);
         Row spRow = upDO.getRow("ADSMSearchProfile");
         String isEnabled = (String)spRow.get("IS_ENABLED");
         if ("1".equals(isEnabled)) {
            Criteria crit = new Criteria(Column.getColumn("SSPSPDomainOUs", "SEARCH_PROFILE_ID"), spId, 0);
            DataObject obj = DBUtil.getDataObject("SSPSPDomainOUs", crit);
            Criteria crit2 = new Criteria(Column.getColumn("SSPSearchProfileVsPolicyMapping", "SEARCH_PROFILE_ID"), spId, 0);
            DataObject obj2 = DBUtil.getDataObject("SSPSearchProfileVsPolicyMapping", crit2);
            if (obj.isEmpty() || obj2.isEmpty()) {
               spRow.set("IS_ENABLED", "0");
               upDO.updateRow(spRow);
               DBUtil.getPersistence().update(upDO);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in checkAndDisableSearchProfile" + var9.getMessage(), (Throwable)var9);
      }
   }

   public static void updateDefaultSearchDomainAndPolicy(Long spId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSPDomainOUs", "SEARCH_PROFILE_ID"), spId, 0);
         DataObject obj = DBUtil.getDataObject("SSPSPDomainOUs", crit);
         if (obj.isEmpty()) {
            JSONObject dns = DomainHandler.getConfiguredDomains();
            Iterator dnsIterator = dns.keys();

            while (dnsIterator.hasNext()) {
               String dn = (String)dnsIterator.next();
               JSONObject p = (JSONObject)dns.get(dn);
               if (p.optString("IS_DEFAULT_DOMAIN").equals("true")) {
                  String domainName = p.optString("DOMAIN_NAME");
                  DataObject addDO = DBUtil.getPersistence().constructDataObject();
                  Row r = new Row("SSPSPDomainOUs");
                  r.set("SEARCH_PROFILE_ID", spId);
                  r.set("DOMAIN_NAME", domainName);
                  r.set("OU_DISTINGUISHED_NAME", dn);
                  addDO.addRow(r);
                  DBUtil.getPersistence().add(addDO);
                  ArrayList dnList = new ArrayList();
                  dnList.add(dn);
                  Hashtable ret = new Hashtable();
                  ret.put(domainName, dnList);
                  JSONArray policyIDs = PolicyHandler.getDomainPolicyIDs(domainName);
                  Boolean isDirSearchEnabled = DBUtil.isRowExist("ADSMSearchProfile", new Criteria(Column.getColumn("ADSMSearchProfile", "IS_ENABLED"), 1, 0));
                  Boolean isOrgChartEnabled = DBUtil.isRowExist(
                     "ADSMSearchProfile", new Criteria(Column.getColumn("ADSMSearchProfile", "ENABLE_OU_CHART"), 1, 0)
                  );
                  setSearchProfilePolicyMap(spId, policyIDs, isDirSearchEnabled, isOrgChartEnabled);
                  break;
               }
            }
         }
      } catch (Exception var15) {
         logger.log(Level.SEVERE, "Exception in updateDefaultSearchDomainAndPolicy" + var15.getMessage(), (Throwable)var15);
      }
   }

   public ArrayList getReportDisplayNames(Integer startRange, Integer endRange) {
      Connection connection = null;
      DataSet dataSet = null;
      ArrayList allAttList = new ArrayList();
      ArrayList uniAttName = new ArrayList();

      try {
         Table baseTable = new Table("ADSMAttributeDetails");
         Table joinTable = new Table("ADSMTotalReports");
         SelectQueryImpl sq = new SelectQueryImpl(baseTable);
         sq.addJoin(new Join(baseTable, joinTable, new String[]{"ATTRIB_ID"}, new String[]{"ATTRIB_ID"}, 2));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_DISP_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_LDAP_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_COLUMN_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "RELATIONAL_TYPE"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "TABLE_NAME"));
         Criteria c = new Criteria(Column.getColumn("ADSMTotalReports", "REPORT_ID"), 10001, 4);
         c = c.and(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"), startRange, 4);
         c = c.and(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"), endRange, 6);
         sq.setCriteria(c);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            String disName = (String)dataSet.getValue("ATTRIB_DISP_NAME");
            String ldapName = (String)dataSet.getValue("ATTRIB_LDAP_NAME");
            if (!uniAttName.contains(disName) && !ldapName.equalsIgnoreCase("msDS-ResultantPSO")) {
               JSONObject prop = new JSONObject();
               prop.put("ATTRIB_ID", (Integer)dataSet.getValue("ATTRIB_ID"));
               prop.put("ATTRIB_DISP_NAME", disName);
               prop.put("ATTRIB_LDAP_NAME", (String)dataSet.getValue("ATTRIB_LDAP_NAME"));
               prop.put("ATTRIB_COLUMN_NAME", (String)dataSet.getValue("ATTRIB_COLUMN_NAME"));
               prop.put("TABLE_NAME", (String)dataSet.getValue("TABLE_NAME"));
               prop.put("RELATIONAL_TYPE", (Integer)dataSet.getValue("RELATIONAL_TYPE"));
               allAttList.add(prop);
               uniAttName.add(disName);
            }
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception in getReportDisplayNames" + var18.getMessage(), (Throwable)var18);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return allAttList;
   }

   public ArrayList getObjectClassValues(Long searchProfileId) {
      ArrayList list = new ArrayList();

      try {
         ArrayList tablesList = new ArrayList();
         tablesList.add("ADSMSearchProfile");
         tablesList.add("SSPSPObjects");
         DataObject dataObject = DBUtil.getPersistence()
            .get(tablesList, new Criteria(Column.getColumn("ADSMSearchProfile", "SEARCH_PROFILE_ID"), searchProfileId, 0));
         Iterator it = dataObject.getRows("SSPSPObjects");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            list.add(r.get("OBJECT_CLASS"));
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getObjectClassValues" + var7.getMessage(), (Throwable)var7);
      }

      return list;
   }

   public JSONObject getSearchBoxProps() {
      return this.getSearchBoxProps(1L, null);
   }

   public JSONObject getSearchBoxPropsForEnabled() {
      Criteria enabledCriteria = new Criteria(Column.getColumn("SSPSPObjects", "IS_ENABLED"), 1, 0);
      return this.getSearchBoxProps(1L, enabledCriteria);
   }

   public JSONObject getSearchBoxProps(Long spId, Criteria isEnabledCriteria) {
      Connection connection = null;
      DataSet dataSet = null;
      JSONObject searchBoxProps = null;

      try {
         Criteria colCri = new Criteria(Column.getColumn("SSPSPSearchCriteria", "SEARCH_PROFILE_ID"), spId, 0);
         colCri = colCri.and(new Criteria(Column.getColumn("SSPSPSearchCriteria", "ATTRIB_LDAP_NAME"), "msDS-ResultantPSO", 1));
         if (isEnabledCriteria != null) {
            colCri = colCri.and(isEnabledCriteria);
         }

         SelectQueryImpl sq = new SelectQueryImpl(new Table("SSPSPSearchCriteria"));
         sq.addSelectColumn(Column.getColumn("SSPSPSearchCriteria", "ATTRIB_DISP_NAME"));
         sq.addSelectColumn(Column.getColumn("SSPSPSearchCriteria", "ATTRIB_ID"));
         sq.addSelectColumn(Column.getColumn("SSPSPSearchCriteria", "PRIORITY"));
         sq.addSelectColumn(Column.getColumn("SSPSPObjects", "OBJECT_CLASS"));
         sq.addSortColumn(new SortColumn(Column.getColumn("SSPSPSearchCriteria", "PRIORITY"), true));
         sq.addJoin(new Join("SSPSPSearchCriteria", "SSPSPObjects", new String[]{"OBJECT_ID"}, new String[]{"OBJECT_ID"}, 1));
         sq.setCriteria(colCri);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);
         searchBoxProps = new JSONObject();
         searchBoxProps.put("searchType", searchType);

         while (dataSet.next()) {
            String objectClass = (String)dataSet.getValue("OBJECT_CLASS");
            JSONArray columnsList = new JSONArray();
            if (searchBoxProps.has(objectClass)) {
               columnsList = searchBoxProps.getJSONObject(objectClass).getJSONArray("SEARCH_COLUMNS");
            }

            JSONObject columnValue = new JSONObject();
            String columnID = String.valueOf(dataSet.getValue("ATTRIB_ID"));
            String columnDispName = (String)dataSet.getValue("ATTRIB_DISP_NAME");
            columnValue.put(columnID, columnDispName);
            columnsList.put(columnValue);
            JSONObject searchObjectClass = new JSONObject();
            searchObjectClass.put("SEARCH_COLUMNS", columnsList);
            searchObjectClass.put("DISPLAY_NAME", supportedObjClassDisp[Arrays.asList(supportedObjClass).indexOf(objectClass)]);
            searchBoxProps.put(objectClass, searchObjectClass);
         }
      } catch (Exception var18) {
         logger.log(Level.SEVERE, "Exception in getSearchBoxProps" + var18.getMessage(), (Throwable)var18);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return searchBoxProps;
   }

   private boolean isUserDomainEligible(Long spId) throws Exception {
      boolean isEligible = false;
      ArrayList forestDomains = DomainHandler.getForestDomainNames();
      if (!forestDomains.isEmpty()) {
         SelectQueryImpl sq = new SelectQueryImpl(new Table("SSPSPDomainOUs"));
         sq.addSelectColumn(Column.getColumn("SSPSPDomainOUs", "*"));
         Criteria crit = new Criteria(Column.getColumn("SSPSPDomainOUs", "SEARCH_PROFILE_ID"), spId, 0);
         crit = crit.and(new Criteria(Column.getColumn("SSPSPDomainOUs", "DOMAIN_NAME"), forestDomains.toArray(new String[forestDomains.size()]), 8));
         sq.setCriteria(crit);
         DataObject obj = DBUtil.getPersistence().get(sq);
         if (!obj.isEmpty()) {
            isEligible = true;
         }
      }

      return isEligible;
   }

   public static void toggleSearchProfileState(Long spId, String toggleTo) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMSearchProfile", "SEARCH_PROFILE_ID"), spId, 0);
         DataObject dataObj = DBUtil.getDataObject("ADSMSearchProfile", crit);
         Row row = dataObj.getFirstRow("ADSMSearchProfile");
         row.set("IS_ENABLED", toggleTo);
         if (toggleTo.equalsIgnoreCase("0")) {
            row.set("ENABLE_OU_CHART", toggleTo);
         }

         dataObj.updateRow(row);
         DBUtil.getPersistence().update(dataObj);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception in toggleSearchProfileState" + var5.getMessage(), (Throwable)var5);
      }
   }

   public static void checkSPDomainsAvailable() {
      try {
         DataObject dataObj = DBUtil.getDataObject("SSPSPDomainOUs", (Criteria)null);
         if (dataObj.isEmpty()) {
            toggleSearchProfileState(1L, "0");
         }
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Exception in checkSPDomainsAvailable" + var1.getMessage(), (Throwable)var1);
      }
   }

   public static void deleteSearchResultAudit(Long genId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMUserReportResult", "REPORT_GENERATION_ID"), genId, 0);
         DBUtil.delete(crit);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in deleteSearchResultAudit" + var2.getMessage(), (Throwable)var2);
      }
   }

   public void fillSearchProfileRow(HttpServletRequest request, Row spRow) {
      Boolean enableOuChart = Boolean.valueOf(request.getParameter("ENABLE_OU_CHART"));
      Boolean hideUnmanagedUsers = Boolean.valueOf(request.getParameter("HIDE_UNMANAGED_USERS"));
      Boolean hideDisabledUsers = Boolean.valueOf(request.getParameter("HIDE_DISABLED_USERS"));
      Boolean showOnLoginPage = Boolean.valueOf(request.getParameter("SHOW_ON_LOGIN_PAGE"));
      Boolean disablePhoto = Boolean.valueOf(request.getParameter("DISABLE_PHOTO"));
      Boolean showJpegphoto = Boolean.valueOf(request.getParameter("SHOW_JPEGPHOTO"));
      Boolean showSameForestUsersOnly = Boolean.valueOf(request.getParameter("SHOW_SAME_FOREST_USERS_ONLY"));
      spRow.set("ENABLE_OU_CHART", enableOuChart ? "1" : "0");
      spRow.set("HIDE_UNMANAGED_USERS", hideUnmanagedUsers ? "1" : "0");
      spRow.set("HIDE_DISABLED_USERS", hideDisabledUsers ? "1" : "0");
      spRow.set("SHOW_ON_LOGIN_PAGE", showOnLoginPage ? "1" : "0");
      spRow.set("DISABLE_PHOTO", disablePhoto ? "1" : "0");
      spRow.set("SHOW_JPEGPHOTO", showJpegphoto ? "1" : "0");
      spRow.set("SHOW_SAME_FOREST_USERS_ONLY", showSameForestUsersOnly ? "1" : "0");
   }

   public void setSearchProfileDetails(HttpServletRequest request) {
      Boolean enableDirSearchPermission = false;

      try {
         JSONObject domainVsOusDetails = new JSONObject(request.getParameter("DOMAIN_VS_OUS_DETAILS"));
         JSONArray selectedPolicyIdArr = new JSONArray(request.getParameter("selectedPolicy"));
         Boolean isEsearchEnabled = Boolean.valueOf(request.getParameter("IS_ENABLED"));
         JSONArray unAuthDomains = new JSONArray(request.getParameter("UNAUTH_ENABLED_DOMAINS"));
         String domainName = AuthUtil.getUserCredential().getDomainName();
         if ("ADSelfService Plus Authentication".equals(domainName)) {
            enableDirSearchPermission = isEsearchEnabled;
         } else {
            JSONObject savedSearchProfile = getInstance().getSearchProfileDetails(1L);
            String isEnabled = savedSearchProfile.optString("IS_ENABLED", null);
            JSONObject savedDomainVsOusDetails = savedSearchProfile.getJSONObject("DOMAIN_VS_OUS_DETAILS");
            JSONArray savedMappedPolicy = savedSearchProfile.getJSONArray("MAPPED_POLICY");
            ArrayList policyIds = PolicyHandler.getPolicyIds();
            JSONArray finalMappedPolicy = new JSONArray();
            Long loggedInUserPolicyId = (Long)request.getSession().getAttribute("POLICY_ID");
            if ("1".equals(isEnabled)) {
               for (int i = 0; i < savedMappedPolicy.length(); i++) {
                  Long policyId = savedMappedPolicy.getLong(i);
                  if (!policyIds.contains(policyId)) {
                     finalMappedPolicy.put(policyId);
                  }
               }
            }

            for (int ix = 0; ix < selectedPolicyIdArr.length(); ix++) {
               Long policyId = selectedPolicyIdArr.getLong(ix);
               if (policyIds.contains(policyId)) {
                  finalMappedPolicy.put(policyId);
                  if (policyId.equals(loggedInUserPolicyId)) {
                     enableDirSearchPermission = true;
                  }
               }
            }

            selectedPolicyIdArr = finalMappedPolicy;
            if ("1".equals(isEnabled)) {
               savedDomainVsOusDetails.remove(domainName);
            } else {
               savedDomainVsOusDetails = new JSONObject();
            }

            if (isEsearchEnabled && domainVsOusDetails.has(domainName)) {
               savedDomainVsOusDetails.put(domainName, domainVsOusDetails.get(domainName));
            }

            domainVsOusDetails = savedDomainVsOusDetails;
            isEsearchEnabled = savedDomainVsOusDetails.length() > 0;
            enableDirSearchPermission = enableDirSearchPermission & isEsearchEnabled;
         }

         JSONObject user = new JSONObject(request.getParameter("user"));
         JSONObject contact = new JSONObject(request.getParameter("contact"));
         JSONObject group = new JSONObject(request.getParameter("group"));
         Hashtable objClass = new Hashtable();
         objClass.put("USER", user);
         objClass.put("CONTACT", contact);
         objClass.put("GROUP", group);
         Long spId = Long.parseLong(request.getParameter("SEARCH_PROFILE_ID"));
         Criteria c = new Criteria(Column.getColumn("ADSMSearchProfile", "SEARCH_PROFILE_ID"), spId, 0);
         DataObject upDO = DBUtil.getDataObject("ADSMSearchProfile", c);
         Row spRow = upDO.getRow("ADSMSearchProfile");
         String showJPEG = Boolean.valueOf(request.getParameter("SHOW_JPEGPHOTO")) ? "1" : "0";
         if (!((String)spRow.get("SHOW_JPEGPHOTO")).equalsIgnoreCase(showJPEG)) {
            try {
               String productHome = System.getProperty("product.home");
               if (productHome == null) {
                  productHome = System.getProperty("server.home");
               }

               String fileName = productHome
                  + File.separator
                  + "webapps"
                  + File.separator
                  + "adssp"
                  + File.separator
                  + "temp"
                  + File.separator
                  + "photos"
                  + File.separator;
               FileUtils.deleteDirectory(new File(fileName));
            } catch (Exception var41) {
               logger.log(Level.SEVERE, "Exception in setSearchProfileDetails" + var41.getMessage(), (Throwable)var41);
            }
         }

         this.fillSearchProfileRow(request, spRow);
         spRow.set("IS_ENABLED", isEsearchEnabled ? "1" : "0");
         this.setSearchDomainsAndOus(domainVsOusDetails, spId);
         this.setDSUnAuthDomain(unAuthDomains, spId);
         Long loginId = (Long)request.getSession().getAttribute("ADMP_SESSION_LOGIN_ID");
         if (ADSSPRoleHandler.isDomainUser(loginId)) {
            spRow.set("SHOW_ON_LOGIN_PAGE", DBUtil.isRowExist("SSPDirSearchUnauthEnabledDomains", null) ? "1" : "0");
         }

         upDO.updateRow(spRow);
         DBUtil.getPersistence().update(upDO);
         DataObject addDO = DBUtil.getPersistence().constructDataObject();
         Set<String> keys = objClass.keySet();
         DataObject spObjectsDO = DBUtil.getDataObject("SSPSPObjects", (Criteria)null);

         for (String key : keys) {
            JSONObject obj = (JSONObject)objClass.get(key);
            JSONArray spDisplayColumnDetails = obj.getJSONArray("SEL_DIS_COLS_DET");
            JSONArray spSearchCriteriaDetails = obj.getJSONArray("SEL_SEA_CRIS_DET");
            String isObjEnabled = obj.optString("IS_OBJECT_ENABLED", null);
            Long objId = obj.getLong("OBJECT_ID");
            Criteria crit = new Criteria(Column.getColumn("SSPSPObjects", "OBJECT_ID"), objId, 0);
            Row rObj = spObjectsDO.getRow("SSPSPObjects", crit);
            rObj.set("IS_ENABLED", isObjEnabled);
            spObjectsDO.updateRow(rObj);
            Criteria delDispCrit = new Criteria(Column.getColumn("SSPSPDisplayColumn", "OBJECT_ID"), objId, 0);
            delDispCrit = delDispCrit.and(new Criteria(Column.getColumn("SSPSPDisplayColumn", "SEARCH_PROFILE_ID"), spId, 0));
            DBUtil.delete(delDispCrit);

            for (int ixx = 0; ixx < spDisplayColumnDetails.length(); ixx++) {
               JSONObject spDispColDetail = spDisplayColumnDetails.getJSONObject(ixx);
               Row rDC = new Row("SSPSPDisplayColumn");
               rDC.set("SEARCH_PROFILE_ID", spId);
               rDC.set("OBJECT_ID", objId);
               rDC.set("ATTRIB_ID", spDispColDetail.get("ATTRIB_ID"));
               rDC.set("ATTRIB_LDAP_NAME", spDispColDetail.optString("ATTRIB_LDAP_NAME", null));
               rDC.set("ATTRIB_DISP_NAME", spDispColDetail.optString("ATTRIB_DISP_NAME", null));
               rDC.set("PRIORITY", spDispColDetail.optString("PRIORITY", null));
               addDO.addRow(rDC);
            }

            Criteria delSearchCrit = new Criteria(Column.getColumn("SSPSPSearchCriteria", "OBJECT_ID"), objId, 0);
            delSearchCrit = delSearchCrit.and(new Criteria(Column.getColumn("SSPSPSearchCriteria", "SEARCH_PROFILE_ID"), spId, 0));
            DBUtil.delete(delSearchCrit);

            for (int ixx = 0; ixx < spSearchCriteriaDetails.length(); ixx++) {
               Object object = spSearchCriteriaDetails.get(ixx);
               if (object instanceof JSONObject) {
                  JSONObject spSearchCritDetail = (JSONObject)object;
                  String ldapName = spSearchCritDetail.optString("ATTRIB_LDAP_NAME", null);
                  Row rSC = new Row("SSPSPSearchCriteria");
                  rSC.set("SEARCH_PROFILE_ID", spId);
                  rSC.set("OBJECT_ID", objId);
                  rSC.set("ATTRIB_ID", spSearchCritDetail.get("ATTRIB_ID"));
                  rSC.set("ATTRIB_LDAP_NAME", ldapName);
                  rSC.set("ATTRIB_DISP_NAME", spSearchCritDetail.get("ATTRIB_DISP_NAME"));
                  rSC.set("LDAP_CRITERIA", "(" + ldapName + "=%searchString%)");
                  rSC.set("PRIORITY", spSearchCritDetail.get("PRIORITY"));
                  addDO.addRow(rSC);
               }
            }
         }

         DBUtil.getPersistence().update(spObjectsDO);
         DBUtil.getPersistence().add(addDO);
         setSearchProfilePolicyMap(spId, selectedPolicyIdArr, isEsearchEnabled, Boolean.valueOf(request.getParameter("ENABLE_OU_CHART")));
      } catch (Exception var42) {
         logger.log(Level.SEVERE, "Exception in setSearchProfileDetails" + var42.getMessage(), (Throwable)var42);
      } finally {
         PrivilegeAuthorizer.Handler.addOrRemoveDirSearchPermission(request, enableDirSearchPermission);
         if (enableDirSearchPermission) {
            PrivilegeAuthorizer.Handler.addOrRemovePermission(
               request, PrivilegeAuthorizer.PERMISSION.DIR_ORG_CHART, Boolean.valueOf(request.getParameter("ENABLE_OU_CHART"))
            );
         }
      }
   }

   public void setSearchDomainsAndOus(JSONObject domainVsOusDetails, Long spId) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPSPDomainOUs", "SEARCH_PROFILE_ID"), spId, 0);
         DBUtil.delete(c);
         DataObject addDO = DBUtil.getPersistence().constructDataObject();
         Iterator<String> keys = domainVsOusDetails.keys();

         while (keys.hasNext()) {
            String domainName = keys.next();
            JSONObject ouDetailsObject = domainVsOusDetails.getJSONObject(domainName);
            JSONArray ouDetails = ouDetailsObject.getJSONArray("OU_DN_LIST");

            for (int i = 0; i < ouDetails.length(); i++) {
               Row r = new Row("SSPSPDomainOUs");
               r.set("SEARCH_PROFILE_ID", spId);
               r.set("DOMAIN_NAME", domainName);
               r.set("OU_DISTINGUISHED_NAME", ouDetails.get(i));
               addDO.addRow(r);
            }
         }

         DBUtil.getPersistence().add(addDO);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception in setSearchDomainsAndOus" + var11.getMessage(), (Throwable)var11);
      }
   }

   public static void setSearchProfilePolicyMap(Long spId, JSONArray policyIdArr, Boolean isDirSearchEnabled, Boolean isOrgChartEnabled) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPSearchProfileVsPolicyMapping", "SEARCH_PROFILE_ID"), spId, 0);
         DBUtil.delete(c);
         DataObject addDO = DBUtil.getPersistence().constructDataObject();
         List<Long> policyIdsList = new ArrayList<>();

         for (int i = 0; i < policyIdArr.length(); i++) {
            Row r = new Row("SSPSearchProfileVsPolicyMapping");
            r.set("SEARCH_PROFILE_ID", spId);
            Integer policyId = policyIdArr.getInt(i);
            r.set("POLICY_ID", policyId.longValue());
            addDO.addRow(r);
            policyIdsList.add(policyId.longValue());
         }

         DBUtil.getPersistence().add(addDO);
         if (!isDirSearchEnabled) {
            PrivilegeAuthorizer.Handler.removeDirSearchAccess();
         } else {
            PrivilegeAuthorizer.Handler.removeDirSearchAccess();
            PrivilegeAuthorizer.Handler.setPrivilegeAccess(PrivilegeAuthorizer.PERMISSION.DIR_SEARCH, policyIdsList, isDirSearchEnabled);
            PrivilegeAuthorizer.Handler.setPrivilegeAccess(PrivilegeAuthorizer.PERMISSION.DIR_ORG_CHART, policyIdsList, isOrgChartEnabled);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in setSearchProfilePolicyMap" + var10.getMessage(), (Throwable)var10);
      }
   }

   public JSONArray getSearchProfilePolicyId(Long spId) {
      JSONArray policyIdArr = new JSONArray();

      try {
         Criteria c = new Criteria(Column.getColumn("SSPSearchProfileVsPolicyMapping", "SEARCH_PROFILE_ID"), spId, 0);
         DataObject dataObject = DBUtil.getDataObject("SSPSearchProfileVsPolicyMapping", c);
         Iterator it = dataObject.getRows("SSPSearchProfileVsPolicyMapping");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            policyIdArr.put(r.get("POLICY_ID"));
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception in getSearchProfilePolicyId" + var7.getMessage(), (Throwable)var7);
      }

      return policyIdArr;
   }

   public Long getPolicySearchProfileId(Long policyId) {
      Long searchProfileId = null;

      try {
         Criteria c = new Criteria(Column.getColumn("SSPSearchProfileVsPolicyMapping", "POLICY_ID"), policyId, 0);
         DataObject dataObject = DBUtil.getDataObject("SSPSearchProfileVsPolicyMapping", c);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("SSPSearchProfileVsPolicyMapping");
            searchProfileId = (Long)r.get("SEARCH_PROFILE_ID");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getPolicySearchProfileId" + var6.getMessage(), (Throwable)var6);
      }

      return searchProfileId;
   }

   public static List getUnAuthDomains(Long searchProfileId, JSONArray domainList) {
      List unAuthDomainList = new ArrayList();

      try {
         ArrayList<String> allowedDomainList = DomainHandler.getAllowedDomainList(AuthUtil.getUserCredential().getLoginId());
         Criteria unauthDomainCriteria = new Criteria(Column.getColumn("SSPDirSearchUnauthEnabledDomains", "DOMAIN_NAME"), allowedDomainList.toArray(), 8);
         unauthDomainCriteria = unauthDomainCriteria.and(
            new Criteria(Column.getColumn("SSPDirSearchUnauthEnabledDomains", "SEARCH_PROFILE_ID"), searchProfileId, 0)
         );
         DataObject unAuthDO = DBUtil.getDataObject("SSPDirSearchUnauthEnabledDomains", unauthDomainCriteria);
         if (!unAuthDO.isEmpty()) {
            Iterator<Row> unAuthRows = unAuthDO.getRows("SSPDirSearchUnauthEnabledDomains");

            while (unAuthRows.hasNext()) {
               Row unAuthRow = unAuthRows.next();
               String domainName = (String)unAuthRow.get("DOMAIN_NAME");
               unAuthDomainList.add(domainName);
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in getUnAuthDomains" + var9.getMessage(), (Throwable)var9);
      }

      return getUnAuthDomainDisplayName(domainList, unAuthDomainList);
   }

   public void setDSUnAuthDomain(JSONArray unAuthDomains, Long spId) {
      try {
         ArrayList<String> allowedDomainList = DomainHandler.getAllowedDomainList(AuthUtil.getUserCredential().getLoginId());
         Criteria unauthDomainCriteria = new Criteria(Column.getColumn("SSPDirSearchUnauthEnabledDomains", "SEARCH_PROFILE_ID"), spId, 0);
         unauthDomainCriteria = unauthDomainCriteria.and(
            new Criteria(Column.getColumn("SSPDirSearchUnauthEnabledDomains", "DOMAIN_NAME"), allowedDomainList.toArray(), 8)
         );
         DataObject dataObject = DBUtil.getDataObject("SSPDirSearchUnauthEnabledDomains", unauthDomainCriteria);
         Criteria deleteCriteria = new Criteria(Column.getColumn("SSPDirSearchUnauthEnabledDomains", "DOMAIN_NAME"), allowedDomainList.toArray(), 8);
         dataObject.deleteRows("SSPDirSearchUnauthEnabledDomains", deleteCriteria);

         for (int unAuthIndex = 0; unAuthIndex < unAuthDomains.length(); unAuthIndex++) {
            String domainName = unAuthDomains.optString(unAuthIndex);
            if (allowedDomainList.contains(domainName)) {
               Row unAuthRow = new Row("SSPDirSearchUnauthEnabledDomains");
               unAuthRow.set("SEARCH_PROFILE_ID", spId);
               unAuthRow.set("DOMAIN_NAME", domainName);
               dataObject.addRow(unAuthRow);
            }
         }

         DBUtil.getPersistence().update(dataObject);
      } catch (Exception var10) {
         logger.log(Level.SEVERE, "Exception in setDSUNAuthDomain" + var10.getMessage(), (Throwable)var10);
      }
   }

   private static List getUnAuthDomainDisplayName(JSONArray domainList, List unauthDomainList) {
      try {
         List unAuthDN = new ArrayList();

         for (int i = 0; i < domainList.length(); i++) {
            String name = (String)((JSONObject)domainList.get(i)).get("DOMAIN_NAME");
            String domainDisplayName = (String)((JSONObject)domainList.get(i)).get("DOMAIN_DISPLAY_NAME");
            if (unauthDomainList.contains(name)) {
               unAuthDN.add(domainDisplayName);
            }
         }

         return unAuthDN;
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in getUnAuthDomainDisplayName" + var6.getMessage(), (Throwable)var6);
         return null;
      }
   }

   public static ArrayList getParentOUs(ArrayList ouList) {
      ArrayList list = (ArrayList)ouList.clone();

      for (int i = 0; i < list.size(); i++) {
         String ouName1 = ((String)list.get(i)).toLowerCase();

         for (int j = i + 1; j < list.size(); j++) {
            String ouName2 = ((String)list.get(j)).toLowerCase();
            if (ouName1.endsWith(ouName2)) {
               list.remove(i);
               i--;
               break;
            }

            if (ouName2.endsWith(ouName1)) {
               list.remove(j);
               i--;
               break;
            }
         }
      }

      return list;
   }

   public static DirectoryObject getDirectoryObject(String domainName, Long loginId, String rootPath, ArrayList ouList, String isGuidPassed) throws Exception {
      DirectoryObject object = null;

      try {
         if (ouList != null && ouList.size() != 0) {
            object = new DirectoryObject();
            ArrayList ous = getParentOUs(ouList);
            ArrayList ouProps = OUUtil.getOUProps(domainName, ous);
            Properties childs = new Properties();

            for (int i = 0; i < ouProps.size(); i++) {
               Properties properties = (Properties)ouProps.get(i);
               DirectoryObject child = new DirectoryObject();
               child.setName(properties.getProperty("OU_NAME"));
               child.setRelativeName(properties.getProperty("DISTINGUISHED_NAME"));
               child.setGuid(properties.getProperty("OBJECT_GUID"));
               child.setObjectClass("organizationalUnit");
               child.setIsLeaf(false);
               child.setIsContainer(true);
               String key = isGuidPassed.equalsIgnoreCase("true") ? properties.getProperty("OBJECT_GUID") : properties.getProperty("DISTINGUISHED_NAME");
               childs.put(key, child);
            }

            object.setName(domainName);
            object.setRelativeName(rootPath);
            object.setObjectClass("domainDNS");
            object.setChildObjects(childs);
            object.setIsLeaf(false);
            object.setIsContainer(true);
         } else {
            object = (DirectoryObject)ADHandler.getDomainObject(domainName, loginId, rootPath, isGuidPassed);
         }

         return object;
      } catch (Exception var13) {
         logger.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var13);
         throw new Exception(var13.getMessage());
      }
   }

   public static DirectoryObject getObject(DirectoryObject object, String dn) {
      Properties childObjects = object.getChildObjects();
      DirectoryObject ret = null;
      if (childObjects != null) {
         Enumeration enumeration = childObjects.keys();

         while (enumeration.hasMoreElements()) {
            String key = (String)enumeration.nextElement();
            DirectoryObject obj = (DirectoryObject)childObjects.get(key);
            if (key.equalsIgnoreCase(dn)) {
               return obj;
            }

            ret = getObject(obj, dn);
            if (ret != null) {
               return ret;
            }
         }
      }

      return ret;
   }

   public static void getDirectoryObject(DirectoryObject object, String dn, Properties selectedDomain, Long loginId, String isGuidPassed) {
      try {
         DirectoryObject directoryObject = getObject(object, dn);
         if (directoryObject != null && directoryObject.getChildObjects() == null) {
            DirectoryObject childObject = (DirectoryObject)ADHandler.getDomainObject(selectedDomain.getProperty("DOMAIN_NAME"), loginId, dn, isGuidPassed);
            directoryObject.setChildObjects(childObject.getChildObjects());
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var7);
      }
   }

   public static HashSet<String> getOpenNodes(Set<String> selOUs) {
      return new HashSet<>(getOpenNodes(new ArrayList<>(selOUs)));
   }

   public static ArrayList<String> getOpenNodes(ArrayList<String> selOUs) {
      ArrayList<String> openNode = new ArrayList<>();

      try {
         if (selOUs == null) {
            return openNode;
         }

         for (String dN : selOUs) {
            String[] dNArr = dN.split("OU=");
            if (dNArr.length > 2) {
               int cI = dN.length();

               for (int j = 2; j < dNArr.length; j++) {
                  int ouIndex = dN.lastIndexOf("OU=", cI);
                  String dNStr = dN.substring(ouIndex, dN.length());
                  if (!openNode.contains(dNStr)) {
                     openNode.add(dNStr);
                  }

                  cI = ouIndex - 1;
               }
            }
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var9);
      }

      return openNode;
   }

   static {
      try {
         searchType.put("contains", "adssp.login.esearch.txt_contains");
         searchType.put("startsWith", "adssp.login.esearch.txt_startswith");
         searchType.put("endsWith", "adssp.login.esearch.txt_endswith");
         searchType.put("equal", "adssp.login.esearch.txt_equals");
      } catch (Exception var1) {
         logger.log(Level.SEVERE, "Exception in static block:DirectorySearchHandler" + var1.getMessage(), (Throwable)var1);
      }
   }
}
