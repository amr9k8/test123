package com.manageengine.ads.fw.common.table.structure;

import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.TableUniqueIdentifier;
import org.json.JSONObject;

public interface ClientTableStructureProvider {
   JSONObject retrieveStructure(TableUniqueIdentifier var1) throws BaseStatusCode;

   void customizeColumns(TableUniqueIdentifier var1, String[] var2, boolean var3) throws BaseStatusCode;

   JSONObject handleStructureModifications(TableUniqueIdentifier var1, JSONObject var2) throws BaseStatusCode;
}
