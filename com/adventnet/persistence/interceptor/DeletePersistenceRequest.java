package com.adventnet.persistence.interceptor;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class DeletePersistenceRequest extends PersistenceRequest {
   Criteria criteria;
   DeleteQuery query;
   private Map contextInfo;

   public DeletePersistenceRequest(Criteria criteria) {
      this.criteria = criteria;
   }

   public DeletePersistenceRequest(DeleteQuery query) {
      this.query = query;
   }

   @Override
   public int getOperationType() {
      return 602;
   }

   public Criteria getCriteria() {
      return this.criteria;
   }

   public DeleteQuery getQuery() {
      return this.query;
   }

   public void setContextInfo(Object key, Object value) {
      if (this.contextInfo == null) {
         this.contextInfo = new HashMap();
      }

      this.contextInfo.put(key, value);
   }

   public Object getContextInfo(Object key) {
      return this.contextInfo == null ? null : this.contextInfo.get(key);
   }

   public Map getAllContextInfo() {
      return this.contextInfo;
   }

   private static String getTableName(Criteria cr) {
      String tabName = null;
      if (cr.getLeftCriteria() != null && cr.getRightCriteria() != null) {
         tabName = getTableName(cr.getLeftCriteria());
         String rightTabName = getTableName(cr.getRightCriteria());
         if (!tabName.equals(rightTabName)) {
            throw new IllegalArgumentException("The Criteria specified has conditions from different tables including " + tabName + " and " + rightTabName);
         }
      } else {
         Column col = cr.getColumn();
         if (col == null) {
            throw new IllegalArgumentException("Column is null in criteria : " + cr);
         }

         tabName = getTableName(col);
      }

      return tabName;
   }

   private static String getTableName(Column column) {
      String tabName = null;

      while (column.getColumn() != null) {
         column = column.getColumn();
      }

      return column.getTableAlias();
   }

   @Override
   public Set<String> getTableList() throws DataAccessException {
      Set<String> tables = new HashSet<>();
      if (this.criteria != null) {
         tables.add(getTableName(this.criteria));
      } else if (this.query != null) {
         for (Table table : this.query.getTableList()) {
            tables.add(table.getTableName());
         }
      }

      return tables;
   }
}
