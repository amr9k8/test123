package com.adventnet.sym.adsm.common.server.popup.datasource;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.manageengine.ads.fw.popup.FillDataModel;
import com.manageengine.ads.fw.popup.PopupDataModel;
import com.manageengine.ads.fw.popup.PopupReqParams;
import com.manageengine.ads.fw.popup.PopupSingleton;
import com.manageengine.ads.fw.popup.datamodel.DataModel;
import com.manageengine.ads.fw.popup.datamodel.DropDownDataModel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Properties;

public class DomainDataSource implements FillDataModel {
   private Long pdmId = 1L;
   private PopupDataModel pdmObject = null;
   private PopupReqParams popupReqParams = null;

   public void init(PopupReqParams popupReqParams) {
      this.popupReqParams = popupReqParams;
      this.pdmId = popupReqParams.getPDMId();
      this.pdmObject = PopupSingleton.getInstance().getPopupSelection(popupReqParams.getPopupId()).getPDM(this.pdmId);
   }

   public void fillTableDataModel(PopupReqParams popupReqParams, DataModel idataModel) {
   }

   public void fillTreeDataModel(PopupReqParams popupReqParams, DataModel idataModel) {
   }

   public void fillAddRemoveDataModel(PopupReqParams popupReqParams, DataModel iDataModel) {
   }

   public void fillDropDownDataModel(PopupReqParams popupReqParams, DataModel iDataModel) {
      this.init(popupReqParams);
      DropDownDataModel dataModel = (DropDownDataModel)iDataModel;

      try {
         ArrayList<HashMap<String, String>> list = new ArrayList<>();
         Boolean isForestDomainsOnly = popupReqParams.isForestDomainsOnly();
         new ArrayList();
         ArrayList domainList;
         if (isForestDomainsOnly) {
            String domainName = popupReqParams.getDomainName();
            String rootDomainNamingcontext = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "ROOT_DOMAIN_NAMING_CONTEXT");
            domainList = DomainHandler.getForestDomains(rootDomainNamingcontext, AuthUtil.getUserCredential().getLoginId());
            if (domainList.size() > 1) {
               HashMap<String, String> map = new HashMap<>();
               map.put("VALUE", "FOREST_ALL_DOMAINS");
               map.put("LABEL", "adssp.common.text.all");
               map.put("IS_SELECTED", popupReqParams.getAllDomains().toString());
               list.add(map);
            }
         } else {
            domainList = DomainHandler.getConfiguredList(AuthUtil.getUserCredential().getLoginId());
         }

         for (Properties domainProp : domainList) {
            String domainName = domainProp.getProperty("DOMAIN_NAME");
            HashMap<String, String> map = new HashMap<>();
            map.put("VALUE", domainName);
            map.put("LABEL", domainProp.getProperty("DOMAIN_DISPLAY_NAME"));
            map.put(
               "IS_SELECTED",
               Boolean.valueOf(
                     isForestDomainsOnly
                        ? !popupReqParams.getAllDomains() && domainName.equals(popupReqParams.getDomainName())
                        : domainName.equals(popupReqParams.getDomainName())
                  )
                  .toString()
            );
            list.add(map);
         }

         Properties prop = new Properties();
         prop.put("LIST", list);
         prop.put("LIST_HEADER", "ads.common.text.select_domain");
         prop.put("CHANGE_LISTENER", "PopupScriptConfig.changePopupDomain()");
         prop.put("ID", "POPUP_DOMAINS");
         dataModel.initModel(prop);
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }

   public void fillCustomDataModel(PopupReqParams popupReqParams, DataModel idataModel) {
      this.fillDropDownDataModel(popupReqParams, idataModel);
   }
}
