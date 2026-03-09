package com.adventnet.persistence;

import com.adventnet.db.persistence.metadata.TableDefinition;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.UpdateQuery;
import java.util.List;
import java.util.Map;

public abstract class AbstractCallbackHandler implements MigrationCallbackHandler {
   @Override
   public abstract void handleMigration(DataObject var1, List<String> var2);

   @Override
   public abstract void handleMigrationForDelete(Criteria var1);

   @Override
   public abstract void handleMigrationForUpdate(UpdateQuery var1);

   @Override
   public abstract void handleMigrationForDelete(DeleteQuery var1);

   @Override
   public DataObject getDataObject(UpdateQuery updateQuery) throws DataAccessException {
      DataObject updatedDO = DataAccess.get(updateQuery.getTableName(), updateQuery.getCriteria());
      Map<Column, Object> updateValues = updateQuery.getUpdateColumns();

      for (Column column : updateValues.keySet()) {
         Object updateValue = updateValues.get(column);
         updatedDO.set(updateQuery.getTableName(), column.getColumnName(), updateValue);
      }

      ((WritableDataObject)updatedDO).makeImmutable();
      return updatedDO;
   }

   @Override
   public DataObject getDataObject(Criteria deleteCriteria) throws DataAccessException {
      String tableName = deleteCriteria.getColumn().getTableAlias();
      DataObject deletedDO = DataAccess.get(tableName, deleteCriteria);
      deletedDO.deleteRows(tableName, deleteCriteria);
      ((WritableDataObject)deletedDO).makeImmutable();
      return deletedDO;
   }

   @Override
   public abstract void handleMigrationForTemplateInstanceCreation(String var1, TableDefinition var2);
}
