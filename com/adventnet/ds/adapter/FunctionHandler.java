package com.adventnet.ds.adapter;

import com.adventnet.ds.query.SelectQuery;
import java.util.List;

public interface FunctionHandler {
   void init(SelectQuery var1, SelectQuery var2) throws DataSourceException;

   void processNextRow(List var1, List var2) throws DataSourceException;
}
