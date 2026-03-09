package com.manageengine.ads.fw.common.search.adapters;

import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.persistence.DataObject;
import org.json.JSONObject;

public interface LogTypeCacheAdapter {
   DataObject getWritableDataObject(SelectQuery var1) throws Exception;

   DataObject getDataObject(SelectQuery var1) throws Exception;

   DataObject update(DataObject var1) throws Exception;

   void update(UpdateQuery var1) throws Exception;

   void delete(Criteria var1) throws Exception;

   JSONObject getLogTypeFieldDetails(DataObject var1) throws Exception;

   void setLogTypeFieldDetails(JSONObject var1) throws Exception;
}
