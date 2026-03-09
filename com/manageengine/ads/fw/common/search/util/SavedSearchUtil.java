package com.manageengine.ads.fw.common.search.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.feature.FeatureAdapter;
import com.manageengine.ads.fw.common.logtypefields.LogtypeFieldUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.search.SearchDataFactory;
import com.manageengine.ads.fw.common.technician.TechnicianAdapter;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import org.json.JSONArray;

public class SavedSearchUtil {
   public static void validateFeatureLimit(long count) throws Exception {
      FeatureAdapter featureAdapter = SearchDataFactory.getFeatureAdapter();
      if (featureAdapter.isEnabled("FEATURE_LIMIT_ADAPTER")) {
         featureAdapter.validateFeatureLimit("SAVE_SEARCH", count);
      } else if (count >= SearchDataFactory.MAX_NUM_SAVED_SEARCH) {
         throw BaseStatusCode.getBaseStatusCode(7431, "ads.search.ss.errormsg.limit_exceeded");
      }
   }

   public static void validateSSName(String name) throws BaseStatusCode {
      if (name.length() > 50) {
         throw BaseStatusCode.getBaseStatusCode(7427, "ads.search.ss.errormsg.nameislarger");
      } else {
         Matcher m = SearchUtil.LOCATE_SPL_CHAR.matcher(name);
         if (m.find()) {
            throw BaseStatusCode.getBaseStatusCode(7427, "ads.search.ss.errormsg.hassplchar");
         }
      }
   }

   public static JSONArray getLogtypeIdsArray(JSONArray serverValues) throws Exception {
      DataObject dataObject = LogtypeFieldUtil.getLogtypesDO(false, null);
      JSONArray logTypeIds = new JSONArray();

      for (int i = 0; i < serverValues.length(); i++) {
         Row logtypeRow = dataObject.getRow("ADSLogTypes", new Criteria(Column.getColumn("ADSLogTypes", "SERVER_VALUE"), serverValues.get(i), 0));
         logTypeIds.put(logtypeRow.get("LOGTYPE_ID"));
      }

      return logTypeIds;
   }

   public static boolean isShareSearchDeleteEnabled() throws Exception {
      return !SearchDataFactory.getFeatureAdapter().isEnabled("SEARCH_DELETE_SHARE");
   }

   public static List<Long> convertToLongList(JSONArray jsonArray) {
      List<Long> list = new ArrayList<>();
      if (jsonArray.length() > 0) {
         for (int i = 0; i < jsonArray.length(); i++) {
            list.add(jsonArray.getLong(i));
         }
      }

      return list;
   }

   public static boolean validateSSId(Long sId) throws Exception {
      Long roleId = ((TechnicianAdapter)ObjectFactory.getInstance().getImpl("TECHNICIAN_SELECTOR_IMPL")).getCurrentUserRoleId();
      SelectQuery ssDelegationsQuery = new SelectQueryImpl(Table.getTable("ADSSavedSearchDelegations"));
      ssDelegationsQuery.addSelectColumn(Column.getColumn("ADSSavedSearchDelegations", "*"));
      Criteria criteria = new Criteria(Column.getColumn("ADSSavedSearchDelegations", "USER_ID"), UserHandler.getUserId(), 0)
         .or(new Criteria(Column.getColumn("ADSSavedSearchDelegations", "ROLE_ID"), roleId, 0))
         .and(new Criteria(Column.getColumn("ADSSavedSearchDelegations", "SAVEDSEARCH_ID"), sId, 0));
      ssDelegationsQuery.setCriteria(criteria);
      DataObject dataObject = DBHandler.getPersistenceObject().get(ssDelegationsQuery);
      return !dataObject.isEmpty();
   }
}
