package com.adventnet.sym.adsm.common.webclient.reports;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import com.adventnet.sym.adsm.common.server.reports.ReportHandler;
import com.adventnet.sym.adsm.common.webclient.util.ClientUtil;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

public class DeletedUsersListener extends AbstractListener {
   private static Logger deletedUserLogger = Logger.getLogger("DeletedUsersListener");

   @Override
   public void getDescription() {
      this.desc = "User accounts created in last ";
   }

   @Override
   protected void checkAttributeList(ArrayList attributeList) {
      if (!attributeList.contains("userAccountControl")) {
         attributeList.add("userAccountControl");
      }
   }

   @Override
   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener) throws Exception {
   }

   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener, String time) throws Exception {
      Properties searchFilters = new Properties();
      ADHandler.getRecentlyDeletedUsers(domainName, loginId, attributeList, listener, searchFilters, time);
   }

   @Override
   public void executeTask(ArrayList containerList, Hashtable dnDomainNameMap, Hashtable inputs) {
      try {
         int noOfDays = 7;

         try {
            if (inputs != null) {
               Enumeration e = inputs.keys();

               while (e.hasMoreElements()) {
                  String key = (String)e.nextElement();
                  Object value = inputs.get(key);
                  if (key.equalsIgnoreCase("noOfDays") || key.equals("DELETE_NO_OF_DAYS")) {
                     noOfDays = Integer.parseInt(value.toString());
                  }
               }
            }
         } catch (Exception var15) {
            var15.printStackTrace();
         }

         this.errorMessage = null;
         deletedUserLogger.log(Level.INFO, "Execute Task Started ");
         this.isCompleted = false;
         long longValue = noOfDays * 24 * 60 * 60 * 1000L;
         Date dateValue = new Date(System.currentTimeMillis() - longValue);
         SimpleDateFormat SDFFormat = new SimpleDateFormat("yyyyMMddhhmmss");
         String time = SDFFormat.format(dateValue) + ".0Z";
         this.desc = MessageFormat.format(this.rb.getString("adssp.reports.adreport.step.domain_desc"), noOfDays, dnDomainNameMap.get(containerList.get(0)));
         Hashtable reportProps = new Hashtable();
         reportProps.put("REPORT_ID", this.reportId);
         reportProps.put("LOGIN_ID", this.loginId);
         reportProps.put("DOMAIN_NAME", dnDomainNameMap.get(containerList.get(0)));
         reportProps.put("DESCRIPTION", this.desc);
         reportProps.put("STATUS", new Long(0L));
         this.generationId = ReportHandler.addReportGenerationDetails(reportProps);
         ArrayList attributeList = super.getAttributeList();
         this.checkAttributeList(attributeList);
         DeletedUsersListener.Action action = new DeletedUsersListener.Action(1L, containerList, attributeList, time, this, dnDomainNameMap);
         action.start();

         while (!this.isCompleted) {
            try {
               Thread.sleep(200L);
            } catch (Exception var14) {
               var14.printStackTrace();
            }
         }

         ReportHandler.updateReportGenerationDetails(this.generationId, 1, this.desc, this.loginId);
         deletedUserLogger.log(Level.INFO, "Deleted Users - Execute Task Completed");
      } catch (Exception var16) {
         var16.printStackTrace();
      }
   }

   @Override
   public void start(ArrayList attributeList, HttpServletRequest request, ReportBean bean) {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");

      try {
         this.checkAttributeList(attributeList);
         Map inputParams = new HashMap();
         int day = 7;
         if (request.getParameter("day") != null) {
            try {
               day = Integer.parseInt(request.getParameter("day"));
            } catch (Exception var17) {
               day = 7;
               var17.printStackTrace();
            }
         }

         long l = day * 24 * 60 * 60 * 1000L;
         Date d = new Date(System.currentTimeMillis() - l);
         SimpleDateFormat formatter = new SimpleDateFormat("yyyyMMddhhmmss");
         String time = formatter.format(d) + ".0Z";
         ArrayList containerList = this.getContainerList(request, bean);
         Hashtable dnDomainNameMap = (Hashtable)bean.get("dnDomainNameMap");
         inputParams.put("days", String.valueOf(day));
         String[] domainList = request.getParameterValues("domains");
         inputParams.put("domain", ClientUtil.getString(domainList));
         bean.set("inputParams", inputParams);
         this.desc = this.getDescription("adssp.reports.adreport.deleted_users.report_desc", String.valueOf(day), domainList, dnDomainNameMap);
         DeletedUsersListener.Action action = new DeletedUsersListener.Action(loginId, containerList, attributeList, time, this, dnDomainNameMap);
         action.start();
         deletedUserLogger.log(Level.INFO, "Bean for topCount : " + inputParams);
      } catch (Exception var18) {
         var18.printStackTrace();
      }
   }

   private class Action extends Thread {
      private ArrayList containerList = null;
      private ArrayList attributeList = null;
      private NativeListener listener = null;
      private String time = null;
      private Hashtable dnDomainNameMap = null;
      private Long loginId = null;

      public Action(Long loginId, ArrayList list, ArrayList attributeList, String t, NativeListener li, Hashtable map) {
         this.loginId = loginId;
         this.containerList = list;
         this.attributeList = attributeList;
         this.listener = li;
         this.time = t;
         this.dnDomainNameMap = map;
      }

      @Override
      public void run() {
         DeletedUsersListener.this.guidList = new ArrayList();
         Hashtable tableProps = DeletedUsersListener.this.getQueueProps();

         for (int i = 0; i < this.containerList.size(); i++) {
            try {
               String dn = (String)this.containerList.get(i);
               DeletedUsersListener.this.domainName = (String)this.dnDomainNameMap.get(dn);
               DeletedUsersListener.this.queue.registerForUpdation(DeletedUsersListener.this.baseTableName, DeletedUsersListener.this.generationId, tableProps);
               DeletedUsersListener.deletedUserLogger
                  .log(
                     Level.INFO,
                     "Getting Recently Modified/Created Item for the Report "
                        + DeletedUsersListener.this.reportId
                        + ", with the time : "
                        + this.time
                        + ", DN :"
                        + dn
                        + ", Domain : "
                        + DeletedUsersListener.this.domainName
                  );
               DeletedUsersListener.this.doAction(DeletedUsersListener.this.domainName, this.loginId, dn, this.attributeList, this.listener, this.time);
               DeletedUsersListener.this.updateQueue();
            } catch (Exception var4) {
               var4.printStackTrace();
               DeletedUsersListener.this.errorMessage = var4.getMessage();
               break;
            }
         }

         DeletedUsersListener.this.updatedCount = 0;
         DeletedUsersListener.this.totalCount = 0;
         DeletedUsersListener.this.completedAction();
      }
   }
}
