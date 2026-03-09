package com.adventnet.sym.adsm.common.webclient.reports;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import com.adventnet.sym.adsm.common.server.reports.ReportHandler;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.webclient.util.ClientUtil;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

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
   public void start(ArrayList attributeList, HttpServletRequest request, ReportBean bean) {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");

      try {
         this.checkAttributeList(attributeList);
         Map inputParams = new HashMap();
         ArrayList containerList = this.getContainerList(request, bean);
         Hashtable dnDomainNameMap = (Hashtable)bean.get("dnDomainNameMap");
         String[] domainList = request.getParameterValues("domains");
         inputParams.put("domain", ClientUtil.getString(domainList));
         bean.set("inputParams", inputParams);
         this.desc = this.getDescription("adssp.reports.common.text.report_generated", null, domainList, dnDomainNameMap);
         ExpiredUsersListener.Action action = new ExpiredUsersListener.Action(loginId, containerList, attributeList, this, dnDomainNameMap);
         action.start();
      } catch (Exception var11) {
         var11.printStackTrace();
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
                  } else if (key.equalsIgnoreCase("DOMAIN_VS_DONT_INHERIT_OUS")) {
                     searchFilters.put("DOMAIN_VS_DONT_INHERIT_OUS", value);
                  }
               }
            }
         } catch (Exception var9) {
            var9.printStackTrace();
         }

         this.errorMessage = null;
         reportLogger.log(Level.INFO, "Execute Task Started called for the Account Expired Report");
         this.isCompleted = false;
         this.desc = MessageFormat.format(this.rb.getString("adssp.reports.common.text.report_generated"), dnDomainNameMap.get(containerList.get(0)));
         Hashtable reportProps = new Hashtable();
         reportProps.put("REPORT_ID", this.reportId);
         reportProps.put("LOGIN_ID", this.loginId);
         reportProps.put("DOMAIN_NAME", dnDomainNameMap.get(containerList.get(0)));
         reportProps.put("DESCRIPTION", this.desc);
         reportProps.put("STATUS", new Long(0L));
         this.generationId = ReportHandler.addReportGenerationDetails(reportProps);
         ExpiredUsersListener.Action action = new ExpiredUsersListener.Action(1L, containerList, this.getAttributeList(), this, dnDomainNameMap, searchFilters);
         action.start();

         while (!this.isCompleted) {
            try {
               Thread.sleep(200L);
            } catch (Exception var8) {
               var8.printStackTrace();
            }
         }

         ReportHandler.updateReportGenerationDetails(this.generationId, 1, this.desc, this.loginId);
         reportLogger.log(Level.INFO, "Accnt expired Execute Task Completed");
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

      public Action(Long loginId, ArrayList list, ArrayList attributeList, NativeListener li, Hashtable map) {
         this.loginId = loginId;
         this.containerList = list;
         this.attributeList = attributeList;
         this.listener = li;
         this.dnDomainNameMap = map;
      }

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
         ArrayList dontInheritDomainlist = (ArrayList)this.searchFilters.get("DOMAIN_VS_DONT_INHERIT_OUS");
         ExpiredUsersListener.this.guidList = new ArrayList();
         Hashtable tableProps = ExpiredUsersListener.this.getQueueProps();

         for (int i = 0; i < this.containerList.size(); i++) {
            try {
               List<String> filterValues = new ArrayList<>();
               String dn = (String)this.containerList.get(i);
               boolean isGroup = "memberOf".equalsIgnoreCase(dn);
               String attribute = "";
               if (this.searchFilters != null && this.searchFilters.containsKey(dn)) {
                  Properties filterProps = (Properties)this.searchFilters.get(dn);
                  attribute = dn;
                  dn = filterProps.getProperty("containerDN");
                  filterValues = (List<String>)filterProps.get("filterValues");
               } else {
                  filterValues.add("");
               }

               for (String value : filterValues) {
                  ExpiredUsersListener.this.domainName = (String)this.dnDomainNameMap.get(dn);
                  Properties props = new Properties();
                  if (value != null && !value.equals("")) {
                     value = StrUtil.ldapEscape(value);
                     props.setProperty(attribute, value);
                     tableProps.put("resultHandling", "addOrUpdate");
                  }

                  if (!isGroup && dontInheritDomainlist != null && dontInheritDomainlist.contains(ExpiredUsersListener.this.domainName)) {
                     props.setProperty("DONT_INHERIT_OUS", "true");
                  }

                  ExpiredUsersListener.this.queue
                     .registerForUpdation(ExpiredUsersListener.this.baseTableName, ExpiredUsersListener.this.generationId, tableProps);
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
