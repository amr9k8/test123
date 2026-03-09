package com.adventnet.db.archive;

import com.adventnet.ds.query.ArchiveTable;
import com.adventnet.persistence.DataObject;
import java.util.List;
import java.util.Map;

public interface ArchiveNotificationHandler {
   void currentRunningPolicy(ArchivePolicyInfo var1);

   void tableNamesToBeArchived(List<String> var1);

   void archiveMap(Map<String, ArchiveTable> var1);

   void startedArchiving(boolean var1);

   void processTable(String var1);

   void finishedTable(String var1);

   void completedArchiving(boolean var1, int var2, DataObject var3);
}
