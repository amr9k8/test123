package com.manageengine.ads.fw.discovery.ad;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.discovery.ad.domain.DomainNativeImpl;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Properties;
import org.json.JSONArray;

public class ADDiscoveryHandler {
   public static JSONArray getDCNames(String domainName) {
      JSONArray dcNameList = new JSONArray();

      try {
         ArrayList dcList = null;
         dcList = ADSNativeHandler.GetDCName(domainName);

         for (int i = 0; dcList != null && i < dcList.size(); i++) {
            dcNameList.put(dcList.get(i));
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return dcNameList;
   }

   public static boolean updateDomain(Properties domainDetails) throws Exception {
      boolean status = true;
      DomainNativeImpl domainImpl = new DomainNativeImpl();
      domainDetails = domainImpl.getDomainDetails(domainDetails);
      return ADSDomainHandler.updateDomainDetails(domainDetails, new boolean[0]);
   }

   public static String getLocalRootDomainNamingContext() {
      String rootDN = "";

      try {
         String paramName = "LOCAL_ROOT_DN";
         Criteria c = new Criteria(Column.getColumn("ADSProductParams", "PARAM_NAME"), paramName, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSProductParams", c);
         if (dataObj.isEmpty()) {
            rootDN = ADSNativeHandler.getRootDomainNamingContext();
            if (rootDN != null) {
               Row r = new Row("ADSProductParams");
               r.set("PRODUCT_ID", CommonUtil.getProductId(CommonUtil.getProductName()));
               r.set("PARAM_NAME", paramName);
               r.set("PARAM_VALUE", rootDN);
               dataObj.addRow(r);
               CommonUtil.getPersistence(new boolean[0]).add(dataObj);
            }
         } else {
            Row r = dataObj.getFirstRow("ADSProductParams");
            rootDN = (String)r.get("PARAM_VALUE");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return rootDN;
   }
}
