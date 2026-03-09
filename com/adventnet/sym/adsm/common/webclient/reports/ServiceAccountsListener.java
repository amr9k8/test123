package com.adventnet.sym.adsm.common.webclient.reports;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.DomainUtil;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONObject;

public class ServiceAccountsListener extends AbstractListener {
   private ArrayList selectedOuList = null;
   private ArrayList compList = null;

   @Override
   public void addRow(Properties prop) {
      try {
         this.outLog.log(Level.INFO, "prop in ServiceAccountsListener addRow:" + prop);
         this.outLog.log(Level.INFO, "selectedOuList in ServiceAccountsListener addRow:" + this.selectedOuList);
         if (this.selectedOuList != null) {
            for (int i = 0; i < this.selectedOuList.size(); i++) {
               String dn = (String)this.selectedOuList.get(i);
               String userDN = this.getPropValue(prop, "distinguishedName");
               if (userDN == null) {
                  return;
               }

               if (userDN.endsWith(dn)) {
                  super.addRow(prop);
               }
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   @Override
   public Hashtable getQueueProps() {
      Hashtable tableProps = new Hashtable();
      tableProps.put("baseTableName", this.baseTableName);
      tableProps.put("resultTableName", this.resultTableName);
      tableProps.put("generationId", this.generationId);
      tableProps.put("resultHandling", "addOrUpdate");
      return tableProps;
   }

   @Override
   public void doAction(String domainName, Long loginId, String distinguishedName, ArrayList attributeList, NativeListener listener) throws Exception {
      if (this.compList != null && !this.compList.isEmpty()) {
         Properties searchFilters = new Properties();
         ADHandler.getServiceAccounts(domainName, loginId, distinguishedName, attributeList, this.compList, listener, searchFilters);
      }
   }

   @Override
   public ArrayList getContainerList(HttpServletRequest request, ReportBean bean) {
      try {
         this.domainName = (String)bean.get("domainName");
         if (request.getParameter("SELECTED_COMPUTERS") != null && !"".equals(request.getParameter("SELECTED_COMPUTERS"))) {
            this.compList = new ArrayList();
            JSONObject compsJson = new JSONObject(URLDecoder.decode(request.getParameter("SELECTED_COMPUTERS"), "UTF-8"));
            String objType = "computer";
            if (compsJson.has(objType)) {
               JSONObject compObj = compsJson.getJSONObject(objType);
               Iterator objIterator = compObj.keys();

               while (objIterator.hasNext()) {
                  this.compList.add(compObj.optString((String)objIterator.next(), null));
               }
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      this.selectedOuList = super.getContainerList(request, bean);
      return this.getRootDN(this.domainName);
   }

   public ArrayList getRootDN(String domainName) {
      ArrayList list = new ArrayList();
      if (domainName != null) {
         String dn = DomainUtil.getDomainData(domainName, "DEFAULT_NAMING_CONTEXT");
         if (dn != null) {
            list.add(dn);
         }
      }

      return list;
   }

   @Override
   public void executeTask(ArrayList containerList, Hashtable dnDomainNameMap, Hashtable inputs) {
      try {
         this.compList = (ArrayList)inputs.get("COMPUTER_LIST");
         if (this.compList.size() > 0) {
            String domainName = (String)dnDomainNameMap.get(containerList.get(0));
            this.selectedOuList = containerList;
            Hashtable rootDNDomainNameMap = new Hashtable();
            ArrayList rootDN = this.getRootDN(domainName);
            rootDNDomainNameMap.put(rootDN.get(0), domainName);
            super.executeTask(rootDN, rootDNDomainNameMap, inputs);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }
}
