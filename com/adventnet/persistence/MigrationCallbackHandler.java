package com.adventnet.persistence;

import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.UpdateQuery;
import java.util.List;

public interface MigrationCallbackHandler {
   void handleMigration(DataObject var1, List<String> var2);

   void handleMigrationForDelete(Criteria var1);

   void handleMigrationForDelete(DeleteQuery var1);

   void handleMigrationForUpdate(UpdateQuery var1);

   DataObject getDataObject(Criteria var1) throws DataAccessException;

   DataObject getDataObject(UpdateQuery var1) throws DataAccessException;

   void handleMigrationForTemplateInstanceCreation(String var1, TableDefinition var2);
}
