package com.manageengine.ads.fw.domain;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.adsync.ADSyncUtil;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.util.CommonUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSDomainHandler extends com.manageengine.ads.fw.common.domain.ADSDomainHandler {
   public static String tableName = "ADSDomainConfiguration";
   private static final Logger LOGGER = Logger.getLogger(ADSDomainHandler.class.getName());

   public static ArrayList getLyncPolicyInfoList() {
      ArrayList list = new ArrayList();

      try {
         DataObject obj = DBHandler.getPersistenceObject(new boolean[0]).get("ADSLyncPolicyTypes", (Row)null);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("ADSLyncPolicyTypes");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               Properties p = new Properties();
               List columnNames = r.getColumns();

               for (int i = 0; i < columnNames.size(); i++) {
                  String columnName = (String)columnNames.get(i);
                  if (r.get(columnName) != null) {
                     p.put(columnName, r.get(columnName));
                  }
               }

               list.add(p);
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while getting LYNCPolicy list", (Throwable)var8);
      }

      return list;
   }

   public static ArrayList getLyncDNSNames(Long forestId) {
      ArrayList list = new ArrayList();

      try {
         String tableName = "ADSLCSServers";
         Criteria crit = new Criteria(Column.getColumn(tableName, "FOREST_ID"), forestId, 0);
         Criteria crit1 = new Criteria(Column.getColumn(tableName, "POOL_VERSION"), "327680", 0);
         crit1 = crit1.or(new Criteria(Column.getColumn(tableName, "POOL_VERSION"), "393216", 0));
         crit = crit1.and(crit);
         Table table = Table.getTable(tableName);
         SelectQuery selectQuery = new SelectQueryImpl(table);
         selectQuery.addSelectColumn(Column.getColumn(tableName, "*"));
         selectQuery.addSortColumn(new SortColumn(Column.getColumn(tableName, "SERVER_NAME"), true));
         selectQuery.setCriteria(crit);
         DataObject dataObj = DBHandler.getPersistenceObject(new boolean[0]).get(selectQuery);
         Iterator it = dataObj.getRows(tableName);

         while (it.hasNext()) {
            Row r = (Row)it.next();
            String serverName = (String)r.get("DNS_HOST_NAME");
            list.add(serverName);
         }
      } catch (Exception var11) {
         LOGGER.log(Level.SEVERE, "Exception while getting LYNC DNS Names", (Throwable)var11);
      }

      return list;
   }

   public static boolean loadLyncDll(Properties dotNetRegValue) {
      boolean dllLoaded = false;

      try {
         Boolean hasDotNet4 = false;
         Boolean hasDotNet3 = false;

         for (String key : dotNetRegValue.keySet()) {
            if (key.contains("DotNet_4")) {
               hasDotNet4 = true;
            } else if (key.contains("DotNet_3") || key.contains("DotNet_2")) {
               hasDotNet3 = true;
            }
         }

         if (hasDotNet4) {
            System.loadLibrary("ManageEngineADSFrameworkLyncWin8");
            dllLoaded = true;
            LOGGER.log(Level.FINE, "ManagedWin8");
         } else {
            System.loadLibrary("ManageEngineADSFrameworkLync");
            dllLoaded = true;
            LOGGER.log(Level.FINE, "Managed");
         }
      } catch (UnsatisfiedLinkError var7) {
         LOGGER.log(Level.SEVERE, "Got UnsatisfiedLinkError", (Throwable)var7);
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, "Exception while loading LYNC Dll", (Throwable)var8);
      }

      return dllLoaded;
   }

   public static synchronized void updateDomainName(String domainId, String oldName, String newDomainName, String newDefaultNamingContext) throws DataAccessException {
      String oldNamingContext = getDomainDetails(oldName).getString("DEFAULT_NAMING_CONTEXT");
      Criteria criteria = new Criteria(Column.getColumn("ADSDomainConfiguration", "DOMAIN_ID"), domainId, 0);
      DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSDomainConfiguration", criteria);
      if (!dataObject.isEmpty()) {
         Row row = dataObject.getFirstRow("ADSDomainConfiguration");
         row.set("DOMAIN_NAME", newDomainName);
         dataObject.updateRow(row);
         CommonUtil.getPersistence(new boolean[0]).update(dataObject);
      }

      ADSyncUtil.updateDomainNameInADSyncTables(domainId, oldName, newDomainName);
      ADSyncUtil.updateBaseDN(domainId, oldNamingContext, newDefaultNamingContext);
      ADSyncUtil.clearDomainIdCache();
   }

   public static Long getDomainId(String domainName) {
      try {
         return getDomainDetails(domainName).optLong("DOMAIN_ID");
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception while getting Domain ID", (Throwable)var2);
         return null;
      }
   }
}
