package com.manageengine.ads.fw.db.changedb;

import com.adventnet.db.migration.util.DBMigrationUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.db.backup.AutoBackupHandler;
import com.manageengine.ads.fw.dbsync.DBSynchronizer;
import com.manageengine.ads.fw.ha.HAHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.HashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class ChangeDBImpl implements ChangeDBInterface {
   protected static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public JSONObject preValidate() throws Exception {
      ADSResourceBundle rb = I18N.getSystemInstance().getSystemBundle();
      JSONObject output = new JSONObject();
      HAHandler.setProductHome(System.getProperty("server.home"));
      if (HAHandler.isHAEnabled()) {
         output.put("eSTATUS", rb.getString("ads.system.changedb.alert_ha_enabled"));
         return output;
      } else if (DBMigrationUtil.isDBMigrationRunning()) {
         output.put("eSTATUS", rb.getString("ads.system.changedb.alert_migration_inprogress"));
         return output;
      } else {
         return output;
      }
   }

   @Override
   public JSONObject postValidate() throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      JSONObject output = new JSONObject();
      if (AutoBackupHandler.getRecentBackupDetails().getBoolean("BACKUP_RUNNING")) {
         output.put("eSTATUS", rb.getString("ads.admin.dbmigration.backup_process"));
         return output;
      } else if (!DBSynchronizer.taskCompleted) {
         output.put("eSTATUS", rb.getString("ads.admin.dbmigration.db_sync_process"));
         return output;
      } else if (Boolean.parseBoolean(System.getProperty("isRoboUpdateRunning"))) {
         output.put("eSTATUS", rb.getString("ads.admin.dbmigration.robo_update_process"));
         return output;
      } else {
         return output;
      }
   }

   @Override
   public JSONObject getBundledDBSettings() throws Exception {
      JSONObject settings = new JSONObject();
      Long productId = CommonUtil.getProductId();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSBundledDBConfiguration", "PRODUCT_ID"), productId, 0);
         Row r = DBUtil.getRowFromTable("ADSBundledDBConfiguration", c);
         if (r != null) {
            settings.put("host", "localhost");
            settings.put("port", r.get("PORT"));
            settings.put("username", r.get("USERNAME"));
            settings.put("password", r.get("PASSWORD"));
            settings.put("dbname", r.get("DBNAME"));
            settings.put("superuser_pass", r.get("SUPERUSER_PASS"));
            settings.put("dbversion", r.get("DB_VERSION"));
            settings.put("changePassword", false);
         }

         return settings;
      } catch (Exception var5) {
         logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
         throw new Exception(var5.getMessage());
      }
   }

   @Override
   public void updateProductFiles(String newDBServer) {
   }

   @Override
   public HashMap getPgBundleHashKey() {
      return null;
   }
}
