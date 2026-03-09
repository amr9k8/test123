package com.adventnet.sym.adsm.common.server.reports;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.manageengine.adssp.server.util.OUUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class GinaReportUtil {
   private static Logger reportLogger = Logger.getLogger("ReportLogger");
   private static final String AGENT_TABLE = "AgentComputerDetails";

   public static int getNewInstallationCount(String searchPattern, String domainName, String defaultNamingContext) {
      int totalInstalledMachine = getInstalledComputerCount(searchPattern, domainName, defaultNamingContext);
      int totalErrorOccuredMachine = getErrorComputerCount(searchPattern, domainName, defaultNamingContext);
      int totalComputerCount = getAllComputerCount(searchPattern, domainName, defaultNamingContext);
      return totalComputerCount - totalInstalledMachine - totalErrorOccuredMachine;
   }

   public static ArrayList getNewInstallationList(String searchPattern, String domainName, int startIndex, int numOfObjects, String dNContext) {
      String tableName = CommonUtil.getDomainComputerTableName(domainName);
      ArrayList arrayList = new ArrayList();

      try {
         Table table = new Table(tableName);
         SelectQuery query = new SelectQueryImpl(table);
         Criteria criteria = new Criteria(new Column(tableName, "DN_STRING"), "*" + dNContext, 2);
         ArrayList installedlist = getInstalledMachineList(searchPattern, domainName, -1, -1, dNContext);
         ArrayList errorlist = getErrorMachineList(searchPattern, domainName, -1, -1, dNContext);
         String[] totalArray = new String[installedlist.size() + errorlist.size()];
         int totcount = -1;

         for (int i = 0; i < installedlist.size(); i++) {
            Properties sids = (Properties)installedlist.get(i);
            totalArray[++totcount] = sids.getProperty("NAME");
         }

         String[] errorarray = new String[errorlist.size()];

         for (int i = 0; i < errorlist.size(); i++) {
            Properties sids = (Properties)errorlist.get(i);
            totalArray[++totcount] = sids.getProperty("NAME");
         }

         criteria = criteria.and(new Criteria(new Column(tableName, "NAME"), totalArray, 9));
         if (searchPattern != null) {
            criteria = criteria.and(new Criteria(new Column(tableName, "NAME"), "*" + searchPattern, 2, false));
         }

         query.addSelectColumn(new Column(null, "*"));
         query.addSortColumn(new SortColumn(new Column(tableName, "NAME"), true));
         if (startIndex != -1) {
            query.setRange(new Range(startIndex, numOfObjects));
         }

         if (numOfObjects != -1) {
            query.setRange(new Range(startIndex, numOfObjects));
         }

         query.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence().get(query);
         ReportAttributeHandler attributeHandler = ReportAttributeHandler.getInstance();
         Iterator iterator = dataObject.getRows(tableName);

         while (iterator.hasNext()) {
            Properties properties = new Properties();
            Row row = (Row)iterator.next();
            properties.setProperty("NAME", (String)row.get("NAME"));
            String dn = (String)row.get("DN_STRING");
            properties.setProperty("DISTINGUISHED_NAME", dn);
            properties.setProperty("FQDN", attributeHandler.getLocation(domainName, dn));
            properties.setProperty("GUID", (String)row.get("OBJECT_GUID"));
            if ((String)row.get("DNS_NAME") != null) {
               properties.setProperty("DNS_NAME", (String)row.get("DNS_NAME"));
            } else {
               properties.setProperty("DNS_NAME", "--");
            }

            arrayList.add(properties);
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      reportLogger.log(Level.INFO, "Total number of computers in " + domainName + " is " + arrayList.size());
      return arrayList;
   }

   public static ArrayList getInstalledMachineList(String searchPattern, String domainName, int startIndex, int numOfObjects, String defaultnamingcontext) {
      ArrayList arrayList = new ArrayList();

      try {
         Table table = new Table("AgentComputerDetails");
         SelectQuery query = new SelectQueryImpl(table);
         Criteria criteria = new Criteria(new Column("AgentComputerDetails", "COMPUTER_DN"), "*" + defaultnamingcontext, 2);
         Criteria crit = new Criteria(new Column("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_install_success", 0);
         crit = crit.or(new Criteria(new Column("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_reinstall_success", 0));
         criteria = criteria.and(crit);
         if (searchPattern != null) {
            criteria = criteria.and(new Criteria(new Column("AgentComputerDetails", "COMPUTER_NAME"), "*" + searchPattern, 2, false));
         }

         query.addSelectColumn(new Column(null, "*"));
         query.addSortColumn(new SortColumn(new Column("AgentComputerDetails", "COMPUTER_NAME"), true));
         if (startIndex != -1) {
            query.setRange(new Range(startIndex, numOfObjects));
         }

         if (numOfObjects != -1) {
            query.setRange(new Range(startIndex, numOfObjects));
         }

         query.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence().get(query);
         Iterator iterator = dataObject.getRows("AgentComputerDetails");

         while (iterator.hasNext()) {
            Properties properties = new Properties();
            Row row = (Row)iterator.next();
            properties.setProperty("NAME", (String)row.get("COMPUTER_NAME"));
            properties.setProperty("IPNAME", (String)row.get("COMPUTER_IP"));
            properties.setProperty("GUID", (String)row.get("OBJECT_GUID"));
            String dn = (String)row.get("COMPUTER_DN");
            properties.setProperty("DISTINGUISHED_NAME", dn);
            ReportAttributeHandler attributeHandler = ReportAttributeHandler.getInstance();
            properties.setProperty("FQDN", attributeHandler.getLocation(domainName, dn));
            properties.setProperty("INSTALL_STATUS", (String)row.get("INSTALL_STATUS"));
            if ((String)row.get("DNS_NAME") != null) {
               properties.setProperty("DNS_NAME", (String)row.get("DNS_NAME"));
            } else {
               properties.setProperty("DNS_NAME", "--");
            }

            arrayList.add(properties);
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      reportLogger.log(Level.INFO, "Total Installed computers in " + domainName + " are " + arrayList.size());
      return arrayList;
   }

   public static ArrayList getErrorMachineList(String searchPattern, String domainName, int startIndex, int numOfObjects, String defaultnamingcontext) {
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();
      ArrayList arrayList = new ArrayList();

      try {
         Table table = new Table("AgentComputerDetails");
         SelectQuery query = new SelectQueryImpl(table);
         Criteria criteria = new Criteria(new Column("AgentComputerDetails", "COMPUTER_DN"), "*" + defaultnamingcontext, 2);
         Criteria crit = new Criteria(
            new Column("AgentComputerDetails", "INSTALL_STATUS"),
            new String[]{"adssp_admin_gina_install_success", "adssp_admin_gina_reinstall_success", "licenserestrict"},
            9
         );
         criteria = criteria.and(crit);
         if (searchPattern != null) {
            criteria = criteria.and(new Criteria(new Column("AgentComputerDetails", "COMPUTER_NAME"), "*" + searchPattern, 2, false));
         }

         query.addSelectColumn(new Column(null, "*"));
         query.addSortColumn(new SortColumn(new Column("AgentComputerDetails", "COMPUTER_NAME"), true));
         if (startIndex != -1) {
            query.setRange(new Range(startIndex, numOfObjects));
         }

         if (numOfObjects != -1) {
            query.setRange(new Range(startIndex, numOfObjects));
         }

         query.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence().get(query);
         Iterator iterator = dataObject.getRows("AgentComputerDetails");

         while (iterator.hasNext()) {
            Properties properties = new Properties();
            Row row = (Row)iterator.next();
            properties.setProperty("NAME", (String)row.get("COMPUTER_NAME"));
            properties.setProperty("IPNAME", (String)row.get("COMPUTER_IP"));
            properties.setProperty("GUID", (String)row.get("OBJECT_GUID"));
            String dn = (String)row.get("COMPUTER_DN");
            properties.setProperty("DISTINGUISHED_NAME", dn);
            ReportAttributeHandler attributeHandler = ReportAttributeHandler.getInstance();
            properties.setProperty("FQDN", attributeHandler.getLocation(domainName, dn));
            properties.setProperty("REASON", rb.getString((String)row.get("INSTALL_STATUS")));
            properties.setProperty("TROUBLESHOOT", (String)row.get("INSTALL_STATUS"));
            if ((String)row.get("DNS_NAME") != null) {
               properties.setProperty("DNS_NAME", (String)row.get("DNS_NAME"));
            } else {
               properties.setProperty("DNS_NAME", "--");
            }

            arrayList.add(properties);
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      reportLogger.log(Level.INFO, "Total Error Installation computers in " + domainName + " are " + arrayList.size());
      return arrayList;
   }

   public static ArrayList getUpdateList(Long generationid) {
      String tablename = "AgentComputerReportResult";
      Table table = new Table(tablename);
      ArrayList arrayList = new ArrayList();
      Criteria criteria = new Criteria(new Column(tablename, "REPORT_GENERATION_ID"), generationid, 0);
      SelectQuery query = new SelectQueryImpl(table);
      query.addSelectColumn(new Column(null, "*"));
      query.setCriteria(criteria);

      try {
         DataObject dataObject = CommonUtil.getPersistence().get(query);
         Iterator iterator = dataObject.getRows(tablename);

         while (iterator.hasNext()) {
            Properties properties = new Properties();
            Row row = (Row)iterator.next();
            properties.setProperty("objectGUID", (String)row.get("OBJECT_GUID"));
            properties.setProperty("INSTALL_STATUS", (String)row.get("INSTALL_STATUS"));
            arrayList.add(properties);
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return arrayList;
   }

   public static ArrayList getOUListComputer(
      String searchPattern, String domainName, int startIndex, int numOfObjects, ArrayList selectedOUs, String defaultnamingcontext
   ) {
      String tableName = CommonUtil.getDomainComputerTableName(domainName);
      ArrayList arrayList = new ArrayList();
      new ArrayList();
      String inValues = "";
      int count = 0;
      selectedOUs = OUUtil.getParentOUs(selectedOUs);
      ArrayList installedlist = getInstalledMachineList(searchPattern, domainName, -1, -1, defaultnamingcontext);
      ArrayList errorlist = getErrorMachineList(searchPattern, domainName, -1, -1, defaultnamingcontext);
      String[] totalArray = new String[installedlist.size() + errorlist.size()];
      int totcount = -1;

      for (int i = 0; i < installedlist.size(); i++) {
         Properties sids = (Properties)installedlist.get(i);
         totalArray[++totcount] = sids.getProperty("NAME");
      }

      String[] errorarray = new String[errorlist.size()];

      for (int i = 0; i < errorlist.size(); i++) {
         Properties sids = (Properties)errorlist.get(i);
         totalArray[++totcount] = sids.getProperty("NAME");
      }

      for (int i = 0; i < selectedOUs.size(); i++) {
         inValues = "*" + (String)selectedOUs.get(i);

         try {
            Table table = new Table(tableName);
            SelectQuery query = new SelectQueryImpl(table);
            Criteria criteria = new Criteria(new Column(tableName, "DN_STRING"), inValues, 2);
            criteria = criteria.and(new Criteria(new Column(tableName, "NAME"), totalArray, 9));
            if (searchPattern != null) {
               criteria = criteria.and(new Criteria(new Column(tableName, "NAME"), "*" + searchPattern, 2, false));
            }

            query.addSelectColumn(new Column(null, "*"));
            query.addSortColumn(new SortColumn(new Column(tableName, "NAME"), true));
            if (startIndex != -1) {
               query.setRange(new Range(startIndex, numOfObjects));
            }

            if (numOfObjects != -1) {
               query.setRange(new Range(startIndex, numOfObjects));
            }

            query.setCriteria(criteria);
            DataObject dataObject = CommonUtil.getPersistence().get(query);
            if (count != -1) {
               Iterator iterator = dataObject.getRows(tableName);

               while (iterator.hasNext()) {
                  Properties properties = new Properties();
                  Row row = (Row)iterator.next();
                  properties.setProperty("NAME", (String)row.get("NAME"));
                  String dn = (String)row.get("DN_STRING");
                  properties.setProperty("DISTINGUISHED_NAME", dn);
                  ReportAttributeHandler attributeHandler = ReportAttributeHandler.getInstance();
                  properties.setProperty("FQDN", attributeHandler.getLocation(domainName, dn));
                  properties.setProperty("GUID", (String)row.get("OBJECT_GUID"));
                  if ((String)row.get("DNS_NAME") != null) {
                     properties.setProperty("DNS_NAME", (String)row.get("DNS_NAME"));
                  } else {
                     properties.setProperty("DNS_NAME", "--");
                  }

                  arrayList.add(properties);
               }
            }
         } catch (Exception var26) {
            var26.printStackTrace();
         }
      }

      reportLogger.log(Level.INFO, "Total number of computers(OUList) in " + domainName + " are " + arrayList.size());
      return arrayList;
   }

   public static int getAllComputerCount(String searchPattern, String domainName, String defaultnamingcontext) {
      String tableName = CommonUtil.getDomainComputerTableName(domainName);
      Criteria criteria = null;

      try {
         if (searchPattern != null) {
            criteria = new Criteria(new Column(tableName, "NAME"), "*" + searchPattern, 2, false);
         }

         DataObject dataObject = CommonUtil.getPersistence().get(tableName, criteria);
         return dataObject.size(tableName);
      } catch (Exception var6) {
         var6.printStackTrace();
         return 0;
      }
   }

   public static int getOUCount(String searchPattern, String domainName, ArrayList selectedOUs, String defaultnamingcontext) {
      String tableName = CommonUtil.getDomainComputerTableName(domainName);
      String inValues = "";
      int count = 0;
      selectedOUs = OUUtil.getParentOUs(selectedOUs);
      ArrayList installedlist = getInstalledMachineList(searchPattern, domainName, -1, -1, defaultnamingcontext);
      ArrayList errorlist = getErrorMachineList(searchPattern, domainName, -1, -1, defaultnamingcontext);
      String[] totalArray = new String[installedlist.size() + errorlist.size()];
      int totcount = -1;

      for (int i = 0; i < installedlist.size(); i++) {
         Properties sids = (Properties)installedlist.get(i);
         totalArray[++totcount] = sids.getProperty("NAME");
      }

      String[] errorarray = new String[errorlist.size()];

      for (int i = 0; i < errorlist.size(); i++) {
         Properties sids = (Properties)errorlist.get(i);
         totalArray[++totcount] = sids.getProperty("NAME");
      }

      for (int i = 0; i < selectedOUs.size(); i++) {
         inValues = "*" + (String)selectedOUs.get(i);

         try {
            Criteria criteria = new Criteria(new Column(tableName, "DN_STRING"), inValues, 2);
            criteria = criteria.and(new Criteria(new Column(tableName, "NAME"), totalArray, 9));
            if (searchPattern != null) {
               criteria = criteria.and(new Criteria(new Column(tableName, "NAME"), "*" + searchPattern, 2, false));
            }

            DataObject dataObject = CommonUtil.getPersistence().get(tableName, criteria);
            if (dataObject.size(tableName) != -1) {
               count += dataObject.size(tableName);
            }
         } catch (Exception var15) {
            var15.printStackTrace();
         }
      }

      reportLogger.log(Level.INFO, "Total number of OUs in " + domainName + " is " + count);
      return count;
   }

   public static int getInstalledComputerCount(String searchPattern, String domainName, String defaultNamingContext) {
      try {
         Criteria criteria = new Criteria(new Column("AgentComputerDetails", "COMPUTER_DN"), "*" + defaultNamingContext, 2);
         Criteria crit = new Criteria(new Column("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_install_success", 0);
         crit = crit.or(new Criteria(new Column("AgentComputerDetails", "INSTALL_STATUS"), "adssp_admin_gina_reinstall_success", 0));
         criteria = criteria.and(crit);
         if (searchPattern != null) {
            criteria = criteria.and(new Criteria(new Column("AgentComputerDetails", "COMPUTER_NAME"), "*" + searchPattern, 2, false));
         }

         DataObject dataObject = CommonUtil.getPersistence().get("AgentComputerDetails", criteria);
         int count = dataObject.size("AgentComputerDetails");
         if (count != -1) {
            return count;
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return 0;
   }

   public static int getErrorComputerCount(String searchPattern, String domainName, String defaultNamingContext) {
      try {
         Criteria criteria = new Criteria(new Column("AgentComputerDetails", "COMPUTER_DN"), "*" + defaultNamingContext, 2);
         Criteria crit = new Criteria(
            new Column("AgentComputerDetails", "INSTALL_STATUS"),
            new String[]{"adssp_admin_gina_install_success", "adssp_admin_gina_reinstall_success", "licenserestrict"},
            9
         );
         criteria = criteria.and(crit);
         if (searchPattern != null) {
            criteria = criteria.and(new Criteria(new Column("AgentComputerDetails", "COMPUTER_NAME"), "*" + searchPattern, 2, false));
         }

         DataObject dataObject = CommonUtil.getPersistence().get("AgentComputerDetails", criteria);
         int count = dataObject.size("AgentComputerDetails");
         if (count != -1) {
            return count;
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return 0;
   }
}
