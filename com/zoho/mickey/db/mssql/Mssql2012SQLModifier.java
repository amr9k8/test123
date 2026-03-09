package com.zoho.mickey.db.mssql;

import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.zoho.mickey.db.AbstractSQLModifier;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;

class Mssql2012SQLModifier extends AbstractSQLModifier {
   private static final Logger LOGGER = Logger.getLogger(Mssql2012SQLModifier.class.getName());

   @Override
   public String getSQLForSelectWithRange(String sql, Range range) throws QueryConstructionException {
      LOGGER.log(Level.FINE, "plain select string : {0}", sql);
      if (range != null) {
         sql = this.appendOffsetAndFetch(sql, range);
      }

      LOGGER.log(Level.FINE, " Final SQL {0}", sql);
      return sql;
   }

   @Override
   public String getSQLForUnionWithRange(String unionSQL, Range range) throws QueryConstructionException {
      LOGGER.log(Level.FINE, "plain unionsql string : {0}", unionSQL);
      if (range != null) {
         unionSQL = this.appendOffsetAndFetch(unionSQL, range);
      }

      LOGGER.log(Level.FINE, "unionQuery : {0}", unionSQL);
      return unionSQL;
   }

   private String appendOffsetAndFetch(String sql, Range range) throws QueryConstructionException {
      if (sql.toLowerCase(Locale.ENGLISH).lastIndexOf("order by") > 0) {
         StringBuilder rangeQueryAppender = new StringBuilder(sql);
         int numberOfObjects = range.getNumberOfObjects();
         int startIndex = range.getStartIndex();
         rangeQueryAppender.append(" ");
         rangeQueryAppender.append("OFFSET ");
         rangeQueryAppender.append(startIndex <= 0 ? 0 : startIndex - 1);
         rangeQueryAppender.append(" ");
         rangeQueryAppender.append("ROWS");
         if (numberOfObjects > 0) {
            rangeQueryAppender.append(" ");
            rangeQueryAppender.append("FETCH NEXT ");
            rangeQueryAppender.append(numberOfObjects);
            rangeQueryAppender.append(" ");
            rangeQueryAppender.append("ROWS ONLY");
         }

         return rangeQueryAppender.toString();
      } else {
         throw new QueryConstructionException("Cannot construct range query without 'ORDER BY' clause");
      }
   }
}
