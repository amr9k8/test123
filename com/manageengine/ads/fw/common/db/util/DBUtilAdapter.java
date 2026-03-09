package com.manageengine.ads.fw.common.db.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import java.sql.Connection;

public interface DBUtilAdapter {
   long getTotalCount(SelectQuery var1);

   long getMaximumValue(SelectQuery var1);

   long getTotalCount(SelectQuery var1, String var2, String var3, boolean var4);

   RelationalAPI getRelationAPI();

   DataSet executeQuery(SelectQuery var1, Connection var2);

   DataSet executeQuery(String var1, Connection var2);

   Object generateUniqueId(String var1, String var2) throws DataAccessException;
}
