package com.manageengine.ads.fw.db.backup;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDBDataAdapter;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.constants.SearchType;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.QueryUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class BackupHistoryModel extends ClientTableDBModel {
   private static Logger logger = Logger.getLogger(BackupHistoryModel.class.getName());

   @Override
   public void selectColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSBackupDBAudit"));
      ((ClientTableDBDataAdapter)tableDataAdapter).setSelectQuery(selectQuery);
      super.selectColumnsForTable(requestHandler, tableRequestHandler, tableDataAdapter);
   }

   @Override
   public void addSearchCriteria(
      ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler, ClientTableDBDataAdapter tableDBDataAdapter, SearchType searchType
   ) throws IllegalAccessError {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(UserHandler.getLoginId());
         JSONObject searchRequest = new JSONObject(tableRequestHandler.getString("SEARCH"));
         JSONArray searchData = searchRequest.getJSONArray("SEARCH_DATA");
         Criteria searchCriteria = null;

         for (int i = 0; i < searchData.length(); i++) {
            JSONObject currCondition = searchData.getJSONObject(i);
            String columnId = currCondition.optString("ID", null);
            String searchValue = currCondition.optString("VALUE", null);
            searchValue = QueryUtil.mickeyCriteriaEscape(searchValue, "*", "?");
            if (!searchValue.isEmpty()) {
               Integer firstOcc = columnId.indexOf("_");
               String tableName = columnId.substring(0, firstOcc);
               String searchColumn = columnId.substring(firstOcc + 1, columnId.length());
               if (searchColumn.contains("STATUS")) {
                  if (StringUtils.containsIgnoreCase(rb.getString("ads.admin.autobackup.status.success"), searchValue)) {
                     searchValue = String.valueOf(1);
                  } else if (StringUtils.containsIgnoreCase(rb.getString("ads.admin.autobackup.status.failed"), searchValue)) {
                     searchValue = String.valueOf(2);
                  } else if (StringUtils.containsIgnoreCase(rb.getString("ads.admin.autobackup.status.halted"), searchValue)) {
                     searchValue = String.valueOf(4);
                  } else if (StringUtils.containsIgnoreCase(rb.getString("ads.admin.autobackup.status.unsupported_db"), searchValue)) {
                     searchValue = String.valueOf(5);
                  } else if (StringUtils.containsIgnoreCase(rb.getString("ads.admin.autobackup.status.backup_running"), searchValue)) {
                     searchValue = String.valueOf(3);
                  }
               }

               searchCriteria = DBUtil.andCriteria(searchCriteria, new Criteria(Column.getColumn(tableName, searchColumn), searchValue, 12, false));
            }
         }

         searchCriteria = DBUtil.andCriteria(searchCriteria, new Criteria(Column.getColumn("ADSBackupDBAudit", "PRODUCT_ID"), CommonUtil.getProductId(), 0));
         tableDBDataAdapter.addCriteria(searchCriteria);
      } catch (BaseStatusCode var16) {
         logger.log(Level.SEVERE, "Exception while search Criteria. BaseStatusCode", (Throwable)var16);
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Exception while search Criteria", var17.getMessage());
      }
   }
}
