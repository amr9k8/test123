package com.adventnet.persistence.interceptor;

import com.adventnet.ds.query.InsertQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import java.util.HashSet;
import java.util.Set;

public class CreatePersistenceRequest extends PersistenceRequest {
   DataObject dataObject;
   InsertQueryImpl insertQuery;

   public CreatePersistenceRequest(DataObject dataObject) {
      this.dataObject = dataObject;
   }

   public CreatePersistenceRequest(InsertQueryImpl insertQuery) {
      this.insertQuery = insertQuery;
   }

   @Override
   public int getOperationType() {
      return 600;
   }

   public DataObject getDataObject() {
      return this.dataObject;
   }

   public InsertQueryImpl getInsertQuery() {
      return this.insertQuery;
   }

   @Override
   public Set<String> getTableList() throws DataAccessException {
      if (this.dataObject != null) {
         return new HashSet<>(this.dataObject.getTableNames());
      } else if (this.insertQuery != null) {
         Set<String> tableNames = new HashSet<>();
         tableNames.add(this.insertQuery.getTableName());
         return tableNames;
      } else {
         return null;
      }
   }
}
