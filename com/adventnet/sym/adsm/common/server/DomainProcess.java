package com.adventnet.sym.adsm.common.server;

import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Properties;

public class DomainProcess {
   private static DomainProcess instance = null;
   private Hashtable hash = null;

   public static DomainProcess getInstance() {
      if (instance == null) {
         synchronized (DomainProcess.class) {
            if (instance == null) {
               instance = new DomainProcess();
            }
         }
      }

      return instance;
   }

   public DomainProcess() {
      this.hash = new Hashtable();
   }

   public boolean isAnyDomainUpdateInProgress() {
      try {
         Hashtable domains = DomainHandler.getConfiguredDomains();
         Enumeration enumer = domains.keys();

         while (enumer.hasMoreElements()) {
            String distinName = (String)enumer.nextElement();
            Properties p = (Properties)domains.get(distinName);
            String domainName = p.getProperty("DOMAIN_NAME");
            ProcessObject process = null;
            if (this.hash.get(domainName) != null) {
               process = (ProcessObject)this.hash.get(domainName);
               ArrayList currentActions = process.getCurrentActions();
               if (currentActions.contains("scheduleUpdate") || currentActions.contains("update") || currentActions.contains("add")) {
                  return true;
               }
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return false;
   }

   public void set(String key, String domainName, String action) throws Exception {
      ProcessObject process = null;
      if (this.hash.get(domainName) == null) {
         process = new ProcessObject(domainName);
      } else {
         process = (ProcessObject)this.hash.get(domainName);
      }

      ArrayList currentActions = process.getCurrentActions();
      System.out.println(" List of current actions in domain process for the domain " + domainName + " is : " + currentActions);
      if (currentActions.size() > 0) {
         throw new ADSSPException("adssp.exception.java.domainp_update_domain");
      } else {
         process.set(key, action);
         this.hash.put(domainName, process);
      }
   }

   public void finished(String key, String domainName) {
      ProcessObject process = (ProcessObject)this.hash.get(domainName);
      process.finished(key);
   }

   public boolean process(String key, String domainName, Long loginId, String action, Hashtable props) throws Exception {
      ProcessObject process = null;
      if (this.hash.get(domainName) == null) {
         process = new ProcessObject(domainName);
      } else {
         process = (ProcessObject)this.hash.get(domainName);
      }

      this.hash.put(domainName, process);
      ArrayList currentActions = process.getCurrentActions();
      System.out.println(" List of current actions in domain process for the domain " + domainName + " is : " + currentActions);
      if (currentActions.contains("add")) {
         throw new ADSSPException("adssp.exception.java.domainp_update_domain");
      } else if (currentActions.contains("update")) {
         throw new ADSSPException("adssp.exception.java.domainp_update_domain");
      } else if (currentActions.contains("delete")) {
         throw new ADSSPException("adssp.exception.java.domainp_delete_domain");
      } else if (currentActions.contains("scheduleUpdate")) {
         throw new ADSSPException("adssp.exception.java.domainp_update_domain");
      } else {
         process.startProcess(key, loginId, action, props);
         return true;
      }
   }
}
