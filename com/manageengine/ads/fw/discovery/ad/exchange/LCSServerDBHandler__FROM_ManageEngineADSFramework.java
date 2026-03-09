package com.manageengine.ads.fw.discovery.ad.exchange;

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

public class LCSServerDBHandler implements ADDiscoveryDBInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public void addDetails(Properties prop) throws Exception {
      String[] columns = new String[]{"FOREST_ID", "SERVER_NAME", "SERVER_DISTINGUISHED_NAME", "POOL_VERSION", "DNS_HOST_NAME"};
      ArrayList lcsServerList = (ArrayList)prop.get("LCS_SERVERS");
      DataObject dataObj = CommonUtil.getPersistence().constructDataObject();

      for (int i = 0; i < lcsServerList.size(); i++) {
         Properties p = (Properties)lcsServerList.get(i);
         Row r = new Row("ADSLCSServers");

         for (int j = 0; j < columns.length; j++) {
            r.set(columns[j], p.get(columns[j]));
         }

         dataObj.addRow(r);
      }

      CommonUtil.getPersistence().add(dataObj);
   }

   @Override
   public void deleteDetails(Properties prop) throws Exception {
      Criteria c = new Criteria(Column.getColumn("ADSLCSServers", "FOREST_ID"), (Long)prop.get("FOREST_ID"), 0);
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
      Criteria c = new Criteria(Column.getColumn("ADSLCSServers", "FOREST_ID"), forestId, 0);
      return ADSDomainHandler.getList("ADSLCSServers", c);
   }

   @Override
   public Properties getModuleValuesProp(String domainName) throws Exception {
      Properties prop = new Properties();
      prop.put("LCS_SERVERS", this.getModuleValuesList(domainName));
      return prop;
   }
}
