package com.adventnet.sym.adsm.common.webclient.admin;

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
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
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

public class RestrictUsersHandler {
   private static Logger logger = Logger.getLogger(RestrictUsersHandler.class.getName());
   public static String[] colList = new String[]{
      "adssp.reports.common.text.display_name_txt", "adssp.reports.common.text.sam_name", "adssp.xml.actiondetails.e_mail", "adssp.xml.attributedetails.ouName"
   };
   public static String[] attrList = new String[]{"DISPLAY_NAME", "SAM_ACCOUNT_NAME", "E_MAIL", "OU_NAME", "OBJECT_GUID", "STALE_ACCOUNT_ID"};
   public static String[] quickSearchList = new String[]{"DISPLAY_NAME", "SAM_ACCOUNT_NAME"};

   public static int getUsersCount(HttpServletRequest request, ReportBean bean) {
      String domainName = (String)bean.get("domainName");
      String search = request.getParameter("search");
      String usersTable = CommonUtil.getDomainUserTableName(domainName);
      ArrayList ouList = (ArrayList)request.getAttribute("ouList");
      int count = 0;
      Connection connection = null;

      try {
         SelectQueryImpl sq = null;
         Criteria crit = null;
         String baseTable = "StaleAccountUsers";
         logger.log(Level.INFO, "Ou list is empty ::: " + ouList.isEmpty());
         if (!ouList.isEmpty()) {
            crit = getQueryCriteria(ouList, usersTable);
         }

         sq = new SelectQueryImpl(new Table(usersTable));
         Join join = new Join(new Table(usersTable), new Table("StaleAccountUsers"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         sq.addJoin(join);
         if (search != null) {
            Criteria c = getColumnSearchCriteria(request, bean, usersTable);
            if (crit != null) {
               crit = crit.and(c);
            } else {
               crit = c;
            }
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

   public static ArrayList getUsers(HttpServletRequest request, ReportBean bean) {
      ArrayList resultList = new ArrayList();
      Connection connection = null;

      try {
         String domainName = (String)bean.get("domainName");
         String usersTable = CommonUtil.getDomainUserTableName(domainName);
         ArrayList ouList = (ArrayList)request.getAttribute("ouList");
         String search = request.getParameter("search");
         Boolean ascending = Boolean.valueOf((String)bean.get("ascending"));
         Long startIndex = (Long)bean.get("FROM_INDEX");
         int numOfObjects = (Integer)bean.get("RANGE");
         String startIndexstr = Long.toString(startIndex);
         int startIndexint = Integer.parseInt(startIndexstr);
         String baseTable = "StaleAccountUsers";
         SelectQuery sq = new SelectQueryImpl(new Table(usersTable));
         Criteria criteria = null;
         Join join = new Join(new Table(usersTable), new Table("StaleAccountUsers"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         if (search != null) {
            criteria = getColumnSearchCriteria(request, bean, usersTable);
         }

         if (!ouList.isEmpty()) {
            Criteria c = getQueryCriteria(ouList, usersTable);
            if (criteria != null) {
               criteria = criteria.and(c);
            } else {
               criteria = c;
            }
         }

         sq.addSelectColumn(new Column(usersTable, "SAM_ACCOUNT_NAME"));
         sq.addSelectColumn(new Column(usersTable, "DISPLAY_NAME"));
         sq.addSelectColumn(new Column(usersTable, "E_MAIL"));
         sq.addSelectColumn(new Column(usersTable, "OU_NAME"));
         sq.addSelectColumn(new Column(usersTable, "OBJECT_GUID"));
         sq.addSelectColumn(new Column(baseTable, "STALE_ACCOUNT_ID"));
         sq.setCriteria(criteria);
         sq.addJoin(join);
         if (startIndexint != -1) {
            sq.setRange(new Range(startIndexint, numOfObjects));
         }

         sq.addSortColumn(new SortColumn(Column.getColumn(usersTable, "SAM_ACCOUNT_NAME"), true));
         RelationalAPI rapi = RelationalAPI.getInstance();
         logger.log(Level.INFO, "SELECT QUERY ::::::" + rapi.getSelectSQL(sq));
         connection = rapi.getConnection();
         DataSet dataSet = rapi.executeQuery(sq, connection);

         while (dataSet.next()) {
            Hashtable resultTable = new Hashtable();

            for (int j = 0; j < attrList.length; j++) {
               if (dataSet.getValue(attrList[j]) == null) {
                  resultTable.put(attrList[j], "-");
               } else {
                  resultTable.put(attrList[j], dataSet.getValue(attrList[j]).toString());
               }
            }

            resultList.add(resultTable);
         }
      } catch (Exception var29) {
         var29.printStackTrace();
      } finally {
         try {
            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var28) {
            logger.log(Level.INFO, "sql exception from getUsers");
         }
      }

      return resultList;
   }

   public static ArrayList deleteFromAaaLogin(ArrayList selectedUsers, String domainName, Boolean restrictEnrollOnly) {
      try {
         DataObject aaaLoginDOB = getListOfColumns("AaaLogin");
         String[] users = selectedUsers.toArray(new String[selectedUsers.size()]);
         String usersTable = CommonUtil.getDomainUserTableName(domainName);
         Criteria criteria = new Criteria(Column.getColumn(usersTable, "OBJECT_GUID"), users, 8, false);
         Join join = new Join(new Table("AaaLogin"), new Table(usersTable), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2);
         SelectQuery selectQuery = new SelectQueryImpl(new Table("AaaLogin"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         selectQuery.addSelectColumn(Column.getColumn(usersTable, "OBJECT_GUID"));
         selectQuery.addSelectColumn(Column.getColumn(usersTable, "SAM_ACCOUNT_NAME"));
         selectQuery.setCriteria(criteria);
         selectQuery.addJoin(join);
         DataObject loggedInUserObj = CommonUtil.getPersistenceLite().get(selectQuery);
         if (!loggedInUserObj.isEmpty()) {
            String samAccountName = "";
            String objectGUID = "";
            ArrayList usersList = new ArrayList();
            Iterator it = loggedInUserObj.getRows(usersTable);

            while (it.hasNext()) {
               Row userRow = (Row)it.next();
               samAccountName = (String)userRow.get("SAM_ACCOUNT_NAME");
               objectGUID = (String)userRow.get("OBJECT_GUID");
               aaaLoginDOB.deleteRows("AaaLogin", new Criteria(Column.getColumn("AaaLogin", "NAME"), samAccountName, 0, false));
               if (restrictEnrollOnly) {
                  usersList.add(objectGUID);
               }
            }

            CommonUtil.getPersistenceLite().update(aaaLoginDOB);
            selectedUsers = usersList;
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return selectedUsers;
   }

   public static void deleteSelectedUsers(ArrayList list, String domainFlatName, String tableName, String columnName, String critColumnName) {
      try {
         String[] users = list.toArray(new String[list.size()]);
         Criteria aAACriteria = new Criteria(Column.getColumn(tableName, columnName), users, 8, false);
         if (!critColumnName.equals("")) {
            aAACriteria = aAACriteria.and(new Criteria(Column.getColumn(tableName, critColumnName), domainFlatName, 0, false));
         }

         CommonUtil.getPersistenceLite().delete(aAACriteria);
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static void addUserToRestrict(ArrayList selectedUsers, String domainFlatName, String domainName, Boolean restrictEnrollOnly) {
      try {
         selectedUsers = deleteFromAaaLogin(selectedUsers, domainName, restrictEnrollOnly);
         DataObject staleAccountDOB = CommonUtil.getPersistenceLite().get("StaleAccountUsers", (Criteria)null);

         for (int i = 0; i < selectedUsers.size(); i++) {
            String Object_Guid = (String)selectedUsers.get(i);
            Row staleAccountRow = new Row("StaleAccountUsers");
            staleAccountRow.set("OBJECT_GUID", Object_Guid);
            staleAccountDOB.addRow(staleAccountRow);
         }

         CommonUtil.getPersistenceLite().update(staleAccountDOB);
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static DataObject getListOfColumns(String tableName) {
      DataObject dob = null;

      try {
         dob = CommonUtil.getPersistence(new boolean[0]).get(tableName, (Criteria)null);
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return dob;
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
                  crit = new Criteria(new Column(usersTable, quickSearchList[i]), keyOfSearch, 2);
               } else {
                  crit = crit.and(new Criteria(new Column(usersTable, quickSearchList[i]), keyOfSearch, 2));
               }
            }
         }

         if (search) {
            bean.set("searchString", searchString);
            bean.set("FROM_INDEX", 1L);
         }

         logger.log(Level.INFO, "SEARCH STRING ::::::" + searchString);
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return crit;
   }

   public static Criteria getQueryCriteria(ArrayList ouList, String usersTable) {
      Criteria c = null;

      try {
         if (!ouList.isEmpty()) {
            for (int i = 0; i < ouList.size(); i++) {
               if (c != null) {
                  c = c.or(new Criteria(Column.getColumn(usersTable, "DN_STRING"), ouList.get(i), 11, false));
               } else {
                  c = new Criteria(Column.getColumn(usersTable, "DN_STRING"), ouList.get(i), 11, false);
               }
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return c;
   }

   public static ArrayList getDeletedUsers(
      String usersTable,
      Integer range,
      Long fromIndex,
      String ascending,
      String searchString,
      String domainFlatName,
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
         Criteria searchAndOucriteria = getSearchCriteria(searchString, usersTable, domainFlatName);
         selectQuery.addJoin(join);
         selectQuery.setCriteria(searchAndOucriteria);
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         selectQuery.addSelectColumn(Column.getColumn(usersTable, "OBJECT_GUID"));
         selectQuery.setRange(new Range(fromIndex.intValue(), range));
         selectQuery.addSortColumn(new SortColumn(Column.getColumn("AaaLogin", "NAME"), Boolean.parseBoolean(ascending)));
         DataObject aAALoginObj = CommonUtil.getPersistenceLite().get(selectQuery);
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

   public static Integer getDeletedUsersCount(String usersTable, String searchString, String domainFlatName) throws Exception {
      Integer count = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         SelectQueryImpl selectQuery = new SelectQueryImpl(new Table("AaaLogin"));
         Join join = new Join(new Table("AaaLogin"), new Table(usersTable), new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 1);
         Criteria ouAndSearchCriteria = getSearchCriteria(searchString, usersTable, domainFlatName);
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

   public static Criteria getSearchCriteria(String searchString, String usersTable, String domainFlatName) {
      Criteria searchCrit = new Criteria(Column.getColumn(usersTable, "SAM_ACCOUNT_NAME"), null, 0, false);
      searchCrit = searchCrit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainFlatName, 0, false));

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

   public static ArrayList getGeneratedUsers(Long generationId) {
      ArrayList guIdList = new ArrayList();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMUserReportResult", "REPORT_GENERATION_ID"), generationId, 0, false);
         DataObject dob = CommonUtil.getPersistenceLite().get("ADSMUserReportResult", crit);
         if (!dob.isEmpty()) {
            Iterator it = dob.getRows("ADSMUserReportResult");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               guIdList.add(r.get("OBJECT_GUID"));
            }
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return guIdList;
   }
}
