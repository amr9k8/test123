package com.adventnet.persistence.migration;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.mfw.ConfPopulator;
import com.adventnet.persistence.ActionInfo;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceUtil;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.internal.AppResources;
import com.adventnet.persistence.xml.ConfUrlInfo;
import com.adventnet.persistence.xml.ConfigurationPopulator;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.zoho.migration.TableLevelConfigurationHandlerUtil;
import java.io.File;
import java.net.URL;
import java.net.URLDecoder;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

class XML2DOUpdater {
   private static final String CLASS_NAME = XML2DOUpdater.class.getName();
   private static final Logger OUT = Logger.getLogger(CLASS_NAME);
   private static int opPreference = 1;
   private static String fileToBeUpdated = null;
   private static boolean isJarFile = false;
   static boolean isIntallProgress = true;
   private static String server_home = AppResources.SERVER_HOME;

   public XML2DOUpdater() {
   }

   private static void init(String filetobeUpdated) {
      fileToBeUpdated = filetobeUpdated;
      if (fileToBeUpdated.indexOf("!/") != -1) {
         isJarFile = true;
      }
   }

   static void addXml(
      File newFile, File backUpFile, String moduleName, Row confFileRow, DOXMLChangeListener doXmlChangeListener, ConfigurationPopulator populator
   ) throws Exception {
      String serverHome = new File(server_home).getCanonicalPath();
      String fileToBeAdded = newFile.getCanonicalPath().substring(serverHome.length() + 1);
      fileToBeAdded = fileToBeAdded.replaceAll("\\\\", "/");
      OUT.log(Level.INFO, "fileToBeAdded : : {0}", fileToBeAdded);
      File file = !isIntallProgress && backUpFile != null && backUpFile.exists() ? backUpFile : newFile;
      DataObject data = Xml2DoConverter.transform(file.getAbsolutePath());
      Row cfRow = data.getRow("ConfFile");
      if (cfRow == null) {
         cfRow = new Row("ConfFile");
      }

      cfRow.set("URL", ConfUrlInfo.getRelativePath(file.getCanonicalPath()));
      String handlerClass = (String)confFileRow.get("HANDLERCLASS");
      cfRow.set("HANDLERCLASS", handlerClass);
      cfRow.set("POPULATORCLASS", confFileRow.get("POPULATORCLASS"));
      if (data.getRow("ConfFile") == null) {
         data.addRow(cfRow);
      } else {
         data.updateRow(cfRow);
      }

      if (data.getRow("ConfFileToModule") == null) {
         Row cf_module = new Row("ConfFileToModule");
         cf_module.set("FILEID", cfRow.get("FILEID"));
         cf_module.set("MODULE_ID", getModuleId(moduleName));
         data.addRow(cf_module);
      }

      DataAccess.fillGeneratedValues(data);
      OUT.log(Level.INFO, "Data to be added :: {0}", data);
      XmlChangeNotifyObject notifyObj = new DoXmlChangeNotifyObject();
      notifyObj.setLatestXMLDO(data);
      notifyObj.setXMLDiffDO(data);
      OUT.log(Level.INFO, "Table Level configuration Handler started for :: {0}", fileToBeAdded);
      TableLevelConfigurationHandlerUtil.invokeHandlers(notifyObj.getXMLDiffDO());
      if (doXmlChangeListener != null) {
         boolean proceed = doXmlChangeListener.preInvoke(fileToBeAdded, notifyObj);
         OUT.log(Level.INFO, "doXmlChangeListener preInvoke returns :: {0}", proceed);
         if (!proceed) {
            return;
         }
      }

      data = notifyObj.getXMLDiffDO();
      DataObject commitedDO;
      if (populator != null) {
         OUT.log(Level.INFO, "using the populator [{0}]", populator.getClass().getName());
         populator.populate(data);
         commitedDO = data;
         OUT.log(Level.INFO, "commitedDO :: [{0}]", data);
      } else {
         commitedDO = DataAccess.add(data);
      }

      if (doXmlChangeListener != null) {
         doXmlChangeListener.postInvoke(fileToBeAdded, commitedDO);
      }
   }

