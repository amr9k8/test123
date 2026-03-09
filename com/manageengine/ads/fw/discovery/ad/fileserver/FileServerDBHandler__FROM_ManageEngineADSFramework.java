package com.manageengine.ads.fw.discovery.ad.fileserver;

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

public class FileServerDBHandler implements ADDiscoveryDBInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public void addDetails(Properties prop) throws Exception {
      String[] columns = new String[]{"NAME", "OBJECT_GUID", "DNS_NAME", "OBJECT_CLASS"};
      String[] attributes = new String[]{"name", "objectGUID", "dNSHostName", "objectClass"};
      String domainName = prop.getProperty("DOMAIN_NAME");
      ArrayList l = (ArrayList)prop.get("FILE_SERVERS");
      DataObject dataObj = CommonUtil.getPersistence().constructDataObject();

      for (int i = 0; i < l.size(); i++) {
         Properties p = (Properties)l.get(i);
         Row r = new Row("ADSFileServers");

         for (int j = 0; j < columns.length; j++) {
            r.set(columns[j], this.getString((ArrayList)p.get(attributes[j])));
         }

         r.set("DOMAIN_NAME", domainName);
         dataObj.addRow(r);
      }

      CommonUtil.getPersistence().add(dataObj);
   }

   private String getString(ArrayList l) {
      String s = "-";
      if (l != null && l.size() > 0) {
         s = (String)l.get(l.size() - 1);
      }

      return s;
   }

   @Override
   public void deleteDetails(Properties prop) throws Exception {
      Criteria c = new Criteria(Column.getColumn("ADSFileServers", "DOMAIN_NAME"), (String)prop.get("DOMAIN_NAME"), 0);
      CommonUtil.getPersistence().delete(c);
   }

   @Override
   public Properties getDetails(String domainName) throws Exception {
      return ADSDomainHandler.getDomainCredentialValues(domainName);
   }

   @Override
   public ArrayList getModuleValuesList(String domainName) throws Exception {
      new ArrayList();
      Criteria c = new Criteria(Column.getColumn("ADSFileServers", "DOMAIN_NAME"), domainName, 0);
      return ADSDomainHandler.getList("ADSFileServers", c);
   }

   @Override
   public Properties getModuleValuesProp(String domainName) throws Exception {
      Properties prop = new Properties();
      prop.put("FILE_SERVERS", this.getModuleValuesList(domainName));
      return prop;
   }
}
