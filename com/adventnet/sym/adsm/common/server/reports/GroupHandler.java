package com.adventnet.sym.adsm.common.server.reports;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;

public class GroupHandler {
   public static int getGroupsCount(String defaultNamingContext, String searchPattern, String groupType, String groupScope, Long loginId) {
      return getGroupsCount(defaultNamingContext, searchPattern, groupType, groupScope, loginId, null);
   }

   public static int getGroupsCount(String defaultNamingContext, String searchPattern, String groupType, String groupScope, Long loginId, ArrayList ouList) {
      Connection connection = null;
      Integer ret = null;

      try {
         if (connection != null) {
            connection.close();
         }
      } catch (SQLException var9) {
      }

      return ret;
   }

   public static DataObject getGroups(
      String defaultNamingContext, String searchPattern, String groupType, String groupScope, int startIndex, int numOfObjects, Long loginId
   ) {
      return getGroups(defaultNamingContext, searchPattern, groupType, groupScope, startIndex, numOfObjects, loginId, null);
   }

   public static DataObject getGroups(
      String defaultNamingContext, String searchPattern, String groupType, String groupScope, int startIndex, int numOfObjects, Long loginId, ArrayList ouList
   ) {
      return getGroups(defaultNamingContext, searchPattern, groupType, groupScope, startIndex, numOfObjects, null, loginId, ouList);
   }

   public static DataObject getGroups(
      String defaultNamingContext, String searchPattern, String groupType, String groupScope, int startIndex, int numOfObjects, Criteria c, Long loginId
   ) {
      return getGroups(defaultNamingContext, searchPattern, groupType, groupScope, startIndex, numOfObjects, c, loginId, null);
   }

   public static DataObject getGroups(
      String defaultNamingContext,
      String searchPattern,
      String groupType,
      String groupScope,
      int startIndex,
      int numOfObjects,
      Criteria c,
      Long loginId,
      ArrayList ouList
   ) {
      loginId = new Long(1L);
      Integer reportId = new Integer(109);
      Long ret = null;
      String domainName = DomainHandler.getDomainName(defaultNamingContext);
      if (ret == null) {
         init(domainName, defaultNamingContext, reportId);
      }

      return getGroupsProps(domainName, searchPattern, groupType, groupScope, startIndex, numOfObjects, c, loginId, ouList);
   }

   public static DataObject getGroupsProps(
      String domainName, String searchPattern, String groupType, String groupScope, int startIndex, int numOfObjects, Criteria c, Long loginId
   ) {
      return getGroupsProps(domainName, searchPattern, groupType, groupScope, startIndex, numOfObjects, c, loginId, null);
   }

   public static DataObject getGroupsProps(
      String domainName,
      String searchPattern,
      String groupType,
      String groupScope,
      int startIndex,
      int numOfObjects,
      Criteria c,
      Long loginId,
      ArrayList ouList
   ) {
      DataObject dataObj = null;

      try {
         String tableName = "ADSMGroupGeneralDetails";
         Column column = new Column(tableName, "GROUP_NAME");
         Criteria criteria = new Criteria(new Column(tableName, "DOMAIN_NAME"), domainName, 0);
         if (searchPattern != null) {
            criteria = criteria.and(new Criteria(column, searchPattern, 2, false));
         }

         if (groupType != null) {
            criteria = criteria.and(new Criteria(new Column(tableName, "GROUP_TYPE"), groupType, 0));
         }

         if (c != null) {
            criteria = criteria.and(c);
         }

         if (groupScope != null) {
            Criteria crit = new Criteria(new Column(tableName, "GROUP_SCOPE"), groupScope, 0);
            crit = crit.or(new Criteria(new Column(tableName, "GROUP_SCOPE"), "Universal", 0));
            criteria = criteria.and(crit);
         }

         Criteria ouCrit = null;
         if (ouList != null && !ouList.isEmpty()) {
            for (int i = 0; i < ouList.size(); i++) {
               String ouDN = (String)ouList.get(i);
               System.out.println("ouDN: " + ouDN);
               Criteria crite = new Criteria(new Column(tableName, "DISTINGUISHED_NAME"), ouDN, 11);
               if (ouCrit == null) {
                  ouCrit = crite;
               } else {
                  ouCrit = ouCrit.or(crite);
               }
            }

            criteria = criteria.and(ouCrit);
         }

         SelectQuery sq = new SelectQueryImpl(new Table(tableName));
         if (criteria != null) {
            sq.setCriteria(criteria);
         }

         sq.addSortColumn(new SortColumn(tableName, "GROUP_NAME", true));
         if (startIndex != -1) {
            sq.setRange(new Range(startIndex, numOfObjects));
         }

         sq.addSelectColumn(new Column(tableName, "OBJECT_GUID"));
         sq.addSelectColumn(new Column(tableName, "DISTINGUISHED_NAME"));
         sq.addSelectColumn(new Column(tableName, "SID_STRING"));
         sq.addSelectColumn(new Column(tableName, "GROUP_TYPE"));
         sq.addSelectColumn(new Column(tableName, "GROUP_SCOPE"));
         sq.addSelectColumn(column);
         dataObj = CommonUtil.getPersistence().get(sq);
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      return dataObj;
   }

   protected static void init(String domainName, String defaultNamingContext, Integer reportId) {
   }
}
