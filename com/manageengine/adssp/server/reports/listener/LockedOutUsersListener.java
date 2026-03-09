package com.manageengine.adssp.server.reports.listener;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.reports.ReportHandler;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class LockedOutUsersListener extends AbstractListener {
   private static Logger reportLogger = Logger.getLogger("ReportLogger");

   @Override
   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener) throws Exception {
      Properties props = new Properties();
      this.doAction(domainName, loginId, distinguishedName, attributeList, listener, props);
      this.updateQueue();
   }

   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener, Properties filterProps) throws Exception {
      JSONObject prop = DomainHandler.getPolicies(domainName, loginId);
      String lckPolicy = prop.optString("lockoutDuration");
      if (lckPolicy == null) {
         Properties property = new Properties();

         try {
            property = ADHandler.getAccountLockOutPolicy(domainName, loginId);
         } catch (NativeException var13) {
            var13.printStackTrace();
         } catch (Exception var14) {
            var14.printStackTrace();
         }

         lckPolicy = property.getProperty("lockoutDuration");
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
   public void start(ArrayList attributeList, HttpServletRequest request, JSONObject requestObj) {
      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         this.checkAttributeList(attributeList);
         ArrayList containerList = this.getContainerList(request, requestObj);
         JSONObject dnDomainNameMap = (JSONObject)requestObj.get("dnDomainNameMap");
         Properties searchFilters = new Properties();
         if (requestObj.has("DONT_INHERIT_OUS") && requestObj.getBoolean("DONT_INHERIT_OUS")) {
            searchFilters.put("DOMAIN_VS_DONT_INHERIT_OUS", new JSONArray().put(this.domainName));
         }

         LockedOutUsersListener.Action action = new LockedOutUsersListener.Action(loginId, containerList, attributeList, this, dnDomainNameMap, searchFilters);
         action.start();
      } catch (Exception var10) {
         var10.printStackTrace();
      }
   }

   @Override
   public void executeTask(ArrayList containerList, JSONObject dnDomainNameMap, JSONObject inputs) {
      try {
         Properties searchFilters = new Properties();

         try {
            if (inputs != null) {
               Iterator it = inputs.keys();

               while (it.hasNext()) {
                  String key = (String)it.next();
                  Object value = inputs.get(key);
                  if (key.equalsIgnoreCase("searchFilters")) {
                     JSONObject searchValue = inputs.getJSONObject(key);
                     searchFilters.put("memberOf", searchValue.getJSONObject("memberOf").toString());
                  } else if (key.equalsIgnoreCase("DOMAIN_VS_DONT_INHERIT_OUS")) {
                     searchFilters.put("DOMAIN_VS_DONT_INHERIT_OUS", value);
                  }
               }
            }
         } catch (Exception var10) {
            var10.printStackTrace();
         }

         reportLogger.log(Level.INFO, "Execute Task Started ");
         this.isCompleted = false;
         Hashtable reportProps = new Hashtable();
         reportProps.put("REPORT_ID", this.reportId);
         reportProps.put("LOGIN_ID", this.loginId);
         reportProps.put("DOMAIN_NAME", dnDomainNameMap.get((String)containerList.get(0)));
         reportProps.put("DESCRIPTION", this.title + "_" + this.desc);
         reportProps.put("STATUS", new Long(0L));
         this.generationId = ReportHandler.addReportGenerationDetails(reportProps);
         LockedOutUsersListener.Action action = new LockedOutUsersListener.Action(
            1L, containerList, this.getAttributeList(), this, dnDomainNameMap, searchFilters
         );
         action.start();

         while (!this.isCompleted) {
            try {
               Thread.sleep(200L);
            } catch (Exception var9) {
               var9.printStackTrace();
            }
         }

         ReportHandler.updateReportGenerationDetails(this.generationId, 1, this.title + "_" + this.desc, this.loginId);
         reportLogger.log(Level.INFO, "Execute Task Completed");
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }

   public class Action extends Thread {
      private ArrayList containerList = null;
      private ArrayList attributeList = null;
      private NativeListener listener = null;
      private JSONObject dnDomainNameMap = null;
      private Long loginId = null;
      private Properties searchFilters = new Properties();

      public Action(Long loginId, ArrayList list, ArrayList attributeList, NativeListener li, JSONObject map, Properties searchFilters) {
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
                  JSONObject filterProps = new JSONObject((String)this.searchFilters.get(dn));
                  attribute = dn;
                  dn = filterProps.optString("containerDN");
                  filterValues = JSONUtil.convertJSONArrayToList(filterProps.optJSONArray("filterValues"));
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

                     LockedOutUsersListener.this.queue.setTableProps(tableProps);
                     JSONArray dontInheritDomainlist = (JSONArray)this.searchFilters.get("DOMAIN_VS_DONT_INHERIT_OUS");
                     if (dontInheritDomainlist != null && JSONUtil.hasObject(dontInheritDomainlist, LockedOutUsersListener.this.domainName)) {
                        props.setProperty("DONT_INHERIT_OUS", "true");
                     }

                     LockedOutUsersListener.this.doAction(LockedOutUsersListener.this.domainName, this.loginId, dn, this.attributeList, this.listener, props);
                     LockedOutUsersListener.this.updateQueue();
                  }
               }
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
