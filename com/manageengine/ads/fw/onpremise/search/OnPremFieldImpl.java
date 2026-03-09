package com.manageengine.ads.fw.onpremise.search;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.search.SearchDataFactory;
import com.manageengine.ads.fw.common.search.adapters.FieldAdapter;
import com.manageengine.ads.fw.common.search.util.FieldSelectionUtil;
import com.manageengine.ads.fw.common.search.util.SearchUtil;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.json.JSONObject;

public class OnPremFieldImpl implements FieldAdapter {
   private static Map<Long, HashMap<String, ArrayList<String>>> currentFields = new ConcurrentHashMap<>();

   @Override
   public void writeDataObject(DataObject dataObject, long userId, HashMap fieldsMap, Set<String> logTypeIds) throws Exception {
      this.updateDataObject(dataObject, logTypeIds);
      ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().update(dataObject);
      this.populateFields(userId);
   }

   @Override
   public HashMap<String, ArrayList<String>> getUserCurrentFields(long userId) throws Exception {
      if (!currentFields.containsKey(userId)) {
         this.populateFields(userId);
      }

      return currentFields.get(userId);
   }

   @Override
   public String getLogType(JSONObject log) throws Exception {
      String[] logTypeKeys = ObjectFactory.getServiceProperty("ads.search.logs.logtypekeys", "").split(",");

      for (String logTypeKey : logTypeKeys) {
         if (log.has(logTypeKey)) {
            return log.optString(logTypeKey, null);
         }
      }

      return null;
   }

   @Override
   public void Repopulate(long userId) throws Exception {
      this.populateFields(userId);
   }

   private void populateFields(long userId) throws Exception {
      try {
         SelectQuery selectQuery = FieldSelectionUtil.getSelectedFieldQuery(userId);
         DataObject dataObject = ObjectFactory.getInstance().getDBAdapter().getPersistenceObject().get(selectQuery);
         currentFields.put(userId, FieldSelectionUtil.formattedSelectedFields(dataObject));
      } catch (NullPointerException var5) {
         currentFields.remove(userId);
      }

      SearchUtil.setPredefinedLogTypeData(null);
      OnPremLogtypeImpl.clearLogTypeFieldDetailsCache();
   }

   private void updateDataObject(DataObject dataObject, Set<String> logTypeIds) throws DataAccessException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSLogTypeVsFields"));
      selectQuery.addJoin(new Join(new Table("ADSLogTypeVsFields"), new Table("ADSFields"), new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
      Criteria criteria = new Criteria(Column.getColumn("ADSFields", "NAME"), SearchDataFactory.SEARCH_DEFAULT_FIELDS.toArray(), 8)
         .and(new Criteria(Column.getColumn("ADSLogTypeVsFields", "LOGTYPE_ID"), logTypeIds.toArray(), 8));
      selectQuery.setCriteria(criteria);
      selectQuery.addSelectColumn(new Column("ADSLogTypeVsFields", "MAP_ID"));
      selectQuery.addSelectColumn(new Column("ADSLogTypeVsFields", "FIELD_ID"));
      selectQuery.addSelectColumn(new Column("ADSFields", "FIELD_ID"));
      selectQuery.addSelectColumn(new Column("ADSFields", "NAME"));
      DataObject adsFieldsDataObj = DBHandler.getPersistence().get(selectQuery);
      if (!adsFieldsDataObj.isEmpty()) {
         Iterator<Row> iterator = adsFieldsDataObj.getRows("ADSLogTypeVsFields");

         while (iterator.hasNext()) {
            Row row = iterator.next();
            Long mapId = (Long)row.get("MAP_ID");
            Row mapIdRow = dataObject.getRow("ADSLogTypeVsFieldVsUser", new Criteria(Column.getColumn("ADSLogTypeVsFieldVsUser", "MAP_ID"), mapId, 0));
            if (mapIdRow == null) {
               Row addRow = new Row("ADSLogTypeVsFieldVsUser");
               addRow.set("MAP_ID", mapId);
               addRow.set("PRIORITY", 1);
               addRow.set("USER_ID", UserHandler.getUserId());
               dataObject.addRow(addRow);
            }
         }
      }
   }

   @Override
   public void clearCache() throws Exception {
      currentFields.clear();
   }
}
