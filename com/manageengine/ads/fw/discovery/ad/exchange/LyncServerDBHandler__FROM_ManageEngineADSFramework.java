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

public class LyncServerDBHandler implements ADDiscoveryDBInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public void addDetails(Properties prop) throws Exception {
      Long forestID = (Long)prop.get("FOREST_ID");
      DataObject dataObj = CommonUtil.getPersistence().constructDataObject();
      if (prop.get("POOL_NAMES") != null) {
         ArrayList poolNames = (ArrayList)prop.get("POOL_NAMES");

         for (int i = 0; i < poolNames.size(); i++) {
            Properties p = (Properties)poolNames.get(i);
            String IsSuccess = p.getProperty("IsSuccess");
            if (IsSuccess.equals("true")) {
               Row row = new Row("ADSLyncServers");
               row.set("SERVER_NAME", p.getProperty("Identity"));
               row.set("Site", p.getProperty("Site"));
               row.set("Fqdn", p.getProperty("Fqdn"));
               row.set("FOREST_ID", forestID);
               dataObj.addRow(row);
            }
         }
      }

      if (prop.get("POLICY_LIST") != null) {
         ArrayList policyList = (ArrayList)prop.get("POLICY_LIST");

         for (int ix = 0; ix < policyList.size(); ix++) {
            Properties p = (Properties)policyList.get(ix);
            String IsSuccess = p.getProperty("IsSuccess");
            if (IsSuccess.equals("true")) {
               Row row = new Row("ADSLyncPolicies");
               row.set("POLICY_TYPE", p.getProperty("POLICY_TYPE"));
               row.set("POLICY_NAME", p.getProperty("POLICY_NAME"));
               row.set("FOREST_ID", forestID);
               dataObj.addRow(row);
            }
         }
      }

      if (!dataObj.isEmpty()) {
         CommonUtil.getPersistence().add(dataObj);
      }
   }

   @Override
   public void deleteDetails(Properties prop) throws Exception {
      Criteria c = new Criteria(Column.getColumn("ADSLyncServers", "FOREST_ID"), (Long)prop.get("FOREST_ID"), 0);
      CommonUtil.getPersistence().delete(c);
      c = new Criteria(Column.getColumn("ADSLyncPolicies", "FOREST_ID"), (Long)prop.get("FOREST_ID"), 0);
      CommonUtil.getPersistence().delete(c);
   }

   @Override
   public Properties getDetails(String domainName) throws Exception {
      new Properties();
      Properties prop = ADSDomainHandler.getDomainCredentialValues(domainName);
      prop.put("LCS_DNS_NAMES_LIST", ADSDomainHandler.getLyncDNSNames((Long)prop.get("FOREST_ID")));
      prop.put("LYNC_POLICY_INFO_LIST", ADSDomainHandler.getLyncPolicyInfoList());
      return prop;
   }

   @Override
   public ArrayList getModuleValuesList(String domainName) throws Exception {
      ArrayList list = new ArrayList();
      list.add(this.getModuleValuesProp(domainName));
      return list;
   }

   @Override
   public Properties getModuleValuesProp(String domainName) throws Exception {
      Properties resultProp = new Properties();
      Long forestId = ADSDomainHandler.getForestId(domainName);
      Criteria c = new Criteria(Column.getColumn("ADSLyncServers", "FOREST_ID"), forestId, 0);
      resultProp.put("LYNC_SERVERS", ADSDomainHandler.getList("ADSLyncServers", c));
      c = new Criteria(Column.getColumn("ADSLyncPolicies", "FOREST_ID"), forestId, 0);
      resultProp.put("LYNC_POLICIES", ADSDomainHandler.getList("ADSLyncPolicies", c));
      return resultProp;
   }
}
