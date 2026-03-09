package com.manageengine.ads.fw.discovery.ad.domain;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryDBInterface;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Logger;

public class GCsDBHandler implements ADDiscoveryDBInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public void addDetails(Properties prop) throws Exception {
      ArrayList gcList = (ArrayList)prop.get("GC_LIST");
      Long forestId = (Long)prop.get("FOREST_ID");
      DataObject dataObj = CommonUtil.getPersistence().constructDataObject();

      for (int i = 0; i < gcList.size(); i++) {
         Row r = new Row("ADSGCConfiguration");
         r.set("FOREST_ID", forestId);
         r.set("GC_NAME", gcList.get(i));
         dataObj.addRow(r);
      }

      if (!dataObj.isEmpty()) {
         CommonUtil.getPersistence().add(dataObj);
      }
   }

   @Override
   public void deleteDetails(Properties prop) throws Exception {
      Criteria c = new Criteria(Column.getColumn("ADSGCConfiguration", "FOREST_ID"), (Long)prop.get("FOREST_ID"), 0);
      CommonUtil.getPersistence().delete(c);
   }

   @Override
   public Properties getDetails(String domainName) throws Exception {
      return ADSDomainHandler.getDomainCredentialValues(domainName);
   }

   @Override
   public ArrayList getModuleValuesList(String domainName) throws Exception {
      new ArrayList();
      Long forestId = ADSDomainHandler.getForestId(domainName);
      Criteria c = new Criteria(Column.getColumn("ADSGCConfiguration", "FOREST_ID"), forestId, 0);
      return ADSDomainHandler.getList("ADSGCConfiguration", c);
   }

   @Override
   public Properties getModuleValuesProp(String domainName) throws Exception {
      Properties prop = new Properties();
      prop.put("GCs", this.getModuleValuesList(domainName));
      return prop;
   }
}
