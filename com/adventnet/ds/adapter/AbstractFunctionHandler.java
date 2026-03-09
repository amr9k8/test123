package com.adventnet.ds.adapter;

import com.adventnet.ds.query.SelectQuery;

public abstract class AbstractFunctionHandler implements FunctionHandler {
   SelectQuery actualSQ = null;
   SelectQuery sqForDataRetrieval = null;

   @Override
   public void init(SelectQuery actualSQ, SelectQuery sqForDataRetrieval) throws DataSourceException {
      this.actualSQ = actualSQ;
      this.sqForDataRetrieval = sqForDataRetrieval;
   }
}
