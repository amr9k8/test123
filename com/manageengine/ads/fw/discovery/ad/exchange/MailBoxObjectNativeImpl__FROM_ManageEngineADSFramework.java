package com.manageengine.ads.fw.discovery.ad.exchange;

import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryDBInterface;
import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryNativeInterface;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ldap.ad.ADSADListener;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MailBoxObjectNativeImpl implements ADDiscoveryNativeInterface, ADSADListener {
   private static Logger logger = Logger.getLogger("ADSLogger");
   ArrayList attributeList = null;
   ArrayList list = null;
   String domainName = null;
   boolean shutDown = false;
   boolean nativeCompleted = false;
   private ADDiscoveryDBInterface domainDB = null;
   private Object mailboxSyncObj = new Object();

   @Override
   public void getDetails(Properties domainDetails, ADDiscoveryDBInterface domainDB, boolean deleteAndUpdate) throws Exception {
      if (deleteAndUpdate) {
         domainDB.deleteDetails(domainDetails);
      }

      this.domainName = domainDetails.getProperty("DOMAIN_NAME");
      this.attributeList = new ArrayList();
      this.list = new ArrayList();
      this.attributeList.add("name");
      this.attributeList.add("distinguishedName");
      this.attributeList.add("samAccountName");
      this.attributeList.add("mail");
      this.attributeList.add("objectClass");
      this.attributeList.add("homeMDB");
      this.attributeList.add("objectGUID");
      this.attributeList.add("msExchRecipientTypeDetails");
      this.attributeList.add("mailNickname");
      this.attributeList.add("canonicalName");
      this.attributeList.add("userPrincipalName");
      this.attributeList.add("displayName");
      this.attributeList.add("legacyExchangeDN");
      this.attributeList.add("userAccountControl");
      this.attributeList.add("msExchMobileMailboxPolicyLink");
      this.attributeList.add("msExchMailboxAuditEnable");
      this.nativeCompleted = false;
      this.domainDB = domainDB;
      new MailBoxObjectNativeImpl.Action(domainDetails, this);
      this.checkCompletedStatus();
   }

   private void checkCompletedStatus() {
      while (!this.nativeCompleted || this.list.size() > 0) {
         try {
            this.process();
            Thread.sleep(500L);
         } catch (Exception var2) {
            var2.printStackTrace();
         }
      }
   }

   @Override
   public void addRow(Properties prop) {
      synchronized (this.mailboxSyncObj) {
         this.list.add(prop);
      }
   }

   public void shutDown() {
      this.shutDown = true;
   }

   @Override
   public boolean isCompleted() {
      return this.shutDown;
   }

   @Override
   public ArrayList<String> getOUToTriggerFullSync() {
      return new ArrayList<>();
   }

   private void process() {
      try {
         if (this.list.size() > 0) {
            ArrayList l = null;
            synchronized (this.mailboxSyncObj) {
               l = this.list;
               this.list = new ArrayList();
            }

            synchronized (MailBoxObjectNativeImpl.class) {
               Properties p = new Properties();
               p.put("DOMAIN_NAME", this.domainName);
               p.put("MAIL_BOX_OBJS", l);
               this.domainDB.addDetails(p);
            }
         }
      } catch (Exception var7) {
         this.list = new ArrayList();
         logger.log(Level.INFO, "clearing list when exception occurs.");
         var7.printStackTrace();
      }
   }

   private class Action extends Thread {
      private MailBoxObjectNativeImpl listener;
      private Properties domainDetails;

      public Action(Properties domainDetails, MailBoxObjectNativeImpl listener) {
         this.listener = listener;
         this.domainDetails = domainDetails;
         this.start();
      }

      @Override
      public void run() {
         try {
            String searchString = "(&(mailnickname=*)(|(&(objectCategory=person)(objectClass=user)(!(homeMDB=*))(!(msExchHomeServerName=*)))(&(objectCategory=person)(objectClass=user)(|(homeMDB=*)(msExchHomeServerName=*)))(&(objectCategory=person)(objectClass=contact))(objectCategory=group)(objectCategory=publicFolder)(objectCategory=msExchDynamicDistributionList)))";
            ADSNativeHandler.getObjects(
               this.domainDetails,
               this.domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"),
               MailBoxObjectNativeImpl.this.attributeList,
               searchString,
               this.listener
            );
         } catch (Exception var2) {
            var2.printStackTrace();
         }

         MailBoxObjectNativeImpl.this.nativeCompleted = true;
         MailBoxObjectNativeImpl.this.checkCompletedStatus();
      }
   }
}
