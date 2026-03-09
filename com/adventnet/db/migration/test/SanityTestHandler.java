package com.adventnet.db.migration.test;

import com.adventnet.ds.query.SelectQuery;
import org.json.JSONObject;

public interface SanityTestHandler {
   void preInvokeForSelectSQL(SelectQuery var1);

   boolean isDiffIgnorable(String var1, JSONObject var2);
}
