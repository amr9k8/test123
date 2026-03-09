package com.adventnet.persistence;

import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.DataTypeManager;
import com.adventnet.db.persistence.metadata.MetaDataAccess;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.xml.Xml2DoConverter;
import java.io.File;
import java.net.URL;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;

public class StandAloneMetaData {
   private static final Logger LOGGER = Logger.getLogger(StandAloneMetaData.class.getName());

   private static File getDDFile(String baseDir, String moduleName) throws Exception {
      File ddFile = new File(baseDir + File.separator + "conf" + File.separator + moduleName + File.separator + "dd-files.xml");
      if (!ddFile.exists()) {
         ddFile = new File(baseDir + File.separator + "conf" + File.separator + moduleName + File.separator + "data-dictionary.xml");
      }

      return ddFile;
   }

   public static void main(String[] args) throws Exception {
      initializeDDs();
   }

   public static void initializeDDs() throws Exception {
      String serverHome = AppResources.SERVER_HOME;
      PersistenceInitializer.loadPersistenceConfigurations(serverHome + "/conf/Persistence/persistence-configurations.xml");
      DataTypeManager.initialize(serverHome + File.separator + "conf" + File.separator + "udt");
      URL metaDDURL = DataDictionary.class.getResource("conf/meta-dd.xml");
      DataDictionary metaDD = MetaDataAccess.loadDataDictionary(metaDDURL, false);
      URL persDDURL = DataDictionary.class.getResource("conf/data-dictionary.xml");
      DataDictionary persDD = MetaDataAccess.loadDataDictionary(persDDURL, false);
      DataObject dataObject = Xml2DoConverter.transform(serverHome + "/conf/module.xml");
      Iterator<Row> iterator = dataObject.getRows("Module");

      while (iterator.hasNext()) {
         Row row = iterator.next();
         String moduleName = (String)row.get("MODULENAME");
         File existingDDFile = getDDFile(serverHome, moduleName);
         if (existingDDFile.exists()) {
            MetaDataAccess.loadDataDictionary(existingDDFile.toURL(), false);
            LOGGER.log(Level.INFO, "Loaded the data-dictionary :: [{0}]", existingDDFile);
         }
      }
   }
}
