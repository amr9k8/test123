package com.adventnet.sym.adsm.common.server.util;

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
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Iterator;

public class ExchangeUtil {
   private static String exchangeServerTable = "ADSMExchangeServers";
   private static String mailBoxStoreTable = "ADSMMailBoxStores";
   private static String adminGroupTable = "ADSMExchAdminGroups";
   public static String[] mailBoxColumns = new String[]{"NAME", "MAIL_NICK_NAME", "DN_STRING", "OBJECT_GUID", "E_MAIL", "DISPLAY_NAME"};

   public static ArrayList getExchangeAdminGroups(String domainName) {
      ArrayList list = new ArrayList();

      try {
         Table table = new Table(adminGroupTable);
         SelectQuery selectQuery = new SelectQueryImpl(table);
         Criteria criteria = new Criteria(new Column(adminGroupTable, "DOMAIN_NAME"), domainName, 0);
         selectQuery.setCriteria(criteria);
         selectQuery.addSelectColumn(new Column(adminGroupTable, "*"));
         selectQuery.addSortColumn(new SortColumn(new Column(adminGroupTable, "ADMIN_GROUP_NAME"), true));
         DataObject dataObj = CommonUtil.getPersistence().get(selectQuery);
         Iterator it = dataObj.getRows(adminGroupTable);
         ArrayList groupNameList = new ArrayList();
         ArrayList groupDNList = new ArrayList();

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String serverName = (String)r.get("ADMIN_GROUP_NAME");
            String legacyDN = (String)r.get("ADMIN_GRP_LEGACYDN");
            groupNameList.add(serverName);
            groupDNList.add(legacyDN);
         }

         list.add(groupNameList);
         list.add(groupDNList);
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return list;
   }

   public static ArrayList getExchangeServers(String domainName) {
      ArrayList list = new ArrayList();

      try {
         Table table = new Table(exchangeServerTable);
         SelectQuery selectQuery = new SelectQueryImpl(table);
         Criteria criteria = new Criteria(new Column(exchangeServerTable, "DOMAIN_NAME"), domainName, 0);
         selectQuery.setCriteria(criteria);
         selectQuery.addSelectColumn(new Column(exchangeServerTable, "*"));
         selectQuery.addSortColumn(new SortColumn(new Column(exchangeServerTable, "SERVER_NAME"), true));
         DataObject dataObj = CommonUtil.getPersistence().get(selectQuery);
         Iterator it = dataObj.getRows(exchangeServerTable);
         ArrayList serverNameList = new ArrayList();
         ArrayList serverDNList = new ArrayList();

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String serverName = (String)r.get("SERVER_NAME");
            String distinguishedName = (String)r.get("LEGACY_EXCHANGE_DN");
            serverNameList.add(serverName);
            serverDNList.add(distinguishedName);
         }

         list.add(serverNameList);
         list.add(serverDNList);
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return list;
   }

   public static ArrayList getMailBoxStores(String domainName, String serverDistinguishedName) {
      ArrayList list = new ArrayList();

      try {
         Table baseTable = new Table(mailBoxStoreTable);
         SelectQueryImpl sq = new SelectQueryImpl(baseTable);
         Join join = new Join(
            baseTable, new Table(exchangeServerTable), new String[]{"DOMAIN_EXCHANGE_SERVER_ID"}, new String[]{"DOMAIN_EXCHANGE_SERVER_ID"}, 2
         );
         sq.addJoin(join);
         sq.addSelectColumn(new Column(null, "*"));
         sq.addSortColumn(new SortColumn(new Column(mailBoxStoreTable, "STORE_NAME"), true));
         Criteria crit = new Criteria(new Column(exchangeServerTable, "DOMAIN_NAME"), domainName, 0);
         crit = crit.and(new Criteria(new Column(exchangeServerTable, "LEGACY_EXCHANGE_DN"), serverDistinguishedName, 0));
         sq.setCriteria(crit);
         DataObject dataObj = CommonUtil.getPersistence().get(sq);
         Iterator it = dataObj.getRows(mailBoxStoreTable);
         ArrayList storeNameList = new ArrayList();
         ArrayList storeDNList = new ArrayList();

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String storeName = (String)r.get("STORE_NAME");
            String distinguishedName = (String)r.get("STORE_DISTINGUISHED_NAME");
            storeNameList.add(storeName);
            storeDNList.add(distinguishedName);
         }

         list.add(storeNameList);
         list.add(storeDNList);
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return list;
   }

   public static ArrayList getMailBoxObjects(String searchPattern, String domainName, int startIndex, int numOfObjects) {
      String tableName = CommonUtil.getDomainUserTableName(domainName);
      ArrayList list = null;

      try {
         Table table = new Table(tableName);
         SelectQuery query = new SelectQueryImpl(table);
         Criteria criteria = new Criteria(new Column(tableName, "MAIL_NICK_NAME"), "", 1);
         if (searchPattern != null) {
            criteria = criteria.and(new Criteria(new Column(tableName, "NAME"), searchPattern, 2, false));
         }

         query.setCriteria(criteria);

         for (String str : mailBoxColumns) {
            query.addSelectColumn(new Column(tableName, str));
         }

         query.addSortColumn(new SortColumn(tableName, "NAME", true));
         if (startIndex != -1) {
            query.setRange(new Range(startIndex, numOfObjects));
         }

         DataObject dataObject = CommonUtil.getPersistence().get(query);
         if (!dataObject.isEmpty()) {
            list = CommonUtil.getList(dataObject, mailBoxColumns, tableName);
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return list;
   }

   public static Integer getMailBoxObjectsCount(String searchPattern, String domainName) {
      String tableName = CommonUtil.getDomainUserTableName(domainName);
      Connection connection = null;
      Integer ret = null;

      try {
         Table table = new Table(tableName);
         SelectQuery sq = new SelectQueryImpl(table);
         Column countColumn = new Column(null, "*");
         sq.addSelectColumn(countColumn.count());
         Criteria criteria = new Criteria(new Column(tableName, "MAIL_NICK_NAME"), "", 1);
         if (searchPattern != null) {
            criteria = criteria.and(new Criteria(new Column(tableName, "NAME"), searchPattern, 2, false));
         }

         sq.setCriteria(criteria);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         DataSet dataSet = relationalAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            ret = (Integer)dataSet.getValue(1);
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
            var18.printStackTrace();
         }
      }

      return ret;
   }
}
