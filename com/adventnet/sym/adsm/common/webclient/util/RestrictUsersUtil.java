package com.adventnet.sym.adsm.common.webclient.util;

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
import com.adventnet.sym.adsm.common.server.admin.RestrictUsersHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.QueryUtil;
import com.adventnet.sym.adsm.common.webclient.reports.ReportBean;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.StringTokenizer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class RestrictUsersUtil {
   private static Logger logger = Logger.getLogger(RestrictUsersUtil.class.getName());

   public static int getUsersCount(HttpServletRequest request, ReportBean bean) {
      String domainName = (String)bean.get("domainName");
      String search = request.getParameter("search");
      String usersTable = "ADSMUserGeneralDetails";
      ArrayList ouList = (ArrayList)request.getAttribute("ouList");
      int count = 0;
      Connection connection = null;

      try {
         SelectQueryImpl sq = null;
         Criteria crit = new Criteria(new Column(usersTable, "DOMAIN_NAME"), domainName, 0);
         String baseTable = "StaleAccountUsers";
         logger.log(Level.INFO, "Ou list is empty ::: " + ouList.isEmpty());
         if (!ouList.isEmpty()) {
            crit = crit.and(getQueryCriteria(ouList, usersTable));
         }

         sq = new SelectQueryImpl(new Table(usersTable));
         Join join = new Join(new Table(usersTable), new Table("StaleAccountUsers"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         sq.addJoin(join);
         if (search != null && !"allowAccess".equals(request.getParameter("action"))) {
            Criteria c = getColumnSearchCriteria(request, bean, usersTable);
            crit = crit.and(c);
         }

         sq.setCriteria(crit);
         Column col = new Column("StaleAccountUsers", "OBJECT_GUID").count();
         sq.addSelectColumn(col);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         logger.log(Level.INFO, "SELECT QUERY ::::::" + relAPI.getSelectSQL(sq));
         connection = relAPI.getConnection();
         DataSet dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            count = (Integer)dataSet.getValue(1);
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
            logger.log(Level.INFO, "sql exception from getUsersCount");
         }
      }

      logger.log(Level.INFO, "COUNT :::: " + count);
      return count;
   }

   public static ArrayList getUsers(Boolean export, HttpServletRequest request, ReportBean bean) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
      ArrayList resultList = new ArrayList();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         String domainName = (String)bean.get("domainName");
         String usersTable = "ADSMUserGeneralDetails";
         ArrayList ouList = (ArrayList)request.getAttribute("ouList");
         String search = request.getParameter("search");
         Boolean ascending = Boolean.valueOf((String)bean.get("ascending"));
         Long startIndex = (Long)bean.get("FROM_INDEX");
         int numOfObjects = (Integer)bean.get("RANGE");
         String startIndexstr = Long.toString(startIndex);
         int startIndexint = request.getParameter("FROM_INDEX") != null
            ? Integer.parseInt(request.getParameter("FROM_INDEX"))
            : Integer.parseInt(startIndexstr);
         String sortColumn = request.getParameter("sortColumn") != null ? request.getParameter("sortColumn") : "SAM_ACCOUNT_NAME";
         String sortAscending = request.getParameter("sortAscending") != null ? request.getParameter("sortAscending") : "true";
         String baseTable = "StaleAccountUsers";
         SelectQuery sq = new SelectQueryImpl(new Table(usersTable));
         Criteria criteria = new Criteria(new Column(usersTable, "DOMAIN_NAME"), domainName, 0);
         Join join = new Join(new Table(usersTable), new Table("StaleAccountUsers"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         if (search != null && !"allowAccess".equals(request.getParameter("action"))) {
            criteria = criteria.and(getColumnSearchCriteria(request, bean, usersTable));
         }

         if (ouList != null && !ouList.isEmpty()) {
            Criteria c = getQueryCriteria(ouList, usersTable);
            criteria = criteria.and(c);
         }

         sq.addSelectColumn(new Column(usersTable, "SAM_ACCOUNT_NAME"));
         sq.addSelectColumn(new Column(usersTable, "DISPLAY_NAME"));
         sq.addSelectColumn(new Column(usersTable, "EMAIL_ADDRESS"));
         sq.addSelectColumn(new Column(usersTable, "OU_NAME"));
         sq.addSelectColumn(new Column(usersTable, "OBJECT_GUID"));
         sq.addSelectColumn(new Column(baseTable, "STALE_ACCOUNT_ID"));
         sq.addSelectColumn(new Column(baseTable, "REASON_FOR_RESTRICTION"));
         sq.setCriteria(criteria);
         sq.addJoin(join);
         if (startIndexint != -1 && !export) {
            sq.setRange(new Range(startIndexint, numOfObjects));
         }

         sq.addSortColumn(new SortColumn(Column.getColumn(usersTable, sortColumn), Boolean.parseBoolean(sortAscending)));
         request.setAttribute("sortColumn", sortColumn);
         request.setAttribute("sortAscending", sortAscending);
         RelationalAPI rapi = RelationalAPI.getInstance();
         logger.log(Level.INFO, "SELECT QUERY ::::::" + rapi.getSelectSQL(sq));
         connection = rapi.getConnection();
         dataSet = rapi.executeQuery(sq, connection);
         String[] attrList = RestrictUsersHandler.attrList;

         while (dataSet.next()) {
            Hashtable resultTable = new Hashtable();

            for (int j = 0; j < attrList.length; j++) {
               if (dataSet.getValue(attrList[j]) == null) {
                  resultTable.put(attrList[j], "-");
               } else {
                  String value = dataSet.getValue(attrList[j]).toString();
                  if (attrList[j].equals("REASON_FOR_RESTRICTION")) {
                     value = rb.getString((String)RestrictUsersHandler.accountType.get(value));
                  }

                  resultTable.put(attrList[j], value);
               }
            }

            resultList.add(resultTable);
         }

         dataSet.close();
      } catch (Exception var35) {
         var35.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }

            if (dataSet != null) {
               dataSet.close();
            }
         } catch (SQLException var34) {
            logger.log(Level.INFO, "sql exception from getUsers");
         }
      }

      return resultList;
   }

   public static Criteria getColumnSearchCriteria(HttpServletRequest request, ReportBean bean, String usersTable) {
      Criteria crit = null;

      try {
         String searchString = (String)bean.get("searchString");
         boolean search = false;
         if (request.getParameter("search") != null) {
            searchString = "";
            search = true;
         }

         String[] quickSearchList = RestrictUsersHandler.quickSearchList;

         for (int i = 0; i < quickSearchList.length; i++) {
            String keyOfSearch = null;
            if (search && request.getParameter("search" + quickSearchList[i]) != null) {
               keyOfSearch = request.getParameter("search" + quickSearchList[i]);
               if (!searchString.equalsIgnoreCase("")) {
                  searchString = searchString + "&";
               }

               searchString = searchString + "search" + quickSearchList[i] + "=" + keyOfSearch;
            }

            if (keyOfSearch != null && !keyOfSearch.equalsIgnoreCase("")) {
               int len = keyOfSearch.length();
               if ("REASON_FOR_RESTRICTION".equalsIgnoreCase(quickSearchList[i])) {
                  int reportId = Integer.parseInt(keyOfSearch);
                  if (crit == null) {
                     crit = new Criteria(Column.getColumn("StaleAccountUsers", quickSearchList[i]), reportId, 0);
                  } else {
                     crit = crit.and(new Criteria(Column.getColumn("StaleAccountUsers", quickSearchList[i]), reportId, 0));
                  }
               } else {
                  if (keyOfSearch.charAt(0) == '*' && keyOfSearch.charAt(len - 1) == '*') {
                     keyOfSearch = "*" + keyOfSearch + "*";
                  } else if (keyOfSearch.charAt(len - 1) == '*') {
                     keyOfSearch = keyOfSearch + "*";
                  } else if (keyOfSearch.charAt(0) == '*') {
                     keyOfSearch = "*" + keyOfSearch;
                  } else {
                     keyOfSearch = "*" + keyOfSearch + "*";
                  }

                  if (crit == null) {
                     crit = new Criteria(Column.getColumn(usersTable, quickSearchList[i]), keyOfSearch, 2);
                  } else {
                     crit = crit.and(new Criteria(Column.getColumn(usersTable, quickSearchList[i]), keyOfSearch, 2));
                  }
               }
            }
         }

         if (search) {
            bean.set("searchString", searchString);
            bean.set("FROM_INDEX", 1L);
         }

         logger.log(Level.INFO, "SEARCH STRING ::::::" + searchString);
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return crit;
   }

   public static ArrayList getDeletedUsers(
      String usersTable,
      Integer range,
      Long fromIndex,
      String ascending,
      String searchString,
      String domainName,
      ArrayList selectedUsers,
      Integer count,
      HttpServletRequest request
   ) {
      ArrayList list = new ArrayList();

      try {
         int selCount = 0;
         boolean isSel = false;
         SelectQueryImpl selectQuery = new SelectQueryImpl(new Table("AaaLogin"));
         Join join = new Join(new Table("AaaLogin"), new Table(usersTable), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 1);
         Criteria searchAndOucriteria = getSearchCriteria(searchString, usersTable, domainName);
         selectQuery.addJoin(join);
         selectQuery.setCriteria(searchAndOucriteria);
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         selectQuery.addSelectColumn(Column.getColumn(usersTable, "OBJECT_GUID"));
         selectQuery.setRange(new Range(fromIndex.intValue(), range));
         selectQuery.addSortColumn(new SortColumn(Column.getColumn("AaaLogin", "NAME"), Boolean.parseBoolean(ascending)));
         DataObject aAALoginObj = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         logger.log(Level.INFO, "The query String : " + relAPI.getSelectSQL(selectQuery));
         if (!aAALoginObj.isEmpty()) {
            Iterator it = aAALoginObj.getRows("AaaLogin");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String userName = (String)r.get("NAME");
               if (selectedUsers.contains(userName)) {
                  selCount++;
                  if (!isSel) {
                     isSel = true;
                  }
               }

               list.add(userName);
            }
         }

         if (selCount != range && (count >= range || selCount != count)) {
            request.setAttribute("isSelAll", "");
         } else {
            request.setAttribute("isSelAll", "checked");
         }

         request.setAttribute("visible", isSel);
         request.setAttribute("COUNT", count);
         request.setAttribute("RECORDS", list);
      } catch (Exception var20) {
         var20.printStackTrace();
      }

      return list;
   }

   public static Integer getDeletedUsersCount(String usersTable, String searchString, String domainName) throws Exception {
      Integer count = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQueryImpl selectQuery = new SelectQueryImpl(new Table("AaaLogin"));
         Join join = new Join(new Table("AaaLogin"), new Table(usersTable), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 1);
         Criteria ouAndSearchCriteria = getSearchCriteria(searchString, usersTable, domainName);
         selectQuery.addJoin(join);
         selectQuery.setCriteria(ouAndSearchCriteria);
         selectQuery.addSelectColumn(Column.getColumn(null, "*").count());
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(selectQuery, connection);

         while (dataSet.next()) {
            count = (Integer)dataSet.getValue(1);
         }

         logger.log(Level.INFO, "The query String : " + relAPI.getSelectSQL(selectQuery));
      } catch (Exception var26) {
         var26.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               try {
                  connection.close();
               } catch (Exception var24) {
                  var24.printStackTrace();
               }
            }

            if (dataSet != null) {
               try {
                  dataSet.close();
               } catch (Exception var23) {
                  var23.printStackTrace();
               }
            }
         } catch (Exception var25) {
            var25.printStackTrace();
         }
      }

      return count;
   }

   public static Criteria getSearchCriteria(String searchString, String usersTable, String domainName) {
      Criteria searchCrit = new Criteria(Column.getColumn(usersTable, "SAM_ACCOUNT_NAME"), null, 0, false);
      searchCrit = searchCrit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));

      try {
         if (searchString != null && !searchString.equals("")) {
            StringTokenizer st = new StringTokenizer(searchString, "||");

            while (st.hasMoreTokens()) {
               String param = st.nextToken();
               String[] arr = param.split("=");
               if (searchCrit != null) {
                  searchCrit = searchCrit.and(new Criteria(Column.getColumn("AaaLogin", arr[0]), "*" + arr[1] + "*", 2, false));
               } else {
                  searchCrit = new Criteria(Column.getColumn("AaaLogin", arr[0]), "*" + arr[1] + "*", 2, false);
               }
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return searchCrit;
   }

   public static Criteria getQueryCriteria(ArrayList ouList, String usersTable) {
      Criteria c = null;

      try {
         if (!ouList.isEmpty()) {
            for (int i = 0; i < ouList.size(); i++) {
               String ou = QueryUtil.mickeyCriteriaEscape((String)ouList.get(i));
               if (c != null) {
                  c = c.or(new Criteria(Column.getColumn(usersTable, "DISTINGUISHED_NAME"), ou, 11, false))
                     .or(new Criteria(Column.getColumn(usersTable, "PARENT"), ou, 11, false));
               } else {
                  c = new Criteria(Column.getColumn(usersTable, "DISTINGUISHED_NAME"), ou, 11, false)
                     .or(new Criteria(Column.getColumn(usersTable, "PARENT"), ou, 11, false));
               }
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return c;
   }

   public static ArrayList getUsersGuidList(HttpServletRequest request, ReportBean bean) {
      String domainName = (String)bean.get("domainName");
      String search = request.getParameter("search");
      String usersTable = "ADSMUserGeneralDetails";
      ArrayList ouList = (ArrayList)request.getAttribute("ouList");
      ArrayList guidList = new ArrayList();
      Connection connection = null;

      try {
         SelectQueryImpl sq = null;
         Criteria crit = new Criteria(new Column(usersTable, "DOMAIN_NAME"), domainName, 0);
         String baseTable = "StaleAccountUsers";
         logger.log(Level.INFO, "OU list is Empty ::: " + ouList.isEmpty());
         if (!ouList.isEmpty()) {
            crit = crit.and(getQueryCriteria(ouList, usersTable));
         }

         sq = new SelectQueryImpl(new Table(usersTable));
         Join join = new Join(new Table(usersTable), new Table("StaleAccountUsers"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         sq.addJoin(join);
         if (search != null) {
            Criteria c = getColumnSearchCriteria(request, bean, usersTable);
            crit = crit.and(c);
         }

         sq.setCriteria(crit);
         sq.addSelectColumn(Column.getColumn("StaleAccountUsers", "OBJECT_GUID"));
         RelationalAPI relAPI = RelationalAPI.getInstance();
         logger.log(Level.INFO, "SELECT QUERY ::::" + relAPI.getSelectSQL(sq));
         connection = relAPI.getConnection();
         DataSet dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            guidList.add(dataSet.getValue("OBJECT_GUID").toString());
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
            logger.log(Level.INFO, "sql exception from getUsersGuidList");
         }
      }

      return guidList;
   }
}
