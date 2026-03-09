package com.manageengine.adssp.server.reports.listener;

import com.manageengine.adssp.server.reports.ReportDomain;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public abstract class MultiDCListener extends AbstractListener {
   protected String dcName = null;
   private Hashtable reportDomain = null;
   private ArrayList dcList = null;
   protected Hashtable currentDCHash = null;

   public Hashtable getReportDomains(HttpServletRequest request, JSONObject requestObj, Long loginId) throws Exception {
      ArrayList containerList = super.getContainerList(request, requestObj);
      JSONObject dnDomainNameMap = (JSONObject)requestObj.get("dnDomainNameMap");
      return this.getReportDomains(loginId, containerList, dnDomainNameMap);
   }

   public Hashtable getReportDomains(Long loginId, ArrayList containerList, JSONObject dnDomainNameMap) throws Exception {
      this.reportDomain = new Hashtable();

      for (int i = 0; i < containerList.size(); i++) {
         String container = (String)containerList.get(i);
         String domName = dnDomainNameMap.optString(container, null);
         if (this.reportDomain.get(domName) == null) {
            ReportDomain domain = new ReportDomain();
            domain.setDomainDetails(domName, loginId);
            domain.addContainer(container);
            this.reportDomain.put(domName, domain);
         } else {
            ReportDomain domain = (ReportDomain)this.reportDomain.get(domName);
            domain.addContainer(container);
         }
      }

      return this.reportDomain;
   }

   @Override
   public ArrayList getDBCustomizedValues(String columnName, String ldapName, Properties prop) {
      ArrayList ret = super.getDBCustomizedValues(columnName, ldapName, prop);
      if (columnName.equalsIgnoreCase("DOMAIN_CONTROLLER_NAME")) {
         ret = new ArrayList();
         ret.add(this.dcName);
      }

      return ret;
   }

   public void updateStatus(Hashtable dc) {
      dc.put("IS_STARTED", true);
   }

   public void updateCompletionStatus(Hashtable dc) {
      dc.put("COUNT", this.updatedCount);
   }

   @Override
   public void updateUI() {
      this.updatedCount++;
      this.currentDCHash.put("COUNT", this.updatedCount);
   }

   public Hashtable getReportDomains() {
      return this.reportDomain;
   }

   public void updateDCStatus(ArrayList dcList) {
      this.dcList = dcList;
   }

   @Override
   public ArrayList getDCStatus() {
      return this.dcList;
   }
}
