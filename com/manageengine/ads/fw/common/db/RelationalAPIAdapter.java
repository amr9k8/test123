package com.manageengine.ads.fw.common.db;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import java.sql.Connection;

public interface RelationalAPIAdapter {
   long getTotalCount(SelectQuery var1);

   DataSet executeQuery(SelectQuery var1, Connection var2);

   DataSet executeQuery(String var1, Connection var2);

   long getRowCount(SelectQuery var1);

   long getTotalCount(SelectQuery var1, String var2, String var3, boolean var4);

   RelationalAPI getRelationalAPI();

   Object generateUniqueId(String var1, String var2) throws DataAccessException;
}
