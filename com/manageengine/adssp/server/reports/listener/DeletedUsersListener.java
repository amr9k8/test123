package com.manageengine.adssp.server.reports.listener;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.util.StringUtil;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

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
   public void executeTask(ArrayList containerList, JSONObject dnDomainNameMap, JSONObject inputs) {
      try {
         int noOfDays = 7;

         try {
            if (inputs != null) {
               JSONArray dontInheritDomainlist = new JSONArray();
               String domainName = inputs.optString("DOMAIN_NAME", "");
               Iterator it = inputs.keys();

               while (it.hasNext()) {
                  String key = (String)it.next();
                  Object value = inputs.get(key);
                  if (key.equalsIgnoreCase("noOfDays") || key.equals("DELETE_NO_OF_DAYS")) {
                     noOfDays = Integer.parseInt(value.toString());
                  } else if (key.equalsIgnoreCase("DOMAIN_VS_DONT_INHERIT_OUS")) {
                     dontInheritDomainlist.put(value);
                  }
               }

               if (!dontInheritDomainlist.isEmpty() && JSONUtil.hasObject(dontInheritDomainlist, domainName)) {
                  this.dontInheritChildOus = true;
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
         this.desc = MessageFormat.format(
            this.rb.getString("adssp.reports.adreport.deleted_users.report_desc"), noOfDays, dnDomainNameMap.get((String)containerList.get(0))
         );
         Hashtable reportProps = new Hashtable();
         reportProps.put("REPORT_ID", this.reportId);
         reportProps.put("LOGIN_ID", this.loginId);
         reportProps.put("DOMAIN_NAME", dnDomainNameMap.get((String)containerList.get(0)));
         reportProps.put("DESCRIPTION", this.title + "_" + this.desc);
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

         ReportHandler.updateReportGenerationDetails(this.generationId, 1, this.title + "_" + this.desc, this.loginId);
         deletedUserLogger.log(Level.INFO, "Deleted Users - Execute Task Completed");
      } catch (Exception var16) {
         var16.printStackTrace();
      }
   }

   @Override
   public void start(ArrayList attributeList, HttpServletRequest request, JSONObject requestObj) {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");

      try {
         this.checkAttributeList(attributeList);
         Map inputParams = new HashMap();
         int day = requestObj.optInt("NO_OF_DAYS", 30);
         long l = day * 24 * 60 * 60 * 1000L;
         Date d = new Date(System.currentTimeMillis() - l);
         SimpleDateFormat formatter = new SimpleDateFormat("yyyyMMddhhmmss");
         String time = formatter.format(d) + ".0Z";
         ArrayList containerList = this.getContainerList(request, requestObj);
         JSONObject dnDomainNameMap = (JSONObject)requestObj.get("dnDomainNameMap");
         inputParams.put("days", String.valueOf(day));
         String[] domainList = request.getParameterValues("DOMAINS");
         inputParams.put("domain", StringUtil.getStringFromArray(domainList));
         requestObj.put("inputParams", inputParams);
         this.desc = this.getDescription("adssp.reports.adreport.deleted_users.report_desc", String.valueOf(day), domainList, dnDomainNameMap);
         DeletedUsersListener.Action action = new DeletedUsersListener.Action(loginId, containerList, attributeList, time, this, dnDomainNameMap);
         action.start();
         deletedUserLogger.log(Level.INFO, "Bean for topCount : " + inputParams);
      } catch (Exception var17) {
         var17.printStackTrace();
      }
   }

   private class Action extends Thread {
      private ArrayList containerList = null;
      private ArrayList attributeList = null;
      private NativeListener listener = null;
      private String time = null;
      private JSONObject dnDomainNameMap = null;
      private Long loginId = null;

      public Action(Long loginId, ArrayList list, ArrayList attributeList, String t, NativeListener li, JSONObject dnDomainNameMap) {
         this.loginId = loginId;
         this.containerList = list;
         this.attributeList = attributeList;
         this.listener = li;
         this.time = t;
         this.dnDomainNameMap = dnDomainNameMap;
      }

      @Override
      public void run() {
         DeletedUsersListener.this.guidList = new ArrayList();
         Hashtable tableProps = DeletedUsersListener.this.getQueueProps();

         for (int i = 0; i < this.containerList.size(); i++) {
            try {
               String dn = (String)this.containerList.get(i);
               DeletedUsersListener.this.domainName = this.dnDomainNameMap.optString(dn, null);
               DeletedUsersListener.this.queue.setTableProps(tableProps);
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