   private static long getModuleId(String moduleName) throws Exception {
      long moduleId = 0L;
      DataObject ModuleDO = DataAccess.get("Module", new Criteria(Column.getColumn("Module", "MODULENAME"), moduleName, 0));
      Row moduleEntry = ModuleDO.getFirstRow("Module");
      if (moduleEntry != null) {
         moduleId = Long.parseLong(moduleEntry.get("MODULE_ID").toString());
      }

      return moduleId;
   }

   static void diffXml(
      File existingFile, File backUpFile, String moduleName, DOXMLChangeListener doXmlChangeListener, ConfigurationPopulator populator, Row xmlConfFileEntry
   ) throws Exception {
      String serverHome = new File(server_home).getCanonicalPath();
      String filePath = existingFile.getCanonicalPath().substring(serverHome.length() + 1);
      filePath = filePath.replaceAll("\\\\", "/");
      init(filePath);
      OUT.log(Level.INFO, "filetobeupdated : : {0}", fileToBeUpdated);
      Row cfRow = getCFRow(moduleName, xmlConfFileEntry, existingFile);
      OUT.log(Level.INFO, "CFRow :: " + cfRow);
      Map patternValues = getPatternValues();
      OUT.log(Level.INFO, "pattern Values :: {0}", patternValues);
      if (doXmlChangeListener != null) {
         opPreference = doXmlChangeListener.getPreference(fileToBeUpdated);
      }

      OUT.log(Level.INFO, "opertionPreference :: {0}", opPreference);
      DataObject latestXMLDO;
      DataObject existingXMLDO;
      if (isIntallProgress) {
         latestXMLDO = checkAndParse(existingFile.getCanonicalPath(), cfRow, patternValues);
         existingXMLDO = checkAndParse(backUpFile.getCanonicalPath(), cfRow, patternValues);
      } else {
         existingXMLDO = checkAndParse(existingFile.getCanonicalPath(), cfRow, patternValues);
         latestXMLDO = checkAndParse(backUpFile.getCanonicalPath(), cfRow, patternValues);
      }

      OUT.log(Level.INFO, "existingXMLDO :: {0}", existingXMLDO);
      OUT.log(Level.INFO, "latestXMLDO   :: {0}", latestXMLDO);
      diffXml(latestXMLDO, existingXMLDO, cfRow, doXmlChangeListener, populator);
   }

   private static HashMap getPatternValues() throws Exception {
      SelectQuery query = new SelectQueryImpl(new Table("UVHValues"));
      HashMap patternVsValue = null;

      try {
         query.addSelectColumn(Column.getColumn(null, "*"));
         Join j = new Join("UVHValues", "ConfFile", new String[]{"FILEID"}, new String[]{"FILEID"}, 1);
         query.addJoin(j);
         String urlCriteria = (isJarFile ? "jar*" : "*") + fileToBeUpdated;
         Criteria criteria = new Criteria(Column.getColumn("ConfFile", "URL"), urlCriteria, 2);
         query.setCriteria(criteria);
         OUT.log(Level.INFO, " Query  to fetch uvh pattern  : {0}", RelationalAPI.getInstance().getSelectSQL(query));
         DataObject sqlDO = DataAccess.get(query);
         OUT.log(Level.INFO, " Fetched DO  : {0}", sqlDO);
         if (sqlDO.size("UVHValues") > 0) {
            patternVsValue = new HashMap();
            Iterator keyiter = sqlDO.get("UVHValues", "PATTERN");
            Iterator valueiter = sqlDO.get("UVHValues", "GENVALUES");

            while (keyiter.hasNext()) {
               patternVsValue.put(keyiter.next(), valueiter.next());
            }
         }

         return patternVsValue;
      } catch (Exception var8) {
         var8.printStackTrace();
         throw var8;
      }
   }

