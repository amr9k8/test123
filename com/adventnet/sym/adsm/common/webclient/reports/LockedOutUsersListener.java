package com.adventnet.sym.adsm.common.webclient.reports;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import com.adventnet.sym.adsm.common.server.reports.ReportHandler;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LockedOutUsersListener extends AbstractListener {
   private static Logger reportLogger = Logger.getLogger("ReportLogger");

   @Override
   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener) throws Exception {
      Properties props = new Properties();
      this.doAction(domainName, loginId, distinguishedName, attributeList, listener, props);
      this.updateQueue();
   }

   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener, Properties filterProps) throws Exception {
      Properties prop = DomainHandler.getPolicies(domainName, loginId);
      String lckPolicy = prop.getProperty("lockoutDuration");
      if (lckPolicy == null) {
         try {
            prop = ADHandler.getAccountLockOutPolicy(domainName, loginId);
         } catch (NativeException var13) {
            var13.printStackTrace();
         } catch (Exception var14) {
            var14.printStackTrace();
         }

         lckPolicy = prop.getProperty("lockoutDuration");
      }

      long domLockDur = -1L;

      try {
         domLockDur = Long.parseLong(lckPolicy);
      } catch (Exception var12) {
         var12.printStackTrace();
         domLockDur = -1L;
      }

      if (domLockDur != -1L) {
         ArrayList psoList = DomainHandler.getPSObjects(domainName);
         ADHandler.getLockedOutAccounts(domainName, loginId, distinguishedName, attributeList, psoList, domLockDur, listener, filterProps);
      } else {
         reportLogger.log(Level.INFO, "Error in Getting Locked Out Accounts");
      }
   }

   @Override
   public void executeTask(ArrayList containerList, Hashtable dnDomainNameMap, Hashtable inputs) {
      try {
         Properties searchFilters = new Properties();

         try {
            if (inputs != null) {
               Enumeration e = inputs.keys();

               while (e.hasMoreElements()) {
                  String key = (String)e.nextElement();
                  Object value = inputs.get(key);
                  if (key.equalsIgnoreCase("searchFilters")) {
                     searchFilters = (Properties)value;
                  }
               }
            }
         } catch (Exception var9) {
            var9.printStackTrace();
         }

         this.errorMessage = null;
         reportLogger.log(Level.INFO, "Execute Task Started ");
         this.isCompleted = false;
         Hashtable reportProps = new Hashtable();
         reportProps.put("REPORT_ID", this.reportId);
         reportProps.put("LOGIN_ID", this.loginId);
         reportProps.put("DOMAIN_NAME", dnDomainNameMap.get(containerList.get(0)));
         reportProps.put("DESCRIPTION", this.desc);
         reportProps.put("STATUS", new Long(0L));
         this.generationId = ReportHandler.addReportGenerationDetails(reportProps);
         LockedOutUsersListener.Action action = new LockedOutUsersListener.Action(
            1L, containerList, this.getAttributeList(), this, dnDomainNameMap, searchFilters
         );
         action.start();

         while (!this.isCompleted) {
            try {
               Thread.sleep(200L);
            } catch (Exception var8) {
               var8.printStackTrace();
            }
         }

         ReportHandler.updateReportGenerationDetails(this.generationId, 1, this.desc, this.loginId);
         reportLogger.log(Level.INFO, "Execute Task Completed");
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   public class Action extends Thread {
      private ArrayList containerList = null;
      private ArrayList attributeList = null;
      private NativeListener listener = null;
      private Hashtable dnDomainNameMap = null;
      private Long loginId = null;
      private Properties searchFilters = new Properties();

      public Action(Long loginId, ArrayList list, ArrayList attributeList, NativeListener li, Hashtable map, Properties searchFilters) {
         this.loginId = loginId;
         this.containerList = list;
         this.attributeList = attributeList;
         this.listener = li;
         this.dnDomainNameMap = map;
         this.searchFilters = searchFilters;
      }

      @Override
      public void run() {
         LockedOutUsersListener.this.guidList = new ArrayList();
         Hashtable tableProps = LockedOutUsersListener.this.getQueueProps();

         for (int i = 0; i < this.containerList.size(); i++) {
            try {
               List<String> filterValues = new ArrayList<>();
               String dn = (String)this.containerList.get(i);
               String attribute = "";
               if (this.searchFilters.containsKey(dn)) {
                  Properties filterProps = (Properties)this.searchFilters.get(dn);
                  attribute = dn;
                  dn = filterProps.getProperty("containerDN");
                  filterValues = (List<String>)filterProps.get("filterValues");
               } else {
                  filterValues.add("");
               }

               for (String value : filterValues) {
                  LockedOutUsersListener.this.domainName = (String)this.dnDomainNameMap.get(dn);
                  if (LockedOutUsersListener.this.reportId != null && LockedOutUsersListener.this.reportId == 1) {
                     Properties props = new Properties();
                     if (value != null && !value.equals("")) {
                        props.setProperty(attribute, value);
                        tableProps.put("resultHandling", "addOrUpdate");
                     }

                     LockedOutUsersListener.this.queue
                        .registerForUpdation(LockedOutUsersListener.this.baseTableName, LockedOutUsersListener.this.generationId, tableProps);
                     LockedOutUsersListener.this.doAction(LockedOutUsersListener.this.domainName, this.loginId, dn, this.attributeList, this.listener, props);
                     LockedOutUsersListener.this.updateQueue();
                  }
               }
            } catch (NativeException var9) {
               LockedOutUsersListener.this.errorMessage = var9.getExceptionMsg();
               break;
            } catch (Exception var10) {
               var10.printStackTrace();
               LockedOutUsersListener.this.errorMessage = var10.getMessage();
               break;
            }
         }

         LockedOutUsersListener.this.updatedCount = 0;
         LockedOutUsersListener.this.totalCount = 0;
         LockedOutUsersListener.this.completedAction();
      }
   }
}
