package com.adventnet.db.schema.analyze;

import org.json.JSONArray;
import org.json.JSONObject;

public interface SchemaComparatorHandler {
   boolean compareTableSchema(String var1);

   boolean ignoreTableRowCount(String var1) throws Exception;

   void preInvoke(String var1) throws Exception;

   boolean compareFKConstrains(String var1);

   boolean compareUniqueConstraints(String var1);

   boolean compareIndexes(String var1);

   boolean comparePKColumns(String var1);

   boolean compareColumns(String var1);

   void postInvoke(String var1, JSONArray var2) throws Exception;

   void setComparatorType(SchemaComparator.ComparatorType var1);

   boolean isDiffIgnorable(String var1, JSONObject var2);
}
