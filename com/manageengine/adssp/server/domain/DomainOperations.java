package com.manageengine.adssp.server.domain;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.manageengine.ads.fw.adsync.ADSyncHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.configuration.util.CustomPolicyUtil;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.exception.NativeException;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DomainOperations {
   private static Logger logger = Logger.getLogger(DomainOperations.class.getName());

   public static void addPolicies(String domainName, Long loginId) throws Exception {
      Hashtable hash = new Hashtable();

      try {
         logger.log(Level.INFO, "Domain Sync Adding Policies for the domain " + domainName + " started...............");
         Properties p1 = new Properties();

         try {
            p1 = ADHandler.getPasswordPolicy(domainName, loginId);
         } catch (NativeException var22) {
            hash.put("adssp.admin.schedulelist.updateobj.domainpolicy", var22);
         } catch (Exception var23) {
            var23.printStackTrace();
         }

         Properties p2 = new Properties();

         try {
            p2 = ADHandler.getAccountLockOutPolicy(domainName, loginId);
         } catch (NativeException var20) {
            hash.put("adssp.admin.schedulelist.updateobj.domainpolicy", var20);
         } catch (Exception var21) {
            var21.printStackTrace();
         }

         Row r = new Row("ADSMDomainPolicies");
         boolean check = false;

         for (int i = 0; i < DomainConstants.PWD_POLICY_ATTRIB_LIST.length; i++) {
            String str = (String)p1.get(DomainConstants.PWD_POLICY_ATTRIB_LIST[i]);
            if (str == null) {
               str = (String)p2.get(DomainConstants.PWD_POLICY_ATTRIB_LIST[i]);
            }

            if (str != null) {
               check = true;
               r.set(DomainConstants.PWD_POLICY_COLUMN_NAMES[i], str);
            }
         }

         r.set("DOMAIN_NAME", domainName);
         if (check) {
            Criteria criteria = new Criteria(new Column("ADSMDomainPolicies", "DOMAIN_NAME"), domainName, 0);
            DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainPolicies", criteria);
            if (dataObj.isEmpty()) {
               dataObj.addRow(r);
               CommonUtil.getPersistence(new boolean[0]).add(dataObj);
            } else {
               dataObj.updateRow(r);
               CommonUtil.getPersistence(new boolean[0]).update(dataObj);
            }

            CustomPolicyUtil.writePwdPolicy(domainName, p1);
         }
      } catch (Exception var25) {
         var25.printStackTrace();
      } finally {
         try {
            String domainFuncLevel = DomainUtil.updateDomainFunctionalLevel(domainName, loginId);
            if (domainFuncLevel != null
               && (domainFuncLevel.equalsIgnoreCase("Windows Server 2008") || domainFuncLevel.equalsIgnoreCase("Windows Server 2008 R2"))) {
               addPwdSettingObjects(domainName, loginId);
            }

            logger.log(Level.INFO, "Domain Sync Adding Policies for the domain " + domainName + " completed...............");
         } catch (Exception var24) {
            var24.printStackTrace();
         }
      }

      if (!hash.isEmpty()) {
         throw new ADSSPException(hash);
      }
   }

   public static void addPwdSettingObjects(String domainName, Long loginId) {
      try {
         ArrayList psoList = ADHandler.getPasswordSettingObjects(domainName, loginId);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         if (psoList != null && psoList.size() != 0) {
            for (int i = 0; i < psoList.size(); i++) {
               Row r = new Row("ADSMDomainPSObjects");
               r.set("DOMAIN_NAME", domainName);
               Properties pso = (Properties)psoList.get(i);
               r.set("PSO_NAME", ((ArrayList)pso.get("name")).get(0));
               r.set("PSO_DIS_NAME", ((ArrayList)pso.get("distinguishedName")).get(0));

               for (int j = 0; j < DomainConstants.PSO_ATTRIB_LIST.length; j++) {
                  String str = (String)((ArrayList)pso.get(DomainConstants.PSO_ATTRIB_LIST[j])).get(0);
                  if (DomainConstants.PSO_ATTRIB_LIST[j].equalsIgnoreCase("msDS-MinimumPasswordAge")
                     || DomainConstants.PSO_ATTRIB_LIST[j].equalsIgnoreCase("msDS-MaximumPasswordAge")
                     || DomainConstants.PSO_ATTRIB_LIST[j].equalsIgnoreCase("msDS-LockoutDuration")) {
                     r.set(DomainConstants.PSO_COLUMN_NAMES[j], Long.parseLong(str));
                  } else if (!DomainConstants.PSO_ATTRIB_LIST[j].equalsIgnoreCase("msDS-PasswordHistoryLength")
                     && !DomainConstants.PSO_ATTRIB_LIST[j].equalsIgnoreCase("msDS-MinimumPasswordLength")
                     && !DomainConstants.PSO_ATTRIB_LIST[j].equalsIgnoreCase("msDS-LockoutThreshold")) {
                     r.set(DomainConstants.PSO_COLUMN_NAMES[j], str);
                  } else {
                     r.set(DomainConstants.PSO_COLUMN_NAMES[j], Integer.parseInt(str));
                  }
               }

               dataObj.addRow(r);
            }

            Criteria criteria = new Criteria(new Column("ADSMDomainPSObjects", "DOMAIN_NAME"), domainName, 0, false);
            DataObject dbObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMDomainPSObjects", criteria);
            if (!dbObj.isEmpty()) {
               CommonUtil.getPersistence(new boolean[0]).delete(criteria);
            }

            CommonUtil.getPersistence(new boolean[0]).add(dataObj);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static void addOUs(String domainName, Long loginId, boolean isFullSync) throws Exception {
      try {
         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, loginId);
         domainDetails.put("NEED_DN", "true");
         ADSyncHandler.synchronizeData(domainDetails, new String[]{"organizationalUnit"}, true, isFullSync);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void addUsers(String domainName, Long loginId, boolean isFullSync) throws Exception {
      try {
         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, loginId);
         domainDetails.put("NEED_DN", "true");
         String dN = domainDetails.getProperty("DEFAULT_NAMING_CONTEXT");
         ADSyncHandler.synchronizeData(domainDetails, new String[]{"user"}, true, isFullSync);
         Hashtable adSyncRes = getADSyncResults("user", dN);
         if (((String)adSyncRes.get("LAST_METHOD_USED")).equalsIgnoreCase("COOKIE")) {
            changeSyncMethod("USN");
            ADSyncHandler.synchronizeData(domainDetails, new String[]{"custom_user"}, true, isFullSync);
            changeSyncMethod("BOTH");
         } else {
            updateADSyncResults(adSyncRes, dN, "custom_user");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static void addComputers(String domainName, Long loginId, boolean isFullSync) throws Exception {
      new Hashtable();

      try {
         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, loginId);
         domainDetails.put("NEED_DN", "true");
         ADSyncHandler.synchronizeData(domainDetails, new String[]{"computer"}, true, isFullSync);
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static void addGroups(String domainName, Long loginId, boolean isFullSync) throws Exception {
      try {
         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, loginId);
         domainDetails.put("NEED_DN", "true");
         ADSyncHandler.synchronizeData(domainDetails, new String[]{"group"}, true, isFullSync);
         addGroupMembers(domainName, loginId, false);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void addGroupMembers(String domainName, Long loginId, boolean isADSADSync) throws Exception {
      Hashtable hash = new Hashtable();

      try {
         boolean isFullSync = true;
         DomainListener listener = new DomainListener(domainName, isFullSync);
         listener.addGroupMembers(isADSADSync);
         listener.waitForCompletion();
         String errorMsg = listener.getErrorMessage();
         if (errorMsg != null) {
            hash.put("adssp.layout.domain_setting.view_domains.update_group", errorMsg);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      if (!hash.isEmpty()) {
         throw new ADSSPException(hash);
      }
   }

   public static void deleteDomainDatas(String domainName) {
      try {
         Column column = new Column("ADSMDomainConfiguration", "DOMAIN_NAME");
         Criteria criteria = new Criteria(column, domainName, 0, false);
         CommonUtil.getPersistence(new boolean[0]).delete(criteria);
         if (MetaDataUtil.getTableDefinitionByName(DomainUtil.getDomainUserTableName(domainName)) != null) {
            CommonUtil.getPersistence(new boolean[0]).dropTable(DomainUtil.getDomainUserTableName(domainName));
         }

         if (MetaDataUtil.getTableDefinitionByName(DomainUtil.getDomainGroupTableName(domainName)) != null) {
            CommonUtil.getPersistence(new boolean[0]).dropTable(DomainUtil.getDomainGroupTableName(domainName));
         }

         if (MetaDataUtil.getTableDefinitionByName(DomainUtil.getDomainComputerTableName(domainName)) != null) {
            CommonUtil.getPersistence(new boolean[0]).dropTable(DomainUtil.getDomainComputerTableName(domainName));
         }

         column = new Column("AgentComputerDetails", "DOMAIN_NAME");
         criteria = new Criteria(column, domainName, 0, false);
         CommonUtil.getPersistenceLite().delete(criteria);
         column = new Column("SSPGroupSubscriptions", "DOMAIN_NAME");
         criteria = new Criteria(column, domainName, 0, false);
         CommonUtil.getPersistenceLite().delete(criteria);
         ADSyncHandler.deleteDomainData(domainName);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static Properties addDomainGeneralDetails(String domainName) {
      String objectGUID = "";
      String distinguishedName = "";

      try {
         ArrayList attributeList = new ArrayList();
         attributeList.add("objectSID");
         attributeList.add("objectGUID");
         attributeList.add("distinguishedName");
         attributeList.add("canonicalName");
         ArrayList domainPropsList = new ArrayList();

         try {
            domainPropsList = ADHandler.getObjectsWithOutListener(domainName, attributeList, "(objectClass=domainDNS)");
         } catch (Exception var11) {
            var11.printStackTrace();
         }

         Row row = new Row("ADSMDomainGeneralDetails");
         if (domainPropsList != null && !domainPropsList.isEmpty()) {
            Properties properties = (Properties)domainPropsList.get(0);
            ArrayList sidList = (ArrayList)properties.get("objectSID");
            if (sidList != null && !sidList.isEmpty()) {
               row.set("SID_STRING", sidList.get(0));
            }

            ArrayList guidList = (ArrayList)properties.get("objectGUID");
            if (guidList != null && !guidList.isEmpty()) {
               objectGUID = (String)guidList.get(0);
               row.set("OBJECT_GUID", objectGUID);
            }

            ArrayList dnList = (ArrayList)properties.get("distinguishedName");
            if (dnList != null && !dnList.isEmpty()) {
               distinguishedName = (String)dnList.get(0);
               row.set("DISTINGUISHED_NAME", distinguishedName);
            }

            ArrayList canonList = (ArrayList)properties.get("canonicalName");
            if (canonList != null && !canonList.isEmpty()) {
               row.set("CANONICAL_NAME", canonList.get(0));
               row.set("NAME", domainName);
            }
         }

         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         dataObject.addRow(row);
         CommonUtil.getPersistence(new boolean[0]).add(dataObject);
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      Properties domainProps = new Properties();
      domainProps.setProperty("DOMAIN_NAME", domainName);
      domainProps.setProperty("OBJECT_GUID", objectGUID);
      domainProps.setProperty("DISTINGUISHED_NAME", distinguishedName);
      return domainProps;
   }

   public static Hashtable getADSyncResults(String objType, String dN) {
      long USN_VALUE = 0L;
      String USN_DC_NAME = "";
      String lastMethodUsed = "";
      String cookieValue = "";
      String cookieDCName = "";
      String invocation_id = "";
      Hashtable syncResults = new Hashtable();

      try {
         Criteria cr = new Criteria(new Column("ADSADSyncResults", "OBJECT_TYPE"), objType, 0);
         cr = cr.and(new Criteria(new Column("ADSADSyncResults", "BASE_DN"), dN, 0));
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncResults", cr);
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows("ADSADSyncResults");
            if (it.hasNext()) {
               Row r = (Row)it.next();
               lastMethodUsed = (String)r.get("LAST_METHOD_USED");
               if (lastMethodUsed != null && lastMethodUsed.equalsIgnoreCase("usn") && r.get("USN_VALUE") != null) {
                  USN_VALUE = (Long)r.get("USN_VALUE");
                  USN_DC_NAME = (String)r.get("USN_DC_NAME");
               }

               if (r.get("COOKIE_VALUE") != null) {
                  cookieValue = (String)r.get("COOKIE_VALUE");
                  cookieDCName = (String)r.get("COOKIE_DC_NAME");
               }

               invocation_id = r.get("INVOCATION_ID") != null ? (String)r.get("INVOCATION_ID") : "";
            }
         }

         syncResults.put("COOKIE_VALUE", cookieValue);
         syncResults.put("COOKIE_DC_NAME", cookieDCName);
         syncResults.put("USN_VALUE", USN_VALUE);
         syncResults.put("USN_DC_NAME", USN_DC_NAME);
         syncResults.put("LAST_METHOD_USED", lastMethodUsed);
         syncResults.put("INVOCATION_ID", invocation_id);
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return syncResults;
   }

   public static void changeSyncMethod(String method) {
      try {
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncSettings", (Criteria)null);
         Row row = obj.getFirstRow("ADSADSyncSettings");
         row.set("SYNC_RETRIEVAL_METHOD", method);
         obj.updateRow(row);
         CommonUtil.getPersistenceLite().update(obj);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static void updateADSyncResults(Hashtable adSyncRes, String dN, String objType) {
      try {
         Criteria cr = new Criteria(Column.getColumn("ADSADSyncResults", "BASE_DN"), dN, 0);
         cr = cr.and(new Criteria(Column.getColumn("ADSADSyncResults", "OBJECT_TYPE"), objType, 0));
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("ADSADSyncResults", cr);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getFirstRow("ADSADSyncResults");
            r.set("COOKIE_VALUE", null);
            r.set("COOKIE_DC_NAME", null);
            r.set("USN_VALUE", adSyncRes.get("USN_VALUE"));
            r.set("USN_DC_NAME", adSyncRes.get("USN_DC_NAME"));
            r.set("INVOCATION_ID", adSyncRes.get("INVOCATION_ID"));
            dataObj.updateRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(dataObj);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }
}
