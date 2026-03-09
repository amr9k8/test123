package com.adventnet.sym.adsm.common.webclient.admin;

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
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.admin.SearchProfileHandler;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import com.adventnet.sym.adsm.common.server.model.ObjectClass;
import com.adventnet.sym.adsm.common.server.reports.ReportAttributeHandler;
import com.adventnet.sym.adsm.common.server.reports.ReportHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.SearchQueue;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.TimeZoneUtil;
import com.adventnet.sym.adsm.common.webclient.reports.AbstractListener;
import com.adventnet.sym.adsm.common.webclient.util.ClientUtil;
import com.adventnet.sym.adsm.common.webclient.util.PhotoUpload;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.directorysearch.DirectorySearchHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import java.io.File;
import java.io.PrintWriter;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

public class SearchListener extends AbstractListener {
   private SearchQueue queue = null;
   private String searchType = null;
   private String searchString = null;
   private ArrayList objectClasses = null;
   private ArrayList searchBy = new ArrayList();
   private Hashtable searchProfile = new Hashtable();
   private static Logger logger = Logger.getLogger(SearchListener.class.getName());

   @Override
   public void setGenerationId(Long genID) {
      this.generationId = genID;
   }

   @Override
   public Long getGenerationId() {
      return this.generationId;
   }

   @Override
   public void shutDownQueue() {
   }

   public SearchListener() {
      this.reportId = new Integer(10001);
   }

   public void init(HttpServletRequest request) {
      HttpSession session = request.getSession();
      this.queue = new SearchQueue();
      session.setAttribute("searchQueue", this.queue);
      Long profileId = 1L;
      this.searchProfile = SearchProfileHandler.getInstance().getSearchProfileDetails(profileId);
      this.objectClasses = SearchProfileHandler.getInstance().getObjectClassValues(profileId);
      Hashtable reportProps = new Hashtable();
      reportProps.put("REPORT_ID", this.reportId);
      reportProps.put("LOGIN_ID", this.loginId);
      reportProps.put("DOMAIN_NAME", "");
      reportProps.put("DESCRIPTION", "");
      reportProps.put("STATUS", new Long(0L));
      this.generationId = ReportHandler.addReportGenerationDetails(reportProps);
   }

   public void initGroup() {
      this.initGroup(null);
   }

