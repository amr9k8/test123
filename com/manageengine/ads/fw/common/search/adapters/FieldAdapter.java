package com.manageengine.ads.fw.common.search.adapters;

import com.adventnet.persistence.DataObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Set;
import org.json.JSONObject;

public interface FieldAdapter {
   void writeDataObject(DataObject var1, long var2, HashMap var4, Set<String> var5) throws Exception;

   HashMap<String, ArrayList<String>> getUserCurrentFields(long var1) throws Exception;

   String getLogType(JSONObject var1) throws Exception;

   void Repopulate(long var1) throws Exception;

   void clearCache() throws Exception;
}
