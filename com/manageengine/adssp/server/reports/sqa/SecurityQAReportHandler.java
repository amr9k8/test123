package com.manageengine.adssp.server.reports.sqa;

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
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPRoleHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.reports.enrollment.EnrolledUsersReportUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class SecurityQAReportHandler {
   private static final Logger LOGGER = Logger.getLogger(SecurityQAReportHandler.class.getName());
   public static ArrayList samAcNames = new ArrayList();
   public static String[] attrList = new String[]{"SAM_ACCOUNT_NAME", "DISPLAY_NAME", "OU_NAME", "REGISTRATION_STATUS", "DISCLAIMER_STATUS"};
   public static String[] attrListForADSSPDomain = new String[]{"NAME"};
   public static final int[] SECURITY_QA_COLUMNS_ID = new int[]{1301, 1302, 1303};
   public static final String[] SECURITY_QA_COLUMNS = new String[]{"NAME", "QUESTION", "ANSWER"};
   public static final String[] SECURITY_QA_COLUMNS_DISPLAY = new String[]{
      "adssp.reports.sqaReport.export.name", "adssp.reports.sqaReport.export.question", "adssp.reports.sqaReport.export.answer"
   };
   public static final String[] SECURITY_QA_SEARCH_COLUMNS = new String[]{SECURITY_QA_COLUMNS[0], SECURITY_QA_COLUMNS[1]};
   public static final String[] SECURITY_QA_FILTER_COLUMNS = new String[0];
   public static final int[] SECURITY_QA_FILTER_COLUMNS_TYPES = new int[]{1, 1, 1, 1, 1};
   public static final boolean[] SECURITY_QA_VISIBLE_COLUMNS = new boolean[]{true, true, true};
   public static final boolean[] SECURITY_QA_SORT_COLUMNS = new boolean[]{true, false, false};

   public static JSONObject getUsersSecurityQAData(HttpServletRequest request, JSONObject requestObj, Boolean export) {
      JSONObject resultList = new JSONObject();

      try {
         String exportType = requestObj.optString("REPORT_TYPE", "");
         JSONArray columnList = ReportUtil.getReportsColumnListDetails(requestObj.optInt("REPORT_ID"), requestObj);
         String startIndexStr = requestObj.optString("FROM_INDEX", null);
         String numOfObjectsStr = requestObj.optString("RANGE", null);
         Long loginId = ADMPUserHandler.getUserLoginId(request);
         if (ADMPRoleHandler.isADSSPUser(loginId)) {
            requestObj.put("addSSPDomain", true);
         }

         Boolean isLocalUserPermitted = ADSSPRoleHandler.isLocalUserPermissionEnabled((ArrayList)request.getSession().getAttribute("ROLES"));
         if (isLocalUserPermitted) {
            requestObj.put("addLocalUserDomain", true);
         }

         int startIndex = 0;
         int numOfObjects = 25;
         if (startIndexStr != null) {
            startIndex = Integer.parseInt(startIndexStr);
         }

         if (numOfObjectsStr != null) {
            numOfObjects = Integer.parseInt(numOfObjectsStr);
         }

         String sortColumn = "NAME";
         new JSONObject();
         JSONObject sortingProp;
         if (requestObj.has("SORT_COLUMN_ATTRIB_ID") && Integer.parseInt(requestObj.optString("SORT_COLUMN_ATTRIB_ID", null)) != -1) {
            sortColumn = requestObj.optString("SORT_COLUMN_ATTRIB_ID", null);
            sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_ID", sortColumn);
         } else {
            sortingProp = ReportHandler.getSortingProp(columnList, "ATTRIB_COLUMN_NAME", sortColumn);
         }

         sortColumn = sortingProp.optString("ATTRIB_COLUMN_NAME", null);
         String ascending = requestObj.optString("IS_ASCENDING", null);
         String searchString = "";
         searchString = StringUtil.htmlUnescape(requestObj.optString("SEARCH_CRITERIA", ""));
         if (searchString == null) {
            searchString = "";
         }

         if (ascending == null) {
            ascending = "true";
         }

         int records = 0;
         if (!searchString.equalsIgnoreCase("")) {
            searchString = ReportHandler.convertSearchString(searchString, columnList);
         }

         String domainName = requestObj.has("DOMAIN_NAME") ? requestObj.optString("DOMAIN_NAME", null) : null;
         ArrayList ouList = new ArrayList();
         boolean inheritChildOus = !requestObj.has("DONT_INHERIT_OUS") || !requestObj.optBoolean("DONT_INHERIT_OUS");
         boolean isLocalUserDomain = CommonUtil.isLocalUserDomain(domainName);
         if (CommonUtil.isADDomain(domainName) || !ADSSPRoleHandler.isADSSPUser(loginId) && !isLocalUserDomain) {
            JSONObject domainDetails = new JSONObject();
            ReportUtil.fillDomainDetails(requestObj, domainDetails);
            domainName = (String)domainDetails.get("DOMAIN_NAME");
            JSONArray ouArray = domainDetails.optJSONArray("OU_LIST");
            if (ouArray != null && ouArray.length() > 0) {
               ouList = inheritChildOus ? OUUtil.getParentOUs(ouArray) : JSONUtil.getArrayListFromJson(ouArray);
            }
         }

         requestObj.put("COLUMN_LIST", columnList);
         resultList = getUsers(
            requestObj, domainName, ouList, searchString, startIndex, numOfObjects, Boolean.valueOf(ascending), export, exportType, inheritChildOus
         );
         ReportUtil.setSearchCriteriaInColumnList(searchString, columnList);
         resultList.put("COLUMN_LIST", columnList);
         resultList.put("SEARCH_CRITERIA", requestObj.optString("SEARCH_CRITERIA", ""));
         resultList.put("IS_ASCENDING", ascending);
         resultList.put("SORT_COLUMN_ATTRIB_ID", Integer.parseInt(sortingProp.optString("ATTRIB_ID", null)));
         resultList.put("DOMAIN_NAME", domainName);
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getUsersSecurityQAData::" + var23.getMessage(), (Throwable)var23);
      }

      return resultList;
   }

   public static JSONObject getUsers(JSONObject props) {
      JSONObject resultList = new JSONObject();

      try {
         String domainName = (String)props.get("DOMAIN_NAME");
         JSONArray ouArray = props.optJSONArray("OU_LIST");
         boolean inheritChildOUs = !props.has("DOMAIN_VS_DONT_INHERIT_OUS")
            || !JSONUtil.hasObject(props.getJSONArray("DOMAIN_VS_DONT_INHERIT_OUS"), domainName);
         ArrayList ouList = new ArrayList();
         if (ouArray != null && ouArray.length() > 0) {
            ouList = inheritChildOUs ? OUUtil.getParentOUs(ouArray) : JSONUtil.getArrayListFromJson(ouArray);
         }

         props.put("COLUMN_LIST", ReportUtil.getReportsColumnListDetails(props.optInt("REPORT_ID"), props));
         resultList = getUsers(props, domainName, ouList, "", -1, -1, true, true, props.optString("FILE_FORMAT", "-"), inheritChildOUs);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getUsers::" + var6.getMessage(), (Throwable)var6);
      }

      return resultList;
   }

   public static JSONObject getUsers(
      JSONObject reportData,
      String domainName,
      ArrayList ouList,
      String searchString,
      int startIndex,
      int numOfObjects,
      boolean ascending,
      Boolean export,
      String exportType,
      boolean inheritChildOus
   ) throws Exception {
      JSONObject buildInCustomTable = new JSONObject();
      JSONObject resultTable = new JSONObject();
      ArrayList orderedBuildInCustomTable = new ArrayList();
      String[] nameArray = new String[0];
      String usersTable = DomainUtil.getDomainUserTableName(domainName);
      if (searchString.indexOf("NAME") != -1 && CommonUtil.isADDomain(domainName)) {
         searchString = searchString.replace("NAME", "SAM_ACCOUNT_NAME");
      }

      Long[] loginIds = getEnrolledUserIds(ouList, usersTable, domainName, -1, -1, export, searchString, inheritChildOus);
      buildInCustomTable.put("COLUMN_LIST", reportData.optJSONArray("COLUMN_LIST"));
      if (loginIds != null) {
         getBuildInQa(loginIds, buildInCustomTable, export, exportType);
         getCustomQA(loginIds, buildInCustomTable, export, exportType);
         buildInCustomTable.remove("COLUMN_LIST");
         nameArray = new String[buildInCustomTable.length()];
         getSortedArray(nameArray, buildInCustomTable.keys(), ascending);
      }

      if (export) {
         for (int i = 0; i < nameArray.length; i++) {
            JSONArray resultArr = buildInCustomTable.optJSONArray(nameArray[i]);

            for (int j = 0; j < resultArr.length(); j++) {
               orderedBuildInCustomTable.add(resultArr.getJSONObject(j));
            }
         }

         resultTable.putOpt("RESULTLIST", orderedBuildInCustomTable);
         resultTable.put("TOTALCOUNT", nameArray.length);
      } else {
         if (startIndex > 0) {
            startIndex--;
         }

         int arraySize = numOfObjects < nameArray.length - startIndex ? numOfObjects : nameArray.length - startIndex;
         String[] resultArray = new String[arraySize];
         System.arraycopy(nameArray, startIndex, resultArray, 0, arraySize);

         for (int i = 0; i < resultArray.length; i++) {
            JSONArray resultArr = buildInCustomTable.optJSONArray(resultArray[i]);
            JSONObject resultObject = new JSONObject();
            JSONArray questions = new JSONArray();
            JSONArray answers = new JSONArray();

            for (int j = 0; j < resultArr.length(); j++) {
               JSONObject resultObj = resultArr.getJSONObject(j);
               questions.put(resultObj.get("QUESTION_TEXT"));
               answers.put(resultObj.get("ANSWER_TWO_WAY"));
            }

            resultObject.put("NAME", resultArray[i]);
            resultObject.put("ROW_SPAN", true);
            resultObject.put("HIDE_COLUMN", "NAME");
            resultObject.put("QUESTION_TEXT", questions);
            resultObject.put("ANSWER_TWO_WAY", answers);
            orderedBuildInCustomTable.add(resultObject);
         }

         resultTable.putOpt("RESULTLIST", orderedBuildInCustomTable);
         resultTable.put("TOTALCOUNT", nameArray.length);
      }

      return resultTable;
   }

   public static void getBuildInQa(Long[] loginIds, JSONObject resultTable, Boolean export, String exportType) {
      Connection connection = null;
      DataSet dataSet = null;
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      JSONArray columnList = resultTable.optJSONArray("COLUMN_LIST");

      try {
         new JSONObject();
         String baseTable = "SSPBuildInQAMap";
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable(baseTable));

         for (int i = 0; i < columnList.length(); i++) {
            JSONObject columnObject = columnList.getJSONObject(i);
            sq.addSelectColumn(Column.getColumn(columnObject.optString("TABLE_NAME"), columnObject.optString("ATTRIB_COLUMN_NAME")));
         }

         Criteria crit = new Criteria(Column.getColumn("SSPBuildInQAMap", "USER_LOGIN_ID"), loginIds, 8);
         sq.setCriteria(crit);
         Join join = new Join(Table.getTable(baseTable), Table.getTable("SSPSecretQues"), new String[]{"QUESTION_ID"}, new String[]{"QUESTION_ID"}, 1);
         Join join1 = new Join(Table.getTable(baseTable), Table.getTable("AaaLogin"), new String[]{"USER_LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1);
         sq.addJoin(join);
         sq.addJoin(join1);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            JSONObject resultObj = new JSONObject();
            String name = (String)dataSet.getValue("NAME");

            for (int i = 0; i < columnList.length(); i++) {
               String columnName = columnList.getJSONObject(i).optString("ATTRIB_COLUMN_NAME");
               String value = (String)dataSet.getValue(columnName);
               if (!columnName.equalsIgnoreCase("ANSWER_TWO_WAY") || value != null && !value.equals("")) {
                  if (columnName.equalsIgnoreCase("QUESTION_TEXT")) {
                     value = rb.getString(value);
                  }
               } else {
                  value = "********";
               }

               resultObj.put(columnName, value);
            }

            JSONArray resultArray = resultTable.optJSONArray(name);
            if (resultArray == null) {
               resultArray = new JSONArray();
            }

            if (export) {
               CommonUtil.escapeFormulaInjectionInJson(resultObj, exportType);
            }

            resultArray.put(resultObj);
            resultTable.put(name, resultArray);
         }
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getBuildInQa::" + var23.getMessage(), (Throwable)var23);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }
   }

   public static void getCustomQA(Long[] loginIds, JSONObject resultTable, Boolean export, String exportType) {
      Connection connection = null;
      DataSet dataSet = null;
      JSONArray columnList = resultTable.optJSONArray("COLUMN_LIST");

      try {
         String baseTable = "SSPCustomQAMap";
         SelectQueryImpl sq = new SelectQueryImpl(Table.getTable(baseTable));

         for (int i = 0; i < columnList.length(); i++) {
            JSONObject columnObject = columnList.getJSONObject(i);
            String tableName = columnObject.optString("ATTRIB_COLUMN_NAME").equalsIgnoreCase("NAME") ? columnObject.optString("TABLE_NAME") : baseTable;
            sq.addSelectColumn(Column.getColumn(tableName, columnObject.optString("ATTRIB_COLUMN_NAME")));
         }

         Criteria crit = new Criteria(Column.getColumn(baseTable, "USER_LOGIN_ID"), loginIds, 8);
         sq.setCriteria(crit);
         Join join = new Join(Table.getTable(baseTable), Table.getTable("AaaLogin"), new String[]{"USER_LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1);
         sq.addJoin(join);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            JSONObject resultObj = new JSONObject();
            String name = (String)dataSet.getValue("NAME");

            for (int i = 0; i < columnList.length(); i++) {
               String columnName = columnList.getJSONObject(i).optString("ATTRIB_COLUMN_NAME");
               String value = (String)dataSet.getValue(columnName);
               if (columnName.equalsIgnoreCase("ANSWER_TWO_WAY") && (value == null || value.equals(""))) {
                  value = "********";
               }

               resultObj.put(columnName, value);
            }

            JSONArray resultArray = resultTable.optJSONArray(name);
            if (resultArray == null) {
               resultArray = new JSONArray();
            }

            if (export) {
               CommonUtil.escapeFormulaInjectionInJson(resultObj, exportType);
            }

            resultArray.put(resultObj);
            resultTable.put(name, resultArray);
         }
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getCustomQA::" + var20.getMessage(), (Throwable)var20);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }
   }

   public static void getSortedArray(String[] nameArray, Iterator it, boolean ascending) {
      for (int i = 0; it.hasNext(); i++) {
         String name = (String)it.next();
         nameArray[i] = name;
      }

      if (ascending) {
         Arrays.sort(nameArray, String.CASE_INSENSITIVE_ORDER);
      } else {
         Arrays.sort(nameArray, String.CASE_INSENSITIVE_ORDER);
         Collections.reverse(Arrays.asList(nameArray));
      }
   }

   public static Long[] getEnrolledUserIds(
      ArrayList ouList, String usersTable, String domainName, int startIndex, int numOfObjects, Boolean export, String searchString, boolean inheritChildOus
   ) {
      Long[] users = null;

      try {
         JSONObject reportData = new JSONObject();
         reportData.put("DOMAIN_NAME", domainName);
         reportData.put("OU_LIST", ouList);
         reportData.put("INHERIT_CHILD_OUS", inheritChildOus);
         reportData.put("SEARCH_STRING", searchString);
         reportData.put("IS_SEC_QUE_REPORT", true);
         SelectQuery sq = null;
         if (CommonUtil.isADDomain(domainName)) {
            sq = EnrolledUsersReportUtil.getSQForEnrolledUsers(usersTable, reportData);
         } else {
            sq = EnrolledUsersReportUtil.getSQForADSSPEnrolledUsers(reportData);
         }

         sq.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         sq.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         sq.addSortColumn(new SortColumn(Column.getColumn("AaaLogin", "NAME"), true));
         if (!export) {
            sq.setRange(new Range(startIndex, numOfObjects));
         }

         DataObject dataObj = CommonUtil.getPersistence().get(sq);
         if (!dataObj.isEmpty()) {
            users = new Long[dataObj.size("AaaLogin")];
            int i = 0;

            for (Iterator it = dataObj.getRows("AaaLogin"); it.hasNext(); i++) {
               Row r = (Row)it.next();
               users[i] = (Long)r.get("LOGIN_ID");
            }
         }
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getEnrolledUserIds::" + var15.getMessage(), (Throwable)var15);
      }

      return users;
   }

   public static Criteria getQuestionsCriteria(String searchText) {
      Criteria cri = null;

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         DataObject defaultQuestions = DBUtil.getDataObject("SSPSecretQues", (Criteria)null);
         Iterator defQuesIt = defaultQuestions.getRows("SSPSecretQues");

         while (defQuesIt.hasNext()) {
            Row questionRow = (Row)defQuesIt.next();
            String questionText = (String)questionRow.get("QUESTION_TEXT");
            if (rb.getString(questionText).toLowerCase().contains(searchText.toLowerCase())) {
               if (cri != null) {
                  cri = cri.or(new Criteria(Column.getColumn("SSPSecretQues", "QUESTION_TEXT"), questionText, 0));
               } else {
                  cri = new Criteria(Column.getColumn("SSPSecretQues", "QUESTION_TEXT"), questionText, 0);
               }
            }
         }

         if (cri == null) {
            cri = new Criteria(Column.getColumn("SSPSecretQues", "QUESTION_TEXT"), "*" + QueryUtil.mickeyCriteriaEscape(searchText) + "*", 2, false);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getQuestionsCriteria::" + var7.getMessage(), (Throwable)var7);
      }

      return cri;
   }

   public static JSONArray getServerColumnList() throws JSONException {
      JSONArray columnList = new JSONArray();

      for (int i = 0; i < SECURITY_QA_COLUMNS.length; i++) {
         JSONObject columnObj = new JSONObject();
         columnObj.put("ATTRIB_ID", SECURITY_QA_COLUMNS_ID[i]);
         columnObj.put("ATTRIB_DISP_NAME", SECURITY_QA_COLUMNS_DISPLAY[i]);
         columnObj.put("ATTRIB_COLUMN_NAME", SECURITY_QA_COLUMNS[i]);
         columnObj.put("COLUMN_TYPE", SECURITY_QA_FILTER_COLUMNS_TYPES[i]);
         columnObj.put("SHOW_SEARCH", Arrays.asList(SECURITY_QA_SEARCH_COLUMNS).contains(SECURITY_QA_COLUMNS[i]));
         columnObj.put("IS_FILTER_COLUMN", Arrays.asList(SECURITY_QA_FILTER_COLUMNS).contains(SECURITY_QA_COLUMNS[i]));
         columnObj.put("IS_SORTABLE", SECURITY_QA_SORT_COLUMNS[i]);
         columnObj.put("IS_VISIBLE", SECURITY_QA_VISIBLE_COLUMNS[i]);
         columnList.put(columnObj);
      }

      return columnList;
   }

   public static Criteria getDefaultQuestionsCriteria(String searchText) {
      Criteria cri = null;

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
         DataObject defaultQuestions = PolicyHandler.getDefaultQuestions();
         Iterator defQuesIt = defaultQuestions.getRows("SSPBuildInQ");

         while (defQuesIt.hasNext()) {
            Row questionRow = (Row)defQuesIt.next();
            String questionText = (String)questionRow.get("QUESTION_TEXT");
            if (rb.getString(questionText).toLowerCase().contains(searchText.toLowerCase())) {
               if (cri != null) {
                  cri = cri.or(new Criteria(Column.getColumn("SSPSecretQues", "QUESTION_TEXT"), questionText, 0));
               } else {
                  cri = new Criteria(Column.getColumn("SSPSecretQues", "QUESTION_TEXT"), questionText, 0);
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, ":: Exception in the getDefaultQuestionsCriteria::" + var7.getMessage(), (Throwable)var7);
      }

      return cri;
   }
}
