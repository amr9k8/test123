package com.manageengine.ads.fw.common.search.adapters;

import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import org.json.JSONException;
import org.json.JSONObject;

public interface SaveSearchAdapter {
   void modifySavedSearchQuery(SelectQuery var1);

   void modifySaveSearchDO(JSONObject var1, Row var2, DataObject var3) throws DataAccessException, JSONException;

   JSONObject getCustomParams(DataObject var1, long var2) throws Exception;
}
