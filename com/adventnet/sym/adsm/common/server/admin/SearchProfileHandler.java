package com.adventnet.sym.adsm.common.server.admin;

import com.adventnet.authentication.Credential;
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
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.model.DirectoryObjectAPI;
import com.adventnet.sym.adsm.common.server.model.ObjectClass;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.licensing.LicenseUtil;
import java.io.File;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.io.FileUtils;

public class SearchProfileHandler {
   private static Logger logger = Logger.getLogger(SearchProfileHandler.class.getName());
   private static SearchProfileHandler handler = null;
   public static String[] supportedObjClass = new String[]{"user", "contact", "group"};
   public static String[] supportedObjTxt = new String[]{"adssp.admin.common.text.users", "adssp.admin.common.text.contacts", "adssp.admin.common.text.groups"};

   public static SearchProfileHandler getInstance() {
      if (handler == null) {
         synchronized (SearchProfileHandler.class) {
            if (handler == null) {
               handler = new SearchProfileHandler();
            }
         }
      }

      return handler;
   }

   private SearchProfileHandler() {
   }

   public Boolean isSearchProfileEnabled(Long spId) {
      String isEnabled = "";
      if (LicenseUtil.isDirUpdPurchased()) {
         isEnabled = this.getReqValues("IS_ENABLED", spId);
      }

      return "1".equals(isEnabled);
   }

   public Boolean isOrgChartEnabled(Long spId) {
      String isEnabled = "";
      if (LicenseUtil.isDirUpdPurchased()) {
         isEnabled = this.getReqValues("ENABLE_OU_CHART", spId);
      }

      return "1".equals(isEnabled);
   }

