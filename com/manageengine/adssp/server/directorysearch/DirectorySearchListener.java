package com.manageengine.adssp.server.directorysearch;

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
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.model.DirectoryObjectAPI;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import com.adventnet.sym.adsm.common.server.model.ObjectClass;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.reports.listener.AbstractListener;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class DirectorySearchListener extends AbstractListener implements DirectorySearchConstants {
   private static Logger logger = Logger.getLogger(DirectorySearchListener.class.getName());
   private ArrayList searchBy = new ArrayList();
   private JSONObject searchProfile = new JSONObject();
   private ArrayList objectClasses = null;
   private DirectorySearchQueue queue = null;
   private String searchType = null;
   private String searchString = null;
   private String serverHost = null;
   private String protocol = null;
   private String context = null;
   private int port = 80;
   public static String photoPath = "..\\\\webapps\\\\adssp\\\\temp\\\\photos\\\\";
   public static String photoFormat = ".jpeg";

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
      this.queue.shutDown();
   }

   public DirectorySearchListener() {
      this.reportId = new Integer(10001);
   }

   public JSONObject getSearchProfile() {
      return this.searchProfile;
   }

   public void init(HttpServletRequest request) {
      HttpSession session = request.getSession();
      Long profileId = 1L;
      this.searchProfile = DirectorySearchHandler.getInstance().getSearchProfileDetails(profileId);
      this.objectClasses = DirectorySearchHandler.getInstance().getObjectClassValues(profileId);
      this.queue = new DirectorySearchQueue();
      session.setAttribute("searchQueue", this.queue);
      this.auditReportGeneration();
      this.protocol = request.getScheme();
      this.serverHost = request.getServerName();
      this.port = request.getServerPort();
      this.context = request.getContextPath();
   }

   private void auditReportGeneration() {
      Hashtable reportProps = new Hashtable();
      reportProps.put("REPORT_ID", this.reportId);
      reportProps.put("LOGIN_ID", this.loginId);
      reportProps.put("DOMAIN_NAME", "");
      reportProps.put("DESCRIPTION", "");
      reportProps.put("STATUS", new Long(0L));
      this.generationId = ReportHandler.addReportGenerationDetails(reportProps);
   }

   public void start() {
      try {
         this.start(null);
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public void start(JSONObject requestObject) {
      try {
         if (!this.isCompleted) {
            return;
         }

         this.isCompleted = false;
         this.continueAction = true;
         this.loginId = new Long(1L);
         this.auditReportGeneration();
         String searchAttribs = null;
         if (requestObject != null && requestObject.length() > 0) {
            JSONObject filterParams = requestObject.optJSONObject("FILTER_PARAMS");
            if (filterParams != null) {
               searchAttribs = filterParams.optString("searchBy");
               this.searchType = filterParams.optString("searchType");
               this.searchString = filterParams.optString("searchString");
            }
         }

         if (searchAttribs == null) {
            searchAttribs = "ALL_FIELDS";
         }

         this.searchBy = new ArrayList<>(Arrays.asList(searchAttribs.split(";;;")));
         DirectorySearchListener.Action action = new DirectorySearchListener.Action(this.loginId, this);
         action.start();
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   @Override
   public void executeTask(ArrayList containerList, Hashtable dnDomainNameMap, JSONObject inputs) {
   }

   @Override
   public void executeTask(ArrayList containerList, JSONObject dnDomainNameMap, JSONObject inputs) {
      try {
         logger.log(Level.INFO, "DirectorySearchListener executeTask domainName : " + this.domainName);
         this.domainName = dnDomainNameMap.optString((String)containerList.get(0), null);
         this.baseTableName = null;
         this.resultTableName = null;
         logger.log(Level.INFO, "DirectorySearchListener executeTask domainName : " + this.domainName);
         this.initGroup();
         this.start();
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   @Override
   protected void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener) throws Exception {
   }

   public void initGroup() {
      this.initGroup(null);
   }

   public void initGroup(HttpServletRequest request) {
      try {
         String domName = "";
         if (request != null) {
            HttpSession session = request.getSession();
            this.queue = (DirectorySearchQueue)session.getAttribute("searchGroupQueue");
            if (this.queue == null) {
               this.queue = new DirectorySearchQueue();
               session.setAttribute("searchGroupQueue", this.queue);
            }

            domName = request.getParameter("DOMAIN_NAME");
         } else {
            if (this.queue == null) {
               this.queue = new DirectorySearchQueue();
            }

            domName = this.domainName;
         }

         Long profileId = 1L;
         int priority = 1;
         this.searchProfile.put("HIDE_DISABLED_USERS", "0");
         ArrayList groupAttibs = (ArrayList)DirectorySearchHandler.getInstance().getAllAttributes(new String[]{"group"}).get("group");
         ArrayList dCs = new ArrayList();
         ArrayList dCDetails = new ArrayList();
         ArrayList sCs = new ArrayList();
         ArrayList sCDetails = new ArrayList();

         for (int j = 0; j < groupAttibs.size(); j++) {
            JSONObject prop = (JSONObject)groupAttibs.get(j);
            if ("member".equalsIgnoreCase((String)prop.get("ATTRIB_LDAP_NAME")) || "cn".equalsIgnoreCase((String)prop.get("ATTRIB_LDAP_NAME"))) {
               JSONObject attrib = new JSONObject();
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
         DataObject dataObject = CommonUtil.getPersistence().get("SSPSPObjects", cri);
         Iterator iterator = dataObject.getRows("SSPSPObjects");

         while (iterator.hasNext()) {
            JSONObject objProp = new JSONObject();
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

   public void setReportRows(JSONObject requestParamJSON) {
      Long profileId = 1L;
      if (this.searchProfile == null || this.searchProfile.length() <= 0) {
         this.searchProfile = DirectorySearchHandler.getInstance().getSearchProfileDetails(profileId);
      }

      if (this.objectClasses == null || this.objectClasses.size() <= 0) {
         this.objectClasses = DirectorySearchHandler.getInstance().getObjectClassValues(profileId);
      }

      try {
         JSONObject countProps = this.getObjCounts(this.objectClasses);
         int recordsCount = (Integer)countProps.get("TOTAL_COUNT");
         if (recordsCount > 0) {
            JSONObject navigationParams = requestParamJSON.optJSONObject("NAVIGATION_PARAMS");
            if (navigationParams == null) {
               navigationParams = new JSONObject();
            }

            int range = Integer.parseInt(navigationParams.optString("range", "25"));
            int startIndex = Integer.parseInt(navigationParams.optString("startIndex", "1"));
            int sortIndex = Integer.parseInt(navigationParams.optString("sortIndex", "0"));
            boolean ascending = navigationParams.optBoolean("ascending", true);
            int showRange = range;
            Hashtable allAtts = DirectorySearchHandler.getInstance().getAllAttributes(new String[]{"user", "contact", "group"});
            Hashtable resultHash = new Hashtable();
            ArrayList objClasses = new ArrayList();
            int resultCount = 0;
            int objsCount = 0;
            String filteredObject = null;
            Boolean filteredObjectEnabled = false;
            ArrayList dupObjClasses = new ArrayList(this.objectClasses);
            if (requestParamJSON.has("FILTER_PARAMS") && requestParamJSON.getJSONObject("FILTER_PARAMS").has("FILTERED_OBJECT")) {
               filteredObject = requestParamJSON.getJSONObject("FILTER_PARAMS").optString("FILTERED_OBJECT");
               dupObjClasses.clear();
               dupObjClasses.add(filteredObject);
            }

            int totalNavigatedData = 25;

            for (int j = 0; j < dupObjClasses.size(); j++) {
               String objectClass = (String)dupObjClasses.get(j);
               JSONObject objDetails = this.searchProfile.getJSONObject(objectClass);
               String isObjEn = objDetails.optString("IS_OBJECT_ENABLED", null);
               int objCount = (Integer)countProps.get(objectClass);
               if (isObjEn.equals("1") && objCount > 0) {
                  objsCount += objCount;
                  int fromIndex = objCount - (objsCount - startIndex);
                  if (filteredObject != null) {
                     fromIndex = startIndex;
                  }

                  logger.log(
                     Level.INFO,
                     "Object : "
                        + objectClass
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
                     ArrayList selDisplayColumns = CommonUtil.jsonArrayToArrayList((JSONArray)objDetails.get("SEL_DIS_COLS"));
                     ArrayList displayColumns = this.getDisplayColumnProps((ArrayList)allAtts.get(objectClass), selDisplayColumns);
                     Hashtable multipleValuesSids = new Hashtable();
                     ArrayList list = this.getRows(
                        requestParamJSON, displayColumns, objectClass, sortIndex, ascending, fromIndex, showRange, multipleValuesSids
                     );
                     ReportHandler.getMultipleValuesFromJSON(displayColumns, multipleValuesSids, "OBJECT_GUID");
                     this.getCustomizedMultipleValues(multipleValuesSids);
                     JSONObject props = new JSONObject();
                     props.put("DISPLAY_COLUMS", this.getUIDisplayColumnProps(displayColumns, selDisplayColumns));
                     props.put("RESULT", list);
                     props.put("MULTI_VALUE_SIDS", multipleValuesSids);
                     resultHash.put(objectClass, props);
                     objClasses.add(objectClass);
                     resultCount += list.size();
                     totalNavigatedData = list.size();
                     showRange = range - resultCount;
                     if (showRange < 1 || list.size() < range) {
                        navigationParams.put("totalCount", countProps.getInt(objectClass));
                     }

                     if (showRange < 1) {
                        break;
                     }
                  }
               }
            }

            requestParamJSON.put("ORG_CHART_ENABLED", this.searchProfile.getInt("ENABLE_OU_CHART") == 1);
            requestParamJSON.put("result", resultHash);
            requestParamJSON.put("objClasses", objClasses);
            requestParamJSON.put("recordsCount", recordsCount);
            requestParamJSON.put("objCounts", countProps);
            navigationParams.put("startIndex", startIndex);
            navigationParams.put("range", range);
            navigationParams.put("ascending", ascending);
            navigationParams.put("sortIndex", sortIndex);
            requestParamJSON.put("NAVIGATION_PARAMS", navigationParams);
         } else if (this.errorMessage != null) {
            requestParamJSON.put("errorMsg", this.errorMessage);
         } else {
            requestParamJSON.put("errorMsg", "adssp.common.text.no_result_avail");
         }
      } catch (Exception var31) {
         var31.printStackTrace();
      }
   }

   private JSONObject getObjCounts(ArrayList objectClasses) {
      JSONObject countProps = new JSONObject();
      int totalResultCount = 0;

      try {
         for (int i = 0; i < objectClasses.size(); i++) {
            String objClass = (String)objectClasses.get(i);
            ObjectClass objectClass = DirectoryObjectAPI.getInstance().getObjectClass(objClass);
            JSONObject objDet = (JSONObject)this.searchProfile.get(objClass);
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

   private ArrayList getRows(
      JSONObject requestObject,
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
      ObjectClass objectClass = DirectoryObjectAPI.getInstance().getObjectClass(objClass);
      String resultTable = objectClass.getResultTable();
      Boolean isPhotoEnabled = this.searchProfile.optBoolean("DISABLE_PHOTO", true);
      Table baseTable = Table.getTable(resultTable);
      SelectQueryImpl sq = new SelectQueryImpl(baseTable);
      int noOfColumns = displayCols.size();
      boolean relationalTypePresent = false;
      Hashtable customAttribDataTypeMap = ReportAttributeHandler.getCustomAttributesDataType();
      if (sortIndex >= noOfColumns || sortIndex < 0) {
         sortIndex = 0;
      }

      for (int i = 0; i < noOfColumns; i++) {
         JSONObject attributeProp = (JSONObject)displayCols.get(i);
         if (attributeProp == null) {
            displayCols.remove(i);
            attributeProp = (JSONObject)displayCols.get(i);
            noOfColumns--;
         }

         String columnName = attributeProp.optString("ATTRIB_COLUMN_NAME");
         String tableName = attributeProp.optString("TABLE_NAME");
         Integer relationalType = attributeProp.optInt("RELATIONAL_TYPE");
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
         Locale locale = (Locale)requestObject.get("LOCALE");
         this.rb = ResourceBundleMgr.getInstance().getBundle(locale);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            Hashtable resultHash = new Hashtable();
            String guid = "";

            for (int i = 0; i < noOfColumns; i++) {
               JSONObject prop = (JSONObject)displayCols.get(i);
               String attDisName = prop.optString("ATTRIB_DISP_NAME", null);
               String colName = prop.optString("ATTRIB_COLUMN_NAME", null);
               String ldapName = prop.optString("ATTRIB_LDAP_NAME", null);
               Integer relationalType = prop.getInt("RELATIONAL_TYPE");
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
                        val = TimeZoneUtil.getTimeInCustomFormat(TimeZoneUtil.getSystemTimeFromFileTime(Long.parseLong(val)), requestObject);
                        val = CommonUtil.getLocalizedString(val);
                     } else {
                        val = this.rb.getString("adssp.reports.adreport.status.never_expires");
                     }
                  } else if (colName.equals("PASSWORD_EXPIRY_DATE") && !val.equals("-")) {
                     if (val.equals("0")) {
                        val = this.rb.getString("adssp.reports.adreport.status.never_expires");
                     } else {
                        val = TimeZoneUtil.getTimeInCustomFormat(Long.parseLong(val), requestObject);
                        val = CommonUtil.getLocalizedString(val);
                     }
                  } else if (longDataTypeColsArray.contains(colName) && !val.equals("-")) {
                     val = TimeZoneUtil.getTimeInCustomFormat(TimeZoneUtil.getDateFromFileTime(Long.parseLong(val)), requestObject);
                     val = CommonUtil.getLocalizedString(val);
                  } else if ("DATETIME".equals((String)customAttribDataTypeMap.get(ldapName.toLowerCase())) && !val.equals("-")) {
                     val = ReportAttributeHandler.getCustomAttribDate(ldapName, val, requestObject, this.rb);
                     if (val == null) {
                        val = "";
                     }
                  } else if (colName.equalsIgnoreCase("DAYS_TO_EXPIRE_PASSWORD")) {
                     if (val.equals("0")) {
                        val = "adssp.reports.adreport.status.expires_today";
                     } else if (val.equals("-1")) {
                        val = "adssp.reports.adreport.status.expired";
                     }
                  }

                  resultHash.put(colName, val);
                  resultHash.put(colName + "_order", i);
                  if (colName.equals("OBJECT_GUID") && isPhotoEnabled) {
                     this.getPhotoPath(val, resultHash);
                  }
               }
            }

            if (resultHash.containsKey("MANAGER") && !"-".equalsIgnoreCase((String)resultHash.get("MANAGER"))) {
               String domainName = (String)resultHash.get("DOMAIN_NAME");
               String objGuid = (String)resultHash.get("OBJECT_GUID");
               String jpegPhotoAttrib = Integer.toString(1957);
               boolean isJPEGPhoto = this.searchProfile.has(jpegPhotoAttrib);
               String photoAttrib = isPhotoEnabled
                  ? (isJPEGPhoto && this.searchProfile.optString(jpegPhotoAttrib, null).equals("1") ? "jpegPhoto" : "thumbnailPhoto")
                  : null;
               resultHash.put("MANAGER_PROP", UserUtil.getManagerData(objGuid, domainName, photoAttrib, requestObject.optString("CONTEXT_PATH")));
            }

            if (relationalTypePresent) {
               multipleValuesSids.put(guid, new Hashtable());
            }

            resultList.add(resultHash);
         }
      } catch (Exception var39) {
         var39.printStackTrace();
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return resultList;
   }

   public ArrayList getDisplayColumnProps(ArrayList allAtts, ArrayList selDisCols) {
      ArrayList displayColumns = new ArrayList();
      Map hashMap = new HashMap();
      int size = selDisCols.size();

      try {
         for (int j = 0; j < allAtts.size(); j++) {
            JSONObject prop = (JSONObject)allAtts.get(j);
            String attDisName = (String)prop.get("ATTRIB_DISP_NAME");
            if (selDisCols.contains(attDisName)
               || attDisName.equals("adssp.xml.attributedetails.dn")
               || attDisName.equals("adssp.xml.attributedetails.guid")
               || attDisName.equals("adssp.xml.attributedetails.domainName")) {
               if (selDisCols.contains(attDisName)) {
                  hashMap.put(selDisCols.indexOf(attDisName), prop);
               } else {
                  hashMap.put(size, prop);
                  size++;
               }
            }
         }

         for (int jx = 0; jx < size; jx++) {
            displayColumns.add(hashMap.get(jx));
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return displayColumns;
   }

   public ArrayList getUIDisplayColumnProps(ArrayList displayColumns, ArrayList selDisCols) {
      ArrayList selDisColProps = new ArrayList();

      try {
         for (int j = 0; j < displayColumns.size(); j++) {
            JSONObject prop = (JSONObject)displayColumns.get(j);
            String attDisName = (String)prop.get("ATTRIB_DISP_NAME");
            if (selDisCols.contains(attDisName)) {
               prop.remove("TABLE_NAME");
               selDisColProps.add(prop);
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return selDisColProps;
   }

   public ArrayList getDisplayColumnNames(ArrayList allAtts, ArrayList selDisCols) {
      ArrayList displayColumns = new ArrayList();

      try {
         for (int j = 0; j < selDisCols.size(); j++) {
            String displayColumn = (String)selDisCols.get(j);

            for (int i = 0; i < allAtts.size(); i++) {
               JSONObject prop = (JSONObject)allAtts.get(i);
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

   public boolean isRequiredDataFetched(JSONObject requestParamJSON) {
      if (this.isCompleted) {
         return true;
      } else {
         JSONObject filterParams = requestParamJSON.optJSONObject("FILTER_PARAMS");
         String searchClass = this.objectClasses == null ? "user" : (String)this.objectClasses.get(0);
         if (filterParams != null) {
            searchClass = filterParams.optString("FILTERED_OBJECT", searchClass);
         }

         ArrayList objectList = new ArrayList();
         objectList.add(searchClass);
         int fetchedDataCount = this.getObjCounts(objectList).optInt(searchClass, 0);
         if (fetchedDataCount <= 0) {
            return false;
         } else {
            JSONObject navigationParams = requestParamJSON.optJSONObject("NAVIGATION_PARAMS");
            int startIndex = 1;
            int range = 25;
            if (navigationParams != null) {
               startIndex = navigationParams.optInt("startIndex", 1);
               range = navigationParams.optInt("range", 25);
            }

            return fetchedDataCount >= startIndex + range - 1;
         }
      }
   }

   public boolean isDataFetched(JSONObject requestParamJSON) throws Exception {
      if (this.isCompleted) {
         return true;
      } else {
         while (!this.isCompleted && this.continueAction) {
            try {
               if (this.isRequiredDataFetched(requestParamJSON)) {
                  return true;
               }

               Thread.sleep(this.sleepMillis);
               if (this.sleepMillis == 700L) {
                  this.sleepMillis = 200L;
               }
            } catch (Exception var3) {
               var3.printStackTrace();
               throw new Exception("SEARCH_ERROR");
            }
         }

         return true;
      }
   }

   public boolean isDataCompletelyFetched() {
      return this.isCompleted;
   }

   public ArrayList getSearchLdapAttribList(JSONArray displayCols) throws Exception {
      ArrayList attributeList = new ArrayList();

      for (int j = 0; j < displayCols.length(); j++) {
         JSONObject attributeProperties = (JSONObject)displayCols.get(j);
         if (!attributeList.contains(attributeProperties.optString("ATTRIB_LDAP_NAME", null))) {
            attributeList.add(attributeProperties.optString("ATTRIB_LDAP_NAME", null));
         }
      }

      String[] requiredLdapAttributes = new String[]{
         "objectGUID", "distinguishedName", "objectSID", "objectClass", "sAMAccountName", "displayName", "givenName", "sn", "primaryGroupID", "cn", "name"
      };

      for (String requireLdapAttrib : requiredLdapAttributes) {
         if (!attributeList.contains(requireLdapAttrib)) {
            attributeList.add(requireLdapAttrib);
         }
      }

      this.checkAttributeList(attributeList);
      String photoAttrib = DirectorySearchHandler.getInstance().getPhotoAttrib(this.loginId);
      if (photoAttrib != null) {
         attributeList.add(photoAttrib);
      }

      return attributeList;
   }

   private String constructSearchLdapCriteria(JSONArray searchCris, String obj, String objLDAPCri, Long hideDisabledUsers) throws Exception {
      StringBuffer buf = new StringBuffer();
      buf.append("(&" + objLDAPCri);
      if (hideDisabledUsers.equals(1L)) {
         buf.append("(!(userAccountControl:1.2.840.113556.1.4.803:=2))");
      }

      if (searchCris.length() == 0) {
         buf.append(")");
      } else {
         buf.append("(|");
         Boolean sByAllFields = this.searchBy.contains("ALL_FIELDS");

         for (int i = 0; i < searchCris.length(); i++) {
            JSONObject p = (JSONObject)searchCris.get(i);
            int attId = Integer.valueOf(p.getInt("ATTRIB_ID"));
            String ldapName = p.optString("ATTRIB_LDAP_NAME", null);
            String ldapCriteria = p.optString("LDAP_CRITERIA", null);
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
         searchQuery = StringUtil.ldapEscape(searchQuery);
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
         ObjectClass objClass = DirectoryObjectAPI.getInstance().getObjectClass(objectClass);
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

   private void getPhotoPath(String objGUID, Hashtable resultHash) {
      String photoPathVal = photoPath + objGUID + photoFormat;
      File photoFile = new File(photoPathVal);
      Boolean photoExist = photoFile.exists();
      if (photoExist) {
         photoPathVal = photoPathVal.replace("..\\\\webapps\\\\adssp\\\\", "").replace("\\\\", "/") + "?cT=" + System.currentTimeMillis();
         resultHash.put("PHOTO_EXIST", true);
         resultHash.put("PHOTO_PATH", "../" + photoPathVal);
      } else {
         resultHash.put("PHOTO_EXIST", false);
      }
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
         DirectorySearchListener.this.errorMessage = null;
         DirectorySearchListener.this.guidList = new ArrayList();

         try {
            Hashtable tableProps = new Hashtable();
            tableProps.put("generationId", DirectorySearchListener.this.generationId);
            JSONObject domainVsOus = DirectorySearchListener.this.searchProfile.optJSONObject("DOMAIN_VS_OUS");
            FileUtil.deleteDirectory(DirectorySearchListener.photoPath);
            File path = new File(DirectorySearchListener.photoPath);
            if (!path.exists()) {
               path.mkdirs();
            }

            if (domainVsOus != null && domainVsOus.length() > 0) {
               for (int j = 0; j < DirectorySearchListener.this.objectClasses.size(); j++) {
                  String objectClass = (String)DirectorySearchListener.this.objectClasses.get(j);
                  JSONObject objectClassDetails = DirectorySearchListener.this.searchProfile.getJSONObject(objectClass);
                  Long hideDisabledUsers = Long.parseLong((String)DirectorySearchListener.this.searchProfile.get("HIDE_DISABLED_USERS"));
                  String isObjEn = (String)objectClassDetails.get("IS_OBJECT_ENABLED");
                  if (isObjEn.equals("1")) {
                     JSONArray searchCris = (JSONArray)objectClassDetails.get("SEL_SEA_CRIS_DET");
                     JSONArray displayCols = (JSONArray)objectClassDetails.get("SEL_DIS_COLS_DET");
                     ArrayList attributeList = DirectorySearchListener.this.getSearchLdapAttribList(displayCols);
                     String searchLdapQuery = DirectorySearchListener.this.constructSearchLdapCriteria(
                        searchCris, objectClass, (String)objectClassDetails.get("OBJECT_LDAP_CRITERIA"), hideDisabledUsers
                     );
                     Iterator domainKeys = domainVsOus.keys();

                     while (domainKeys.hasNext()) {
                        DirectorySearchListener.this.domainName = (String)domainKeys.next();
                        tableProps.put("domainName", DirectorySearchListener.this.domainName);
                        DirectorySearchListener.this.queue.setTableProps(tableProps);
                        ArrayList secOUList = (ArrayList)domainVsOus.get(DirectorySearchListener.this.domainName);
                        ArrayList ouList = secOUList.size() > 1 ? DirectorySearchHandler.getParentOUs(secOUList) : secOUList;

                        for (int i = 0; i < ouList.size(); i++) {
                           try {
                              String distinguishedName = (String)ouList.get(i);
                              Properties searchFilters = new Properties();
                              ADHandler.getObjects(
                                 DirectorySearchListener.this.domainName,
                                 this.loginId,
                                 distinguishedName,
                                 attributeList,
                                 searchLdapQuery,
                                 this.listener,
                                 searchFilters
                              );
                           } catch (Exception var19) {
                              DirectorySearchListener.this.errorMessage = var19.getMessage();
                              var19.printStackTrace();
                           }
                        }

                        DirectorySearchListener.this.updateQueue();
                     }
                  }
               }
            }

            DirectorySearchListener.logger.log(Level.INFO, "Completed the Reports Count : " + DirectorySearchListener.this.totalCount);
            DirectorySearchListener.this.updatedCount = 0;
            DirectorySearchListener.this.totalCount = 0;
            DirectorySearchListener.this.completedAction();
         } catch (Exception var20) {
            var20.printStackTrace();
         }
      }
   }
}
