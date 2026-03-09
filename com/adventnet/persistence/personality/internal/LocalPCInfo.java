package com.adventnet.persistence.personality.internal;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.ColumnDefinition;
import com.adventnet.db.persistence.metadata.DataDictionary;
import com.adventnet.db.persistence.metadata.ForeignKeyColumnDefinition;
import com.adventnet.db.persistence.metadata.ForeignKeyDefinition;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.PrimaryKeyDefinition;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.DeleteUtil;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.RowIterator;
import com.adventnet.persistence.SchemaBrowserUtil;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.template.TemplateUtil;
import com.adventnet.persistence.xml.Xml2DoConverter;
import java.net.URL;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class LocalPCInfo implements PCInfo {
   private static final String CLASS_NAME = LocalPCInfo.class.getName();
   private static final Logger LOGGER = Logger.getLogger(CLASS_NAME);
   HashMap<String, SelectQuery> personalityNameVsSQ = new HashMap<>();
   private HashMap<String, LocalPCInfo.DominantTableConfig> domTbNameVsObj = new HashMap<>();
   private HashMap<String, LocalPCInfo.PersonalityConfiguration> persNameVsObj = new HashMap<>();
   private HashMap<String, List<String>> consTbNameVsPersNames = new HashMap<>();
   private static List<String> persTbNames = new ArrayList<>();
   HashMap<String, LocalPCInfo.PersonalityConfiguration> cloned_persNameVsObj;
   HashMap<String, LocalPCInfo.DominantTableConfig> cloned_domTbNameVsObj;
   private HashMap<Long, String> tableIDVsTableName = new HashMap<>();
   private HashMap<Long, String> constraintIDVsConsName = new HashMap<>();

   @Override
   public Object clone() {
      try {
         LocalPCInfo newLocalPCInfo = (LocalPCInfo)super.clone();
         newLocalPCInfo.consTbNameVsPersNames = new HashMap<>(this.consTbNameVsPersNames);
         newLocalPCInfo.persNameVsObj = new HashMap<>(this.persNameVsObj);
         newLocalPCInfo.domTbNameVsObj = new HashMap<>(this.domTbNameVsObj);
         newLocalPCInfo.personalityNameVsSQ = new HashMap<>(this.personalityNameVsSQ);
         newLocalPCInfo.tableIDVsTableName = new HashMap<>(this.tableIDVsTableName);
         newLocalPCInfo.constraintIDVsConsName = new HashMap<>(this.constraintIDVsConsName);
         return newLocalPCInfo;
      } catch (CloneNotSupportedException var2) {
         throw new RuntimeException("Exception occurred while cloning the PCInfo :: " + this, var2);
      }
   }

   private void checkString(String val, String var) throws DataAccessException {
      this.checkString(val, var, null);
   }

   private void checkString(String val, String var, Object obj) throws DataAccessException {
      if (val == null || val.trim().equals("")) {
         throw new DataAccessException(var + " cannot be null/empty" + (obj != null ? " in the Object :: [" + obj + "]." : ""));
      }
   }

   private List<String> checkList(List<String> val, String var) throws DataAccessException {
      if (val != null && val.size() != 0) {
         Iterator<String> iterator = val.iterator();

         while (iterator.hasNext()) {
            String str = iterator.next();
            if (str == null || str.trim().equals("")) {
               iterator.remove();
            }
         }

         if (val.size() == 0) {
            throw new DataAccessException(var + " doesnot contain any valid values");
         } else {
            return val;
         }
      } else {
         throw new DataAccessException(var + " cannot be null/empty");
      }
   }

   @Override
   public List<String> getMandatoryConstituentTables(String personalityName) throws DataAccessException {
      this.checkString(personalityName, "Personality Name");
      List<String> retList = new ArrayList<>();
      this.addConstituentTablesIntoList(personalityName, retList, false);
      return Collections.unmodifiableList(retList);
   }

   @Override
   public Map<String, String> getFKsForConstituentTables(String personalityName) throws DataAccessException {
      Map<String, String> retMap = new HashMap<>();
      LocalPCInfo.PersonalityConfiguration pc = this.getPersConfig(personalityName, "getFKsForConstituentTables");

      for (LocalPCInfo.ConstituentTable c : pc.consTabs) {
         retMap.put(c.tableName, c.fkName);
      }

      return Collections.unmodifiableMap(retMap);
   }

   @Override
   public List<String> getAllPersonalities(String dominantTableName) throws DataAccessException {
      return Collections.unmodifiableList(this.consTbNameVsPersNames.get(dominantTableName));
   }

   private void addConstituentTablesIntoList(String personalityName, List<String> constituentTables, boolean allTables) throws DataAccessException {
      LocalPCInfo.PersonalityConfiguration pc = this.getPersConfig(personalityName, "addConstituentTablesIntoList");

      for (LocalPCInfo.ConstituentTable c : pc.consTabs) {
         if ((c.mandatory || allTables) && !constituentTables.contains(c.tableName)) {
            constituentTables.add(c.tableName);
         }
      }
   }

   @Override
   public List<String> getConstituentTables(String personalityName) throws DataAccessException {
      this.checkString(personalityName, "Personality Name");
      List<String> constituentTables = new ArrayList<>();
      this.addConstituentTablesIntoList(personalityName, constituentTables, true);
      return constituentTables;
   }

   @Override
   public List<String> getConstituentTables(List<String> personalityNames) throws DataAccessException {
      this.checkList(personalityNames, "Personality Names List");
      List<String> retList = new ArrayList<>();

      for (int i = 0; i < personalityNames.size(); i++) {
         this.addConstituentTablesIntoList(personalityNames.get(i), retList, true);
      }

      return retList;
   }

   @Override
   public List<String> getContainedPersonalities(String tableName) throws DataAccessException {
      this.checkString(tableName, "Table Name");
      List<String> personalities = this.consTbNameVsPersNames.get(tableName);
      if (personalities != null && !personalities.isEmpty()) {
         return personalities;
      } else {
         throw new DataAccessException("No Personality Defined for the Table : " + tableName);
      }
   }

   @Override
   public List<String> getPersonalities(List<String> tableNames) throws DataAccessException {
      this.checkList(tableNames, "Table Names List");
      tableNames.removeAll(Collections.singleton(null));
      List<String> personalities = new ArrayList<>();
      List<String> list = null;

      for (String tableName : tableNames) {
         List<String> persList = this.consTbNameVsPersNames.get(tableName);
         if (persList == null) {
            throw new DataAccessException("No such TableName :: [" + tableName + "] exists in any of the personality");
         }

         List<String> var9 = new ArrayList<>(persList);
         if (var9 != null) {
            var9.removeAll(personalities);

            for (String persName : var9) {
               if (tableNames.containsAll(this.getMandatoryConstituentTables(persName))) {
                  personalities.add(persName);
               }
            }
         }
      }

      if (personalities != null && !personalities.isEmpty()) {
         return personalities;
      } else {
         throw new DataAccessException("No Personality Configuration Defined for the given List of Tables");
      }
   }

   int compare(String personalityName, String refPersonalityName) throws DataAccessException {
      LOGGER.log(Level.FINER, "Entering :: compare {0} {1}", new Object[]{personalityName, refPersonalityName});
      List<String> constituentTables = this.getConstituentTables(personalityName);
      List<String> refConstituentTables = this.getConstituentTables(refPersonalityName);
      if (constituentTables.size() > refConstituentTables.size()) {
         if (constituentTables.containsAll(refConstituentTables)) {
            LOGGER.log(Level.FINER, "Exiting :: compare returns 1");
            return 1;
         }
      } else if (refConstituentTables.containsAll(constituentTables)) {
         LOGGER.log(Level.FINER, "Exiting :: compare returns 0");
         return 0;
      }

      LOGGER.log(Level.FINER, "Exiting :: compare returns -1");
      return -1;
   }

   @Override
   public List<String> getDominantPersonalities(List<String> tableNames) throws DataAccessException {
      LOGGER.log(Level.FINER, "Entering :: getDominantPersonalities", tableNames);
      List<String> personalities = this.getPersonalities(tableNames);
      LOGGER.log(Level.FINEST, " personalities : {0}", personalities);
      List<String> tobeRemoved = new ArrayList<>();

      for (int i = 0; i < personalities.size(); i++) {
         String personalityName = personalities.get(i);

         for (int j = i + 1; j < personalities.size(); j++) {
            String refPersonalityName = personalities.get(j);
            int result = this.compare(personalityName, refPersonalityName);
            if (result == 0) {
               tobeRemoved.add(personalities.get(i));
            } else if (result == 1) {
               tobeRemoved.add(personalities.get(j));
            }
         }
      }

      LOGGER.log(Level.FINEST, "tobeRemoved : {0}", tobeRemoved);
      personalities.removeAll(tobeRemoved);
      LOGGER.log(Level.FINER, "Exiting :: getDominantPersonalities", personalities);
      if (personalities != null && personalities.size() == 0) {
         throw new DataAccessException("No Dominant Personality for the given list of Tables.");
      } else {
         return personalities;
      }
   }

   @Override
   public String getDominantTableForPersonality(String personalityName) throws DataAccessException {
      this.checkString(personalityName, "Personality Name");
      LocalPCInfo.PersonalityConfiguration pc = this.getPersConfig(personalityName, "getDominantTableForPersonality");
      return pc.dc.domTbName;
   }

   @Override
   public DataObject initializePersonalityConfiguration(String moduleName, URL url) throws DataAccessException {
      DataObject persDO = DataAccess.constructDataObject();
      if (url != null) {
         try {
            persDO = Xml2DoConverter.transform(url);
         } catch (Exception var8) {
            throw new DataAccessException(var8);
         }
      } else {
         this.fillIDMap();
         Criteria cr = new Criteria(new Column("PersonalityConfiguration", "MODULENAME"), moduleName, 0);
         SelectQuery sq = QueryConstructor.get(persTbNames, cr);
         SortColumn sc = new SortColumn(Column.getColumn("ConstituentTable", "TABLEINDEX"), true);
         sq.addSortColumn(sc);
         persDO = DataAccess.get(sq);
         LOGGER.log(Level.FINE, "Fetched from DB :: [{0}]", persDO);
      }

      if (persDO.isEmpty()) {
         LOGGER.log(Level.INFO, "No personalities exists in DB");
      } else {
         try {
            this.addPersonalities(moduleName, persDO, true);
         } catch (Exception var7) {
            throw new DataAccessException(var7);
         }
      }

      return persDO;
   }

   private void cleanUp_PERSNAME_VS_OBJ(LocalPCInfo.PersonalityConfiguration pc, boolean deleteFromDB) throws DataAccessException {
      if (deleteFromDB) {
         Criteria delCriteria = new Criteria(Column.getColumn("PersonalityConfiguration", "PERSONALITYNAME"), pc.persName, 0, false);
         DataAccess.delete(delCriteria);
      }

      this.persNameVsObj.remove(pc.persName);
   }

   private void cleanUp_CONSTB_VS_PERSNAMES(LocalPCInfo.PersonalityConfiguration pc, boolean deleteFromDB) throws DataAccessException {
      Iterator<LocalPCInfo.ConstituentTable> iterator = pc.consTabs.iterator();

      while (iterator.hasNext()) {
         String cName = iterator.next().tableName;
         List<String> persNames = this.consTbNameVsPersNames.get(cName);
         persNames.remove(pc.persName);
         if (persNames.size() == 0) {
            this.consTbNameVsPersNames.remove(cName);
            if (pc.dc.isIndexed && deleteFromDB) {
               String pidxTbName = pc.dc.domTbName + "_PIDX";
               Criteria c = new Criteria(Column.getColumn(pidxTbName, "TABLE_NAME"), cName, 0);
               DeleteUtil.executeDelete(pidxTbName, c);
            }
         }
      }
   }

   private void cleanUp_DOMTB_VS_OBJ(LocalPCInfo.PersonalityConfiguration pc, boolean deleteFromDB) throws DataAccessException {
      List<String> pNames = this.consTbNameVsPersNames.get(pc.dc.domTbName);
      if (pNames == null || pNames != null && pNames.size() == 0) {
         if (deleteFromDB) {
            this.deleteDominantTableConfig(pc.dc.domTbName);
            if (pc.dc.isIndexed) {
               this.dropPIDXTable(pc.dc.domTbName + "_PIDX");
            }
         }

         this.domTbNameVsObj.remove(pc.dc.domTbName);
      }
   }

   @Override
   public boolean removePersonality(String personalityName) throws DataAccessException {
      return this.removePersonality(personalityName, true);
   }

   @Override
   public boolean removePersonality(String personalityName, boolean deleteFromDB) throws DataAccessException {
      LocalPCInfo.PersonalityConfiguration pc = this.getPersConfig(personalityName, "removePersonality ");
      if (pc != null) {
         this.cleanUp_PERSNAME_VS_OBJ(pc, deleteFromDB);
         this.cleanUp_CONSTB_VS_PERSNAMES(pc, deleteFromDB);
         this.cleanUp_DOMTB_VS_OBJ(pc, deleteFromDB);
         return true;
      } else {
         return false;
      }
   }

   @Override
   public void removePersonalityConfiguration(String moduleName) throws DataAccessException {
      this.removePersonalityConfiguration(moduleName, true);
   }

   @Override
   public void removePersonalityConfiguration(String moduleName, boolean deleteFromDB) throws DataAccessException {
      this.checkString(moduleName, "Module Name");
      List<String> persNames = this.getPersonalityNames(moduleName);
      if (persNames != null && persNames.size() > 0) {
         for (String persName : persNames) {
            this.removePersonality(persName, deleteFromDB);
         }
      }
   }

   @Override
   public String getDominantTable(String tableName) throws DataAccessException {
      List<String> persList = this.consTbNameVsPersNames.get(tableName);
      if (persList != null && persList.size() != 0) {
         String persName = persList.get(0);
         return persName == null ? null : this.persNameVsObj.get(persName).dc.domTbName;
      } else {
         return null;
      }
   }

   private Map<String, Boolean> update_NonIndexLimit(
      DataObject persDO, List<String> newPersNames, boolean isNotifiedByDeployment, Map<String, List<String>> consTbVsPersMap
   ) throws Exception {
      Map<String, Boolean> map = new HashMap<>();
      DataObject data = null;
      Row domTbRow = null;
      Iterator<Row> iterator = null;

      for (String domTbName : this.getDominantTableNames(newPersNames)) {
         LocalPCInfo.DominantTableConfig dc = this.cloned_domTbNameVsObj.get(domTbName);
         ArrayList<String> allConsTbNames = this.getAllConsTbNames(domTbName, consTbVsPersMap);
         if (dc.hasTemplateInstances) {
            dc.nonIdxLimit = 100000;
            LOGGER.warning(
               "Non index limit has been changed to 100000 for the dominant table [ "
                  + domTbName
                  + " ] , since Template-Instances has participated in personality."
            );
         }

         if (!dc.isIndexed && allConsTbNames.size() <= dc.nonIdxLimit) {
            map.put(dc.domTbName, Boolean.FALSE);
         } else {
            this.createIndexTable(dc.domTbName, persDO, isNotifiedByDeployment);
            map.put(dc.domTbName, Boolean.TRUE);
            DataObject var29 = new WritableDataObject();
            String pidxTbName = domTbName + "_PIDX";
            TableDefinition idxTabDefn = this.getTableDefinition(domTbName);
            List<String> domTbPkColNames = idxTabDefn.getPrimaryKey().getColumnList();
            List<String> distTbNamesInPIDXTb = getDistinctTableNamesFromPIDX(pidxTbName);
            ArrayList<String> consTbNames_TobePopulated = new ArrayList<>(allConsTbNames);
            consTbNames_TobePopulated.removeAll(distTbNamesInPIDXTb);

            for (String tbName : getTableNamesContainingSomeData(consTbNames_TobePopulated)) {
               for (String persName : consTbVsPersMap.get(tbName)) {
                  SelectQuery sq = this.getSelectQuery(tbName, persName, domTbName);
                  DataObject idxTbData = DataAccess.get(sq);
                  iterator = idxTbData.getRows(domTbName);

                  while (iterator.hasNext()) {
                     domTbRow = iterator.next();
                     Row pidxTbRow = new Row(pidxTbName);

                     for (int j = 0; j < domTbPkColNames.size(); j++) {
                        String columnName = domTbPkColNames.get(j);
                        pidxTbRow.set(columnName, domTbRow.get(columnName));
                     }

                     pidxTbRow.set("TABLE_NAME", tbName);
                     if (var29.getRow(pidxTbName, pidxTbRow) == null) {
                        var29.addRow(pidxTbRow);
                     }
                  }
               }
            }

            if (!var29.isEmpty()) {
               DataAccess.add(var29);
            }
         }
      }

      return map;
   }

   private static List<String> getTableNamesContainingSomeData(List<String> tbNames) throws DataAccessException {
      List<String> retList = new ArrayList<>();

      for (String tableName : new ArrayList<>(tbNames)) {
         SelectQuery selqry = new SelectQueryImpl(Table.getTable(tableName));
         selqry.addSelectColumn(Column.getColumn(null, "*"));
         selqry.setRange(new Range(0, 1));
         TableDefinition tabDef = null;

         try {
            tabDef = MetaDataUtil.getTableDefinitionByName(tableName);
         } catch (Exception var8) {
            throw new DataAccessException(var8);
         }

         selqry.addSortColumn(new SortColumn(new Column(tableName, tabDef.getPrimaryKey().getColumnList().get(0)), true));
         DataObject data = DataAccess.get(selqry);
         if (!data.isEmpty()) {
            retList.add(tableName);
         }
      }

      return retList;
   }

   private static List<String> getDistinctTableNamesFromPIDX(String pidxTbName) throws Exception {
      SelectQuery sq = new SelectQueryImpl(Table.getTable(pidxTbName));
      Column col = Column.getColumn(pidxTbName, "TABLE_NAME").distinct();
      col.setColumnAlias("DIST_TB_NAME");
      sq.addSelectColumn(col);
      Connection c = null;
      DataSet ds = null;
      List<String> unqTbs = new ArrayList<>();

      try {
         c = RelationalAPI.getInstance().getConnection();
         ds = RelationalAPI.getInstance().executeQuery(sq, c);

         while (ds.next()) {
            unqTbs.add(ds.getString(1));
         }

         LOGGER.log(Level.FINE, "unqTbs:: [{0}]", unqTbs);
      } finally {
         if (null != ds) {
            ds.close();
         }

         if (c != null) {
            try {
               c.close();
            } catch (Exception var12) {
               var12.printStackTrace();
            }
         }
      }

      return unqTbs;
   }

   private LocalPCInfo.ConstituentTable getConstituentTable(LocalPCInfo.PersonalityConfiguration pc, String tableName) {
      for (LocalPCInfo.ConstituentTable ct : pc.consTabs) {
         if (ct.tableName.equals(tableName)) {
            return ct;
         }
      }

      return null;
   }

   private SelectQuery getSelectQuery(String tableName, String persName, String domTbName) throws Exception {
      SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
      sq.addSelectColumn(Column.getColumn(domTbName, "*"));
      LocalPCInfo.PersonalityConfiguration pc = this.cloned_persNameVsObj.get(persName);
      LocalPCInfo.ConstituentTable ct = this.getConstituentTable(pc, tableName);
      if (!tableName.equals(domTbName)) {
         do {
            ForeignKeyDefinition fk = MetaDataUtil.getForeignKeyDefinitionByName(ct.fkName);
            sq.addJoin(
               new Join(
                  fk.getSlaveTableName(),
                  fk.getMasterTableName(),
                  fk.getFkColumns().toArray(new String[fk.getFkColumns().size()]),
                  fk.getFkRefColumns().toArray(new String[fk.getFkRefColumns().size()]),
                  2
               )
            );
            ct = this.getConstituentTable(pc, fk.getMasterTableName());
         } while (!ct.tableName.equals(domTbName));
      }

      return sq;
   }

   private void addDomConfig(DataObject persDO) throws DataAccessException {
      Row row = null;
      Iterator<Row> iterator = persDO.getRows("DominantTableConfig");

      while (iterator.hasNext()) {
         row = iterator.next();
         String domTbName = this.getTableName(row.get(1));
         LocalPCInfo.DominantTableConfig dc = this.domTbNameVsObj.get(domTbName);
         if (dc == null) {
            dc = new LocalPCInfo.DominantTableConfig();
            dc.domTbName = domTbName;
            dc.isIndexed = (Boolean)row.get(2);
            dc.nonIdxLimit = (Integer)row.get(3);
            this.cloned_domTbNameVsObj.put(domTbName, dc);
         } else if (this.cloned_domTbNameVsObj.get(domTbName) != null) {
            LOGGER.log(
               Level.WARNING,
               "Already a DominantTable Configuration with this tableName [{0}] exists, hence this configuration [{1}] is not considered.",
               new Object[]{domTbName, row}
            );
            ((RowIterator)iterator).removeIgnoreFK();
            ((WritableDataObject)persDO).removeActionsFor("delete");
         }
      }
   }

   private List<String> addPersConfig(DataObject persDO) throws DataAccessException {
      List<String> newPersNames = new ArrayList<>();
      Iterator<Row> iterator = persDO.getRows("PersonalityConfiguration");
      if (!iterator.hasNext()) {
         throw new DataAccessException("Row for PersonalityConfiguration does not exist");
      } else {
         while (iterator.hasNext()) {
            Row row = iterator.next();
            String newPersName = (String)row.get(2);
            this.checkString(newPersName, "New Personality Name", persDO);
            LocalPCInfo.PersonalityConfiguration pc = this.persNameVsObj.get(newPersName);
            if (pc != null) {
               throw new DataAccessException("Personality with this name [" + newPersName + "] is already exists");
            }

            if (persDO.getRow("ConstituentTable", row) == null) {
               throw new DataAccessException("No ConstituentTable rows defined for the personality :: [" + newPersName + "].");
            }

            pc = new LocalPCInfo.PersonalityConfiguration();
            this.cloned_persNameVsObj.put(newPersName, pc);
            pc.persName = newPersName;
            newPersNames.add(newPersName);
            pc.moduleName = (String)row.get(4);
            pc.persID = row.get(1);
            Object domTbID = row.get(3);
            if (domTbID == null) {
               throw new DataAccessException("PERSONALITYCONFIGURATION.DOMINANTTABLEID cannot be [null] in the row :: " + row);
            }

            String domTbName = this.getTableName(domTbID);
            LocalPCInfo.DominantTableConfig domTabConf = this.cloned_domTbNameVsObj.get(domTbName);
            if (null == domTabConf) {
               domTabConf = new LocalPCInfo.DominantTableConfig();
               domTabConf.domTbName = domTbName;
               this.cloned_domTbNameVsObj.put(domTbName, domTabConf);
            }

            pc.dc = this.cloned_domTbNameVsObj.get(domTbName);
            Row consRow = new Row("ConstituentTable");
            consRow.set(2, domTbID);
            consRow.set(1, pc.persID);
            consRow = persDO.getRow("ConstituentTable", consRow);
            if (consRow == null) {
               consRow = new Row("ConstituentTable");
               consRow.set(2, domTbID);
               consRow.set(1, pc.persID);
               consRow.set(4, Boolean.TRUE);
               consRow.set(3, new Integer(-1));
               persDO.addRow(consRow);
            }
         }

         return newPersNames;
      }
   }

   private Map<String, List<String>> addConsTables(DataObject persDO, List<String> newPersNames) throws DataAccessException, MetaDataException {
      Map<String, List<String>> map = new HashMap<>();
      Map<String, List<String>> persNamesVsTables = new HashMap<>();
      List<String> updateFKInPers = new ArrayList<>();
      Iterator<Row> iterator = persDO.getRows("ConstituentTable");

      while (iterator.hasNext()) {
         Row row = iterator.next();
         LocalPCInfo.ConstituentTable ct = new LocalPCInfo.ConstituentTable();
         ct.tableID = row.get(2);
         ct.mandatory = (Boolean)row.get(4);
         ct.pc = this.getPersConfig(row.get(1), newPersNames, persDO);
         ct.tableName = this.getTableName(ct.tableID);
         if (TemplateUtil.isTemplate(ct.tableName)) {
            ct.pc.dc.hasTemplateInstances = true;
            if (ct.pc.dc.isIndexed) {
               throw new DataAccessException("Template Table [ " + ct.tableName + " ] cannot participate in indexed-personality [ " + ct.pc.persName + " ]. ");
            }
         }

         ct.tableIndex = (Integer)row.get(3);
         List<String> addedTables = persNamesVsTables.get(ct.pc.persName);
         if (addedTables == null) {
            addedTables = new ArrayList<>();
            persNamesVsTables.put(ct.pc.persName, addedTables);
         }

         addedTables.add(ct.tableName);
         Object fkID = row.get(5);
         if (fkID != null) {
            ct.fkName = this.getConstraintName(fkID);
            if (PersistenceInitializer.onSAS()) {
               ForeignKeyDefinition fk = MetaDataUtil.getForeignKeyDefinitionByName(ct.fkName);
               if (fk.getSlaveTableName().equals(ct.tableName) && !addedTables.contains(fk.getMasterTableName())
                  || fk.getMasterTableName().equals(ct.tableName) && !addedTables.contains(fk.getSlaveTableName())) {
                  throw new IllegalArgumentException("Unrelated FKName [" + ct.fkName + "] specified in the persDO :: " + persDO);
               }
            }
         } else if (!ct.tableName.equals(ct.pc.dc.domTbName) && !updateFKInPers.contains(ct.pc.persName)) {
            updateFKInPers.add(ct.pc.persName);
         }

         ct.pc.consTabs.add(ct);
         List<String> persNames = map.get(ct.tableName);
         if (persNames == null) {
            persNames = this.consTbNameVsPersNames.get(ct.tableName);
            if (persNames == null) {
               persNames = new ArrayList<>();
            } else {
               persNames = new ArrayList<>(persNames);
            }

            map.put(ct.tableName, persNames);
         }

         persNames.add(ct.pc.persName);
      }

      if (updateFKInPers.size() > 0) {
         LOGGER.log(Level.WARNING, "updateFKInPers :: FKConstaints not specified in these personalities is {0}", updateFKInPers);
         this.updateFKConstraintId(updateFKInPers, persDO);
         LOGGER.log(Level.FINEST, "Finished updating FKConstraintIds of CONSTITUENTTABLE");
      }

      return map;
   }

   private void addPersonalities(String moduleName, DataObject persDO, boolean isNotifiedByDeployment) throws Exception {
      this.cloned_persNameVsObj = new HashMap<>(this.persNameVsObj);
      this.cloned_domTbNameVsObj = new HashMap<>(this.domTbNameVsObj);
      this.addDomConfig(persDO);
      List<String> newPersNames = this.addPersConfig(persDO);
      Map<String, List<String>> map = this.addConsTables(persDO, newPersNames);
      Map<String, Boolean> isIndexedMap = this.update_NonIndexLimit(persDO, newPersNames, isNotifiedByDeployment, map);
      if (!isNotifiedByDeployment) {
         DataAccess.update(persDO);
      }

      for (String tbName : map.keySet()) {
         this.consTbNameVsPersNames.put(tbName, map.get(tbName));
      }

      for (String domTbName : isIndexedMap.keySet()) {
         LocalPCInfo.DominantTableConfig dc = this.cloned_domTbNameVsObj.get(domTbName);
         if (!dc.isIndexed && isIndexedMap.get(domTbName)) {
            dc.isIndexed = true;
         }
      }

      this.domTbNameVsObj = this.cloned_domTbNameVsObj;
      this.persNameVsObj = this.cloned_persNameVsObj;
   }

   private LocalPCInfo.PersonalityConfiguration getPersConfig(Object persID, List<String> newPersNames, DataObject persDO) throws DataAccessException {
      for (String persName : newPersNames) {
         LocalPCInfo.PersonalityConfiguration pc = this.cloned_persNameVsObj.get(persName);
         if (pc.persID.equals(persID)) {
            return pc;
         }
      }

      throw new DataAccessException(
         "No PersonalityConfiguration found for this persID :: [" + persID + "] while adding this personalityConfigurationDO :: " + persDO
      );
   }

   @Override
   public void addPersonalities(String moduleName, DataObject persDO) throws DataAccessException {
      try {
         this.addPersonalities(moduleName, persDO, false);
      } catch (Exception var4) {
         throw new DataAccessException(var4);
      }
   }

   private static ForeignKeyDefinition getSuitableFK(List<String> processedTables, String tableName) throws DataAccessException {
      ForeignKeyDefinition fkDefn = null;
      fkDefn = QueryConstructor.getSuitableFK(processedTables, tableName, true);
      if (fkDefn == null) {
         fkDefn = QueryConstructor.getSuitableFK(processedTables, tableName, false);
      }

      if (fkDefn == null) {
         throw new DataAccessException("No Suitable FK found between the tables :: " + processedTables + " and the table :: [" + tableName + "]");
      } else {
         return fkDefn;
      }
   }

   private void updateFKConstraintId(List<String> persNames, DataObject persDO) throws DataAccessException {
      for (String persName : persNames) {
         LocalPCInfo.PersonalityConfiguration pc = this.cloned_persNameVsObj.get(persName);
         List<String> consTbNames = new ArrayList<>();
         consTbNames.add(pc.dc.domTbName);

         for (int index = 1; index < pc.consTabs.size(); index++) {
            LocalPCInfo.ConstituentTable ct = pc.consTabs.get(index);
            if (ct.fkName == null) {
               LOGGER.log(
                  Level.WARNING,
                  "updateFKConstraintId :: FKConstraint not-properly/wrongly specified in the :: [{0}]  of the :: [{1}]",
                  new Object[]{ct, persName}
               );
               ForeignKeyDefinition fkDef = getSuitableFK(consTbNames, ct.tableName);
               ct.fkName = fkDef.getName();
               Row consRow = new Row("ConstituentTable");
               consRow.set(2, ct.tableID);
               consRow.set(1, ct.pc.persID);
               consRow = persDO.getRow("ConstituentTable", consRow);
               consRow.set(5, fkDef.getID());
            }

            consTbNames.add(ct.tableName);
         }
      }
   }

   @Override
   public List<String> getPersonalityNames(String moduleName) throws DataAccessException {
      List<String> persNames = new ArrayList<>();

      for (LocalPCInfo.PersonalityConfiguration pc : this.persNameVsObj.values()) {
         if (pc.moduleName.equals(moduleName)) {
            persNames.add(pc.persName);
         }
      }

      return persNames;
   }

   @Override
   public boolean isIndexed(String domTableName) throws DataAccessException {
      this.checkString(domTableName, "Table Name");
      List<String> list = this.consTbNameVsPersNames.get(domTableName);
      if (list != null && list.size() != 0) {
         LocalPCInfo.DominantTableConfig dc = this.domTbNameVsObj.get(domTableName);
         if (dc == null) {
            throw new DataAccessException("Table :: [" + domTableName + "] is not defined as DominantTableConfig");
         } else {
            return dc.isIndexed;
         }
      } else {
         throw new DataAccessException("No such TableName :: [" + domTableName + "] exists in any personality.");
      }
   }

   private boolean createIndexTable(String dominantTable, DataObject persDO, boolean isNotifiedByDeployment) throws DataAccessException {
      LOGGER.log(Level.FINE, "createIndexTable :: {0}", dominantTable);
      TableDefinition td = this.getTableDefinition(dominantTable);
      if (td == null) {
         throw new DataAccessException("Unknown table " + dominantTable + " is defined as dominant table");
      } else {
         String idxTableName = dominantTable + "_PIDX";
         if (dominantTable.length() > 21) {
            LOGGER.log(
               Level.WARNING,
               "The TableName {0} has {1} characters. A Name for a dominant Table cannot be more than 21 characters.",
               new Object[]{dominantTable, new Integer(dominantTable.length())}
            );
         }

         TableDefinition itd = this.getTableDefinition(idxTableName);
         if (itd != null) {
            LOGGER.log(Level.FINER, "Index table name {0} already exists. Ignoring further processing!", idxTableName);
            return false;
         } else {
            List<String> pkColumns = td.getPrimaryKey().getColumnList();
            TableDefinition idxTD = new TableDefinition(false);
            idxTD.setTableName(idxTableName);
            ForeignKeyDefinition fkDef = new ForeignKeyDefinition();
            fkDef.setName(idxTableName + "_FK");
            fkDef.setSlaveTableName(idxTableName);
            fkDef.setMasterTableName(dominantTable);
            fkDef.setConstraints(1);
            fkDef.setBidirectional(false);
            idxTD.addForeignKey(fkDef);
            int size = pkColumns.size();

            for (int i = 0; i < size; i++) {
               String columnName = pkColumns.get(i);
               ColumnDefinition cd = td.getColumnDefinitionByName(columnName);
               ColumnDefinition idxCD = cloneCD(cd);
               idxCD.setTableName(idxTableName);
               ForeignKeyColumnDefinition fkcd = new ForeignKeyColumnDefinition();
               fkcd.setLocalColumnDefinition(idxCD);
               fkcd.setReferencedColumnDefinition(cd);
               fkDef.addForeignKeyColumns(fkcd);
               idxTD.addColumnDefinition(idxCD);
            }

            ColumnDefinition tableNameColumn = new ColumnDefinition();
            tableNameColumn.setTableName(idxTableName);
            tableNameColumn.setColumnName("TABLE_NAME");
            tableNameColumn.setDataType("CHAR");
            tableNameColumn.setMaxLength(40);
            tableNameColumn.setNullable(false);
            tableNameColumn.setKey(true);
            idxTD.addColumnDefinition(tableNameColumn);
            List<ColumnDefinition> colDefns = idxTD.getColumnList();
            PrimaryKeyDefinition pkDef = new PrimaryKeyDefinition();
            pkDef.setName(idxTableName + "_PK");
            pkDef.setTableName(idxTableName);

            for (ColumnDefinition cd : colDefns) {
               pkDef.addColumnName(cd.getColumnName());
            }

            idxTD.setPrimaryKey(pkDef);
            String dominantTableModuleName = null;

            try {
               dominantTableModuleName = MetaDataUtil.getModuleNameOfTable(dominantTable);
            } catch (MetaDataException var30) {
               LOGGER.log(Level.FINER, "Exception occured while adding the table definition for personality indexing", (Throwable)var30);
               throw new DataAccessException(var30);
            }

            LOGGER.log(Level.FINE, "Going to create the PIDX table name for the module :: [{0}]", dominantTableModuleName);
            if (isNotifiedByDeployment) {
               Connection conn = null;

               try {
                  if (PersistenceInitializer.onSAS()) {
                     Row tableRow = new Row("TableDetails");
                     tableRow.set(3, idxTD.getTableName());
                     persDO.addRow(tableRow);
                     MetaDataUtil.addTableDefinition(dominantTableModuleName, idxTD);
                     List tableList = RelationalAPI.getInstance().getTables();
                     if (!tableList.contains(idxTD.getTableName()) && !tableList.contains(idxTD.getTableName().toLowerCase(Locale.ENGLISH))) {
                        RelationalAPI.getInstance().createTable(idxTD, new ArrayList());
                        LOGGER.log(Level.FINE, "Created the PIDX table successfully :: [{0}]", idxTD);
                     }
                  } else {
                     conn = RelationalAPI.getInstance().getConnection();
                     boolean isTablePresentInDB = RelationalAPI.getInstance().getDBAdapter().isTablePresentInDB(conn, null, idxTableName);
                     boolean isTablePresentInCache = MetaDataUtil.getTableDefinitionByName(idxTableName) != null;
                     LOGGER.log(
                        Level.INFO, "isTablePresentInDB :: [{0}], isTablePresentInCache :: [{1}]", new Object[]{isTablePresentInDB, isTablePresentInCache}
                     );
                     if (!isTablePresentInDB && !isTablePresentInCache) {
                        DataAccess.createTable(dominantTableModuleName, idxTD);
                        LOGGER.log(Level.FINE, "Created the PIDX table successfully :: [{0}]", idxTD);
                     } else if (isTablePresentInDB && !isTablePresentInCache) {
                        DataObject dobj = DataAccess.get("TableDetails", new Criteria(new Column("TableDetails", "TABLE_NAME"), idxTableName, 0));
                        if (dobj.isEmpty()) {
                           DataObject idxDO = new WritableDataObject();
                           SchemaBrowserUtil.addTableDefinitionInDO(dominantTableModuleName, idxTD, idxDO);
                           DataAccess.add(idxDO);
                        }

                        MetaDataUtil.addTableDefinition(dominantTableModuleName, idxTD);
                     } else if (!isTablePresentInDB && isTablePresentInCache) {
                        throw new RuntimeException();
                     }
                  }
               } catch (Exception var31) {
                  throw new DataAccessException(var31.getMessage(), var31);
               } finally {
                  if (conn != null) {
                     try {
                        conn.close();
                     } catch (SQLException var28) {
                        throw new DataAccessException(var28);
                     }
                  }
               }
            } else {
               try {
                  DataAccess.createTable(dominantTableModuleName, idxTD);
                  Row domTbRow = new Row("DominantTableConfig");
                  domTbRow.set(1, td.getTableID());
                  if (persDO.getRow("DominantTableConfig", domTbRow) == null) {
                     DataObject data = DataAccess.get("DominantTableConfig", domTbRow);
                     domTbRow = data.getRow("DominantTableConfig");
                     domTbRow.set(2, Boolean.TRUE);
                     data.updateRow(domTbRow);
                     DataAccess.update(data);
                  } else {
                     domTbRow = persDO.getRow("DominantTableConfig", domTbRow);
                     domTbRow.set(2, Boolean.TRUE);
                     persDO.updateRow(domTbRow);
                  }
               } catch (SQLException var29) {
                  throw new DataAccessException(var29);
               }
            }

            LOGGER.exiting(CLASS_NAME, "createIndexTable");
            return true;
         }
      }
   }

   public static ColumnDefinition cloneCD(ColumnDefinition cd) throws DataAccessException {
      try {
         ColumnDefinition newCD = new ColumnDefinition();
         newCD.setTableName(cd.getTableName());
         newCD.setColumnName(cd.getColumnName());
         newCD.setDataType(cd.getDataType());
         newCD.setMaxLength(cd.getMaxLength());
         newCD.setDefaultValue(cd.getDefaultValue());
         newCD.setAllowedValues(cd.getAllowedValues());
         newCD.setNullable(cd.isNullable());
         newCD.setConstraints(cd.getConstraints());
         newCD.setUnique(false);
         newCD.setKey(cd.isKey());
         return newCD;
      } catch (MetaDataException var2) {
         LOGGER.log(Level.FINER, "Exception occured while cloning ColumnDefinition to form TableDefinition of index table", (Throwable)var2);
         throw new DataAccessException(var2);
      }
   }

   @Override
   public LinkedHashMap getSelectQueryTemplates(String moduleName) throws DataAccessException {
      LOGGER.log(Level.FINEST, " moduleName : {0}", moduleName);
      this.checkString(moduleName, "Module Name");

      DataDictionary dd;
      try {
         dd = MetaDataUtil.getDataDictionary(moduleName);
      } catch (MetaDataException var20) {
         throw new DataAccessException(var20);
      }

      List<TableDefinition> tableDefs = dd.getTableDefinitions();
      int noOfTableDefs = tableDefs.size();
      List<String> tableNames = new ArrayList<>();
      List<String> personalities = new ArrayList<>();
      List<String> domTables = new ArrayList<>();

      for (int i = 0; i < noOfTableDefs; i++) {
         TableDefinition td = tableDefs.get(i);
         String tableName = td.getTableName();
         tableNames.add(tableName);
         List<String> containedPersonalities = this.getContainedPersonalities(tableName);
         int noOfContainedPers = containedPersonalities.size();

         for (int j = 0; j < noOfContainedPers; j++) {
            String personalityName = containedPersonalities.get(j);
            if (!personalities.contains(personalityName)) {
               personalities.add(personalityName);
               String domTable = this.getDominantTableForPersonality(personalityName);
               if (!domTables.contains(domTables)) {
                  List<String> personalitiesOfDomTable = this.getContainedPersonalities(domTable);
                  int noOfPersOfDomTable = personalitiesOfDomTable.size();

                  for (int k = 0; k < noOfPersOfDomTable; k++) {
                     String personalityOfDomTable = personalitiesOfDomTable.get(k);
                     if (!personalities.contains(personalityOfDomTable)) {
                        personalities.add(personalityOfDomTable);
                     }
                  }
               }
            }
         }
      }

      LOGGER.log(Level.FINEST, " tableNames : {0}", tableNames);
      LOGGER.log(Level.FINEST, " personalities : {0}", personalities);
      int noOfPers = personalities.size();
      LinkedHashMap selectQueryTemplates = new LinkedHashMap();
      Criteria nullCriteria = null;
      if (noOfPers > 0) {
         for (int i = 0; i < noOfPers; i++) {
            String pers = personalities.get(i);
            SelectQuery sqForPers = QueryConstructor.getForPersonality(pers, nullCriteria);
            selectQueryTemplates.put("[Personality] " + pers, sqForPers);
         }
      }

      int noOfTables = tableNames.size();

      for (int i = 0; i < noOfTables; i++) {
         String tableName = tableNames.get(i);
         SelectQuery sqForTable = new SelectQueryImpl(Table.getTable(tableName));
         Column col = Column.getColumn(tableName, "*");
         sqForTable.addSelectColumn(col);
         selectQueryTemplates.put("[Table] " + tableName, sqForTable);
      }

      LOGGER.log(Level.FINEST, " selectQueryTemplates : {0}", selectQueryTemplates);
      return selectQueryTemplates;
   }

   @Override
   public boolean isFKPartOfPersonality(String foreignKeyName) throws DataAccessException {
      this.checkString(foreignKeyName, "ForeignKeyName");
      ForeignKeyDefinition fkd = null;

      try {
         fkd = MetaDataUtil.getForeignKeyDefinitionByName(foreignKeyName);
         if (fkd == null) {
            return false;
         } else {
            String tableName = fkd.getSlaveTableName();
            List<String> persNames = this.consTbNameVsPersNames.get(tableName);
            if (persNames != null) {
               for (String persName : persNames) {
                  for (LocalPCInfo.ConstituentTable c : this.persNameVsObj.get(persName).consTabs) {
                     if (foreignKeyName.equals(c.fkName)) {
                        return true;
                     }
                  }
               }
            }

            return false;
         }
      } catch (MetaDataException var9) {
         throw new DataAccessException(var9);
      }
   }

   @Override
   public boolean isPartOfPersonality(String tableName) throws DataAccessException {
      List<String> persNames = this.consTbNameVsPersNames.get(tableName);
      return persNames != null && persNames.size() > 0;
   }

   @Override
   public boolean isPartOfIndexedPersonality(String tableName) throws DataAccessException {
      if (this.isPartOfPersonality(tableName)) {
         String dominantTableName = this.getDominantTable(tableName);
         if (dominantTableName != null) {
            LocalPCInfo.DominantTableConfig dc = this.domTbNameVsObj.get(dominantTableName);
            return dc.isIndexed;
         }
      }

      return false;
   }

   @Override
   public SelectQuery getSelectQuery(String personalityName) throws DataAccessException {
      return this.personalityNameVsSQ.get(personalityName);
   }

   private LocalPCInfo.PersonalityConfiguration getPersConfig(String personalityName, String methodName) throws DataAccessException {
      LocalPCInfo.PersonalityConfiguration pc = this.persNameVsObj.get(personalityName);
      if (pc == null) {
         throw new DataAccessException(methodName + " :: No Such Personality Exists : " + personalityName);
      } else {
         return pc;
      }
   }

   private List<String> getDominantTableNames(List<String> persNames) {
      List<String> domTbNames = new ArrayList<>();

      for (String persName : persNames) {
         LocalPCInfo.PersonalityConfiguration pc = this.cloned_persNameVsObj.get(persName);
         if (!domTbNames.contains(pc.dc.domTbName)) {
            domTbNames.add(pc.dc.domTbName);
         }
      }

      return domTbNames;
   }

   private ArrayList<String> getAllConsTbNames(String domTbName, Map<String, List<String>> map) {
      ArrayList<String> allConsTbNames = new ArrayList<>();

      for (String persName : map.get(domTbName)) {
         for (LocalPCInfo.ConstituentTable ct : this.cloned_persNameVsObj.get(persName).consTabs) {
            if (!allConsTbNames.contains(ct.tableName)) {
               allConsTbNames.add(ct.tableName);
            }
         }
      }

      return allConsTbNames;
   }

   private void deleteDominantTableConfig(String domTbName) throws DataAccessException {
      Long tableID = this.getTableDefinition(domTbName).getTableID();
      Criteria c = new Criteria(Column.getColumn("DominantTableConfig", "DOMINANTTABLEID"), tableID, 0);
      DataAccess.delete("DominantTableConfig", c);
   }

   private void dropPIDXTable(String pidxTableName) throws DataAccessException {
      if (!DataAccess.get("TableDetails", new Criteria(Column.getColumn("TableDetails", "TABLE_NAME"), pidxTableName, 0)).isEmpty()) {
         try {
            DataAccess.dropTable(pidxTableName);
         } catch (SQLException var4) {
            throw new DataAccessException("Exception occurred while dropping the PIDX table [" + pidxTableName + "]", var4);
         }
      } else {
         try {
            RelationalAPI.getInstance().dropTable(pidxTableName, true, new ArrayList());
         } catch (SQLException var3) {
            throw new DataAccessException("Exception occurred while dropping the PIDX table [" + pidxTableName + "]", var3);
         }
      }
   }

   private TableDefinition getTableDefinition(String tableName) throws DataAccessException {
      try {
         return MetaDataUtil.getTableDefinitionByName(tableName);
      } catch (Exception var3) {
         throw new DataAccessException("Exception occurred while getting tableDefinition for :: [" + tableName + "]", var3);
      }
   }

   @Override
   public String toString() {
      StringBuilder sb = new StringBuilder();
      sb.append("\n\n\nLocalPCInfo :: ");
      sb.append("\ndomTbNameVsObj :: ");
      sb.append(this.domTbNameVsObj);
      sb.append("\n\npersNameVsObj :: ");
      sb.append(this.persNameVsObj);
      sb.append("\n\nconsTbNameVsPersNames :: ");
      sb.append(this.consTbNameVsPersNames);
      sb.append("\n\n\n");
      return sb.toString();
   }

   private void fillIDMap() throws DataAccessException {
      DataObject data = DataAccess.get("TableDetails", (Criteria)null);
      Iterator<Row> iterator = data.getRows("TableDetails");

      while (iterator.hasNext()) {
         Row row = iterator.next();
         this.tableIDVsTableName.put(Long.parseLong(row.get(1).toString().trim()), row.get(3).toString());
      }

      data = DataAccess.get("ConstraintDefinition", (Criteria)null);
      iterator = data.getRows("ConstraintDefinition");

      while (iterator.hasNext()) {
         Row row = iterator.next();
         this.constraintIDVsConsName.put(Long.parseLong(row.get(1).toString().trim()), row.get(2).toString());
      }
   }

   private String getTableName(Object o) {
      if (o == null) {
         return null;
      } else if (o instanceof String) {
         return (String)o;
      } else if (o instanceof Long) {
         Long tid = (Long)o;
         String retName = this.tableIDVsTableName.get(tid);
         if (retName == null) {
            try {
               DataObject tDO = DataAccess.get("TableDetails", new Criteria(Column.getColumn("TableDetails", "TABLE_ID"), tid, 0));
               Row r = tDO.getRow("TableDetails");
               if (r == null) {
                  throw new IllegalArgumentException("No table name present for the table id :: [" + tid + "]");
               }

               retName = (String)r.get(3);
               this.tableIDVsTableName.put(tid, retName);
            } catch (DataAccessException var6) {
               throw new IllegalArgumentException("Exception occurred while fetching tableName for the tableid :: [" + tid + "]", var6);
            }
         }

         return retName;
      } else {
         throw new IllegalArgumentException("Unknown type of object " + o + " received for this method getTableName()");
      }
   }

   private String getConstraintName(Object o) {
      if (o == null) {
         return null;
      } else if (o instanceof String) {
         return (String)o;
      } else if (o instanceof Long) {
         Long cid = (Long)o;
         String retName = this.constraintIDVsConsName.get(cid);
         if (retName == null) {
            try {
               DataObject cDO = DataAccess.get("ConstraintDefinition", new Criteria(Column.getColumn("ConstraintDefinition", "CONSTRAINT_ID"), cid, 0));
               Row r = cDO.getRow("ConstraintDefinition");
               if (r == null) {
                  throw new IllegalArgumentException("No constraint name present for the constraint id :: [" + cid + "]");
               }

               retName = (String)r.get(2);
               this.constraintIDVsConsName.put(cid, retName);
            } catch (DataAccessException var6) {
               throw new IllegalArgumentException("Exception occurred while fetching constraintName for the constraintid :: [" + cid + "]", var6);
            }
         }

         return retName;
      } else {
         throw new IllegalArgumentException("Unknown type of object " + o + " received for this method getConstraintName()");
      }
   }

   static {
      persTbNames.add("DominantTableConfig");
      persTbNames.add("PersonalityConfiguration");
      persTbNames.add("ConstituentTable");
   }

   class ConstituentTable {
      Object tableID = null;
      String tableName = null;
      int tableIndex = -1;
      boolean mandatory = true;
      String fkName = null;
      LocalPCInfo.PersonalityConfiguration pc = null;

      @Override
      public String toString() {
         StringBuilder sb = new StringBuilder("<ConstituentTable TABLE_ID=\"");
         sb.append(this.tableID);
         sb.append("\" TABLE_NAME=\"");
         sb.append(this.tableName);
         sb.append("\" TABLE_INDEX=\"");
         sb.append(this.tableIndex);
         sb.append("\" MANDATORY=\"");
         sb.append(this.mandatory);
         sb.append("\" FKNAME=\"");
         sb.append(this.fkName);
         sb.append("\"/>, ");
         return sb.toString();
      }
   }

   class DominantTableConfig implements Cloneable {
      String domTbName = null;
      int nonIdxLimit = 10;
      boolean isIndexed = false;
      boolean hasTemplateInstances = false;

      @Override
      public String toString() {
         StringBuilder sb = new StringBuilder("<DominantTableConfig DOMINANT_TABLE_NAME=\"");
         sb.append(this.domTbName);
         sb.append("\" IS_INDEXED=\"");
         sb.append(this.isIndexed);
         sb.append("\" NON_INDEX_LIMIT=\"");
         sb.append(this.nonIdxLimit);
         sb.append("\" HAS_TEMPLATE_INSTANCES=\"");
         sb.append(this.hasTemplateInstances);
         sb.append("/>\n");
         return sb.toString();
      }
   }

   class PersonalityConfiguration {
      Object persID = null;
      String persName = null;
      String moduleName = null;
      LocalPCInfo.DominantTableConfig dc = null;
      ArrayList<LocalPCInfo.ConstituentTable> consTabs = new ArrayList<>();

      @Override
      public String toString() {
         StringBuilder sb = new StringBuilder("<PersonalityConfiguration PERSONALITY_NAME=\"");
         sb.append(this.persName);
         sb.append("\" MODULE_NAME=\"");
         sb.append(this.moduleName);
         sb.append("\" CONSTITUENT_TABLES=");
         sb.append(this.consTabs);
         sb.append("\"/>\n");
         return sb.toString();
      }
   }
}