   private static Row getCFRow(String moduleName, Row xmlConfFileEntry, File doXmlFile) throws DataAccessException {
      SelectQuery query = new SelectQueryImpl(new Table("ConfFile"));
      query.addSelectColumn(new Column("ConfFile", "*"));
      String urlCriteria = (isJarFile ? "jar*" : "*") + fileToBeUpdated;
      Criteria criteria = new Criteria(new Column("ConfFile", "URL"), urlCriteria, 2);
      query.setCriteria(criteria);
      DataObject data = DataAccess.get(query);
      Row retRow = data.getRow("ConfFile");

      try {
         if (retRow == null) {
            DataObject var11 = new WritableDataObject();
            retRow = new Row("ConfFile");
            retRow.set("URL", ConfUrlInfo.getRelativePath(doXmlFile.getCanonicalPath()));
            String handlerClass = xmlConfFileEntry != null ? (String)xmlConfFileEntry.get("HANDLERCLASS") : null;
            retRow.set("HANDLERCLASS", handlerClass);
            var11.addRow(retRow);
            Row cf_module = new Row("ConfFileToModule");
            cf_module.set("FILEID", retRow.get("FILEID"));
            cf_module.set("MODULE_ID", ConfPopulator.getModuleId(moduleName));
            var11.addRow(cf_module);
            OUT.log(Level.INFO, "Patch for ConfFile before add ::: {0}", var11);
            DataAccess.add(var11);
            OUT.log(Level.INFO, "Patch for ConfFile after add  ::: {0}", var11);
            retRow = var11.getRow("ConfFile");
         }

         return retRow;
      } catch (Exception var10) {
         throw new DataAccessException(var10);
      }
   }

   private static DataObject checkAndParse(String fileLoc, Row cfRow, Map map) throws Exception {
      if (isJarFile) {
         int index = fileLoc.indexOf("!/");
         File f = new File(fileLoc.substring(0, index));
         if (f.exists()) {
            File absFile = f.getAbsoluteFile();
            ZipFile jf = new ZipFile(absFile);
            String jfEntry = fileLoc.substring(index + 2);
            ZipEntry entry = jf.getEntry(jfEntry);
            if (entry != null) {
               URL url = new URL("jar", "", URLDecoder.decode(absFile.toURI().toURL().toExternalForm(), "UTF-8") + fileLoc.substring(index));
               return parseXML(url, cfRow, map);
            }
         }
      } else {
         File f = new File(fileLoc);
         if (f.exists()) {
            return parseXML(new URL(URLDecoder.decode(f.getAbsoluteFile().toURI().toURL().toExternalForm(), "UTF-8")), cfRow, map);
         }

         OUT.log(Level.WARNING, "ERROR !!!!! The given XMLFile is not found :: {0}", f);
      }

      return DataAccess.constructDataObject();
   }

   private static DataObject parseXML(URL file, Row cfRow, Map map) throws Exception {
      DataObject data = Xml2DoConverter.transform(file, true, map);
      if (data.containsTable("UVHValues")) {
         data.set("UVHValues", "FILEID", cfRow.get("FILEID"));
      }

      if (data.containsTable("ConfFile")) {
         data.deleteRows("ConfFile", (Row)null);
      }

      return data;
   }

