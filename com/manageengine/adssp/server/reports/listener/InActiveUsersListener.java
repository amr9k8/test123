package com.manageengine.adssp.server.reports.listener;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.NativeException;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import com.manageengine.ads.fw.util.JSONUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.reports.ReportDomain;
import com.manageengine.adssp.server.reports.ReportHandler;
import com.manageengine.adssp.server.util.StringUtil;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Enumeration;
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

public class InActiveUsersListener extends MultiDCListener {
   private boolean multiDC = true;
   private Hashtable dcVsGuidList = null;
   private static Logger inactiveUserLogger = Logger.getLogger("InActiveUsersListener");

   @Override
   public void getDescription() {
      this.desc = "Users inactive since ";
   }

   @Override
   public Hashtable getQueueProps() {
      Hashtable tableProps = new Hashtable();
      tableProps.put("baseTableName", this.baseTableName);
      tableProps.put("resultTableName", this.resultTableName);
      tableProps.put("generationId", this.generationId);
      tableProps.put("resultHandling", "no-update");
      return tableProps;
   }

   public void updateResult() {
      inactiveUserLogger.log(Level.INFO, "InActive List before sorting" + this.dcVsGuidList);
      if (this.dcVsGuidList.size() > 0) {
         Enumeration e = this.dcVsGuidList.keys();
         String domainController = (String)e.nextElement();
         ArrayList guids = (ArrayList)this.dcVsGuidList.get(domainController);

         while (e.hasMoreElements()) {
            String dc = (String)e.nextElement();
            ArrayList l = (ArrayList)this.dcVsGuidList.get(dc);

            for (int i = 0; i < guids.size(); i++) {
               String guid = (String)guids.get(i);
               if (!l.contains(guid)) {
                  guids.remove(i);
                  i--;
               }
            }
         }

         int totalObjectCountFromLicense = 0;
         String reportObjects = LicenseManager.getInstance().getLicenseProperty("ADReports", "NumberOfObjects");
         if (reportObjects != null && !reportObjects.equalsIgnoreCase("unlimited")) {
            try {
               totalObjectCountFromLicense = Integer.parseInt(reportObjects);
               totalObjectCountFromLicense--;
            } catch (Exception var8) {
               var8.printStackTrace();
            }
         }

         if (guids.size() > totalObjectCountFromLicense && totalObjectCountFromLicense != 0) {
            int ix = guids.size();
            ix--;

            while (totalObjectCountFromLicense < ix) {
               guids.remove(ix);
               ix--;
            }
         }

         this.guidList = guids;
         ReportHandler.addSIDReportResult(this.generationId, this.resultTableName, guids);
      }
   }

   @Override
   protected void checkAttributeList(ArrayList attributeList) {
   }

