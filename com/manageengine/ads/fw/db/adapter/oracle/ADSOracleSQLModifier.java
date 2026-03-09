package com.manageengine.ads.fw.db.adapter.oracle;

import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.zoho.mickey.db.AbstractSQLModifier;

public class ADSOracleSQLModifier extends AbstractSQLModifier {
   public String getSQLForSelectWithRange(String sql, Range range) throws QueryConstructionException {
      if (sql == null) {
         throw new QueryConstructionException("Incoming SQL String is null");
      } else if (range == null) {
         throw new QueryConstructionException("Incoming Range Object is null");
      } else {
         int startIndex = range.getStartIndex();
         int numOfRows = range.getNumberOfObjects();
         StringBuilder buff = new StringBuilder();
         if (startIndex == 1 && numOfRows == 0) {
            return sql;
         } else {
            buff.append("SELECT * FROM (SELECT RANGE_QRY.*, ROWNUM r FROM (");
            buff.append(sql);
            buff.append(") RANGE_QRY ");
            if (numOfRows > 0) {
               buff.append("WHERE ROWNUM < " + (startIndex + numOfRows));
            }

            buff.append(") WHERE r >= " + startIndex);
            return buff.toString();
         }
      }
   }
}
