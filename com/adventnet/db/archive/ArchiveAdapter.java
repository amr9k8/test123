package com.adventnet.db.archive;

import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.Table;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;

public interface ArchiveAdapter {
   void moveArchivedTable(List<String> var1) throws Exception;

   void cleanUpArchiveTables(List<String> var1) throws Exception;

   void setStorageAdapter(StorageAdapter var1) throws Exception;

   boolean isArchiveNotificationEnabled(Long var1) throws Exception;

   int startArchive(ArchivePolicyInfo var1) throws Exception;

   boolean isArchiveRunning(String var1);

   boolean isArchiveFailedTable(SQLException var1, String var2);

   void restoreUnArchivedInvisibleTable(String var1, Connection var2, SQLException var3);

   void restoreUnArchivedInvisibleTable(Collection<Table> var1, Connection var2, SQLException var3);

   void restoreFromArchive(String var1, Criteria var2) throws Exception;

   void deleteArchiveTable(List<String> var1) throws Exception;

   DataSet getArchiveData(String var1, Criteria var2, Connection var3) throws Exception;

   DataSet getArchiveData(SelectQuery var1, Connection var2) throws Exception;
}
