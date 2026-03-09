package com.zoho.mickey.db.mysql;

import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.adventnet.persistence.PersistenceInitializer;
import com.zoho.mickey.db.AbstractSQLModifier;

public class MysqlSQLModifier extends AbstractSQLModifier {
   @Override
   public String getSQLForSelectWithRange(String sql, Range range) throws QueryConstructionException {
      if (sql == null) {
         throw new QueryConstructionException("Incoming SQL String is null");
      } else if (range == null) {
         if (PersistenceInitializer.onSAS()) {
            throw new QueryConstructionException("Incoming Range Object is null");
         } else {
            return sql;
         }
      } else {
         int startIndex = range.getStartIndex();
         int numOfRows = range.getNumberOfObjects();
         StringBuilder buff = new StringBuilder(sql);
         if (startIndex != 1 || numOfRows > 0) {
            startIndex = startIndex <= 0 ? 0 : startIndex - 1;
            buff.append(" LIMIT ");
            buff.append(startIndex);
            buff.append(",");
            if (numOfRows > 0) {
               buff.append(numOfRows);
            } else {
               buff.append(Long.MAX_VALUE);
            }
         }

         return buff.toString();
      }
   }
}
