package com.manageengine.adssp.server.reports.listener;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.util.StringUtil;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Calendar;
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

public class SoonToExpireListener extends AbstractListener {
   private static Logger reportLogger = Logger.getLogger("ReportLogger");

   @Override
   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener) throws Exception {
   }

   public void doAction(
      String domainName,
      Long loginId,
      String distinguishedName,
      ArrayList attributeList,
      NativeListener listener,
      long maxTime,
      long time,
      Properties filterProps
   ) throws Exception {
      reportLogger.log(Level.INFO, "Scheduling the Soon-To-Expire Password Report Task............");
      ADHandler.getSoonToPasswordExpireUsers(domainName, loginId, distinguishedName, attributeList, listener, maxTime, time, filterProps);
   }

   public void doAction(
      String domainName,
      Long loginId,
      String dn,
      ArrayList attributeList,
      ArrayList psoList,
      long domMaxPwdAgeTime,
      long reportTime,
      NativeListener listener,
      Properties filterProps
   ) throws Exception {
      reportLogger.log(Level.INFO, "Scheduling the Soon-To-Expire Password Report Task............");
      ADHandler.getSoonToPasswordExpireUsersForW2K8(domainName, loginId, dn, attributeList, psoList, domMaxPwdAgeTime, reportTime, listener, filterProps);
   }

   public void doAction(
      String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener, long time, Properties filterProps
   ) throws Exception {
      reportLogger.log(Level.INFO, "Scheduling the Soon-To-Expire Account Report Task............");
      Calendar tomorrow = Calendar.getInstance();
      tomorrow.set(11, 0);
      tomorrow.set(12, 0);
      tomorrow.set(13, 0);
      long currentTimeInMillis = System.currentTimeMillis();
      time += tomorrow.getTimeInMillis();
      ADHandler.getSoonToExpireUsers(domainName, loginId, distinguishedName, attributeList, listener, time, filterProps);
   }

   @Override
   public void start(ArrayList attributeList, HttpServletRequest request, JSONObject requestObj) {
      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         this.checkAttributeList(attributeList);
         Map inputParams = new HashMap();
         long day = 7L;
         if (request.getParameter("day") != null) {
            try {
               day = Long.parseLong(request.getParameter("day"));
            } catch (Exception var15) {
               day = 7L;
               var15.printStackTrace();
            }
         }

         long time = day * 24L * 60L * 60L * 1000L;
         ArrayList containerList = this.getContainerList(request, requestObj);
         JSONObject dnDomainNameMap = (JSONObject)requestObj.get("dnDomainNameMap");
         String[] domainList = request.getParameterValues("DOMAINS");
         inputParams.put("domain", StringUtil.getStringFromArray(domainList));
         requestObj.put("inputParams", inputParams);
         this.desc = this.getDescription("adssp.reports.adreport.stea.domain_desc", day, domainList, dnDomainNameMap);
         SoonToExpireListener.Action action = new SoonToExpireListener.Action(loginId, containerList, attributeList, time, this, dnDomainNameMap);
         action.start();
      } catch (Exception var16) {
         var16.printStackTrace();
      }
   }

   @Override
   public void executeTask(ArrayList containerList, JSONObject dnDomainNameMap, JSONObject inputs) {
      try {
         int noOfDays = 7;
         Properties searchFilters = new Properties();

         try {
            if (inputs != null) {
               Iterator it = inputs.keys();

               while (it.hasNext()) {
                  String key = (String)it.next();
                  Object value = inputs.get(key);
                  if (key.equalsIgnoreCase("noOfDays") || key.equals("ACC_EXPIRY_DAYS")) {
                     noOfDays = Integer.parseInt(value.toString());
                  } else if (key.equalsIgnoreCase("searchFilters")) {
                     JSONObject searchValue = inputs.getJSONObject(key);
                     searchFilters.put("memberOf", searchValue.getJSONObject("memberOf").toString());
                  } else if (key.equalsIgnoreCase("DOMAIN_VS_DONT_INHERIT_OUS")) {
                     searchFilters.put("DOMAIN_VS_DONT_INHERIT_OUS", value);
                  }
               }
            }
         } catch (Exception var12) {
            var12.printStackTrace();
         }

         reportLogger.log(Level.INFO, "Execute Task Started for SoonToExpire Report noOfDays = " + noOfDays);
         this.isCompleted = false;
         this.desc = MessageFormat.format(
            this.rb.getString("adssp.reports.adreport.stea.domain_desc"), noOfDays, dnDomainNameMap.get((String)containerList.get(0))
         );
         Hashtable reportProps = new Hashtable();
         reportProps.put("REPORT_ID", this.reportId);
         reportProps.put("LOGIN_ID", this.loginId);
         reportProps.put("DOMAIN_NAME", dnDomainNameMap.get((String)containerList.get(0)));
         reportProps.put("DESCRIPTION", this.title + "_" + this.desc);
         reportProps.put("STATUS", new Long(0L));
         this.generationId = ReportHandler.addReportGenerationDetails(reportProps);
         long value = noOfDays * 24 * 60 * 60 * 1000L;
         SoonToExpireListener.Action action = new SoonToExpireListener.Action(
            1L, containerList, this.getAttributeList(), value, this, dnDomainNameMap, searchFilters
         );
         action.start();

         while (!this.isCompleted) {
            try {
               Thread.sleep(200L);
            } catch (Exception var11) {
               var11.printStackTrace();
            }
         }

         ReportHandler.updateReportGenerationDetails(this.generationId, 1, this.title + "_" + this.desc, this.loginId);
         reportLogger.log(Level.INFO, "Execute Task Completed for SoonToExpire Report with generationId = " + this.generationId);
      } catch (Exception var13) {
         var13.printStackTrace();
      }
   }

   public class Action extends Thread {
      private ArrayList containerList = null;
      private ArrayList attributeList = null;
      private NativeListener listener = null;
      private long time = -1L;
      private JSONObject dnDomainNameMap = null;
      private Long loginId = null;
      private Properties searchFilters = new Properties();

      public Action(Long loginId, ArrayList list, ArrayList attributeList, long time, NativeListener li, JSONObject dnDomainNameMap) {
         this.loginId = loginId;
         this.containerList = list;
         this.attributeList = attributeList;
         this.listener = li;
         this.dnDomainNameMap = dnDomainNameMap;
         this.time = time;
      }

      public Action(Long loginId, ArrayList list, ArrayList attributeList, long time, NativeListener li, JSONObject dnDomainNameMap, Properties searchFilters) {
         this.loginId = loginId;
         this.containerList = list;
         this.attributeList = attributeList;
         this.listener = li;
         this.dnDomainNameMap = dnDomainNameMap;
         this.time = time;
         this.searchFilters = searchFilters;
      }

      @Override
      public void run() {
         JSONArray dontInheritDomainlist = (JSONArray)this.searchFilters.get("DOMAIN_VS_DONT_INHERIT_OUS");
         SoonToExpireListener.this.guidList = new ArrayList();
         Hashtable tableProps = SoonToExpireListener.this.getQueueProps();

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
                  SoonToExpireListener.this.domainName = (String)this.dnDomainNameMap.get(dn);
                  Properties props = new Properties();
                  if (value != null && !value.equals("")) {
                     value = StringUtil.ldapEscape(value);
                     props.setProperty(attribute, value);
                     tableProps.put("resultHandling", "addOrUpdate");
                  }

                  if (!isGroup && dontInheritDomainlist != null && JSONUtil.hasObject(dontInheritDomainlist, SoonToExpireListener.this.domainName)) {
                     props.setProperty("DONT_INHERIT_OUS", "true");
                  }

                  SoonToExpireListener.this.queue.setTableProps(tableProps);
                  if (SoonToExpireListener.this.reportId != null && SoonToExpireListener.this.reportId == 2) {
                     JSONObject policy = DomainHandler.getPolicies(SoonToExpireListener.this.domainName, this.loginId);
                     String domMaxPwdAge = policy.optString("maxPwdAge");
                     long domMaxPwdAgeTime = Long.parseLong(domMaxPwdAge) * 24L * 60L * 60L * 10000000L;
                     ArrayList psoList = DomainHandler.getPSObjects(SoonToExpireListener.this.domainName);
                     String domainFuncLevel = DomainUtil.getDomainFunctionalLevel(SoonToExpireListener.this.domainName, this.loginId);
                     if (domainFuncLevel != null
                        && (domainFuncLevel.equalsIgnoreCase("Windows Server 2008") || domainFuncLevel.equalsIgnoreCase("Windows Server 2008 R2"))
                        && psoList != null
                        && !psoList.isEmpty()) {
                        long reportTime = this.time * 10000L;
                        SoonToExpireListener.this.doAction(
                           SoonToExpireListener.this.domainName,
                           this.loginId,
                           dn,
                           this.attributeList,
                           psoList,
                           domMaxPwdAgeTime,
                           reportTime,
                           this.listener,
                           props
                        );
                        SoonToExpireListener.this.updateQueue();
                     } else if (domMaxPwdAge != null && !domMaxPwdAge.equals("0")) {
                        long currTime = System.currentTimeMillis();
                        long pwdAge = Long.parseLong(domMaxPwdAge) * 24L * 60L * 60L * 1000L;
                        long l = currTime - pwdAge;
                        long tt = this.time;
                        if (pwdAge < tt) {
                           tt = currTime;
                        } else {
                           tt = currTime - (pwdAge - tt);
                        }

                        SoonToExpireListener.this.doAction(
                           SoonToExpireListener.this.domainName, this.loginId, dn, this.attributeList, this.listener, l, tt, props
                        );
                        SoonToExpireListener.this.updateQueue();
                     } else {
                        SoonToExpireListener.this.errorMessage = SoonToExpireListener.this.rb.getString("adssp.reports.adreport.step.error_desc");
                     }
                  } else if (SoonToExpireListener.this.reportId != null && SoonToExpireListener.this.reportId == 4) {
                     SoonToExpireListener.this.doAction(
                        SoonToExpireListener.this.domainName, this.loginId, dn, this.attributeList, this.listener, this.time, props
                     );
                     SoonToExpireListener.this.updateQueue();
                  }
               }
            } catch (Exception var25) {
               var25.printStackTrace();
               SoonToExpireListener.this.errorMessage = var25.getMessage();
               break;
            }
         }

         SoonToExpireListener.this.updatedCount = 0;
         SoonToExpireListener.this.totalCount = 0;
         SoonToExpireListener.this.completedAction();
      }
   }
}
