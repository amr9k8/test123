package com.manageengine.ads.fw.common.db;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.ds.query.SelectQuery;
import java.sql.Connection;
import java.sql.SQLException;

public interface ADSRelationalAPI {
   RelationalAPI getContextualApi();

   DataSet executeQuery(SelectQuery var1, Connection var2) throws QueryConstructionException, SQLException;
}