   public String getReqValues(String columnName, Long spId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSMSearchProfile", "SEARCH_PROFILE_ID"), spId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSMSearchProfile", c);
         if (!dO.isEmpty()) {
            Row r = dO.getRow("ADSMSearchProfile");
            return (String)r.get(columnName);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return null;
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

   public Hashtable getSearchProfileDetails(Long spId) {
      Hashtable hashtable = new Hashtable();

      try {
         ArrayList tablesList = new ArrayList();
         tablesList.add("ADSMSearchProfile");
         tablesList.add("SSPSPObjects");
         Criteria spC = new Criteria(Column.getColumn("ADSMSearchProfile", "SEARCH_PROFILE_ID"), spId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get(tablesList, spC);
         Criteria colCri = new Criteria(Column.getColumn("SSPSPSearchCriteria", "SEARCH_PROFILE_ID"), spId, 0);
         colCri = colCri.and(new Criteria(Column.getColumn("SSPSPSearchCriteria", "ATTRIB_LDAP_NAME"), "msDS-ResultantPSO", 1));
         SelectQueryImpl sq = new SelectQueryImpl(new Table("SSPSPSearchCriteria"));
         sq.addSelectColumn(Column.getColumn("SSPSPSearchCriteria", "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("SSPSPSearchCriteria", "PRIORITY"), true));
         sq.setCriteria(colCri);
         DataObject sCDObj = CommonUtil.getPersistence().get(sq);
         colCri = new Criteria(Column.getColumn("SSPSPDisplayColumn", "SEARCH_PROFILE_ID"), spId, 0);
         sq = new SelectQueryImpl(new Table("SSPSPDisplayColumn"));
         sq.addSelectColumn(Column.getColumn("SSPSPDisplayColumn", "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("SSPSPDisplayColumn", "PRIORITY"), true));
         sq.setCriteria(colCri);
         DataObject dCDObj = CommonUtil.getPersistence().get(sq);
         Row row = dataObject.getRow("ADSMSearchProfile");
         hashtable.put("SEARCH_PROFILE_ID", row.get("SEARCH_PROFILE_ID"));
         hashtable.put("SEARCH_PROFILE_NAME", row.get("SEARCH_PROFILE_NAME"));
         hashtable.put("IS_ENABLED", row.get("IS_ENABLED"));
         hashtable.put("SHOW_ON_LOGIN_PAGE", row.get("SHOW_ON_LOGIN_PAGE"));
         if (!this.isSearchProfileEnabled(spId)) {
            hashtable.put("IS_ENABLED", "0");
            hashtable.put("SHOW_ON_LOGIN_PAGE", "0");
         }

         hashtable.put("ENABLE_OU_CHART", row.get("ENABLE_OU_CHART"));
         if (!this.isOrgChartEnabled(spId)) {
            hashtable.put("ENABLE_OU_CHART", "0");
         }

         hashtable.put("DISABLE_PHOTO", row.get("DISABLE_PHOTO"));
         hashtable.put("SHOW_JPEGPHOTO", row.get("SHOW_JPEGPHOTO"));
         hashtable.put("HIDE_DISABLED_USERS", row.get("HIDE_DISABLED_USERS"));
         hashtable.put("HIDE_UNMANAGED_USERS", row.get("HIDE_UNMANAGED_USERS"));
         hashtable.put("SHOW_SAME_FOREST_USERS_ONLY", row.get("SHOW_SAME_FOREST_USERS_ONLY"));
         Iterator iterator = dataObject.getRows("SSPSPObjects");

         while (iterator.hasNext()) {
            Properties objProp = new Properties();
            Row objRow = (Row)iterator.next();
            Long objId = (Long)objRow.get("OBJECT_ID");
            String obj = (String)objRow.get("OBJECT_CLASS");
            String isObjEn = (String)objRow.get("IS_ENABLED");
            ArrayList dCs = new ArrayList();
            ArrayList dCDetails = new ArrayList();
            Criteria c = new Criteria(Column.getColumn("SSPSPDisplayColumn", "OBJECT_ID"), objId, 0);
            Iterator it = dCDObj.getRows("SSPSPDisplayColumn", c);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String disName = (String)r.get("ATTRIB_DISP_NAME");
               dCs.add(disName);
               Properties prop = new Properties();
               prop.put("ATTRIB_ID", r.get("ATTRIB_ID"));
               prop.put("ATTRIB_LDAP_NAME", r.get("ATTRIB_LDAP_NAME"));
               prop.put("ATTRIB_DISP_NAME", disName);
               prop.put("PRIORITY", r.get("PRIORITY"));
               dCDetails.add(prop);
            }

            ArrayList sCs = new ArrayList();
            ArrayList sCDetails = new ArrayList();
            c = new Criteria(Column.getColumn("SSPSPSearchCriteria", "OBJECT_ID"), objId, 0);
            Iterator itx = sCDObj.getRows("SSPSPSearchCriteria", c);

            while (itx.hasNext()) {
               Row r = (Row)itx.next();
               String disName = (String)r.get("ATTRIB_DISP_NAME");
               sCs.add(disName);
               Properties prop = new Properties();
               prop.put("ATTRIB_ID", r.get("ATTRIB_ID"));
               prop.put("ATTRIB_LDAP_NAME", r.get("ATTRIB_LDAP_NAME"));
               prop.put("ATTRIB_DISP_NAME", disName);
               prop.put("LDAP_CRITERIA", r.get("LDAP_CRITERIA"));
               prop.put("PRIORITY", r.get("PRIORITY"));
               sCDetails.add(prop);
            }

            objProp.put("OBJECT_LDAP_CRITERIA", objRow.get("LDAP_CRITERIA"));
            objProp.put("IS_OBJECT_ENABLED", isObjEn);
            objProp.put("SEL_DIS_COLS", dCs);
            objProp.put("SEL_SEA_CRIS", sCs);
            objProp.put("SEL_DIS_COLS_DET", dCDetails);
            objProp.put("SEL_SEA_CRIS_DET", sCDetails);
            hashtable.put(obj, objProp);
         }

         hashtable.put("ALL_OBJECT_ATTRIBUTES", this.getAllAttributes(new String[]{"user", "contact", "group"}));
         this.getSearchDomainsAndOus(hashtable, spId);
      } catch (Exception var26) {
         var26.printStackTrace();
      }

      return hashtable;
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
         var7.printStackTrace();
      }

      return objAttributes;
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
               Properties prop = new Properties();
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

         dataSet.close();
      } catch (Exception var27) {
         var27.printStackTrace();
      } finally {
         if (dataSet != null) {
            try {
               dataSet.close();
            } catch (Exception var26) {
               var26.printStackTrace();
            }
         }

         if (connection != null) {
            try {
               connection.close();
            } catch (Exception var25) {
               var25.printStackTrace();
            }
         }
      }

      return allAttList;
   }

   public void getSearchDomainsAndOus(Hashtable hash, Long spId) {
      try {
         ArrayList domainList = new ArrayList();
         ArrayList ouList = new ArrayList();
         Hashtable domainVsOus = new Hashtable();
         ArrayList forestDomains = new ArrayList();
         String showOnlyForestUsers = this.getReqValues("SHOW_SAME_FOREST_USERS_ONLY", spId);
         Credential cred = AuthUtil.getUserCredential();
         if (showOnlyForestUsers.equals("1") && cred != null) {
            Long loggedOnLoginId = cred.getLoginId();
            String loggedInDomainName = DomainHandler.getDomainName(loggedOnLoginId);
            if (loggedInDomainName != null) {
               forestDomains = DomainHandler.getForestDomainNames(
                  DomainHandler.getDomainData("DOMAIN_NAME", loggedInDomainName, "ROOT_DOMAIN_NAMING_CONTEXT"), loggedOnLoginId
               );
            }
         }

         Criteria crit = new Criteria(Column.getColumn("SSPSPDomainOUs", "SEARCH_PROFILE_ID"), spId, 0);
         if (!forestDomains.isEmpty()) {
            crit = crit.and(new Criteria(Column.getColumn("SSPSPDomainOUs", "DOMAIN_NAME"), forestDomains.toArray(new String[forestDomains.size()]), 8));
         }

         SelectQueryImpl sq = new SelectQueryImpl(new Table("SSPSPDomainOUs"));
         sq.addSelectColumn(Column.getColumn("SSPSPDomainOUs", "*"));
         sq.addSortColumn(new SortColumn(Column.getColumn("SSPSPDomainOUs", "DOMAIN_NAME"), true));
         sq.setCriteria(crit);
         DataObject obj = CommonUtil.getPersistence().get(sq);
         if (!obj.isEmpty()) {
            Iterator iterator = obj.getRows("SSPSPDomainOUs");

            while (iterator.hasNext()) {
               Row r = (Row)iterator.next();
               String domainName = (String)r.get("DOMAIN_NAME");
               String ouDN = (String)r.get("OU_DISTINGUISHED_NAME");
               if (!domainList.contains(domainName)) {
                  if (ouList.size() > 0) {
                     domainVsOus.put((String)domainList.get(domainList.size() - 1), ouList);
                  }

                  domainList.add(domainName);
                  ouList = new ArrayList();
               }

               ouList.add(ouDN);
            }

            if (ouList.size() > 0) {
               domainVsOus.put((String)domainList.get(domainList.size() - 1), ouList);
            }

            hash.put("DOMAIN_VS_OUS", domainVsOus);
         } else if (showOnlyForestUsers.equals("0")) {
            this.updateDefaultValues(hash, spId);
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }
   }

   public void setSearchProfileDetails(HttpServletRequest request) {
      try {
         Long spId = 1L;
         Criteria c = new Criteria(Column.getColumn("ADSMSearchProfile", "SEARCH_PROFILE_ID"), spId, 0);
         DataObject upDO = CommonUtil.getPersistence().get("ADSMSearchProfile", c);
         Row spRow = upDO.getRow("ADSMSearchProfile");
         c = new Criteria(Column.getColumn("SSPSPObjects", "SEARCH_PROFILE_ID"), spId, 0);
         DataObject oCUDO = CommonUtil.getPersistence().get("SSPSPObjects", c);
         Long isEnabled = request.getParameter("ENABLE_EMPLOYEE_SEARCH") != null ? 1L : 0L;
         if (isEnabled.equals(1L)) {
            DataObject addDO = CommonUtil.getPersistence().constructDataObject();

            for (String obj : supportedObjClass) {
               String isObjEn = request.getParameter(obj + "_search") != null ? "1" : "0";
               Criteria crit = new Criteria(Column.getColumn("SSPSPObjects", "OBJECT_CLASS"), obj, 0);
               Row rObj = oCUDO.getRow("SSPSPObjects", crit);
               Long objId = (Long)rObj.get("OBJECT_ID");
               rObj.set("IS_ENABLED", isObjEn);
               oCUDO.updateRow(rObj);
               if (isObjEn.equals("1")) {
                  CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("SSPSPDisplayColumn", "OBJECT_ID"), objId, 0));
                  String[] selDisCols = request.getParameter(obj + "_DC_SEL").split(",");
                  int priority = 1;

                  for (String selDC : selDisCols) {
                     selDC = selDC.replaceAll("%2C", ",");
                     String[] vals = selDC.split(";;;");
                     Row rDC = new Row("SSPSPDisplayColumn");
                     rDC.set("SEARCH_PROFILE_ID", spId);
                     rDC.set("OBJECT_ID", objId);
                     rDC.set("ATTRIB_ID", Integer.parseInt(vals[0]));
                     rDC.set("ATTRIB_LDAP_NAME", vals[1]);
                     rDC.set("ATTRIB_DISP_NAME", vals[2]);
                     rDC.set("PRIORITY", priority++);
                     addDO.addRow(rDC);
                  }

                  CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("SSPSPSearchCriteria", "OBJECT_ID"), objId, 0));
                  String[] selSeaCri = request.getParameter(obj + "_SC_SEL").split(",");
                  priority = 1;

                  for (String selSC : selSeaCri) {
                     String[] vals = selSC.split(";;;");
                     Row rSC = new Row("SSPSPSearchCriteria");
                     rSC.set("SEARCH_PROFILE_ID", spId);
                     rSC.set("OBJECT_ID", objId);
                     rSC.set("ATTRIB_ID", Integer.parseInt(vals[0]));
                     rSC.set("ATTRIB_LDAP_NAME", vals[1]);
                     rSC.set("ATTRIB_DISP_NAME", vals[2]);
                     rSC.set("LDAP_CRITERIA", "(" + vals[1] + "=%searchString%)");
                     rSC.set("PRIORITY", priority++);
                     addDO.addRow(rSC);
                  }
               }
            }

            this.setSearchDomainsAndOus(request, addDO, spId);
            CommonUtil.getPersistence().add(addDO);
         }

         String showJPEG = request.getParameter("SHOW_JPEGPHOTO") != null ? "1" : "0";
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
            } catch (Exception var26) {
               var26.printStackTrace();
            }
         }

