package com.manageengine.ads.fw.discovery.ad.fileserver;

import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryDBInterface;
import com.manageengine.ads.fw.common.discovery.ad.ADDiscoveryNativeInterface;
import com.manageengine.ads.fw.jni.ADSNativeHandler;
import com.manageengine.ads.fw.ldap.ad.ADSADListener;
import java.util.ArrayList;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class FileServerNativeImpl implements ADDiscoveryNativeInterface, ADSADListener {
   private static Logger logger = Logger.getLogger("ADSLogger");
   ArrayList attributeList = null;
   ArrayList list = null;
   String tableName = null;
   private ADDiscoveryDBInterface domainDB = null;
   String domainName = null;
   boolean shutDown = false;
   boolean nativeCompleted = false;

   @Override
   public void getDetails(Properties domainDetails, ADDiscoveryDBInterface domainDB, boolean deleteAndUpdate) throws Exception {
      if (deleteAndUpdate) {
         domainDB.deleteDetails(domainDetails);
      }

      this.domainName = domainDetails.getProperty("DOMAIN_NAME");
      this.attributeList = new ArrayList();
      this.list = new ArrayList();
      this.attributeList.add("name");
      this.attributeList.add("objectGUID");
      this.attributeList.add("dNSHostName");
      this.attributeList.add("objectClass");
      this.nativeCompleted = false;
      this.domainDB = domainDB;
      FileServerNativeImpl.Action action = new FileServerNativeImpl.Action(domainDetails, this);
      action.start();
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
      try {
         synchronized (FileServerNativeImpl.class) {
            this.list.add(prop);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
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
            synchronized (FileServerNativeImpl.class) {
               l = this.list;
               this.list = new ArrayList();
            }

            Properties p = new Properties();
            p.put("DOMAIN_NAME", this.domainName);
            p.put("FILE_SERVERS", l);
            this.domainDB.addDetails(p);
         }
      } catch (Exception var5) {
         this.list = new ArrayList();
         logger.log(Level.INFO, "clearing list when exception occurs.");
         var5.printStackTrace();
      }
   }

   private class Action extends Thread {
      private FileServerNativeImpl listener;
      private Properties domainDetails;

      public Action(Properties domainDetails, FileServerNativeImpl listener) {
         this.listener = listener;
         this.domainDetails = domainDetails;
      }

      @Override
      public void run() {
         try {
            String searchString = "(&(objectCategory=computer)(objectClass=computer)(operatingSystem=*server*))";
            ADSNativeHandler.getObjects(
               this.domainDetails,
               this.domainDetails.getProperty("DEFAULT_NAMING_CONTEXT"),
               FileServerNativeImpl.this.attributeList,
               searchString,
               this.listener
            );
            FileServerNativeImpl.this.nativeCompleted = true;
         } catch (Exception var2) {
            var2.printStackTrace();
         }

         FileServerNativeImpl.this.checkCompletedStatus();
      }
   }
}
