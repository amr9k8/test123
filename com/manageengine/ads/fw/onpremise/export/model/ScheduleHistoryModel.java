package com.manageengine.ads.fw.onpremise.export.model;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDBDataAdapter;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import java.util.TimeZone;
import org.json.JSONException;

public class ScheduleHistoryModel extends ClientTableDBModel {
   @Override
   public void selectColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ExportScheduleHistory"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleHistory", "EXPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleHistory", "HISTORY_ID"));
      ((ClientTableDBDataAdapter)tableDataAdapter).setSelectQuery(selectQuery);
      super.selectColumnsForTable(requestHandler, tableRequestHandler, tableDataAdapter);
   }

   @Override
   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) {
      Criteria criteria = null;
      if (tableRequestHandler.containsParameter("EXPORT_ID")) {
         criteria = new Criteria(Column.getColumn("ExportScheduleHistory", "EXPORT_ID"), tableRequestHandler.getOptLong("EXPORT_ID", null), 0);
      }

      return criteria;
   }

   @Override
   protected SortColumn getDefaultSortColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) {
      return new SortColumn(Column.getColumn("ExportScheduleHistory", "EXPORT_END_TIME"), false);
   }

   @Override
   public ClientTableDataAdapter loadAdapter(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler) throws BaseStatusCode {
      return new ClientTableDBDataAdapter(
         tableRequestHandler.getTableIdentifier(),
         requestHandler.getLocale(),
         TimeZone.getTimeZone(tableRequestHandler.getString("TIME_ZONE_STRING")),
         requestHandler.getDateFormat()
      );
   }
}
