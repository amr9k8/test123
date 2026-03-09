package com.manageengine.adssp.server.util;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Query;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UnionQuery;
import com.adventnet.ds.query.UnionQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.db.util.QueryUtil;
import com.manageengine.adssp.server.directorysearch.DirectorySearchHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainOperations;
import com.manageengine.adssp.server.domain.DomainUtil;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.lang3.ArrayUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class OUUtil {
   private static final String SSP_OPEN_NODE_DETAILS_TABLE = "SSPOpenNodeDetails";
   private static final String SSP_OPEN_NODE_TRANSACTIONS_TABLE = "SSPOpenNodeTransactions";
   private static final String TRANSACTION_UNIQUE_ID = "TRANSACTION_UNIQUE_ID";
   private static final String TRANSACTION_HASH_CODE = "TRANSACTION_HASH_CODE";
   private static final String OU_DN = "OU_DN";
   private static final String ADSM_OU_DETAILS_TABLE = "ADSMOUDetails";
   private static final String DOMAIN_NAME = "DOMAIN_NAME";
   private static final ConcurrentHashMap<String, Lock> OPEN_OU_WRITE_LOCK_MAP = new ConcurrentHashMap<>();
   private static final Logger LOGGER = Logger.getLogger(OUUtil.class.getName());

   public static ArrayList getOUList(String domainName, Criteria c) {
      return getOUList(domainName, c, "DISTINGUISHED_NAME");
   }

   public static ArrayList getOUList(String domainName, Criteria c, String columnName) {
      LOGGER.fine("Entering method: getOUList(domainName, c, columnName)");
      ArrayList ouList = new ArrayList();

      try {
         Criteria crit = null;
         if (domainName != null && !domainName.equals("")) {
            crit = new Criteria(Column.getColumn("ADSMOUDetails", "DOMAIN_NAME"), domainName, 0);
         }

         if (c != null) {
            crit = crit != null ? crit.and(c) : c;
         }

         DataObject roleObj = CommonUtil.getPersistence().get("ADSMOUDetails", crit);
         Iterator it = roleObj.getRows("ADSMOUDetails");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            ouList.add(r.get(columnName));
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var11);
      } finally {
         LOGGER.fine("Exiting method: getOUList(domainName, c, columnName)");
      }

      return ouList;
   }

   public static String getParentOUDN(String ouDN) {
      try {
         LdapName originalDN = new LdapName(ouDN);
         LdapName prefixDN = (LdapName)originalDN.getPrefix(originalDN.size() - 1);
         return String.valueOf(prefixDN);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var3);
         return ouDN;
      }
   }

   public static ArrayList getParentOUs(JSONArray ouArray) {
      ArrayList<String> ouList = new ArrayList<>();

      for (int i = 0; i < ouArray.length(); i++) {
         ouList.add(ouArray.optString(i));
      }

      return getParentOUs(ouList);
   }

   public static ArrayList getParentOUs(ArrayList l) {
      ArrayList list = (ArrayList)l.clone();

      for (int i = 0; i < list.size(); i++) {
         String s1 = ((String)list.get(i)).toLowerCase();

         for (int j = i + 1; j < list.size(); j++) {
            String s2 = ((String)list.get(j)).toLowerCase();
            if (s1.endsWith(s2)) {
               list.remove(i);
               i--;
               break;
            }

            if (s2.endsWith(s1)) {
               list.remove(j);
               i--;
               break;
            }
         }
      }

      return list;
   }

   public static String getOUProp(String columnName, String columnValue, String requiredColumn, String domainName, Long loginId) {
      String requiredValue = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMOUDetails", columnName), columnValue, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSMOUDetails", crit);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("ADSMOUDetails");
            requiredValue = (String)r.get(requiredColumn);
         } else {
            try {
               DomainOperations.addOUs(domainName, loginId, true);
            } catch (Exception var11) {
               LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var11);
            }

            Criteria c = new Criteria(Column.getColumn("ADSMOUDetails", columnName), columnValue, 0);
            DataObject o = CommonUtil.getPersistence().get("ADSMOUDetails", c);
            if (!o.isEmpty()) {
               Row r = o.getFirstRow("ADSMOUDetails");
               requiredValue = (String)r.get(requiredColumn);
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var12);
      }

      return requiredValue;
   }

   public static JSONArray getOUProp(String domainName, String columnName, String[] columnValues, ArrayList requiredColumns, Long loginId) {
      JSONArray retJson = new JSONArray();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMOUDetails", columnName), columnValues, 8);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSMOUDetails", crit);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("ADSMOUDetails");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               JSONObject tempJsonObj = new JSONObject();

               for (int i = 0; i < requiredColumns.size(); i++) {
                  tempJsonObj.put(requiredColumns.get(i).toString(), r.get(requiredColumns.get(i).toString()).toString());
               }

               retJson.put(tempJsonObj);
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var12);
      }

      return retJson;
   }

   public static JSONObject getGroupProp(String domainName, String columnName, String[] columnValues, ArrayList requiredColumns) {
      JSONObject retJson = new JSONObject();

      try {
         String tableName = DomainUtil.getDomainGroupTableName(domainName);
         Criteria crit = new Criteria(Column.getColumn(tableName, columnName), columnValues, 8, false);
         DataObject dataObject = CommonUtil.getPersistence().get(tableName, crit);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows(tableName);

            while (it.hasNext()) {
               Row r = (Row)it.next();
               JSONObject tempJsonObj = new JSONObject();

               for (int i = 0; i < requiredColumns.size(); i++) {
                  tempJsonObj.put(requiredColumns.get(i).toString(), r.get(requiredColumns.get(i).toString()).toString());
               }

               retJson.put(r.get(columnName).toString(), tempJsonObj);
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var12);
      }

      return retJson;
   }

   public static JSONObject getGroupAndOu(
      ArrayList domainNameList,
      String objType,
      JSONObject navigation,
      JSONObject sortingDetails,
      JSONObject searchDetails,
      JSONObject domainVsOus,
      JSONObject domainVsGroups,
      JSONObject domainVsUsers,
      Boolean includeForestDomains
   ) throws Exception {
      JSONObject dataModel = new JSONObject();
      DataSet dataSet = null;
      Connection connection = null;
      String dataContains = "";

      try {
         String domainName = (String)domainNameList.get(0);
         String[] columnList;
         String[] columns;
         if (objType.equalsIgnoreCase("GROUP")) {
            dataContains = "groupDetails";
            columns = new String[]{"DISPLAY_NAME", "GROUP_TYPE", "OU_NAME"};
            columnList = new String[]{"DISPLAY_NAME", "GROUP_TYPE", "OU_NAME", "OBJECT_GUID", "DN_STRING"};
         } else if (objType.equalsIgnoreCase("USER")) {
            dataContains = "userDetails";
            columns = new String[]{"SAM_ACCOUNT_NAME", "OU_NAME"};
            columnList = new String[]{"SAM_ACCOUNT_NAME", "DN_STRING", "OU_NAME", "OBJECT_GUID"};
         } else {
            dataContains = "ouDetails";
            columns = new String[]{"NAME", "CANONICAL_NAME"};
            columnList = new String[]{"NAME", "DISTINGUISHED_NAME", "OBJECT_GUID"};
         }

         Boolean isSelectedOus = false;
         HashSet<String> selectedOUs = new HashSet<>();
         if (domainVsOus.has(domainName)) {
            JSONArray domainOus = domainVsOus.getJSONArray(domainName);
            String domainDnName = DomainHandler.getDefaultNamingContext(domainName);
            if (!domainOus.isEmpty() && !domainOus.get(0).equals(domainDnName)) {
               for (int i = 0; i < domainOus.length(); i++) {
                  selectedOUs.add(domainOus.getString(i));
               }
            } else if (!domainOus.isEmpty() && domainOus.get(0).equals(domainDnName)) {
               selectedOUs = getDomainParentOusFromDN(domainName);
            }

            isSelectedOus = true;
         }

         String[] selectedGroupList = getSelectedObjTypeList(domainNameList, domainVsGroups);
         Boolean isSelectedGroups = selectedGroupList.length > 0;
         String[] selectedUsersList = getSelectedObjTypeList(domainNameList, domainVsUsers);
         Boolean isSelectedUsers = selectedUsersList.length > 0;
         Properties prop = new Properties();
         Query query = getQuery(domainNameList, objType, columns, columnList, sortingDetails, searchDetails, prop);
         int totalRecords = 0;
         if (navigation != null && !navigation.isEmpty()) {
            if (objType.equalsIgnoreCase("USER")) {
               ((SelectQuery)query).setDistinct(true);
               totalRecords = QueryUtil.getQueryResultCount((SelectQuery)query);
            } else {
               totalRecords = (Integer)prop.get("TOTAL_RECORDS");
            }

            CommonUtil.getRangeforNavData(navigation, totalRecords);
            query.setRange(new Range(navigation.getInt("START_COUNT"), navigation.getInt("RECORDS_PER_PAGE")));
         }

         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);
         JSONArray domainGroupOUData = new JSONArray();
         int endCount = 0;
         String domainDns = null;
         String domainDefaultNamingContext = null;
         if (objType.equalsIgnoreCase("OU")) {
            domainDns = DomainHandler.getDomainDNSName(domainName);
            domainDefaultNamingContext = DomainHandler.getDefaultNamingContext(domainName);
         }

         while (dataSet.next()) {
            JSONObject groupOuData = new JSONObject();

            for (String aColumnList : columnList) {
               if (aColumnList.equalsIgnoreCase("GROUP_TYPE")) {
                  String groupTypeVal = (String)dataSet.getValue(aColumnList);
                  int bitopt = Integer.parseInt(groupTypeVal);
                  String columnValue = "adssp.reports.adreport.status.distribution";
                  if ((bitopt & -2147483648) == Integer.MIN_VALUE) {
                     columnValue = "adssp.common.text.security";
                  }

                  groupOuData.put(aColumnList, columnValue);
               } else if (aColumnList.equalsIgnoreCase("DISTINGUISHED_NAME")) {
                  String dName = (String)dataSet.getValue(aColumnList);
                  groupOuData.put("DISTINGUISHED_NAME", dName);
                  groupOuData.put("CANONICAL_NAME", StringUtil.getCanonicalName(dName));
                  if (objType.equalsIgnoreCase("OU")) {
                     groupOuData.put("OU_PATH", getOUPath(domainName, domainDns, domainDefaultNamingContext, dName));
                  }
               } else {
                  groupOuData.put(aColumnList, dataSet.getValue(aColumnList).equals("") ? "-" : dataSet.getValue(aColumnList));
               }

               if (objType.equalsIgnoreCase("GROUP") && aColumnList.equalsIgnoreCase("OBJECT_GUID")) {
                  groupOuData.put("is_Selected", isSelectedGroups && ArrayUtils.contains(selectedGroupList, dataSet.getValue(aColumnList)));
               } else if (objType.equalsIgnoreCase("USER") && aColumnList.equalsIgnoreCase("OBJECT_GUID")) {
                  groupOuData.put("is_Selected", isSelectedUsers && ArrayUtils.contains(selectedUsersList, dataSet.getValue(aColumnList)));
               } else if (objType.equalsIgnoreCase("OU") && aColumnList.equalsIgnoreCase("OBJECT_GUID")) {
                  groupOuData.put("is_Selected", isSelectedOus && selectedOUs.contains((String)dataSet.getValue(aColumnList)));
               }
            }

            domainGroupOUData.put(groupOuData);
            endCount++;
         }

         CommonUtil.setEndCntForNavData(navigation, endCount);
         if (includeForestDomains) {
            domainNameList = DomainHandler.getForestDomainNameList(domainName);
         }

         dataModel.put("NAVIGATION_DETAILS", navigation);
         dataModel.put("SORTING_DETAILS", sortingDetails);
         dataModel.put("DATA_CONTAINS", dataContains);
         dataModel.put("GROUP_OU_DETAILS", domainGroupOUData);
         if (!isSelectedGroups && !isSelectedOus && !isSelectedUsers) {
            dataModel.put("SELECTED_COUNT", 0);
         } else {
            JSONObject selectedval = getSelectedListProps(domainNameList, objType, selectedGroupList, selectedOUs, selectedUsersList, null);
            dataModel.put("SELECTED_DATA", selectedval.get("SELECTED_DATA"));
            dataModel.put("SELECTED_COUNT", selectedval.get("SELECTED_COUNT"));
         }
      } catch (Exception var41) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var41);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return dataModel;
   }

   public static Query getQuery(
      ArrayList<String> domainNameList,
      String objType,
      String[] columns,
      String[] columnList,
      JSONObject sortingDetails,
      JSONObject searchDetails,
      Properties prop
   ) {
      Query finalQuery = null;
      int totalRecord = 0;

      try {
         UnionQuery unionQuery = null;
         SelectQuery prevQuery = null;
         SortColumn sortCol = null;
         SortColumn locationBasedSortCol = null;

         for (String domainName : domainNameList) {
            String tableName;
            if (objType.equalsIgnoreCase("GROUP")) {
               tableName = DomainUtil.getDomainGroupTableName(domainName);
            } else if (objType.equalsIgnoreCase("USER")) {
               tableName = DomainUtil.getDomainUserTableName(domainName);
            } else {
               tableName = "ADSMOUDetails";
            }

            SelectQuery query = new SelectQueryImpl(Table.getTable(tableName));
            if (objType.equalsIgnoreCase("USER")) {
               Join join = new Join(Table.getTable(tableName), Table.getTable("StaleAccountUsers"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
               query.addJoin(join);
            }

            query.addSelectColumns(getSelectColumnList(tableName, columnList));
            if (sortingDetails.has("IS_SORTED")) {
               String sortColName = objType.equalsIgnoreCase("OU") ? "NAME" : (objType.equalsIgnoreCase("GROUP") ? "DISPLAY_NAME" : "SAM_ACCOUNT_NAME");
               sortCol = new SortColumn(Column.getColumn(tableName, sortColName), sortingDetails.optBoolean("IS_SORTED"));
               query.addSortColumn(sortCol);
            }

            if (objType.equalsIgnoreCase("OU") && sortingDetails.has("IS_LOCATION_SORT")) {
               locationBasedSortCol = new SortColumn(Column.getColumn(tableName, "CANONICAL_NAME"), sortingDetails.optBoolean("IS_LOCATION_SORT"));
               query.addSortColumn(locationBasedSortCol);
            }

            JSONObject searchQuery = searchDetails.has("SEARCH_QUERY") ? searchDetails.optJSONObject("SEARCH_QUERY") : null;
            Criteria crit = getSearchCriteria(tableName, columns, searchQuery, domainName, objType);
            query.setCriteria(crit);
            if (unionQuery != null) {
               unionQuery = unionQuery.union(query, false);
            } else if (prevQuery != null) {
               unionQuery = new UnionQueryImpl(prevQuery, query, false);
            }

            prevQuery = query;
            totalRecord += QueryUtil.getQueryResultCount(query);
         }

         if (unionQuery != null && sortCol != null) {
            unionQuery.addSortColumn(sortCol);
         }

         if (unionQuery != null && locationBasedSortCol != null) {
            unionQuery.addSortColumn(locationBasedSortCol);
         }

         finalQuery = (Query)(unionQuery != null ? unionQuery : prevQuery);
      } catch (Exception var19) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var19);
      }

      prop.put("TOTAL_RECORDS", totalRecord);
      return finalQuery;
   }

   public static Criteria getSearchCriteria(String tableName, String[] columns, JSONObject searchQuery, String domainName, String objType) {
      Criteria crit = objType.equalsIgnoreCase("USER")
         ? new Criteria(Column.getColumn("StaleAccountUsers", "OBJECT_GUID"), null, 0)
         : new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);

      try {
         if (searchQuery != null && columns != null) {
            for (String column : columns) {
               if (searchQuery.has(column) && !searchQuery.optString(column, null).equalsIgnoreCase("")) {
                  if (column.equalsIgnoreCase("GROUP_TYPE")) {
                     String searchVal = searchQuery.optString(column, null);
                     Criteria c = null;
                     if (!searchVal.equals("-")) {
                        c = new Criteria(Column.getColumn(tableName, column), new String[]{"1", "2", "4", "8", "16", "32"}, 8);
                        if (!searchVal.equals("0") && !searchVal.equals("-")) {
                           c = c.negate();
                        }
                     }

                     crit = crit.and(c);
                  } else {
                     String searchValue = QueryUtil.mickeyCriteriaEscape(searchQuery.optString(column, null));
                     crit = crit.and(new Criteria(Column.getColumn(tableName, column), searchValue, 12, false));
                  }
               }
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var12);
      }

      return crit;
   }

   public static HashSet<String> getSelectedOuList(String domainName, JSONObject domainVsOus, boolean selectChildOusByDefault) {
      HashSet<String> selectedOuList = new HashSet<>();

      try {
         if (domainVsOus.has(domainName)) {
            JSONArray domainOus = domainVsOus.getJSONArray(domainName);
            String domainDnName = DomainHandler.getDefaultNamingContext(domainName);
            if (!domainOus.isEmpty()) {
               for (int i = 0; i < domainOus.length(); i++) {
                  if (selectChildOusByDefault && domainOus.get(i).equals(domainDnName)) {
                     selectedOuList = getDomainParentOusFromDN(domainName);
                     selectedOuList.add(domainDnName);
                  } else {
                     selectedOuList.add(domainOus.getString(i));
                  }
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var7);
      }

      return selectedOuList;
   }

   public static String[] getSelectedObjTypeList(ArrayList<String> domainNameList, JSONObject domainVsGroups) {
      ArrayList<String> selectedObjTypeList = new ArrayList<>();

      try {
         for (String domainName : domainNameList) {
            if (domainVsGroups.has(domainName)) {
               JSONArray domainGroups = domainVsGroups.getJSONArray(domainName);
               if (domainGroups.length() > 0) {
                  for (int i = 0; i < domainGroups.length(); i++) {
                     selectedObjTypeList.add((String)domainGroups.get(i));
                  }
               }
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var7);
      }

      return selectedObjTypeList.toArray(new String[selectedObjTypeList.size()]);
   }

   public static JSONObject getSelectedListProps(
      ArrayList<String> domainNameList,
      String objType,
      String[] selectedGroupList,
      HashSet<String> selectedOuList,
      String[] selectedUsersList,
      Properties selectedObjTypeKey
   ) {
      JSONObject selectedList = new JSONObject();
      DataSet dataSet = null;
      Connection connection = null;
      JSONArray selectedData = new JSONArray();
      int selectedCount = 0;
      String[] columnList = null;

      for (String domainName : domainNameList) {
         try {
            Criteria crit = null;
            String tableName = "";
            if (objType.equalsIgnoreCase("OU")) {
               tableName = "ADSMOUDetails";
               String selectedOuKey = "OBJECT_GUID";
               if (selectedObjTypeKey != null) {
                  selectedOuKey = selectedObjTypeKey.getProperty("SELECTED_OU_KEY");
               }

               crit = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
               crit = crit.and(new Criteria(Column.getColumn(tableName, selectedOuKey), selectedOuList.toArray(), 8));
               columnList = new String[]{"NAME", "DISTINGUISHED_NAME", "OBJECT_GUID"};
            } else if (objType.equalsIgnoreCase("USER")) {
               tableName = DomainUtil.getDomainUserTableName(domainName);
               crit = new Criteria(Column.getColumn(tableName, "OBJECT_GUID"), selectedUsersList, 8);
               columnList = new String[]{"SAM_ACCOUNT_NAME", "OU_NAME", "DN_STRING", "OBJECT_GUID"};
            } else if (objType.equalsIgnoreCase("GROUP")) {
               tableName = DomainUtil.getDomainGroupTableName(domainName);
               crit = new Criteria(Column.getColumn(tableName, "DOMAIN_NAME"), domainName, 0);
               crit = crit.and(new Criteria(Column.getColumn(tableName, "OBJECT_GUID"), selectedGroupList, 8));
               columnList = new String[]{"DISPLAY_NAME", "DN_STRING", "OBJECT_GUID", "DOMAIN_NAME"};
            }

            SelectQuery query = new SelectQueryImpl(Table.getTable(tableName));
            query.setCriteria(crit);
            query.addSelectColumns(getSelectColumnList(tableName, columnList));
            RelationalAPI relationalAPI = RelationalAPI.getInstance();
            connection = relationalAPI.getConnection();

            for (dataSet = relationalAPI.executeQuery(query, connection); dataSet.next(); selectedCount++) {
               JSONObject columnData = new JSONObject();

               for (String aColumnList : columnList) {
                  columnData.put(aColumnList, dataSet.getValue(aColumnList).equals("") ? "-" : dataSet.getValue(aColumnList));
               }

               columnData.put("is_Selected", true);
               selectedData.put(columnData);
            }

            if (objType.equalsIgnoreCase("OU")) {
               JSONObject domainDetails = DomainHandler.getDomainGeneralDetails(domainName);
               String domainObjectGuid = domainDetails.optString("OBJECT_GUID");
               if (selectedOuList.contains(domainObjectGuid)) {
                  JSONObject ouData = new JSONObject();
                  ouData.put("DISTINGUISHED_NAME", domainDetails.optString("DISTINGUISHED_NAME"));
                  ouData.put("NAME", domainDetails.optString("NAME"));
                  ouData.put("OBJECT_GUID", domainObjectGuid);
                  ouData.put("is_Selected", true);
                  selectedData.put(ouData);
                  selectedCount++;
               }
            }
         } catch (Exception var28) {
            LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var28);
         } finally {
            DBUtil.closeQuietly(connection, dataSet);
         }
      }

      try {
         selectedList.put("SELECTED_DATA", selectedData);
         selectedList.put("SELECTED_COUNT", selectedCount);
      } catch (Exception var27) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var27);
      }

      return selectedList;
   }

   public static HashSet<String> getDomainParentOusFromDN(String domainName) {
      HashSet<String> domainParentOus = new HashSet<>();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSMOUDetails", "DOMAIN_NAME"), domainName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSMOUDetails", "PARENT_OU_DN"), DomainHandler.getDefaultNamingContext(domainName), 0));
         SelectQueryImpl selectQueryImpl = new SelectQueryImpl(Table.getTable("ADSMOUDetails"));
         selectQueryImpl.addSelectColumn(Column.getColumn("ADSMOUDetails", "*"));
         selectQueryImpl.setCriteria(c);
         selectQueryImpl.addSortColumn(new SortColumn(Column.getColumn("ADSMOUDetails", "NAME"), true));
         DataObject ouObj = CommonUtil.getPersistence().get(selectQueryImpl);
         if (ouObj != null) {
            Iterator ouIterations = ouObj.getRows("ADSMOUDetails");

            while (ouIterations.hasNext()) {
               Row ou = (Row)ouIterations.next();
               domainParentOus.add(ou.get("DISTINGUISHED_NAME").toString());
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return domainParentOus;
   }

   public static ArrayList<Column> getSelectColumnList(String tableName, String[] columnLists) {
      ArrayList<Column> addSelectColumnList = new ArrayList<>();

      for (String columnList : columnLists) {
         addSelectColumnList.add(Column.getColumn(tableName, columnList));
      }

      return addSelectColumnList;
   }

   public static JSONArray getTreeViewOuList(String parentId, JSONObject domainDetailsObj) throws Exception {
      JSONArray returnData = new JSONArray();
      String domainName = domainDetailsObj.getString("DOMAIN_NAME");
      JSONObject domainVsOus = domainDetailsObj.getJSONObject("DOMAIN_VS_OUS");
      boolean isSelectAllOUs = domainDetailsObj.getBoolean("isSelectAllOUs");
      HashSet<String> selectedOuList = getSelectedOuList(domainName, domainVsOus, isSelectAllOUs);
      if (parentId.equals("#")) {
         String rootDomainDn = DomainHandler.getDefaultNamingContext(domainName);
         JSONObject domainObj = new JSONObject();
         domainObj.put("text", domainName);
         domainObj.put("id", DomainHandler.getDomainGUID(domainName));
         domainObj.put("data", rootDomainDn);
         domainObj.put("OU_PATH", domainName);
         domainObj.put("icon", "tree-icn-dc");
         isSelectAllOUs = selectedOuList.contains(rootDomainDn) && isSelectAllOUs;
         domainObj.put("children", getChildTree(domainName, selectedOuList, rootDomainDn, isSelectAllOUs));
         JSONObject selectObj = new JSONObject();
         selectObj.put("selected", selectedOuList.contains(rootDomainDn));
         selectObj.put("opened", true);
         domainObj.put("state", selectObj);
         returnData.put(domainObj);
      } else {
         Long loginId = AuthUtil.getUserCredential().getLoginId();
         String parentDN = getOUProp("OBJECT_GUID", parentId, "DISTINGUISHED_NAME", domainName, loginId);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         Connection conn = relationalAPI.getConnection();
         DataSet ouSet = null;

         try {
            Criteria criteria = new Criteria(Column.getColumn("ADSMOUDetails", "PARENT_OU_DN"), parentDN, 0);
            SelectQuery selectQuery = getChildSelectQuery(domainName, criteria);
            ouSet = relationalAPI.executeQuery(selectQuery, conn);
            returnData = getChildTree(domainName, ouSet, parentDN, selectedOuList, Collections.emptySet(), isSelectAllOUs);
         } catch (Exception var17) {
            LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var17);
         } finally {
            CommonUtil.closeResources(ouSet, conn);
         }
      }

      return returnData;
   }

   public static JSONObject getComputerList(JSONObject requestObj) {
      JSONObject resultObj = new JSONObject();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         JSONArray tableData = new JSONArray();
         int startIndex = requestObj.optInt("FROM_INDEX", 0);
         int numOfObjects = requestObj.optInt("RANGE", 10);
         String domainName = requestObj.optString("DOMAIN_NAME", null);
         Boolean allDomains = requestObj.optBoolean("IS_ALL_DOMAINS", false);
         ArrayList columns = new ArrayList();
         columns.add(new HashMap() {
            {
               this.put("COLUMN_NAME", "NAME");
               this.put("DISPLAY_NAME", "adssp.configuration.tech_name");
               this.put("IS_UNIQUE_VALUE_COLUMN", "0");
               this.put("IS_UNIQUE_DISPLAY_COLUMN", "1");
               this.put("IS_SORT", "1");
            }
         });
         columns.add(new HashMap() {
            {
               this.put("COLUMN_NAME", "OU_NAME");
               this.put("DISPLAY_NAME", "adssp.common.text.location");
               this.put("IS_UNIQUE_VALUE_COLUMN", "0");
               this.put("IS_UNIQUE_DISPLAY_COLUMN", "0");
               this.put("IS_SORT", "0");
            }
         });
         List<Properties> domainList = new ArrayList<>();
         Properties domProp = new Properties();
         domProp.put("DOMAIN_NAME", domainName);
         domainList.add(domProp);
         if (allDomains) {
            String rootDomainNamingcontext = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "ROOT_DOMAIN_NAMING_CONTEXT");
            domainList = DomainHandler.getForestDomains(rootDomainNamingcontext, AuthUtil.getUserCredential().getLoginId());
         }

         Query finalQuery = getComputerQuery(domainList, columns, false, requestObj);
         finalQuery.setRange(new Range(startIndex, numOfObjects));
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(finalQuery, connection);

         while (dataSet.next()) {
            JSONObject tableRow = new JSONObject();
            String columnName = "OBJECT_GUID";
            tableRow.put(columnName, (String)dataSet.getValue(columnName));
            columnName = "NAME";
            String uniqueDisplayColumnValue = (String)dataSet.getValue(columnName);
            tableRow.put(columnName, uniqueDisplayColumnValue);

            for (int index = 0; index < columns.size(); index++) {
               HashMap mapDetails = (HashMap)columns.get(index);
               columnName = (String)mapDetails.get("COLUMN_NAME");
               String columnValue = (String)dataSet.getValue(columnName);
               if (columnName.equalsIgnoreCase("DISTINGUISHED_NAME") || columnName.equalsIgnoreCase("DN_STRING")) {
                  columnValue = StringUtil.getCanonicalName(columnValue);
               }

               tableRow.put(columnName, columnValue);
            }

            tableData.put(tableRow);
         }

         if (!dataSet.isClosed()) {
            dataSet.close();
            dataSet = null;
         }

         resultObj.put("COMPUTER_LIST", tableData);
         int size = 0;
         Query countQuery = getComputerQuery(domainList, columns, true, requestObj);
         dataSet = relationalAPI.executeQuery(countQuery, connection);

         while (dataSet.next()) {
            size += dataSet.getValue(1);
         }

         resultObj.put("TOTAL_COMP_COUNT", size);
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var23);
      } finally {
         DBUtil.closeQuietly(connection, dataSet);
      }

      return resultObj;
   }

   public static JSONArray getSelectedComputers(String domainName, String[] guidsList) {
      JSONArray selectedComputers = new JSONArray();

      try {
         String tableName = DomainUtil.getDomainComputerTableName(domainName);
         Criteria crit = new Criteria(Column.getColumn(tableName, "OBJECT_GUID"), guidsList, 8);
         DataObject dO = CommonUtil.getPersistence().get(tableName, crit);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows(tableName);

            while (it.hasNext()) {
               JSONObject compProp = new JSONObject();
               Row row = (Row)it.next();
               compProp.put("OBJECT_GUID", (String)row.get("OBJECT_GUID"));
               compProp.put("NAME", (String)row.get("NAME"));
               compProp.put("OU_NAME", (String)row.get("OU_NAME"));
               compProp.put("IS_SELECTED", true);
               selectedComputers.put(compProp);
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var9);
      }

      return selectedComputers;
   }

   protected static Criteria getCriteria(ArrayList column, String tableName, JSONObject requestObj) {
      Criteria crit = null;

      try {
         Criteria columnSearchCriteria = null;
         String searchString = requestObj.optString("SEARCH_CRITERIA");
         if (searchString != null && !searchString.equals("")) {
            StringTokenizer st = new StringTokenizer(searchString, "||");

            while (st.hasMoreTokens()) {
               String columnSearchStr = st.nextToken();
               String[] keys = columnSearchStr.split("=");
               String searchValue = QueryUtil.mickeyCriteriaEscape(keys[1]);
               if (columnSearchCriteria == null) {
                  columnSearchCriteria = new Criteria(Column.getColumn(tableName, keys[0]), searchValue, 12, false);
               } else {
                  columnSearchCriteria = columnSearchCriteria.and(new Criteria(Column.getColumn(tableName, keys[0]), searchValue, 12, false));
               }
            }

            if (crit == null) {
               crit = columnSearchCriteria;
            } else {
               crit = crit.and(columnSearchCriteria);
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var10);
      }

      return crit;
   }

   public static Query getComputerQuery(List<Properties> domainList, ArrayList columns, Boolean isCountQuery, JSONObject requestObj) {
      Query finalQuery = null;

      try {
         Criteria c = null;
         UnionQuery unionQuery = null;
         SelectQuery prevQuery = null;

         for (Properties domainProp : domainList) {
            String domainName = domainProp.get("DOMAIN_NAME").toString();
            String table = DomainUtil.getDomainComputerTableName(domainName);
            Criteria colFilterCrit = getCriteria(columns, table, requestObj);
            SelectQuery sq = new SelectQueryImpl(new Table(table));
            sq.setCriteria(colFilterCrit);
            if (isCountQuery) {
               Column countColumn = new Column(null, "*");
               sq.addSelectColumn(countColumn.count());
            } else {
               sq.addSelectColumns(new ArrayList<>(Arrays.asList(Column.getColumn(table, "OBJECT_GUID"))));

               for (int index = 0; index < columns.size(); index++) {
                  HashMap mapDetails = (HashMap)columns.get(index);
                  if (!sq.getSelectColumns().contains(Column.getColumn(table, (String)mapDetails.get("COLUMN_NAME")))) {
                     sq.addSelectColumn(Column.getColumn(table, (String)mapDetails.get("COLUMN_NAME")));
                     if (mapDetails.containsKey("IS_SORT") && "1".equals((String)mapDetails.get("IS_SORT"))) {
                        sq.addSortColumn(new SortColumn(table, (String)mapDetails.get("COLUMN_NAME"), true));
                     }
                  }
               }
            }

            if (unionQuery != null) {
               unionQuery = unionQuery.union(sq, false);
            } else if (prevQuery != null) {
               unionQuery = new UnionQueryImpl(prevQuery, sq, false);
            }

            prevQuery = sq;
         }

         finalQuery = (Query)(unionQuery != null ? unionQuery : prevQuery);
      } catch (Exception var16) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var16);
      }

      return finalQuery;
   }

   public static Lock lockTransactionTable(String checkSum) {
      if (!OPEN_OU_WRITE_LOCK_MAP.containsKey(checkSum)) {
         Lock currentLock = new ReentrantLock();
         OPEN_OU_WRITE_LOCK_MAP.putIfAbsent(checkSum, currentLock);
      }

      return OPEN_OU_WRITE_LOCK_MAP.get(checkSum);
   }

   public static void clearOpenNodeTransactionDetails() {
      LOGGER.log(Level.INFO, "clearOpenNodeTransactionDetails Started");

      try {
         DeleteQuery deleteQuery = new DeleteQueryImpl("SSPOpenNodeTransactions");
         Criteria excludeHashCriteria = new Criteria(
            Column.getColumn("SSPOpenNodeTransactions", "TRANSACTION_HASH_CODE"), OPEN_OU_WRITE_LOCK_MAP.keySet().toArray(), 9
         );
         deleteQuery.setCriteria(excludeHashCriteria);
         DBUtil.getPersistence().delete(new DeleteQueryImpl("SSPOpenNodeTransactions"));
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occurred in clearOpenNodeTransactionDetails");
      }

      LOGGER.log(Level.INFO, "clearOpenNodeTransactionDetails Ended");
   }

   public static JSONArray getChildTree(
      String domainName, DataSet ouSet, String baseDN, HashSet<String> selectedOuList, Set<String> openNodeDns, boolean isSelectAllOUs
   ) {
      JSONArray parentObj = new JSONArray();
      HashMap<String, JSONObject> parentOUObjectMapping = new HashMap<>();

      try {
         String defaultNamingContext = DomainHandler.getDefaultNamingContext(domainName);
         String domainDNSName = DomainHandler.getDomainDNSName(domainName);
         TreeMap<String, JSONObject> sortedOuTreeMap = new TreeMap<>();

         while (ouSet.next()) {
            String canonicalName = (String)ouSet.getValue("CANONICAL_NAME");
            JSONObject resultData = new JSONObject();
            resultData.put("DISTINGUISHED_NAME", ouSet.getValue("DISTINGUISHED_NAME"));
            resultData.put("OBJECT_GUID", ouSet.getValue("OBJECT_GUID"));
            resultData.put("PARENT_OU_DN", ouSet.getValue("PARENT_OU_DN"));
            resultData.put("NAME", ouSet.getValue("NAME"));
            sortedOuTreeMap.put(canonicalName, resultData);
         }

         for (String currentOu : sortedOuTreeMap.keySet()) {
            JSONObject currentOuData = sortedOuTreeMap.get(currentOu);
            String currentOuDN = currentOuData.getString("DISTINGUISHED_NAME");
            String currentOuParentOuDN = currentOuData.getString("PARENT_OU_DN");
            String objectGuid = currentOuData.getString("OBJECT_GUID");
            String name = currentOuData.getString("NAME");
            boolean isCurrentOUOpened = openNodeDns.contains(currentOuDN);
            JSONObject childObj = new JSONObject();
            childObj.put("text", HtmlUtil.htmlEscape(name));
            childObj.put("OU_PATH", getOUPath(domainName, domainDNSName, defaultNamingContext, currentOuDN));
            childObj.put("id", objectGuid);
            childObj.put("data", currentOuDN);
            JSONObject stateObj = new JSONObject();
            stateObj.put("opened", false);
            stateObj.put("selected", selectedOuList.contains(currentOuDN) || isSelectAllOUs);
            childObj.put("state", stateObj);
            if (!isCurrentOUOpened) {
               childObj.put("children", true);
            }

            if (!parentOUObjectMapping.isEmpty() && parentOUObjectMapping.get(currentOuParentOuDN) != null) {
               parentOUObjectMapping.get(currentOuParentOuDN).append("children", childObj);
            } else if (currentOuParentOuDN.equalsIgnoreCase(baseDN)) {
               parentObj.put(childObj);
            }

            if (isCurrentOUOpened) {
               parentOUObjectMapping.put(currentOuDN, childObj);
            }
         }
      } catch (Exception var21) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var21);
      }

      return parentObj;
   }

   public static JSONArray getChildTree(String domainName, HashSet<String> selectedOuList, String rootDomainDn, boolean isSelectAllOUs) throws Exception {
      JSONArray parentObj = new JSONArray();
      HashSet<String> openNodes = DirectorySearchHandler.getOpenNodes(selectedOuList);
      openNodes.add(rootDomainDn);
      String checkSum = DigestUtils.sha512Hex(openNodes.toString());
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("SSPOpenNodeTransactions"));
      Criteria checksumCriteria = new Criteria(Column.getColumn("SSPOpenNodeTransactions", "TRANSACTION_HASH_CODE"), checkSum, 0);
      selectQuery.setCriteria(checksumCriteria);
      selectQuery.addSelectColumn(Column.getColumn("SSPOpenNodeTransactions", "TRANSACTION_UNIQUE_ID"));
      DataObject openNodeTransactionObj = DBUtil.getCachedPersistence().get(selectQuery);
      Long transactionId;
      if (openNodeTransactionObj.isEmpty()) {
         ReentrantLock lock = (ReentrantLock)lockTransactionTable(checkSum);

         try {
            lock.lock();
            openNodeTransactionObj = DBUtil.getCachedPersistence().get(selectQuery);
            if (openNodeTransactionObj.isEmpty()) {
               DataObject newTransactionObj = new WritableDataObject();
               Row transactionHashRow = new Row("SSPOpenNodeTransactions");
               transactionHashRow.set("TRANSACTION_HASH_CODE", checkSum);
               newTransactionObj.addRow(transactionHashRow);
               UniqueValueHolder transactionUniqueId = (UniqueValueHolder)transactionHashRow.get("TRANSACTION_UNIQUE_ID");

               for (String ouDn : openNodes) {
                  Row row = new Row("SSPOpenNodeDetails");
                  row.set("OU_DN", ouDn);
                  row.set("TRANSACTION_UNIQUE_ID", transactionUniqueId);
                  newTransactionObj.addRow(row);
               }

               CommonUtil.getPersistence().add(newTransactionObj);
               transactionId = (Long)transactionUniqueId.getValue();
            } else {
               transactionId = (Long)openNodeTransactionObj.getFirstRow("SSPOpenNodeTransactions").get("TRANSACTION_UNIQUE_ID");
            }
         } finally {
            if (lock.isLocked()) {
               lock.unlock();
            }

            OPEN_OU_WRITE_LOCK_MAP.remove(checkSum);
         }
      } else {
         transactionId = (Long)openNodeTransactionObj.getFirstRow("SSPOpenNodeTransactions").get("TRANSACTION_UNIQUE_ID");
      }

      RelationalAPI relationalAPI = RelationalAPI.getInstance();
      Connection conn = relationalAPI.getConnection();
      DataSet ouSet = null;

      try {
         Criteria transactionIdCriteria = new Criteria(Column.getColumn("SSPOpenNodeDetails", "TRANSACTION_UNIQUE_ID"), transactionId, 0);
         SelectQuery query = getChildSelectQuery(domainName, transactionIdCriteria);
         Join join = new Join(Table.getTable("ADSMOUDetails"), Table.getTable("SSPOpenNodeDetails"), new String[]{"PARENT_OU_DN"}, new String[]{"OU_DN"}, 2);
         query.addJoin(join);
         ouSet = relationalAPI.executeQuery(query, conn);
         openNodes.remove(rootDomainDn);
         parentObj = getChildTree(domainName, ouSet, rootDomainDn, selectedOuList, openNodes, isSelectAllOUs);
      } catch (Exception var26) {
         LOGGER.log(Level.SEVERE, "Exception Occurred:-", (Throwable)var26);
      } finally {
         CommonUtil.closeResources(ouSet, conn);
      }

      return parentObj;
   }

   private static SelectQuery getChildSelectQuery(String domainName, Criteria criteria) {
      SelectQuery query = new SelectQueryImpl(Table.getTable("ADSMOUDetails"));
      Criteria ouCriteria = new Criteria(Column.getColumn("ADSMOUDetails", "DOMAIN_NAME"), domainName, 0);
      ouCriteria = ouCriteria.and(criteria);
      query.setCriteria(ouCriteria);
      query.addSelectColumn(new Column("ADSMOUDetails", "OBJECT_GUID"));
      query.addSelectColumn(new Column("ADSMOUDetails", "DISTINGUISHED_NAME"));
      query.addSelectColumn(new Column("ADSMOUDetails", "NAME"));
      query.addSelectColumn(new Column("ADSMOUDetails", "DOMAIN_NAME"));
      query.addSelectColumn(new Column("ADSMOUDetails", "PARENT_OU_DN"));
      query.addSelectColumn(new Column("ADSMOUDetails", "CANONICAL_NAME"));
      List<SortColumn> sortColumnList = new ArrayList<>();
      SortColumn canonicalNameSort = new SortColumn(new Column("ADSMOUDetails", "CANONICAL_NAME"), true, false);
      SortColumn ouCreationTimeSort = new SortColumn(new Column("ADSMOUDetails", "WHEN_CREATED"), true);
      SortColumn ouModifiedTimeSort = new SortColumn(new Column("ADSMOUDetails", "WHEN_CHANGED"), true);
      sortColumnList.add(canonicalNameSort);
      sortColumnList.add(ouCreationTimeSort);
      sortColumnList.add(ouModifiedTimeSort);
      query.addSortColumns(sortColumnList);
      return query;
   }

   public static ArrayList getOUProps(String domainName, ArrayList ouList) {
      ArrayList ouProps = new ArrayList();

      try {
         Criteria crit = null;

         for (int i = 0; i < ouList.size(); i++) {
            if (crit == null) {
               crit = new Criteria(Column.getColumn("ADSMOUDetails", "DISTINGUISHED_NAME"), ouList.get(i), 0);
            } else {
               crit = crit.or(new Criteria(Column.getColumn("ADSMOUDetails", "DISTINGUISHED_NAME"), ouList.get(i), 0));
            }
         }

         Criteria c = new Criteria(Column.getColumn("ADSMOUDetails", "DOMAIN_NAME"), domainName, 0);
         c = c.and(crit);
         SelectQuery query = new SelectQueryImpl(new Table("ADSMOUDetails"));
         query.addSelectColumn(Column.getColumn("ADSMOUDetails", "*"));
         query.setCriteria(c);
         query.addSortColumn(new SortColumn(Column.getColumn("ADSMOUDetails", "NAME"), true));
         DataObject ouObj = com.adventnet.sym.adsm.common.server.util.CommonUtil.getPersistence(new boolean[0]).get(query);
         Iterator ouIterations = ouObj.getRows("ADSMOUDetails");

         while (ouIterations.hasNext()) {
            Properties ouProp = new Properties();
            Row ou = (Row)ouIterations.next();
            ouProp.put("DISTINGUISHED_NAME", ou.get("DISTINGUISHED_NAME"));
            ouProp.put("OU_NAME", ou.get("NAME"));
            ouProp.put("OBJECT_GUID", ou.get("OBJECT_GUID"));
            ouProps.add(ouProp);
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return ouProps;
   }

   public static String getOUPath(String domainName, String domainDnsName, String defaultNamingContext, String distinguishedName) {
      StringBuilder location = new StringBuilder(domainDnsName);

      try {
         if (distinguishedName.equalsIgnoreCase(defaultNamingContext)) {
            return domainName;
         }

         String ouDNString = distinguishedName.substring(0, distinguishedName.length() - defaultNamingContext.length() - 1);
         LdapName name = new LdapName(ouDNString);
         List<Rdn> rdns = name.getRdns();

         for (int i = 0; i < rdns.size() - 1; i++) {
            Rdn rdn = rdns.get(i);
            location.append("/");
            location.append(rdn.getValue());
         }

         String ouName = (String)rdns.get(rdns.size() - 1).getValue();
         if (ouName != null && !ouName.equals("")) {
            location.insert(0, " [");
            location.insert(0, ouName);
            location.append("]");
         }
      } catch (Exception var10) {
         LOGGER.log(Level.WARNING, "Invalid OU Name", (Throwable)var10);
      }

      return location.toString();
   }

   public static Criteria getOUCriteria(String tableName, JSONArray ouList, boolean inheritChildOUs) {
      Criteria crit = null;

      try {
         String matchColumn = inheritChildOUs ? "DN_STRING" : "OU_NAME";
         int queryConst = inheritChildOUs ? 11 : 0;

         for (int i = 0; i < ouList.length(); i++) {
            String ou = (String)ouList.get(i);
            ou = inheritChildOUs ? QueryUtil.mickeyCriteriaEscape(ou) : StringUtil.getCanonicalName(ou);
            if (crit != null) {
               crit = crit.or(new Criteria(Column.getColumn(tableName, matchColumn), ou, queryConst));
            } else {
               crit = new Criteria(Column.getColumn(tableName, matchColumn), ou, queryConst);
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "Exception occurred in getOUCriteria", (Throwable)var8);
      }

      return crit;
   }
}
