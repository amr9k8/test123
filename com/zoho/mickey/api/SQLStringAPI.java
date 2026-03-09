package com.zoho.mickey.api;

import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.zoho.mickey.db.SQLModifier;

public class SQLStringAPI {
   private SQLModifier sqlModifier = null;
   private static SQLStringAPI sqlApi = null;

   public SQLStringAPI(SQLModifier sqlModifier) {
      this.sqlModifier = sqlModifier;
      sqlApi = this;
   }

   public static SQLStringAPI getInstance() {
      return sqlApi;
   }

   public String getSQLForSelectWithRange(String selectSQL, Range range) throws QueryConstructionException {
      return this.sqlModifier.getSQLForSelectWithRange(selectSQL, range);
   }

   public String getSQLForUnionWithRange(String unionSQL, Range range) throws QueryConstructionException {
      return this.sqlModifier.getSQLForUnionWithRange(unionSQL, range);
   }
}
