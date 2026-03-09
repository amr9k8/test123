package com.manageengine.ads.fw.onpremise.compliance.schedule.table.model;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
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
import com.manageengine.ads.fw.common.user.UserHandler;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;

public class ComplianceScheduleDataHandler extends ClientTableDBModel {
   private static final Logger LOGGER = Logger.getLogger(ComplianceScheduleDataHandler.class.getName());

   @Override
   public void selectColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
      selectQuery.addJoin(new Join("ExportScheduleConfigurations", "Schedule", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2));
      selectQuery.addJoin(new Join("ExportScheduleConfigurations", "Task_Input", new String[]{"SCHEDULE_ID"}, new String[]{"SCHEDULE_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID", "COMP_EXPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID", "COMP_SCHEDULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("Schedule", "SCHEDULE_ID", "EXPORT_SCHEDULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("Task_Input", "INSTANCE_ID", "EXP_INSTANCE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("Task_Input", "SCHEDULE_TIME", "SCHEDULE_TIME"));
      ((ClientTableDBDataAdapter)tableDataAdapter).setSelectQuery(selectQuery);
      super.selectColumnsForTable(requestHandler, tableRequestHandler, tableDataAdapter);
   }

   @Override
   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) {
      Long userId = requestHandler.getUserID();
      Criteria criteria = new Criteria(Column.getColumn("ExportScheduleConfigurations", "TABLE_NAME"), "COMPLIANCE_SCHEDULE", 0);

      try {
         if (!UserHandler.isAdmin(userId)) {
            criteria = criteria.and(new Criteria(Column.getColumn("ExportScheduleConfigurations", "USER_ID"), userId, 0));
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting default criteria ", (Throwable)var6);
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
