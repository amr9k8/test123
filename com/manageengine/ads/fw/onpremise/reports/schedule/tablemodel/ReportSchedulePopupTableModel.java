package com.manageengine.ads.fw.onpremise.reports.schedule.tablemodel;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import org.json.JSONArray;

public class ReportSchedulePopupTableModel extends ClientTableDBModel {
   @Override
   public SelectQuery getDefaultSelectQuery() {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
      selectQuery.addJoin(new Join("ExportScheduleConfigurations", "Schedule", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2));
      selectQuery.addJoin(new Join("ExportScheduleConfigurations", "Task_Input", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2));
      selectQuery.addJoin(new Join("ExportScheduleConfigurations", "FwReportsVsExportSchedule", new String[]{"EXPORT_ID"}, new String[]{"EXPORT_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID", "COMP_EXPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID", "COMP_SCHEDULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("Schedule", "SCHEDULE_ID", "EXPORT_SCHEDULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("Task_Input", "INSTANCE_ID", "EXP_INSTANCE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("Task_Input", "SCHEDULE_TIME", "SCHEDULE_TIME"));
      return selectQuery;
   }

   @Override
   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) {
      Long userId = requestHandler.getUserID();
      Criteria criteria = null;

      try {
         criteria = new Criteria(Column.getColumn("ExportScheduleConfigurations", "TABLE_NAME"), "ADS_SCHEDULED_REPORTS_TABLE", 0);
         criteria = criteria.and(Column.getColumn("FwReportsVsExportSchedule", "REPORT_ID"), tableRequestHandler.getLong("REPORTID"), 0);
         if (!UserHandler.isAdmin(userId)) {
            criteria = criteria.and(new Criteria(Column.getColumn("ExportScheduleConfigurations", "USER_ID"), userId, 0));
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return criteria;
   }

   @Override
   public JSONArray customizeSearchResults(ClientRequestHandler clientRequestHandler, BaseClientTableRequestHandler requestHandler, JSONArray resultJsonArray) throws BaseStatusCode {
      return resultJsonArray;
   }

   @Override
   protected SortColumn getDefaultSortColumn(ClientRequestHandler clientRequestHandler, ClientTableDBRequestHandler requestHandler) {
      return new SortColumn(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_DISPLAY_NAME"), true);
   }

   @Override
   protected Column getDefaultSearchColumn(ClientRequestHandler clientRequestHandler, ClientTableDBRequestHandler requestHandler) {
      return Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_DISPLAY_NAME");
   }
}
