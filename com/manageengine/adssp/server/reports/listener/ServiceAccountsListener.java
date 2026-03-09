package com.manageengine.adssp.server.reports.listener;

import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.model.NativeListener;
import com.manageengine.adssp.server.domain.DomainUtil;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class ServiceAccountsListener extends AbstractListener {
   private ArrayList selectedOuList = null;
   private ArrayList compList = new ArrayList();

   @Override
   public void addRow(Properties prop) {
      try {
         if (this.selectedOuList != null) {
            String userDN = this.getPropValue(prop, "distinguishedName");
            if (userDN != null) {
               for (int i = 0; i < this.selectedOuList.size(); i++) {
                  String dn = (String)this.selectedOuList.get(i);
                  if (userDN.endsWith(dn)) {
                     super.addRow(prop);
                     break;
                  }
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
         if (this.dontInheritChildOus) {
            searchFilters.setProperty("DONT_INHERIT_OUS", "true");
         }

         ADHandler.getServiceAccounts(domainName, loginId, distinguishedName, attributeList, this.compList, listener, searchFilters);
      }
   }

   @Override
   public ArrayList getContainerList(HttpServletRequest request, JSONObject requestObj) {
      try {
         this.domainName = requestObj.optString("DOMAIN_NAME", null);
         String selectedComputers = request.getParameter("SELECTED_COMPUTERS_LIST");
         if (!"".equals(selectedComputers)) {
            this.compList = new ArrayList();
            JSONObject compObj = new JSONObject(URLDecoder.decode(selectedComputers, "UTF-8"));
            if ("computer".equals(requestObj.optString("OBJECT_TYPE"))) {
               Iterator objIterator = compObj.keys();

               while (objIterator.hasNext()) {
                  String computerName = compObj.optString((String)objIterator.next(), null);
                  this.compList.add(computerName);
               }
            }
         }

         this.selectedOuList = super.getContainerList(request, requestObj);
      } catch (Exception var7) {
         var7.printStackTrace();
      }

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
   public void executeTask(ArrayList containerList, JSONObject dnDomainNameMap, JSONObject inputs) {
      try {
         JSONArray computerArr = inputs.optJSONArray("COMPUTER_LIST");

         for (int i = 0; i < computerArr.length(); i++) {
            this.compList.add(computerArr.get(i));
         }

         if (this.compList.size() > 0) {
            String domainName = dnDomainNameMap.optString((String)containerList.get(0), null);
            this.selectedOuList = containerList;
            JSONObject rootDNDomainNameMap = new JSONObject();
            ArrayList rootDN = this.getRootDN(domainName);
            rootDNDomainNameMap.put((String)rootDN.get(0), domainName);
            super.executeTask(rootDN, rootDNDomainNameMap, inputs);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }
}
