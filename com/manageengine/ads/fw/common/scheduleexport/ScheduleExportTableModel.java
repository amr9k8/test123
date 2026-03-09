package com.manageengine.ads.fw.common.scheduleexport;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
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
import java.util.HashMap;
import java.util.Objects;
import java.util.TimeZone;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class ScheduleExportTableModel extends ClientTableDBModel implements Serializable {
   private static final Logger LOGGER = Logger.getLogger(ScheduleExportTableModel.class.getName());

   @Override
   public void selectColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ExportScheduleConfigurations"));
      selectQuery.addJoin(
         new Join("ExportScheduleConfigurations", "ExportScheduleVsNotificationTemplates", new String[]{"EXPORT_ID"}, new String[]{"EXPORT_ID"}, 1)
      );
      selectQuery.addJoin(
         new Join(
            "ExportScheduleVsNotificationTemplates",
            "ADSNotificationTemplates",
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            new String[]{"NOTIFICATION_TEMPLATE_ID"},
            1
         )
      );
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "SCHEDULE_DISPLAY_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EXPORT_ID"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "EXPORT_FREQUENCY"));
      selectQuery.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "TEMPLATE_NAME"));
      selectQuery.addSelectColumn(Column.getColumn("ExportScheduleConfigurations", "USER_ID"));
      ((ClientTableDBDataAdapter)tableDataAdapter).setSelectQuery(selectQuery);
      super.selectColumnsForTable(requestHandler, tableRequestHandler, tableDataAdapter);
   }

   @Override
   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      boolean isAdmin = false;
      String module = tableRequestHandler.getString("MODULE");
      Criteria criteria = new Criteria(Column.getColumn("ExportScheduleConfigurations", "TABLE_NAME"), module, 0);

      try {
         isAdmin = UserHandler.isAdmin();
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception:: ", (Throwable)var9);
      }

      if (isAdmin) {
         return criteria;
      } else {
         Long userId = null;

         try {
            userId = ObjectFactory.getInstance().getUserAdapter().getUserId();
         } catch (Exception var8) {
            LOGGER.log(Level.SEVERE, "Exception:: ", (Throwable)var8);
         }

         return criteria.and(new Criteria(Column.getColumn("ExportScheduleConfigurations", "USER_ID"), userId, 0));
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
            Long[] userIds = new Long[resultArray.length()];

            for (int i = 0; i < resultArray.length(); i++) {
               JSONObject result = resultArray.getJSONObject(i);
               userIds[i] = result.getLong("ExportScheduleConfigurations_USER_ID");
            }

            JSONArray scheduleIds = new JSONArray();
            String moduleName = "";

            for (int i = 0; i < resultArray.length(); i++) {
               JSONObject result = resultArray.getJSONObject(i);
               if (moduleName.isEmpty()) {
                  moduleName = ScheduleExportUtil.getModuleName(result.getLong("ExportScheduleConfigurations_SCHEDULE_ID"));
               }

               scheduleIds.put(result.getLong("ExportScheduleConfigurations_SCHEDULE_ID"));
            }

            Long[] exportIds = JSONUtil.toLongArray(ScheduleExportUtil.getExportIds(scheduleIds));
            DataObject exportScheduleParamsDO = ScheduleExportUtil.getExportScheduleParamsDO(exportIds);
            JSONObject personalizeSetting = PersonalizeUtil.getPersonalizeSettings(userId);
            SimpleDateFormat dateFormat = new SimpleDateFormat(personalizeSetting.getString("DATE_TIME_FORMAT"));
            HashMap<Long, String> userIdVsFullName = UserHandler.getUserIdVsFullName();

            for (int i = 0; i < resultArray.length(); i++) {
               JSONObject result = resultArray.getJSONObject(i);
               long exportId = result.getLong("ExportScheduleConfigurations_EXPORT_ID");
               long scheduleId = result.getLong("ExportScheduleConfigurations_SCHEDULE_ID");
               Long executionTime = ObjectFactory.getInstance().getScheduler().getNextScheduleTime(scheduleId);
               String timeZone = personalizeSetting.getString("TIME_ZONE");
               TimeZone tz = TimeZone.getTimeZone(timeZone);
               dateFormat.setTimeZone(tz);
               String nextScheduleTime = executionTime != -1L && executionTime != -2L
                  ? dateFormat.format(executionTime)
                  : (executionTime == -1L ? rb.getString("ads.schedule.completed") : rb.getString("ads.common.status.failed"));
               String templateName = result.optString("ADSNotificationTemplates_TEMPLATE_NAME");
               result.put("ADSNotificationTemplates_TEMPLATE_NAME", rb.getString(templateName));
               result.put("ExportScheduleConfigurations_NEXT_SCHEDULE", nextScheduleTime);
               result.put(
                  "ExportScheduleConfigurations_STATUS",
                  Boolean.parseBoolean(
                     Objects.requireNonNull(ScheduleExportUtil.getExportScheduleParamsValue(exportScheduleParamsDO, exportId, "STATUS")).toString()
                  )
               );
               String currUserId = result.optString("ExportScheduleConfigurations_USER_ID");
               String userName = userIdVsFullName.get(Long.parseLong(currUserId));
               result.put("ExportScheduleConfigurations_USER_ID", userName);
               result.put("ExportScheduleConfigurations_EXPORT_FREQUENCY", rb.getString(result.get("ExportScheduleConfigurations_EXPORT_FREQUENCY").toString()));
               result.put("ExportScheduleConfigurations_MODULE", moduleName);
            }

            responseBuilder.setResponse(resultArray);
         }
      } catch (DataAccessException var30) {
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var30);
         throw BaseStatusCode.getBaseStatusCode(7430);
      } catch (Exception var31) {
         LOGGER.log(Level.SEVERE, "Exception occurred", (Throwable)var31);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }
}
