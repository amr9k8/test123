package com.adventnet.db.persistence.metadata;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.parser.DataDictionaryParser;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.db.util.CreateSchema;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DeploymentNotificationInfo;
import com.adventnet.persistence.PersistenceException;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.SchemaBrowserUtil;
import java.io.File;
import java.net.URL;
import java.net.URLDecoder;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.Transaction;

public class MetaDataAccess {
   private static final Logger LOGGER = Logger.getLogger(MetaDataAccess.class.getName());
   public static final int CREATE_TABLE = 1;
   public static final int ALTER_TABLE = 2;
   public static final int DROP_TABLE = 3;
   public static final int CREATE_TABLES = 4;
   public static final int DROP_TABLES = 5;
   public static final int CREATE_TEMPLATE_INSTANCE = 6;
   public static final int DROP_TEMPLATE_INSTANCE = 7;

   public static DataDictionary loadDataDictionary(URL url, boolean createTables) throws MetaDataException {
      return loadDataDictionary(url, createTables, null);
   }

   public static DataDictionary loadDataDictionary(URL url, boolean createTables, String moduleName) throws MetaDataException {
      try {
         DataDictionary dataDictionary = DataDictionaryParser.getDataDictionary(url);
         if (moduleName == null) {
            moduleName = dataDictionary.getName();
         } else if (!moduleName.equals(dataDictionary.getName())) {
            throw new MetaDataException(
               "The name specified in data-dictionary \"" + dataDictionary.getName() + "\" should be the same as the module name " + moduleName
            );
         }

         MetaDataUtil.addDataDictionaryConfiguration(dataDictionary);
         Transaction oldTransaction = null;

         try {
            if (createTables) {
               try {
                  File f = new File(url.getFile());
                  if (f.exists() && f.isFile()) {
                     File parentDir = f.getParentFile();
                     if (parentDir != null) {
                        oldTransaction = suspendTransaction();
                        DeploymentNotificationInfo depInfo = new DeploymentNotificationInfo(
                           null, moduleName, new URL(URLDecoder.decode(parentDir.toURI().toURL().toExternalForm(), "UTF-8")), false
                        );
                        CreateSchema cschema = new CreateSchema(RelationalAPI.getInstance().getDataSource());
                        String dbServerName = RelationalAPI.getInstance().getDBAdapter().getName();
                        cschema.createDBObjects(depInfo, dbServerName, false, false);
                     }
                  }
               } catch (Exception var17) {
                  throw new MetaDataException(var17.getMessage(), var17);
               } finally {
                  resumeTransaction(oldTransaction);
               }

               LOGGER.log(Level.FINEST, "creating tables for module " + moduleName);
               DataAccess.createTables(dataDictionary.getName());
            }
         } catch (Exception var19) {
            throw new MetaDataException(var19.getMessage(), var19);
         }

         if (SchemaBrowserUtil.isReady()) {
            try {
               if (PersistenceInitializer.onSAS()) {
                  SchemaBrowserUtil.addSBApplicationsForDD(dataDictionary);
               } else {
                  DataAccess.addDataDictionary(dataDictionary);
               }
            } catch (Exception var16) {
               throw new MetaDataException("Error while persisting table data dictionary definition", var16);
            }
         }

         return dataDictionary;
      } catch (Exception var20) {
         if (var20 instanceof MetaDataException) {
            throw (MetaDataException)var20;
         } else {
            throw new MetaDataException("Exception occured while parsing the data-dictionary [" + url.getFile() + "] of module [" + moduleName + "]", var20);
         }
      }
   }

   private static List getTables() throws SQLException {
      List tablesPresent = RelationalAPI.getInstance().getTables();
      List tables = new ArrayList();
      int size = tablesPresent.size();

      for (int i = 0; i < size; i++) {
         tables.add(((String)tablesPresent.get(i)).toLowerCase());
      }

      LOGGER.log(Level.FINEST, "Tables present in the database are {0}", tablesPresent);
      return tables;
   }

   private static Transaction suspendTransaction() throws PersistenceException {
      try {
         Transaction tx = DataAccess.getTransactionManager().getTransaction();
         return tx != null ? DataAccess.getTransactionManager().suspend() : null;
      } catch (Exception var1) {
         LOGGER.log(Level.WARNING, var1.getMessage(), (Throwable)var1);
         throw new PersistenceException(var1.getMessage());
      }
   }

   private static void resumeTransaction(Transaction oldTransaction) throws PersistenceException {
      if (oldTransaction != null) {
         try {
            DataAccess.getTransactionManager().resume(oldTransaction);
         } catch (Exception var2) {
            LOGGER.log(Level.WARNING, var2.getMessage(), (Throwable)var2);
            throw new PersistenceException(var2.getMessage());
         }
      }
   }

   // $VF: synthetic method
   static Logger access$000() {
      return LOGGER;
   }

   static {
      MetaDataAccess$1TableStateHandler tsh = new MetaDataAccess$1TableStateHandler();
      DataAccess.registerForMetaDataChanges(tsh);
   }
}
