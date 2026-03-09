package com.adventnet.persistence.interceptor;

import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.WritableDataObject;
import java.util.HashSet;
import java.util.Set;

public class ModifyPersistenceRequest extends PersistenceRequest {
   DataObject dataObject;
   UpdateQuery updateQuery;

   public ModifyPersistenceRequest(DataObject dataObject) {
      this.dataObject = dataObject;
   }

   public ModifyPersistenceRequest(DataObject dataObject, UpdateQuery updateQuery) {
      this.dataObject = dataObject;
      this.updateQuery = updateQuery;
   }

   @Override
   public int getOperationType() {
      return 601;
   }

   public DataObject getDataObject() {
      return this.dataObject;
   }

   public UpdateQuery getUpdateQuery() {
      return this.updateQuery;
   }

   @Override
   public Set<String> getTableList() throws DataAccessException {
      if (this.dataObject != null) {
         return new HashSet<>(((WritableDataObject)this.dataObject).getModifiedTables());
      } else if (this.updateQuery != null) {
         Set<String> table = new HashSet<>(1);
         table.add(this.updateQuery.getTableName());
         return table;
      } else {
         return null;
      }
   }
}
