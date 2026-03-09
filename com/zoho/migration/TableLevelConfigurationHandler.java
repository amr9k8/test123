package com.zoho.migration;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;

public interface TableLevelConfigurationHandler {
   void handleForInsert(Row var1, DataObject var2) throws Exception;

   void handleForUpdate(Row var1, DataObject var2) throws Exception;

   void handleForDelete(Row var1, DataObject var2) throws Exception;
}
