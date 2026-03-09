package com.adventnet.sym.adsm.common.server.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.util.OUUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class GinaReportUtil {
   private static Logger reportLogger = Logger.getLogger(GinaReportUtil.class.getName());
   public static final String AGENT_TABLE = "AgentComputerDetails";
   public static final Long MAC_OS_TYPE = 3L;
   public static final Long LINUX_OS_TYPE = 4L;
   public static final String MAC_OS_X = "Mac OS X";
   public static final String[] LINUX_DISTROS = new String[]{"Ubuntu", "CentOS", "Fedora"};

   public static int getNewInstallationCount(String domainName, Properties filter) {
      String tableName = CommonUtil.getDomainComputerTableName(domainName);
      SelectQuery selQuery = new SelectQueryImpl(Table.getTable(tableName));
      selQuery.addSelectColumn(Column.getColumn(null, "*"));
      DataObject dataObject = null;

      try {
         Criteria c = new Criteria(Column.getColumn("AgentComputerDetails", "OBJECT_GUID"), null, 0);
         if (filter != null && !filter.isEmpty()) {
            c = c.and(getSearchCriteria(filter, tableName));
         }

         selQuery.setCriteria(c);
         Join join = new Join(tableName, "AgentComputerDetails", new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         selQuery.addJoin(join);
         dataObject = CommonUtil.getPersistenceLite().get(selQuery);
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      reportLogger.log(Level.INFO, " Size : " + dataObject.size(tableName));
      return dataObject.size(tableName);
   }

   private static void appendSelectColumn(SelectQuery selQuery, String tableName) {
      selQuery.addSelectColumn(Column.getColumn(tableName, "OBJECT_GUID"));
      selQuery.addSelectColumn(Column.getColumn(tableName, "NAME"));
      selQuery.addSelectColumn(Column.getColumn(tableName, "DN_STRING"));
      selQuery.addSelectColumn(Column.getColumn(tableName, "DNS_NAME"));
      selQuery.addSelectColumn(Column.getColumn(tableName, "OS"));
      selQuery.addSelectColumn(Column.getColumn(tableName, "OS_VERSION"));
      selQuery.addSelectColumn(Column.getColumn(tableName, "LOCATION"));
   }

   public static ArrayList getNewInstallationList(Properties filter, String domainName, int startIndex, int numOfObjects, String dNContext) {
      String tableName = CommonUtil.getDomainComputerTableName(domainName);
      ArrayList arrayList = new ArrayList();

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable(tableName));
         appendSelectColumn(selQuery, tableName);
         Criteria c = new Criteria(Column.getColumn("AgentComputerDetails", "OBJECT_GUID"), null, 0, false);
         if (filter != null && !filter.isEmpty()) {
            c = c.and(getSearchCriteria(filter, tableName));
         }

         selQuery.setCriteria(c);
         Join join = new Join(tableName, "AgentComputerDetails", new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         selQuery.addJoin(join);
         if (startIndex != -1 || numOfObjects != -1) {
            selQuery.setRange(new Range(startIndex, numOfObjects));
         }

         filter.put("DEFAULT_SORT_COLUMN", "NAME");
         selQuery.addSortColumns(getSortColumns(filter, tableName));
         DataObject dataObject = CommonUtil.getPersistenceLite().get(selQuery);
         reportLogger.log(Level.INFO, " Size : " + dataObject.size(tableName));
         Iterator iterator = dataObject.getRows(tableName);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String dn = (String)row.get("DN_STRING");
            String fqdn = (String)row.get("LOCATION");
            if (fqdn == null) {
               fqdn = "--";
            }

            String dnsName = (String)row.get("DNS_NAME");
            if (dnsName == null) {
               dnsName = "--";
            }

            Properties properties = new Properties();
            properties.setProperty("NAME", (String)row.get("NAME"));
            properties.setProperty("GUID", (String)row.get("OBJECT_GUID"));
            properties.setProperty("DISTINGUISHED_NAME", dn);
            properties.setProperty("FQDN", fqdn);
            properties.setProperty("DNS_NAME", dnsName);
            properties.setProperty("OS", row.get("OS") != null ? (String)row.get("OS") : "--");
            if (row.get("OS_VERSION") != null) {
               String osVersion = (String)row.get("OS_VERSION");
               properties.setProperty("OS_VERSION", osVersion);
               String os = properties.getProperty("OS");
               if (("Mac OS X".equals(os) || isLinuxDistro(os)) && !"".equals(osVersion)) {
                  os = os + " - " + osVersion;
                  properties.setProperty("OS", os);
               }
            }

            arrayList.add(properties);
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      }

      return arrayList;
   }

   public static int getInstalledComputerCount(Properties filter, String domainName, String defaultNamingContext) {
      try {
         String tableName = CommonUtil.getDomainComputerTableName(domainName);
         Table table = Table.getTable("AgentComputerDetails");
         SelectQuery query = new SelectQueryImpl(table);
         Join join = new Join("AgentComputerDetails", tableName, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         Criteria criteria = getInstalledCriteria();
         if (filter != null && !filter.isEmpty()) {
            criteria = criteria.and(getSearchCriteria(filter, tableName));
         }

         query.setCriteria(criteria);
         query.addJoin(join);
         query.addSelectColumn(Column.getColumn(null, "*"));
         DataObject dataObject = CommonUtil.getPersistenceLite().get(query);
         int count = dataObject.size("AgentComputerDetails");
         if (count != -1) {
            return count;
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return 0;
   }

   public static Criteria getSearchCriteria(Properties filter, String tableName) {
      Criteria c = null;
      if (filter.containsKey("searchPattern")) {
         c = new Criteria(Column.getColumn(tableName, "NAME"), '*' + QueryUtil.mickeyCriteriaEscape(filter.getProperty("searchPattern")) + '*', 2, false);
      }

      if (filter.containsKey("os") && !filter.getProperty("os").equals("")) {
         String osIDStr = filter.getProperty("os");
         Long osID = Long.parseLong(osIDStr);
         Long typeID = getOSTypeID(osID);
         String colName = MAC_OS_TYPE.equals(typeID) ? "OS_VERSION" : "OS";
         String searchStr = getOSName(osID);
         if (c != null) {
            c = c.and(new Criteria(Column.getColumn(tableName, colName), '*' + searchStr + '*', 2, false));
         } else {
            c = new Criteria(Column.getColumn(tableName, colName), '*' + searchStr + '*', 2, false);
         }
      }

      return c;
   }

   private static Criteria getInstalledCriteria() {
      Criteria criteria = new Criteria(Column.getColumn("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_install_success", 0, false);
      return criteria.or(new Criteria(Column.getColumn("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_reinstall_success", 0, false));
   }

   private static Criteria getErrorMachineCrit() {
      Criteria criteria = new Criteria(Column.getColumn("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_install_success", 1, false);
      return criteria.and(new Criteria(Column.getColumn("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_reinstall_success", 1, false));
   }

   private static void appendAgentColumn(SelectQuery query) {
      query.addSelectColumn(Column.getColumn("AgentComputerDetails", "COMPUTER_IP"));
      query.addSelectColumn(Column.getColumn("AgentComputerDetails", "OBJECT_GUID", "GUID"));
      query.addSelectColumn(Column.getColumn("AgentComputerDetails", "INSTALL_STATUS"));
      query.addSelectColumn(Column.getColumn("AgentComputerDetails", "AGENT_VERSION"));
   }

   public static ArrayList getInstalledMachineList(Properties filter, String domainName, int startIndex, int numOfObjects, String defaultnamingcontext) {
      ArrayList arrayList = new ArrayList();

      try {
         String tableName = CommonUtil.getDomainComputerTableName(domainName);
         Join join = new Join("AgentComputerDetails", tableName, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         Table table = Table.getTable("AgentComputerDetails");
         SelectQuery query = new SelectQueryImpl(table);
         Criteria criteria = getInstalledCriteria();
         if (filter != null && !filter.isEmpty()) {
            criteria = criteria.and(getSearchCriteria(filter, tableName));
         }

         query.setCriteria(criteria);
         appendAgentColumn(query);
         appendSelectColumn(query, tableName);
         query.addJoin(join);
         filter.put("DEFAULT_SORT_COLUMN", "NAME");
         query.addSortColumns(getSortColumns(filter, tableName));
         if (startIndex != -1 || numOfObjects != -1) {
            query.setRange(new Range(startIndex, numOfObjects));
         }

         DataObject dataObject = CommonUtil.getPersistenceLite().get(query);
         Iterator iterator = dataObject.getRows("AgentComputerDetails");

         while (iterator.hasNext()) {
            Properties properties = new Properties();
            Row row = (Row)iterator.next();
            int x = 0;
            properties.setProperty("IPNAME", (String)row.get("COMPUTER_IP"));
            properties.setProperty("GUID", (String)row.get("OBJECT_GUID"));
            properties.setProperty("INSTALL_STATUS", (String)row.get("INSTALL_STATUS"));
            properties.setProperty("AGENT_VERSION", (String)row.get("AGENT_VERSION"));
            Row name = dataObject.getRow(tableName, new Criteria(Column.getColumn(tableName, "OBJECT_GUID"), (String)row.get("OBJECT_GUID"), 0, false));
            properties.setProperty("NAME", (String)name.get("NAME"));
            properties.setProperty("DISTINGUISHED_NAME", (String)name.get("DN_STRING"));
            String fqdn = (String)name.get("LOCATION");
            if (fqdn == null) {
               fqdn = "--";
            }

            properties.setProperty("FQDN", fqdn);
            String dnsName = (String)name.get("DNS_NAME");
            if (dnsName == null) {
               dnsName = "--";
            }

            properties.setProperty("DNS_NAME", dnsName);
            properties.setProperty("OS", name.get("OS") != null ? (String)name.get("OS") : "--");
            if (name.get("OS_VERSION") != null) {
               String osVersion = (String)name.get("OS_VERSION");
               properties.setProperty("OS_VERSION", osVersion);
               String os = properties.getProperty("OS");
               if (("Mac OS X".equals(os) || isLinuxDistro(os)) && !"".equals(osVersion)) {
                  os = os + " - " + osVersion;
                  properties.setProperty("OS", os);
               }
            }

            arrayList.add(properties);
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      reportLogger.log(Level.INFO, "Total Installed computers in " + domainName + " are " + arrayList.size());
      return arrayList;
   }

   public static int getErrorComputerCount(Properties filter, String domainName, String defaultNamingContext) {
      try {
         String tableName = CommonUtil.getDomainComputerTableName(domainName);
         Table table = Table.getTable("AgentComputerDetails");
         SelectQuery query = new SelectQueryImpl(table);
         Join join = new Join("AgentComputerDetails", tableName, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         Criteria criteria = getErrorMachineCrit();
         if (filter != null && !filter.isEmpty()) {
            criteria = criteria.and(getSearchCriteria(filter, tableName));
         }

         query.setCriteria(criteria);
         query.addJoin(join);
         query.addSelectColumn(Column.getColumn(null, "*"));
         DataObject dataObject = CommonUtil.getPersistenceLite().get(query);
         int count = dataObject.size("AgentComputerDetails");
         if (count != -1) {
            return count;
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return 0;
   }

   public static ArrayList getErrorMachineList(Properties filter, String domainName, int startIndex, int numOfObjects, String defaultnamingcontext) {
      ArrayList arrayList = new ArrayList();

      try {
         String tableName = CommonUtil.getDomainComputerTableName(domainName);
         Join join = new Join("AgentComputerDetails", tableName, new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 2);
         Table table = Table.getTable("AgentComputerDetails");
         SelectQuery query = new SelectQueryImpl(table);
         Criteria criteria = getErrorMachineCrit();
         if (filter != null && !filter.isEmpty()) {
            criteria = criteria.and(getSearchCriteria(filter, tableName));
         }

         appendAgentColumn(query);
         appendSelectColumn(query, tableName);
         query.setCriteria(criteria);
         query.addJoin(join);
         filter.put("DEFAULT_SORT_COLUMN", "NAME");
         query.addSortColumns(getSortColumns(filter, tableName));
         if (startIndex != -1 || numOfObjects != -1) {
            query.setRange(new Range(startIndex, numOfObjects));
         }

         DataObject dataObject = CommonUtil.getPersistenceLite().get(query);
         Iterator iterator = dataObject.getRows("AgentComputerDetails");

         while (iterator.hasNext()) {
            Properties properties = new Properties();
            Row row = (Row)iterator.next();
            properties.setProperty("IPNAME", (String)row.get("COMPUTER_IP"));
            properties.setProperty("GUID", (String)row.get("OBJECT_GUID"));
            properties.setProperty("REASON", (String)row.get("INSTALL_STATUS"));
            properties.setProperty("TROUBLESHOOT", (String)row.get("INSTALL_STATUS"));
            Row name = dataObject.getRow(tableName, new Criteria(Column.getColumn(tableName, "OBJECT_GUID"), (String)row.get("OBJECT_GUID"), 0, false));
            properties.setProperty("NAME", (String)name.get("NAME"));
            properties.setProperty("DISTINGUISHED_NAME", (String)name.get("DN_STRING"));
            String fqdn = (String)name.get("LOCATION");
            if (fqdn == null) {
               fqdn = "--";
            }

            properties.setProperty("FQDN", fqdn);
            properties.setProperty("OS", name.get("OS") != null ? (String)name.get("OS") : "--");
            if (name.get("OS_VERSION") != null) {
               String osVersion = (String)name.get("OS_VERSION");
               properties.setProperty("OS_VERSION", osVersion);
               String os = properties.getProperty("OS");
               if (("Mac OS X".equals(os) || isLinuxDistro(os)) && !"".equals(osVersion)) {
                  os = os + " - " + osVersion;
                  properties.setProperty("OS", os);
               }
            }

            String dnsName = (String)name.get("DNS_NAME");
            if (dnsName == null) {
               dnsName = "--";
            }

            properties.setProperty("DNS_NAME", dnsName);
            arrayList.add(properties);
         }
      } catch (Exception var19) {
         var19.printStackTrace();
      }

      reportLogger.log(Level.INFO, "Total Error Installation computers in " + domainName + " are " + arrayList.size());
      return arrayList;
   }

   public static Hashtable getUpdateList(Long generationid) {
      Hashtable ginaInstallStatus = new Hashtable();
      String tableName = "AgentAuditActionResult";
      Criteria criteria = new Criteria(Column.getColumn(tableName, "AGENT_ACTION_ID"), generationid, 0, false);
      SelectQuery query = new SelectQueryImpl(Table.getTable(tableName));
      query.addSelectColumn(Column.getColumn(tableName, "OBJECT_GUID"));
      query.addSelectColumn(Column.getColumn(tableName, "STATUS"));
      query.addSelectColumn(Column.getColumn(tableName, "AGENT_ACTION_ID"));
      query.setCriteria(criteria);

      try {
         DataObject dataObject = CommonUtil.getPersistenceLite().get(query);
         Iterator iterator = dataObject.getRows(tableName);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            ginaInstallStatus.put((String)row.get("OBJECT_GUID"), (String)row.get("STATUS"));
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return ginaInstallStatus;
   }

   private static Criteria getOUCriteria(String tableName, ArrayList selectedOUs) {
      Criteria ouCrit = null;

      for (int i = 0; i < selectedOUs.size(); i++) {
         Criteria crit = new Criteria(Column.getColumn(tableName, "DN_STRING"), "*" + QueryUtil.mickeyCriteriaEscape((String)selectedOUs.get(i)), 2);
         ouCrit = i == 0 ? crit : ouCrit.or(crit);
      }

      return ouCrit;
   }

   public static int getOUComputerCount(Properties filter, String domainName, ArrayList selectedOUs, String defaultnamingcontext) {
      String tableName = CommonUtil.getDomainComputerTableName(domainName);
      DataObject dataObject = null;

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable(tableName));
         selQuery.addSelectColumn(Column.getColumn(null, "*"));
         Criteria c = new Criteria(Column.getColumn("AgentComputerDetails", "OBJECT_GUID"), null, 0, false);
         if (filter != null && !filter.isEmpty()) {
            c = c.and(getSearchCriteria(filter, tableName));
         }

         selectedOUs = OUUtil.getParentOUs(selectedOUs);
         Criteria ouCrit = selectedOUs.isEmpty() ? null : getOUCriteria(tableName, selectedOUs);
         if (ouCrit != null) {
            c = c.and(ouCrit);
         }

         selQuery.setCriteria(c);
         selQuery.addSortColumns(getSortColumns(filter, tableName));
         Join join = new Join(tableName, "AgentComputerDetails", new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         selQuery.addJoin(join);
         dataObject = CommonUtil.getPersistenceLite().get(selQuery);
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      int count = dataObject.size(tableName);
      reportLogger.log(Level.INFO, "Total number of OUs in " + domainName + " is " + count);
      return count;
   }

   public static ArrayList getOUListComputer(
      Properties filter, String domainName, int startIndex, int numOfObjects, ArrayList selectedOUs, String defaultnamingcontext
   ) {
      String tableName = CommonUtil.getDomainComputerTableName(domainName);
      SelectQuery selQuery = new SelectQueryImpl(Table.getTable(tableName));
      appendSelectColumn(selQuery, tableName);
      ArrayList arrayList = new ArrayList();

      try {
         Criteria c = new Criteria(Column.getColumn("AgentComputerDetails", "OBJECT_GUID"), null, 0, false);
         if (filter != null && !filter.isEmpty()) {
            c = c.and(getSearchCriteria(filter, tableName));
         }

         selectedOUs = OUUtil.getParentOUs(selectedOUs);
         Criteria ouCrit = selectedOUs.isEmpty() ? null : getOUCriteria(tableName, selectedOUs);
         if (ouCrit != null) {
            c = c.and(ouCrit);
         }

         selQuery.setCriteria(c);
         if (startIndex != -1 || numOfObjects != -1) {
            selQuery.setRange(new Range(startIndex, numOfObjects));
         }

         selQuery.addSortColumns(getSortColumns(filter, tableName));
         Join join = new Join(tableName, "AgentComputerDetails", new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1);
         selQuery.addJoin(join);
         DataObject dataObject = CommonUtil.getPersistenceLite().get(selQuery);
         reportLogger.log(Level.INFO, " OU Computer List Size : " + dataObject.size(tableName));
         Iterator iterator = dataObject.getRows(tableName);

         while (iterator.hasNext()) {
            Row row = (Row)iterator.next();
            String dn = (String)row.get("DN_STRING");
            String fqdn = (String)row.get("LOCATION");
            if (fqdn == null) {
               fqdn = "--";
            }

            String dnsName = (String)row.get("DNS_NAME");
            if (dnsName == null) {
               dnsName = "--";
            }

            Properties properties = new Properties();
            properties.setProperty("NAME", (String)row.get("NAME"));
            properties.setProperty("GUID", (String)row.get("OBJECT_GUID"));
            properties.setProperty("DISTINGUISHED_NAME", dn);
            properties.setProperty("FQDN", fqdn);
            properties.setProperty("DNS_NAME", dnsName);
            properties.setProperty("OS", row.get("OS") != null ? (String)row.get("OS") : "--");
            if (row.get("OS_VERSION") != null) {
               String osVersion = (String)row.get("OS_VERSION");
               properties.setProperty("OS_VERSION", osVersion);
               String os = properties.getProperty("OS");
               if (("Mac OS X".equals(os) || isLinuxDistro(os)) && !"".equals(osVersion)) {
                  os = os + " - " + osVersion;
                  properties.setProperty("OS", os);
               }
            }

            arrayList.add(properties);
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      return arrayList;
   }

   public static int getTotalSuccessInstallCount() {
      try {
         Criteria crit = new Criteria(Column.getColumn("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_install_success", 0, false);
         crit = crit.or(new Criteria(Column.getColumn("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_reinstall_success", 0, false));
         DataObject dataObject = CommonUtil.getPersistenceLite().get("AgentComputerDetails", crit);
         int nCount = dataObject.size("AgentComputerDetails");
         reportLogger.log(Level.INFO, "Get Installed Computer count " + nCount);
         if (nCount == -1) {
            nCount = 0;
         }

         return nCount;
      } catch (Exception var3) {
         var3.printStackTrace();
         return 0;
      }
   }

   @Deprecated
   public static ArrayList<SortColumn> getSortColumns(Properties filter, String tableName) {
      return new ArrayList<>();
   }

   public static String getOSName(Long osTypeId, String osVersion) {
      String osName = "";

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPGinaOsList", "OS_TYPE_ID"), osTypeId, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("SSPGinaOsList", "OS_VERSION"), osVersion, 0, false));
         DataObject obj = CommonUtil.getCachedPersistence().get("SSPGinaOsList", crit);
         if (!obj.isEmpty()) {
            Row row = obj.getFirstRow("SSPGinaOsList");
            osName = (String)row.get("OS_NAME");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return osName;
   }

   public static Long getOSTypeID(Long osID) {
      Long osTypeID = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPGinaOsList", "OS_ID"), osID, 0, false);
         DataObject obj = CommonUtil.getCachedPersistence().get("SSPGinaOsList", crit);
         if (!obj.isEmpty()) {
            Row row = obj.getFirstRow("SSPGinaOsList");
            osTypeID = (Long)row.get("OS_TYPE_ID");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return osTypeID;
   }

   public static String getOSName(Long osID) {
      String osName = "";

      try {
         Criteria crit = new Criteria(Column.getColumn("SSPGinaOsList", "OS_ID"), osID, 0, false);
         DataObject obj = CommonUtil.getCachedPersistence().get("SSPGinaOsList", crit);
         if (!obj.isEmpty()) {
            Row row = obj.getFirstRow("SSPGinaOsList");
            osName = (String)row.get("OS_NAME");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return osName;
   }

   public static Boolean isLinuxDistro(String os) {
      if (os != null && !os.isEmpty()) {
         for (String distro : LINUX_DISTROS) {
            if (os.equalsIgnoreCase(distro)) {
               return true;
            }
         }
      }

      return false;
   }
}
