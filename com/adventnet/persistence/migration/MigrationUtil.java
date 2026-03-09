package com.adventnet.persistence.migration;

import com.adventnet.db.adapter.SQLGenerator;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.ElementTransformer;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.UniqueKeyDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.AlterOperation;
import com.adventnet.ds.query.AlterTableQuery;
import com.adventnet.ds.query.AlterTableQueryImpl;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.SchemaBrowserUtil;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.xml.ConfigurationPopulator;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.zoho.dddiff.DataDictionaryAggregator;
import com.zoho.dddiff.DataDictionaryDiff;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class MigrationUtil {
   private static final Logger OUT = Logger.getLogger(MigrationUtil.class.getName());
   private static DDChangeListener ddChangeListener;
   private static final Map<Integer, Integer> INSTALLVSREVERT = new HashMap<>(17);
   private static boolean queryExecuted;
   private static boolean isMigrationRunnning = false;
   private static String server_home = AppResources.SERVER_HOME;

   private MigrationUtil() {
   }

   public static void applyDDLChanges(DDLChanges ddlChanges, DDChangeListener changeListener) throws Exception {
      applyDDLChanges(ddlChanges, changeListener, true);
   }

   private static void applyDDLChanges(DDLChanges ddlChanges, DDChangeListener changeListener, boolean useDataAccess) throws Exception {
      try {
         ddChangeListener = changeListener;
         isMigrationRunnning = true;
         List[] installQueries = ddlChanges.getQueries(DDLChanges.DDLOperationType.INSTALL);
         List[] revertQueries = ddlChanges.getQueries(DDLChanges.DDLOperationType.REVERT);

         for (int i = 0; i < installQueries.length; i++) {
            List queries = installQueries[i];

            for (int j = 0; j < queries.size(); j++) {
               if (i == DDLChanges.DDLOperation.ADD_UK.ordinal() && queries.get(j) instanceof AlterTableQuery) {
                  AlterTableQuery revertQuery = setUniqueKeyName((AlterTableQuery)queries.get(j));
                  if (revertQuery != null) {
                     revertQueries[INSTALLVSREVERT.get(i)].add(j, revertQuery);
                  }
               }

               try {
                  queryExecuted = false;
                  Object revertQuery = revertQueries[INSTALLVSREVERT.get(i)].get(j);
                  executeQuery(queries.get(j), revertQuery, useDataAccess);
               } catch (Exception var16) {
                  OUT.log(Level.INFO, "Exception occured while executing...");
                  if (ddChangeListener != null) {
                     if (ddChangeListener.getMigrationType() == DDChangeListener.MigrationType.INSTALL) {
                        ddChangeListener.setMigrationType(DDChangeListener.MigrationType.INSTALL_FAILURE);
                     } else {
                        ddChangeListener.setMigrationType(DDChangeListener.MigrationType.UNINSTALL_FAILURE);
                     }
                  }

                  var16.printStackTrace();
                  boolean revertStarted = false;

                  for (int k = i; k >= 0; k--) {
                     List revertQueryx = revertQueries[INSTALLVSREVERT.get(k)];
                     if (k == i) {
                        for (int l = queryExecuted ? j : j - 1; l >= 0; l--) {
                           if (!revertStarted) {
                              OUT.log(Level.INFO, "\nGoing to revert\n");
                              revertStarted = true;
                           }

                           executeQuery(revertQueryx.get(l), installQueries[k].get(l), useDataAccess);
                        }
                     } else {
                        for (int m = revertQueryx.size() - 1; m >= 0; m--) {
                           if (!revertStarted) {
                              OUT.log(Level.INFO, "\nGoing to revert\n");
                              revertStarted = true;
                           }

                           executeQuery(revertQueryx.get(m), installQueries[k].get(m), useDataAccess);
                        }
                     }
                  }

                  if (revertStarted) {
                     if (ddChangeListener != null) {
                        if (ddChangeListener.getMigrationType() == DDChangeListener.MigrationType.INSTALL_FAILURE) {
                           OUT.log(Level.INFO, "Installation revert completed.");
                        } else {
                           OUT.log(Level.INFO, "Uninstallation revert completed.");
                        }
                     } else {
                        OUT.log(Level.INFO, "Migration failure revert completed.");
                     }
                  }

                  throw var16;
               }
            }
         }

         if (ddChangeListener != null) {
            if (ddChangeListener.getMigrationType() == DDChangeListener.MigrationType.INSTALL) {
               OUT.log(Level.INFO, "Installation completed.");
            } else {
               OUT.log(Level.INFO, "Uninstallation completed.");
            }
         } else {
            OUT.log(Level.INFO, "Migration completed.");
         }
      } finally {
         isMigrationRunnning = false;
      }
   }

   public static void applyDDLChanges(URL[] oldDataDictionariesPath, URL[] newDataDictionariesPath, DDChangeListener changeListener) throws Exception {
      DDLChanges ddlChanges = generateDDDiff(oldDataDictionariesPath, newDataDictionariesPath);
      applyDDLChanges(ddlChanges, changeListener);
   }

   public static void applyDDLChanges(DataDictionariesInfo dataDictionariesInfo, DDChangeListener changeListener) throws Exception {
      DDLChanges ddlChanges = generateDDDiff(dataDictionariesInfo);
      applyDDLChanges(ddlChanges, changeListener);
   }

   public static void applyExtendedDDChanges(DDChangeListener ddListener, boolean ignoreMaxSize) throws Exception {
      ddChangeListener = ddListener;
      ExtendedDDDiff diff = ExtendedDDAggregator.generateChanges(ddListener.getMigrationType(), ignoreMaxSize);
      diff.generateQueries();
      List[] queries = diff.getQueries();
      executeExtendedDDQueries(queries);
   }

   private static void executeExtendedDDQueries(List[] queries) throws Exception {
      List installQueries = queries[0];
      List revertQueries = queries[1];

      for (int i = 0; i < installQueries.size(); i++) {
         try {
            queryExecuted = false;
            executeQuery(installQueries.get(i), revertQueries.get(i), true);
         } catch (Exception var6) {
            var6.printStackTrace();
            OUT.severe("Exception occurred.. Hence reverting the changes");

            for (int j = queryExecuted ? i : i - 1; j >= 0; j--) {
               executeQuery(revertQueries.get(j), installQueries.get(j), true);
            }

            throw var6;
         }
      }
   }

   private static AlterTableQuery setUniqueKeyName(AlterTableQuery atq) {
      AlterTableQuery revertQuery = null;

      try {
         for (AlterOperation ao : atq.getAlterOperations()) {
            if (ao.getOperationType() == 4) {
               UniqueKeyDefinition ukd = (UniqueKeyDefinition)ao.getAlterObject();
               if (ukd.getName() == null || ukd.getName().length() == 0) {
                  String tableName = atq.getTableName();
                  TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
                  List<UniqueKeyDefinition> ukDefs = td.getUniqueKeys();
                  int uks = ukDefs == null ? 0 : ukDefs.size();
                  String ukName = tableName + "_UK";

                  while (td.getUniqueKeyDefinitionByName(ukName + uks) != null) {
                     uks++;
                  }

                  ukName = ukName + uks;
                  ukd.setName(ukName);
                  revertQuery = new AlterTableQueryImpl(tableName);
                  revertQuery.removeUniqueKey(ukName);
               }
            }
         }

         return revertQuery;
      } catch (Exception var10) {
         throw new IllegalArgumentException(var10);
      }
   }

   private static void executeQuery(Object query, Object revertQuery, boolean useDataAccess) throws Exception {
      RelationalAPI relApi = RelationalAPI.getInstance();
      SQLGenerator generator = relApi.getDBAdapter().getSQLGenerator();
      if (query instanceof AlterTableQuery) {
         AlterTableQuery aq = (AlterTableQuery)query;
         if (aq == null) {
            return;
         }

         if (aq.getTableDefinition() == null) {
            aq.setTableDefinition(MetaDataUtil.getTableDefinitionByName(aq.getTableName()));
         }

         String queryToBeExecuted = generator.getSQLForAlterTable(aq);
         queryToBeExecuted = generator.getSQLWithHiddenEncryptionKey(queryToBeExecuted);
         OUT.log(Level.INFO, "Going to execute query :: {0}, isExecutable :: {1}", new Object[]{queryToBeExecuted, aq.isExecutable()});
         boolean proceed = true;
         if (ddChangeListener != null) {
            OUT.log(Level.INFO, "Invoking PreListener");
            proceed = ddChangeListener.preInvokeForAlterTable(aq);
            OUT.log(Level.INFO, "PreListener reteurns " + proceed);
         }

         if (proceed) {
            try {
               if (useDataAccess) {
                  DataAccess.alterTable(aq);
               } else {
                  if (!aq.isValid()) {
                     aq.validate();
                  }

                  MetaDataUtil.validateAlterTableQuery(aq);
                  if (aq.isExecutable()) {
                     relApi.alterTable(aq);
                  }

                  MetaDataUtil.alterTableDefinition(aq);
               }

               queryExecuted = true;
            } catch (Exception var13) {
               var13.printStackTrace();
               if (ddChangeListener == null) {
                  throw var13;
               }

               OUT.log(Level.INFO, "Invoking handleException");
               ddChangeListener.handleExceptionForAlterTable(aq, var13);
            }

            if (ddChangeListener != null) {
               OUT.log(Level.INFO, "Invoking PostListener");
               ddChangeListener.postInvokeForAlterTable(aq);
            }
         }
      } else if (query instanceof TableDefinition) {
         TableDefinition td = (TableDefinition)query;
         OUT.log(Level.INFO, "Going to execute query :: {0}", new Object[]{generator.getSQLForCreateTable(td)});
         boolean proceedx = true;
         if (ddChangeListener != null) {
            OUT.log(Level.INFO, "Invoking PreListener");
            proceedx = ddChangeListener.preInvokeForCreateTable(td);
            OUT.log(Level.INFO, "PreListener reteurns " + proceedx);
         }

         if (proceedx) {
            try {
               if (useDataAccess) {
                  DataAccess.createTable(td.getModuleName(), td);
               } else {
                  MetaDataUtil.validateTableDefinition(td);
                  relApi.createTable(td, null);
                  MetaDataUtil.addTableDefinition(td.getModuleName(), td);
               }

               queryExecuted = true;
            } catch (Exception var14) {
               var14.printStackTrace();
               if (ddChangeListener == null) {
                  throw var14;
               }

               OUT.log(Level.INFO, "Invoking handleException");
               ddChangeListener.handleExceptionForCreateTable(td, var14);
            }

            if (ddChangeListener != null) {
               OUT.log(Level.INFO, "Invoking PostListener");
               ddChangeListener.postInvokeForCreateTable(td);
            }
         }
      } else if (!(query instanceof String)) {
         if (query instanceof UpdateQuery) {
            UpdateQuery uq = (UpdateQuery)query;
            if (uq.getTableName().equals("SB_Applications")) {
               OUT.log(
                  Level.INFO,
                  "Going to execute query :: {0}",
                  new Object[]{generator.getSQLForUpdate(uq.getTableName(), uq.getUpdateColumns(), uq.getCriteria())}
               );
               Map<Column, Object> values = uq.getUpdateColumns();
               String ddName = (String)uq.getCriteria().getValue();
               DataDictionary dd = MetaDataUtil.getDataDictionary(ddName);

               for (Column col : values.keySet()) {
                  if (col.getColumnName().equals("DC_TYPE")) {
                     String oldDcType = dd.getDynamicColumnType();
                     String newDcType = (String)values.get(col);
                     if (oldDcType != null && newDcType != null && !oldDcType.equals(newDcType)) {
                        throw new MetaDataException(
                           "The dc-type of data-dictionary \"" + ddName + "\" cannot be changed from \"" + oldDcType + "\" to \"" + newDcType + "\"."
                        );
                     }
                  }
               }

               if (useDataAccess) {
                  DataAccess.update(uq);
               }

               for (Column colx : values.keySet()) {
                  if (colx.getColumnName().equals("APPL_DESC")) {
                     dd.setDescription((String)values.get(colx));
                  } else if (colx.getColumnName().equals("TEMPLATE_META_HANDLER")) {
                     String newTemplateHandler = (String)values.get(colx);
                     dd.setTemplateMetaHandler(newTemplateHandler);
                  } else if (colx.getColumnName().equals("DC_TYPE")) {
                     dd.setDynamicColumnType((String)values.get(colx));
                  }
               }

               queryExecuted = true;
            }
         }
      } else {
         String tableName = (String)query;
         TableDefinition tableDefinition = MetaDataUtil.getTableDefinitionByName(tableName);
         if (tableDefinition == null) {
            tableDefinition = (TableDefinition)revertQuery;
         }

         OUT.log(Level.INFO, "Going to execute query :: {0}", new Object[]{generator.getSQLForDrop(tableName, true)});
         boolean proceedxx = true;
         if (ddChangeListener != null) {
            OUT.log(Level.INFO, "Invoking PreListener");
            proceedxx = ddChangeListener.preInvokeForDropTable(tableDefinition);
            OUT.log(Level.INFO, "PreListener reteurns " + proceedxx);
         }

         if (proceedxx) {
            if (tableDefinition != null && !tableDefinition.isTemplate()) {
               drop_PIDX_Table(tableName);
            }

            try {
               if (useDataAccess) {
                  DataAccess.dropTable(tableName);
               } else {
                  validateDropTable(tableName);
                  relApi.dropTable(tableName, true, null);
                  MetaDataUtil.removeTableDefinition(tableName);
               }

               queryExecuted = true;
            } catch (Exception var15) {
               var15.printStackTrace();
               if (ddChangeListener == null) {
                  throw var15;
               }

               OUT.log(Level.INFO, "Invoking handleException");
               ddChangeListener.handleExceptionForDropTable(tableDefinition, var15);
            }

            if (ddChangeListener != null) {
               OUT.log(Level.INFO, "Invoking PostListener");
               ddChangeListener.postInvokeForDropTable(tableDefinition);
            }
         }
      }
   }

   private static void drop_PIDX_Table(String tableName) throws Exception {
      String pidxTableName = tableName + "_PIDX";
      TableDefinition pidxTableDefinition = MetaDataUtil.getTableDefinitionByName(pidxTableName);
      if (pidxTableDefinition != null) {
         OUT.log(Level.INFO, "Going to drop " + tableName + "'s respective PIDX table " + pidxTableName);
         DataAccess.dropTable(pidxTableName);
      }
   }

   private static void validateDropTable(String tableName) throws MetaDataException {
      TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
      if (td == null) {
         throw new IllegalArgumentException("The specified table [" + tableName + "] doesn't exists");
      } else if (td.isTemplate() && !tableName.equals(td.getTableName())) {
         throw new UnsupportedOperationException("Not Applicable.[" + tableName + "] is a template-instance");
      }
   }

   public static DDLChanges generateDDDiff(URL[] oldDataDictionariesPath, URL[] newDataDictionariesPath) throws Exception {
      DataDictionariesInfo info = new DataDictionariesInfo(oldDataDictionariesPath, newDataDictionariesPath);
      return generateDDDiff(info);
   }

   public static DDLChanges generateDDDiff(DataDictionariesInfo dataDictionariesInfo) throws Exception {
      DataDictionaryAggregator oldAggregator = getAggregator(dataDictionariesInfo.getOldDataDictionaries());
      DataDictionaryAggregator newAggregator = getAggregator(dataDictionariesInfo.getNewDataDictionaries());
      DataDictionaryDiff installDiff = oldAggregator.diff(newAggregator);
      DDLChanges ddlChanges = new DDLChanges(installDiff);
      if (dataDictionariesInfo.ignoreMaxSizeReduction()) {
         ddlChanges.ignoreMaxSizeReduction();
      }

      ddlChanges.setOperationType(dataDictionariesInfo.getDDLOperationType());
      ddlChanges.generateDDLQueries();
      return ddlChanges;
   }

   private static DataDictionaryAggregator getAggregator(URL[] dataDictionariesPath) {
      DataDictionaryAggregator aggregator = new DataDictionaryAggregator();

      for (int i = 0; i < dataDictionariesPath.length; i++) {
         aggregator.addFile(dataDictionariesPath[i]);
      }

      return aggregator;
   }

   public static void applyDDLChanges(String backupModuleDir, String existingModuleDir, DDChangeListener changeListener) throws Exception {
      validateDirectoryExists(backupModuleDir, existingModuleDir);
      String existingDDFilesPath = existingModuleDir + File.separator + "dd-files.xml";
      String backupDDFilesPath = backupModuleDir + File.separator + "dd-files.xml";
      File existingDDFile = new File(existingDDFilesPath);
      File backupDDFile = new File(backupDDFilesPath);
      OUT.log(Level.INFO, "existingddFilePath :: {0}---> {1}", new String[]{existingDDFilesPath, "" + existingDDFile.exists()});
      OUT.log(Level.INFO, "backupddFilePath :: {0}---> {1}", new String[]{backupDDFilesPath, "" + backupDDFile.exists()});
      if (!existingDDFile.exists() && !backupDDFile.exists()) {
         existingDDFilesPath = existingModuleDir + File.separator + "data-dictionary.xml";
         existingDDFile = new File(existingDDFilesPath);
         backupDDFilesPath = backupModuleDir + File.separator + "data-dictionary.xml";
         backupDDFile = new File(backupDDFilesPath);
         if (backupDDFile.exists() && existingDDFile.exists()) {
            OUT.log(
               Level.INFO, "Going to check whether modified :: :: {0}, {1}", new String[]{existingDDFile.getCanonicalPath(), backupDDFile.getCanonicalPath()}
            );
            applyDDLChanges(
               new URL[]{new URL(URLDecoder.decode(backupDDFile.toURI().toURL().toExternalForm(), "UTF-8"))},
               new URL[]{new URL(URLDecoder.decode(existingDDFile.toURI().toURL().toExternalForm(), "UTF-8"))},
               changeListener
            );
         }
      } else {
         List<URL> oldDDs = new ArrayList<>();
         List<URL> newDDs = new ArrayList<>();
         if (existingDDFile.exists()) {
            DataObject ddFileDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(existingDDFile.toURI().toURL().toExternalForm(), "UTF-8")));
            Iterator ddFiles = ddFileDO.getRows("ConfFile");

            while (ddFiles.hasNext()) {
               Row ddEntry = (Row)ddFiles.next();
               String ddFileName = (String)ddEntry.get("URL");
               String oldDDFilePath = backupModuleDir + File.separator + ddFileName;
               String newDDFilePath = existingModuleDir + File.separator + ddFileName;
               File oldDDFile = new File(oldDDFilePath);
               File newDDFile = new File(newDDFilePath);
               if (oldDDFile.exists() && newDDFile.exists()) {
                  OUT.log(
                     Level.INFO, "Going to check whether modified :: :: {0}, {1}", new String[]{oldDDFile.getCanonicalPath(), newDDFile.getCanonicalPath()}
                  );
                  oldDDs.add(new URL(URLDecoder.decode(oldDDFile.toURI().toURL().toExternalForm(), "UTF-8")));
                  newDDs.add(new URL(URLDecoder.decode(newDDFile.toURI().toURL().toExternalForm(), "UTF-8")));
               }
            }
         }

         if (backupDDFile.exists()) {
            DataObject oldDDFileDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(backupDDFile.toURI().toURL().toExternalForm(), "UTF-8")));
            cleanupAdditionalSlashinPath(oldDDFileDO, existingModuleDir);
            DataObject newDDFileDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(existingDDFile.toURI().toURL().toExternalForm(), "UTF-8")));
            cleanupAdditionalSlashinPath(newDDFileDO, existingModuleDir);
            Iterator ddFiles = oldDDFileDO.getRows("ConfFile");

            while (ddFiles.hasNext()) {
               Row ddEntry = (Row)ddFiles.next();
               String ddFileName = (String)ddEntry.get("URL");
               if (getConfFileRow(newDDFileDO, ddFileName) == null) {
                  File oldDD = new File(backupModuleDir + File.separator + ddFileName);
                  if (!oldDD.exists()) {
                     oldDD = new File(existingModuleDir + File.separator + ddFileName);
                  }

                  OUT.log(Level.INFO, "Going to removed xml :: :: {0}", new String[]{oldDD.getCanonicalPath()});
                  oldDDs.add(new URL(URLDecoder.decode(oldDD.toURI().toURL().toExternalForm(), "UTF-8")));
               }
            }

            ddFiles = newDDFileDO.getRows("ConfFile");

            while (ddFiles.hasNext()) {
               Row ddEntry = (Row)ddFiles.next();
               String ddFileName = (String)ddEntry.get("URL");
               if (getConfFileRow(oldDDFileDO, ddFileName) == null) {
                  File newDD = new File(existingModuleDir + File.separator + ddFileName);
                  OUT.log(Level.INFO, "Going to add xml :: :: {0}", new String[]{newDD.getCanonicalPath()});
                  newDDs.add(new URL(URLDecoder.decode(newDD.toURI().toURL().toExternalForm(), "UTF-8")));
               }
            }
         }

         if (oldDDs.size() > 0 || newDDs.size() > 0) {
            URL[] oldArray = new URL[oldDDs.size()];
            URL[] newArray = new URL[newDDs.size()];

            for (int i = 0; i < oldDDs.size(); i++) {
               URL url = oldDDs.get(i);
               oldArray[i] = url;
            }

            for (int i = 0; i < newDDs.size(); i++) {
               URL url = newDDs.get(i);
               newArray[i] = url;
            }

            applyDDLChanges(oldArray, newArray, changeListener);
         }
      }
   }

   public static void applyMetaDDChanges(String oldPersistenceJarPath, String newPersistenceJarPath, DDChangeListener metaDDListener, boolean isInstall) throws Exception {
      File existingJarFile = new File(newPersistenceJarPath);
      File backUpJarFile = new File(oldPersistenceJarPath);
      String metaDDEntry = "com/adventnet/db/persistence/metadata/conf/meta-dd.xml";
      String oldDDPath = "jar:file:" + backUpJarFile.getCanonicalPath() + "!/" + metaDDEntry;
      String newDDPath = "jar:file:" + existingJarFile.getCanonicalPath() + "!/" + metaDDEntry;
      URL oldURL = new URL(oldDDPath);
      URL newURL = new URL(newDDPath);
      DataDictionariesInfo ddInfo;
      if (isInstall) {
         ddInfo = new DataDictionariesInfo(new URL[]{oldURL}, new URL[]{newURL});
      } else {
         ddInfo = new DataDictionariesInfo(new URL[]{newURL}, new URL[]{oldURL});
         metaDDListener.setMigrationType(DDChangeListener.MigrationType.UNINSTALL);
         ddInfo.setDDLOperationType(DDLChanges.DDLOperationType.REVERT);
      }

      ddInfo.ignoreMaxSizeReductionOnRevert();
      DDLChanges ddlChanges = generateDDDiff(ddInfo);
      if (isInstall) {
         applyDDLChanges(ddlChanges, metaDDListener, false);
         OUT.log(Level.INFO, "Applied meta-dd.xml changes in DB.");
         DataDictionary dd = ElementTransformer.getDataDictionary(newURL);
         MetaDataUtil.removeDataDictionaryConfiguration(dd.getName());
         MetaDataUtil.addDataDictionaryConfiguration(dd);
         OUT.log(Level.INFO, "Updating meta-dd.xml changes in MetaPersistence tables started.");
         updateMetaDataEntriesForDDLChanges(ddlChanges.getQueries(DDLChanges.DDLOperationType.INSTALL));
         OUT.log(Level.INFO, "Updating meta-dd.xml changes in MetaPersistence completed.");
      } else {
         OUT.log(Level.INFO, "Updating meta-dd.xml changes in MetaPersistence tables started.");
         updateMetaDataEntriesForDDLChanges(ddlChanges.getQueries(DDLChanges.DDLOperationType.INSTALL));
         OUT.log(Level.INFO, "Updating meta-dd.xml changes in MetaPersistence completed.");
         applyDDLChanges(ddlChanges, metaDDListener, false);
         OUT.log(Level.INFO, "Applied meta-dd.xml changes in DB.");
      }

      OUT.log(Level.INFO, "Updating meta-dd.xml changes completed.....");
   }

   private static void updateMetaDataEntriesForDDLChanges(List[] completeQueries) throws DataAccessException, MetaDataException {
      for (int i = 0; i < completeQueries.length; i++) {
         List queries = completeQueries[i];

         for (int j = 0; j < queries.size(); j++) {
            Object query = queries.get(j);
            if (query instanceof AlterTableQuery) {
               AlterTableQuery atq = (AlterTableQuery)query;
               DataObject alterDO = SchemaBrowserUtil.alterTableDefinition(atq);
               if (!alterDO.isEmpty()) {
                  DataAccess.fillGeneratedValues(alterDO);
                  DataAccess.update(alterDO);
               }
            } else if (query instanceof TableDefinition) {
               TableDefinition td = (TableDefinition)query;
               DataObject addedData = DataAccess.constructDataObject();
               SchemaBrowserUtil.addTableDefinitionInDO(td.getModuleName(), td, addedData);
               SchemaBrowserUtil.fillTableOrderInDO(addedData);
               DataAccess.add(addedData);
            } else if (query instanceof String) {
               String tableName = (String)query;
               Criteria cri = new Criteria(Column.getColumn("TableDetails", "TABLE_NAME"), tableName, 0);
               DataAccess.delete("TableDetails", cri);
            } else if (query instanceof UpdateQuery) {
               UpdateQuery uq = (UpdateQuery)query;
               DataAccess.update(uq);
            }
         }
      }
   }

   private static void validateDirectoryExists(String oldDir, String newDir) {
      if (!new File(oldDir).isDirectory()) {
         throw new IllegalArgumentException("No such directory \"" + oldDir + "\" exists.");
      } else if (!new File(newDir).isDirectory()) {
         throw new IllegalArgumentException("No such directory \"" + newDir + "\" exists.");
      }
   }

   private static Row getConfFileRow(DataObject dataObject, String confFileURL) throws DataAccessException {
      Criteria cri = new Criteria(Column.getColumn("ConfFile", "URL"), confFileURL, 0);
      return dataObject.getRow("ConfFile", cri);
   }

   private static void cleanupAdditionalSlashinPath(DataObject confFilesDO, String moduleDirPath) throws DataAccessException, IOException {
      Iterator confFileEntries = confFilesDO.getRows("ConfFile");

      while (confFileEntries.hasNext()) {
         Row confFileEntry = (Row)confFileEntries.next();
         String fileName = (String)confFileEntry.get("URL");
         File confFile = Paths.get(moduleDirPath, fileName).toFile();
         confFileEntry.set("URL", confFile.getCanonicalPath().substring(new File(moduleDirPath).getCanonicalPath().length() + 1));
         confFilesDO.updateRow(confFileEntry);
      }
   }

   private static List<URL> getDDFiles(String moduleDir) throws Exception {
      List<URL> ddFiles = new ArrayList<>();
      String ddPath = moduleDir + File.separator + "dd-files.xml";
      File ddFile = new File(ddPath);
      if (ddFile.exists()) {
         DataObject ddFilesDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(ddFile.toURI().toURL().toExternalForm(), "UTF-8")));
         Iterator ddFilesEntries = ddFilesDO.getRows("ConfFile");

         while (ddFilesEntries.hasNext()) {
            Row ddEntry = (Row)ddFilesEntries.next();
            String ddName = (String)ddEntry.get("URL");
            String ddFilePath = ddFile.getParent() + File.separator + ddName;
            File DDFile = new File(ddFilePath);
            ddFiles.add(new URL(URLDecoder.decode(DDFile.toURI().toURL().toExternalForm(), "UTF-8")));
         }
      } else {
         ddPath = moduleDir + File.separator + "data-dictionary.xml";
         ddFile = new File(ddPath);
         if (ddFile.exists()) {
            ddFiles.add(new URL(URLDecoder.decode(ddFile.toURI().toURL().toExternalForm(), "UTF-8")));
         }
      }

      return ddFiles;
   }

   public static DataDictionaryAggregator getAllDataDictionaries(String confDir) throws Exception {
      DataDictionaryAggregator aggregator = new DataDictionaryAggregator();
      String moduleXMLPath = confDir + File.separator + "module.xml";
      File moduleFile = new File(moduleXMLPath);
      DataObject moduleDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(moduleFile.toURI().toURL().toExternalForm(), "UTF-8")));
      Iterator modules = moduleDO.getRows("Module");

      while (modules.hasNext()) {
         Row moduleRow = (Row)modules.next();
         String moduleName = (String)moduleRow.get("MODULENAME");
         if (!moduleName.equals("Persistence")) {
            String moduleDir = confDir + File.separator + moduleName;

            for (URL url : getDDFiles(moduleDir)) {
               aggregator.addFile(url);
            }
         }
      }

      return aggregator;
   }

   public static DataDictionaryDiff generateDDDiff(String backupConfDir, String existingConfDir) throws Exception {
      DataDictionaryAggregator oldAggregator = getAllDataDictionaries(backupConfDir);
      DataDictionaryAggregator newAggregator = getAllDataDictionaries(existingConfDir);
      return oldAggregator.diff(newAggregator);
   }

   public static void applyDOChanges(String moduleName, String backupModuleDir, String existingModuleDir, DOXMLChangeListener dOXMLChangeListener) throws Exception {
      OUT.log(Level.INFO, "Backup Module Dir :: {0}", backupModuleDir);
      OUT.log(Level.INFO, "Existing Module Dir :: {0}", existingModuleDir);
      String serverHome = new File(server_home).getCanonicalPath();
      String existingConfFilePath = existingModuleDir + File.separator + "conf-files.xml";
      File existingConfFile = new File(existingConfFilePath);
      String backupConfFilePath = backupModuleDir + File.separator + "conf-files.xml";
      File backupConfFile = new File(backupConfFilePath);
      DataObject existingConfFileDO = null;
      DataObject backupConfFileDO = null;
      if (backupConfFile.exists()) {
         backupConfFileDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(backupConfFile.toURI().toURL().toExternalForm(), "UTF-8")));
         cleanupAdditionalSlashinPath(backupConfFileDO, existingModuleDir);
      }

      if (existingConfFile.exists()) {
         existingConfFileDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(existingConfFile.toURI().toURL().toExternalForm(), "UTF-8")));
         cleanupAdditionalSlashinPath(existingConfFileDO, existingModuleDir);
         Iterator existingConfFileEntries = existingConfFileDO.getRows("ConfFile");

         while (existingConfFileEntries.hasNext()) {
            Row confFileRow = (Row)existingConfFileEntries.next();
            String fileName = (String)confFileRow.get("URL");
            String existingDOFilePath = existingModuleDir + File.separator + fileName;
            String backupDOFilePath = backupModuleDir + File.separator + fileName;
            File existingDOFile = new File(existingDOFilePath);
            File backupDOFile = new File(backupDOFilePath);
            boolean isExistInBackupConfFile = true;
            if (backupConfFile.exists() && getConfFileRow(backupConfFileDO, fileName) == null) {
               isExistInBackupConfFile = false;
            }

            if (existingDOFile.exists() && backupDOFile.exists() && isExistInBackupConfFile) {
               String filePath = existingDOFile.getCanonicalPath().substring(serverHome.length() + 1);
               filePath = filePath.replaceAll("\\\\", "/");
               if (dOXMLChangeListener != null && dOXMLChangeListener.skipXML(filePath)) {
                  OUT.log(Level.INFO, "skipXML returning true for modified xml [{0}]", filePath);
                  continue;
               }

               String populator = (String)confFileRow.get("POPULATORCLASS");
               ConfigurationPopulator configurationPopulator = null;
               if (populator != null && populator.length() > 0) {
                  configurationPopulator = (ConfigurationPopulator)Thread.currentThread().getContextClassLoader().loadClass(populator).newInstance();
               }

               OUT.log(
                  Level.INFO,
                  "Going to check whether modified :: :: {0}, {1}",
                  new String[]{backupDOFile.getCanonicalPath(), existingDOFile.getCanonicalPath()}
               );
               XML2DOUpdater.diffXml(existingDOFile, backupDOFile, moduleName, dOXMLChangeListener, configurationPopulator, confFileRow);
            }

            if (existingDOFile.exists() && !isExistInBackupConfFile) {
               String filePathx = existingDOFile.getCanonicalPath().substring(serverHome.length() + 1);
               filePathx = filePathx.replaceAll("\\\\", "/");
               if (dOXMLChangeListener != null && dOXMLChangeListener.skipXML(filePathx)) {
                  OUT.log(Level.INFO, "skipXML returning true for added xml [{0}]", filePathx);
               } else {
                  String populator = (String)confFileRow.get("POPULATORCLASS");
                  ConfigurationPopulator configurationPopulator = null;
                  if (populator != null && populator.length() > 0) {
                     configurationPopulator = (ConfigurationPopulator)Thread.currentThread().getContextClassLoader().loadClass(populator).newInstance();
                  }

                  OUT.log(Level.INFO, "Going to add xml :: :: {0}", new String[]{existingDOFile.getCanonicalPath()});
                  XML2DOUpdater.addXml(existingDOFile, backupDOFile, moduleName, confFileRow, dOXMLChangeListener, configurationPopulator);
               }
            }
         }
      }

      if (backupConfFile.exists()) {
         ListIterator backupConfFileEntries = getListIterator(backupConfFileDO.getRows("ConfFile"));

         while (backupConfFileEntries.hasPrevious()) {
            Row confFileRowx = (Row)backupConfFileEntries.previous();
            String fileNamex = (String)confFileRowx.get("URL");
            if (!existingConfFile.exists() || getConfFileRow(existingConfFileDO, fileNamex) == null) {
               String existingDOFilePathx = existingModuleDir + File.separator + fileNamex;
               String backupDOFilePathx = backupModuleDir + File.separator + fileNamex;
               File existingDOFilex = new File(existingDOFilePathx);
               File backupDOFilex = new File(backupDOFilePathx);
               String filePathx = existingDOFilex.getCanonicalPath().substring(serverHome.length() + 1);
               filePathx = filePathx.replaceAll("\\\\", "/");
               if (dOXMLChangeListener != null && dOXMLChangeListener.skipXML(filePathx)) {
                  OUT.log(Level.INFO, "skipXML returning true for removed xml [{0}]", filePathx);
               } else {
                  OUT.log(Level.INFO, "Going to removed xml :: :: {0}", new String[]{filePathx});
                  XML2DOUpdater.removeXml(existingDOFilex, backupDOFilex, dOXMLChangeListener);
               }
            }
         }
      }
   }

   public static void applyDOChanges(String backupModuleDir, String existingModuleDir, DOXMLChangeListener dOXMLChangeListener) throws Exception {
      String backUpDir = new File(backupModuleDir).getParentFile().getParent();
      String moduleName = backupModuleDir.substring((backUpDir + File.separator + "conf" + File.separator).length(), backupModuleDir.length());
      applyDOChanges(moduleName, backupModuleDir, existingModuleDir, dOXMLChangeListener);
   }

   public static void applyDOChangesForMickeyTOMickeyLite(
      String moduleName, String existingModuleDir, String newModuleDir, DOXMLChangeListener dOXMLChangeListener
   ) throws Exception {
      OUT.log(Level.INFO, "Backup Module Dir :: {0}", existingModuleDir);
      OUT.log(Level.INFO, "Existing Module Dir :: {0}", newModuleDir);
      String serverHome = new File(server_home).getCanonicalPath();
      String newConfFilePath = newModuleDir + File.separator + "conf-files.xml";
      File newConfFile = new File(newConfFilePath);
      String existingConfFilePath = existingModuleDir + File.separator + "conf-files.xml";
      File existingConfFile = new File(existingConfFilePath);
      if (newConfFile.exists()) {
         DataObject newConfFileDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(newConfFile.toURI().toURL().toExternalForm(), "UTF-8")));
         Iterator newConfFileEntries = newConfFileDO.getRows("ConfFile");

         while (newConfFileEntries.hasNext()) {
            Row confFileEntry = (Row)newConfFileEntries.next();
            String fileName = (String)confFileEntry.get("URL");
            String newDOFilePath = newModuleDir + File.separator + fileName;
            String existingDOFilePath = existingModuleDir + File.separator + fileName;
            File newDOFile = new File(newDOFilePath);
            File existingDOFile = new File(existingDOFilePath);
            boolean isExistInBackupConfFile = true;
            if (existingConfFile.exists()
               && getConfFileRow(
                     Xml2DoConverter.transform(new URL(URLDecoder.decode(existingConfFile.toURI().toURL().toExternalForm(), "UTF-8"))), "conf/" + fileName
                  )
                  == null) {
               isExistInBackupConfFile = false;
            }

            if (newDOFile.exists() && existingDOFile.exists() && isExistInBackupConfFile) {
               String filePath = newDOFile.getCanonicalPath().substring(serverHome.length() + 1);
               filePath = filePath.replaceAll("\\\\", "/");
               if (dOXMLChangeListener != null && dOXMLChangeListener.skipXML(filePath)) {
                  OUT.log(Level.INFO, "skipXML returning true for modified xml [{0}]", filePath);
                  continue;
               }

               String populator = (String)confFileEntry.get("POPULATORCLASS");
               ConfigurationPopulator configurationPopulator = null;
               if (populator != null && populator.length() > 0) {
                  configurationPopulator = (ConfigurationPopulator)Thread.currentThread().getContextClassLoader().loadClass(populator).newInstance();
               }

               OUT.log(
                  Level.INFO, "Going to check whether modified :: :: {0}, {1}", new String[]{existingDOFile.getCanonicalPath(), newDOFile.getCanonicalPath()}
               );
               XML2DOUpdater.diffXml(newDOFile, existingDOFile, moduleName, dOXMLChangeListener, configurationPopulator, confFileEntry);
            }

            if (newDOFile.exists() && !isExistInBackupConfFile) {
               String filePathx = newDOFile.getCanonicalPath().substring(serverHome.length() + 1);
               filePathx = filePathx.replaceAll("\\\\", "/");
               if (dOXMLChangeListener != null && dOXMLChangeListener.skipXML(filePathx)) {
                  OUT.log(Level.INFO, "skipXML returning true for added xml [{0}]", filePathx);
               } else {
                  String populator = (String)confFileEntry.get("POPULATORCLASS");
                  ConfigurationPopulator configurationPopulator = null;
                  if (populator != null && populator.length() > 0) {
                     configurationPopulator = (ConfigurationPopulator)Thread.currentThread().getContextClassLoader().loadClass(populator).newInstance();
                  }

                  if (!newDOFile.getName().equals("service.xml")) {
                     OUT.log(Level.INFO, "Going to add xml :: :: {0}", new String[]{newDOFile.getCanonicalPath()});
                     XML2DOUpdater.addXml(newDOFile, existingDOFile, moduleName, confFileEntry, dOXMLChangeListener, configurationPopulator);
                  }
               }
            }
         }
      }

      if (existingConfFile.exists()) {
         DataObject existingConfFileDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(existingConfFile.toURI().toURL().toExternalForm(), "UTF-8")));
         DataObject newConfFileDO = null;
         if (newConfFile.exists()) {
            newConfFileDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(newConfFile.toURI().toURL().toExternalForm(), "UTF-8")));
         }

         Iterator existingConfFileEntries = existingConfFileDO.getRows("ConfFile");

         while (existingConfFileEntries.hasNext()) {
            Row confFileEntryx = (Row)existingConfFileEntries.next();
            String fileNamex = (String)confFileEntryx.get("URL");
            fileNamex = fileNamex.substring(fileNamex.lastIndexOf("/") + 1);
            if (newConfFileDO == null || getConfFileRow(newConfFileDO, fileNamex) == null) {
               String newDOFilePathx = newModuleDir + File.separator + fileNamex;
               String existingDOFilePathx = existingModuleDir + File.separator + fileNamex;
               File newDOFilex = new File(newDOFilePathx);
               File existingDOFilex = new File(existingDOFilePathx);
               String filePathx = newDOFilex.getCanonicalPath().substring(serverHome.length() + 1);
               filePathx = filePathx.replaceAll("\\\\", "/");
               if (dOXMLChangeListener != null && dOXMLChangeListener.skipXML(filePathx)) {
                  OUT.log(Level.INFO, "skipXML returning true for removed xml [{0}]", filePathx);
               } else {
                  OUT.log(Level.INFO, "Going to remove xml :: :: {0}", new String[]{filePathx});
                  XML2DOUpdater.removeXml(newDOFilex, existingDOFilex, dOXMLChangeListener);
               }
            }
         }
      }
   }

   private static ListIterator getListIterator(Iterator it) {
      List<Row> rows = new ArrayList<>();

      while (it.hasNext()) {
         Row r = (Row)it.next();
         rows.add(r);
      }

      return rows.listIterator(rows.size());
   }

   public static void revertDOChanges(String moduleName, String backupModuleDir, String existingModuleDir, DOXMLChangeListener dOXMLChangeListener) throws Exception {
      XML2DOUpdater.isIntallProgress = false;
      OUT.log(Level.INFO, "Backup Module Dir :: {0}", backupModuleDir);
      OUT.log(Level.INFO, "Existing Module Dir :: {0}", existingModuleDir);
      String serverHome = new File(server_home).getCanonicalPath();
      String existingConfFilePath = existingModuleDir + File.separator + "conf-files.xml";
      File existingConfFile = new File(existingConfFilePath);
      String backupConfFilePath = backupModuleDir + File.separator + "conf-files.xml";
      File backupConfFile = new File(backupConfFilePath);
      DataObject existingConfFileDO = null;
      DataObject backupConfFileDO = null;
      if (backupConfFile.exists()) {
         backupConfFileDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(backupConfFile.toURI().toURL().toExternalForm(), "UTF-8")));
         cleanupAdditionalSlashinPath(backupConfFileDO, existingModuleDir);
      }

      if (existingConfFile.exists()) {
         existingConfFileDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(existingConfFile.toURI().toURL().toExternalForm(), "UTF-8")));
         cleanupAdditionalSlashinPath(existingConfFileDO, existingModuleDir);
         ListIterator existingConfFileEntries = getListIterator(existingConfFileDO.getRows("ConfFile"));

         while (existingConfFileEntries.hasPrevious()) {
            Row confFileRow = (Row)existingConfFileEntries.previous();
            String fileName = (String)confFileRow.get("URL");
            String existingDOFilePath = existingModuleDir + File.separator + fileName;
            String backupDOFilePath = backupModuleDir + File.separator + fileName;
            File existingDOFile = new File(existingDOFilePath);
            File backupDOFile = new File(backupDOFilePath);
            boolean isExistInBackupConfFile = true;
            if (backupConfFile.exists() && getConfFileRow(backupConfFileDO, fileName) == null) {
               isExistInBackupConfFile = false;
            }

            if (existingDOFile.exists() && backupDOFile.exists() && isExistInBackupConfFile) {
               String filePath = existingDOFile.getCanonicalPath().substring(serverHome.length() + 1);
               filePath = filePath.replaceAll("\\\\", "/");
               if (dOXMLChangeListener != null && dOXMLChangeListener.skipXML(filePath)) {
                  OUT.log(Level.INFO, "skipXML returning true for modified xml [{0}]", filePath);
                  continue;
               }

               String populator = (String)confFileRow.get("POPULATORCLASS");
               ConfigurationPopulator configurationPopulator = null;
               if (populator != null && populator.length() > 0) {
                  configurationPopulator = (ConfigurationPopulator)Thread.currentThread().getContextClassLoader().loadClass(populator).newInstance();
               }

               OUT.log(
                  Level.INFO,
                  "Going to check whether modified :: :: {0}, {1}",
                  new String[]{backupDOFile.getCanonicalPath(), existingDOFile.getCanonicalPath()}
               );
               XML2DOUpdater.diffXml(existingDOFile, backupDOFile, moduleName, dOXMLChangeListener, configurationPopulator, null);
            }

            if (existingDOFile.exists() && !isExistInBackupConfFile) {
               String filePathx = existingDOFile.getCanonicalPath().substring(serverHome.length() + 1);
               filePathx = filePathx.replaceAll("\\\\", "/");
               if (dOXMLChangeListener != null && dOXMLChangeListener.skipXML(filePathx)) {
                  OUT.log(Level.INFO, "skipXML returning true for removed xml [{0}]", filePathx);
               } else {
                  OUT.log(Level.INFO, "Going to remove xml :: :: {0}", new String[]{existingDOFile.getCanonicalPath()});
                  XML2DOUpdater.removeXml(existingDOFile, backupDOFile, dOXMLChangeListener);
               }
            }
         }
      }

      if (backupConfFile.exists()) {
         Iterator backupConfFileEntries = backupConfFileDO.getRows("ConfFile");

         while (backupConfFileEntries.hasNext()) {
            Row confFileRowx = (Row)backupConfFileEntries.next();
            String fileNamex = (String)confFileRowx.get("URL");
            if (existingConfFile.exists() && getConfFileRow(existingConfFileDO, fileNamex) == null) {
               String existingDOFilePathx = existingModuleDir + File.separator + fileNamex;
               String backupDOFilePathx = backupModuleDir + File.separator + fileNamex;
               File existingDOFilex = new File(existingDOFilePathx);
               File backupDOFilex = new File(backupDOFilePathx);
               String filePathx = existingDOFilex.getCanonicalPath().substring(serverHome.length() + 1);
               filePathx = filePathx.replaceAll("\\\\", "/");
               if (dOXMLChangeListener != null && dOXMLChangeListener.skipXML(filePathx)) {
                  OUT.log(Level.INFO, "skipXML returning true for added xml [{0}]", filePathx);
               } else {
                  String populator = (String)confFileRowx.get("POPULATORCLASS");
                  ConfigurationPopulator configurationPopulator = null;
                  if (populator != null && populator.length() > 0) {
                     configurationPopulator = (ConfigurationPopulator)Thread.currentThread().getContextClassLoader().loadClass(populator).newInstance();
                  }

                  OUT.log(Level.INFO, "Going to add xml :: :: {0}", new String[]{filePathx});
                  XML2DOUpdater.addXml(existingDOFilex, backupDOFilex, moduleName, confFileRowx, dOXMLChangeListener, configurationPopulator);
               }
            }
         }
      }
   }

   public static void revertDOChanges(String backupModuleDir, String existingModuleDir, DOXMLChangeListener dOXMLChangeListener) throws Exception {
      String backUpDir = new File(backupModuleDir).getParentFile().getParent();
      OUT.log(Level.INFO, "backupDir :: " + backUpDir);
      String moduleName = backupModuleDir.substring((backUpDir + File.separator + "conf" + File.separator).length(), backupModuleDir.length());
      revertDOChanges(moduleName, backupModuleDir, existingModuleDir, dOXMLChangeListener);
   }

   public static void removeDOXMLFiles(File removedModuleConfFilesXml, DOXMLChangeListener dOXMLChangeListener, boolean isInstall) throws Exception {
      XML2DOUpdater.isIntallProgress = isInstall;
      String serverHome = new File(server_home).getCanonicalPath();
      if (removedModuleConfFilesXml.exists()) {
         DataObject confFileDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(removedModuleConfFilesXml.toURI().toURL().toExternalForm(), "UTF-8")));
         ListIterator li = getListIterator(confFileDO.getRows("ConfFile"));

         while (li.hasPrevious()) {
            Row confFileRow = (Row)li.previous();
            String fileName = (String)confFileRow.get("URL");
            String doXmlFilePath = removedModuleConfFilesXml.getParentFile().getCanonicalPath() + File.separator + fileName;
            File doXmlFile = new File(doXmlFilePath);
            String filePath = doXmlFile.getCanonicalPath().substring(serverHome.length() + 1);
            filePath = filePath.replaceAll("\\\\", "/");
            if (dOXMLChangeListener != null && dOXMLChangeListener.skipXML(filePath)) {
               OUT.log(Level.INFO, "skipXML returning true for removed xml [{0}]", filePath);
            } else {
               OUT.log(Level.INFO, "Going to remove xml :: :: {0}", new String[]{doXmlFile.getCanonicalPath()});
               XML2DOUpdater.removeXml(doXmlFile, null, dOXMLChangeListener);
            }
         }
      } else {
         OUT.log(Level.INFO, "No conf-files.xml exists in removed module.");
      }
   }

   public static void removeDOXMLFiles(String existingModuleDir, String backupModuleDir, DOXMLChangeListener dOXMLChangeListener, boolean isInstall) throws Exception {
      XML2DOUpdater.isIntallProgress = isInstall;
      String serverHome = new File(server_home).getCanonicalPath();
      String backupConfFilesPath = backupModuleDir + File.separator + "conf-files.xml";
      File backupConfFile = new File(backupConfFilesPath);
      String existingConfFilesPath = existingModuleDir + File.separator + "conf-files.xml";
      File existingConfFile = new File(existingConfFilesPath);
      DataObject confFileDO = null;
      if (isInstall && backupConfFile.exists()) {
         confFileDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(backupConfFile.toURI().toURL().toExternalForm(), "UTF-8")));
      } else if (existingConfFile.exists()) {
         confFileDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(existingConfFile.toURI().toURL().toExternalForm(), "UTF-8")));
      }

      if (confFileDO != null) {
         ListIterator confFileEntries = getListIterator(confFileDO.getRows("ConfFile"));

         while (confFileEntries.hasPrevious()) {
            Row confFileEntry = (Row)confFileEntries.previous();
            String fileName = (String)confFileEntry.get("URL");
            String existingDOFilePath = existingModuleDir + File.separator + fileName;
            File existingDOFile = new File(existingDOFilePath);
            String backupDOFilePath = backupModuleDir + File.separator + fileName;
            File backupDOFile = new File(backupDOFilePath);
            String filePath = existingDOFile.getCanonicalPath().substring(serverHome.length() + 1);
            filePath = filePath.replaceAll("\\\\", "/");
            if (dOXMLChangeListener != null && dOXMLChangeListener.skipXML(filePath)) {
               OUT.log(Level.INFO, "skipXML returning true for removed xml [{0}]", filePath);
            } else {
               OUT.log(Level.INFO, "Going to remove xml :: :: {0}", new String[]{existingDOFile.getCanonicalPath()});
               XML2DOUpdater.removeXml(existingDOFile, backupDOFile, dOXMLChangeListener);
            }
         }
      } else {
         OUT.log(Level.INFO, "No conf-files.xml exists in removed module.");
      }
   }

   public static void populateDOXMLFiles(File newModuleConfFilesXml, String moduleName, DOXMLChangeListener doXMLListener) throws Exception {
      if (newModuleConfFilesXml.exists()) {
         String serverHome = new File(server_home).getCanonicalPath();
         DataObject confFileDO = Xml2DoConverter.transform(new URL(URLDecoder.decode(newModuleConfFilesXml.toURI().toURL().toExternalForm(), "UTF-8")));
         Iterator confFileEntries = confFileDO.getRows("ConfFile");

         while (confFileEntries.hasNext()) {
            Row confFileRow = (Row)confFileEntries.next();
            String fileName = (String)confFileRow.get("URL");
            String doXmlFilePath = newModuleConfFilesXml.getParentFile().getCanonicalPath() + File.separator + fileName;
            File doXmlFile = new File(doXmlFilePath);
            String filePath = doXmlFile.getCanonicalPath().substring(serverHome.length() + 1);
            filePath = filePath.replaceAll("\\\\", "/");
            if (doXMLListener != null && doXMLListener.skipXML(filePath)) {
               OUT.info("skipXML returning true for added xml " + filePath);
            } else {
               String populator = (String)confFileRow.get("POPULATORCLASS");
               ConfigurationPopulator configurationPopulator = null;
               if (populator != null && populator.length() > 0) {
                  configurationPopulator = (ConfigurationPopulator)Thread.currentThread().getContextClassLoader().loadClass(populator).newInstance();
               }

               OUT.info("Going to add xml :: " + doXmlFile.getCanonicalPath());
               XML2DOUpdater.addXml(doXmlFile, null, moduleName, confFileRow, doXMLListener, configurationPopulator);
            }
         }
      } else {
         OUT.info("No conf-files.xml exists in newly added module.");
      }
   }

   public static boolean isMigrationRunning() {
      return isMigrationRunnning;
   }

   static {
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.MODIFY_DD.ordinal(), DDLChanges.DDLOperation.MODIFY_DD.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.DROP_FK.ordinal(), DDLChanges.DDLOperation.ADD_FK.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.DROP_UK.ordinal(), DDLChanges.DDLOperation.ADD_UK.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.DROP_PK.ordinal(), DDLChanges.DDLOperation.ADD_PK.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.DROP_IDX.ordinal(), DDLChanges.DDLOperation.ADD_IDX.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.ADD_COLUMN.ordinal(), DDLChanges.DDLOperation.DROP_COLUMN.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.MODIFY_COLUMN.ordinal(), DDLChanges.DDLOperation.MODIFY_COLUMN.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.MODIFY_PK.ordinal(), DDLChanges.DDLOperation.MODIFY_PK.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.ADD_IDX.ordinal(), DDLChanges.DDLOperation.DROP_IDX.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.ADD_PK.ordinal(), DDLChanges.DDLOperation.DROP_PK.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.ADD_UK.ordinal(), DDLChanges.DDLOperation.DROP_UK.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.CREATE_TABLE.ordinal(), DDLChanges.DDLOperation.DROP_TABLE.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.MODIFY_TABLE.ordinal(), DDLChanges.DDLOperation.MODIFY_TABLE.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.MODIFY_FK.ordinal(), DDLChanges.DDLOperation.MODIFY_FK.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.ADD_FK.ordinal(), DDLChanges.DDLOperation.DROP_FK.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.DROP_TABLE.ordinal(), DDLChanges.DDLOperation.CREATE_TABLE.ordinal());
      INSTALLVSREVERT.put(DDLChanges.DDLOperation.DROP_COLUMN.ordinal(), DDLChanges.DDLOperation.ADD_COLUMN.ordinal());
   }
}
