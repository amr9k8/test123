package com.adventnet.sym.adsm.common.server.reports;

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
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.DomainUtil;
import com.adventnet.sym.adsm.common.server.admin.SearchProfileHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.model.ObjectClass;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.manageengine.ads.fw.iamapps.handler.IAMAttributeHandler;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Map;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class ReportAttributeHandler {
   private static ReportAttributeHandler handler = null;
   private Hashtable reportTableNameMap = null;
   private Hashtable tableNameAttributesMap = null;
   private Hashtable reportIdVsViewAttributesMap = null;
   private ArrayList domainList = null;
   private String[] tableArray = new String[]{
      "ADSMUserCustomDetails",
      "ADSMPasswordCustomDetails",
      "ADSMGroupCustomDetails",
      "ADSMComputerCustomDetails",
      "ADSMExchangeCustomDetails",
      "ADSMPolicyCustomDetails"
   };
   private static String[] baseTableArray = new String[]{
      "ADSMUserGeneralDetails", "*************", "ADSMGroupGeneralDetails", "ADSMComputerGeneralDetails", "ADSMMRGeneralDetails", "ADSMPwdPolicyDetails"
   };
   private String[] dataHandler = new String[]{"CHAR", "INTEGER", "BIGINT", "BOOLEAN", "DATETIME"};
   private Long[] dataValue = new Long[]{3L, 7L, 10L, 6L, 10L};
   public static final Long BOOLEAN_DATA_HANDLER = 6L;
   private String message = "";
   private Object syncObj = null;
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

   private ReportAttributeHandler() {
      this.reportTableNameMap = new Hashtable();
      this.tableNameAttributesMap = new Hashtable();
      this.reportIdVsViewAttributesMap = new Hashtable();
      this.syncObj = new Object();
   }

   public String getOUName(String domainName, String distinguishedName) {
      distinguishedName = distinguishedName.toLowerCase();
      String ret = "";
      ArrayList indexList = new ArrayList();
      Hashtable indexVsOU = new Hashtable();
      synchronized (this.syncObj) {
         try {
            if (this.domainList == null) {
               Hashtable domains = DomainHandler.getDomainsAndOUs(1L);
               this.domainList = (ArrayList)domains.get("domainList");
            }
         } catch (Exception var19) {
            var19.printStackTrace();
         }

         for (int i = 0; i < this.domainList.size(); i++) {
            Properties domainProp = (Properties)this.domainList.get(i);
            if (((String)domainProp.get("DOMAIN_NAME")).equalsIgnoreCase(domainName)) {
               ArrayList ouList = (ArrayList)domainProp.get("ouList");

               for (int j = 0; j < ouList.size(); j++) {
                  Properties ouProp = (Properties)ouList.get(j);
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
   }

   public String getLocation(String domainName, String distinguishedName) {
      String domainDNSName = DomainHandler.getDomainDNSName(domainName);
      StringBuilder location = new StringBuilder(domainDNSName);
      String ouname = this.getOUName(domainName, distinguishedName);
      if (ouname != null && !ouname.equals("")) {
         location.append("/");
         location.append(ouname);
      }

      return location.toString();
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
               }
            }

            this.reportTableNameMap.put(key, reportTableList);
         } catch (Exception var21) {
            var21.printStackTrace();
         }
      }

      return reportTableList;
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
            DataObject dataObject = CommonUtil.getPersistence().get(selectQuery);
            if (!dataObject.isEmpty()) {
               attributeList = CommonUtil.getList(
                  dataObject,
                  new String[]{
                     "ATTRIB_DISP_NAME",
                     "ATTRIB_COLUMN_NAME",
                     "DATA_HANDLER_TYPE",
                     "RELATIONAL_TYPE",
                     "ATTRIB_LDAP_NAME",
                     "ATTRIB_DATA_TYPE",
                     "ATTRIB_ID",
                     "TABLE_NAME"
                  },
                  "ADSMAttributeDetails"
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
            }
         }
      }

      return viewList;
   }

   public ArrayList getViewColumn(Integer reportId) {
      return this.getViewColumn(reportId, null, null);
   }

   public ArrayList getViewColumn(Integer reportId, String domainName) {
      return this.getViewColumn(reportId, null, domainName);
   }

   public ArrayList getViewColumn(Integer reportId, String objectClass, String domainName) {
      ArrayList viewList = new ArrayList();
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
         sq.addSelectColumn(Column.getColumn("ADSMViewReports", "IS_MANDATORY"));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         DataSet dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            Properties prop = new Properties();
            prop.put("ATTRIB_ID", dataSet.getValue(1));
            prop.put("ATTRIB_DISP_NAME", (String)dataSet.getValue(2));
            prop.put("ATTRIB_LDAP_NAME", dataSet.getValue(3));
            prop.put("RELATIONAL_TYPE", dataSet.getValue(4));
            prop.put("TABLE_NAME", dataSet.getValue(5));
            prop.put("ATTRIB_COLUMN_NAME", dataSet.getValue(6));
            prop.put("SHOW_SEARCH", dataSet.getValue(7));
            prop.put("PRIORITY_ID", dataSet.getValue(8));
            prop.put("IS_MANDATORY", dataSet.getValue(9));
            viewList.add(prop);
         }

         dataSet.close();
      } catch (Exception var25) {
         var25.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var24) {
         }
      }

      return viewList;
   }

   public ArrayList getEditColumn(Integer reportId, ArrayList viewList, String domainName) {
      ArrayList totalList = this.getTotalColumn(reportId, domainName);
      ArrayList nonVisibleList = new ArrayList();

      for (int i = 0; i < totalList.size(); i++) {
         Properties prop = (Properties)totalList.get(i);
         if (!viewList.contains(prop)) {
            prop.put("IS_MANDATORY", false);
            nonVisibleList.add(prop);
         }
      }

      return nonVisibleList;
   }

   public ArrayList getTotalColumn(Integer reportId, String domainName) {
      ArrayList totalList = null;
      Connection connection = null;
      totalList = new ArrayList();

      try {
         Table baseTable = Table.getTable("ADSMAttributeDetails");
         Table joinTable = Table.getTable("ADSMTotalReports");
         SelectQueryImpl selectQuery = new SelectQueryImpl(baseTable);
         selectQuery.addJoin(new Join(baseTable, joinTable, new String[]{"ATTRIB_ID"}, new String[]{"ATTRIB_ID"}, 2));
         Criteria criteria = new Criteria(Column.getColumn("ADSMTotalReports", "REPORT_ID"), reportId, 0);
         selectQuery.setCriteria(criteria);
         Column column = Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID");
         boolean isAscending = true;
         SortColumn sortColumn = new SortColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_DISP_NAME"), isAscending);
         selectQuery.addSelectColumn(column);
         column = Column.getColumn("ADSMAttributeDetails", "ATTRIB_DISP_NAME");
         selectQuery.addSelectColumn(column);
         selectQuery.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_LDAP_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "RELATIONAL_TYPE"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "TABLE_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_COLUMN_NAME"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "SHOW_SEARCH"));
         selectQuery.addSortColumn(sortColumn);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         DataSet dataSet = relAPI.executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            Properties reportprop = new Properties();
            reportprop.put("ATTRIB_ID", dataSet.getValue(1));
            reportprop.put("ATTRIB_DISP_NAME", (String)dataSet.getValue(2));
            reportprop.put("ATTRIB_LDAP_NAME", dataSet.getValue(3));
            reportprop.put("RELATIONAL_TYPE", dataSet.getValue(4));
            reportprop.put("TABLE_NAME", dataSet.getValue(5));
            reportprop.put("ATTRIB_COLUMN_NAME", dataSet.getValue(6));
            reportprop.put("SHOW_SEARCH", dataSet.getValue(7));
            totalList.add(reportprop);
         }

         dataSet.close();
      } catch (Exception var23) {
         var23.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var22) {
         }
      }

      return totalList;
   }

   public boolean saveColumns(Integer reportId, ArrayList list) {
      boolean success = true;

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMViewReports", "REPORT_ID"), reportId, 0);
         CommonUtil.getPersistence().delete(crit);
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();

         for (int i = 0; i < list.size(); i++) {
            Properties p = (Properties)list.get(i);
            Row r = new Row("ADSMViewReports");
            r.set("REPORT_ID", reportId);
            r.set("ATTRIB_ID", p.get("ATTRIB_ID"));
            r.set("PRIORITY_ID", p.get("PRIORITY_ID"));
            dataObject.addRow(r);
         }

         CommonUtil.getPersistence().add(dataObject);
         this.reportIdVsViewAttributesMap.remove(reportId.toString());
      } catch (Exception var9) {
         success = false;
         var9.printStackTrace();
      }

      return success;
   }

   public ArrayList getModifiedColumns(Integer reportId) {
      ArrayList modifiedList = new ArrayList();
      Connection connection = null;

      try {
         Table baseTable = Table.getTable("ADSMAttributeDetails");
         Table joinTable = Table.getTable("ADSMModifiedColumns");
         SelectQueryImpl sq = new SelectQueryImpl(baseTable);
         sq.addJoin(new Join(baseTable, joinTable, new String[]{"ATTRIB_ID"}, new String[]{"ATTRIB_ID"}, 2));
         Criteria criteria = new Criteria(Column.getColumn("ADSMModifiedColumns", "REPORT_ID"), reportId, 0);
         sq.setCriteria(criteria);
         boolean isAscending = true;
         SortColumn sortcolumn = new SortColumn(Column.getColumn("ADSMModifiedColumns", "PRIORITY_ID"), isAscending);
         sq.addSortColumn(sortcolumn);
         Column column = Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID");
         sq.addSelectColumn(column);
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_DISP_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_LDAP_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "RELATIONAL_TYPE"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "TABLE_NAME"));
         sq.addSelectColumn(Column.getColumn("ADSMAttributeDetails", "ATTRIB_COLUMN_NAME"));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         DataSet dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            Properties prop = new Properties();
            prop.put("ATTRIB_ID", dataSet.getValue(1));
            prop.put("ATTRIB_DISP_NAME", dataSet.getValue(2));
            prop.put("ATTRIB_LDAP_NAME", dataSet.getValue(3));
            prop.put("RELATIONAL_TYPE", dataSet.getValue(4));
            prop.put("TABLE_NAME", dataSet.getValue(5));
            prop.put("ATTRIB_COLUMN_NAME", dataSet.getValue(6));
            modifiedList.add(prop);
         }

         dataSet.close();
      } catch (Exception var22) {
         var22.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var21) {
         }
      }

      return modifiedList;
   }

   public void setValues(String tableName, String columnName, ArrayList list, String sid) {
      try {
         Criteria criteria = new Criteria(Column.getColumn(tableName, "OBJECT_GUID"), sid, 0);
         DataObject dataObj = CommonUtil.getPersistence().get(tableName, criteria);
         dataObj.deleteRows(tableName, criteria);
         CommonUtil.getPersistence().update(dataObj);

         for (int i = 0; i < list.size(); i++) {
            Row r = new Row(tableName);
            r.set("OBJECT_GUID", sid);
            r.set(columnName, (String)list.get(i));
            dataObj.addRow(r);
         }

         CommonUtil.getPersistence().update(dataObj);
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public Integer getCount(String tableName, String sid) {
      Connection connection = null;
      Table table = Table.getTable(tableName);
      int rowCount = 0;

      try {
         SelectQueryImpl sq = new SelectQueryImpl(table);
         Criteria crit = new Criteria(Column.getColumn(tableName, "OBJECT_GUID"), sid, 0);
         Column col = Column.getColumn(null, "*").count();
         sq.addSelectColumn(col);
         sq.setCriteria(crit);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         DataSet dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            rowCount = (Integer)dataSet.getValue(1);
         }

         dataSet.close();
      } catch (Exception var19) {
         var19.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var18) {
         }
      }

      return rowCount;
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
         DataObject dataObj = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("ADSMAttributeDetails");
         row.setAll(hashMap);
         dataObj.addRow(row);
         CommonUtil.getPersistence().add(dataObj);
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      this.alterCustomTable(tableName, columnName, dataType);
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
      Connection connection = null;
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
         connection = relAPI.getConnection();
         DataSet dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            if (dataSet.getValue(1) != null) {
               attribId = (Integer)dataSet.getValue(1);
            } else {
               attribId = gThan;
            }
         }

         dataSet.close();
      } catch (Exception var22) {
         var22.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var21) {
         }
      }

      return attribId;
   }

   public Criteria getCriteria(int gThan, int lThan, String attributeTable) {
      Criteria crit = new Criteria(Column.getColumn(attributeTable, "ATTRIB_ID"), gThan, 4);
      return crit.and(new Criteria(Column.getColumn(attributeTable, "ATTRIB_ID"), lThan, 6));
   }

   public void alterCustomTable(String tableName, String columnName, String dataType) throws Exception {
      Criteria criteria = null;
      String defaultValue = null;
      AlterTableQueryImpl alt = new AlterTableQueryImpl(tableName, 1);
      alt.setColumnName(columnName);
      if (dataType.equalsIgnoreCase("DATETIME")) {
         dataType = "BIGINT";
      }

      alt.setDataType(dataType);
      alt.setMaxLength(250);
      alt.setNullable(true);
      alt.setDefaultValue(defaultValue);

      try {
         CommonUtil.getPersistence().alterTable(alt);
      } catch (Exception var8) {
         var8.printStackTrace();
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
         DataObject dataObj = CommonUtil.getPersistence().get("ADSMReports", crit);
         Iterator ite = dataObj.getRows("ADSMReports");
         DataObject dObj = CommonUtil.getPersistence().constructDataObject();

         while (ite.hasNext()) {
            Row r = (Row)ite.next();
            int reportId = (Integer)r.get("REPORT_ID");
            Row row = new Row("ADSMTotalReports");
            row.set("REPORT_ID", reportId);
            row.set("ATTRIB_ID", attribId);
            dObj.addRow(row);
         }

         CommonUtil.getPersistence().update(dObj);
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public void updateActionDetails(String displayName, Long actionId) {
      String tableName = "ADMPActionDetails";

      try {
         DataObject dataObject = CommonUtil.getPersistence().get(tableName, (Row)null);
         Row r = new Row(tableName);
         r.set("ACTION_ID", actionId);
         r.set("ACTION_NAME", displayName);
         r.set("PARENT_ID", 1915L);
         r.set("PRIORITY", new Integer(1));
         dataObject.addRow(r);
         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public Long getActionIdForCustomAttributes(String tableName) {
      Long actionId = 1350L;
      Connection connection = null;

      try {
         Table table = Table.getTable(tableName);
         SelectQueryImpl sq = new SelectQueryImpl(table);
         Criteria criteria = new Criteria(Column.getColumn(tableName, "ACTION_ID"), 1350L, 4);
         criteria = criteria.and(Column.getColumn(tableName, "ACTION_ID"), 1400L, 7);
         Column col = Column.getColumn(tableName, "ACTION_ID").maximum();
         sq.addSelectColumn(col);
         sq.setCriteria(criteria);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         DataSet dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            if (dataSet.getValue(1) != null) {
               actionId = (Long)dataSet.getValue(1);
            }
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
         }
      }

      return actionId;
   }

   public ArrayList getFieldList() {
      ArrayList fieldList = new ArrayList();

      try {
         Criteria crit = null;
         String tableName = "ADSMCustomFields";
         DataObject dataObj = CommonUtil.getPersistence().get("ADSMCustomFields", crit);
         Iterator ite = dataObj.getRows(tableName);

         while (ite.hasNext()) {
            Row r = (Row)ite.next();
            Properties prop = new Properties();
            prop.put("FIELD_ID", (Long)r.get("FIELD_ID"));
            prop.put("LDAP_NAME", (String)r.get("LDAP_NAME"));
            prop.put("DISPLAY_NAME", (String)r.get("DISPLAY_NAME"));
            prop.put("DATA_TYPE", (String)r.get("DATA_TYPE"));
            prop.put("FOR_REPORTS", (String)r.get("FOR_REPORTS"));
            fieldList.add(prop);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return fieldList;
   }

   public ArrayList getCustomFieldList() {
      ArrayList critList = new ArrayList();

      try {
         String[] defaultArray = new String[]{"mail", "mobile", "department"};

         for (int i = 0; i < defaultArray.length; i++) {
            JSONObject crit = new JSONObject();
            String defaultvalue = defaultArray[i];
            crit.put("LDAP_NAME", defaultvalue);
            crit.put("TITLE", defaultvalue);
            crit.put("DISPLAY_NAME", defaultvalue);
            critList.add(crit);
         }

         ArrayList customfields = this.getFieldList();

         for (int i = 0; i < customfields.size(); i++) {
            JSONObject crit = new JSONObject();
            Properties prop = (Properties)customfields.get(i);
            String ldap_name = (String)prop.get("LDAP_NAME");
            String ldapdisplayname = (String)prop.get("DISPLAY_NAME");
            if (!ldap_name.equalsIgnoreCase("mail") && !ldap_name.equalsIgnoreCase("department") && !ldap_name.equalsIgnoreCase("mobile")) {
               crit.put("LDAP_NAME", ldap_name);
               String title = StrUtil.encodeURIComponent(ldapdisplayname);
               crit.put("TITLE", title);
               if (ldapdisplayname.length() > 10) {
                  ldapdisplayname = ldapdisplayname.substring(0, 9) + "..";
               }

               crit.put("DISPLAY_NAME", StrUtil.encodeURIComponent(ldapdisplayname));
               critList.add(crit);
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return critList;
   }

   public Long addCustomFields(ArrayList categoryList, int attribId, Map hashMap, String dataHandlerType) throws Exception {
      Long fieldId = new Long(0L);

      try {
         DataObject dObj = CommonUtil.getPersistence().constructDataObject();
         Row r = new Row("ADSMCustomFields");
         r.set("LDAP_NAME", (String)hashMap.get("ATTRIB_LDAP_NAME"));
         r.set("DISPLAY_NAME", (String)hashMap.get("ATTRIB_DISP_NAME"));
         r.set("DATA_TYPE", dataHandlerType);
         r.set("FOR_REPORTS", "adssp.admin.general.custom_attr.custom_attr");
         dObj.addRow(r);
         Row row = new Row("ADSMCustomIds");
         row.set("FIELD_ID", r.get("FIELD_ID"));
         row.set("CATEGORY_ID", new Long(1L));
         row.set("ATTRIB_ID", attribId);
         dObj.addRow(row);
         Long IAMattrId = IAMAttributeHandler.getAttributeId((String)hashMap.get("ATTRIB_LDAP_NAME"));
         if (IAMattrId == 0L) {
            Row r2 = new Row("ADSIAMADAttributes");
            r2.set("ATTRIB_NAME", (String)hashMap.get("ATTRIB_LDAP_NAME"));
            r2.set("DISPLAY_NAME", (String)hashMap.get("ATTRIB_DISP_NAME"));
            r2.set("OBJECT_TYPE", "USER");
            r2.set("DATA_TYPE", dataHandlerType);
            dObj.addRow(r2);
         }

         if (!DomainUtil.isLoginAttributePresent((String)hashMap.get("ATTRIB_LDAP_NAME"))
            && !dataHandlerType.equals("DATETIME")
            && !dataHandlerType.equals("BOOLEAN")) {
            Properties p = new Properties();
            p.put("LDAP_NAME", (String)hashMap.get("ATTRIB_LDAP_NAME"));
            p.put("ENABLE_STATUS", false);
            p.put("PREDEFINED", false);
            ArrayList finalList = new ArrayList();
            finalList.add(p);
            DomainUtil.setLoginAttributeList(finalList);
         }

         CommonUtil.getPersistence().add(dObj);
         fieldId = (Long)r.get("FIELD_ID");
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return fieldId;
   }

   public JSONObject updateCustomAttributes(HttpServletRequest request) {
      JSONObject status = new JSONObject();

      try {
         String tableName = "ADSMUserCustomDetails";
         String dataType = request.getParameter("DATA_TYPE");
         String ldapName = request.getParameter("LDAP_NAME");
         String displayName = request.getParameter("DISPLAY_NAME");
         Long fieldId = new Long(request.getParameter("FIELD_ID"));
         Criteria c = new Criteria(Column.getColumn("ADSMCustomFields", "FIELD_ID"), fieldId, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADSMCustomFields", c);
         Row r = obj.getFirstRow("ADSMCustomFields");
         String old_ldapname = (String)r.get("LDAP_NAME");
         this.updatePolicyLDAPAttribName(old_ldapname, ldapName);
         r.set("DISPLAY_NAME", displayName);
         r.set("LDAP_NAME", ldapName);
         r.set("DATA_TYPE", dataType);
         obj.updateRow(r);
         CommonUtil.getPersistence().update(obj);
         Criteria c1 = new Criteria(Column.getColumn("ADSMCustomIds", "FIELD_ID"), fieldId, 0);
         DataObject obj1 = CommonUtil.getPersistence().get("ADSMCustomIds", c1);
         Row r1 = obj1.getFirstRow("ADSMCustomIds");
         Long categId = (Long)r1.get("CATEGORY_ID");
         Criteria c2 = new Criteria(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"), r1.get("ATTRIB_ID"), 0);
         DataObject obj2 = CommonUtil.getPersistence().get("ADSMAttributeDetails", c2);
         Row r2 = obj2.getFirstRow("ADSMAttributeDetails");
         String oldLDAPName = (String)r2.get("ATTRIB_LDAP_NAME");
         r2.set("ATTRIB_LDAP_NAME", ldapName);
         r2.set("ATTRIB_DISP_NAME", displayName);
         String columnName = (String)r2.get("ATTRIB_COLUMN_NAME");

         for (int i = 0; i < this.dataHandler.length; i++) {
            if (dataType.equals(this.dataHandler[i])) {
               r2.set("DATA_HANDLER_TYPE", this.dataValue[i]);
               break;
            }
         }

         obj2.updateRow(r2);
         CommonUtil.getPersistence().update(obj2);
         Criteria c3 = new Criteria(Column.getColumn("ADMPActionDetails", "ACTION_ID"), r2.get("MODIFY_ID"), 0);
         DataObject obj3 = CommonUtil.getPersistence().get("ADMPActionDetails", c3);
         if (!obj3.isEmpty()) {
            Row r3 = obj3.getFirstRow("ADMPActionDetails");
            r3.set("ACTION_NAME", displayName);
            obj3.updateRow(r3);
            CommonUtil.getPersistence().update(obj3);
         }

         Criteria c4 = new Criteria(Column.getColumn("SSPSPDisplayColumn", "ATTRIB_ID"), r2.get("ATTRIB_ID"), 0);
         DataObject obj4 = CommonUtil.getPersistence().get("SSPSPDisplayColumn", c4);
         if (!obj4.isEmpty()) {
            Row r4 = obj4.getFirstRow("SSPSPDisplayColumn");
            r4.set("ATTRIB_DISP_NAME", displayName);
            obj4.updateRow(r4);
            CommonUtil.getPersistence().update(obj4);
         }

         Criteria c5 = new Criteria(Column.getColumn("SSPSPSearchCriteria", "ATTRIB_ID"), r2.get("ATTRIB_ID"), 0);
         DataObject obj5 = CommonUtil.getPersistence().get("SSPSPSearchCriteria", c5);
         if (!obj5.isEmpty()) {
            Row r5 = obj5.getFirstRow("SSPSPSearchCriteria");
            r5.set("ATTRIB_DISP_NAME", displayName);
            obj5.updateRow(r5);
            CommonUtil.getPersistence().update(obj5);
         }

         Long IAMattrId = IAMAttributeHandler.getAttributeId(oldLDAPName);
         if (IAMattrId > 18L) {
            Criteria c6 = new Criteria(Column.getColumn("ADSIAMADAttributes", "ATTRIB_ID"), IAMattrId, 0);
            DataObject obj6 = CommonUtil.getPersistence().get("ADSIAMADAttributes", c6);
            if (!obj6.isEmpty()) {
               Row r6 = obj6.getFirstRow("ADSIAMADAttributes");
               r6.set("DISPLAY_NAME", displayName);
               r6.set("ATTRIB_NAME", ldapName);
               r6.set("DATA_TYPE", dataType);
               obj6.updateRow(r6);
               CommonUtil.getPersistence().update(obj6);
            }
         }

         Long actionId = (Long)r2.get("MODIFY_ID");
         status.put("ACTION_ID", actionId);
         status.put("FIELD_ID", fieldId);
         if ((!oldLDAPName.equals(ldapName) || dataType.equals("DATETIME") || dataType.equals("BOOLEAN")) && DomainUtil.isCustomLoginAttribute(oldLDAPName)) {
            Properties p = new Properties();
            p.put("LDAP_NAME", oldLDAPName);
            DomainUtil.deleteFromLoginAttributeList(p);
         }

         if (!dataType.equals("DATETIME") && !dataType.equals("BOOLEAN") && !DomainUtil.isLoginAttributePresent(ldapName)) {
            Properties p = new Properties();
            p.put("LDAP_NAME", ldapName);
            p.put("ENABLE_STATUS", false);
            p.put("PREDEFINED", false);
            ArrayList finalList = new ArrayList();
            finalList.add(p);
            DomainUtil.setLoginAttributeList(finalList);
         }

         this.deleteCustomDetails(categId, columnName);
         this.alterCustomTable(tableName, columnName, dataType);
      } catch (Exception var31) {
         var31.printStackTrace();
      }

      return status;
   }

   public void updatePolicyLDAPAttribName(String old_ldapname, String new_ldapname) {
      try {
         if (!old_ldapname.equalsIgnoreCase("mail") && !old_ldapname.equalsIgnoreCase("mobile") && !old_ldapname.equalsIgnoreCase("department")) {
            Criteria criteria = new Criteria(Column.getColumn("SSPPolicyLDAPCriteria", "ATTRIB_LDAP_NAME"), old_ldapname, 0);
            DataObject dataObj = CommonUtil.getPersistence().get("SSPPolicyLDAPCriteria", criteria);
            if (!dataObj.isEmpty()) {
               Row r = dataObj.getFirstRow("SSPPolicyLDAPCriteria");
               r.set("ATTRIB_LDAP_NAME", new_ldapname);
               dataObj.updateRow(r);
               CommonUtil.getPersistence().update(dataObj);
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public Long deleteCustomFields(Long fieldId) {
      Long modifyId = null;
      Criteria criteria = new Criteria(Column.getColumn("ADSMCustomIds", "FIELD_ID"), fieldId, 0);
      Criteria fieldCrit = new Criteria(Column.getColumn("ADSMCustomFields", "FIELD_ID"), fieldId, 0);

      try {
         if (fieldId != null) {
            DataObject dataObj = CommonUtil.getPersistence().get("ADSMCustomIds", criteria);
            Iterator ite = dataObj.getRows("ADSMCustomIds", criteria);

            while (ite.hasNext()) {
               Row r = (Row)ite.next();
               int attribId = (Integer)r.get("ATTRIB_ID");
               Long categId = (Long)r.get("CATEGORY_ID");
               Criteria crit = new Criteria(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"), attribId, 0);
               DataObject dObj = CommonUtil.getPersistence().get("ADSMAttributeDetails", crit);
               modifyId = (Long)dObj.getValue("ADSMAttributeDetails", "MODIFY_ID", crit);
               String columnName = (String)dObj.getValue("ADSMAttributeDetails", "ATTRIB_COLUMN_NAME", crit);
               String ldapName = (String)dObj.getValue("ADSMAttributeDetails", "ATTRIB_LDAP_NAME", crit);
               CommonUtil.getPersistence().delete(crit);
               this.deleteCustomDetails(categId, columnName);
               crit = new Criteria(Column.getColumn("ADMPActionDetails", "ACTION_ID"), modifyId, 0);
               CommonUtil.getPersistence().delete(crit);
               crit = new Criteria(Column.getColumn("SSPSPDisplayColumn", "ATTRIB_ID"), attribId, 0);
               CommonUtil.getPersistence().delete(crit);
               crit = new Criteria(Column.getColumn("SSPSPSearchCriteria", "ATTRIB_ID"), attribId, 0);
               CommonUtil.getPersistence().delete(crit);
               Long IAMattrId = IAMAttributeHandler.getAttributeId(ldapName);
               if (IAMattrId > 18L) {
                  crit = new Criteria(Column.getColumn("ADSIAMADAttributes", "ATTRIB_ID"), IAMattrId, 0);
                  CommonUtil.getPersistence().delete(crit);
               }

               if (DomainUtil.isCustomLoginAttribute(ldapName)) {
                  Properties p = new Properties();
                  p.put("LDAP_NAME", ldapName);
                  DomainUtil.deleteFromLoginAttributeList(p);
               }
            }

            dataObj = CommonUtil.getPersistence().get("ADSMCustomFields", fieldCrit);
            dataObj.deleteRows("ADSMCustomFields", fieldCrit);
            CommonUtil.getPersistence().update(dataObj);
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      return modifyId;
   }

   public static void updateADSyncObjAttrib(String domainName) {
      try {
         Hashtable domainGenHash = DomainUtil.getDomainGenDetails("NAME", domainName, new String[]{"DISTINGUISHED_NAME"});
         Criteria crit = new Criteria(Column.getColumn("ADSADSyncResults", "BASE_DN"), domainGenHash.get("DISTINGUISHED_NAME"), 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSADSyncResults", "OBJECT_TYPE"), "user", 0));
         CommonUtil.getPersistence().delete(crit);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static boolean isPolicyLDAPCriteria(String ldap_name) {
      try {
         if (!ldap_name.equalsIgnoreCase("mail") && !ldap_name.equalsIgnoreCase("mobile") && !ldap_name.equalsIgnoreCase("department")) {
            Criteria criteria = new Criteria(Column.getColumn("SSPPolicyLDAPCriteria", "ATTRIB_LDAP_NAME"), ldap_name, 0);
            DataObject dataObj = CommonUtil.getPersistence().get("SSPPolicyLDAPCriteria", criteria);
            if (!dataObj.isEmpty()) {
               return true;
            }
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return false;
   }

   public boolean deleteCustomDetails(Long categId, String columnName) {
      boolean status = true;
      String tableName = this.tableArray[(int)categId.longValue() - 1];
      AlterTableQueryImpl alt = new AlterTableQueryImpl(tableName, columnName, 3);

      try {
         CommonUtil.getPersistence().alterTable(alt);
      } catch (Exception var7) {
         var7.printStackTrace();
         status = false;
      }

      return status;
   }

   public static String getFieldLDAPName(Long fieldId) {
      String ldapName = "";

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSMCustomFields", "FIELD_ID"), fieldId, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("ADSMCustomFields", criteria);
         Iterator ite = dataObj.getRows("ADSMCustomFields");

         while (ite.hasNext()) {
            Row r = (Row)ite.next();
            ldapName = (String)r.get("LDAP_NAME");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return ldapName;
   }

   public Properties getFieldRow(Long fieldId) {
      Properties p = new Properties();
      ArrayList list = new ArrayList();
      Criteria crit = new Criteria(Column.getColumn("ADSMCustomFields", "FIELD_ID"), fieldId, 0);
      Criteria criteria = new Criteria(Column.getColumn("ADSMCustomIds", "FIELD_ID"), fieldId, 0);

      try {
         DataObject dataObj = CommonUtil.getPersistence().get("ADSMCustomFields", crit);
         Row fieldRow = dataObj.getRow("ADSMCustomFields", crit);
         p.put("LDAP_NAME", fieldRow.get("LDAP_NAME"));
         p.put("DISPLAY_NAME", fieldRow.get("DISPLAY_NAME"));
         p.put("DATA_TYPE", fieldRow.get("DATA_TYPE"));
         p.put("UPDATE_FIELD_ID", fieldId);
         DataObject idObj = CommonUtil.getPersistence().get("ADSMCustomIds", criteria);
         Iterator ite = idObj.getRows("ADSMCustomIds", criteria);

         while (ite.hasNext()) {
            Row r = (Row)ite.next();
            Long categId = (Long)r.get("CATEGORY_ID");
            int attribId = (Integer)r.get("ATTRIB_ID");
            p.put("ATTRIB_ID", attribId);
            String customTable = this.tableArray[(int)categId.longValue() - 1];
            p.put(customTable, new Boolean("true"));
            list.add(customTable);
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return p;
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

   public Properties getAttributeProps(int[] ids) {
      Properties attribList = new Properties();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMAttributeDetails", "ATTRIB_ID"), ids, 8);
         DataObject obj = CommonUtil.getPersistence().get("ADSMAttributeDetails", crit);
         Iterator it = obj.getRows("ADSMAttributeDetails");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Properties prop = new Properties();
            prop.put("ATTRIB_ID", r.get("ATTRIB_ID"));
            prop.put("ATTRIB_DISP_NAME", r.get("ATTRIB_DISP_NAME"));
            prop.put("ATTRIB_LDAP_NAME", r.get("ATTRIB_LDAP_NAME"));
            prop.put("RELATIONAL_TYPE", r.get("RELATIONAL_TYPE"));
            prop.put("TABLE_NAME", r.get("TABLE_NAME"));
            prop.put("ATTRIB_COLUMN_NAME", r.get("ATTRIB_COLUMN_NAME"));
            attribList.put(r.get("ATTRIB_ID"), prop);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return attribList;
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

      return CommonUtil.getValidName(str);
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

   public static String getCustomColumnName(String colName) {
      colName = String.valueOf(colName.hashCode()).replace("-", "_");
      return "COL_" + colName;
   }

   public static Hashtable getCustomAttributesDataType() {
      Hashtable<String, String> h = new Hashtable<>();

      try {
         DataObject obj = CommonUtil.getPersistence().get("ADSMCustomFields", (Criteria)null);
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

   public static String getCustomAttribDate(String ldapName, String value, HttpServletRequest request, AdventNetResourceBundle rb) {
      String dateTime = null;

      try {
         if (rb == null) {
            rb = ResourceBundleMgr.getInstance().getBundle();
         }

         Long timeInMillis = Long.parseLong(value);
         if (!ldapName.equalsIgnoreCase("accountExpires") || timeInMillis != 0L && timeInMillis < 5223372036854775807L) {
            if (timeInMillis != 0L) {
               if (request != null) {
                  dateTime = TimeZoneUtil.getTimeInCustomFormat(CommonUtil.getSystemTimeFromFileTime(timeInMillis), request);
               } else {
                  HashMap dateFormatMap = TimeZoneUtil.getCustomDateFormat(1L);
                  dateTime = TimeZoneUtil.getTimeInCustomFormat(CommonUtil.getSystemTimeFromFileTime(timeInMillis), dateFormatMap, rb);
               }
            } else {
               dateTime = "0";
            }
         } else {
            dateTime = rb.getString("adssp.reports.adreport.status.never_expires");
         }
      } catch (Exception var7) {
         dateTime = null;
      }

      return dateTime;
   }

   public static JSONObject getConstrainedAttrib() {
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

   public static boolean isAttrInViewReports(int attribId) {
      boolean isPresent = false;

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMViewReports", "ATTRIB_ID"), attribId, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADSMViewReports", crit);
         if (!obj.isEmpty()) {
            isPresent = true;
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return isPresent;
   }

   public static boolean isAttrInEmpSearch(int attribId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPSPSearchCriteria", "ATTRIB_ID"), attribId, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPSPSearchCriteria", crit);
         if (!obj.isEmpty()) {
            return true;
         }

         crit = new Criteria(Column.getColumn("SSPSPDisplayColumn", "ATTRIB_ID"), attribId, 0);
         obj = CommonUtil.getPersistence().get("SSPSPDisplayColumn", crit);
         if (!obj.isEmpty()) {
            return true;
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
         DataObject dataObj = CommonUtil.getPersistence().get(sq);
         if (!dataObj.isEmpty()) {
            return true;
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return false;
   }
}
