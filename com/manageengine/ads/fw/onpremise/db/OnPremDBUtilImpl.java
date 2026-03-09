package com.manageengine.ads.fw.onpremise.db;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import com.manageengine.ads.fw.common.db.RelationalAPIImpl;
import com.manageengine.ads.fw.common.db.util.DBUtilAdapter;
import com.manageengine.ads.fw.db.util.DBUtil;
import java.sql.Connection;

public class OnPremDBUtilImpl implements DBUtilAdapter {
   @Override
   public long getTotalCount(SelectQuery passedQuery, String tableName, String columnName, boolean isDistinct) {
      return DBUtil.getQueryResultCount(passedQuery, tableName, columnName, isDistinct);
   }

   @Override
   public long getTotalCount(SelectQuery passedQuery) {
      return DBUtil.getQueryResultCount(passedQuery);
   }

   @Override
   public DataSet executeQuery(SelectQuery selectQuery, Connection connection) {
      return new RelationalAPIImpl().executeQuery(selectQuery, connection);
   }

   @Override
   public DataSet executeQuery(String selectQuery, Connection connection) {
      return new RelationalAPIImpl().executeQuery(selectQuery, connection);
   }

   @Override
   public long getMaximumValue(SelectQuery passedQuery) {
      return DBUtil.getMaxValue(passedQuery);
   }

   @Override
   public RelationalAPI getRelationAPI() {
      return RelationalAPI.getInstance();
   }

   @Override
   public Object generateUniqueId(String tableName, String columnName) throws DataAccessException {
      return new RelationalAPIImpl().generateUniqueId(tableName, columnName);
   }
}
