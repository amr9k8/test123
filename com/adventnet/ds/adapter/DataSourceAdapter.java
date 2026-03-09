package com.adventnet.ds.adapter;

import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Query;
import java.util.Properties;

public interface DataSourceAdapter {
   void initialize(Properties var1);

   DataSet executeQuery(MDSContext var1, Query var2) throws DataSourceException;

   void initForExecution(MDSContext var1) throws DataSourceException;

   void cleanUp(MDSContext var1) throws DataSourceException;

   String getName();
}
