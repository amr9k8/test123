package com.adventnet.ds.adapter.mds;

import com.adventnet.ds.DataSourceManager;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.service.Service;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import java.util.Iterator;
import java.util.logging.Logger;

public class MDSService implements Service {
   private static final Logger LOGGER = Logger.getLogger(MDSService.class.getName());

   public void create(DataObject serviceDO) throws Exception {
      if (PersistenceInitializer.isColdStart()) {
         DBThreadLocal.set("default");
         DataAccess.add(PersistenceInitializer.getDefaultDSDO());
      }

      DataObject mdsDO = DataAccess.getForPersonality("DataSource", new Criteria(Column.getColumn("DataSource", "DSNAME"), "default", 1));
      Iterator dsRows = mdsDO.getRows("DataSource");

      while (dsRows.hasNext()) {
         Row dsRow = (Row)dsRows.next();
         DataObject dsDO = mdsDO.getDataObject(mdsDO.getTableNames(), dsRow);
         if (dsDO.containsTable("DBAdapter")) {
            if (PersistenceInitializer.onSAS()) {
               boolean isActive = (Boolean)dsRow.get("ISACTIVE");
               String dsName = (String)dsRow.get(2);

               try {
                  DataSourceManager.addDataSource(dsDO);
                  if (!isActive) {
                     DataSourceManager.updateDSStatus(dsName, true);
                  }
               } catch (Exception var9) {
                  LOGGER.fine("[WARNING] Invalid parameters specified for datasource " + dsRow.get("DSNAME"));
                  if (isActive) {
                     DataSourceManager.updateDSStatus(dsName, false);
                  }
               }
            } else {
               DataSourceManager.addDataSource(dsDO);
            }
         }
      }

      DataAccess.update(mdsDO);
   }

   public void start() throws Exception {
   }

   public void stop() throws Exception {
   }

   public void destroy() throws Exception {
   }
}