   @Override
   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener) throws Exception {
   }

   public void doAction(Properties domainDetails, String distinguishedName, String dcName, ArrayList attributeList, NativeListener listener, long value) throws Exception {
      inactiveUserLogger.log(
         Level.INFO, "Getting the InActive Users, DN : " + distinguishedName + " DC : " + dcName + ", ATTB :  " + attributeList + ", TIME : " + value
      );
      Properties searchFilters = new Properties();
      if (this.dontInheritChildOus) {
         searchFilters.setProperty("DONT_INHERIT_OUS", "true");
      }

      ADHandler.getInActiveUsers(domainDetails, distinguishedName, dcName, attributeList, listener, searchFilters, value);
   }

   public void doAction(String domainName, long loginid, String distinguishedName, String dcName, ArrayList attributeList, NativeListener listener, long value) throws Exception {
      inactiveUserLogger.log(
         Level.INFO, "Getting the InActive Users, DN : " + distinguishedName + " DC : " + dcName + ", ATTB :  " + attributeList + ", TIME : " + value
      );
      Properties searchFilters = new Properties();
      ADHandler.getInActiveUsers(ADHandler.getDomainDetails(domainName, loginid), distinguishedName, dcName, attributeList, listener, searchFilters, value);
   }

   @Override
   public void executeTask(ArrayList containerList, JSONObject dnDomainNameMap, JSONObject inputs) {
      try {
         int noOfDays = 7;

         try {
            JSONArray dontInheritDomainlist = new JSONArray();
            if (inputs != null) {
               String domainName = inputs.optString("DOMAIN_NAME", "");
               Iterator it = inputs.keys();

               while (it.hasNext()) {
                  String key = (String)it.next();
                  Object value = inputs.get(key);
                  if (key.equalsIgnoreCase("noOfDays") || key.equals("INACTIVE_NO_OF_DAYS")) {
                     noOfDays = Integer.parseInt(value.toString());
                  } else if (key.equalsIgnoreCase("DOMAIN_VS_DONT_INHERIT_OUS")) {
                     dontInheritDomainlist.put((JSONArray)value);
                  }
               }

               if (!dontInheritDomainlist.isEmpty() && JSONUtil.hasObject((JSONArray & JSONArray)dontInheritDomainlist.get(0), domainName)) {
                  this.dontInheritChildOus = true;
               }
            }
         } catch (Exception var13) {
            var13.printStackTrace();
         }

         this.errorMessage = null;
         inactiveUserLogger.log(Level.INFO, "Execute Task Started ");
         this.isCompleted = false;
         long longValue = noOfDays * 24 * 60 * 60 * 1000L;
         this.desc = MessageFormat.format(
            this.rb.getString("adssp.reports.adreport.inactive.report_desc"), noOfDays, dnDomainNameMap.get((String)containerList.get(0))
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
         Hashtable reportDomains = this.getReportDomains(this.loginId, containerList, dnDomainNameMap);
         InActiveUsersListener.Action action = new InActiveUsersListener.Action(
            this.loginId, reportDomains, attributeList, longValue, this, dnDomainNameMap, true
         );
         action.start();

         while (!this.isCompleted) {
            try {
               Thread.sleep(200L);
            } catch (Exception var12) {
               var12.printStackTrace();
            }
         }

         ReportHandler.updateReportGenerationDetails(this.generationId, 1, this.title + "_" + this.desc, this.loginId);
         inactiveUserLogger.log(Level.INFO, "Inactive Users - Execute Task Completed");
      } catch (Exception var14) {
         var14.printStackTrace();
      }
   }

   @Override
   public void start(ArrayList attributeList, HttpServletRequest request, JSONObject requestObj) {
      HttpSession session = request.getSession();
      Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");

      try {
         this.checkAttributeList(attributeList);
         Map inputParams = new HashMap();
         Hashtable reportDomains = this.getReportDomains(request, requestObj, loginId);
         inputParams.put("reportDomains", reportDomains);
         this.multiDC = true;
         inputParams.put("multiDC", "true");
         JSONObject dnDomainNameMap = (JSONObject)requestObj.get("dnDomainNameMap");
         int day = requestObj.optInt("NO_OF_DAYS", 30);
         inactiveUserLogger.log(Level.INFO, "The input day is : " + day);
         long time = day * 24 * 60 * 60 * 1000L;
         String[] domainList = request.getParameterValues("DOMAINS");
         inputParams.put("domain", StringUtil.getStringFromArray(domainList));
         this.desc = this.getDescription("adssp.reports.adreport.inactive.report_desc", String.valueOf(day), domainList, dnDomainNameMap);
         InActiveUsersListener.Action action = new InActiveUsersListener.Action(
            loginId, reportDomains, attributeList, time, this, dnDomainNameMap, this.multiDC
         );
         action.start();
         session.setAttribute("inputParams", inputParams);
      } catch (Exception var14) {
         var14.printStackTrace();
      }
   }

   private class Action extends Thread {
      private Hashtable reportDomains = null;
      private ArrayList attributeList = null;
      private long value = 0L;
      private NativeListener listener = null;
      private JSONObject dnDomainNameMap = null;
      private Long loginId = null;
      private boolean multiDC = true;

      public Action(Long loginId, Hashtable hash, ArrayList attributeList, long time, NativeListener li, JSONObject dnDomainNameMap, boolean multiDC) {
         this.loginId = loginId;
         this.reportDomains = hash;
         this.attributeList = attributeList;
         this.value = time;
         this.listener = li;
         this.dnDomainNameMap = dnDomainNameMap;
         this.multiDC = multiDC;
      }

      @Override
      public void run() {
         InActiveUsersListener.this.errorMessage = null;
         InActiveUsersListener.this.guidList = new ArrayList();
         Hashtable tableProps = InActiveUsersListener.this.getQueueProps();
         this.value = System.currentTimeMillis() - this.value;
         Enumeration e = this.reportDomains.keys();

         while (e.hasMoreElements()) {
            try {
               InActiveUsersListener.this.domainName = (String)e.nextElement();
               Properties domainDetails = DomainHandler.getConfiguredValues(InActiveUsersListener.this.domainName, this.loginId);
               ReportDomain reportDomain = (ReportDomain)this.reportDomains.get(InActiveUsersListener.this.domainName);
               ArrayList containerList = reportDomain.getContainerList();
               InActiveUsersListener.this.dcVsGuidList = new Hashtable();
               ArrayList dcList = reportDomain.getDCList();
               InActiveUsersListener.this.updateDCStatus(dcList);
               int i = 0;

               while (true) {
                  if (i < containerList.size()) {
                     String dn = (String)containerList.get(i);
                     tableProps.put("resultHandling", "no-update");
                     InActiveUsersListener.this.queue.setTableProps(tableProps);
                     if (!this.multiDC) {
                        Hashtable dcHash = (Hashtable)dcList.get(0);
                        dcList.clear();
                        dcList.add(dcHash);
                     }

                     boolean error = true;
                     String errStr = null;

                     for (int j = 0; j < dcList.size(); j++) {
                        Hashtable hash = (Hashtable)dcList.get(j);
                        Integer status = (Integer)hash.get("status");
                        if (status == 0) {
                           InActiveUsersListener.this.currentDCHash = hash;
                           InActiveUsersListener.this.dcName = (String)hash.get("dcName");

                           try {
                              InActiveUsersListener.this.updateStatus(hash);
                              InActiveUsersListener.inactiveUserLogger
                                 .log(
                                    Level.INFO,
                                    "Getting the InActive Reports for the period "
                                       + this.value
                                       + " from the domain : "
                                       + InActiveUsersListener.this.domainName
                                       + ", DN : "
                                       + dn
                                       + ", domain controller name : "
                                       + InActiveUsersListener.this.dcName
                                       + ", Attribute List : "
                                       + this.attributeList
                                 );
                              ArrayList list = new ArrayList();
                              if (j == 0) {
                                 list = this.attributeList;
                              } else {
                                 list.add("objectGUID");
                                 list.add("objectSID");
                                 list.add("lastLogon");
                                 list.add("distinguishedName");
                              }

                              InActiveUsersListener.this.toBeExecutedAttributeList = list;
                              if (this.multiDC) {
                                 InActiveUsersListener.this.doAction(domainDetails, dn, InActiveUsersListener.this.dcName, list, this.listener, this.value);
                              }

                              InActiveUsersListener.this.updateCompletionStatus(hash);
                              error = false;
                              ArrayList containerVsGuidList = (ArrayList)InActiveUsersListener.this.dcVsGuidList.get(InActiveUsersListener.this.dcName);
                              if (containerVsGuidList == null) {
                                 containerVsGuidList = new ArrayList();
                              }

                              containerVsGuidList.addAll(InActiveUsersListener.this.guidList);
                              InActiveUsersListener.this.dcVsGuidList.put(InActiveUsersListener.this.dcName, containerVsGuidList);
                              InActiveUsersListener.this.guidList = new ArrayList();
                           } catch (NativeException var16) {
                              errStr = var16.getExceptionMsg();
                           } catch (Exception var17) {
                              var17.printStackTrace();
                              errStr = "Error while getting the Reports from the Domain " + InActiveUsersListener.this.domainName + ". " + var17.getMessage();
                           }

                           new Integer(1);
                           InActiveUsersListener.this.updatedCount = 0;
                        }
                     }

                     InActiveUsersListener.this.updateDCStatus(dcList);
                     if (!error) {
                        InActiveUsersListener.this.updateQueue();
                        i++;
                        continue;
                     }

                     InActiveUsersListener.this.errorMessage = errStr;
                  }

                  if (InActiveUsersListener.this.updateDetails) {
                     InActiveUsersListener.this.updateResult();
                  }
                  break;
               }
            } catch (Exception var18) {
               var18.printStackTrace();
            }
         }

         InActiveUsersListener.this.completedAction();
         InActiveUsersListener.this.totalCount = 0;
         InActiveUsersListener.this.completedAction();
      }
   }
}
