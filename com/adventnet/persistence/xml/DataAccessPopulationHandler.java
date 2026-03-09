package com.adventnet.persistence.xml;

import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.Row;
import java.net.URL;
import java.sql.BatchUpdateException;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DataAccessPopulationHandler implements ConfigurationPopulationHandler {
   private static String CLASS_NAME = DataAccessPopulationHandler.class.getName();
   private static final Logger LOGGER = Logger.getLogger(CLASS_NAME);

   public static void addConfFileRows(ConfUrlInfo info, DataObject data, Row confFileRow) throws DataAccessException {
      String fileName = (String)confFileRow.get(2);
      confFileRow.set(2, ConfUrlInfo.getRelativePath(info.getResource(fileName).toString()));
      if (!data.containsTable("ConfFile")) {
         data.addRow(confFileRow);
         LOGGER.log(Level.FINEST, "Added the ConfFileRow :: {0}", confFileRow);
      } else {
         Row row = data.getRow("ConfFile");
         confFileRow.set(1, row.get(1));
         data.updateRow(confFileRow);
         LOGGER.log(Level.FINEST, "Updated the ConfFileRow :: {0}", confFileRow);
      }

      Row row = data.getRow("ConfFile");
      Row cf_module = new Row("ConfFileToModule");
      cf_module.set(1, row.get(1));
      cf_module.set(2, info.getModuleId());
      data.addRow(cf_module);
   }

   public static boolean isToBePopulated(URL url) {
      String location = url.toExternalForm();
      return !PersistenceInitializer.onSAS() || location.indexOf("/bean.xml") <= 0 && location.indexOf("/service.xml") <= 0;
   }

   @Override
   public void populate(ConfUrlInfo info, DataObject confFile) throws DataAccessException, ConfigurationPopulationException {
      LOGGER.entering(CLASS_NAME, "populate");
      URL url = null;

      try {
         String urlString = (String)confFile.getFirstValue("ConfFile", "URL");
         url = info.getResource(urlString);
         if (url == null) {
            throw new ConfigurationPopulationException(urlString + " is not packaged with the module " + info.getModuleName());
         }

         if (!isToBePopulated(url)) {
            return;
         }

         DataObject data = null;

         try {
            data = Xml2DoConverter.transform(url, true, info.getModuleName());
         } catch (Exception var15) {
            throw new ConfigurationPopulationException("Exception occured while parsing the url :: " + url, var15);
         }

         addConfFileRows(info, data, confFile.getFirstRow("ConfFile"));
         String populatorClass = (String)confFile.getFirstValue("ConfFile", "POPULATORCLASS");
         if (populatorClass != null) {
            ConfigurationPopulator populator = null;

            try {
               populator = (ConfigurationPopulator)this.getClassByName(populatorClass).newInstance();
            } catch (Exception var14) {
               throw new ConfigurationPopulationException(
                  "Exception occured while instantiating the populator class :: " + populatorClass + " for the url :: " + url, var14
               );
            }

            populator.populate(data);
         } else {
            try {
               this.addToDB(data, confFile);
            } catch (DataAccessException var16) {
               if (var16.getCause() == null) {
                  throw var16;
               }

               int code = var16.getErrorCode();
               if (var16.getCause() instanceof BatchUpdateException) {
                  if (code == 1004) {
                     LOGGER.log(
                        Level.WARNING,
                        "\n\nNOTE: Check the populator XML file and ensure the following\n1.Values were given for all the columns with the constraint NOT-NULL\n2.ColumnNames were specified correctly in populator XML for the table ["
                           + var16.getTableName()
                           + "] as defined in the data-dictionary\n"
                     );
                  } else if (code == 1015) {
                     LOGGER.log(
                        Level.WARNING,
                        "\n\nNOTE: Check the parent row(s) for the above mentioned row(s) and ensure the following\n1. Parent rows were defined in populator XML for the above row(s)\n2. If the problem is not beacause of 1, please verify the <foreign-keys> of the table ["
                           + var16.getTableName()
                           + "] in your data-dictionaryand ensure that <fk-local-column> and <fk-reference-column> were defined as per your intension..\n"
                     );
                  } else {
                     LOGGER.log(Level.WARNING, "Problem while populating table [{0}] from file [{1}]", new Object[]{var16.getTableName(), url});
                  }
               } else if (var16.getCause() instanceof SQLException && code == -9999) {
                  LOGGER.log(
                     Level.WARNING,
                     "\n\nProbable cause may be that UVH patterns were not specified correctly.So check all columns whose value is given in the form of UVH Pattern.If the UVH Pattern is derived from a parent table,check the parent table and ensure that the patterns defined in ["
                        + var16.getTableName()
                        + "] were available in it's parent table\n"
                  );
               }

               throw var16;
            }
         }
      } finally {
         LOGGER.exiting(CLASS_NAME, "populate");
      }
   }

   protected DataObject addToDB(DataObject data, DataObject confFile) throws DataAccessException, ConfigurationPopulationException {
      return DataAccess.add(data);
   }

   private Class getClassByName(String className) throws Exception {
      return Thread.currentThread().getContextClassLoader().loadClass(className);
   }
}
