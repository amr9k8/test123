package com.manageengine.ads.fw.discovery.ad.exchange;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryDBInterface;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Logger;

public class ExchangeDBHandler implements ADDiscoveryDBInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public void addDetails(Properties prop) throws Exception {
      DataObject dataObj = CommonUtil.getPersistence().constructDataObject();
      this.addExchServerDetails(prop, dataObj);
      this.addPolicyDetails(prop, dataObj);
      this.addExchOfflineAddress(prop, dataObj);
      if (!dataObj.isEmpty()) {
         CommonUtil.getPersistence().add(dataObj);
      }
   }

   private void addExchServerDetails(Properties prop, DataObject dataObj) throws Exception {
      String[] adminGrpColumns = new String[]{"DOMAIN_NAME", "ADMIN_GROUP_NAME", "ADMIN_GROUP_DN", "ADMIN_GRP_LEGACYDN"};
      String[] serverColumns = new String[]{"DOMAIN_NAME", "SERVER_NAME", "SERVER_DISTINGUISHED_NAME", "LEGACY_EXCHANGE_DN", "VERSION", "EXCH_TYPE"};
      if (prop.get("EXCH_ADMIN_GROUPS") != null) {
         ArrayList adminGrpList = (ArrayList)prop.get("EXCH_ADMIN_GROUPS");

         for (int i = 0; i < adminGrpList.size(); i++) {
            Properties adminGrp = (Properties)adminGrpList.get(i);
            Row r = new Row("ADSExchAdminGroups");

            for (int j = 0; j < adminGrpColumns.length; j++) {
               r.set(adminGrpColumns[j], adminGrp.get(adminGrpColumns[j]));
            }

            dataObj.addRow(r);
            if (adminGrp.get("EXCH_SERVERS") != null) {
               ArrayList serverList = (ArrayList)adminGrp.get("EXCH_SERVERS");

               for (int m = 0; m < serverList.size(); m++) {
                  Properties server = (Properties)serverList.get(m);
                  Row r1 = new Row("ADSExchangeServers");
                  r1.set("DOMAIN_EXCH_ADMIN_GRP_ID", r.get("DOMAIN_EXCH_ADMIN_GRP_ID"));

                  for (int n = 0; n < serverColumns.length; n++) {
                     r1.set(serverColumns[n], server.get(serverColumns[n]));
                  }

                  if (server.get("CONNECTION_URI") != null) {
                     r1.set("CONNECTION_URI", server.get("CONNECTION_URI"));
                  }

                  dataObj.addRow(r1);
                  if (server.get("MAIL_BOX_STORES") != null) {
                     ArrayList mailBoxStoreList = (ArrayList)server.get("MAIL_BOX_STORES");

                     for (int k = 0; k < mailBoxStoreList.size(); k++) {
                        Properties mailBoxStore = (Properties)mailBoxStoreList.get(k);
                        Row r2 = new Row("ADSMailBoxStores");
                        r2.set("DOMAIN_EXCHANGE_SERVER_ID", r1.get("DOMAIN_EXCHANGE_SERVER_ID"));
                        r2.set("STORE_NAME", mailBoxStore.get("STORE_NAME"));
                        r2.set("STORE_DISTINGUISHED_NAME", mailBoxStore.get("STORE_DISTINGUISHED_NAME"));
                        r2.set("STORE_GUID", mailBoxStore.get("STORE_GUID"));
                        r2.set("CANONICAL_NAME", mailBoxStore.get("CANONICAL_NAME"));
                        r2.set("STORE_EMAIL", mailBoxStore.get("STORE_EMAIL"));
                        r2.set("EDB_PATH", mailBoxStore.get("EDB_PATH"));
                        r2.set("STM_PATH", mailBoxStore.get("STM_PATH"));
                        r2.set("STORAGE_QUOTA_LIMIT", mailBoxStore.get("STORAGE_QUOTA_LIMIT"));
                        r2.set("HARD_QUOTA_LIMIT", mailBoxStore.get("HARD_QUOTA_LIMIT"));
                        dataObj.addRow(r2);
                     }
                  }
               }
            }
         }
      }
   }

   private void addPolicyDetails(Properties prop, DataObject dataObj) throws Exception {
      String[] policies = new String[]{
         "EXCH_RETENSION", "EXCH_RBAC", "EXCH_OWA_MAIL", "EXCH_SHARING", "EXCH_ACTIVE_SYNC", "EXCH_UM_RECIPIENT", "EXCH_UM_DAIL_PLAN"
      };
      String[] tableNames = new String[]{
         "ADSExchRetensionPolicy",
         "ADSExchRBACPolicy",
         "ADSExchOWAMailboxPolicy",
         "ADSExchSharingPolicy",
         "ADSExchActiveSyncPolicy",
         "ADSExchUMRecipientPolicy",
         "ADSExchUMDialPlan"
      };

      for (int k = 0; k < policies.length; k++) {
         if (prop.get(policies[k]) != null) {
            ArrayList list = (ArrayList)prop.get(policies[k]);

            for (int i = 0; i < list.size(); i++) {
               Properties p = (Properties)list.get(i);
               dataObj.addRow(this.getRowOfTable(p, tableNames[k]));
            }
         }
      }
   }

   private void addExchOfflineAddress(Properties prop, DataObject dataObj) throws Exception {
      if (prop.get("EXCH_OFFLINE_ADDR") != null) {
         ArrayList list = (ArrayList)prop.get("EXCH_OFFLINE_ADDR");

         for (int i = 0; i < list.size(); i++) {
            Properties p = (Properties)list.get(i);
            dataObj.addRow(this.getRowOfTable(p, "ADSExchOfflineAddress"));
         }
      }
   }

   private Row getRowOfTable(Properties p, String tableName) {
      Row row = new Row(tableName);
      Enumeration enumeration = p.keys();

      while (enumeration.hasMoreElements()) {
         String key = (String)enumeration.nextElement();
         row.set(key, p.get(key));
      }

      return row;
   }

   @Override
   public void deleteDetails(Properties prop) throws Exception {
      String[] tableNames = new String[]{
         "ADSExchAdminGroups",
         "ADSExchRetensionPolicy",
         "ADSExchRBACPolicy",
         "ADSExchOWAMailboxPolicy",
         "ADSExchSharingPolicy",
         "ADSExchActiveSyncPolicy",
         "ADSExchUMRecipientPolicy",
         "ADSExchUMDialPlan",
         "ADSExchOfflineAddress"
      };

      for (int i = 0; i < tableNames.length; i++) {
         Criteria c = new Criteria(Column.getColumn(tableNames[i], "DOMAIN_NAME"), (String)prop.get("DOMAIN_NAME"), 0);
         CommonUtil.getPersistence().delete(c);
      }
   }

   @Override
   public Properties getDetails(String domainName) throws Exception {
      return ADSDomainHandler.getDomainCredentialValues(domainName);
   }

   @Override
   public ArrayList getModuleValuesList(String domainName) throws Exception {
      ArrayList list = new ArrayList();
      list.add(this.getModuleValuesProp(domainName));
      return list;
   }

   @Override
   public Properties getModuleValuesProp(String domainName) throws Exception {
      Properties resultProp = new Properties();
      ArrayList exchAdminGrps = new ArrayList();
      SelectQuery query = new SelectQueryImpl(Table.getTable("ADSExchAdminGroups"));
      List colList = new ArrayList();
      colList.add(Column.getColumn("ADSExchAdminGroups", "*"));
      colList.add(Column.getColumn("ADSExchangeServers", "*"));
      colList.add(Column.getColumn("ADSMailBoxStores", "*"));
      query.addSelectColumns(colList);
      Criteria criteria = new Criteria(Column.getColumn("ADSExchAdminGroups", "DOMAIN_NAME"), domainName, 0);
      query.setCriteria(criteria);
      Join join1 = new Join("ADSExchAdminGroups", "ADSExchangeServers", new String[]{"DOMAIN_EXCH_ADMIN_GRP_ID"}, new String[]{"DOMAIN_EXCH_ADMIN_GRP_ID"}, 1);
      query.addJoin(join1);
      Join join2 = new Join("ADSExchangeServers", "ADSMailBoxStores", new String[]{"DOMAIN_EXCHANGE_SERVER_ID"}, new String[]{"DOMAIN_EXCHANGE_SERVER_ID"}, 1);
      query.addJoin(join2);
      DataObject dataObj = CommonUtil.getPersistence().get(query);
      if (!dataObj.isEmpty()) {
         Iterator it = dataObj.getRows("ADSExchAdminGroups");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            List columns = r.getColumns();
            Properties p = new Properties();

            for (int i = 0; i < columns.size(); i++) {
               String columnName = (String)columns.get(i);
               if (r.get(columnName) != null) {
                  p.put(columnName, r.get(columnName));
               }
            }

            Long adminGroupId = (Long)r.get("DOMAIN_EXCH_ADMIN_GRP_ID");
            ArrayList exchServers = new ArrayList();
            Criteria crit = new Criteria(Column.getColumn("ADSExchangeServers", "DOMAIN_EXCH_ADMIN_GRP_ID"), adminGroupId, 0);
            Iterator it1 = dataObj.getRows("ADSExchangeServers", crit);

            while (it1.hasNext()) {
               Row r1 = (Row)it1.next();
               List columns1 = r1.getColumns();
               Properties p1 = new Properties();

               for (int ix = 0; ix < columns.size(); ix++) {
                  String columnName = (String)columns1.get(ix);
                  if (r1.get(columnName) != null) {
                     p1.put(columnName, r1.get(columnName));
                  }
               }

               Long exchServerId = (Long)r1.get("DOMAIN_EXCHANGE_SERVER_ID");
               Criteria crit1 = new Criteria(Column.getColumn("ADSMailBoxStores", "DOMAIN_EXCHANGE_SERVER_ID"), exchServerId, 0);
               p1.put("MAIL_BOX_STORES", ADSDomainHandler.getList("ADSMailBoxStores", crit1));
               exchServers.add(p1);
            }

            p.put("EXCHANGE_SERVERS", exchServers);
            exchAdminGrps.add(p);
         }

         resultProp.put("EXCH_ADMIN_GROUPS", exchAdminGrps);
      }

      String[] tableNames = new String[]{
         "ADSExchRetensionPolicy",
         "ADSExchRBACPolicy",
         "ADSExchOWAMailboxPolicy",
         "ADSExchSharingPolicy",
         "ADSExchActiveSyncPolicy",
         "ADSExchUMRecipientPolicy",
         "ADSExchUMDialPlan",
         "ADSExchOfflineAddress"
      };
      String[] keys = new String[]{
         "EXCH_RETENSION", "EXCH_RBAC", "EXCH_OWA_MAIL", "EXCH_SHARING", "EXCH_ACTIVE_SYNC", "EXCH_UM_RECIPIENT", "EXCH_UM_DAIL_PLAN", "EXCH_OFFLINE_ADDR"
      };

      for (int ixx = 0; ixx < tableNames.length; ixx++) {
         criteria = new Criteria(Column.getColumn(tableNames[ixx], "DOMAIN_NAME"), domainName, 0);
         resultProp.put(keys[ixx], ADSDomainHandler.getList(tableNames[ixx], criteria));
      }

      return resultProp;
   }
}
