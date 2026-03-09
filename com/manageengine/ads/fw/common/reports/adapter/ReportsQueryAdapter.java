package com.manageengine.ads.fw.common.reports.adapter;

import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import org.json.JSONObject;

public interface ReportsQueryAdapter {
   SelectQuery getModifiedQuery(SelectQuery var1) throws Exception;

   SelectQuery getModifiedQuery(JSONObject var1, SelectQuery var2) throws Exception;

   DataObject getModifiedDataObject(DataObject var1) throws Exception;
}
