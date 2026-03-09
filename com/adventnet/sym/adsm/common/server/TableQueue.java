package com.adventnet.sym.adsm.common.server;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TableQueue extends Thread {
   private static Logger logger = Logger.getLogger(TableQueue.class.getName());
   private ArrayList tableKeyList = null;
   private Hashtable keyVsProp = null;
   private ArrayList rows = null;
   private boolean shutDown = false;
   private Object obj = new Object();

   public TableQueue() {
      this.tableKeyList = new ArrayList();
      this.keyVsProp = new Hashtable();
      this.rows = new ArrayList();
      this.start();
   }

   public boolean isCompleted(Object key) {
      if (this.shutDown) {
         if (this.tableKeyList.size() > 0) {
            logger.log(Level.INFO, "BUG : It Should not happen " + this.tableKeyList);
         }

         return true;
      } else {
         Hashtable keyProp = (Hashtable)this.keyVsProp.get(key);
         ArrayList tableKeys = (ArrayList)keyProp.get("tableKeys");
         return tableKeys != null && tableKeys.size() > 0 ? false : !keyProp.get("isCompleted").equals("false");
      }
   }

   public void shutDown() {
      this.shutDown = true;
   }

   public void setProps(Object key, String tableName) {
      Hashtable keyProp = (Hashtable)this.keyVsProp.get(key);
      if (keyProp == null) {
         keyProp = new Hashtable();
      }

      keyProp.put("isCompleted", "false");
      keyProp.put("tableName", tableName);
      this.keyVsProp.put(key, keyProp);
   }

   public synchronized void waitForUpdate(long t) {
      try {
         super.wait(t);
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public synchronized void addToQueue(Object key, String tableKey, Row r) {
      synchronized (this.obj) {
         if (!this.tableKeyList.contains(tableKey)) {
            this.tableKeyList.add(tableKey);
         }

         this.rows.add(r);
         Hashtable keyProp = (Hashtable)this.keyVsProp.get(key);
         ArrayList tableKeys = (ArrayList)keyProp.get("tableKeys");
         keyProp.put("isCompleted", "false");
         if (tableKeys == null) {
            tableKeys = new ArrayList();
         }

         tableKeys.add(tableKey);
         keyProp.put("tableKeys", tableKeys);
         if (this.tableKeyList.size() >= 500) {
            this.notifyAll();
         }
      }
   }

   public void checkForNextUpdate() {
   }

   public void process() {
      try {
         ArrayList l = null;
         ArrayList guidList = null;
         String tableName = "";
         synchronized (this.obj) {
            if (this.tableKeyList.size() == 0) {
               this.updateStatus();
               return;
            }

            l = this.rows;
            this.tableKeyList = new ArrayList();
            this.rows = new ArrayList();
            Enumeration e = this.keyVsProp.keys();

            while (e.hasMoreElements()) {
               String key = (String)e.nextElement();
               Hashtable keyProp = (Hashtable)this.keyVsProp.get(key);
               tableName = (String)keyProp.get("tableName");
               guidList = (ArrayList)keyProp.remove("tableKeys");
            }
         }

         if (guidList != null && guidList.size() > 0) {
            String[] guids = new String[guidList.size()];

            for (int j = 0; j < guidList.size(); j++) {
               guids[j] = (String)guidList.get(j);
            }

            Column col = new Column(tableName, "OBJECT_GUID");
            Criteria crit = new Criteria(col, guids, 8);
            DataObject dataObj = CommonUtil.getPersistenceLite().get(tableName, crit);

            for (int i = 0; i < l.size(); i++) {
               Row r = (Row)l.get(i);
               Row oldRow = dataObj.getRow(tableName, r);
               if (oldRow == null) {
                  dataObj.addRow(r);
               } else {
                  int[] changedColumns = r.getChangedColumnIndex();
                  if (changedColumns != null) {
                     for (int j = 0; j < changedColumns.length; j++) {
                        Object obj = r.get(changedColumns[j]);
                        oldRow.set(changedColumns[j], obj);
                     }

                     dataObj.updateRow(oldRow);
                  }
               }
            }

            CommonUtil.getPersistenceLite().update(dataObj);
         }

         this.waitForUpdate(300L);
         this.updateStatus();
         logger.log(Level.INFO, "Completing the Updation with the total count of " + l.size());
      } catch (Exception var15) {
         var15.printStackTrace();
      }
   }

   private void updateStatus() {
      synchronized (this.obj) {
         Enumeration e = this.keyVsProp.keys();

         while (e.hasMoreElements()) {
            String key = (String)e.nextElement();
            Hashtable keyProp = (Hashtable)this.keyVsProp.get(key);
            ArrayList tableKeys = (ArrayList)keyProp.get("tableKeys");
            if (tableKeys == null || tableKeys.size() == 0) {
               keyProp.put("isCompleted", "true");
            }
         }
      }
   }

   public void checkAndProcess() {
      this.waitForUpdate(300L);
      this.process();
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
         logger.log(Level.SEVERE, "Exception in TableQueue", (Throwable)var2);
      }
   }
}
