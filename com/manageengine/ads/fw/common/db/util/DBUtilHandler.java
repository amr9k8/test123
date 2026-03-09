package com.manageengine.ads.fw.common.db.util;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.sql.Connection;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class DBUtilHandler {
   protected static final DBUtilAdapter DBUTIL_ADAPTER;
   private static final Logger LOGGER = Logger.getLogger(DBUtilHandler.class.getName());

   public static long getTotalCount(SelectQuery passedQuery, String tableName, String columnName, boolean isDistinct) {
      return DBUTIL_ADAPTER.getTotalCount(passedQuery, tableName, columnName, isDistinct);
   }

   public static RelationalAPI getRelationalAPI() {
      return DBUTIL_ADAPTER.getRelationAPI();
   }

   public static long getTotalCount(SelectQuery passedQuery) {
      return DBUTIL_ADAPTER.getTotalCount(passedQuery);
   }

   public static DataSet executeQuery(SelectQuery selectQuery, Connection connection) {
      return DBUTIL_ADAPTER.executeQuery(selectQuery, connection);
   }

   public static DataSet executeQuery(String selectQuery, Connection connection) {
      return DBUTIL_ADAPTER.executeQuery(selectQuery, connection);
   }

   public static long getTotalCount(String tableName, Criteria crit) {
      SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
      Column countColumn = Column.getColumn(null, "*");
      sq.addSelectColumn(countColumn.count());
      if (crit != null) {
         sq.setCriteria(crit);
      }

      return getTotalCount(sq);
   }

   public static long getMaximumValue(String tableName, String columnName, Criteria criteria) {
      SelectQuery sq = new SelectQueryImpl(Table.getTable(tableName));
      Column desiredColumn = Column.getColumn(tableName, columnName);
      sq.addSelectColumn(desiredColumn.maximum());
      sq.setCriteria(criteria);
      return DBUTIL_ADAPTER.getMaximumValue(sq);
   }

   public static DataObject sortRows(List tableNames, Criteria criteria, String sortTable, String columnName, boolean isAscending) throws DataAccessException {
      DataObject dataObject = DBHandler.getPersistenceObject().get(tableNames, criteria);
      dataObject.sortRows(sortTable, new SortColumn[]{new SortColumn(new Column(sortTable, columnName), isAscending)});
      return dataObject;
   }

   public static Object generateUniqueId(String tableName, String columnName) throws DataAccessException {
      return DBUTIL_ADAPTER.generateUniqueId(tableName, columnName);
   }

   public static String getDBServerName() {
      return PersistenceInitializer.getConfigurationValue("DBName");
   }

   static {
      DBUtilAdapter dbUtilAdapter = null;

      try {
         dbUtilAdapter = (DBUtilAdapter)ObjectFactory.getInstance().getImpl("DBUTIL_IMPL_CLASS");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception in getting DBUtilHandler", (Throwable)var5);
      } finally {
         DBUTIL_ADAPTER = dbUtilAdapter;
      }
   }
}
