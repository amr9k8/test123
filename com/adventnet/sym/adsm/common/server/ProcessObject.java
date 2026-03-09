package com.adventnet.sym.adsm.common.server;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.admin.RestrictUsersHandler;
import com.adventnet.sym.adsm.common.server.reports.ReportAttributeHandler;
import com.adventnet.sym.adsm.common.server.taskengine.SchedulerConfiguration;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.manageengine.ads.fw.adsync.ADSyncHandler;
import com.manageengine.adssp.server.reports.ReportHandler;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ProcessObject {
   private String domainName = null;
   private Hashtable hash = null;
   private static long dayInMilliSec = 86400000L;
   private static Logger logger = Logger.getLogger(ProcessObject.class.getName());

   public ProcessObject(String str) {
      this.domainName = str;
      this.hash = new Hashtable();
   }

   public ArrayList getCurrentActions() {
      ArrayList list = new ArrayList();
      logger.log(Level.INFO, " Properties in the Process Object for the domain " + this.domainName + " is : " + this.hash);
      Enumeration e = this.hash.keys();

      while (e.hasMoreElements()) {
         String key = (String)e.nextElement();
         Hashtable stat = (Hashtable)this.hash.get(key);
         String action = (String)stat.get("action");
         String isCompleted = (String)stat.get("isCompleted");
         if (isCompleted.equalsIgnoreCase("false")) {
            list.add(action);
         } else if (isCompleted.equalsIgnoreCase("true")) {
            Long currentTimeMillis = new Long(System.currentTimeMillis());
            Long keyTimeMillis = new Long(key);
            if (currentTimeMillis - keyTimeMillis > dayInMilliSec) {
               this.hash.remove(key);
            }
         }
      }

      return list;
   }

   public void set(String key, String action) {
      Hashtable status = new Hashtable();
      status.put("action", action);
      status.put("isCompleted", "false");
      this.hash.put(key, status);
   }

   public void finished(String key) {
      Hashtable stat = (Hashtable)this.hash.get(key);
      stat.put("isCompleted", "true");
   }

   public void startProcess(String key, Long loginId, String action, Hashtable props) {
      Hashtable status = new Hashtable();
      status.put("action", action);
      status.put("isCompleted", "false");
      this.hash.put(key, status);
      new ProcessObject.Action(key, action, loginId, props);
   }

   public void addDomainData(String domainName, Long loginId) {
      ReportAttributeHandler.getInstance().resetValues();
      com.manageengine.adssp.server.reports.ReportAttributeHandler.getInstance().resetValues();

      try {
         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, loginId);
         domainDetails.put("NEED_DN", "true");
         ADSyncHandler.synchronizeData(domainDetails);
         ADSyncHandler.synchronizeData(domainDetails, new String[]{"custom_user"}, true, true, null, 1);
      } catch (ADSSPException var6) {
         var6.printStackTrace();
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      try {
         DomainAction.addPolicies(domainName, loginId);
      } catch (ADSSPException var4) {
         var4.printStackTrace();
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      if (RestrictUsersHandler.isUnrestrictSchedulerEnabled(domainName)) {
         RestrictUsersHandler.unRestrict(domainName);
      }

      PolicyHandler.UpdatePolicyCriteriaOUGroups(domainName, "GROUP");
      ReportHandler.executeDomainReports(domainName, 1L);
   }

   public void scheduleUpdate(String domainName, Long loginId, Hashtable props) {
      String cumMsg = "";
      ArrayList errorList = new ArrayList();

      try {
         if (ADHandler.checkServerStatus(domainName, loginId)) {
            try {
               Properties domainDetails = DomainHandler.getConfiguredValues(domainName, loginId);
               domainDetails.put("NEED_DN", "true");
               String dN = domainDetails.getProperty("DEFAULT_NAMING_CONTEXT");
               ADSyncHandler.synchronizeData(domainDetails);
               Hashtable adSyncRes = DomainAction.getADSyncResults("user", dN);
               if (((String)adSyncRes.get("LAST_METHOD_USED")).equalsIgnoreCase("COOKIE")) {
                  ADSyncHandler.synchronizeData(domainDetails, new String[]{"custom_user"}, true, false, null, 1);
               } else {
                  DomainAction.updateADSyncResults(adSyncRes, dN, "custom_user");
               }

               if (RestrictUsersHandler.isUnrestrictSchedulerEnabled(domainName)) {
                  RestrictUsersHandler.unRestrict(domainName);
               }

               PolicyHandler.UpdatePolicyCriteriaOUGroups(domainName, "OU");
               PolicyHandler.UpdatePolicyCriteriaOUGroups(domainName, "GROUP");
            } catch (ADSSPException var11) {
               errorList.add(var11.getMultipleException());
               var11.printStackTrace();
            } catch (Exception var12) {
               var12.printStackTrace();
            }

            try {
               DomainAction.addPolicies(domainName, loginId);
            } catch (ADSSPException var9) {
               errorList.add(var9.getMultipleException());
               var9.printStackTrace();
            } catch (Exception var10) {
               var10.printStackTrace();
            }
         }
      } catch (NativeException var14) {
         NativeException ne = var14;

         try {
            Hashtable hash = new Hashtable();
            hash.put("adssp.common.text.domain", ne);
            throw new ADSSPException(hash);
         } catch (ADSSPException var13) {
            errorList.add(var13.getMultipleException());
            var13.printStackTrace();
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      if (!errorList.isEmpty()) {
         cumMsg = StrUtil.getJSONString(errorList);
      } else {
         cumMsg = "adssp.admin.schedulelist.column.status_msg_success";
      }

      SchedulerConfiguration.updateScheduleStatus(domainName, (Long)props.get("SCHEDULE_ID"), cumMsg);
   }

   public void updateDomainData(String domainName, Long loginId, Hashtable props) {
      try {
         boolean isFullSync = true;
         String message = "Success";
         String tableDCName = DomainHandler.tableDCName;

         try {
            if (ADHandler.checkServerStatus(domainName, loginId)) {
               ArrayList updates = (ArrayList)props.get("actionList");
               Column column = null;
               Criteria criteria = null;

               for (int i = 0; i < updates.size(); i++) {
                  String update = (String)updates.get(i);
                  if (update.equalsIgnoreCase("Exchange")) {
                     try {
                        DomainAction.addPolicies(domainName, loginId);
                     } catch (ADSSPException var18) {
                        var18.printStackTrace();
                     } catch (Exception var19) {
                        var19.printStackTrace();
                     }
                  } else if (update.equalsIgnoreCase("Group")) {
                     try {
                        DomainAction.addGroups(domainName, loginId, isFullSync);
                     } catch (Exception var17) {
                        var17.printStackTrace();
                     }
                  } else if (update.equalsIgnoreCase("OU")) {
                     try {
                        DomainAction.addOUs(domainName, loginId, isFullSync);
                     } catch (ADSSPException var15) {
                        var15.printStackTrace();
                     } catch (Exception var16) {
                        var16.printStackTrace();
                     }
                  } else if (update.equalsIgnoreCase("Others")) {
                     try {
                        DomainAction.addUsers(domainName, loginId, isFullSync);
                     } catch (Exception var14) {
                        var14.printStackTrace();
                     }
                  } else if (update.equalsIgnoreCase("Computers")) {
                     try {
                        DomainAction.addComputers(domainName, loginId, isFullSync);
                     } catch (Exception var13) {
                        var13.printStackTrace();
                     }
                  }
               }

               ReportHandler.executeDomainReports(domainName, 1L);
            }
         } catch (NativeException var21) {
            var21.printStackTrace();
         } catch (Exception var22) {
            var22.printStackTrace();
         }

         try {
            Criteria criteria = new Criteria(new Column(tableDCName, "DOMAIN_NAME"), domainName, 0);
            criteria = criteria.and(new Criteria(new Column(tableDCName, "PRIORITY_ID"), 1, 0));
            DataObject dataObject = CommonUtil.getPersistence().get(tableDCName, criteria);
            if (!dataObject.isEmpty()) {
               Iterator it = dataObject.getRows(tableDCName, criteria);

               while (it.hasNext()) {
                  Row r = (Row)it.next();
                  r.set("MESSAGE", message);
                  dataObject.updateRow(r);
               }

               CommonUtil.getPersistenceLite().update(dataObject);
            }
         } catch (Exception var20) {
            var20.printStackTrace();
         }
      } catch (Exception var23) {
         var23.printStackTrace();
      }
   }

   private class Action extends Thread {
      private String action = null;
      private String key = null;
      private Long loginId = null;
      private Hashtable props = null;

      public Action(String k, String ac, Long l, Hashtable p) {
         this.key = k;
         this.loginId = l;
         this.action = ac;
         this.props = p;
         this.start();
      }

      @Override
      public void run() {
         if (this.action.equalsIgnoreCase("add")) {
            ProcessObject.this.addDomainData(ProcessObject.this.domainName, this.loginId);
         } else if (this.action.equalsIgnoreCase("update")) {
            ProcessObject.this.updateDomainData(ProcessObject.this.domainName, this.loginId, this.props);
         } else if (this.action.equalsIgnoreCase("scheduleUpdate")) {
            ProcessObject.this.scheduleUpdate(ProcessObject.this.domainName, this.loginId, this.props);
         } else if (this.action.equalsIgnoreCase("delete")) {
            DomainAction.deleteDomainDatas(ProcessObject.this.domainName);
         }

         Hashtable status = (Hashtable)ProcessObject.this.hash.get(this.key);
         status.put("isCompleted", "true");
      }
   }
}
