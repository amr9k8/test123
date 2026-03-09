package com.zoho.mickey.db;

import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.Range;
import com.zoho.mickey.Initializable;
import java.util.Properties;

public interface SQLModifier extends Initializable {
   String getSQLForSelectWithRange(String var1, Range var2) throws QueryConstructionException;

   String getSQLForUnionWithRange(String var1, Range var2) throws QueryConstructionException;

   default void initialize(Properties sqlModifierProperties) throws Exception {
   }
}
