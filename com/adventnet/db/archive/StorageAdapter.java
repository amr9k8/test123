package com.adventnet.db.archive;

import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import java.util.List;

public interface StorageAdapter {
   void moveArchiveTables(List<String> var1);

   void cleanUpTables(List<String> var1);

   DataSet getArchiveData(String var1, Criteria var2) throws Exception;

   DataSet getArchiveData(SelectQuery var1) throws Exception;
}
