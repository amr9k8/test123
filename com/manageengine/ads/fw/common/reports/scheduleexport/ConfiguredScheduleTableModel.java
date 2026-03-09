package com.manageengine.ads.fw.common.reports.scheduleexport;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDBDataAdapter;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.PersonalizeUtil;
import java.io.Serializable;
import java.text.SimpleDateFormat;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ConfiguredScheduleTableModel extends ClientTableDBModel implements Serializable {
   private static final Logger LOGGER = Logger.getLogger(ConfiguredScheduleTableModel.class.getName());

   @Override
   public void selectColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
      selectQuery.addJoin(new Join("ExportScheduleConfigurations", "FwReportsVsExportSchedule", new String[]{"EXPORT_ID"}, new String[]{"EXPORT_ID"}, 2));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_DISPLAY_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EXPORT_FREQUENCY"));
      selectQuery.addSelectColumn(Column.getColumn("FwReportsVsExportSchedule", "REPORT_ID"));
      ((ClientTableDBDataAdapter)tableDataAdapter).setSelectQuery(selectQuery);
      super.selectColumnsForTable(requestHandler, tableRequestHandler, tableDataAdapter);
   }

   @Override
   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      long reportId = tableRequestHandler.getLong("REPORT_ID");
      Criteria criteria = new Criteria(Column.getColumn("FwReportsVsExportSchedule", "REPORT_ID"), reportId, 0);
      boolean isAdmin = false;

      try {
         isAdmin = UserHandler.isAdmin();
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception:: ", (Throwable)var9);
      }

      if (isAdmin) {
         return criteria;
      } else {
         try {
            Long userId = ObjectFactory.getInstance().getUserAdapter().getUserId();
            criteria = criteria.and(new Criteria(Column.getColumn("ExportScheduleConfigurations", "USER_ID"), userId, 0));
         } catch (Exception var8) {
            LOGGER.log(Level.SEVERE, "Exception:: ", (Throwable)var8);
         }

         return criteria;
      }
   }

   @Override
   public void postAction(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ResponseBuilder responseBuilder) throws BaseStatusCode {
      try {
         long userId = requestHandler.getUserID();
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         JSONObject response = responseBuilder.getResponseJson();
         JSONArray resultArray = response.optJSONArray("response");
         if (resultArray != null) {
            JSONArray scheduleids = new JSONArray();

            for (int i = 0; i < resultArray.length(); i++) {
               JSONObject result = resultArray.getJSONObject(i);
               scheduleids.put(result.getLong("ExportScheduleConfigurations_SCHEDULE_ID"));
            }

            Long[] scheduleIds = JSONUtil.toLongArray(scheduleids);
            SelectQuery sql = new SelectQueryImpl(Table.getTable("ExportScheduleParams"));
            sql.addJoin(new Join("ExportScheduleParams", "ExportScheduleConfigurations", new String[]{"EXPORT_ID"}, new String[]{"EXPORT_ID"}, 2));
            sql.addSelectColumn(Column.getColumn("ExportScheduleParams", "*"));
            Criteria crit = new Criteria(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID"), scheduleIds, 8);
            sql.setCriteria(crit);
            JSONObject personalizeSetting = PersonalizeUtil.getPersonalizeSettings(userId);
            SimpleDateFormat dateFormat = new SimpleDateFormat(personalizeSetting.getString("DATE_TIME_FORMAT"));

            for (int i = 0; i < resultArray.length(); i++) {
               JSONObject result = resultArray.getJSONObject(i);
               long scheduleId = result.getLong("ExportScheduleConfigurations_SCHEDULE_ID");
               Long executionTime = ObjectFactory.getInstance().getScheduler().getNextScheduleTime(scheduleId);
               String nextScheduleTime = executionTime != -1L ? dateFormat.format(executionTime) : "COMPLETED";
               result.put("ExportScheduleConfigurations_NEXT_SCHEDULE", nextScheduleTime);
               result.put("ExportScheduleConfigurations_EXPORT_FREQUENCY", rb.getString(result.get("ExportScheduleConfigurations_EXPORT_FREQUENCY").toString()));
            }

            responseBuilder.setResponse(resultArray);
         }
      } catch (Exception var21) {
         LOGGER.log(Level.SEVERE, "Exception occurred: ", (Throwable)var21);
         throw BaseStatusCode.getBaseStatusCode(7430);
      }
   }
}
