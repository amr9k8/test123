package com.manageengine.ads.fw.adsync.syncstatusupdater;

import com.manageengine.ads.fw.adsync.ADSyncLoadBalancer;
import com.manageengine.ads.fw.adsync.AsynchronousADSyncThreadHandler;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSyncStatusObject {
   private static Logger logger = Logger.getLogger(ADSyncLoadBalancer.class.getName());
   private Long regId = null;
   public String syncStatusMsg = null;
   public Boolean isNonRangedSyncCompleted = Boolean.FALSE;
   public Boolean isASyncCompleted = Boolean.FALSE;
   public Boolean isRangedSyncCompleted = Boolean.FALSE;
   public Boolean isViewSyncCompleted = Boolean.FALSE;
   public Boolean isTotalSyncCompleted = Boolean.FALSE;
   public Boolean isMultiDC = Boolean.FALSE;
   public HashMap<Long, Long> nonRangedViewSyncIDList = null;
   public HashMap<Long, Long> aSyncIDList = null;
   public HashMap<Long, Long> rangedAttrSyncIDList = null;
   public HashMap<Long, Long> totalSyncIdList = null;
   public ArrayList<String> domainNameList = null;
   public ArrayList<String> dcNameList = null;
   public Hashtable<Long, ArrayList> syncIdVSSyncThreadList = null;
   public Hashtable<Long, ArrayList<Hashtable>> syncIdVSDomainStatusList = null;
   public ArrayList<Properties> dcDBStatusList = null;
   public HashMap<Long, String> syncIdVSSyncStatusMsg = null;

   ADSyncStatusObject(
      Long regId,
      ArrayList<Properties> domainListProp,
      HashMap<Long, Long> nonRangedViewSyncIDList,
      HashMap<Long, Long> aSyncIDList,
      HashMap<Long, Long> rangedAttrSyncIDList,
      HashMap<Long, Long> totalSyncIdList,
      Boolean isMultiDc,
      ArrayList<String> reportTypes
   ) {
      this.regId = regId;

      try {
         for (String reportType : reportTypes) {
            this.nonRangedViewSyncIDList = nonRangedViewSyncIDList;
            this.aSyncIDList = aSyncIDList;
            this.rangedAttrSyncIDList = rangedAttrSyncIDList;
            this.totalSyncIdList = totalSyncIdList;
            this.syncIdVSDomainStatusList = new Hashtable<>();
            this.dcDBStatusList = new ArrayList<>();
            this.syncIdVSSyncThreadList = new Hashtable<>();
            this.isMultiDC = isMultiDc;
            if (!this.isMultiDC) {
               this.domainNameList = new ArrayList<>();

               for (Properties domainProp : domainListProp) {
                  String domainName = domainProp.getProperty("DOMAIN_NAME");
                  this.domainNameList.add(domainName);
               }

               for (Long nonRangedSyncId : nonRangedViewSyncIDList.keySet()) {
                  ArrayList<Hashtable> list = new ArrayList<>();

                  for (String domainName : this.domainNameList) {
                     Hashtable hash = new Hashtable();
                     hash.put("DOMAIN_NAME", domainName);
                     hash.put("COUNT", 0);
                     hash.put("STATUS", 0);
                     hash.put("REPORT_TYPE", reportType);
                     list.add(hash);
                  }

                  this.syncIdVSDomainStatusList.put(nonRangedSyncId, list);
               }

               if (rangedAttrSyncIDList != null) {
                  for (Long rangedSyncId : rangedAttrSyncIDList.keySet()) {
                     ArrayList<Hashtable> list = new ArrayList<>();

                     for (String domainName : this.domainNameList) {
                        Hashtable hash = new Hashtable();
                        hash.put("DOMAIN_NAME", domainName);
                        hash.put("COUNT", 0);
                        hash.put("STATUS", 0);
                        hash.put("REPORT_TYPE", reportType);
                        list.add(hash);
                     }

                     this.syncIdVSDomainStatusList.put(rangedSyncId, list);
                  }
               }

               if (aSyncIDList != null) {
                  for (Long aSyncId : aSyncIDList.keySet()) {
                     ArrayList<Hashtable> list = new ArrayList<>();

                     for (String domainName : this.domainNameList) {
                        Hashtable hash = new Hashtable();
                        hash.put("DOMAIN_NAME", domainName);
                        hash.put("COUNT", 0);
                        hash.put("STATUS", 0);
                        hash.put("REPORT_TYPE", reportType);
                        list.add(hash);
                     }

                     this.syncIdVSDomainStatusList.put(aSyncId, list);
                  }
               }

               for (Long totalSyncId : totalSyncIdList.keySet()) {
                  ArrayList<Hashtable> list = new ArrayList<>();

                  for (String domainName : this.domainNameList) {
                     Hashtable hash = new Hashtable();
                     hash.put("DOMAIN_NAME", domainName);
                     hash.put("COUNT", 0);
                     hash.put("STATUS", 0);
                     hash.put("REPORT_TYPE", reportType);
                     list.add(hash);
                  }

                  this.syncIdVSDomainStatusList.put(totalSyncId, list);
               }
            } else {
               this.domainNameList = new ArrayList<>();

               for (Properties domainProp : domainListProp) {
                  String domainName = domainProp.getProperty("DOMAIN_NAME");
                  this.domainNameList.add(domainName);
               }

               this.dcNameList = new ArrayList<>();

               for (Properties domainProp : domainListProp) {
                  for (String dcName : (ArrayList)domainProp.get("DOMAIN_CONTROLLER_LIST")) {
                     this.dcNameList.add(dcName);
                  }
               }

               for (Long nonRangedSyncId : nonRangedViewSyncIDList.keySet()) {
                  ArrayList<Hashtable> list = new ArrayList<>();

                  for (String dcName : this.dcNameList) {
                     Hashtable hash = new Hashtable();
                     hash.put("DC_NAME", dcName);
                     hash.put("COUNT", 0);
                     hash.put("STATUS", 0);
                     hash.put("REPORT_TYPE", reportType);
                     list.add(hash);
                  }

                  this.syncIdVSDomainStatusList.put(nonRangedSyncId, list);
               }

               for (Long totalSyncId : totalSyncIdList.keySet()) {
                  ArrayList<Hashtable> list = new ArrayList<>();

                  for (String dcName : this.dcNameList) {
                     Hashtable hash = new Hashtable();
                     hash.put("DC_NAME", dcName);
                     hash.put("COUNT", 0);
                     hash.put("STATUS", 0);
                     hash.put("REPORT_TYPE", reportType);
                     list.add(hash);
                  }

                  this.syncIdVSDomainStatusList.put(totalSyncId, list);
               }
            }
         }
      } catch (Exception var17) {
         var17.printStackTrace();
      }
   }

   public Long getRegId() {
      return this.regId;
   }

   public String getSyncStatusMsg() {
      return this.syncStatusMsg;
   }

   public void setSyncStatusMsg(String statusMsg) {
      this.syncStatusMsg = statusMsg;
   }

   public HashMap<Long, String> getSyncIdVSSyncStatusMsg() {
      return this.syncIdVSSyncStatusMsg;
   }

   public void setSyncIdVSSyncStatusMsg(Long syncId, String statusMsg) {
      if (this.syncIdVSSyncStatusMsg == null) {
         this.syncIdVSSyncStatusMsg = new HashMap<>();
      }

      this.syncIdVSSyncStatusMsg.put(syncId, statusMsg);
   }

   public void addDCStatus(String type, String dcName, Long usnValue, String invocationId, Long startsTime) {
      Properties prop = new Properties();
      prop.put("DC_NAME", dcName);
      prop.put("OBJECT_TYPE", type);
      prop.put("USN_VALUE", usnValue);
      prop.put("INVOCATION_ID", invocationId);
      prop.put("START_TIME", startsTime);
      this.dcDBStatusList.add(prop);
   }

   public void updateStatus(Long syncId, String domainName, Integer status) {
      ArrayList<Hashtable> domainStatusList = this.syncIdVSDomainStatusList.get(syncId);
      if (this.isMultiDC) {
         for (Hashtable hash : domainStatusList) {
            String hashDomainName = (String)hash.get("DC_NAME");
            if (hashDomainName.equals(domainName)) {
               hash.put("STATUS", status);
            }
         }
      } else {
         for (Hashtable hashx : domainStatusList) {
            String hashDomainName = (String)hashx.get("DOMAIN_NAME");
            if (hashDomainName.equals(domainName)) {
               hashx.put("STATUS", status);
            }
         }
      }

      this.checkViewSyncStatus();
      this.checkTotalSyncStatus();
   }

   public void updateStatus(Long syncID, Hashtable updatedHashtable) {
      ArrayList<Hashtable> domainStatusList = this.syncIdVSDomainStatusList.get(syncID);
      String domainIdetifierKey = "DOMAIN_NAME";
      if (this.isMultiDC) {
         domainIdetifierKey = "DC_NAME";
      }

      String domainName = (String)updatedHashtable.get(domainIdetifierKey);

      for (Hashtable hash : domainStatusList) {
         String hashDomainName = (String)hash.get(domainIdetifierKey);
         if (hashDomainName.equals(domainName)) {
            Enumeration<?> enumeraiton = updatedHashtable.keys();

            while (enumeraiton.hasMoreElements()) {
               String key = (String)enumeraiton.nextElement();
               hash.put(key, updatedHashtable.get(key));
            }
         }
      }

      this.checkViewSyncStatus();
      this.checkTotalSyncStatus();
   }

   public void updateFailedStatus(String domainName) {
      String domainIdetifierKey = "DOMAIN_NAME";
      if (this.isMultiDC) {
         domainIdetifierKey = "DC_NAME";
      }

      for (Long syncId : this.syncIdVSDomainStatusList.keySet()) {
         for (Hashtable hash : this.syncIdVSDomainStatusList.get(syncId)) {
            String hashDomainName = (String)hash.get(domainIdetifierKey);
            int status = (Integer)hash.get("STATUS");
            if (hashDomainName.equals(domainName) && 3 != status) {
               hash.put("STATUS", 2);
            }
         }
      }

      this.checkViewSyncStatus();
      this.checkTotalSyncStatus();
   }

   private void checkTotalSyncStatus() {
      if (this.isViewSyncCompleted) {
         Boolean isAllTotalSyncIdFinished = Boolean.TRUE;

         for (Long totalSyncId : this.totalSyncIdList.keySet()) {
            for (Hashtable domainStatus : this.syncIdVSDomainStatusList.get(totalSyncId)) {
               Integer status = (Integer)domainStatus.get("STATUS");
               if (status == 0 || status == 1) {
                  isAllTotalSyncIdFinished = Boolean.FALSE;
                  break;
               }
            }
         }

         if (isAllTotalSyncIdFinished) {
            this.isTotalSyncCompleted = Boolean.TRUE;
         }
      }
   }

   private void checkViewSyncStatus() {
      Boolean isAllNonRangedSyncIdFinished = Boolean.TRUE;

      for (Long nonRangedSyncId : this.nonRangedViewSyncIDList.keySet()) {
         for (Hashtable domainStatus : this.syncIdVSDomainStatusList.get(nonRangedSyncId)) {
            Integer status = (Integer)domainStatus.get("STATUS");
            if (status == 0 || status == 1) {
               isAllNonRangedSyncIdFinished = Boolean.FALSE;
               break;
            }
         }
      }

      if (isAllNonRangedSyncIdFinished) {
         this.isNonRangedSyncCompleted = Boolean.TRUE;
      }

      Boolean isALLaSyncIdFinished = Boolean.TRUE;

      for (Long nonRangedSyncId : this.aSyncIDList.keySet()) {
         for (Hashtable domainStatusx : this.syncIdVSDomainStatusList.get(nonRangedSyncId)) {
            Integer status = (Integer)domainStatusx.get("STATUS");
            if (status == 0 || status == 1) {
               isALLaSyncIdFinished = Boolean.FALSE;
               break;
            }
         }
      }

      if (isALLaSyncIdFinished) {
         this.isASyncCompleted = Boolean.TRUE;
      }

      Boolean isAllRangedSyncIdFinished = Boolean.TRUE;
      if (this.rangedAttrSyncIDList != null) {
         for (Long rangedSyncId : this.rangedAttrSyncIDList.keySet()) {
            for (Hashtable domainStatusxx : this.syncIdVSDomainStatusList.get(rangedSyncId)) {
               Integer status = (Integer)domainStatusxx.get("STATUS");
               if (status == 0 || status == 1) {
                  isAllRangedSyncIdFinished = Boolean.FALSE;
                  break;
               }
            }
         }
      }

      if (isAllRangedSyncIdFinished) {
         this.isRangedSyncCompleted = Boolean.TRUE;
      }

      if (this.isNonRangedSyncCompleted && this.isRangedSyncCompleted && this.isASyncCompleted) {
         this.isViewSyncCompleted = Boolean.TRUE;
      }
   }

   public Hashtable getDCStatusHash(Long syncId, String name) {
      ArrayList<Hashtable> domainStatusList = this.syncIdVSDomainStatusList.get(syncId);
      Hashtable hash1 = null;
      if (this.isMultiDC) {
         for (Hashtable hash : domainStatusList) {
            String hashDomainName = (String)hash.get("DC_NAME");
            if (hashDomainName.equals(name)) {
               hash1 = hash;
            }
         }
      } else {
         for (Hashtable hashx : domainStatusList) {
            String hashDomainName = (String)hashx.get("DOMAIN_NAME");
            if (hashDomainName.equals(name)) {
               hash1 = hashx;
            }
         }
      }

      return hash1;
   }

   public void updateViewColumnID(HashMap<Long, Long> objectIDList) {
      this.isNonRangedSyncCompleted = Boolean.FALSE;
      this.isTotalSyncCompleted = Boolean.FALSE;

      for (Entry<Long, Long> eachObject : objectIDList.entrySet()) {
         if (!this.nonRangedViewSyncIDList.containsKey(eachObject.getKey())) {
            this.nonRangedViewSyncIDList.put(eachObject.getKey(), eachObject.getValue());
         }

         ArrayList list = this.syncIdVSSyncThreadList.get(eachObject.getKey());
         if (list != null) {
            for (int i = 0; i < list.size(); i++) {
               AsynchronousADSyncThreadHandler aSyncThread = (AsynchronousADSyncThreadHandler)list.get(i);
               if (aSyncThread != null) {
                  aSyncThread.setPriority(ADSyncStatusContants.HIGHEST_PROIRITY);
               } else {
                  logger.log(Level.SEVERE, "AsynchronousADSyncThreadHandler not found in StatusObject!!");
               }
            }
         }
      }

      this.checkViewSyncStatus();
      this.checkTotalSyncStatus();
   }

   public void addTotalSyncThread(Long objectID, AsynchronousADSyncThreadHandler aSyncThread) {
      ArrayList list = this.syncIdVSSyncThreadList.get(objectID);
      if (list == null) {
         list = new ArrayList();
      }

      list.add(aSyncThread);
      this.syncIdVSSyncThreadList.put(objectID, list);
   }

   public void toString2() {
      logger.log(Level.INFO, "\n\n Start\t");
      logger.log(Level.INFO, "SyncCompleted\t" + this.isNonRangedSyncCompleted);
      logger.log(Level.INFO, "ASyncCompleted\t" + this.isASyncCompleted);
      logger.log(Level.INFO, "isRangedSync\t" + this.isRangedSyncCompleted);
      logger.log(Level.INFO, "isViewSync\t\t" + this.isViewSyncCompleted);
      logger.log(Level.INFO, "isTotalSyn\t\t" + this.isTotalSyncCompleted);
      logger.log(Level.INFO, "isMultiDC\t\t" + this.isMultiDC);
      logger.log(Level.INFO, "nonRangedView\t" + this.nonRangedViewSyncIDList);
      logger.log(Level.INFO, "rangedAttr\t\t" + this.rangedAttrSyncIDList);
      logger.log(Level.INFO, "totalSyncIdList\t" + this.totalSyncIdList);
      logger.log(Level.INFO, "domainNameList\t" + this.domainNameList);
      logger.log(Level.INFO, "dcNameList\t\t" + this.dcNameList);
      logger.log(Level.INFO, "syncIdVSSync\t" + this.syncIdVSSyncThreadList);
      logger.log(Level.INFO, "syncIdVSDomain\t" + this.syncIdVSDomainStatusList);
      logger.log(Level.INFO, "\n\n End \t");
   }

   public HashMap getDCStatusHash() {
      HashMap status = new HashMap();
      status.put("STATUS_LIST", this.syncIdVSDomainStatusList);
      return status;
   }
}
