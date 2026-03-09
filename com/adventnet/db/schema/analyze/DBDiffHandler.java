package com.adventnet.db.schema.analyze;

public interface DBDiffHandler {
   void compareSchema(String var1, String var2) throws Exception;

   void compareSchemaVsTableDef() throws Exception;
}
