package com.manageengine.ads.fw.onpremise.datasource.db;

import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.onpremise.datasource.QueryDataHandler;

public class DBQueryDataHandler implements QueryDataHandler<DataObject, SelectQuery> {
   private static DBQueryDataHandler instance = null;

   public static DBQueryDataHandler getInstance() {
      if (instance == null) {
         instance = new DBQueryDataHandler();
      }

      return instance;
   }

   public DataObject getData(SelectQuery query) throws Exception {
      DataObject dataObject = null;
      if (query != null) {
         dataObject = CommonUtil.getPersistenceLite().get(query);
      }

      return dataObject;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object getData(Object var1) throws Exception {
      return this.getData((SelectQuery)var1);
   }
}
