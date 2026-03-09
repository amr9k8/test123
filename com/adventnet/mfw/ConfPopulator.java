package com.adventnet.mfw;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.xml.ConfUrlInfo;
import com.adventnet.persistence.xml.ConfigurationPopulationHandler;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.zoho.conf.Configuration;
import java.io.File;
import java.net.URL;
import java.net.URLDecoder;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ConfPopulator {
   private static final Logger OUT = Logger.getLogger(ConfPopulator.class.getName());
   public static final String DEFAULTHANDLER = Configuration.getString("DEFAULT_HANDLER", "com.adventnet.persistence.xml.DataAccessPopulationHandler");
   private static String server_home = AppResources.SERVER_HOME;

   public static void populate(String confPath, String moduleName) throws Exception {
      populate(confPath, "conf-files.xml", moduleName);
   }

   public static void populate(String confPath, String fileName, String moduleName) throws Exception {
      File confFile = new File(confPath + "/" + fileName);
      OUT.log(Level.FINEST, "ConfFile is {0}", confFile);
      if (confFile.exists()) {
         Long moduleId = PersistenceInitializer.getModuleId(moduleName);
         ConfUrlInfo info = new ConfUrlInfo(moduleName, moduleId, new URL(URLDecoder.decode(new File(server_home).toURI().toURL().toExternalForm(), "UTF-8")));
         DataObject object = Xml2DoConverter.transform(new URL(URLDecoder.decode(confFile.toURI().toURL().toExternalForm(), "UTF-8")));
         Iterator rowIterator = object.getRows("ConfFile");

         while (rowIterator.hasNext()) {
            Row row = (Row)rowIterator.next();
            OUT.log(Level.FINEST, "ConfFile Row is {0}", row);
            String handlerClass = (String)row.get("HANDLERCLASS");
            if (handlerClass == null) {
               handlerClass = DEFAULTHANDLER;
            }

            ConfigurationPopulationHandler handler = (ConfigurationPopulationHandler)Class.forName(handlerClass).newInstance();
            handler.populate(info, object.getDataObject(object.getTableNames(), row));
         }
      }
   }

   public static Long getModuleId(String moduleName) throws Exception {
      OUT.log(
         Level.WARNING, "Please donot use this method [ConfPopulator.getModuleId(moduleName)] instead use [PersistenceInitializer.getModuleId(moduleName)]"
      );
      return PersistenceInitializer.getModuleId(moduleName);
   }
}
