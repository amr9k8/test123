package com.adventnet.sym.adsm.common.server.reports;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.sym.adsm.common.server.reports.enrollment.EnrollUtil;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.DBUtil;
import com.adventnet.sym.adsm.common.server.util.QueryUtil;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseComponentUtil.LICENSE_COMPONENT;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.json.JSONObject;

public class LicensedUsersHandler {
   private static Logger logger = Logger.getLogger(LicensedUsersHandler.class.getName());

   public static ArrayList getUsers(
      String domainName,
      Integer reportId,
      ArrayList ouList,
      String[] attrList,
      String sortColumn,
      boolean ascending,
      int startIndex,
      int numOfObjects,
      Boolean export,
      String searchString,
      String reportFilter
   ) throws Exception {
      ArrayList list = new ArrayList();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         JSONObject disclaimerSetting = ADSSPPersUtil.getUserDisclaimerSettings();
         String isDisclaimerEnabled = disclaimerSetting.optString("USER_DISCLAIMER_ENABLE_STATUS");
         String users_Table = CommonUtil.getDomainUserTableName(domainName);
         Table aaaLogin = Table.getTable("AaaLogin");
         SelectQueryImpl sq = new SelectQueryImpl(aaaLogin);
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         Join aaaTablejoin = new Join(aaaLogin, Table.getTable(users_Table), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2);
         Join enrollJoin = new Join(aaaLogin, Table.getTable("SSPUserPropertyMap"), new String[]{"LOGIN_ID"}, new String[]{"USER_LOGIN_ID"}, 1);
         sq.addJoin(aaaTablejoin);
         sq.addJoin(enrollJoin);
         if ("true".equals(isDisclaimerEnabled)) {
            Join disclaimerjoin = new Join(aaaLogin, Table.getTable("ADMPUsersPersonal"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
            sq.addJoin(disclaimerjoin);
         }

         if (reportFilter.equalsIgnoreCase("Technician")) {
            Join techJoin = new Join(aaaLogin, Table.getTable("ADMPUsersRoleMapping"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
            sq.addJoin(techJoin);
            crit = crit.and(new Criteria(Column.getColumn("ADMPUsersRoleMapping", "ADMP_ROLE_ID"), 10000L, 1));
            logger.log(Level.INFO, "The technician query added " + crit);
         } else if (reportFilter.equalsIgnoreCase("Enrolled")) {
            crit = crit.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), 0, 5));
         } else if (reportFilter.equalsIgnoreCase("Not-Enrolled")) {
            Criteria nonEnrollCriteria = new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), 0, 0);
            nonEnrollCriteria = nonEnrollCriteria.or(new Criteria(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), null, 0));
            crit = crit.and(nonEnrollCriteria);
         }

         if (ouList != null && !ouList.isEmpty()) {
            crit = crit.and(getOUCriteria(users_Table, ouList));
         }

         if (searchString != null && !searchString.equals("")) {
            crit = crit.and(getSearchCriteria(users_Table, searchString));
         }

         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"));
         sq.addSelectColumn(Column.getColumn("SSPUserPropertyMap", "IS_PARTIALLY_ENROLLED"));
         sq.addSelectColumn(Column.getColumn(users_Table, "OBJECT_GUID"));
         sq.addSelectColumn(Column.getColumn(users_Table, "DN_STRING"));

         for (String str : attrList) {
            if (str.equalsIgnoreCase("DISCLAIMER_STATUS") && "true".equals(isDisclaimerEnabled)) {
               sq.addSelectColumn(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"));
               sq.addSelectColumn(Column.getColumn("ADMPUsersPersonal", "IS_DISCLAIMER_ACCEPTED"));
            } else if (!str.equalsIgnoreCase("REGISTRATION_STATUS") && !str.equalsIgnoreCase("DISCLAIMER_STATUS")) {
               sq.addSelectColumn(Column.getColumn(users_Table, str));
            }
         }

         if (sortColumn.equalsIgnoreCase("REGISTRATION_STATUS")) {
            sq.addSortColumn(new SortColumn(Column.getColumn("SSPUserPropertyMap", "REGISTRATION_STATUS"), ascending));
         } else if (sortColumn.equalsIgnoreCase("DISCLAIMER_STATUS")) {
            sq.addSortColumn(new SortColumn(Column.getColumn("ADMPUsersPersonal", "IS_DISCLAIMER_ACCEPTED"), ascending));
         } else {
            sq.addSortColumn(new SortColumn(Column.getColumn(users_Table, sortColumn), ascending));
         }

         if (!export) {
            sq.setRange(new Range(startIndex, numOfObjects));
            logger.log(Level.INFO, "Export :: " + export);
         }

         sq.setCriteria(crit);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         logger.log(Level.INFO, "GetUsers :: The SELECT QUERY ::: " + relAPI.getSelectSQL(sq));
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);
         new ArrayList();
         Long loginId = null;

         try {
            while (dataSet.next()) {
               Properties p = new Properties();
               p.put("OBJECT_GUID", (String)dataSet.getValue("OBJECT_GUID"));

               for (String strx : attrList) {
                  if (strx.equalsIgnoreCase("DISCLAIMER_STATUS")) {
                     if ("true".equals(isDisclaimerEnabled)) {
                        boolean isDisclaimerAccepted = (Boolean)dataSet.getValue("IS_DISCLAIMER_ACCEPTED");
                        if (isDisclaimerAccepted) {
                           p.put("DISCLAIMER_STATUS", "adssp.reports.licensedusers.statmsg_accepted_user");
                        } else {
                           p.put("DISCLAIMER_STATUS", "adssp.reports.licensedusers.statmsg_not_accepted_user");
                        }
                     }
                  } else if (strx.equalsIgnoreCase("REGISTRATION_STATUS")) {
                     if (dataSet.getValue("REGISTRATION_STATUS") != null && dataSet.getInt("REGISTRATION_STATUS") != 0) {
                        if (dataSet.getInt("IS_PARTIALLY_ENROLLED") == 1) {
                           p.put("REGISTRATION_STATUS", "adssp.reports.enroll.status.partial");
                        } else {
                           p.put("REGISTRATION_STATUS", "adssp.reports.audit.licensedusers.statmsg_enrolled_user");
                        }
                     } else {
                        p.put("REGISTRATION_STATUS", "adssp.reports.audit.licensedusers.statmsg_not_enrolled_user");
                     }
                  } else {
                     String val = (String)dataSet.getValue(strx);
                     if (val == null) {
                        val = "-";
                     }

                     p.put(strx, val);
                  }
               }

               list.add(p);
            }
         } catch (Exception var35) {
            var35.printStackTrace();
         }
      } catch (Exception var36) {
         var36.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return list;
   }

   public static String isTechnicanUser(String samAccName, String domainName, ArrayList groupGUIDList) {
      logger.fine("Entering method: isTechnicanUser(String samAccName, String domainName, ArrayList groupGUIDList)");

      String var7;
      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), samAccName, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
         crit = crit.and(new Criteria(Column.getColumn("ADMPUsersRoleMapping", "ADMP_ROLE_ID"), 10000L, 1));
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("AaaLogin"));
         Join j = new Join(Table.getTable("AaaLogin"), Table.getTable("ADMPUsersRoleMapping"), new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2);
         sq.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         sq.addSelectColumn(Column.getColumn("ADMPUsersRoleMapping", "LOGIN_ID"));
         sq.addSelectColumn(Column.getColumn("ADMPUsersRoleMapping", "ADMP_ROLE_ID"));
         sq.addJoin(j);
         sq.setCriteria(crit);
         DataObject obj = CommonUtil.getPersistence().get(sq);
         if (obj.isEmpty()) {
            crit = new Criteria(
               Column.getColumn("ADMPDomainGroupRoleMapping", "OBJECT_GUID"), groupGUIDList.toArray(new String[groupGUIDList.size()]), 8, false
            );
            crit = crit.and(new Criteria(Column.getColumn("ADMPDomainGroupRoleMapping", "DOMAIN_NAME"), domainName, 0, false));
            crit = crit.and(new Criteria(Column.getColumn("ADMPDomainGroupRoleMapping", "ADMP_ROLE_ID"), 10000L, 1));
            obj = CommonUtil.getPersistence().get("ADMPDomainGroupRoleMapping", crit);
            if (obj.isEmpty()) {
               return null;
            }

            return "adssp.reports.audit.licensedusers.text_technician_notallow";
         }

         var7 = "adssp.reports.audit.licensedusers.text_technician_notallow";
      } catch (Exception var11) {
         var11.printStackTrace();
         return null;
      } finally {
         logger.fine("Exiting method: isTechnicanUser(String samAccName, String domainName, ArrayList groupGUIDList)");
      }

      return var7;
   }

   public static Criteria getOUCriteria(String tableName, ArrayList ouList) {
      Criteria ouCrit = null;

      try {
         for (int i = 0; i < ouList.size(); i++) {
            String ou = QueryUtil.mickeyCriteriaEscape((String)ouList.get(i));
            if (ouCrit != null) {
               ouCrit = ouCrit.or(new Criteria(Column.getColumn(tableName, "DN_STRING"), ou, 11, false));
            } else {
               ouCrit = new Criteria(Column.getColumn(tableName, "DN_STRING"), ou, 11, false);
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return ouCrit;
   }

   public static Criteria getSearchCriteria(String tableName, String searchString) {
      Criteria searchCrit = null;

      try {
         String[] splittedStr = searchString.split(Pattern.quote("||"));

         for (String param : splittedStr) {
            String[] arr = param.split("=", 2);
            if (searchCrit != null) {
               searchCrit = searchCrit.and(new Criteria(Column.getColumn(tableName, arr[0]), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false));
            } else {
               searchCrit = new Criteria(Column.getColumn(tableName, arr[0]), "*" + QueryUtil.mickeyCriteriaEscape(arr[1]) + "*", 2, false);
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return searchCrit;
   }

   public static int getUserCountFromAAALoginTable() {
      Connection connection = null;
      DataSet dataSet = null;
      int usedLicenseCount = 0;

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("AaaLogin"));
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), "", 1, false);
         Column col = Column.getColumn(null, "*").count();
         sq.addSelectColumn(col);
         sq.setCriteria(c);
         usedLicenseCount = com.manageengine.adssp.server.db.util.DBUtil.getCount(sq);
      } catch (Exception var9) {
         var9.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return usedLicenseCount - 1;
   }

   public static int getUsedSSPRLicenseCount() {
      return LicenseManager.getInstance().getLicenseProductVersion(null) < 6.0
         ? getUserCountFromAAALoginTable()
         : LicenseComponentUtil.getUsedLicenseCountForComponent(LICENSE_COMPONENT.SSPR.getComponentId());
   }

   public static int getEnrolledUsersCount() {
      Connection connection = null;
      int usedLicenseCount = 0;
      DataSet dataSet = null;

      try {
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable("SSPUserPropertyMap"));
         Criteria criteria = EnrollUtil.getCriteriaForEnrolledUsers();
         criteria = criteria.and(new Criteria(Column.getColumn("SSPUserPropertyMap", "USER_LOGIN_ID"), 1L, 1));
         sq.setCriteria(criteria);
         Column col = Column.getColumn(null, "*").count();
         sq.addSelectColumn(col);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            usedLicenseCount = (Integer)dataSet.getValue(1);
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return usedLicenseCount;
   }

   public static int getAvailableLicenseCount() {
      int usedLicenseCount = getUsedSSPRLicenseCount();
      int totalLicenseCount = Integer.parseInt(CommonUtil.getLicenseProperty("DomainUsers", "NumberOfUsers"));
      return totalLicenseCount - usedLicenseCount;
   }
}