   private static void diffXml(
      DataObject latestXMLDO, DataObject existingXMLDO, Row cfRow, DOXMLChangeListener doXmlChangeListener, ConfigurationPopulator populator
   ) throws Exception {
      DataAccess.fillGeneratedValues(existingXMLDO);
      DataAccess.fillGeneratedValues(latestXMLDO);
      ((WritableDataObject)existingXMLDO).clearOperations();
      ((WritableDataObject)latestXMLDO).clearOperations();
      DataObject xmlDiffDO = existingXMLDO.diff(latestXMLDO);
      OUT.log(Level.INFO, "xmlDiffDO :: {0}", xmlDiffDO);
      HashMap map = ((WritableDataObject)xmlDiffDO).getActionsFor("delete");
      if (!xmlDiffDO.isEmpty() || map != null && !map.isEmpty()) {
         XmlChangeNotifyObject notifyObj = new DoXmlChangeNotifyObject();
         notifyObj.setExistingXMLDO(existingXMLDO);
         notifyObj.setLatestXMLDO(latestXMLDO);
         notifyObj.setXMLDiffDO(xmlDiffDO);
         DataObject var18 = (WritableDataObject)notifyObj.getXMLDiffDO();
         if (opPreference == 2) {
            Map tableNameVsActionInfos = var18.getActionsFor("update");
            if (tableNameVsActionInfos != null) {
               Iterator iterator = tableNameVsActionInfos.keySet().iterator();
               DataObject dbDO = new WritableDataObject();

               while (iterator.hasNext()) {
                  String tableName = (String)iterator.next();
                  TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);
                  PrimaryKeyDefinition pkDef = td.getPrimaryKey();
                  Iterator actionInfos = ((List)tableNameVsActionInfos.get(tableName)).iterator();
                  List values = new ArrayList();
                  if (pkDef.getColumnList().size() == 1) {
                     String pkColName = pkDef.getColumnList().get(0);

                     while (actionInfos.hasNext()) {
                        ActionInfo actionInfo = (ActionInfo)actionInfos.next();
                        values.add(actionInfo.getValue().get(pkColName));
                     }

                     dbDO.merge(fetchDataFromDBFor(tableName, pkColName, values));
                  } else {
                     while (actionInfos.hasNext()) {
                        ActionInfo actionInfo = (ActionInfo)actionInfos.next();
                        values.add(actionInfo.getValue());
                     }

                     dbDO.merge(fetchDataFromDBFor(tableName, values));
                  }
               }

               ((WritableDataObject)dbDO).clearOperations();
               Iterator dbDORows = dbDO.getRows(null);

               while (dbDORows.hasNext()) {
                  Row dbDORow = (Row)dbDORows.next();
                  Row xmlDiffDORow = var18.getRow(dbDORow.getTableName(), dbDORow);
                  Row existingXMLDORow = existingXMLDO.getRow(dbDORow.getTableName(), dbDORow);
                  OUT.log(Level.INFO, "dbDORow :: " + dbDORow);
                  OUT.log(Level.INFO, "xmlDiffDORow :: " + xmlDiffDORow);
                  OUT.log(Level.INFO, "existingXMLDORow (before setting dbrow values):: " + existingXMLDORow);
                  List columns = existingXMLDORow.getColumns();

                  for (int i = 1; i <= columns.size(); i++) {
                     existingXMLDORow.set(i, dbDORow.get(i));
                  }

                  OUT.log(Level.INFO, "existingXMLDORow (after setting dbrow values):: " + existingXMLDORow);
                  int[] changedColIndices = existingXMLDORow.getChangedColumnIndex();
                  if (changedColIndices != null) {
                     for (int a = 0; a < changedColIndices.length; a++) {
                        xmlDiffDORow.set(changedColIndices[a], existingXMLDORow.get(changedColIndices[a]));
                     }

                     var18.updateRow(xmlDiffDORow);
                  }
               }
            } else {
               OUT.log(Level.INFO, "There is no update row operation in the xmlDiffDO : : {0}", var18);
            }
         }

         OUT.log(Level.INFO, "updated xmlDiffDO : {0}", var18);
         deleteUVHValues(var18, (Long)cfRow.get("FILEID"));
         OUT.log(Level.INFO, "updated xmlDiffDO after adding UVHValues rows for delete : {0}", var18);
         XmlChangeNotifyObject notifyObject = new DoXmlChangeNotifyObject();
         notifyObject.setExistingXMLDO(existingXMLDO);
         notifyObject.setLatestXMLDO(latestXMLDO);
         notifyObject.setXMLDiffDO(var18);
         OUT.log(Level.INFO, "Table Level configuration Handler started for :: {0}", fileToBeUpdated);
         TableLevelConfigurationHandlerUtil.invokeHandlers(notifyObject.getXMLDiffDO());
         doUpdate(notifyObject, doXmlChangeListener, populator);
      } else {
         OUT.log(Level.INFO, "Since No changes exists in xmlDiff, skipping the xml Change update.");
      }
   }

   private static DataObject fetchDataFromDBFor(String tableName, List rows) throws Exception {
      DataObject returnDO = new WritableDataObject();
      int size = ((Row)rows.get(0)).getPKColumns().size();
      int fetchSize = 60 / size;

      for (int index = 0; index < rows.size(); index += fetchSize) {
         int to = index + fetchSize;
         List subList = rows.subList(index, to < rows.size() ? to : rows.size());
         returnDO.merge(DataAccess.get(tableName, subList));
      }

      return returnDO;
   }

   private static DataObject fetchDataFromDBFor(String tableName, String columnName, List values) throws Exception {
      ColumnDefinition cd = MetaDataUtil.getTableDefinitionByName(tableName).getColumnDefinitionByName(columnName);
      String dataType = cd.getDataType();
      int type = QueryUtil.getJavaSQLType(dataType);
      DataObject returnDO = new WritableDataObject();

      for (int index = 0; index < values.size(); index += 100) {
         int to = index + 99;
         List subList = values.subList(index, to < values.size() ? to : values.size());
         Object value;
         switch (type) {
            case -5:
               value = new long[subList.size()];

               for (int i = 0; i < subList.size(); i++) {
                  ((long[])value)[i] = (Long)subList.get(i);
               }
               break;
            case 1:
            case 12:
               value = subList.toArray(new String[0]);
               break;
            case 4:
               value = new int[subList.size()];

               for (int i = 0; i < subList.size(); i++) {
                  ((int[])value)[i] = (Integer)subList.get(i);
               }
               break;
            case 6:
               value = subList.toArray(new Float[0]);
               break;
            case 8:
               value = subList.toArray(new Double[0]);
               break;
            case 91:
               value = subList.toArray(new Date[0]);
               break;
            case 92:
            case 93:
               value = subList.toArray(new Timestamp[0]);
               break;
            default:
               value = subList.toArray();
         }

         Criteria c = new Criteria(new Column(tableName, columnName), value, 8);
         returnDO.merge(DataAccess.get(tableName, c));
      }

      return returnDO;
   }

   private static void doUpdate(XmlChangeNotifyObject notifyObject, DOXMLChangeListener doXmlChangeListener, ConfigurationPopulator populator) throws Exception {
      try {
         boolean proceed = true;
         if (doXmlChangeListener != null) {
            try {
               proceed = doXmlChangeListener.preInvoke(fileToBeUpdated, notifyObject);
               OUT.log(Level.INFO, "doXmlChangeListener preInvoke returns :: " + proceed);
            } catch (Exception var6) {
               throw new RuntimeException(var6);
            }
         }

         if (proceed) {
            OUT.log(Level.INFO, "Going to update the DiffDO in DB, {0}", notifyObject.getXMLDiffDO());
            if (populator != null) {
               OUT.log(Level.INFO, "using the populator :: [{0}]", populator.getClass().getName());
               populator.update(notifyObject.getXMLDiffDO());
            } else {
               OUT.log(Level.INFO, "using DataAccess API to update.");
               DataAccess.update(notifyObject.getXMLDiffDO());
            }

            OUT.log(Level.INFO, "commitedDO :: {0}", notifyObject.getXMLDiffDO());
         }

         if (doXmlChangeListener != null) {
            try {
               doXmlChangeListener.postInvoke(fileToBeUpdated, notifyObject.getXMLDiffDO());
            } catch (Exception var5) {
               throw new RuntimeException(var5);
            }
         }
      } catch (DataAccessException var7) {
         OUT.log(Level.SEVERE, "error  while updating db with data  {0} \n of File {1} ", new Object[]{notifyObject.getXMLDiffDO(), fileToBeUpdated});
         throw var7;
      }
   }

   private static String getUVGColumnName(String tableName) throws Exception {
      TableDefinition td = MetaDataUtil.getTableDefinitionByName(tableName);

      for (String columnName : td.getColumnNames()) {
         ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
         if (cd.getUniqueValueGeneration() != null) {
            return columnName;
         }
      }

      return null;
   }

   private static void deleteUVHValues(DataObject xmlDiffDO, Long confFileID) throws Exception {
      HashMap deleteOperations = ((WritableDataObject)xmlDiffDO).getActionsFor("delete");
      OUT.log(Level.INFO, "deleteUVHValues(xmlDiffDO, confFileID) :: {0}", deleteOperations);
      if (deleteOperations != null) {
         DataObject uvhDO = DataAccess.constructDataObject();

         for (String tName : deleteOperations.keySet()) {
            OUT.log(Level.INFO, "Processing the delete Operations for the table :: {0}", tName);

            for (ActionInfo aInfo : (List)deleteOperations.get(tName)) {
               Row row = aInfo.getValue();
               String tableName = row.getTableName();
               if (!tableName.equals("UVHValues") && !tableName.endsWith("_C")) {
                  String columnName = getUVGColumnName(tableName);
                  if (columnName != null) {
                     Criteria criteria = new Criteria(new Column("UVHValues", "FILEID"), confFileID, 0);
                     criteria = criteria.and(new Criteria(Column.getColumn("UVHValues", "GENVALUES"), row.get(columnName), 0));
                     criteria = criteria.and(new Criteria(Column.getColumn("UVHValues", "TABLE_NAME"), tableName, 0));
                     criteria = criteria.and(new Criteria(Column.getColumn("UVHValues", "COLUMN_NAME"), columnName.toLowerCase(Locale.ENGLISH), 0, false));
                     OUT.log(Level.INFO, "UVH Delete criteria :: {0}", criteria);
                     DataObject dataObject = DataAccess.get("UVHValues", criteria);
                     if (!dataObject.isEmpty()) {
                        dataObject.deleteRows("UVHValues", (Criteria)null);
                        uvhDO.merge(dataObject);
                     }
                  }
               }
            }
         }

         OUT.log(Level.INFO, "Merging following UVHValues delete entries in DiffDO, {0}", uvhDO);
         xmlDiffDO.merge(uvhDO);
      }
   }

   static void removeXml(File existingFile, File backupFile, DOXMLChangeListener doXmlChangeListener) throws Exception {
      String serverHome = new File(server_home).getCanonicalPath();
      String fileToBeRemoved = existingFile.getCanonicalPath().substring(serverHome.length() + 1);
      fileToBeRemoved = fileToBeRemoved.replaceAll("\\\\", "/");
      init(fileToBeRemoved);
      Map patternValues = getPatternValues();
      File f = isIntallProgress && backupFile != null && backupFile.exists() ? backupFile : existingFile;
      DataObject data = Xml2DoConverter.transform(new URL(URLDecoder.decode(f.toURI().toURL().toExternalForm(), "UTF-8")), true, patternValues);
      DataObject newDO = (DataObject)data.clone();
      ((WritableDataObject)newDO).clearOperations();
      List tableNames = PersistenceUtil.sortTables(newDO.getTableNames());

      for (int i = tableNames.size() - 1; i >= 0; i--) {
         String tableName = (String)tableNames.get(i);
         Iterator iterator = data.getRows(tableName);

         while (iterator.hasNext()) {
            newDO.deleteRow((Row)iterator.next());
         }
      }

      Criteria confFileCri = new Criteria(new Column("ConfFile", "URL"), "*" + fileToBeRemoved, 2);
      DataObject confFileDO = DataAccess.get("ConfFile", confFileCri);
      if (!confFileDO.isEmpty()) {
         Row cfRow = confFileDO.getFirstRow("ConfFile");
         confFileDO.deleteRow(cfRow);
         newDO.merge(confFileDO);
         deleteUVHValues(newDO, (Long)cfRow.get("FILEID"));
      }

      OUT.log(Level.INFO, "Data to be removed :: {0} ", newDO);
      XmlChangeNotifyObject notifyObj = new DoXmlChangeNotifyObject();
      notifyObj.setExistingXMLDO(data);
      notifyObj.setLatestXMLDO(null);
      notifyObj.setXMLDiffDO(newDO);
      OUT.log(Level.INFO, "Table Level configuration Handler started for :: {0}", fileToBeUpdated);
      TableLevelConfigurationHandlerUtil.invokeHandlers(data);
      if (doXmlChangeListener != null) {
         boolean proceed = doXmlChangeListener.preInvoke(fileToBeRemoved, notifyObj);
         OUT.log(Level.INFO, "doXmlChangeListener preInvoke returns :: {0}", proceed);
         if (!proceed) {
            return;
         }
      }

      newDO = notifyObj.getXMLDiffDO();
      OUT.log(Level.INFO, "Going to update the DiffDO in DB, {0}", newDO);
      DataObject commitedDO = DataAccess.update(newDO);
      if (doXmlChangeListener != null) {
         doXmlChangeListener.postInvoke(fileToBeRemoved, commitedDO);
      }
   }
}
