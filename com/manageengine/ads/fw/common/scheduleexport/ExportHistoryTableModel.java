package com.manageengine.ads.fw.common.scheduleexport;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDBDataAdapter;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import java.io.Serializable;
import java.util.Objects;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ExportHistoryTableModel extends ClientTableDBModel implements Serializable {
   @Override
   public void selectColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ExportScheduleHistory"));
      selectQuery.addJoin(new Join("ExportScheduleHistory", "ExportScheduleConfigurations", new String[]{"EXPORT_ID"}, new String[]{"EXPORT_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleHistory", "HISTORY_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleHistory", "EXPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleHistory", "EXPORT_START_TIME"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleHistory", "EXPORT_END_TIME"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleHistory", "DOWNLOAD_PATH"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleHistory", "EXPORT_STATUS"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleHistory", "EXPORT_DETAILS"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "TABLE_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_DISPLAY_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EXPORT_FREQUENCY"));
      ((ClientTableDBDataAdapter)tableDataAdapter).setSelectQuery(selectQuery);
      super.selectColumnsForTable(requestHandler, tableRequestHandler, tableDataAdapter);
   }

   @Override
   public void addSortColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) {
      ((ClientTableDBDataAdapter)tableDataAdapter).addSortColumn(new SortColumn(Column.getColumn("ExportScheduleHistory", "EXPORT_START_TIME"), false));
   }

   @Override
   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      long currentUserId = UserHandler.getUserId();
      boolean isAdmin = false;

      try {
         if (UserHandler.isAdmin(currentUserId)) {
            isAdmin = true;
         }
      } catch (Exception var9) {
         throw new RuntimeException(var9);
      }

      long exportId = tableRequestHandler.getLong("EXPORT_ID");
      Criteria criteria = new Criteria(Column.getColumn("ExportScheduleHistory", "EXPORT_ID"), exportId, 0);
      if (!isAdmin) {
         criteria = criteria.and(new Criteria(Column.getColumn("ExportScheduleConfigurations", "USER_ID"), currentUserId, 0));
      }

      return criteria;
   }

   @Override
   public void postAction(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ResponseBuilder responseBuilder) throws BaseStatusCode {
      try {
         String tableName = tableRequestHandler.getString("TABLE_NAME");
         JSONObject response = responseBuilder.getResponseJson();
         JSONArray resultArray = response.optJSONArray("response");
         if (resultArray == null) {
            throw BaseStatusCode.getBaseStatusCode(7426);
         } else {
            for (int i = 0; i < resultArray.length(); i++) {
               JSONObject result = resultArray.getJSONObject(i);
               if (tableName.equalsIgnoreCase("SCHEDULE_HISTORY_TABLE") && i >= 5) {
                  resultArray.remove(i);
                  i--;
               } else {
                  long statusCode = Long.parseLong(result.get("ExportScheduleHistory_EXPORT_STATUS").toString());
                  JSONObject exportStatus = new JSONObject();
                  exportStatus.put("statusCode", statusCode);
                  exportStatus.put("statusMessage", Objects.requireNonNull(ScheduleExportConstants.ExportStatus.getExportStatus(statusCode)).exportStatus);
                  result.put("ExportScheduleHistory_TABLE_NAME", tableName);
                  result.put("ExportScheduleHistory_EXPORT_STATUS", exportStatus);
               }
            }

            responseBuilder.setResponse(resultArray);
         }
      } catch (BaseStatusCode var12) {
         throw var12;
      } catch (Exception var13) {
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }
}
