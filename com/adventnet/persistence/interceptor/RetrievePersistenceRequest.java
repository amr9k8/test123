package com.adventnet.persistence.interceptor;

import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import java.util.HashSet;
import java.util.Set;

public class RetrievePersistenceRequest extends PersistenceRequest {
   SelectQuery query;
   Object[] values;

   public RetrievePersistenceRequest(SelectQuery query) {
      this.query = query;
   }

   public RetrievePersistenceRequest(SelectQuery query, Object[] values) {
      this.query = query;
      this.values = values;
   }

   @Override
   public int getOperationType() {
      return 603;
   }

   public SelectQuery getQuery() {
      return this.query;
   }

   public Object[] getValues() {
      return this.values;
   }

   @Override
   public Set<String> getTableList() throws DataAccessException {
      Set<String> tableList = new HashSet<>();

      for (Table table : this.query.getTableList()) {
         tableList.add(table.getTableName());
      }

      return tableList;
   }
}
