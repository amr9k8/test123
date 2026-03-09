package com.adventnet.db.archive;

import com.adventnet.ds.query.ArchiveTable;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import java.sql.Timestamp;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ArchiveTableInfo {
   private Map<String, ArchiveTable> tableNameVsArchiveTable = new HashMap<>();
   private List<String> listOfArchivedTableNames = new ArrayList<>();
   private DataObject archiveTableDetails = new WritableDataObject();
   static final Logger LOGGER = Logger.getLogger(ArchiveTableInfo.class.getName());

   public ArchiveTableInfo(ArchivePolicyInfo policy, List<String> tableNames) throws DataAccessException {
      try {
         SimpleDateFormat dateFormat = new SimpleDateFormat("yyyyMMdd-HHmm");
         int count = 0;

         for (String tableName : tableNames) {
            String arcTabName = policy.getArchivePattern();
            long seed = System.currentTimeMillis();
            if (arcTabName != null && arcTabName.length() > 0) {
               Calendar cal = Calendar.getInstance();
               if (arcTabName.contains("%u")) {
                  arcTabName = arcTabName.replaceAll("%u", dateFormat.format(new Date()) + "_" + count++);
               } else {
                  arcTabName = arcTabName + (seed + "_" + tableName).hashCode();
               }
            } else {
               arcTabName = "ARC_" + (seed + "_" + tableName).hashCode();
            }

            arcTabName = arcTabName.replace("-", "_");
            String invisibleName = "__" + tableName;
            Row row = new Row("ArchiveTableDetails");
            row.set("ARCHIVE_POLICY_ID", policy.getArchivePolicyID());
            row.set("ARCHIVED_TABLENAME", arcTabName);
            row.set("ACTUAL_TABLENAME", tableName);
            DateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            java.sql.Date date = new java.sql.Date(seed);
            row.set("ARCHIVED_DATE", Timestamp.valueOf(sdf.format(date)));
            String desc = tableName + " archived on " + date;
            row.set("DESCRIPTION", desc);
            LOGGER.log(Level.INFO, "TableName :: {0}  -> {1} --> {2}", new Object[]{tableName, arcTabName, invisibleName});
            this.archiveTableDetails.addRow(row);
            this.listOfArchivedTableNames.add(arcTabName);
            ArchiveTable arcTable = new ArchiveTable(tableName, arcTabName, invisibleName);
            this.tableNameVsArchiveTable.put(tableName, arcTable);
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }
   }

   public DataObject updateDetails() throws DataAccessException {
      LOGGER.log(Level.INFO, "Updating archive table details {0}", this.archiveTableDetails);
      DataAccess.add(this.archiveTableDetails);
      return this.archiveTableDetails;
   }

   public Map<String, ArchiveTable> getArchiveMap() {
      return Collections.unmodifiableMap(this.tableNameVsArchiveTable);
   }

   public ArchiveTable getArchiveTable(String originalTableName) {
      return this.tableNameVsArchiveTable.get(originalTableName);
   }

   public List<String> getListOfArchivedTableNames() {
      return Collections.unmodifiableList(this.listOfArchivedTableNames);
   }
}
