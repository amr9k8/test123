package com.adventnet.persistence.xml;

import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import java.net.URL;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PersistencePopulationHandler implements ConfigurationPopulationHandler {
   private static Persistence persistence;
   private static String CLASS_NAME = PersistencePopulationHandler.class.getName();
   private static final Logger LOGGER = Logger.getLogger(CLASS_NAME);

   @Override
   public void populate(ConfUrlInfo info, DataObject confFile) throws ConfigurationPopulationException, DataAccessException {
      LOGGER.entering(CLASS_NAME, "populate");

      try {
         String urlString = (String)confFile.getFirstValue("ConfFile", "URL");
         URL url = info.getResource(urlString);
         if (url == null) {
            throw new ConfigurationPopulationException(urlString + " is not packaged with the module " + info.getModuleName());
         }

         LOGGER.log(Level.INFO, "conf file url:{0}", url);
         DataObject data = Xml2DoConverter.transform(url);
         Object fileID = confFile.getFirstValue("ConfFile", "FILEID");
         data.set("UVHValues", 2, fileID);
         LOGGER.log(Level.FINE, "DataObject generated is {0} ", new Object[]{data});
         String populatorClass = (String)confFile.getFirstValue("ConfFile", "POPULATORCLASS");
         LOGGER.log(Level.INFO, "Populator class:{0}", populatorClass);
         ConfigurationPopulator populator = null;
         if (populatorClass != null) {
            populator = (ConfigurationPopulator)this.getClassByName(populatorClass).newInstance();
            populator.populate(data);
         } else {
            persistence.add(data);
         }
      } catch (ConfigurationPopulationException var13) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var13);
         throw var13;
      } catch (Exception var14) {
         LOGGER.log(Level.SEVERE, "", (Throwable)var14);
         throw new ConfigurationPopulationException(var14);
      } finally {
         LOGGER.exiting(CLASS_NAME, "populate");
      }
   }

   private Class getClassByName(String className) throws Exception {
      return Thread.currentThread().getContextClassLoader().loadClass(className);
   }

   static {
      try {
         persistence = (Persistence)BeanUtil.lookup("Persistence");
      } catch (Exception var1) {
         throw new RuntimeException(var1);
      }
   }
}
