package com.adventnet.sym.adsm.common.server.mysql;

import com.adventnet.db.adapter.Ansi92SQLGenerator.Clause;
import com.adventnet.db.adapter.mysql.MysqlSQLGenerator;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Table;
import java.util.List;

public class ADSMMysqlSQLGenerator extends MysqlSQLGenerator {
   protected String processSimpleColumn(Column column, boolean caseSensitive, List<Table> derivedTableList, Clause columnBelongsToClause) {
      String retVal = super.processSimpleColumn(column, caseSensitive, derivedTableList, columnBelongsToClause);
      return retVal.replaceAll("BINARY ", "");
   }

   protected String getValueString(String valueStr, Column column, int comparator, boolean hasWildCard, boolean isCaseSensitive) throws QueryConstructionException {
      return super.getValueString(valueStr, column, comparator, hasWildCard, isCaseSensitive);
   }
}
