package com.adventnet.sym.adsm.common.webclient.reports;

import com.adventnet.sym.adsm.common.server.DomainHandler;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;

public class ReportDomain {
   private String domainName = null;
   private Long loginId = null;
   private int status = 0;
   private ArrayList containerList = null;
   private ArrayList dcList = null;

   public void setDomainDetails(String s1, Long loginId) {
      this.domainName = s1;
      this.loginId = loginId;

      try {
         Properties domainDetails = DomainHandler.getConfiguredValues(this.domainName, loginId);
         ArrayList list = (ArrayList)domainDetails.get("DOMAIN_CONTROLLER_LIST");
         this.dcList = new ArrayList();

         for (int i = 0; i < list.size(); i++) {
            String dcName = (String)list.get(i);
            Hashtable hash = new Hashtable();
            hash.put("dcName", dcName);
            hash.put("status", new Integer(0));
            this.dcList.add(hash);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public void setDCStatus(String dcName, int status) {
      for (int i = 0; i < this.dcList.size(); i++) {
         Hashtable hash = (Hashtable)this.dcList.get(i);
         String dc = (String)hash.get("dcName");
         if (dc.equalsIgnoreCase(dcName)) {
            hash.put("status", new Integer(status));
            return;
         }
      }
   }

   public ArrayList getDCList() {
      return this.dcList;
   }

   public void addContainer(String container) {
      if (this.containerList == null) {
         this.containerList = new ArrayList();
      }

      this.containerList.add(container);
   }

   public ArrayList getContainerList() {
      return this.containerList;
   }
}
