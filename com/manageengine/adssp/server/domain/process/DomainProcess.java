package com.manageengine.adssp.server.domain.process;

import com.adventnet.sym.adsm.common.server.ProcessObject;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import org.json.JSONObject;

public class DomainProcess {
   private static volatile DomainProcess instance = null;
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
         JSONObject domains = DomainHandler.getConfiguredDomains();
         Iterator itr = domains.keys();

         while (itr.hasNext()) {
            String distinName = (String)itr.next();
            JSONObject p = (JSONObject)domains.get(distinName);
            String domainName = (String)p.get("DOMAIN_NAME");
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
