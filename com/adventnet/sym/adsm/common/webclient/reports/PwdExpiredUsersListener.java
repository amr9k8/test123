package com.adventnet.sym.adsm.common.webclient.reports;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import com.adventnet.sym.adsm.common.server.reports.ReportHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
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

public class PwdExpiredUsersListener extends AbstractListener {
   private static Logger reportLogger = Logger.getLogger("ReportLogger");

   @Override
   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener) throws Exception {
   }

   public void doAction(
      String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener, long value, Properties filterProps
   ) throws Exception {
      ADHandler.getPasswordExpiredUsers(domainName, loginId, distinguishedName, attributeList, listener, value, filterProps);
   }

   public void doAction(
      String domainName,
      Long loginId,
      String dn,
      ArrayList attributeList,
      ArrayList psoList,
      long domMaxPwdAgeTime,
      NativeListener listener,
      Properties filterProps
   ) throws Exception {
      ADHandler.getPasswordExpiredUsersForW2K8(domainName, loginId, dn, attributeList, psoList, domMaxPwdAgeTime, listener, filterProps);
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
         PwdExpiredUsersListener.Action action = new PwdExpiredUsersListener.Action(loginId, containerList, attributeList, this, dnDomainNameMap);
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
         reportLogger.log(Level.INFO, "Execute Task Started called for the Pwd Expired Report");
         this.isCompleted = false;
         this.desc = MessageFormat.format(this.rb.getString("adssp.reports.common.text.report_generated"), dnDomainNameMap.get(containerList.get(0)));
         Hashtable reportProps = new Hashtable();
         reportProps.put("REPORT_ID", this.reportId);
         reportProps.put("LOGIN_ID", this.loginId);
         reportProps.put("DOMAIN_NAME", dnDomainNameMap.get(containerList.get(0)));
         reportProps.put("DESCRIPTION", this.desc);
         reportProps.put("STATUS", new Long(0L));
         this.generationId = ReportHandler.addReportGenerationDetails(reportProps);
         PwdExpiredUsersListener.Action action = new PwdExpiredUsersListener.Action(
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
         PwdExpiredUsersListener.this.guidList = new ArrayList();
         Hashtable tableProps = PwdExpiredUsersListener.this.getQueueProps();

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
                  PwdExpiredUsersListener.this.domainName = (String)this.dnDomainNameMap.get(dn);
                  Properties props = new Properties();
                  if (value != null && !value.equals("")) {
                     value = StrUtil.ldapEscape(value);
                     props.setProperty(attribute, value);
                     tableProps.put("resultHandling", "addOrUpdate");
                  }

                  if (!isGroup && dontInheritDomainlist != null && dontInheritDomainlist.contains(PwdExpiredUsersListener.this.domainName)) {
                     props.setProperty("DONT_INHERIT_OUS", "true");
                  }

                  PwdExpiredUsersListener.this.queue
                     .registerForUpdation(PwdExpiredUsersListener.this.baseTableName, PwdExpiredUsersListener.this.generationId, tableProps);
                  PwdExpiredUsersListener.reportLogger
                     .log(Level.INFO, "Getting the Pwd Expired User Reports for the domain " + PwdExpiredUsersListener.this.domainName);
                  Properties policy = DomainHandler.getPolicies(PwdExpiredUsersListener.this.domainName, this.loginId);
                  String domMaxPwdAge = policy.getProperty("maxPwdAge");
                  long domMaxPwdAgeTime = Long.parseLong(domMaxPwdAge) * 24L * 60L * 60L * 10000000L;
                  ArrayList psoList = DomainHandler.getPSObjects(PwdExpiredUsersListener.this.domainName);
                  String domainFuncLevel = CommonUtil.getDomainFunctionalLevel(PwdExpiredUsersListener.this.domainName, this.loginId);
                  if (domainFuncLevel != null
                     && (domainFuncLevel.equalsIgnoreCase("Windows Server 2008") || domainFuncLevel.equalsIgnoreCase("Windows Server 2008 R2"))
                     && psoList != null
                     && !psoList.isEmpty()) {
                     PwdExpiredUsersListener.this.doAction(
                        PwdExpiredUsersListener.this.domainName, this.loginId, dn, this.attributeList, psoList, domMaxPwdAgeTime, this.listener, props
                     );
                     PwdExpiredUsersListener.this.updateQueue();
                  } else if (domMaxPwdAge != null && !domMaxPwdAge.equals("0")) {
                     long l = System.currentTimeMillis();
                     l -= Long.parseLong(domMaxPwdAge) * 24L * 60L * 60L * 1000L;
                     PwdExpiredUsersListener.reportLogger.log(Level.INFO, "The pass expired time : " + l);
                     PwdExpiredUsersListener.this.doAction(
                        PwdExpiredUsersListener.this.domainName, this.loginId, dn, this.attributeList, this.listener, l, props
                     );
                     PwdExpiredUsersListener.this.updateQueue();
                  } else if (PwdExpiredUsersListener.this.updateDetails) {
                     PwdExpiredUsersListener.this.errorMessage = PwdExpiredUsersListener.this.rb.getString("adssp.reports.adreport.pwd_expired.error_desc");
                  }
               }
            } catch (NativeException var19) {
               PwdExpiredUsersListener.this.errorMessage = var19.getExceptionMsg();
            } catch (Exception var20) {
               var20.printStackTrace();
               PwdExpiredUsersListener.this.errorMessage = var20.getMessage();
            }
         }

         PwdExpiredUsersListener.this.updatedCount = 0;
         PwdExpiredUsersListener.this.totalCount = 0;
         PwdExpiredUsersListener.this.completedAction();
      }
   }
}
