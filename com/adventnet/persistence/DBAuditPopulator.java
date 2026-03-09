package com.adventnet.persistence;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.mfw.modulestartup.ModuleStartStopProcessor;
import java.io.IOException;
import java.security.InvalidKeyException;
import java.sql.Timestamp;
import java.util.Properties;

public class DBAuditPopulator implements ModuleStartStopProcessor {
   public void initialize() throws Exception {
   }

   public void preStartProcess() throws Exception {
   }

   public void postStartProcess() throws Exception {
      String superUserKey = "superuser_pass";
      if (PersistenceInitializer.getConfigurationValue("DBName").equalsIgnoreCase("postgres") && RelationalAPI.getInstance().getDBAdapter().isBundledDB()) {
         Persistence persistence = (Persistence)BeanUtil.lookup("Persistence");
         DataObject fetchedDataObject = persistence.get("DBCredentialsAudit", new Criteria(Column.getColumn("DBCredentialsAudit", "USERNAME"), "postgres", 0));
         Properties dbProps = RelationalAPI.getInstance().getDBAdapter().getDBProps();
         String superUserPassword = PersistenceUtil.getDBPasswordProvider("postgres").getPassword(dbProps.getProperty(superUserKey));
         if (fetchedDataObject.isEmpty()) {
            if (!dbProps.containsKey(superUserKey)) {
               throw new IOException("SuperUser Key not found in database_params.conf");
            }

            Row r = new Row("DBCredentialsAudit");
            r.set("USERNAME", "postgres");
            r.set("PASSWORD", superUserPassword);
            r.set("LAST_MODIFIED_TIME", new Timestamp(System.currentTimeMillis()));
            DataObject dataObject = new WritableDataObject();
            dataObject.addRow(r);
            persistence.add(dataObject);
            if (!PersistenceUtil.removeKeyInDBConf(superUserKey)) {
               throw new IOException("SuperUser Key not removed in database_params.conf");
            }
         } else if (dbProps.containsKey(superUserKey)) {
            throw new InvalidKeyException("Unknown key specified in database properties");
         }
      }
   }

   public void stopProcess() throws Exception {
   }
}