   public void initGroup(HttpServletRequest request) {
      try {
         String domName = "";
         if (request != null) {
            HttpSession session = request.getSession();
            this.queue = (SearchQueue)session.getAttribute("searchGroupQueue");
            if (this.queue == null) {
               this.queue = new SearchQueue();
               session.setAttribute("searchGroupQueue", this.queue);
            }

            domName = request.getParameter("DOMAIN_NAME");
         } else {
            if (this.queue == null) {
               this.queue = new SearchQueue();
            }

            domName = this.domainName;
         }

         Long profileId = 1L;
         int priority = 1;
         this.searchProfile.put("HIDE_DISABLED_USERS", "0");
         ArrayList groupAttibs = (ArrayList)SearchProfileHandler.getInstance().getAllAttributes(new String[]{"group"}).get("group");
         ArrayList dCs = new ArrayList();
         ArrayList dCDetails = new ArrayList();
         ArrayList sCs = new ArrayList();
         ArrayList sCDetails = new ArrayList();

         for (int j = 0; j < groupAttibs.size(); j++) {
            Properties prop = (Properties)groupAttibs.get(j);
            if ("member".equalsIgnoreCase((String)prop.get("ATTRIB_LDAP_NAME")) || "cn".equalsIgnoreCase((String)prop.get("ATTRIB_LDAP_NAME"))) {
               Properties attrib = new Properties();
               String disName = (String)prop.get("ATTRIB_DISP_NAME");
               dCs.add(disName);
               attrib.put("ATTRIB_ID", prop.get("ATTRIB_ID"));
               attrib.put("ATTRIB_LDAP_NAME", prop.get("ATTRIB_LDAP_NAME"));
               attrib.put("ATTRIB_DISP_NAME", disName);
               attrib.put("PRIORITY", priority++);
               dCDetails.add(attrib);
            }
         }

         Criteria cri = new Criteria(Column.getColumn("SSPSPObjects", "OBJECT_ID"), 3L, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("SSPSPObjects", cri);
         Iterator iterator = dataObject.getRows("SSPSPObjects");

         while (iterator.hasNext()) {
            Properties objProp = new Properties();
            Row objRow = (Row)iterator.next();
            String obj = (String)objRow.get("OBJECT_CLASS");
            String isObjEn = "1";
            objProp.put("OBJECT_LDAP_CRITERIA", objRow.get("LDAP_CRITERIA"));
            objProp.put("IS_OBJECT_ENABLED", isObjEn);
            objProp.put("SEL_DIS_COLS", dCs);
            objProp.put("SEL_SEA_CRIS", sCs);
            objProp.put("SEL_DIS_COLS_DET", dCDetails);
            objProp.put("SEL_SEA_CRIS_DET", sCDetails);
            this.searchProfile.put(obj, objProp);
         }

         this.objectClasses = new ArrayList();
         this.objectClasses.add("group");
         ArrayList ouList = new ArrayList();
         Hashtable domainVsOus = new Hashtable();
         ouList.add(DomainHandler.getDefaultNamingContext(domName));
         domainVsOus.put(domName, ouList);
         this.searchProfile.put("DOMAIN_VS_OUS", domainVsOus);
      } catch (Exception var17) {
         var17.printStackTrace();
      }
   }

   @Override
   public void executeTask(ArrayList containerList, Hashtable dnDomainNameMap, Hashtable inputs) {
      try {
         logger.log(Level.INFO, "SearchListener executeTask domainName : " + this.domainName);
         this.domainName = (String)dnDomainNameMap.get(containerList.get(0));
         this.baseTableName = null;
         this.resultTableName = null;
         logger.log(Level.INFO, "SearchListener executeTask domainName : " + this.domainName);
         this.initGroup();
         this.start();
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public void start() {
      try {
         this.start(null);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public void start(HttpServletRequest request) {
      try {
         if (!this.isCompleted) {
            return;
         }

         this.isCompleted = false;
         this.continueAction = true;
         this.loginId = new Long(1L);
         Hashtable reportProps = new Hashtable();
         reportProps.put("REPORT_ID", this.reportId);
         reportProps.put("LOGIN_ID", this.loginId);
         reportProps.put("DOMAIN_NAME", "");
         reportProps.put("DESCRIPTION", "");
         reportProps.put("STATUS", new Long(0L));
         this.generationId = ReportHandler.addReportGenerationDetails(reportProps);
         String searchAttribs = null;
         if (request != null) {
            searchAttribs = request.getParameter("searchBy");
            this.searchType = request.getParameter("searchType");
            this.searchString = request.getParameter("searchString");
         }

         if (searchAttribs == null) {
            searchAttribs = "ALL_FIELDS";
         }

         this.searchBy = new ArrayList<>(Arrays.asList(searchAttribs.split(";;;")));
         SearchListener.Action action = new SearchListener.Action(this.loginId, this);
         action.start();
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   @Override
   protected void updateQueue() {
      if (this.updateDetails) {
         while (!this.queue.isCompleted()) {
            try {
               Thread.sleep(100L);
            } catch (Exception var2) {
               var2.printStackTrace();
            }
         }
      }
   }

   @Override
   protected void completedAction() {
      if (this.updateDetails) {
         logger.log(Level.INFO, "Receiving Completed Action");
         this.updateQueue();
         logger.log(Level.INFO, "Updating Completed Action");
         ReportHandler.updateReportGenerationDetails(this.generationId, 1, this.desc, this.loginId);
      }

      this.isCompleted = true;
   }

   @Override
   public synchronized void addRow(Properties prop) {
      try {
         ArrayList objectClass = (ArrayList)prop.get("objectClass");
         if (objectClass == null) {
            objectClass = (ArrayList)prop.get("ObjectClass");
         }

         if (objectClass == null) {
            logger.log(Level.FINE, "No Object Class " + prop);
            return;
         }

         String objClass = ((String)objectClass.get(objectClass.size() - 1)).toLowerCase();
         String guid = this.getGuid(prop);
         if (guid == null || PolicyHandler.isUserRestricted(guid)) {
            logger.log(Level.FINE, "SID is NULL for the Properties or Restricted : " + prop);
            return;
         }

         this.totalCount++;
         Hashtable tableRowMap = new Hashtable();
         Hashtable uiValues = new Hashtable();
         Hashtable relationalTableRowMap = new Hashtable();
         this.addRow(prop, guid, tableRowMap, relationalTableRowMap, uiValues, objClass);
         this.queue.addToQueue(objClass, guid, tableRowMap, relationalTableRowMap);
         if (!this.guidList.contains(guid)) {
            this.guidList.add(guid);
         }

         StringBuffer b = new StringBuffer();
         b.append("[");
         ArrayList viewAttributeList = ReportAttributeHandler.getInstance().getViewAttributes(this.reportId, objClass);

         for (int i = 0; i < viewAttributeList.size(); i++) {
            Integer attributeId = (Integer)viewAttributeList.get(i);
            b.append("'");
            String s = (String)uiValues.get(attributeId);
            if (s != null && !s.trim().equalsIgnoreCase("")) {
               s = this.getDynamicUpdateValues(attributeId, s);
               b.append(s);
            } else {
               b.append("-");
            }

            b.append("'");
            if (i != viewAttributeList.size() - 1) {
               b.append(",");
            }
         }

         b.append("]");
         this.queue.checkForNextUpdate();
      } catch (Exception var13) {
         var13.printStackTrace();
      }
   }

   private void addRow(Properties prop, String guid, Hashtable tableRowMap, Hashtable relationalTableRowMap, Hashtable uiValues, String objectClass) {
      try {
         ArrayList values = null;
         ArrayList tableNames = ReportAttributeHandler.getInstance().getTableNames(this.reportId, objectClass);
         ObjectClass objClass = SearchProfileHandler.getInstance().getObjectClass(objectClass);
         String baseTable = objClass.getBaseTable();
         int baseTableIndex = tableNames.indexOf(baseTable);
         if (baseTableIndex > 0) {
            tableNames.remove(baseTableIndex);
            tableNames.add(0, baseTable);
         }

         ArrayList viewAttributeList = ReportAttributeHandler.getInstance().getViewAttributes(this.reportId, objectClass);
         String sid = null;
         ArrayList sidList = (ArrayList)prop.get("objectSID");
         if (sidList != null && sidList.size() != 0) {
            sid = (String)sidList.get(0);
         }

         for (int i = 0; i < tableNames.size(); i++) {
            String tableName = (String)tableNames.get(i);
            ArrayList attributeList = ReportAttributeHandler.getInstance().getAttributes(tableName, this.reportId, objectClass);
            ArrayList rowList = new ArrayList();
            Row r = null;
            Integer relationalType = null;
            ArrayList multipleTableRowList = new ArrayList();

            for (int j = 0; j < attributeList.size(); j++) {
               Properties p = (Properties)attributeList.get(j);
               String ldapName = (String)p.get("ATTRIB_LDAP_NAME");
               String columnName = (String)p.get("ATTRIB_COLUMN_NAME");
               Integer attributeId = (Integer)p.get("ATTRIB_ID");
               relationalType = (Integer)p.get("RELATIONAL_TYPE");
               Long dataHandlerType = (Long)p.get("DATA_HANDLER_TYPE");
               if (this.toBeExecutedAttributeList == null || this.toBeExecutedAttributeList.contains(ldapName)) {
                  values = (ArrayList)prop.get(ldapName);
                  values = this.getDBCustomizedValues(columnName, ldapName, prop);
                  StringBuffer buf = new StringBuffer();
                  if (relationalType.equals(new Integer(1))) {
                     buf.append("-");
                     if (values != null && !values.isEmpty()) {
                        for (int k = 0; k < values.size(); k++) {
                           String value = (String)values.get(k);
                           Row r1 = null;
                           if (multipleTableRowList.size() > k) {
                              r1 = (Row)multipleTableRowList.get(k);
                           } else {
                              r1 = new Row(tableName);
                              multipleTableRowList.add(k, r1);
                           }

                           r1.set(columnName, value);
                           r1.set(this.tableKey, guid);
                           buf.append(value);
                           if (k != values.size() - 1) {
                              buf.append(",");
                           }
                        }
                     } else {
                        if (r == null) {
                           r = new Row(tableName);
                        }

                        r.set(columnName, "-");
                     }
                  } else if (values != null && !values.isEmpty()) {
                     if (r == null) {
                        r = new Row(tableName);
                     }

                     r.set(columnName, values.get(0));
                     buf.append(values.get(0));
                  } else {
                     if (r == null) {
                        r = new Row(tableName);
                     }

                     Object valuex = "-";
                     String columnType = r.getColumnType(columnName);
                     if (dataHandlerType.equals(1L) || dataHandlerType.equals(3L)) {
                        r.set(columnName, "-");
                     }

                     buf.append("-");
                  }

                  if (viewAttributeList.contains(attributeId)) {
                     uiValues.put(attributeId, buf.toString());
                  }
               }
            }

            if (baseTable.equals(tableName) && sid != null) {
               r.set("SID_STRING", sid);
            }

            if (r != null) {
               r.set(this.tableKey, guid);
               rowList.add(r);
            }

            if (multipleTableRowList.size() > 0) {
               rowList.addAll(multipleTableRowList);
            }

            if (relationalType.equals(new Integer(0))) {
               tableRowMap.put(tableName, rowList);
            } else {
               relationalTableRowMap.put(tableName, rowList);
            }
         }
      } catch (Exception var32) {
         var32.printStackTrace();
      }
   }

   @Override
   public void controlUI(PrintWriter o) {
      if (!this.isCompleted) {
         this.out = o;
         boolean actionSet = false;

         while (!this.isCompleted && this.continueAction) {
            try {
               if (this.continueAction && !this.out.checkError() && !actionSet) {
               }

               Thread.sleep(this.sleepMillis);
               if (this.sleepMillis == 700L) {
                  this.sleepMillis = 200L;
               }
            } catch (Exception var4) {
               var4.printStackTrace();
               this.out.write("<b> Error Occured : " + var4.getMessage() + " </b>");
            }
         }

         if (!this.out.checkError() && this.isCompleted) {
            this.out.flush();
         }

         this.out = null;
      }
   }

   public void setReportRows(HttpServletRequest request) {
      Long profileId = 1L;
      this.searchProfile = SearchProfileHandler.getInstance().getSearchProfileDetails(profileId);
      this.objectClasses = SearchProfileHandler.getInstance().getObjectClassValues(profileId);
      Properties countProps = this.getObjCounts(this.objectClasses);
      int recordsCount = (Integer)countProps.get("TOTAL_COUNT");
      if (recordsCount > 0) {
         String rangeStr = request.getParameter("RANGE");
         String startIndexStr = request.getParameter("FROM_INDEX");
         String sortIndexStr = request.getParameter("sortIndex");
         String ascending = request.getParameter("ascending");
         if (ascending == null) {
            ascending = "true";
         }

         int range = rangeStr != null ? Integer.parseInt(rangeStr) : 25;
         int showRange = range;
         int startIndex = startIndexStr != null ? Integer.parseInt(startIndexStr) : 1;
         int sortIndex = sortIndexStr != null ? Integer.parseInt(sortIndexStr) : 0;
         Hashtable allAtts = SearchProfileHandler.getInstance().getAllAttributes(new String[]{"user", "contact", "group"});
         Hashtable resultHash = new Hashtable();
         ArrayList objClasses = new ArrayList();
         int resultCount = 0;
         int objsCount = 0;

         for (int j = 0; j < this.objectClasses.size(); j++) {
            String obj = (String)this.objectClasses.get(j);
            Properties objDet = (Properties)this.searchProfile.get(obj);
            String isObjEn = (String)objDet.get("IS_OBJECT_ENABLED");
            int objCount = (Integer)countProps.get(obj);
            if (isObjEn.equals("1") && objCount > 0) {
               objsCount += objCount;
               int fromIndex = objCount - (objsCount - startIndex);
               logger.log(
                  Level.INFO,
                  "Object : "
                     + obj
                     + ". startIndex : "
                     + startIndex
                     + ". fromIndex : "
                     + fromIndex
                     + ". objCount : "
                     + objCount
                     + ". objsCount : "
                     + objsCount
                     + ". range : "
                     + range
               );
               if (fromIndex <= objsCount) {
                  ArrayList displayColumns = this.getDisplayColumnProps((ArrayList)allAtts.get(obj), (ArrayList)objDet.get("SEL_DIS_COLS"));
                  Hashtable multipleValuesSids = new Hashtable();
                  ArrayList list = this.getRows(request, displayColumns, obj, sortIndex, Boolean.valueOf(ascending), fromIndex, showRange, multipleValuesSids);
                  ReportHandler.getMultipleValues(displayColumns, multipleValuesSids);
                  this.getCustomizedMultipleValues(multipleValuesSids);
                  Properties props = new Properties();
                  props.put("DISPLAY_COLUMS", displayColumns);
                  props.put("RESULT", list);
                  props.put("multipleValuesSids", multipleValuesSids);
                  resultHash.put(obj, props);
                  objClasses.add(obj);
                  resultCount += list.size();
                  showRange = range - resultCount;
                  if (showRange < 1) {
                     break;
                  }
               }
            }
         }

         request.setAttribute("result", resultHash);
         request.setAttribute("objClasses", objClasses);
         request.setAttribute("sortIndex", sortIndex);
         request.setAttribute("ascending", ascending);
         request.setAttribute("recordsCount", recordsCount);
         request.setAttribute("objCounts", countProps);
      } else if (this.errorMessage != null) {
         request.setAttribute("errorMsg", this.errorMessage);
      } else {
         request.setAttribute("errorMsg", "adssp.common.text.no_result_avail");
      }
   }

   private ArrayList getRows(
      HttpServletRequest request,
      ArrayList displayCols,
      String objClass,
      int sortIndex,
      boolean ascending,
      int startIndex,
      int numOfObjects,
      Hashtable multipleValuesSids
   ) {
      ArrayList resultList = new ArrayList();
      ArrayList tableNames = new ArrayList();
      String sortTableName = null;
      String sortColumn = null;
      ObjectClass objectClass = SearchProfileHandler.getInstance().getObjectClass(objClass);
      String resultTable = objectClass.getResultTable();
      Table baseTable = Table.getTable(resultTable);
      SelectQueryImpl sq = new SelectQueryImpl(baseTable);
      int noOfColumns = displayCols.size();
      boolean relationalTypePresent = false;
      Hashtable customAttribDataTypeMap = ReportAttributeHandler.getCustomAttributesDataType();
      if (sortIndex >= noOfColumns || sortIndex < 0) {
         sortIndex = 0;
      }

      for (int i = 0; i < noOfColumns; i++) {
         Properties attributeProp = (Properties)displayCols.get(i);
         if (attributeProp == null) {
            displayCols.remove(i);
            attributeProp = (Properties)displayCols.get(i);
            noOfColumns--;
         }

         String columnName = attributeProp.getProperty("ATTRIB_COLUMN_NAME");
         String tableName = attributeProp.getProperty("TABLE_NAME");
         Integer relationalType = (Integer)attributeProp.get("RELATIONAL_TYPE");
         if (relationalType.equals(new Integer(1))) {
            relationalTypePresent = true;
         } else {
            sq.addSelectColumn(Column.getColumn(tableName, columnName, "COL" + i));
            if (!tableNames.contains(tableName)) {
               tableNames.add(tableName);
            }

            if (i == sortIndex || sortColumn == null) {
               sortTableName = tableName;
               sortColumn = columnName;
            }
         }
      }

      for (int i = 0; i < tableNames.size(); i++) {
         sq.addJoin(new Join(baseTable, Table.getTable((String)tableNames.get(i)), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2));
      }

      sq.addSortColumn(new SortColumn(Column.getColumn(sortTableName, sortColumn), ascending));
      sq.setCriteria(new Criteria(Column.getColumn(resultTable, "REPORT_GENERATION_ID"), this.generationId, 0));
      sq.setRange(new Range(startIndex, numOfObjects));
      String[] longDataTypeColumns = ReportUtil.longDataTypeColumns;
      ArrayList longDataTypeColsArray = new ArrayList();

      for (int i = 0; i < longDataTypeColumns.length; i++) {
         longDataTypeColsArray.add(longDataTypeColumns[i]);
      }

      Connection connection = null;
      DataSet dataSet = null;

      try {
         this.rb = ResourceBundleMgr.getInstance().getBundle(request);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            Hashtable resultHash = new Hashtable();
            String guid = "";

            for (int i = 0; i < noOfColumns; i++) {
               Properties prop = (Properties)displayCols.get(i);
               String attDisName = prop.getProperty("ATTRIB_DISP_NAME");
               String colName = prop.getProperty("ATTRIB_COLUMN_NAME");
               String ldapName = prop.getProperty("ATTRIB_LDAP_NAME");
               Integer relationalType = (Integer)prop.get("RELATIONAL_TYPE");
               if (relationalType.equals(new Integer(1))) {
                  relationalTypePresent = true;
               } else {
                  String val = dataSet.getString("COL" + i);
                  if (val == null) {
                     val = "-";
                  }

                  if (colName.equals("OBJECT_GUID")) {
                     guid = val;
                  }

                  if (colName.equals("ACCOUNT_EXPIRY_DATE") && !val.equals("-")) {
                     if (!val.equals("0") && Long.parseLong(val) < 5223372036854775807L) {
                        val = TimeZoneUtil.getTimeInCustomFormat(CommonUtil.getSystemTimeFromFileTime(Long.parseLong(val)), request);
                        val = ClientUtil.getLocalizedString(val);
                     } else {
                        val = this.rb.getString("adssp.reports.adreport.status.never_expires");
                     }
                  } else if (colName.equals("PASSWORD_EXPIRY_DATE") && !val.equals("-")) {
                     if (val.equals("0")) {
                        val = this.rb.getString("adssp.reports.adreport.status.never_expires");
                     } else {
                        val = TimeZoneUtil.getTimeInCustomFormat(Long.parseLong(val), request);
                        val = ClientUtil.getLocalizedString(val);
                     }
                  } else if (longDataTypeColsArray.contains(colName) && !val.equals("-")) {
                     val = TimeZoneUtil.getTimeInCustomFormat(CommonUtil.getDateFromFileTime(Long.parseLong(val)), request);
                     val = ClientUtil.getLocalizedString(val);
                  } else if ("DATETIME".equals((String)customAttribDataTypeMap.get(ldapName.toLowerCase())) && !val.equals("-")) {
                     val = ReportAttributeHandler.getCustomAttribDate(ldapName, val, request, this.rb);
                     if (val == null) {
                        val = "";
                     }
                  }

                  resultHash.put(attDisName, val);
                  resultHash.put(attDisName + "_order", i);
               }
            }

            if (relationalTypePresent) {
               multipleValuesSids.put(guid, new Hashtable());
            }

            resultList.add(resultHash);
         }

         dataSet.close();
      } catch (Exception var50) {
         var50.printStackTrace();
      } finally {
         try {
            if (dataSet != null) {
               try {
                  dataSet.close();
               } catch (Exception var48) {
                  var48.printStackTrace();
               }
            }

            if (connection != null) {
               try {
                  connection.close();
               } catch (Exception var47) {
                  var47.printStackTrace();
               }
            }
         } catch (Exception var49) {
            var49.printStackTrace();
         }
      }

      return resultList;
   }

   private String getSearchCriteria(ArrayList searchCris, String obj, String objLDAPCri, Long hideDisabledUsers) {
      StringBuffer buf = new StringBuffer();
      buf.append("(&" + objLDAPCri);
      if (hideDisabledUsers.equals(1L)) {
         buf.append("(!(userAccountControl:1.2.840.113556.1.4.803:=2))");
      }

      if (searchCris.size() == 0) {
         buf.append(")");
      } else {
         buf.append("(|");
         Boolean sByAllFields = this.searchBy.contains("ALL_FIELDS");

         for (int i = 0; i < searchCris.size(); i++) {
            Properties p = (Properties)searchCris.get(i);
            int attId = (Integer)p.get("ATTRIB_ID");
            String ldapName = (String)p.get("ATTRIB_LDAP_NAME");
            String ldapCriteria = (String)p.get("LDAP_CRITERIA");
            if (sByAllFields || this.searchBy.contains(obj + "_" + attId)) {
               buf.append(ldapCriteria);
               if (!sByAllFields) {
                  break;
               }
            }
         }

         buf.append("))");
      }

      String s = buf.toString();
      String searchQuery;
      if (this.searchString != null) {
         searchQuery = this.searchString;
         searchQuery = StrUtil.ldapEscape(searchQuery);
         if (this.searchType == null || this.searchType.equals("contains")) {
            searchQuery = "*" + searchQuery + "*";
         } else if (this.searchType.equals("startsWith")) {
            searchQuery = searchQuery + "*";
         } else if (this.searchType.equals("endsWith")) {
            searchQuery = "*" + searchQuery;
         }
      } else {
         searchQuery = "*";
      }

      while (s.contains("%searchString%")) {
         s = s.replace("%searchString%", searchQuery);
      }

      logger.log(Level.INFO, "searchQuery :: " + s);
      return s;
   }

   public ArrayList getSearchAttributes(ArrayList displayCols) {
      ArrayList attributeList = new ArrayList();

      for (int j = 0; j < displayCols.size(); j++) {
         Properties p = (Properties)displayCols.get(j);
         if (!attributeList.contains(p.get("ATTRIB_LDAP_NAME"))) {
            attributeList.add(p.get("ATTRIB_LDAP_NAME"));
         }
      }

      if (!attributeList.contains("objectGUID")) {
         attributeList.add("objectGUID");
      }

      if (!attributeList.contains("distinguishedName")) {
         attributeList.add("distinguishedName");
      }

      if (!attributeList.contains("objectSID")) {
         attributeList.add("objectSID");
      }

      if (!attributeList.contains("objectClass")) {
         attributeList.add("objectClass");
      }

      if (!attributeList.contains("sAMAccountName")) {
         attributeList.add("sAMAccountName");
      }

      if (!attributeList.contains("displayName")) {
         attributeList.add("displayName");
      }

      if (!attributeList.contains("givenName")) {
         attributeList.add("givenName");
      }

      if (!attributeList.contains("sn")) {
         attributeList.add("sn");
      }

      if (!attributeList.contains("primaryGroupID")) {
         attributeList.add("primaryGroupID");
      }

      if (!attributeList.contains("cn")) {
         attributeList.add("cn");
      }

      if (!attributeList.contains("name")) {
         attributeList.add("name");
      }

      return attributeList;
   }

   private Properties getObjCounts(ArrayList objectClasses) {
      Properties countProps = new Properties();
      int totalResultCount = 0;

      try {
         for (int i = 0; i < objectClasses.size(); i++) {
            String objClass = (String)objectClasses.get(i);
            ObjectClass objectClass = SearchProfileHandler.getInstance().getObjectClass(objClass);
            Properties objDet = (Properties)this.searchProfile.get(objClass);
            String isObjEn = (String)objDet.get("IS_OBJECT_ENABLED");
            int objCount = 0;
            if (isObjEn.equals("1")) {
               String baseTable = objectClass.getBaseTable();
               String resultTable = objectClass.getResultTable();
               SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable(baseTable));
               Join join = new Join(baseTable, resultTable, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
               Criteria criteria = new Criteria(new Column(resultTable, "REPORT_GENERATION_ID"), this.generationId, 0);
               selectQuery.addJoin(join);
               selectQuery.setCriteria(criteria);
               objCount += DBUtil.getCount(selectQuery);
               totalResultCount += objCount;
            }

            countProps.put(objClass, objCount);
         }

         countProps.put("TOTAL_COUNT", totalResultCount);
      } catch (Exception var15) {
         logger.log(Level.SEVERE, ":: Exception in the getObjCounts():: " + var15.getMessage(), (Throwable)var15);
      }

      return countProps;
   }

   public ArrayList getDisplayColumnProps(ArrayList allAtts, ArrayList selDisCols) {
      ArrayList displayColumns = new ArrayList();
      Map hashMap = new HashMap();
      int size = selDisCols.size();
      int hashMapKey = 0;

      try {
         for (int j = 0; j < allAtts.size(); j++) {
            Properties prop = (Properties)allAtts.get(j);
            String attDisName = (String)prop.get("ATTRIB_DISP_NAME");
            if (selDisCols.contains(attDisName)
               || attDisName.equals("adssp.xml.attributedetails.dn")
               || attDisName.equals("adssp.xml.attributedetails.guid")
               || attDisName.equals("adssp.xml.attributedetails.domainName")) {
               if (selDisCols.contains(attDisName)) {
                  hashMap.put(hashMapKey++, prop);
               } else {
                  hashMap.put(hashMapKey++, prop);
               }
            }
         }

         for (int jx = 0; jx < hashMap.size(); jx++) {
            displayColumns.add(hashMap.get(jx));
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return displayColumns;
   }

   public ArrayList getDisplayColumnNames(ArrayList allAtts, ArrayList selDisCols) {
      ArrayList displayColumns = new ArrayList();

      try {
         for (int j = 0; j < selDisCols.size(); j++) {
            String displayColumn = (String)selDisCols.get(j);

            for (int i = 0; i < allAtts.size(); i++) {
               Properties prop = (Properties)allAtts.get(i);
               String attDisName = (String)prop.get("ATTRIB_DISP_NAME");
               if (displayColumn.equals(attDisName)) {
                  displayColumns.add(prop);
                  break;
               }
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return displayColumns;
   }

   @Override
   protected void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener) throws Exception {
   }

   public class Action extends Thread {
      private NativeListener listener = null;
      private Long loginId = null;

      public Action(Long loginId, NativeListener li) {
         this.loginId = loginId;
         this.listener = li;
      }

      @Override
      public void run() {
         SearchListener.this.errorMessage = null;
         SearchListener.this.guidList = new ArrayList();
         Hashtable tableProps = new Hashtable();
         tableProps.put("generationId", SearchListener.this.generationId);
         Hashtable domainVsOus = (Hashtable)SearchListener.this.searchProfile.get("DOMAIN_VS_OUS");
         String photoPath = PhotoUpload.photoPath;
         CommonUtil.deleteFiles(photoPath);
         File path = new File(photoPath);
         if (!path.exists()) {
            path.mkdirs();
         }

         if (domainVsOus != null && domainVsOus.size() > 0) {
            for (int j = 0; j < SearchListener.this.objectClasses.size(); j++) {
               String obj = (String)SearchListener.this.objectClasses.get(j);
               Properties objDet = (Properties)SearchListener.this.searchProfile.get(obj);
               Long hideDisabledUsers = Long.parseLong((String)SearchListener.this.searchProfile.get("HIDE_DISABLED_USERS"));
               String isObjEn = (String)objDet.get("IS_OBJECT_ENABLED");
               if (isObjEn.equals("1")) {
                  ArrayList searchCris = (ArrayList)objDet.get("SEL_SEA_CRIS_DET");
                  ArrayList displayCols = (ArrayList)objDet.get("SEL_DIS_COLS_DET");
                  ArrayList attributeList = SearchListener.this.getSearchAttributes(displayCols);
                  SearchListener.this.checkAttributeList(attributeList);
                  String photoAttrib = SearchProfileHandler.getInstance().getPhotoAttrib(this.loginId);
                  if (photoAttrib != null) {
                     attributeList.add(photoAttrib);
                  }

                  String searchQuery = SearchListener.this.getSearchCriteria(searchCris, obj, (String)objDet.get("OBJECT_LDAP_CRITERIA"), hideDisabledUsers);
                  Enumeration e = domainVsOus.keys();

                  while (e.hasMoreElements()) {
                     SearchListener.this.domainName = (String)e.nextElement();
                     ArrayList secOUList = (ArrayList)domainVsOus.get(SearchListener.this.domainName);
                     ArrayList ouList = secOUList.size() > 1 ? DirectorySearchHandler.getParentOUs(secOUList) : secOUList;
                     tableProps.put("domainName", SearchListener.this.domainName);
                     SearchListener.this.queue.setTableProps(tableProps);

                     for (int i = 0; i < ouList.size(); i++) {
                        try {
                           String dn = (String)ouList.get(i);
                           Properties searchFilters = new Properties();
                           ADHandler.getObjects(SearchListener.this.domainName, this.loginId, dn, attributeList, searchQuery, this.listener, searchFilters);
                        } catch (Exception var21) {
                           SearchListener.this.errorMessage = var21.getMessage();
                           var21.printStackTrace();
                        }
                     }

                     SearchListener.this.updateQueue();
                  }
               }
            }
         }

         SearchListener.logger.log(Level.INFO, "Completed the Reports Count : " + SearchListener.this.totalCount);
         SearchListener.this.updatedCount = 0;
         SearchListener.this.totalCount = 0;
         SearchListener.this.completedAction();
      }
   }
}