         spRow.set("SHOW_ON_LOGIN_PAGE", request.getParameter("SHOW_ON_LOGIN_PAGE") != null ? "1" : "0");
         spRow.set("ENABLE_OU_CHART", request.getParameter("ENABLE_OU_CHART") != null ? "1" : "0");
         spRow.set("DISABLE_PHOTO", request.getParameter("DISABLE_PHOTO") != null ? "1" : "0");
         spRow.set("SHOW_JPEGPHOTO", request.getParameter("SHOW_JPEGPHOTO") != null ? "1" : "0");
         spRow.set("HIDE_DISABLED_USERS", request.getParameter("HIDE_DISABLED_USERS") != null ? "1" : "0");
         spRow.set("HIDE_UNMANAGED_USERS", request.getParameter("HIDE_UNMANAGED_USERS") != null ? "1" : "0");
         spRow.set("SHOW_SAME_FOREST_USERS_ONLY", request.getParameter("SHOW_SAME_FOREST_USERS_ONLY") != null ? "1" : "0");
         spRow.set("IS_ENABLED", isEnabled.toString());
         upDO.updateRow(spRow);
         CommonUtil.getPersistence().update(upDO);
         CommonUtil.getPersistence().update(oCUDO);
      } catch (Exception var27) {
         var27.printStackTrace();
      }
   }

   public void setSearchDomainsAndOus(HttpServletRequest request, DataObject obj, Long spId) {
      new Hashtable();

      try {
         Criteria c = new Criteria(Column.getColumn("SSPSPDomainOUs", "SEARCH_PROFILE_ID"), spId, 0);
         CommonUtil.getPersistence().delete(c);
         String[] domainList = request.getParameterValues("DOMAINS");

         for (int i = 0; i < domainList.length; i++) {
            String domainName = domainList[i];
            if (request.getParameter(domainName) != null) {
               String[] ouList = request.getParameterValues(domainName + "_OULIST");
               if (ouList != null) {
                  for (int j = 0; j < ouList.length; j++) {
                     Row r = new Row("SSPSPDomainOUs");
                     r.set("SEARCH_PROFILE_ID", spId);
                     r.set("DOMAIN_NAME", domainName);
                     r.set("OU_DISTINGUISHED_NAME", StrUtil.decodeURIComponent(ouList[j]));
                     obj.addRow(r);
                  }
               } else {
                  Row r = new Row("SSPSPDomainOUs");
                  r.set("SEARCH_PROFILE_ID", spId);
                  r.set("DOMAIN_NAME", domainName);
                  String domainDN = request.getParameter(domainName + "_DN");
                  r.set("OU_DISTINGUISHED_NAME", domainDN);
                  obj.addRow(r);
               }
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public void updateDefaultValues(Hashtable hash, Long spId) {
      try {
         Hashtable dns = DomainHandler.getConfiguredDomains();
         Enumeration e = dns.keys();

         while (e.hasMoreElements()) {
            String dn = (String)e.nextElement();
            Properties p = (Properties)dns.get(dn);
            if (p.getProperty("IS_DEFAULT_DOMAIN").equals("true")) {
               String domainName = p.getProperty("DOMAIN_NAME");
               DataObject addDO = CommonUtil.getPersistence().constructDataObject();
               Row r = new Row("SSPSPDomainOUs");
               r.set("SEARCH_PROFILE_ID", spId);
               r.set("DOMAIN_NAME", domainName);
               r.set("OU_DISTINGUISHED_NAME", dn);
               addDO.addRow(r);
               CommonUtil.getPersistence().add(addDO);
               ArrayList dnList = new ArrayList();
               dnList.add(dn);
               Hashtable ret = new Hashtable();
               ret.put(domainName, dnList);
               hash.put("DOMAIN_VS_OUS", ret);
               break;
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public ArrayList getObjectClassValues(Long searchProfileId) {
      ArrayList list = new ArrayList();

      try {
         ArrayList tablesList = new ArrayList();
         tablesList.add("ADSMSearchProfile");
         tablesList.add("SSPSPObjects");
         DataObject dataObject = CommonUtil.getPersistence()
            .get(tablesList, new Criteria(Column.getColumn("ADSMSearchProfile", "SEARCH_PROFILE_ID"), searchProfileId, 0));
         Iterator it = dataObject.getRows("SSPSPObjects");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            list.add(r.get("OBJECT_CLASS"));
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return list;
   }

   public ObjectClass getObjectClass(String objClass) {
      return DirectoryObjectAPI.getInstance().getObjectClass(objClass);
   }
}
