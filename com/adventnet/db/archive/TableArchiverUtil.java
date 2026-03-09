package com.adventnet.db.archive;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.internal.AppResources;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TableArchiverUtil {
   private static final Logger LOGGER = Logger.getLogger(TableArchiverUtil.class.getName());
   private static Map<Long, ArchivePolicyInfo> policyIdVsInfo = null;
   private static String policiesinProps = new String();
   private static boolean isArchiveBackupEnabled = false;
   private static boolean isArchiveRotationEnabled = false;
   private static boolean isArchiveEnabled = false;
   private static String server_home = AppResources.SERVER_HOME;

   public static void addArchivePolicy(List<Row> rowsList) throws Exception {
      addArchivePolicy(rowsList, true);
   }

   public static boolean isArchiveEnabled() {
      return isArchiveEnabled;
   }

   private static void addArchivePolicy(List<Row> rowsList, boolean reinitialize) throws Exception {
      DataObject dobj = new WritableDataObject();

      for (Row row : rowsList) {
         validateArchiveEnabledTables((String)row.get("TABLENAME"));
         dobj.addRow(row);
      }

      DataAccess.add(dobj);
      if (reinitialize) {
         reinitialiseArchive();
      }
   }

   public static int startArchive(Long archivePolicyID) throws Exception {
      ArchivePolicyInfo policyRow = getPolicy(archivePolicyID);
      return RelationalAPI.getInstance().getArchiveAdapter().startArchive(policyRow);
   }

   public static void reinitialiseArchive() throws Exception {
      initialiseArchive();
   }

   private static void initialiseArchive() throws Exception {
      if (policyIdVsInfo != null) {
         LOGGER.log(Level.INFO, "Re-initialising Archive Policy Details....");
      }

      policyIdVsInfo = new HashMap<>();
      Properties prop = null;
      InputStream input = null;
      ArchivePolicyInfo policyInfo = null;

      try {
         if (new File(server_home + File.separator + "conf" + File.separator + "archivepolicy.properties").exists()) {
            input = new FileInputStream(new File(server_home + File.separator + "conf" + File.separator + "archivepolicy.properties"));
            prop = new Properties();
            prop.load(input);
         }

         loadFromTable(policyInfo, prop);
         loadFromProps(policyInfo, prop);
         if (policyIdVsInfo != null && !policyIdVsInfo.isEmpty()) {
            isArchiveEnabled = true;
         }
      } catch (Exception var7) {
         LOGGER.log(Level.INFO, "Error in initialising Archive Policy Details....");
         var7.printStackTrace();
         throw var7;
      } finally {
         if (input != null) {
            input.close();
         }
      }
   }

   private static void loadFromTable(ArchivePolicyInfo policyInfo, Properties prop) throws Exception {
      try {
         DataObject archPolicy = DataAccess.get("ArchivePolicy", (Criteria)null);
         Iterator itr = archPolicy.getRows("ArchivePolicy");

         while (itr.hasNext()) {
            Row r = (Row)itr.next();
            policyInfo = new ArchivePolicyInfo();
            policyInfo.setArchivePolicyID((Long)r.get(1));
            policyInfo.setArchivePolicyName((String)r.get(2));
            validateArchiveEnabledTables((String)r.get(3));
            policyInfo.setTableName((String)r.get(3));
            policyInfo.setCriteria((String)r.get(4));
            policyInfo.setThreshold((Long)r.get(5));
            policyInfo.setArchiveMode((String)r.get(6));
            policyInfo.setDataSourceID((Long)r.get(7));
            setCommonArchiveProps(policyInfo, prop);
            policyIdVsInfo.put(policyInfo.getArchivePolicyID(), policyInfo);
         }
      } catch (Exception var5) {
         throw var5;
      }
   }

   private static void loadFromProps(ArchivePolicyInfo policyInfo, Properties prop) throws Exception {
      try {
         if (prop != null) {
            isArchiveBackupEnabled = Boolean.valueOf(prop.getProperty("archive_backup", "false"));
            isArchiveRotationEnabled = Boolean.valueOf(prop.getProperty("archive_rotation", "false"));
            if ((policiesinProps = prop.getProperty("policies")) != null) {
               String[] policies_names = policiesinProps.split(",");
               List<Row> rowList = new ArrayList<>();

               for (String name : policies_names) {
                  policyInfo = new ArchivePolicyInfo();
                  String policyid = prop.getProperty(name + ".archive_policy_id");
                  if (policyid == null || policyid.length() < 1) {
                     throw new Exception("Policy ID cannot be null");
                  }

                  policyInfo.setArchivePolicyID(Long.parseLong(policyid));
                  policyInfo.setArchivePolicyName(name);
                  String tableName = prop.getProperty(name + ".tablename");
                  if (tableName == null || tableName.length() < 1) {
                     throw new Exception("Table Name in policy definition cannot be null");
                  }

                  validateArchiveEnabledTables(tableName);
                  policyInfo.setTableName(tableName);
                  String mode = prop.getProperty(name + ".mode", "PULL");
                  policyInfo.setArchiveMode(mode);
                  String criteria = prop.getProperty(name + ".criteria_string", "");
                  if ((criteria == null || criteria.length() < 0) && mode.equals("PUSH")) {
                     throw new Exception("Criteria in policy definition cannot be null for PUSH OPERATION");
                  }

                  policyInfo.setCriteria(criteria);
                  String handler = prop.getProperty(name + ".notification_handler");
                  if (handler != null) {
                     Class c = TableArchiverUtil.class.getClassLoader().loadClass(handler);
                     policyInfo.setNotificationHandler((ArchiveNotificationHandler)c.newInstance());
                  }

                  String threshold = prop.getProperty(name + ".threshold");
                  if (threshold != null && threshold.length() > 0) {
                     policyInfo.setThreshold(Long.parseLong(threshold));
                  }

                  String dataSrcID = prop.getProperty(name + ".datasource_id", null);
                  policyInfo.setDataSourceID(dataSrcID != null && dataSrcID.length() > 0 ? Long.parseLong(dataSrcID) : null);
                  setCommonArchiveProps(policyInfo, prop);
                  if (policyIdVsInfo.get(policyInfo.getArchivePolicyID()) == null) {
                     Row nRow = new Row("ArchivePolicy");
                     nRow.set("ARCHIVE_POLICY_ID", policyInfo.getArchivePolicyID());
                     nRow.set("ARCHIVE_POLICY_NAME", policyInfo.getArchivePolicyName());
                     nRow.set("TABLENAME", policyInfo.getTableName());
                     nRow.set("CRITERIA_STRING", policyInfo.getCriteriaString());
                     nRow.set("THRESHOLD", policyInfo.getThreshold());
                     nRow.set("MODE", policyInfo.getArchiveMode());
                     nRow.set("DATASOURCE_ID", policyInfo.getDataSourceID());
                     rowList.add(nRow);
                  }

                  policyIdVsInfo.put(policyInfo.getArchivePolicyID(), policyInfo);
               }

               if (!rowList.isEmpty()) {
                  addArchivePolicy(rowList, false);
               }
            }
         }
      } catch (Exception var16) {
         throw var16;
      }
   }

   public static ArchivePolicyInfo getPolicy(Long archivePolicyID) throws DataAccessException {
      try {
         ArchivePolicyInfo archivePolicy = policyIdVsInfo.get(archivePolicyID);
         if (archivePolicy == null) {
            throw new DataAccessException("Archive Not Started...policy id {" + archivePolicyID + "} specified is invalid");
         } else {
            return archivePolicy;
         }
      } catch (DataAccessException var2) {
         var2.printStackTrace();
         throw var2;
      }
   }

   private static void setCommonArchiveProps(ArchivePolicyInfo archivePolicy, Properties prop) throws Exception {
      try {
         if (prop != null) {
            archivePolicy.setBackupEnabled(Boolean.parseBoolean(prop.getProperty(archivePolicy.getArchivePolicyName() + ".backup", "true")));
            if (prop.getProperty(archivePolicy.getArchivePolicyName() + ".archive_pattern") != null) {
               archivePolicy.setArchivePattern(prop.getProperty(archivePolicy.getArchivePolicyName() + ".archive_pattern"));
            }

            if (prop.getProperty(archivePolicy.getArchivePolicyName() + ".notification_handler") != null) {
               Class c = TableArchiverUtil.class.getClassLoader().loadClass(prop.getProperty(archivePolicy.getArchivePolicyName() + ".notification_handler"));
               archivePolicy.setNotificationHandler((ArchiveNotificationHandler)c.newInstance());
            }

            archivePolicy.setRotationCount(Integer.parseInt(prop.getProperty(archivePolicy.getArchivePolicyName() + ".count", "-1")));
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static boolean isParticipatedInArchiveProcess(String tableName) {
      try {
         SelectQuery sQuery = new SelectQueryImpl(Table.getTable("ArchiveTableDetails"));
         sQuery.addSelectColumn(Column.getColumn(null, "*"));
         sQuery.setCriteria(new Criteria(Column.getColumn("ArchiveTableDetails", "ACTUAL_TABLENAME"), tableName, 0, false));
         sQuery.setRange(new Range(0, 1));
         sQuery.addSortColumn(new SortColumn(Column.getColumn("ArchiveTableDetails", "ACTUAL_TABLENAME"), true));
         DataObject tableDO = DataAccess.get(sQuery);
         Row row = tableDO.getRow("ArchiveTableDetails");
         return row != null;
      } catch (Exception var4) {
         LOGGER.log(Level.FINE, "Exception occured in isParticipatedInArchiveProcess() method . Hence returning false", (Throwable)var4);
         return false;
      }
   }

   public static List<ArchivePolicyInfo> getAllPolicies() {
      try {
         return new ArrayList<>(policyIdVsInfo.values());
      } catch (Exception var1) {
         var1.printStackTrace();
         return null;
      }
   }

   public static Iterator getArchivedTableDetails() throws DataAccessException {
      try {
         DataObject dobj = DataAccess.get("ArchiveTableDetails", (Criteria)null);
         return dobj.getRows("ArchiveTableDetails");
      } catch (DataAccessException var1) {
         LOGGER.log(Level.FINE, "Exception occured in getting archive table details...", (Throwable)var1);
         return null;
      }
   }

   public static Iterator getArchivedTableDetails(Long policyID) throws DataAccessException {
      try {
         SelectQuery sQuery = new SelectQueryImpl(Table.getTable("ArchiveTableDetails"));
         sQuery.addSelectColumn(Column.getColumn(null, "*"));
         sQuery.setCriteria(new Criteria(Column.getColumn("ArchiveTableDetails", "ARCHIVE_POLICY_ID"), policyID, 0));
         DataObject dobj = DataAccess.get(sQuery);
         return dobj.getRows("ArchiveTableDetails");
      } catch (DataAccessException var3) {
         LOGGER.log(Level.FINE, "Exception occured in getting archive table details...", (Throwable)var3);
         return null;
      }
   }

   public static String getActualTable(String archiveTable) {
      try {
         SelectQuery sQuery = new SelectQueryImpl(Table.getTable("ArchiveTableDetails"));
         sQuery.addSelectColumn(Column.getColumn(null, "*"));
         sQuery.setCriteria(new Criteria(Column.getColumn("ArchiveTableDetails", "ARCHIVED_TABLENAME"), archiveTable, 0, false));
         DataObject tableDO = DataAccess.get(sQuery);
         Row row = tableDO.getRow("ArchiveTableDetails");
         return row != null ? (String)row.get(3) : null;
      } catch (Exception var4) {
         LOGGER.log(Level.FINE, "Exception occured in getArchiveTableDefinition(String archiveTable) returning null", (Throwable)var4);
         return null;
      }
   }

   public static int getArchivedTableCount(Long policyID, Timestamp archivedDate) throws DataAccessException {
      int count = 0;
      Connection conn = null;
      DataSet ds = null;

      byte idCol;
      try {
         SelectQuery sQuery = new SelectQueryImpl(Table.getTable("ArchiveTableDetails"));
         Column idColx = Column.getColumn("ArchiveTableDetails", "ARCHIVE_POLICY_ID");
         Column col = Column.createFunction("COUNT", idColx);
         col.setDataType("BIGINT");
         col.setColumnAlias("ROW_COUNT");
         Criteria cri = new Criteria(idColx, policyID, 0);
         if (archivedDate != null) {
            sQuery.setCriteria(cri.and(new Criteria(Column.getColumn("ArchiveTableDetails", "ARCHIVED_DATE"), archivedDate, 4)));
         } else {
            sQuery.setCriteria(cri);
         }

         sQuery.addSelectColumn(col);
         conn = RelationalAPI.getInstance().getConnection();
         ds = RelationalAPI.getInstance().executeQuery(sQuery, conn);

         while (ds.next()) {
            count = ds.getAsLong("ROW_COUNT").intValue();
         }

         return count;
      } catch (Exception var23) {
         LOGGER.log(Level.INFO, "Error in getting count for the archived table returning zero.");
         var23.printStackTrace();
         idCol = 0;
      } finally {
         if (ds != null) {
            try {
               ds.close();
            } catch (SQLException var22) {
               var22.printStackTrace();
            }
         }

         if (conn != null) {
            try {
               conn.close();
            } catch (SQLException var21) {
               var21.printStackTrace();
            }
         }
      }

      return idCol;
   }

   public static int getArchivedTableCount(Long policyID) throws DataAccessException {
      return getArchivedTableCount(policyID, null);
   }

   public static boolean isArchiveBackupEnabled() {
      return isArchiveBackupEnabled;
   }

   public static boolean isArchiveRotationEnabled() {
      return isArchiveRotationEnabled;
   }

   public static List<String> getArchivedTables(Long policyID) {
      List<String> archivedList = new ArrayList<>();

      try {
         SelectQuery sQuery = new SelectQueryImpl(Table.getTable("ArchiveTableDetails"));
         sQuery.addSelectColumn(Column.getColumn(null, "*"));
         if (policyID != null) {
            sQuery.setCriteria(new Criteria(Column.getColumn("ArchiveTableDetails", "ARCHIVE_POLICY_ID"), policyID, 0));
         }

         DataObject tableDO = DataAccess.get(sQuery);
         Iterator itr = tableDO.getRows("ArchiveTableDetails");

         while (itr.hasNext()) {
            Row r = (Row)itr.next();
            archivedList.add((String)r.get(4));
         }

         return archivedList;
      } catch (Exception var6) {
         var6.printStackTrace();
         return null;
      }
   }

   public static List<String> getAllArchivedTables() {
      return getArchivedTables(null);
   }

   public static boolean isArchiveTableExists(String archiveTable) {
      try {
         SelectQuery sQuery = new SelectQueryImpl(Table.getTable("ArchiveTableDetails"));
         sQuery.addSelectColumn(Column.getColumn(null, "*"));
         sQuery.setCriteria(new Criteria(Column.getColumn("ArchiveTableDetails", "ARCHIVED_TABLENAME"), archiveTable, 0, false));
         DataObject tableDO = DataAccess.get(sQuery);
         Iterator itr = tableDO.getRows("ArchiveTableDetails");
         return itr.hasNext();
      } catch (Exception var4) {
         var4.printStackTrace();
         return false;
      }
   }

   public static void addArchivePolicyToProps(ArchivePolicyInfo policy) {
      Properties prop = new Properties();
      ArchivePolicyInfo policyinfo = null;
      OutputStream output = null;

      try {
         if (!new File(server_home + File.separator + "conf" + File.separator + "archivepolicy.properties").exists()) {
            throw new FileNotFoundException("archivepolicy.properties file does not exist in conf folder.");
         }

         output = new FileOutputStream(new File(server_home + File.separator + "conf" + File.separator + "archivepolicy.properties"), true);
         prop.setProperty(policy.getArchivePolicyName() + ".backup", policy.isBackupEnabled().toString());
         prop.setProperty(policy.getArchivePolicyName() + ".archive_pattern", policy.getArchivePattern() != null ? policy.getArchivePattern() : "");
         prop.setProperty(policy.getArchivePolicyName() + ".count", String.valueOf(policy.getRotationCount()));
         prop.store(output, null);
         if ((policyinfo = policyIdVsInfo.get(policy.getArchivePolicyID())) != null) {
            policyinfo.setBackupEnabled(policy.isBackupEnabled());
            policyinfo.setArchivePattern(policy.getArchivePattern());
            policyinfo.setRotationCount(policy.getRotationCount());
            policyIdVsInfo.put(policy.getArchivePolicyID(), policyinfo);
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      } finally {
         if (output != null) {
            try {
               output.close();
            } catch (IOException var12) {
               var12.printStackTrace();
            }
         }
      }
   }

   public static List<String> getTableNamesForBackup() {
      List<String> tablesForBackup = new ArrayList<>();
      if (isArchiveBackupEnabled()) {
         for (ArchivePolicyInfo policy : getAllPolicies()) {
            if (policy.isBackupEnabled()) {
               tablesForBackup.addAll(getArchivedTables(policy.getArchivePolicyID()));
            }
         }
      }

      return tablesForBackup;
   }

   public DataSet getArchiveData(String archiveTable, Criteria cri, Connection conn) throws Exception {
      return RelationalAPI.getInstance().getArchiveAdapter().getArchiveData(archiveTable, cri, conn);
   }

   public DataSet getArchiveData(SelectQuery query, Connection conn) throws Exception {
      return RelationalAPI.getInstance().getArchiveAdapter().getArchiveData(query, conn);
   }

   public static void restoreFromArchive(String archiveTable, Criteria criteriaString) throws Exception {
      RelationalAPI.getInstance().getArchiveAdapter().restoreFromArchive(archiveTable, criteriaString);
   }

   private static void validateArchiveEnabledTables(String tableNameToBeValidated) throws MetaDataException {
      Set<TableDefinition> definitionsList = new HashSet<>();
      TableDefinition tableDef = MetaDataUtil.getTableDefinitionByName(tableNameToBeValidated);
      if (tableDef == null) {
         throw new MetaDataException("Table Definition not found for {" + tableNameToBeValidated + "} in Meta-Data");
      } else {
         definitionsList.add(tableDef);
         List<TableDefinition> relatedDefinitions = MetaDataUtil.getAllRelatedTableDefinitions(tableNameToBeValidated);
         if (relatedDefinitions != null) {
            definitionsList.addAll(relatedDefinitions);
         }

         for (TableDefinition td : definitionsList) {
            if (!td.creatable()) {
               throw new MetaDataException("Table {" + td.getTableName() + "} is not creatable, archiving is not supported for tables which are not creatable");
            }
         }
      }
   }

   static {
      try {
         initialiseArchive();
      } catch (Exception var1) {
         var1.printStackTrace();
      }
   }
}
