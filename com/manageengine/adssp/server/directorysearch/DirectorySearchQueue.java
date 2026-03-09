package com.manageengine.adssp.server.directorysearch;

import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.reports.ReportHandler;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DirectorySearchQueue extends Thread {
   public static Logger reportLogger = Logger.getLogger(DirectorySearchQueue.class.getName());
   private boolean isCompleted = false;
   private boolean shutDown = false;
   private Hashtable objects = null;
   private Object obj = new Object();
   private int totalCount = 0;
   private Hashtable tableProps = null;
   protected String tableKey = "OBJECT_GUID";

   public DirectorySearchQueue() {
      this.objects = new Hashtable();
      reportLogger.log(Level.INFO, "Initialiazing SearchProfile Queue");
      this.start();
   }

   @Override
   public void run() {
      try {
         while (true) {
            if (!this.shutDown) {
               this.checkAndProcess();
            } else {
               this.process();
               break;
            }
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public void checkAndProcess() {
      this.waitForUpdate(500L);
      this.process();
      if (this.totalCount == 0) {
         this.isCompleted = true;
      }
   }

   public synchronized void waitForUpdate(long t) {
      try {
         super.wait(t);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public void process() {
      try {
         int count = 0;
         Hashtable objs = null;
         synchronized (this.obj) {
            if (this.totalCount == 0) {
               return;
            }

            count = this.totalCount;
            this.totalCount = 0;
            objs = this.objects;
            this.objects = new Hashtable();
         }

         String domainName = null;
         Long generationId = null;
         if (this.tableProps != null && (Long)this.tableProps.get("generationId") != 0L) {
            domainName = (String)this.tableProps.get("domainName");
            generationId = (Long)this.tableProps.get("generationId");
         }

         Enumeration e = objs.keys();

         while (e.hasMoreElements()) {
            DirectorySearchDBObject dbObject = (DirectorySearchDBObject)objs.get(e.nextElement());
            ArrayList guidList = dbObject.getGuidList();
            Hashtable tableMap = dbObject.getTableMap();
            Hashtable multipleMap = dbObject.getMultipleMap();
            String baseTableName = dbObject.getBaseTable();
            String resultTableName = dbObject.getResultTable();
            DBUtil.addOrUpdate(baseTableName, this.tableKey, guidList, tableMap, multipleMap);
            if (generationId != null) {
               this.updateResult(generationId, resultTableName, guidList);
            }
         }

         reportLogger.log(Level.INFO, "Completing the Updation with the total count of " + count);
      } catch (Exception var13) {
         var13.printStackTrace();
      }
   }

   public void updateResult(Long generationId, String resultTableName, ArrayList guids) {
      if (this.tableProps.containsKey("resultHandling")) {
         if (!((String)this.tableProps.get("resultHandling")).equalsIgnoreCase("no-update")) {
            ReportHandler.addSIDReportResult(generationId, resultTableName, guids);
         }
      } else {
         ReportHandler.addSIDReportResult(generationId, resultTableName, guids);
      }
   }

   public boolean isCompleted() {
      if (this.shutDown) {
         if (this.totalCount > 0) {
            reportLogger.log(Level.INFO, "BUG : It Should not happen " + this.totalCount);
         }

         return true;
      } else {
         return this.isCompleted;
      }
   }

   public void shutDown() {
      this.shutDown = true;
   }

   public void setTableProps(Hashtable props) {
      this.tableProps = props;
   }

   public synchronized void addToQueue(String objectClass, String guid, Hashtable map, Hashtable relationalMap) {
      this.isCompleted = false;
      synchronized (this.obj) {
         this.totalCount++;
         DirectorySearchDBObject dbObject = (DirectorySearchDBObject)this.objects.get(objectClass);
         if (dbObject == null) {
            dbObject = new DirectorySearchDBObject(objectClass);
            this.objects.put(objectClass, dbObject);
         }

         dbObject.add(guid, map, relationalMap);
         if (this.totalCount >= 500) {
            this.notifyAll();
         }
      }
   }

   public void checkForNextUpdate() {
      if (this.totalCount >= 500) {
         while (!this.isCompleted) {
            try {
               Thread.sleep(100L);
            } catch (Exception var2) {
               var2.printStackTrace();
            }
         }
      }
   }
}
