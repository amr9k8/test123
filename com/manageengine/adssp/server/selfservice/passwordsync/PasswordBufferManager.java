package com.manageengine.adssp.server.selfservice.passwordsync;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.db.util.DBUtil;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PasswordBufferManager {
   private static Logger logger = Logger.getLogger(PasswordBufferManager.class.getName());
   public static final String BUFFER_TABLE = "SSPTmpPasswordBuffer";
   public static final String BUFFER_ID = "BUFFER_ID";
   public static final String PASSWORD_HASH = "PASSWORD_HASH";
   public static final String PASSWORD_HASH_TIME = "PASSWORD_HASH_TIME";
   public static final String PASSWORD_HASH_EXPIRY_TIME = "PASSWORD_HASH_EXPIRY_TIME";
   public static final String MODULE = "MODULE";

   public static synchronized Object addOrUpdatePasswordInBuffer(Long bufferId, String passwordHash, String module) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPTmpPasswordBuffer", "BUFFER_ID"), bufferId, 0);
         DataObject dataObject = DBUtil.getDataObject("SSPTmpPasswordBuffer", criteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("SSPTmpPasswordBuffer");
            setBufferRecord(row, passwordHash, module);
            dataObject.updateRow(row);
            DBUtil.getPersistence().update(dataObject);
            return row.get("BUFFER_ID");
         } else {
            Row row = new Row("SSPTmpPasswordBuffer");
            setBufferRecord(row, passwordHash, module);
            dataObject.addRow(row);
            DBUtil.getPersistence().add(dataObject);
            return row.get("BUFFER_ID");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception while add/updating passwordBuffer details in DB", (Throwable)var6);
         return bufferId;
      }
   }

   public static synchronized void clearPasswordHashesInBuffer() {
      try {
         Long minTime = System.currentTimeMillis() - TimeUnit.MINUTES.toMillis(6L);
         Criteria criteria = new Criteria(Column.getColumn("SSPTmpPasswordBuffer", "PASSWORD_HASH_TIME"), minTime, 7);
         DBUtil.getPersistence().delete(criteria);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception while clear PasswordHashes In Buffer details in DB", (Throwable)var2);
      }
   }

   private static synchronized void setBufferRecord(Row row, String passwordHash, String module) {
      row.set("PASSWORD_HASH", passwordHash);
      row.set("MODULE", module);
      row.set("PASSWORD_HASH_TIME", System.currentTimeMillis());
      row.set("PASSWORD_HASH_EXPIRY_TIME", System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(6L));
   }
}
