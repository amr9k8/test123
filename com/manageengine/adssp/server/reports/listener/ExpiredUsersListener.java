package com.manageengine.adssp.server.reports.listener;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.util.StringUtil;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class ExpiredUsersListener extends AbstractListener {
   private static Logger reportLogger = Logger.getLogger("ReportLogger");

   @Override
   protected void checkAttributeList(ArrayList attributeList) {
      if (!attributeList.contains("userAccountControl")) {
         attributeList.add("userAccountControl");
      }
   }

   @Override
   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener) throws Exception {
   }

   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener, Properties filterProps) throws Exception {
      ADHandler.getAccountExpiredUsers(domainName, loginId, distinguishedName, attributeList, listener, filterProps);
   }

   @Override
   public void start(ArrayList attributeList, HttpServletRequest request, JSONObject requestObj) {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");

      try {
         this.checkAttributeList(attributeList);
         Map inputParams = new HashMap();
         ArrayList containerList = this.getContainerList(request, requestObj);
         JSONObject dnDomainNameMap = (JSONObject)requestObj.get("dnDomainNameMap");
         String[] domainList = request.getParameterValues("DOMAINS");
         inputParams.put("domain", StringUtil.getStringFromArray(domainList));
         requestObj.put("inputParams", inputParams);
         this.desc = this.getDescription("adssp.reports.common.text.report_generated", null, domainList, dnDomainNameMap);
         Properties searchFilters = new Properties();
         if (requestObj.has("DONT_INHERIT_OUS") && requestObj.getBoolean("DONT_INHERIT_OUS")) {
            searchFilters.put("DOMAIN_VS_DONT_INHERIT_OUS", new JSONArray().put(this.domainName));
         }

         ExpiredUsersListener.Action action = new ExpiredUsersListener.Action(loginId, containerList, attributeList, this, dnDomainNameMap, searchFilters);
         action.start();
      } catch (Exception var12) {
         var12.printStackTrace();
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

         this.errorMessage = null;
         reportLogger.log(Level.INFO, "Execute Task Started called for the Account Expired Report");
         this.isCompleted = false;
         this.desc = MessageFormat.format(this.rb.getString("adssp.reports.common.text.report_generated"), dnDomainNameMap.get((String)containerList.get(0)));
         Hashtable reportProps = new Hashtable();
         reportProps.put("REPORT_ID", this.reportId);
         reportProps.put("LOGIN_ID", this.loginId);
         reportProps.put("DOMAIN_NAME", dnDomainNameMap.get((String)containerList.get(0)));
         reportProps.put("DESCRIPTION", this.title + "_" + this.desc);
         reportProps.put("STATUS", new Long(0L));
         this.generationId = ReportHandler.addReportGenerationDetails(reportProps);
         ExpiredUsersListener.Action action = new ExpiredUsersListener.Action(1L, containerList, this.getAttributeList(), this, dnDomainNameMap, searchFilters);
         action.start();

         while (!this.isCompleted) {
            try {
               Thread.sleep(200L);
            } catch (Exception var9) {
               var9.printStackTrace();
            }
         }

         ReportHandler.updateReportGenerationDetails(this.generationId, 1, this.title + "_" + this.desc, this.loginId);
         reportLogger.log(Level.INFO, "Execute Task Completed for the Account Expired Report with generationId = " + this.generationId);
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

      public Action(Long loginId, ArrayList list, ArrayList attributeList, NativeListener li, JSONObject dnDomainNameMap) {
         this.loginId = loginId;
         this.containerList = list;
         this.attributeList = attributeList;
         this.listener = li;
         this.dnDomainNameMap = dnDomainNameMap;
      }

      public Action(Long loginId, ArrayList list, ArrayList attributeList, NativeListener li, JSONObject dnDomainNameMap, Properties searchFilters) {
         this.loginId = loginId;
         this.containerList = list;
         this.attributeList = attributeList;
         this.listener = li;
         this.dnDomainNameMap = dnDomainNameMap;
         this.searchFilters = searchFilters;
      }

      @Override
      public void run() {
         JSONArray dontInheritDomainlist = (JSONArray)this.searchFilters.get("DOMAIN_VS_DONT_INHERIT_OUS");
         ExpiredUsersListener.this.guidList = new ArrayList();
         Hashtable tableProps = ExpiredUsersListener.this.getQueueProps();

         for (int i = 0; i < this.containerList.size(); i++) {
            try {
               List<String> filterValues = new ArrayList<>();
               String dn = (String)this.containerList.get(i);
               boolean isGroup = "memberOf".equalsIgnoreCase(dn);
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
                  ExpiredUsersListener.this.domainName = (String)this.dnDomainNameMap.get(dn);
                  Properties props = new Properties();
                  if (value != null && !value.equals("")) {
                     value = StringUtil.ldapEscape(value);
                     props.setProperty(attribute, value);
                     tableProps.put("resultHandling", "addOrUpdate");
                  }

                  if (!isGroup && dontInheritDomainlist != null && JSONUtil.hasObject(dontInheritDomainlist, ExpiredUsersListener.this.domainName)) {
                     props.setProperty("DONT_INHERIT_OUS", "true");
                  }

                  ExpiredUsersListener.this.queue.setTableProps(tableProps);
                  ExpiredUsersListener.reportLogger
                     .log(Level.INFO, "Getting the Account  Expired User Reports for the domain " + ExpiredUsersListener.this.domainName);
                  ExpiredUsersListener.this.doAction(ExpiredUsersListener.this.domainName, this.loginId, dn, this.attributeList, this.listener, props);
                  ExpiredUsersListener.this.updateQueue();
               }
            } catch (NativeException var11) {
               ExpiredUsersListener.this.errorMessage = var11.getExceptionMsg();
            } catch (Exception var12) {
               var12.printStackTrace();
               ExpiredUsersListener.this.errorMessage = var12.getMessage();
            }
         }

         ExpiredUsersListener.this.updatedCount = 0;
         ExpiredUsersListener.this.totalCount = 0;
         ExpiredUsersListener.this.completedAction();
      }
   }
}
