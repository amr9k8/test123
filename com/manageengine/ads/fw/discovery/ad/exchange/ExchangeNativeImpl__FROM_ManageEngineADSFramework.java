package com.manageengine.ads.fw.discovery.ad.exchange;

import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryDBInterface;
import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryNativeInterface;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.util.StrUtil;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ExchangeNativeImpl implements ADDiscoveryNativeInterface {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public void getDetails(Properties domainDetails, ADDiscoveryDBInterface domainDB, boolean deleteAndUpdate) throws Exception {
      if (deleteAndUpdate) {
         domainDB.deleteDetails(domainDetails);
      }

      String domainName = domainDetails.getProperty("DOMAIN_NAME");
      Properties resultProp = new Properties();
      getExchangeServers(domainDetails, resultProp);
      getExchangeOfflineAddressList(domainDetails, resultProp);
      domainDB.addDetails(resultProp);
   }

   public static Integer getExchType(String exchVersion) {
      Integer type = 2003;
      if (exchVersion.startsWith("Version 8")) {
         type = 2007;
      } else if (exchVersion.startsWith("Version 14")) {
         type = 2010;
      } else if (exchVersion.startsWith("Version 15")) {
         type = 2013;
      }

      return type;
   }

   public static void getExchangeServers(Properties domainDetails, Properties resultProp) {
      try {
         String domainName = domainDetails.getProperty("DOMAIN_NAME");
         ArrayList organizationAttributes = new ArrayList();
         organizationAttributes.add("name");
         organizationAttributes.add("distinguishedName");
         logger.log(Level.FINE, "Getting msExchOrganizationContainers...");
         ArrayList organizationList = ADSNativeHandler.getObjectsWithOutListener(
            domainDetails, domainDetails.getProperty("CONFIGURATION_NAMING_CONTEXT"), organizationAttributes, "(objectCategory=msExchOrganizationContainer)"
         );
         logger.log(Level.FINE, "Organization Containers for the Domain " + domainName + " is : " + organizationList);
         logger.log(Level.FINE, "Organization Containers Count: " + organizationList.size());

         for (int i = 0; i < organizationList.size(); i++) {
            Properties p = (Properties)organizationList.get(i);
            String organizationName = StrUtil.getString(p, "name");
            String organizationDN = StrUtil.getString(p, "distinguishedName");
            ArrayList adminGrpContAttrs = new ArrayList();
            adminGrpContAttrs.add("name");
            adminGrpContAttrs.add("distinguishedName");
            logger.log(Level.FINE, "Getting msExchAdminGroupContainers...");
            ArrayList adminGrpContList = ADSNativeHandler.getObjectsWithOutListener(
               domainDetails, organizationDN, adminGrpContAttrs, "(objectCategory=msExchAdminGroupContainer)"
            );
            logger.log(Level.FINE, "AdminGroup Containers for the Organization Container " + organizationDN + " is : " + adminGrpContList);
            logger.log(Level.FINE, "AdminGroup Containers Count: " + adminGrpContList.size());

            for (int a = 0; a < adminGrpContList.size(); a++) {
               Properties adminGrpCont = (Properties)adminGrpContList.get(a);
               String adminGrpContName = StrUtil.getString(adminGrpCont, "name");
               String adminGrpContDN = StrUtil.getString(adminGrpCont, "distinguishedName");
               ArrayList adminGroupAttributes = new ArrayList();
               adminGroupAttributes.add("name");
               adminGroupAttributes.add("distinguishedName");
               adminGroupAttributes.add("legacyExchangeDN");
               logger.log(Level.FINE, "Getting msExchAdminGroups...");
               ArrayList adminGroupList = ADSNativeHandler.getObjectsWithOutListener(
                  domainDetails, adminGrpContDN, adminGroupAttributes, "(objectCategory=msExchAdminGroup)"
               );
               logger.log(Level.FINE, "AdminGroups for the AdminGroup Container " + adminGrpContDN + " is : " + adminGroupList);
               logger.log(Level.FINE, "AdminGroups Count : " + adminGroupList.size());
               ArrayList exchAdminGroupsList = new ArrayList();

               for (int j = 0; j < adminGroupList.size(); j++) {
                  Properties p1 = (Properties)adminGroupList.get(j);
                  String adminGroupName = StrUtil.getString(p1, "name");
                  String adminGroupDN = StrUtil.getString(p1, "distinguishedName");
                  String adminGroupLegacyDN = StrUtil.getString(p1, "legacyExchangeDN");
                  Properties exchAdminGroups = new Properties();
                  exchAdminGroups.put("DOMAIN_NAME", domainName);
                  exchAdminGroups.put("ADMIN_GROUP_NAME", organizationName + "/" + adminGroupName);
                  exchAdminGroups.put("ADMIN_GROUP_DN", adminGroupDN);
                  exchAdminGroups.put("ADMIN_GRP_LEGACYDN", adminGroupLegacyDN);
                  ArrayList serverContAttrs = new ArrayList();
                  serverContAttrs.add("distinguishedName");
                  serverContAttrs.add("adminDisplayName");
                  logger.log(Level.FINE, "Getting msExchServersContainers...");
                  ArrayList serverContList = ADSNativeHandler.getObjectsWithOutListener(
                     domainDetails, adminGroupDN, serverContAttrs, "(objectCategory=msExchServersContainer)"
                  );
                  logger.log(Level.FINE, "Exch Servers Containers for the AdminGroup" + adminGroupDN + " is : " + serverContList);
                  logger.log(Level.FINE, "Exch Servers Containers Count :" + serverContList.size());

                  for (int b = 0; b < serverContList.size(); b++) {
                     Properties serverCont = (Properties)serverContList.get(b);
                     String serverContName = StrUtil.getString(serverCont, "adminDisplayName");
                     String serverContDN = StrUtil.getString(serverCont, "distinguishedName");
                     ArrayList serverListAttributes = new ArrayList();
                     serverListAttributes.add("distinguishedName");
                     serverListAttributes.add("adminDisplayName");
                     serverListAttributes.add("legacyExchangeDN");
                     serverListAttributes.add("serialNumber");
                     logger.log(Level.FINE, "Getting msExchExchangeServers...");
                     ArrayList serverList = ADSNativeHandler.getObjectsWithOutListener(
                        domainDetails, serverContDN, serverListAttributes, "(objectCategory=msExchExchangeServer)"
                     );
                     logger.log(Level.FINE, "Server List for the server Container " + serverContDN + " is : " + serverList);
                     logger.log(Level.FINE, "Server Count: " + serverList.size());
                     ArrayList exchangeServersList = new ArrayList();

                     for (int k = 0; k < serverList.size(); k++) {
                        Properties p2 = (Properties)serverList.get(k);
                        String serverName = StrUtil.getString(p2, "adminDisplayName");
                        String serverDN = StrUtil.getString(p2, "distinguishedName");
                        String legacyExchangeDN = StrUtil.getString(p2, "legacyExchangeDN");
                        String version = StrUtil.getString(p2, "serialNumber");
                        logger.log(Level.FINE, "Exchange version : " + version);
                        Properties exchangeServers = new Properties();
                        exchangeServers.put("DOMAIN_NAME", domainName);
                        exchangeServers.put("SERVER_NAME", organizationName + "/" + adminGroupName + "/" + serverName);
                        exchangeServers.put("SERVER_DISTINGUISHED_NAME", serverDN);
                        exchangeServers.put("LEGACY_EXCHANGE_DN", legacyExchangeDN);
                        exchangeServers.put("VERSION", version);
                        Integer exchType = getExchType(version);
                        exchangeServers.put("EXCH_TYPE", exchType);
                        if (exchType >= 2010) {
                           ArrayList uriAttributes = new ArrayList();
                           uriAttributes.add("msExchInternalHostName");
                           ArrayList connectionUriList = ADSNativeHandler.getObjectsWithOutListener(
                              domainDetails, serverDN, uriAttributes, "(&(objectClass=msExchPowerShellVirtualDirectory)(msExchInternalHostName=*))"
                           );
                           if (!connectionUriList.isEmpty()) {
                              String uri = StrUtil.getString((Properties)connectionUriList.get(0), "msExchInternalHostName");
                              exchangeServers.put("CONNECTION_URI", uri);
                           }
                        }

                        new ArrayList();
                        ArrayList var45;
                        if (exchType >= 2010) {
                           var45 = getDAGMailBoxStores(domainDetails, adminGroupDN, serverDN);
                        } else {
                           var45 = getMailBoxStores(domainDetails, serverDN);
                        }

                        if (!var45.isEmpty()) {
                           exchangeServers.put("MAIL_BOX_STORES", var45);
                        }

                        exchangeServersList.add(exchangeServers);
                     }

                     if (!exchangeServersList.isEmpty()) {
                        exchAdminGroups.put("EXCH_SERVERS", exchangeServersList);
                     }
                  }

                  exchAdminGroupsList.add(exchAdminGroups);
               }

               if (!exchAdminGroupsList.isEmpty()) {
                  resultProp.put("EXCH_ADMIN_GROUPS", exchAdminGroupsList);
               }
            }
         }

         getPolicies(domainDetails, organizationList, resultProp);
      } catch (Exception var44) {
         var44.printStackTrace();
      }
   }

   public static void getPolicies(Properties domainDetails, ArrayList organizationList, Properties resultProp) {
      try {
         ArrayList exchRetensionList = new ArrayList();
         ArrayList exchRBACList = new ArrayList();
         ArrayList exchOWAMailboxList = new ArrayList();
         ArrayList exchSharingList = new ArrayList();
         ArrayList exchActiveSyncList = new ArrayList();
         ArrayList exchUMRecipientList = new ArrayList();
         ArrayList exchUMDialPlanList = new ArrayList();
         String domainName = domainDetails.getProperty("DOMAIN_NAME");

         for (int i = 0; i < organizationList.size(); i++) {
            Properties p = (Properties)organizationList.get(i);
            String organizationName = StrUtil.getString(p, "name");
            String organizationDN = StrUtil.getString(p, "distinguishedName");
            ArrayList exchPolicyAttrs = new ArrayList();
            exchPolicyAttrs.add("name");
            exchPolicyAttrs.add("objectGUID");
            exchPolicyAttrs.add("distinguishedName");
            ArrayList exchMailboxRecipientTemplate = ADSNativeHandler.getObjectsWithOutListener(
               domainDetails, organizationDN, exchPolicyAttrs, "(objectCategory=msExchMailboxRecipientTemplate)"
            );
            exchRetensionList.addAll(updateExchangePolicyTables(domainName, exchMailboxRecipientTemplate));
            logger.log(Level.FINE, "exchRetensionList" + exchRetensionList);
            ArrayList exchRBACPolicy = ADSNativeHandler.getObjectsWithOutListener(
               domainDetails, organizationDN, exchPolicyAttrs, "(objectCategory=msExchRBACPolicy)"
            );
            exchRBACList.addAll(updateExchangePolicyTables(domainName, exchRBACPolicy));
            logger.log(Level.FINE, "exchRBACList" + exchRBACList);
            ArrayList exchOWAMailboxPolicy = ADSNativeHandler.getObjectsWithOutListener(
               domainDetails, organizationDN, exchPolicyAttrs, "(objectCategory=msExchOWAMailboxPolicy)"
            );
            exchOWAMailboxList.addAll(updateExchangePolicyTables(domainName, exchOWAMailboxPolicy));
            logger.log(Level.FINE, "exchOWAMailboxList" + exchOWAMailboxList);
            ArrayList exchSharingPolicy = ADSNativeHandler.getObjectsWithOutListener(
               domainDetails, organizationDN, exchPolicyAttrs, "(objectCategory=msExchSharingPolicy)"
            );
            exchSharingList.addAll(updateExchangePolicyTables(domainName, exchSharingPolicy));
            logger.log(Level.FINE, "exchSharingList" + exchSharingList);
            ArrayList exchActiveSyncPolicy = ADSNativeHandler.getObjectsWithOutListener(
               domainDetails, organizationDN, exchPolicyAttrs, "(objectCategory=msExchMobileMailboxPolicy)"
            );
            exchActiveSyncList.addAll(updateExchangePolicyTables(domainName, exchActiveSyncPolicy));
            logger.log(Level.FINE, "exchActiveSyncList" + exchActiveSyncList);
            ArrayList exRecipentTemplate = (ArrayList)exchPolicyAttrs.clone();
            exRecipentTemplate.add("msExchUMMailboxPolicyDialPlanLink");
            exRecipentTemplate.add("msExchUMPinPolicyMinPasswordLength");
            ArrayList exchUMRecipientPolicy = ADSNativeHandler.getObjectsWithOutListener(
               domainDetails, organizationDN, exRecipentTemplate, "(objectCategory=msExchUMRecipientTemplate)"
            );
            exchUMRecipientList.addAll(updateUMRecipientPolicyTable(domainName, exchUMRecipientPolicy));
            logger.log(Level.FINE, "exchUMRecipientList" + exchUMRecipientList);
            exchPolicyAttrs.add("msExchUMPhoneContext");
            exchPolicyAttrs.add("msExchUMNumberingPlanDigits");
            exchPolicyAttrs.add("msExchUMDialPlanURIType");
            ArrayList exchUMDialPlan = ADSNativeHandler.getObjectsWithOutListener(
               domainDetails, organizationDN, exchPolicyAttrs, "(objectCategory=msExchUMDialPlan)"
            );
            exchUMDialPlanList.addAll(updateExchangeDialPlan(domainName, exchUMDialPlan));
            logger.log(Level.FINE, "exchUMDialPlanList" + exchUMDialPlanList);
         }

         if (!exchRetensionList.isEmpty()) {
            resultProp.put("EXCH_RETENSION", exchRetensionList);
         }

         if (!exchRBACList.isEmpty()) {
            resultProp.put("EXCH_RBAC", exchRBACList);
         }

         if (!exchOWAMailboxList.isEmpty()) {
            resultProp.put("EXCH_OWA_MAIL", exchOWAMailboxList);
         }

         if (!exchSharingList.isEmpty()) {
            resultProp.put("EXCH_SHARING", exchSharingList);
         }

         if (!exchActiveSyncList.isEmpty()) {
            resultProp.put("EXCH_ACTIVE_SYNC", exchActiveSyncList);
         }

         if (!exchUMRecipientList.isEmpty()) {
            resultProp.put("EXCH_UM_RECIPIENT", exchUMRecipientList);
         }

         if (!exchUMDialPlanList.isEmpty()) {
            resultProp.put("EXCH_UM_DAIL_PLAN", exchUMDialPlanList);
         }
      } catch (Exception var24) {
         var24.printStackTrace();
      }
   }

   public static ArrayList updateUMRecipientPolicyTable(String domainName, ArrayList policyList) {
      ArrayList list = new ArrayList();

      for (int count = 0; count < policyList.size(); count++) {
         Properties prop = (Properties)policyList.get(count);
         ArrayList name = (ArrayList)prop.get("name");
         ArrayList objectGuid = (ArrayList)prop.get("objectGUID");
         ArrayList distinguishedName = (ArrayList)prop.get("distinguishedName");
         ArrayList dialPlanLink = (ArrayList)prop.get("msExchUMMailboxPolicyDialPlanLink");
         ArrayList minPasswordLength = (ArrayList)prop.get("msExchUMPinPolicyMinPasswordLength");
         Properties p = new Properties();
         p.put("DOMAIN_NAME", domainName);
         p.put("OBJECT_GUID", (String)objectGuid.get(0));
         p.put("POLICY_NAME", (String)name.get(0));
         p.put("POLICY_DISTINGUISHED_NAME", (String)distinguishedName.get(0));
         p.put("DIAL_PLAN_LINK", (String)dialPlanLink.get(0));
         p.put("MIN_PASSWORD_LENGTH", (String)minPasswordLength.get(0));
         list.add(p);
      }

      return list;
   }

   public static ArrayList updateExchangeDialPlan(String domainName, ArrayList policyList) {
      ArrayList list = new ArrayList();

      for (int count = 0; count < policyList.size(); count++) {
         Properties prop = (Properties)policyList.get(count);
         ArrayList name = (ArrayList)prop.get("name");
         ArrayList objectGuid = (ArrayList)prop.get("objectGUID");
         ArrayList distinguishedName = (ArrayList)prop.get("distinguishedName");
         ArrayList phoneContext = (ArrayList)prop.get("msExchUMPhoneContext");
         ArrayList numberingPlanDigits = (ArrayList)prop.get("msExchUMNumberingPlanDigits");
         ArrayList dialPlanUriTypeList = (ArrayList)prop.get("msExchUMDialPlanURIType");
         Properties p = new Properties();
         p.put("DOMAIN_NAME", domainName);
         p.put("OBJECT_GUID", (String)objectGuid.get(0));
         p.put("POLICY_NAME", (String)name.get(0));
         p.put("DISTINGUISHED_NAME", (String)distinguishedName.get(0));
         p.put("PHONE_CONTEXT_NAME", (String)phoneContext.get(0));
         p.put("EXTENSION_MIN_COUNT", (String)numberingPlanDigits.get(0));
         p.put("DIAL_PLAN_URI_TYPE", new Integer((String)dialPlanUriTypeList.get(0)));
         list.add(p);
      }

      return list;
   }

   public static ArrayList updateExchangePolicyTables(String domainName, ArrayList policyList) {
      ArrayList list = new ArrayList();

      for (int count = 0; count < policyList.size(); count++) {
         Properties prop = (Properties)policyList.get(count);
         ArrayList name = (ArrayList)prop.get("name");
         ArrayList objectGuid = (ArrayList)prop.get("objectGUID");
         ArrayList distinguishedName = (ArrayList)prop.get("distinguishedName");
         Properties p = new Properties();
         p.put("DOMAIN_NAME", domainName);
         p.put("OBJECT_GUID", (String)objectGuid.get(0));
         p.put("POLICY_NAME", (String)name.get(0));
         p.put("POLICY_DISTINGUISHED_NAME", (String)distinguishedName.get(0));
         list.add(p);
      }

      return list;
   }

   public static ArrayList getDAGMailBoxStores(Properties domainDetails, String adminGroupDN, String serverDistinguishedName) {
      ArrayList list = new ArrayList();

      try {
         ArrayList storageGroupAttributes = new ArrayList();
         storageGroupAttributes.add("distinguishedName");
         storageGroupAttributes.add("name");
         logger.log(Level.FINE, "Getting msExchMDBContainer..");
         ArrayList databaseContainers = ADSNativeHandler.getObjectsWithOutListener(
            domainDetails, adminGroupDN, storageGroupAttributes, "(objectCategory=msExchMDBContainer)"
         );
         logger.log(Level.FINE, "Database containers in admingroup " + adminGroupDN + " is " + databaseContainers);
         logger.log(Level.FINE, "msExchMDBContainer Count :" + databaseContainers.size());

         for (int i = 0; i < databaseContainers.size(); i++) {
            Properties p = (Properties)databaseContainers.get(i);
            String databaseContainerDN = StrUtil.getString(p, "distinguishedName");
            ArrayList storeAttributes = new ArrayList();
            storeAttributes.add("name");
            storeAttributes.add("distinguishedName");
            storeAttributes.add("objectGUID");
            storeAttributes.add("canonicalName");
            storeAttributes.add("mail");
            storeAttributes.add("msExchEDBFile");
            storeAttributes.add("msExchSLVFile");
            storeAttributes.add("mDBStorageQuota");
            storeAttributes.add("mDBOverHardQuotaLimit");
            String searchString = "(&(objectCategory=msExchPrivateMDB)(msExchOwningServer=" + serverDistinguishedName + "))";
            logger.log(Level.FINE, "Getting msExchPrivateMDB...");
            ArrayList storeList = ADSNativeHandler.getObjectsWithOutListener(domainDetails, databaseContainerDN, storeAttributes, searchString);
            logger.log(Level.FINE, "Store List for the Storage Group " + databaseContainerDN + " is : " + storeList);
            logger.log(Level.FINE, "storeList count " + storeList.size());

            for (int k = 0; k < storeList.size(); k++) {
               Properties p1 = (Properties)storeList.get(k);
               String storeName = StrUtil.getString(p1, "name");
               String storeDN = StrUtil.getString(p1, "distinguishedName");
               Properties mailBoxStores = new Properties();
               mailBoxStores.put("STORE_NAME", storeName);
               mailBoxStores.put("STORE_DISTINGUISHED_NAME", storeDN);
               mailBoxStores.put("STORE_GUID", StrUtil.getString(p1, "objectGUID"));
               mailBoxStores.put("CANONICAL_NAME", StrUtil.getString(p1, "canonicalName"));
               mailBoxStores.put("STORE_EMAIL", StrUtil.getString(p1, "mail"));
               mailBoxStores.put("EDB_PATH", StrUtil.getString(p1, "msExchEDBFile"));
               mailBoxStores.put("STM_PATH", StrUtil.getString(p1, "msExchSLVFile"));
               mailBoxStores.put("STORAGE_QUOTA_LIMIT", StrUtil.getString(p1, "mDBStorageQuota"));
               mailBoxStores.put("HARD_QUOTA_LIMIT", StrUtil.getString(p1, "mDBOverHardQuotaLimit"));
               list.add(mailBoxStores);
            }
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      return list;
   }

   public static ArrayList getMailBoxStores(Properties domainDetails, String serverDistinguishedName) {
      ArrayList list = new ArrayList();

      try {
         ArrayList informStoreAtts = new ArrayList();
         informStoreAtts.add("adminDisplayName");
         informStoreAtts.add("distinguishedName");
         informStoreAtts.add("name");
         logger.log(Level.FINE, "Getting msExchInformationStores..");
         ArrayList informationStores = ADSNativeHandler.getObjectsWithOutListener(
            domainDetails, serverDistinguishedName, informStoreAtts, "(objectCategory=msExchInformationStore)"
         );
         logger.log(Level.FINE, "Information Stores for the Exchange server: " + serverDistinguishedName + " is " + informationStores);
         logger.log(Level.FINE, "Information Stores Count: " + informationStores.size());

         for (int a = 0; a < informationStores.size(); a++) {
            Properties informStore = (Properties)informationStores.get(a);
            String informStoreName = StrUtil.getString(informStore, "adminDisplayName");
            String informStoreDN = StrUtil.getString(informStore, "distinguishedName");
            ArrayList storageGroupAttributes = new ArrayList();
            storageGroupAttributes.add("adminDisplayName");
            storageGroupAttributes.add("distinguishedName");
            storageGroupAttributes.add("name");
            logger.log(Level.FINE, "Getting msExchStorageGroups..");
            ArrayList storageGroups = ADSNativeHandler.getObjectsWithOutListener(
               domainDetails, informStoreDN, storageGroupAttributes, "(objectCategory=msExchStorageGroup)"
            );
            logger.log(Level.FINE, "StorageGroups for the information store " + informStoreDN + " is " + storageGroups);
            logger.log(Level.FINE, "StorageGroups Count :" + storageGroups.size());

            for (int i = 0; i < storageGroups.size(); i++) {
               Properties p = (Properties)storageGroups.get(i);
               String storageGroupName = StrUtil.getString(p, "adminDisplayName");
               if (storageGroupName == null || storageGroupName.equals("")) {
                  storageGroupName = StrUtil.getString(p, "name");
               }

               String storageGroupDN = StrUtil.getString(p, "distinguishedName");
               ArrayList storeAttributes = new ArrayList();
               storeAttributes.add("name");
               storeAttributes.add("distinguishedName");
               storeAttributes.add("objectGUID");
               storeAttributes.add("canonicalName");
               storeAttributes.add("mail");
               storeAttributes.add("msExchEDBFile");
               storeAttributes.add("msExchSLVFile");
               storeAttributes.add("mDBStorageQuota");
               storeAttributes.add("mDBOverHardQuotaLimit");
               logger.log(Level.FINE, "Getting msExchPrivateMDB...");
               ArrayList storeList = ADSNativeHandler.getObjectsWithOutListener(
                  domainDetails, storageGroupDN, storeAttributes, "(objectCategory=msExchPrivateMDB)"
               );
               logger.log(Level.FINE, "Store List for the Storage Group " + storageGroupDN + " is : " + storeList);
               logger.log(Level.FINE, "storeList count " + storeList.size());

               for (int k = 0; k < storeList.size(); k++) {
                  Properties p1 = (Properties)storeList.get(k);
                  String storeName = StrUtil.getString(p1, "name");
                  String storeDN = StrUtil.getString(p1, "distinguishedName");
                  Properties mailBoxStores = new Properties();
                  mailBoxStores.put("STORE_NAME", storageGroupName + "/" + storeName);
                  mailBoxStores.put("STORE_DISTINGUISHED_NAME", storeDN);
                  mailBoxStores.put("STORE_GUID", StrUtil.getString(p1, "objectGUID"));
                  mailBoxStores.put("CANONICAL_NAME", StrUtil.getString(p1, "canonicalName"));
                  mailBoxStores.put("STORE_EMAIL", StrUtil.getString(p1, "mail"));
                  mailBoxStores.put("EDB_PATH", StrUtil.getString(p1, "msExchEDBFile"));
                  mailBoxStores.put("STM_PATH", StrUtil.getString(p1, "msExchSLVFile"));
                  mailBoxStores.put("STORAGE_QUOTA_LIMIT", StrUtil.getString(p1, "mDBStorageQuota"));
                  mailBoxStores.put("HARD_QUOTA_LIMIT", StrUtil.getString(p1, "mDBOverHardQuotaLimit"));
                  list.add(mailBoxStores);
               }
            }
         }
      } catch (Exception var22) {
         var22.printStackTrace();
      }

      return list;
   }

   public static void getExchangeOfflineAddressList(Properties domainDetails, Properties resultProp) {
      try {
         String domainName = domainDetails.getProperty("DOMAIN_NAME");
         ArrayList exchangeOfflineAddressList = new ArrayList();
         ArrayList offlineAddAttr = new ArrayList();
         offlineAddAttr.add("name");
         offlineAddAttr.add("distinguishedName");
         ArrayList offlineAddressList = ADSNativeHandler.getObjectsWithOutListener(
            domainDetails, domainDetails.getProperty("CONFIGURATION_NAMING_CONTEXT"), offlineAddAttr, "(objectCategory=msExchOAB)"
         );
         logger.log(Level.FINE, "addExchangeOfflineAddressList for" + domainName + " is : " + offlineAddressList);

         for (int i = 0; i < offlineAddressList.size(); i++) {
            Properties p = (Properties)offlineAddressList.get(i);
            String offlineAddListName = StrUtil.getString(p, "name");
            String offlineAddListDN = StrUtil.getString(p, "distinguishedName");
            Properties prop = new Properties();
            prop.put("DOMAIN_NAME", domainName);
            prop.put("OFFLINE_ADDLIST_NAME", offlineAddListName);
            prop.put("OFFLINE_ADDLIST_DN", offlineAddListDN);
            exchangeOfflineAddressList.add(prop);
         }

         if (!exchangeOfflineAddressList.isEmpty()) {
            resultProp.put("EXCH_OFFLINE_ADDR", exchangeOfflineAddressList);
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }
}
