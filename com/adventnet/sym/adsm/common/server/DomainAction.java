package com.adventnet.sym.adsm.common.server;

import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.admin.RestrictUsersHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.manageengine.ads.fw.adsync.ADSyncHandler;
import com.manageengine.adssp.server.configuration.util.CustomPolicyUtil;
import com.manageengine.adssp.server.util.OUUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DomainAction {
   public static ArrayList<String> containerAttribList = new ArrayList<>(Arrays.asList("cn", "distinguishedName", "objectGUID", "canonicalName"));
   private static Logger logger = Logger.getLogger(DomainAction.class.getName());

   public static void addOUs(String domainName, Long loginId, boolean isFullSync) throws Exception {
      try {
         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, loginId);
         domainDetails.put("NEED_DN", "true");
         ADSyncHandler.synchronizeData(domainDetails, new String[]{"organizationalUnit"}, true, isFullSync);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void addContainers(String domainName, Long loginId) throws Exception {
      Hashtable hash = new Hashtable();
      ArrayList ouList = new ArrayList();

      try {
         Properties domainDetails = ADHandler.getDomainDetails(domainName, loginId);
         String defaultNamingContext = domainDetails.getProperty("DEFAULT_NAMING_CONTEXT");
         ArrayList userProps = null;

         try {
            userProps = ADHandler.getObjectsWithOutListener(
               domainDetails, defaultNamingContext, containerAttribList, "(distinguishedName=CN=Users," + defaultNamingContext + ")"
            );
         } catch (NativeException var18) {
            hash.put("adssp.layout.domain_setting.view_domains.update_ou", var18);
         } catch (Exception var19) {
            var19.printStackTrace();
         }

         if (userProps != null && !userProps.isEmpty()) {
            Properties userProp = (Properties)userProps.get(0);
            ArrayList l = (ArrayList)userProp.get("cn");
            userProp.put("ou", l);
            DomainUtil.changeGuidFormat(userProp);
            ouList.add(userProp);
         }

         ArrayList compProps = null;

         try {
            compProps = ADHandler.getObjectsWithOutListener(
               domainDetails, defaultNamingContext, containerAttribList, "(distinguishedName=CN=Computers," + defaultNamingContext + ")"
            );
         } catch (NativeException var16) {
            hash.put("adssp.layout.domain_setting.view_domains.update_ou", var16);
         } catch (Exception var17) {
            var17.printStackTrace();
         }

         if (compProps != null && !compProps.isEmpty()) {
            Properties compProp = (Properties)compProps.get(0);
            ArrayList l = (ArrayList)compProp.get("cn");
            compProp.put("ou", l);
            DomainUtil.changeGuidFormat(compProp);
            ouList.add(compProp);
         }

         DataObject dataObj = CommonUtil.getPersistence().constructDataObject();

         for (int i = 0; i < ouList.size(); i++) {
            Properties prop = (Properties)ouList.get(i);
            Row r = new Row("ADSMOUDetails");
            r.set("DOMAIN_NAME", domainName);
            String[] ar = new String[]{"ou", "distinguishedName", "objectGUID", "canonicalName", "distinguishedName"};
            String[] ar1 = new String[]{"NAME", "DISTINGUISHED_NAME", "OBJECT_GUID", "CANONICAL_NAME", "PARENT_OU_DN"};

            for (int k = 0; k < ar.length; k++) {
               if (prop.containsKey(ar[k])) {
                  ArrayList l = (ArrayList)prop.get(ar[k]);
                  if (ar1[k].equals("PARENT_OU_DN")) {
                     r.set(ar1[k], OUUtil.getParentOUDN((String)l.get(l.size() - 1)));
                  } else {
                     r.set(ar1[k], (String)l.get(l.size() - 1));
                  }
               } else {
                  r.set(ar1[k], null);
               }
            }

            dataObj.addRow(r);
         }

         CommonUtil.getPersistenceLite().add(dataObj);
         PolicyHandler.UpdatePolicyCriteriaOUGroups(domainName, "OU");
      } catch (Exception var20) {
         var20.printStackTrace();
      }

      if (!hash.isEmpty()) {
         throw new ADSSPException(hash);
      }
   }

   public static void addSIDs(String domainName, Long loginId, boolean isFullSync) throws Exception {
      try {
         addUsers(domainName, loginId, isFullSync);
         addGroups(domainName, loginId, isFullSync);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void addUsers(String domainName, Long loginId, boolean isFullSync) throws Exception {
      new Hashtable();

      try {
         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, loginId);
         domainDetails.put("NEED_DN", "true");
         String dN = domainDetails.getProperty("DEFAULT_NAMING_CONTEXT");
         ADSyncHandler.synchronizeData(domainDetails, new String[]{"user"}, true, isFullSync);
         Hashtable adSyncRes = getADSyncResults("user", dN);
         if (((String)adSyncRes.get("LAST_METHOD_USED")).equalsIgnoreCase("COOKIE")) {
            ADSyncHandler.synchronizeData(domainDetails, new String[]{"custom_user"}, true, isFullSync, null, 1);
         } else {
            updateADSyncResults(adSyncRes, dN, "custom_user");
         }

         if (RestrictUsersHandler.isUnrestrictSchedulerEnabled(domainName)) {
            RestrictUsersHandler.unRestrict(domainName);
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public static void addComputers(String domainName, Long loginId, boolean isFullSync) throws Exception {
      try {
         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, loginId);
         domainDetails.put("NEED_DN", "true");
         ADSyncHandler.synchronizeData(domainDetails, new String[]{"computer"}, true, isFullSync);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static void addGroups(String domainName, Long loginId, boolean isFullSync) throws Exception {
      try {
         Properties domainDetails = DomainHandler.getConfiguredValues(domainName, loginId);
         domainDetails.put("NEED_DN", "true");
         ADSyncHandler.synchronizeData(domainDetails, new String[]{"group"}, true, isFullSync);
         addGroupMembers(domainName, loginId, false);
         PolicyHandler.UpdatePolicyCriteriaOUGroups(domainName, "GROUP");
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

         for (int i = 0; i < DomainHandler.policyNames.length; i++) {
            String str = (String)p1.get(DomainHandler.policyNames[i]);
            if (str == null) {
               str = (String)p2.get(DomainHandler.policyNames[i]);
            }

            if (str != null) {
               check = true;
               r.set(DomainHandler.columnNames[i], str);
            }
         }

         r.set("DOMAIN_NAME", domainName);
         if (check) {
            Criteria criteria = new Criteria(new Column("ADSMDomainPolicies", "DOMAIN_NAME"), domainName, 0);
            DataObject dataObj = CommonUtil.getPersistence().get("ADSMDomainPolicies", criteria);
            if (dataObj.isEmpty()) {
               dataObj.addRow(r);
               CommonUtil.getPersistence().add(dataObj);
            } else {
               dataObj.updateRow(r);
               CommonUtil.getPersistence().update(dataObj);
            }

            CustomPolicyUtil.writePwdPolicy(domainName, p1);
         }
      } catch (Exception var25) {
         var25.printStackTrace();
      } finally {
         try {
            String domainFuncLevel = updateDomainFunctionalLevel(domainName, loginId);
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

   public static String updateDomainFunctionalLevel(String domainName, Long loginId) {
      String domainFnLevelFromAD = null;

      try {
         Properties domainDetails = ADHandler.getDomainDetails(domainName, loginId);
         String domainFnLevelFromDB = (String)domainDetails.get("DOMAIN_FUNCTIONAL_LEVEL");
         NativeError nativeError = new NativeError();
         Properties details = ADHandler.GetDomainDetails(domainDetails, nativeError);
         domainFnLevelFromAD = (String)details.get("DOMAIN_FUNCTIONAL_LEVEL");
         if (!domainFnLevelFromDB.equalsIgnoreCase(domainFnLevelFromAD)) {
            Criteria criteria = new Criteria(new Column("ADSMDomainConfiguration", "DOMAIN_NAME"), domainName, 0, false);
            DataObject dbObj = CommonUtil.getPersistence().get("ADSMDomainConfiguration", criteria);
            if (!dbObj.isEmpty()) {
               Row r = dbObj.getFirstRow("ADSMDomainConfiguration");
               r.set("DOMAIN_FUNCTIONAL_LEVEL", domainFnLevelFromAD);
               dbObj.updateRow(r);
               CommonUtil.getPersistence().update(dbObj);
            }
         }
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return domainFnLevelFromAD;
   }

   public static void addPwdSettingObjects(String domainName, Long loginId) {
      try {
         ArrayList psoList = ADHandler.getPasswordSettingObjects(domainName, loginId);
         DataObject dataObj = CommonUtil.getPersistence().constructDataObject();
         if (psoList != null && psoList.size() != 0) {
            for (int i = 0; i < psoList.size(); i++) {
               Row r = new Row("ADSMDomainPSObjects");
               r.set("DOMAIN_NAME", domainName);
               Properties pso = (Properties)psoList.get(i);
               r.set("PSO_NAME", ((ArrayList)pso.get("name")).get(0));
               r.set("PSO_DIS_NAME", ((ArrayList)pso.get("distinguishedName")).get(0));

               for (int j = 0; j < DomainHandler.psoNames.length; j++) {
                  String str = (String)((ArrayList)pso.get(DomainHandler.psoNames[j])).get(0);
                  if (DomainHandler.psoNames[j].equalsIgnoreCase("msDS-MinimumPasswordAge")
                     || DomainHandler.psoNames[j].equalsIgnoreCase("msDS-MaximumPasswordAge")
                     || DomainHandler.psoNames[j].equalsIgnoreCase("msDS-LockoutDuration")) {
                     r.set(DomainHandler.psoColNames[j], Long.parseLong(str));
                  } else if (!DomainHandler.psoNames[j].equalsIgnoreCase("msDS-PasswordHistoryLength")
                     && !DomainHandler.psoNames[j].equalsIgnoreCase("msDS-MinimumPasswordLength")
                     && !DomainHandler.psoNames[j].equalsIgnoreCase("msDS-LockoutThreshold")) {
                     r.set(DomainHandler.psoColNames[j], str);
                  } else {
                     r.set(DomainHandler.psoColNames[j], Integer.parseInt(str));
                  }
               }

               dataObj.addRow(r);
            }

            Criteria criteria = new Criteria(new Column("ADSMDomainPSObjects", "DOMAIN_NAME"), domainName, 0, false);
            DataObject dbObj = CommonUtil.getPersistence().get("ADSMDomainPSObjects", criteria);
            if (!dbObj.isEmpty()) {
               CommonUtil.getPersistence().delete(criteria);
            }

            CommonUtil.getPersistence().add(dataObj);
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static void deleteDomainDatas(String domainName) {
      try {
         Column column = new Column("ADSMDomainConfiguration", "DOMAIN_NAME");
         Criteria criteria = new Criteria(column, domainName, 0, false);
         CommonUtil.getPersistenceLite().delete(criteria);
         if (MetaDataUtil.getTableDefinitionByName(CommonUtil.getDomainUserTableName(domainName)) != null) {
            CommonUtil.getPersistence().dropTable(CommonUtil.getDomainUserTableName(domainName));
         }

         if (MetaDataUtil.getTableDefinitionByName(CommonUtil.getDomainGroupTableName(domainName)) != null) {
            CommonUtil.getPersistence().dropTable(CommonUtil.getDomainGroupTableName(domainName));
         }

         if (MetaDataUtil.getTableDefinitionByName(CommonUtil.getDomainComputerTableName(domainName)) != null) {
            CommonUtil.getPersistence().dropTable(CommonUtil.getDomainComputerTableName(domainName));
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

         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         dataObject.addRow(row);
         CommonUtil.getPersistence().add(dataObject);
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
         DataObject dataObj = CommonUtil.getPersistence().get("ADSADSyncResults", cr);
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
         DataObject obj = CommonUtil.getPersistence().get("ADSADSyncSettings", (Criteria)null);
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
         DataObject dataObj = CommonUtil.getPersistence().get("ADSADSyncResults", cr);
         if (!dataObj.isEmpty()) {
            Row r = dataObj.getFirstRow("ADSADSyncResults");
            r.set("COOKIE_VALUE", null);
            r.set("COOKIE_DC_NAME", null);
            r.set("USN_VALUE", adSyncRes.get("USN_VALUE"));
            r.set("USN_DC_NAME", adSyncRes.get("USN_DC_NAME"));
            r.set("INVOCATION_ID", adSyncRes.get("INVOCATION_ID"));
            dataObj.updateRow(r);
            CommonUtil.getPersistence().update(dataObj);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }
}
