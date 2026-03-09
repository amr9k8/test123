package com.zoho.mickey.db;

import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;

public class AbstractSQLModifier implements SQLModifier {
   @Override
   public String getSQLForSelectWithRange(String sql, Range range) throws QueryConstructionException {
      return sql;
   }

   @Override
   public String getSQLForUnionWithRange(String sql, Range range) throws QueryConstructionException {
      StringBuilder buffer = new StringBuilder();
      if (range != null) {
         String rangeSQL = this.getSQLForSelectWithRange(sql, range);
         buffer.append(rangeSQL);
      }

      return buffer.toString();
   }
}
