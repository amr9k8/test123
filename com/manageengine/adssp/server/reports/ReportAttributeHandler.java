package com.manageengine.adssp.server.reports;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterTableQueryImpl;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.SearchProfileHandler;
import com.adventnet.sym.adsm.common.server.model.ObjectClass;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.util.JSONUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAttributeHandler;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppAttributeInterface;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class ReportAttributeHandler {
   private Hashtable reportTableNameMap = null;
   private Hashtable tableNameAttributesMap = null;
   private Hashtable reportIdVsViewAttributesMap = null;
   private JSONArray domainList = null;
   private Object syncObj = null;
   public static Set<String> dateTypeLDAPAttrSet = new HashSet<>(
      Arrays.asList(
         "WHEN_CREATED",
         "WHEN_CHANGED",
         "LAST_LOGON_TIME",
         "LAST_LOGON_TIMESTAMP",
         "LAST_LOGOFF_TIME",
         "BAD_PASSWORD_TIME",
         "ACCOUNT_EXPIRY_DATE",
         "ACCOUNT_LOCK_ON_TIME",
         "CHANGED_ON",
         "CREATED_ON",
         "CREATION_TIME",
         "MODIFIED_TIME",
         "LOCK_OUT_TIME",
         "PASSWORD_LAST_SET",
         "MESSAGE_SIZE"
      )
   );
   private String[] dataHandler = new String[]{"CHAR", "INTEGER", "BIGINT", "BOOLEAN", "DATETIME"};
   private static String[] baseTableArray = new String[]{
      "ADSMUserGeneralDetails", "*************", "ADSMGroupGeneralDetails", "ADSMComputerGeneralDetails", "ADSMMRGeneralDetails", "ADSMPwdPolicyDetails"
   };
   private Long[] dataValue = new Long[]{3L, 7L, 10L, 6L, 10L};
   private static String[] nonModifiableAttribs = new String[]{
      "samaccountname",
      "samaccounttype",
      "useraccountcontrol",
      "cn",
      "instancetype",
      "objectcategory",
      "objectclass",
      "objectsid",
      "objectguid",
      "useraccountcontrol",
      "memberof",
      "password",
      "pwdlastset"
   };
   private String[] tableArray = new String[]{
      "ADSMUserCustomDetails",
      "ADSMPasswordCustomDetails",
      "ADSMGroupCustomDetails",
      "ADSMComputerCustomDetails",
      "ADSMExchangeCustomDetails",
      "ADSMPolicyCustomDetails"
   };
   public static ArrayList<String> nonModifiableAttribList = new ArrayList<>(Arrays.asList(nonModifiableAttribs));
   public static final Long BOOLEAN_DATA_HANDLER = 6L;
   public static final ArrayList<Integer> LOCAL_USER_HIDE_FILTER_COLUMN = new ArrayList<>(Arrays.asList(2205, 2305, 2704, 3507, 2702));
   public static final ArrayList<Integer> ADSSP_USER_HIDE_FILTER_COLUMN = new ArrayList<>(Arrays.asList(2205, 2303, 2305, 2702, 2704));
   private static volatile ReportAttributeHandler handler = null;
   private static Logger logger = Logger.getLogger(ReportAttributeHandler.class.getName());
   private static final ArrayList<String> MAX_SIZE_SUPPORTED_DATA_TYPES = new ArrayList<>(Arrays.asList("CHAR", "NCHAR", "SCHAR", "BLOB", "SBLOB"));

   private ReportAttributeHandler() {
      this.reportTableNameMap = new Hashtable();
      this.tableNameAttributesMap = new Hashtable();
      this.reportIdVsViewAttributesMap = new Hashtable();
      this.syncObj = new Object();
   }

   public static ReportAttributeHandler getInstance() {
      if (handler == null) {
         synchronized (ReportAttributeHandler.class) {
            if (handler == null) {
               handler = new ReportAttributeHandler();
            }
         }
      }

      return handler;
   }

   public static Hashtable getCustomAttributesDataType() {
      Hashtable<String, String> h = new Hashtable<>();

      try {
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSMCustomFields", (Criteria)null);
         Iterator it = obj.getRows("ADSMCustomFields");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            h.put(((String)r.get("LDAP_NAME")).toLowerCase(), (String)r.get("DATA_TYPE"));
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return h;
   }

   public static String getCustomAttribDate(String ldapName, String value, HttpServletRequest request, ADSSPResourceBundle rb) {
      String dateTime = null;

      try {
         if (rb == null) {
            rb = ResourceBundleMgr.getInstance().getBundle();
         }

         Long timeInMillis = Long.parseLong(value);
         if (!ldapName.equalsIgnoreCase("accountExpires") || timeInMillis != 0L && timeInMillis < 5223372036854775807L) {
            if (timeInMillis != 0L) {
               if (request != null) {
                  Locale locale = ResourceBundleMgr.getInstance().getClientLocale(request);
                  HttpSession session = request.getSession();
                  Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
                  if (loginId == null) {
                     loginId = 1L;
                  }

                  dateTime = TimeZoneUtil.getTimeInCustomFormat(
                     com.manageengine.adssp.server.util.CommonUtil.getSystemTimeFromFileTime(timeInMillis), loginId, locale
                  );
               } else {
                  JSONObject dateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
                  dateTime = TimeZoneUtil.getTimeInCustomFormat(
                     com.manageengine.adssp.server.util.CommonUtil.getSystemTimeFromFileTime(timeInMillis), dateFormatMap, rb
                  );
               }
            } else {
               dateTime = "0";
            }
         } else {
            dateTime = rb.getString("adssp.reports.adreport.status.never_expires");
         }
      } catch (Exception var9) {
         dateTime = null;
      }

      return dateTime;
   }

   public ArrayList getViewColumn(Integer reportId) {
      return this.getViewColumn(reportId, null, "", false);
   }

   public ArrayList getViewColumn(Integer reportId, String domainName, boolean isExport) {
      return this.getViewColumn(reportId, null, domainName, isExport);
   }

   public ArrayList getViewColumn(Integer reportId, String objectClass, String domainName, boolean isExport) {
      ArrayList viewList = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         Table baseTable = Table.getTable("ADSMAttributeDetails");
         Table joinTable = Table.getTable("ADSMViewReports");
         SelectQueryImpl sq = new SelectQueryImpl(baseTable);
         sq.addJoin(new Join(baseTable, joinTable, new String[]{"ATTRIB_ID"}, new String[]{"ATTRIB_ID"}, 2));
         Criteria criteria = new Criteria(Column.getColumn("ADSMViewReports", "REPORT_ID"), reportId, 0);
         if (reportId == 401) {
            if (com.manageengine.adssp.server.util.CommonUtil.isLocalUserDomain(domainName) && !StringUtil.isEmpty(domainName)) {
               criteria = criteria.and(new Criteria(Column.getColumn("ADSMViewReports", "ATTRIB_ID"), new String[]{"3908", "3909", "3910", "3905", "3906"}, 8));
            } else {
               criteria = criteria.and(new Criteria(Column.getColumn("ADSMViewReports", "ATTRIB_ID"), new String[]{"3908", "3909", "3910"}, 9));
            }
         }

         Criteria objCrit = this.getObjectClassCriteria(objectClass);
         if (objCrit != null) {
            criteria = criteria.and(objCrit);
         }

         if (isExport) {
            criteria = criteria.and(new Criteria(Column.getColumn("ADSMAttributeDetails", "IS_EXPORT_AVAILABLE"), false, 1));
         }

         sq.setCriteria(criteria);
         boolean isAscending = true;
         SortColumn sortcolumn = new SortColumn(Column.getColumn("ADSMViewReports", "PRIORITY_ID"), isAscending);
         sq.addSortColumn(sortcolumn);
         Column column = Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID");
         sq.addSelectColumn(column);
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_DISP_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_LDAP_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "RELATIONAL_TYPE"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "TABLE_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_COLUMN_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "SHOW_SEARCH"));
         sq.addSelectColumn(Column.getColumn("ADSMViewReports", "PRIORITY_ID"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "IS_SORTABLE"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "IS_FILTER_COLUMN"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "DATA_HANDLER_TYPE"));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            Properties prop = new Properties();
            int attributeId = (Integer)dataSet.getValue(1);
            prop.put("ATTRIB_ID", attributeId);
            prop.put("ATTRIB_DISP_NAME", (String)dataSet.getValue(2));
            prop.put("ATTRIB_LDAP_NAME", dataSet.getValue(3));
            prop.put("RELATIONAL_TYPE", dataSet.getValue(4));
            prop.put("TABLE_NAME", dataSet.getValue(5));
            prop.put("ATTRIB_COLUMN_NAME", dataSet.getValue(6));
            prop.put("SHOW_SEARCH", Boolean.parseBoolean((String)dataSet.getValue(7)));
            prop.put("PRIORITY_ID", dataSet.getValue(8));
            prop.put("IS_SORTABLE", dataSet.getAsBoolean(9));
            boolean filterColumn = dataSet.getAsBoolean(10);
            if (filterColumn) {
               if (com.manageengine.adssp.server.util.CommonUtil.isLocalUserDomain(domainName) && 130 != reportId && 134 != reportId) {
                  filterColumn = !LOCAL_USER_HIDE_FILTER_COLUMN.contains(attributeId);
               } else if (com.manageengine.adssp.server.util.CommonUtil.isADSSPDomain(domainName)) {
                  filterColumn = !ADSSP_USER_HIDE_FILTER_COLUMN.contains(attributeId);
               }
            }

            prop.put("IS_FILTER_COLUMN", filterColumn);
            prop.put("COLUMN_TYPE", (Long)dataSet.getValue(11));
            viewList.add(prop);
         }
      } catch (Exception var23) {
         logger.log(Level.SEVERE, " Exception in getViewColumn", (Throwable)var23);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return viewList;
   }

   public ArrayList getAllAvailableColumnListForReport(Integer reportId, String domainName) {
      ArrayList allColumnsList = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         Table baseTable = Table.getTable("ADSMAttributeDetails");
         Table joinTable = Table.getTable("ADSMTotalReports");
         SelectQueryImpl sq = new SelectQueryImpl(baseTable);
         sq.addJoin(new Join(baseTable, joinTable, new String[]{"ATTRIB_ID"}, new String[]{"ATTRIB_ID"}, 2));
         Criteria criteria = new Criteria(Column.getColumn("ADSMTotalReports", "REPORT_ID"), reportId, 0);
         sq.setCriteria(criteria);
         boolean isAscending = true;
         SortColumn sortcolumn = new SortColumn(Column.getColumn("ADSMTotalReports", "ATTRIB_ID"), isAscending);
         sq.addSortColumn(sortcolumn);
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_DISP_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_LDAP_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "RELATIONAL_TYPE"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "TABLE_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_COLUMN_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "SHOW_SEARCH"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "IS_SORTABLE"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "IS_FILTER_COLUMN"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "DATA_HANDLER_TYPE"));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            Properties prop = new Properties();
            prop.put("ATTRIB_ID", dataSet.getValue(1));
            prop.put("ATTRIB_DISP_NAME", (String)dataSet.getValue(2));
            prop.put("ATTRIB_LDAP_NAME", dataSet.getValue(3));
            prop.put("RELATIONAL_TYPE", dataSet.getValue(4));
            prop.put("TABLE_NAME", dataSet.getValue(5));
            prop.put("ATTRIB_COLUMN_NAME", dataSet.getValue(6));
            prop.put("SHOW_SEARCH", Boolean.parseBoolean((String)dataSet.getValue(7)));
            prop.put("IS_SORTABLE", dataSet.getAsBoolean(8));
            prop.put("IS_FILTER_COLUMN", dataSet.getAsBoolean(9));
            prop.put("COLUMN_TYPE", (Long)dataSet.getValue(10));
            allColumnsList.add(prop);
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Exception in getAllAvailableColumnListForReport ", (Throwable)var17);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return allColumnsList;
   }

   public Criteria getObjectClassCriteria(String objectClass) {
      Criteria crit = null;

      try {
         if (objectClass != null) {
            ObjectClass objClass = SearchProfileHandler.getInstance().getObjectClass(objectClass);
            Integer startRange = objClass.getStartRange();
            Integer endRange = objClass.getEndRange();
            crit = new Criteria(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"), startRange, 4);
            crit = crit.and(new Criteria(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"), endRange, 6));
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return crit;
   }

   public ArrayList getTableNames(Integer reportId) {
      return this.getTableNames(reportId, null);
   }

   public ArrayList getTableNames(Integer reportId, String objectClass) {
      String key = reportId.toString();
      if (objectClass != null) {
         objectClass = objectClass.toLowerCase();
         key = key + objectClass;
      }

      ArrayList reportTableList = (ArrayList)this.reportTableNameMap.get(key);
      if (reportTableList == null) {
         reportTableList = new ArrayList();

         try {
            String q = "select distinct(TABLE_NAME) from ADSMAttributeDetails inner join ADSMTotalReports on ADSMAttributeDetails.ATTRIB_ID = ADSMTotalReports.ATTRIB_ID where ADSMTotalReports.REPORT_ID = "
               + reportId.toString();
            if (objectClass != null) {
               ObjectClass objClass = SearchProfileHandler.getInstance().getObjectClass(objectClass);
               Integer startRange = objClass.getStartRange();
               Integer endRange = objClass.getEndRange();
               q = q + " and ADSMAttributeDetails.ATTRIB_ID >= " + startRange + " and ADSMAttributeDetails.ATTRIB_ID <= " + endRange;
            }

            Connection connection = null;
            Statement stmt = null;
            ResultSet rs = null;

            try {
               RelationalAPI relationalAPI = RelationalAPI.getInstance();
               connection = relationalAPI.getConnection();
               stmt = connection.createStatement();
               rs = stmt.executeQuery(q);

               while (rs.next()) {
                  reportTableList.add(rs.getString(1));
               }
            } catch (Exception var19) {
               var19.printStackTrace();
            } finally {
               try {
                  if (stmt != null) {
                     stmt.close();
                  }

                  if (rs != null) {
                     rs.close();
                  }

                  if (connection != null) {
                     connection.close();
                  }
               } catch (Exception var18) {
                  var18.printStackTrace();
               }
            }

            this.reportTableNameMap.put(key, reportTableList);
         } catch (Exception var21) {
            var21.printStackTrace();
         }
      }

      return reportTableList;
   }

   public ArrayList getAttributes(String tableName, Integer reportId) {
      return this.getAttributes(tableName, reportId, null);
   }

   public ArrayList getAttributes(String tableName, Integer reportId, String objectClass) {
      ArrayList attributeList = new ArrayList();

      try {
         String key = tableName + "-" + reportId;
         if (objectClass != null) {
            objectClass = objectClass.toLowerCase();
            key = key + objectClass;
         }

         attributeList = (ArrayList)this.tableNameAttributesMap.get(key);
         if (attributeList == null) {
            attributeList = new ArrayList();
            Table table = Table.getTable("ADSMAttributeDetails");
            SelectQuery selectQuery = new SelectQueryImpl(table);
            Column column = Column.getColumn("ADSMAttributeDetails", "TABLE_NAME");
            Criteria criteria = new Criteria(column, tableName, 0);
            criteria = criteria.and(new Criteria(Column.getColumn("ADSMTotalReports", "REPORT_ID"), reportId, 0));
            Criteria objCrit = this.getObjectClassCriteria(objectClass);
            if (objCrit != null) {
               criteria = criteria.and(objCrit);
            }

            selectQuery.setCriteria(criteria);
            selectQuery.addJoin(new Join(table, Table.getTable("ADSMTotalReports"), new String[]{"ATTRIB_ID"}, new String[]{"ATTRIB_ID"}, 2));
            selectQuery.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_LDAP_NAME"));
            selectQuery.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_DISP_NAME"));
            selectQuery.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_COLUMN_NAME"));
            selectQuery.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_DATA_TYPE"));
            selectQuery.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "DATA_HANDLER_TYPE"));
            selectQuery.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "RELATIONAL_TYPE"));
            selectQuery.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"));
            selectQuery.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "TABLE_NAME"));
            DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
            if (!dataObject.isEmpty()) {
               attributeList = DBUtil.getTableData(
                  dataObject,
                  "ADSMAttributeDetails",
                  new String[]{
                     "ATTRIB_DISP_NAME",
                     "ATTRIB_COLUMN_NAME",
                     "DATA_HANDLER_TYPE",
                     "RELATIONAL_TYPE",
                     "ATTRIB_LDAP_NAME",
                     "ATTRIB_DATA_TYPE",
                     "ATTRIB_ID",
                     "TABLE_NAME"
                  }
               );
            }

            this.tableNameAttributesMap.put(key, attributeList);
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return attributeList;
   }

   public ArrayList getViewAttributes(Integer reportId) {
      return this.getViewAttributes(reportId, null);
   }

   public ArrayList getViewAttributes(Integer reportId, String objectClass) {
      String key = reportId.toString();
      if (objectClass != null) {
         objectClass = objectClass.toLowerCase();
         key = key + objectClass;
      }

      ArrayList viewList = (ArrayList)this.reportIdVsViewAttributesMap.get(key);
      if (viewList == null) {
         viewList = new ArrayList();
         Connection connection = null;

         try {
            Table baseTable = Table.getTable("ADSMAttributeDetails");
            Table joinTable = Table.getTable("ADSMViewReports");
            SelectQueryImpl sq = new SelectQueryImpl(baseTable);
            sq.addJoin(new Join(baseTable, joinTable, new String[]{"ATTRIB_ID"}, new String[]{"ATTRIB_ID"}, 2));
            Criteria criteria = new Criteria(Column.getColumn("ADSMViewReports", "REPORT_ID"), reportId, 0);
            Criteria objCrit = this.getObjectClassCriteria(objectClass);
            if (objCrit != null) {
               criteria = criteria.and(objCrit);
            }

            sq.setCriteria(criteria);
            Column column = Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID");
            sq.addSelectColumn(column);
            sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_COLUMN_NAME"));
            boolean isAscending = true;
            SortColumn sortcolumn = new SortColumn(Column.getColumn("ADSMViewReports", "PRIORITY_ID"), isAscending);
            sq.addSortColumn(sortcolumn);
            RelationalAPI relAPI = RelationalAPI.getInstance();
            connection = relAPI.getConnection();
            DataSet dataSet = relAPI.executeQuery(sq, connection);

            while (dataSet.next()) {
               viewList.add(dataSet.getValue(1));
            }

            dataSet.close();
            this.reportIdVsViewAttributesMap.put(key, viewList);
         } catch (Exception var24) {
            var24.printStackTrace();
         } finally {
            try {
               if (connection != null) {
                  connection.close();
               }
            } catch (SQLException var23) {
               var23.printStackTrace();
            }
         }
      }

      return viewList;
   }

   public String getOUName(String domainName, String distinguishedName) {
      try {
         distinguishedName = distinguishedName.toLowerCase();
         String ret = "";
         ArrayList indexList = new ArrayList();
         Hashtable indexVsOU = new Hashtable();
         synchronized (this.syncObj) {
            try {
               if (this.domainList == null) {
                  JSONObject domains = DomainHandler.getDomainsAndOUs(1L, true);
                  this.domainList = domains.optJSONArray("domainList");
               }
            } catch (Exception var19) {
               var19.printStackTrace();
            }

            for (int i = 0; i < this.domainList.length(); i++) {
               JSONObject domainProp = (JSONObject)this.domainList.get(i);
               if (((String)domainProp.get("DOMAIN_NAME")).equalsIgnoreCase(domainName)) {
                  JSONArray ouList = (JSONArray)domainProp.get("ouList");

                  for (int j = 0; j < ouList.length(); j++) {
                     JSONObject ouProp = (JSONObject)ouList.get(j);
                     String dn = ((String)ouProp.get("DISTINGUISHED_NAME")).toLowerCase();
                     String ouName = (String)ouProp.get("OU_NAME");
                     if (distinguishedName.endsWith(dn) && !distinguishedName.equalsIgnoreCase(dn)) {
                        Integer ind = new Integer(distinguishedName.indexOf(dn));
                        int insertedIndex = indexList.size();

                        for (int k = 0; k < indexList.size(); k++) {
                           Integer index = (Integer)indexList.get(k);
                           if (ind > index) {
                              insertedIndex = k;
                              break;
                           }
                        }

                        indexList.add(insertedIndex, ind);
                        indexVsOU.put(ind, ouName);
                     }
                  }
               }
            }
         }

         for (int ix = 0; ix < indexList.size(); ix++) {
            if (ret.length() != 0) {
               ret = ret + "/";
            }

            ret = ret + indexVsOU.get(indexList.get(ix));
         }

         return ret;
      } catch (Exception var21) {
         var21.printStackTrace();
         return null;
      }
   }

   public static void updateADSyncObjAttrib(String domainName) {
      try {
         Hashtable domainGenHash = DomainUtil.getDomainGenDetails("NAME", domainName, new String[]{"DISTINGUISHED_NAME"});
         Criteria crit = new Criteria(Column.getColumn("ADSADSyncResults", "BASE_DN"), domainGenHash.get("DISTINGUISHED_NAME"), 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSADSyncResults", "OBJECT_TYPE"), "user", 0));
         CommonUtil.getPersistence(new boolean[0]).delete(crit);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public JSONArray getFieldList() {
      JSONArray fieldList = new JSONArray();
      Connection connection = null;
      SelectQuery query = null;
      Join join = null;

      try {
         String tableName = "ADSMCustomFields";
         Table baseTable = new Table("ADSMCustomFields");
         SelectQuery var20 = new SelectQueryImpl(baseTable);
         join = new Join(new Table("ADSMCustomFields"), new Table("ADMPActionDetails"), new String[]{"DISPLAY_NAME"}, new String[]{"ACTION_NAME"}, 1);
         var20.addJoin(join);
         var20.addSelectColumn(Column.getColumn(tableName, "*"));
         var20.addSelectColumn(Column.getColumn("ADMPActionDetails", "ACTION_ID"));
         var20.addSortColumn(new SortColumn(Column.getColumn(tableName, "DISPLAY_NAME"), true));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         DataSet dataSet = relationalAPI.executeQuery(var20, connection);

         while (dataSet.next()) {
            JSONObject prop = new JSONObject();
            prop.put("FIELD_ID", dataSet.getValue("FIELD_ID"));
            prop.put("LDAP_NAME", dataSet.getValue("LDAP_NAME"));
            prop.put("DISPLAY_NAME", dataSet.getValue("DISPLAY_NAME"));
            prop.put("DATA_TYPE", dataSet.getValue("DATA_TYPE"));
            prop.put("FOR_REPORTS", dataSet.getValue("FOR_REPORTS"));
            prop.put("ACTION_ID", dataSet.getValue("ACTION_ID"));
            fieldList.put(prop);
         }

         dataSet.close();
      } catch (Exception var18) {
         var18.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var17) {
            var17.printStackTrace();
         }
      }

      return fieldList;
   }

   public static String getDefaultAdminCustomDate(String ldapName, String value, ADSSPResourceBundle rb) {
      try {
         if (rb == null) {
            rb = ResourceBundleMgr.getInstance().getBundle();
         }

         Long timeInMillis = Long.parseLong(value);
         if (ldapName.equalsIgnoreCase("accountExpires") && (timeInMillis == 0L || timeInMillis >= 5223372036854775807L)) {
            return rb.getString("adssp.reports.adreport.status.never_expires");
         }

         if (timeInMillis != 0L) {
            JSONObject dateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
            return TimeZoneUtil.getTimeInCustomFormat(com.manageengine.adssp.server.util.CommonUtil.getSystemTimeFromFileTime(timeInMillis), dateFormatMap, rb);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return "0";
   }

   public static String getCustomAttribDate(String ldapName, String value, JSONObject requestObject, ADSSPResourceBundle rb) {
      String dateTime = null;

      try {
         if (rb == null) {
            rb = ResourceBundleMgr.getInstance().getBundle();
         }

         Long timeInMillis = Long.parseLong(value);
         if (!ldapName.equalsIgnoreCase("accountExpires") && !ldapName.equalsIgnoreCase("msDS-UserPasswordExpiryTimeComputed")
            || timeInMillis != 0L && timeInMillis < 5223372036854775807L) {
            if (timeInMillis != 0L) {
               if (requestObject != null) {
                  Locale locale = (Locale)requestObject.get("LOCALE");
                  Long loginId = requestObject.getLong("ADMP_SESSION_LOGIN_ID");
                  if (loginId == null) {
                     loginId = 1L;
                  }

                  if (requestObject.has("TIME_FORMAT")) {
                     JSONObject dateFormatMap = TimeZoneUtil.getCustomDateFormat(loginId, locale);
                     SimpleDateFormat simpleDateFormat = (SimpleDateFormat)dateFormatMap.get("simpleDateFormat");
                     TimeZone zone = simpleDateFormat.getTimeZone();
                     simpleDateFormat = new SimpleDateFormat(requestObject.optString("TIME_FORMAT"));
                     simpleDateFormat.setTimeZone(zone);
                     dateFormatMap.put("simpleDateFormat", simpleDateFormat);
                     dateTime = TimeZoneUtil.getTimeInCustomFormat(
                        com.manageengine.adssp.server.util.CommonUtil.getSystemTimeFromFileTime(timeInMillis), dateFormatMap, rb
                     );
                  } else {
                     dateTime = TimeZoneUtil.getTimeInCustomFormat(
                        com.manageengine.adssp.server.util.CommonUtil.getSystemTimeFromFileTime(timeInMillis), loginId, locale
                     );
                  }
               } else {
                  JSONObject dateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
                  dateTime = TimeZoneUtil.getTimeInCustomFormat(
                     com.manageengine.adssp.server.util.CommonUtil.getSystemTimeFromFileTime(timeInMillis), dateFormatMap, rb
                  );
               }
            } else {
               dateTime = "0";
            }
         } else {
            dateTime = rb.getString("adssp.reports.adreport.status.never_expires");
         }
      } catch (Exception var11) {
         dateTime = null;
      }

      return dateTime;
   }

   public static Boolean isAttributeModifiable(String ldapName) {
      return !nonModifiableAttribList.contains(ldapName.toLowerCase());
   }

   public void resetValues() {
      synchronized (this.syncObj) {
         this.domainList = null;
      }
   }

   public void resetAttributes() {
      this.reportTableNameMap = new Hashtable();
      this.tableNameAttributesMap = new Hashtable();
      this.reportIdVsViewAttributesMap = new Hashtable();
   }

   public JSONObject getFieldRow(Long fieldId) {
      JSONObject fieldProps = new JSONObject();
      Criteria crit = new Criteria(Column.getColumn("ADSMCustomFields", "FIELD_ID"), fieldId, 0);
      Criteria criteria = new Criteria(Column.getColumn("ADSMCustomIds", "FIELD_ID"), fieldId, 0);

      try {
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMCustomFields", crit);
         if (!dataObj.isEmpty()) {
            Row fieldRow = dataObj.getRow("ADSMCustomFields", crit);
            fieldProps.put("LDAP_NAME", fieldRow.get("LDAP_NAME"));
            fieldProps.put("DISPLAY_NAME", fieldRow.get("DISPLAY_NAME"));
            fieldProps.put("DATA_TYPE", fieldRow.get("DATA_TYPE"));
            fieldProps.put("UPDATE_FIELD_ID", fieldId);
            DataObject idObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMCustomIds", criteria);
            Iterator ite = idObj.getRows("ADSMCustomIds", criteria);

            while (ite.hasNext()) {
               Row r = (Row)ite.next();
               Long categId = (Long)r.get("CATEGORY_ID");
               int attribId = (Integer)r.get("ATTRIB_ID");
               fieldProps.put("ATTRIB_ID", attribId);
               String customTable = this.tableArray[(int)categId.longValue() - 1];
               fieldProps.put(customTable, true);
            }
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return fieldProps;
   }

   public static boolean isAttrInViewReports(int attribId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMViewReports", "ATTRIB_ID"), attribId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSMViewReports", crit);
         return !obj.isEmpty();
      } catch (Exception var3) {
         var3.printStackTrace();
         return false;
      }
   }

   public static boolean isAttrInEmpSearch(int attribId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSPSearchCriteria", "ATTRIB_ID"), attribId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("SSPSPSearchCriteria", crit);
         if (obj.isEmpty()) {
            crit = new Criteria(Column.getColumn("SSPSPDisplayColumn", "ATTRIB_ID"), attribId, 0);
            obj = CommonUtil.getPersistence(new boolean[0]).get("SSPSPDisplayColumn", crit);
         }

         return !obj.isEmpty();
      } catch (Exception var3) {
         var3.printStackTrace();
         return false;
      }
   }

   public static boolean isPolicyLDAPCriteria(String ldapName) {
      try {
         if (!ldapName.equalsIgnoreCase("mail") && !ldapName.equalsIgnoreCase("mobile") && !ldapName.equalsIgnoreCase("department")) {
            Criteria criteria = new Criteria(Column.getColumn("SSPPolicyLDAPCriteria", "ATTRIB_LDAP_NAME"), ldapName, 0);
            DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("SSPPolicyLDAPCriteria", criteria);
            return !dataObj.isEmpty();
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }

   public static boolean isBuildinUserReportAttr(String ldapName) {
      try {
         Table baseTable = new Table("ADSMAttributeDetails");
         Table joinTable = new Table("ADSMTotalReports");
         SelectQuery sq = new SelectQueryImpl(baseTable);
         sq.addJoin(new Join(baseTable, joinTable, new String[]{"ATTRIB_ID"}, new String[]{"ATTRIB_ID"}, 2));
         Criteria crit = new Criteria(Column.getColumn("ADSMAttributeDetails", "ATTRIB_LDAP_NAME"), ldapName, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"), 1001, 4));
         crit = crit.and(new Criteria(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"), 1500, 7));
         crit = crit.and(new Criteria(Column.getColumn("ADSMTotalReports", "REPORT_ID"), 10001, 4));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "*"));
         sq.setCriteria(crit);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get(sq);
         return !dataObj.isEmpty();
      } catch (Exception var6) {
         var6.printStackTrace();
         return false;
      }
   }

   public Long deleteCustomFields(Long fieldId) {
      Long modifyId = null;
      Criteria criteria = new Criteria(Column.getColumn("ADSMCustomIds", "FIELD_ID"), fieldId, 0);
      Criteria fieldCrit = new Criteria(Column.getColumn("ADSMCustomFields", "FIELD_ID"), fieldId, 0);

      try {
         if (fieldId != null) {
            DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMCustomIds", criteria);
            Iterator ite = dataObj.getRows("ADSMCustomIds", criteria);

            while (ite.hasNext()) {
               Row r = (Row)ite.next();
               int attribId = (Integer)r.get("ATTRIB_ID");
               Long categId = (Long)r.get("CATEGORY_ID");
               Criteria crit = new Criteria(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"), attribId, 0);
               DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMAttributeDetails", crit);
               modifyId = (Long)dObj.getValue("ADSMAttributeDetails", "MODIFY_ID", crit);
               String columnName = (String)dObj.getValue("ADSMAttributeDetails", "ATTRIB_COLUMN_NAME", crit);
               String ldapName = (String)dObj.getValue("ADSMAttributeDetails", "ATTRIB_LDAP_NAME", crit);
               CommonUtil.getPersistence(new boolean[0]).delete(crit);
               this.deleteCustomDetails(categId, columnName);
               crit = new Criteria(Column.getColumn("ADMPActionDetails", "ACTION_ID"), modifyId, 0);
               CommonUtil.getPersistence(new boolean[0]).delete(crit);
               crit = new Criteria(Column.getColumn("SSPSPDisplayColumn", "ATTRIB_ID"), attribId, 0);
               CommonUtil.getPersistence(new boolean[0]).delete(crit);
               crit = new Criteria(Column.getColumn("SSPSPSearchCriteria", "ATTRIB_ID"), attribId, 0);
               CommonUtil.getPersistence(new boolean[0]).delete(crit);
               IDMAppAttributeInterface adAttributeHandler = IDMAttributeHandler.getAttributeHandlerImpl(IDMAppHandler.getDirectoryTypeID("ActiveDirectory"));
               Long IDMattrId = adAttributeHandler.getAttributeId(ldapName);
               if (IDMattrId != null && IDMattrId > 24L) {
                  adAttributeHandler.deleteAttribute(IDMattrId);
               }

               if (DomainUtil.isCustomLoginAttribute(ldapName)) {
                  DomainUtil.deleteFromLoginAttributeList(new JSONObject().put("LDAP_NAME", ldapName));
               }
            }

            dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMCustomFields", fieldCrit);
            dataObj.deleteRows("ADSMCustomFields", fieldCrit);
            CommonUtil.getPersistence(new boolean[0]).update(dataObj);
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      return modifyId;
   }

   public boolean deleteCustomDetails(Long categId, String columnName) {
      String tableName = this.tableArray[(int)categId.longValue() - 1];
      AlterTableQueryImpl alt = new AlterTableQueryImpl(tableName, columnName, 3);

      try {
         CommonUtil.getPersistence(new boolean[0]).alterTable(alt);
         return true;
      } catch (Exception var6) {
         var6.printStackTrace();
         return false;
      }
   }

   public JSONObject updateCustomAttributes(Long fieldId, String ldapName, String displayName, String dataType) {
      JSONObject status = new JSONObject();

      try {
         String tableName = "ADSMUserCustomDetails";
         Criteria c = new Criteria(Column.getColumn("ADSMCustomFields", "FIELD_ID"), fieldId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSMCustomFields", c);
         Row r = obj.getFirstRow("ADSMCustomFields");
         String oldLDAPName = (String)r.get("LDAP_NAME");
         this.updatePolicyLDAPAttributeName(oldLDAPName, ldapName);
         r.set("DISPLAY_NAME", displayName);
         r.set("LDAP_NAME", ldapName);
         r.set("DATA_TYPE", dataType);
         obj.updateRow(r);
         CommonUtil.getPersistence(new boolean[0]).update(obj);
         Criteria c1 = new Criteria(Column.getColumn("ADSMCustomIds", "FIELD_ID"), fieldId, 0);
         DataObject obj1 = CommonUtil.getPersistence(new boolean[0]).get("ADSMCustomIds", c1);
         Row r1 = obj1.getFirstRow("ADSMCustomIds");
         Long categId = (Long)r1.get("CATEGORY_ID");
         Criteria c2 = new Criteria(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"), r1.get("ATTRIB_ID"), 0);
         DataObject obj2 = CommonUtil.getPersistence(new boolean[0]).get("ADSMAttributeDetails", c2);
         Row r2 = obj2.getFirstRow("ADSMAttributeDetails");
         oldLDAPName = (String)r2.get("ATTRIB_LDAP_NAME");
         r2.set("ATTRIB_LDAP_NAME", ldapName);
         r2.set("ATTRIB_DISP_NAME", displayName);
         String columnName = (String)r2.get("ATTRIB_COLUMN_NAME");
         String newColumnName = getColumnName(displayName);
         r2.set("ATTRIB_COLUMN_NAME", newColumnName);

         for (int i = 0; i < this.dataHandler.length; i++) {
            if (dataType.equals(this.dataHandler[i])) {
               r2.set("DATA_HANDLER_TYPE", this.dataValue[i]);
               break;
            }
         }

         obj2.updateRow(r2);
         CommonUtil.getPersistence(new boolean[0]).update(obj2);
         Criteria c3 = new Criteria(Column.getColumn("ADMPActionDetails", "ACTION_ID"), r2.get("MODIFY_ID"), 0);
         DataObject obj3 = CommonUtil.getPersistence(new boolean[0]).get("ADMPActionDetails", c3);
         if (!obj3.isEmpty()) {
            Row r3 = obj3.getFirstRow("ADMPActionDetails");
            r3.set("ACTION_NAME", displayName);
            obj3.updateRow(r3);
            CommonUtil.getPersistence(new boolean[0]).update(obj3);
         }

         Criteria c4 = new Criteria(Column.getColumn("SSPSPDisplayColumn", "ATTRIB_ID"), r2.get("ATTRIB_ID"), 0);
         DataObject obj4 = CommonUtil.getPersistence(new boolean[0]).get("SSPSPDisplayColumn", c4);
         if (!obj4.isEmpty()) {
            Row r4 = obj4.getFirstRow("SSPSPDisplayColumn");
            r4.set("ATTRIB_DISP_NAME", displayName);
            r4.set("ATTRIB_LDAP_NAME", ldapName);
            obj4.updateRow(r4);
            CommonUtil.getPersistence(new boolean[0]).update(obj4);
         }

         Criteria c5 = new Criteria(Column.getColumn("SSPSPSearchCriteria", "ATTRIB_ID"), r2.get("ATTRIB_ID"), 0);
         DataObject obj5 = CommonUtil.getPersistence(new boolean[0]).get("SSPSPSearchCriteria", c5);
         if (!obj5.isEmpty()) {
            Row r5 = obj5.getFirstRow("SSPSPSearchCriteria");
            r5.set("ATTRIB_DISP_NAME", displayName);
            r5.set("ATTRIB_LDAP_NAME", ldapName);
            r5.set("LDAP_CRITERIA", "(" + ldapName + "=%searchString%)");
            obj5.updateRow(r5);
            CommonUtil.getPersistence(new boolean[0]).update(obj5);
         }

         IDMAppAttributeInterface adAttributeHandler = IDMAttributeHandler.getAttributeHandlerImpl(IDMAppHandler.getDirectoryTypeID("ActiveDirectory"));
         Long IDMattrId = adAttributeHandler.getAttributeId(oldLDAPName);
         if (IDMattrId != null && IDMattrId > 19L) {
            JSONObject attrProps = new JSONObject();
            attrProps.put("DISPLAY_NAME", displayName);
            attrProps.put("ATTRIBUTE_NAME", ldapName);
            attrProps.put("DATA_TYPE", dataType);
            adAttributeHandler.updateAttribute(IDMattrId, attrProps);
         }

         Long actionId = (Long)r2.get("MODIFY_ID");
         status.put("ACTION_ID", actionId);
         status.put("FIELD_ID", fieldId);
         if ((!oldLDAPName.equals(ldapName) || dataType.equals("DATETIME") || dataType.equals("BOOLEAN")) && DomainUtil.isCustomLoginAttribute(oldLDAPName)) {
            DomainUtil.deleteFromLoginAttributeList(new JSONObject().put("LDAP_NAME", oldLDAPName));
         }

         if (!dataType.equals("DATETIME") && !dataType.equals("BOOLEAN") && !DomainUtil.isLoginAttributePresent(ldapName)) {
            JSONObject p = new JSONObject();
            p.put("LDAP_NAME", ldapName);
            p.put("ENABLE_STATUS", false);
            p.put("PREDEFINED", false);
            DomainUtil.setLoginAttributeList(new JSONArray().put(p));
         }

         this.deleteCustomDetails(categId, columnName);
         int maxLength = 250;
         if (MAX_SIZE_SUPPORTED_DATA_TYPES.contains(dataType)) {
            maxLength = 1000;
         }

         this.alterCustomTable(tableName, newColumnName, dataType, maxLength);
         this.resetAttributes();
      } catch (Exception var30) {
         var30.printStackTrace();
      }

      return status;
   }

   public void alterCustomTable(String tableName, String columnName, String dataType, int maxLength) {
      Criteria criteria = null;
      String defaultValue = null;
      AlterTableQueryImpl alt = new AlterTableQueryImpl(tableName, 1);
      alt.setColumnName(columnName);
      if (dataType.equalsIgnoreCase("DATETIME")) {
         dataType = "BIGINT";
      }

      if (dataType.equalsIgnoreCase("CHAR")) {
         dataType = "NCHAR";
      }

      alt.setDataType(dataType);
      alt.setMaxLength(maxLength);
      alt.setNullable(true);
      alt.setDefaultValue(defaultValue);

      try {
         CommonUtil.getPersistence(new boolean[0]).alterTable(alt);
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public void updatePolicyLDAPAttributeName(String oldLDAPName, String newLDAPName) {
      try {
         if (!oldLDAPName.equalsIgnoreCase("mail") && !oldLDAPName.equalsIgnoreCase("mobile") && !oldLDAPName.equalsIgnoreCase("department")) {
            Criteria criteria = new Criteria(Column.getColumn("SSPPolicyLDAPCriteria", "ATTRIB_LDAP_NAME"), oldLDAPName, 0);
            DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("SSPPolicyLDAPCriteria", criteria);
            if (!dataObj.isEmpty()) {
               Row r = dataObj.getFirstRow("SSPPolicyLDAPCriteria");
               r.set("ATTRIB_LDAP_NAME", newLDAPName);
               dataObj.updateRow(r);
               CommonUtil.getPersistence(new boolean[0]).update(dataObj);
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static JSONObject getConstrainedAttributes() {
      JSONObject jsonObj = null;

      try {
         jsonObj = new JSONObject(
            "{accountexpires:['BIGINT','DATETIME'],pwdlastset:['BIGINT','DATETIME'],whenchanged:['BIGINT','DATETIME'],whencreated:['BIGINT','DATETIME'],badpasswordtime:['BIGINT','DATETIME'],lastlogon:['BIGINT','DATETIME'],lastlogontimestamp:['BIGINT','DATETIME']}"
         );
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      return jsonObj;
   }

   public static String getColumnName(String displayName) {
      String str = "";

      try {
         String columnName = displayName.toUpperCase();
         char[] ar = columnName.toCharArray();

         for (int i = 0; i < ar.length; i++) {
            if ((ar[i] < 'a' || ar[i] > 'z') && (ar[i] < 'A' || ar[i] > 'Z') && (ar[i] < '0' || ar[i] > '9')) {
               str = str + "_";
            } else {
               str = str + ar[i];
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return DBUtil.getValidDBObjectName(str);
   }

   public static boolean isColumnExists(String tableName, String columnName) {
      try {
         TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tableName);
         if (!tableDef.hasColumn(columnName)) {
            return true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }

   public Integer insertCustomValues(Map hashMap, String tableName, String dataType, String columnName, Long reportCategoryId) throws Exception {
      Criteria criteria = null;
      Long dataHandlerType = 0L;
      int attribId = this.getAttribId("ADSMAttributeDetails", tableName);
      attribId++;
      Long actionId = this.getActionIdForCustomAttributes("ADMPActionDetails");
      actionId = actionId + 1L;
      hashMap.put("ATTRIB_ID", attribId);
      hashMap.put("MODIFY_ID", actionId);
      hashMap.put("AU_TABLE_NAME", "ADSMAUNamingAttributes");

      for (int i = 0; i < this.dataHandler.length; i++) {
         if (dataType.equals(this.dataHandler[i])) {
            dataHandlerType = this.dataValue[i];
         }
      }

      hashMap.put("DATA_HANDLER_TYPE", dataHandlerType);

      try {
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row row = new Row("ADSMAttributeDetails");
         row.setAll(hashMap);
         dataObj.addRow(row);
         CommonUtil.getPersistence(new boolean[0]).add(dataObj);
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      int maxLength = 250;
      if (MAX_SIZE_SUPPORTED_DATA_TYPES.contains(dataType)) {
         maxLength = 1000;
      }

      this.alterCustomTable(tableName, columnName, dataType, maxLength);
      this.updateActionDetails((String)hashMap.get("ATTRIB_DISP_NAME"), actionId);
      this.updateTotalTable(attribId, tableName);
      return attribId;
   }

   public Integer getAttribId(String attributeTable, String tableName) throws Exception {
      String[] tables = new String[]{
         "ADSMUserCustomDetails",
         "ADSMGroupCustomDetails",
         "ADSMComputerCustomDetails",
         "ADSMPasswordCustomDetails",
         "ADSMExchangeCustomDetails",
         "ADSMPolicyCustomDetails"
      };
      int attribId = 0;
      int gThan = 0;
      int lThan = 0;
      Criteria crit = null;

      for (int i = 0; i < tables.length; i++) {
         if (tableName.equals(tables[i])) {
            gThan = 1500 + i * 1000;
            lThan = 2000 + i * 1000;
            crit = this.getCriteria(gThan, lThan, attributeTable);
            break;
         }
      }

      try {
         Table table = Table.getTable(attributeTable);
         SelectQueryImpl sq = new SelectQueryImpl(table);
         Column col = Column.getColumn(attributeTable, "ATTRIB_ID").maximum();
         sq.addSelectColumn(col);
         sq.setCriteria(crit);
         RelationalAPI relAPI = RelationalAPI.getInstance();

         try (Connection connection = relAPI.getConnection()) {
            DataSet dataSet = relAPI.executeQuery(sq, connection);
            Throwable var15 = null;

            try {
               while (dataSet.next()) {
                  if (dataSet.getValue(1) != null) {
                     attribId = (Integer)dataSet.getValue(1);
                  } else {
                     attribId = gThan;
                  }
               }
            } catch (Throwable var40) {
               var15 = var40;
               throw var40;
            } finally {
               if (dataSet != null) {
                  if (var15 != null) {
                     try {
                        dataSet.close();
                     } catch (Throwable var39) {
                        var15.addSuppressed(var39);
                     }
                  } else {
                     dataSet.close();
                  }
               }
            }
         }
      } catch (Exception var44) {
         var44.printStackTrace();
      }

      return attribId;
   }

   public Criteria getCriteria(int gThan, int lThan, String attributeTable) {
      Criteria crit = new Criteria(Column.getColumn(attributeTable, "ATTRIB_ID"), gThan, 4);
      return crit.and(new Criteria(Column.getColumn(attributeTable, "ATTRIB_ID"), lThan, 6));
   }

   public Long getActionIdForCustomAttributes(String tableName) {
      Long actionId = 1350L;

      try {
         Table table = Table.getTable(tableName);
         SelectQueryImpl sq = new SelectQueryImpl(table);
         Criteria criteria = new Criteria(Column.getColumn(tableName, "ACTION_ID"), 1350L, 4);
         criteria = criteria.and(Column.getColumn(tableName, "ACTION_ID"), 1400L, 7);
         Column col = Column.getColumn(tableName, "ACTION_ID").maximum();
         sq.addSelectColumn(col);
         sq.setCriteria(criteria);
         RelationalAPI relAPI = RelationalAPI.getInstance();

         try (Connection connection = relAPI.getConnection()) {
            DataSet dataSet = relAPI.executeQuery(sq, connection);
            Throwable var11 = null;

            try {
               while (dataSet.next()) {
                  if (dataSet.getValue(1) != null) {
                     actionId = (Long)dataSet.getValue(1);
                  }
               }
            } catch (Throwable var36) {
               var11 = var36;
               throw var36;
            } finally {
               if (dataSet != null) {
                  if (var11 != null) {
                     try {
                        dataSet.close();
                     } catch (Throwable var35) {
                        var11.addSuppressed(var35);
                     }
                  } else {
                     dataSet.close();
                  }
               }
            }
         }
      } catch (Exception var40) {
         var40.printStackTrace();
      }

      return actionId;
   }

   public ArrayList<Long> getAllActionIds() {
      String tableName = "ADMPActionDetails";
      ArrayList<Long> actionId = new ArrayList<>();

      try {
         Table table = Table.getTable(tableName);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get(tableName, (Criteria)null);
         Iterator ite = dataObj.getRows(tableName);

         while (ite.hasNext()) {
            Row r = (Row)ite.next();
            actionId.add((Long)r.get("ACTION_ID"));
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return actionId;
   }

   public void updateActionDetails(String displayName, Long actionId) {
      String tableName = "ADMPActionDetails";

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(tableName, (Row)null);
         Row r = new Row(tableName);
         r.set("ACTION_ID", actionId);
         r.set("ACTION_NAME", displayName);
         r.set("PARENT_ID", 1915L);
         r.set("PRIORITY", 1);
         dataObject.addRow(r);
         CommonUtil.getPersistence(new boolean[0]).update(dataObject);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   private void updateTotalTable(int attribId, String tableName) throws Exception {
      new ArrayList();

      try {
         String baseTableName = null;

         for (int i = 0; i < this.tableArray.length; i++) {
            if (this.tableArray[i].equalsIgnoreCase(tableName)) {
               baseTableName = baseTableArray[i];
            }
         }

         Criteria crit = new Criteria(Column.getColumn("ADSMReports", "BASE_TABLE_NAME"), baseTableName, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMReports", crit);
         Iterator ite = dataObj.getRows("ADSMReports");
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();

         while (ite.hasNext()) {
            Row r = (Row)ite.next();
            int reportId = (Integer)r.get("REPORT_ID");
            Row row = new Row("ADSMTotalReports");
            row.set("REPORT_ID", reportId);
            row.set("ATTRIB_ID", attribId);
            dObj.addRow(row);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dObj);
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public Long addCustomFields(ArrayList categoryList, int attribId, Map hashMap, String dataHandlerType) throws Exception {
      Long fieldId = 0L;

      try {
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row r = new Row("ADSMCustomFields");
         r.set("LDAP_NAME", hashMap.get("ATTRIB_LDAP_NAME"));
         r.set("DISPLAY_NAME", hashMap.get("ATTRIB_DISP_NAME"));
         r.set("DATA_TYPE", dataHandlerType);
         r.set("FOR_REPORTS", "adssp.admin.general.custom_attr.custom_attr");
         dObj.addRow(r);
         Row row = new Row("ADSMCustomIds");
         row.set("FIELD_ID", r.get("FIELD_ID"));
         row.set("CATEGORY_ID", 1L);
         row.set("ATTRIB_ID", attribId);
         dObj.addRow(row);
         IDMAppAttributeInterface adAttributeHandler = IDMAttributeHandler.getAttributeHandlerImpl(IDMAppHandler.getDirectoryTypeID("ActiveDirectory"));
         Long IDMattrId = adAttributeHandler.getAttributeId((String)hashMap.get("ATTRIB_LDAP_NAME"));
         if (IDMattrId == null) {
            JSONObject attributeProps = new JSONObject();
            attributeProps.put("ATTRIBUTE_NAME", hashMap.get("ATTRIB_LDAP_NAME"));
            attributeProps.put("DISPLAY_NAME", hashMap.get("ATTRIB_DISP_NAME"));
            attributeProps.put("OBJECT_TYPE", "USER");
            attributeProps.put("DATA_TYPE", dataHandlerType);
            attributeProps.put("DIRECTORY_TYPE_ID", IDMAppHandler.getDirectoryTypeID("ActiveDirectory"));
            adAttributeHandler.addAttribute(attributeProps);
         }

         if (!DomainUtil.isLoginAttributePresent((String)hashMap.get("ATTRIB_LDAP_NAME"))
            && !dataHandlerType.equals("DATETIME")
            && !dataHandlerType.equals("BOOLEAN")) {
            JSONObject p = new JSONObject();
            p.put("LDAP_NAME", hashMap.get("ATTRIB_LDAP_NAME"));
            p.put("ENABLE_STATUS", false);
            p.put("PREDEFINED", false);
            JSONArray finalList = new JSONArray();
            finalList.put(p);
            DomainUtil.setLoginAttributeList(finalList);
         }

         CommonUtil.getPersistence(new boolean[0]).add(dObj);
         fieldId = (Long)r.get("FIELD_ID");
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return fieldId;
   }

   public JSONArray getCustomFieldList() {
      JSONArray critList = new JSONArray();

      try {
         String[] defaultArray = new String[]{"mail", "mobile", "department"};

         for (int i = 0; i < defaultArray.length; i++) {
            JSONObject crit = new JSONObject();
            String defaultvalue = defaultArray[i];
            crit.put("LDAP_NAME", defaultvalue);
            crit.put("TITLE", defaultvalue);
            crit.put("DISPLAY_NAME", defaultvalue);
            critList.put(crit);
         }

         JSONArray customfields = this.getFieldList();

         for (int i = 0; i < customfields.length(); i++) {
            JSONObject crit = new JSONObject();
            JSONObject prop = customfields.getJSONObject(i);
            String ldap_name = (String)prop.get("LDAP_NAME");
            String ldapdisplayname = (String)prop.get("DISPLAY_NAME");
            if (!ldap_name.equalsIgnoreCase("mail") && !ldap_name.equalsIgnoreCase("department") && !ldap_name.equalsIgnoreCase("mobile")) {
               crit.put("LDAP_NAME", ldap_name);
               String title = StringUtil.encodeURIComponent(ldapdisplayname);
               crit.put("TITLE", title);
               crit.put("DISPLAY_NAME", StringUtil.encodeURIComponent(ldapdisplayname));
               critList.put(crit);
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return critList;
   }

   public static ArrayList getMandatoryAttribIDList(Integer reportId) {
      ArrayList attribIdsList = new ArrayList();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMViewReports", "REPORT_ID"), reportId, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSMViewReports", "IS_MANDATORY"), true, 0));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMViewReports", crit);
         if (!dataObject.isEmpty()) {
            Iterator itr = dataObject.getRows("ADSMViewReports");

            while (itr.hasNext()) {
               Row r = (Row)itr.next();
               attribIdsList.add(r.get("ATTRIB_ID").toString());
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Exception in getMandatoryAttribIDList Method ", (Throwable)var6);
      }

      return attribIdsList;
   }

   public boolean saveCustomizeColumns(Integer reportId, JSONArray selectedColumns) throws Exception {
      boolean success = true;

      try {
         ArrayList mandatoryAttrib = getMandatoryAttribIDList(reportId);
         if (!validateCustomizableColumns(reportId, selectedColumns, mandatoryAttrib)) {
            return false;
         } else {
            DataObject dataObject = DBUtil.getPersistence().constructDataObject();

            for (int i = 0; i < selectedColumns.length(); i++) {
               JSONObject p = (JSONObject)selectedColumns.get(i);
               Row r = new Row("ADSMViewReports");
               r.set("REPORT_ID", reportId);
               r.set("ATTRIB_ID", p.get("ATTRIB_ID"));
               r.set("PRIORITY_ID", p.get("PRIORITY_ID"));
               r.set("IS_MANDATORY", mandatoryAttrib.contains(p.get("ATTRIB_ID").toString()) ? true : p.optBoolean("IS_MANDATORY", false));
               dataObject.addRow(r);
            }

            if (104 == reportId) {
               Row samAccountRow = dataObject.getRow("ADSMViewReports", new Criteria(Column.getColumn("ADSMViewReports", "ATTRIB_ID"), 2033, 0));
               if (samAccountRow == null) {
                  throw new Exception("SAMAccountName attribute is mandatory for Enrolled Users Report.");
               }
            }

            DBUtil.getPersistence().delete(new Criteria(Column.getColumn("ADSMViewReports", "REPORT_ID"), reportId, 0));
            DBUtil.getPersistence().add(dataObject);
            this.reportIdVsViewAttributesMap.remove(reportId.toString());
            return success;
         }
      } catch (Exception var9) {
         success = false;
         logger.log(Level.SEVERE, "Exception in saveCustomizeColumns Method ", (Throwable)var9);
         throw new Exception(var9.getMessage());
      }
   }

   public static boolean validateCustomizableColumns(Integer reportId, JSONArray selectedColumns, ArrayList mandatoryAttributes) {
      try {
         ArrayList selectedAttributesIds = JSONUtil.getArrayListFromJSONKeys(selectedColumns, "ATTRIB_ID");
         Criteria criteria = new Criteria(Column.getColumn("ADSMTotalReports", "REPORT_ID"), reportId, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("ADSMTotalReports", "ATTRIB_ID"), selectedAttributesIds.toArray(), 8));
         DataObject dataObj = DBUtil.getPersistence().get("ADSMTotalReports", criteria);
         if (dataObj.isEmpty()
            || dataObj.size("ADSMTotalReports") != selectedAttributesIds.size()
            || !mandatoryAttributes.isEmpty() && !selectedAttributesIds.containsAll(mandatoryAttributes)) {
            return false;
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in validateCustomizableColumns method :: " + var6.getMessage(), (Throwable)var6);
      }

      return true;
   }

   public static boolean isDateTimeCustomAttribute(Long actionId) {
      try {
         String tableName = "ADSMCustomFields";
         Table baseTable = new Table(tableName);
         SelectQuery query = new SelectQueryImpl(baseTable);
         Join join = new Join(new Table(tableName), new Table("ADMPActionDetails"), new String[]{"DISPLAY_NAME"}, new String[]{"ACTION_NAME"}, 1);
         query.addJoin(join);
         query.addSelectColumn(Column.getColumn(tableName, "DATA_TYPE"));
         query.setCriteria(new Criteria(Column.getColumn("ADMPActionDetails", "ACTION_ID"), actionId, 0));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();

         boolean var10;
         try (Connection connection = relationalAPI.getConnection()) {
            DataSet dataSet = relationalAPI.executeQuery(query, connection);
            Throwable var9 = null;

            try {
               if (!dataSet.next()) {
                  return false;
               }

               var10 = dataSet.getAsString("DATA_TYPE").equals("DATETIME");
            } catch (Throwable var38) {
               var9 = var38;
               throw var38;
            } finally {
               if (dataSet != null) {
                  if (var9 != null) {
                     try {
                        dataSet.close();
                     } catch (Throwable var37) {
                        var9.addSuppressed(var37);
                     }
                  } else {
                     dataSet.close();
                  }
               }
            }
         }

         return var10;
      } catch (Exception var42) {
         var42.printStackTrace();
         return false;
      }
   }

   public static ArrayList getCustomAttributeIds() {
      ArrayList customAttribIdsList = new ArrayList();

      try {
         DataObject dO = DBUtil.getPersistence().get("ADSMCustomIds", (Criteria)null);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("ADSMCustomIds");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               customAttribIdsList.add((Integer)row.get("ATTRIB_ID"));
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return customAttribIdsList;
   }
}
