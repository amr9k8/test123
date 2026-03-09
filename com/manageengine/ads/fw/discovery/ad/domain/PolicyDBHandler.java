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

public class PolicyDBHandler implements ADDiscoveryDBInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   public void addDetails(Properties prop) throws Exception {
      String domainName = prop.getProperty("DOMAIN_NAME");
      Properties p1 = (Properties)prop.get("PSWD_POLICY");
      Properties p2 = (Properties)prop.get("ACCOUNT_POLICY");
      this.addPolicies(domainName, p1, p2);
      if (prop.get("PSO_LIST") != null) {
         this.addPswdSettingObjects(domainName, (ArrayList)prop.get("PSO_LIST"));
      }
   }

   private void addPolicies(String domainName, Properties p1, Properties p2) throws Exception {
      String[] policyNames = new String[]{"minPwdAge", "maxPwdAge", "minPwdlength", "pwdHistoryLength", "pwdProperties", "lockoutDuration", "lockoutThreshold"};
      String[] columnNames = new String[]{
         "MIN_PWD_AGE", "MAX_PWD_AGE", "MIN_PWD_LENGTH", "PWD_HISTORY_LENGTH", "PWD_PROPS", "LOCK_OUT_DURATION", "LOCK_OUT_THRESHOLD"
      };
      DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
      Row r = new Row("ADSDomainPolicies");
      boolean check = false;

      for (int i = 0; i < policyNames.length; i++) {
         String str = (String)p1.get(policyNames[i]);
         if (str == null) {
            str = (String)p2.get(policyNames[i]);
         }

         if (str != null) {
            check = true;
            r.set(columnNames[i], str);
         }
      }

      r.set("DOMAIN_NAME", domainName);
      if (check) {
         dataObj.addRow(r);
         CommonUtil.getPersistence(new boolean[0]).add(dataObj);
      }
   }

   private void addPswdSettingObjects(String domainName, ArrayList psoList) throws Exception {
      String[] psoNames = new String[]{
         "msDS-MaximumPasswordAge",
         "msDS-MinimumPasswordAge",
         "msDS-MinimumPasswordLength",
         "msDS-PasswordHistoryLength",
         "msDS-PasswordComplexityEnabled",
         "msDS-LockoutDuration",
         "msDS-LockoutThreshold"
      };
      String[] psoColNames = new String[]{
         "MAX_PWD_AGE", "MIN_PWD_AGE", "MIN_PWD_LENGTH", "PWD_HISTORY_LENGTH", "PWD_COMPLEXITY", "LOCK_OUT_DURATION", "LOCK_OUT_THRESHOLD"
      };
      if (psoList != null && psoList.size() != 0) {
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();

         for (int i = 0; i < psoList.size(); i++) {
            Row r = new Row("ADSDomainPSObjects");
            r.set("DOMAIN_NAME", domainName);
            Properties pso = (Properties)psoList.get(i);
            r.set("PSO_NAME", ((ArrayList)pso.get("name")).get(0));
            r.set("PSO_DIS_NAME", ((ArrayList)pso.get("distinguishedName")).get(0));

            for (int j = 0; j < psoNames.length; j++) {
               String str = (String)((ArrayList)pso.get(psoNames[j])).get(0);
               r.set(psoColNames[j], str);
            }

            dataObj.addRow(r);
         }

         CommonUtil.getPersistence(new boolean[0]).add(dataObj);
      }
   }

   public void deleteDetails(Properties prop) throws Exception {
      Criteria c = new Criteria(Column.getColumn("ADSDomainPolicies", "DOMAIN_NAME"), (String)prop.get("DOMAIN_NAME"), 0);
      CommonUtil.getPersistence(new boolean[0]).delete(c);
      c = new Criteria(Column.getColumn("ADSDomainPSObjects", "DOMAIN_NAME"), (String)prop.get("DOMAIN_NAME"), 0);
      CommonUtil.getPersistence(new boolean[0]).delete(c);
   }

   public Properties getDetails(String domainName) throws Exception {
      return ADSDomainHandler.getDomainCredentialValues(domainName);
   }

   public ArrayList getModuleValuesList(String domainName) throws Exception {
      ArrayList list = new ArrayList();
      list.add(this.getModuleValuesProp(domainName));
      return list;
   }

   public Properties getModuleValuesProp(String domainName) throws Exception {
      Properties resultProp = new Properties();
      Long forestId = ADSDomainHandler.getForestId(domainName);
      Criteria c = new Criteria(Column.getColumn("ADSDomainPolicies", "DOMAIN_NAME"), domainName, 0);
      resultProp.put("LYNC_SERVERS", ADSDomainHandler.getList("ADSDomainPolicies", c));
      c = new Criteria(Column.getColumn("ADSDomainPSObjects", "DOMAIN_NAME"), domainName, 0);
      resultProp.put("LYNC_POLICIES", ADSDomainHandler.getList("ADSDomainPSObjects", c));
      return resultProp;
   }
}
