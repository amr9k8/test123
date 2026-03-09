package com.manageengine.ads.fw.common.notificationtemplates;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DerivedColumn;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.response.ResponseBuilder;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDBDataAdapter;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.constants.SearchType;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.StringUtil;
import java.util.Hashtable;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class NotificationTemplateDataModel extends ClientTableDBModel {
   private static final Logger LOGGER = Logger.getLogger(NotificationTemplateDataModel.class.getName());

   @Override
   public void selectColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
      SelectQuery query = new SelectQueryImpl(Table.getTable("ADSNotificationTemplates"));
      query.addJoin(new Join("ADSNotificationTemplates", "ADSNotificationTemplatesModules", new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 1));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "TEMPLATE_NAME"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "TEMPLATE_DESCRIPTION"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_MODE"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "MODULE_ID"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "CREATED_BY_USER_ID"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "MODIFIED_BY_USER_ID"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "CREATION_TIME_IN_MILLIS"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "MODIFIED_TIME_IN_MILLIS"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplates", "IS_DEFAULT"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesModules", "MODULE_DISPLAY_NAME"));
      query.addSelectColumn(Column.getColumn("ADSNotificationTemplatesModules", "MODULE_NAME"));
      ((ClientTableDBDataAdapter)tableDataAdapter).setSelectQuery(query);
      super.selectColumnsForTable(requestHandler, tableRequestHandler, tableDataAdapter);
   }

   @Override
   public Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      Long userId = null;

      try {
         userId = ObjectFactory.getInstance().getUserAdapter().getUserId();
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception in getting UserID from adapter:: ", (Throwable)var7);
      }

      Criteria userCriteria = null;
      SelectQuery subQuery = new SelectQueryImpl(Table.getTable("ADSNotificationTemplatesShare"));
      subQuery.addSelectColumn(Column.getColumn("ADSNotificationTemplatesShare", "NOTIFICATION_TEMPLATE_ID"));
      subQuery.setCriteria(new Criteria(Column.getColumn("ADSNotificationTemplatesShare", "SHARED_USER_ID"), userId, 0));
      DerivedColumn sharedTemplateIds = new DerivedColumn("TEMPLATE_ID_1", subQuery);
      userCriteria = new Criteria(Column.getColumn("ADSNotificationTemplates", "CREATED_BY_USER_ID"), null, 0);
      userCriteria = userCriteria.or(
         new Criteria(Column.getColumn("ADSNotificationTemplates", "SHARE_TYPE"), NotificationTemplatesConstants.ShareType.ALL.getValue(), 0)
      );
      userCriteria = userCriteria.or(
         new Criteria(Column.getColumn("ADSNotificationTemplates", "NOTIFICATION_TEMPLATE_ID"), sharedTemplateIds, 8)
            .and(new Criteria(Column.getColumn("ADSNotificationTemplates", "SHARE_TYPE"), NotificationTemplatesConstants.ShareType.RESTRICTED.getValue(), 0))
      );
      return userCriteria.or(new Criteria(Column.getColumn("ADSNotificationTemplates", "CREATED_BY_USER_ID"), userId, 0));
   }

   @Override
   public void addSearchCriteria(
      ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler, ClientTableDBDataAdapter emberTableAdapter, SearchType searchType
   ) throws IllegalAccessError, JSONException {
      try {
         JSONObject searchRequest = tableRequestHandler.getTableIdentifier().getRequest();
         JSONArray searchData = new JSONObject(searchRequest.getString("SEARCH")).getJSONArray("SEARCH_DATA");
         Criteria searchCriteria = null;

         for (int i = 0; i < searchData.length(); i++) {
            JSONObject currCondition = searchData.getJSONObject(i);
            String columnId = currCondition.optString("ID", null);
            String value = currCondition.optString("VALUE", null);
            if (columnId.equals("ADSNotificationTemplatesModules_MODULE_DISPLAY_NAME")) {
               if (!value.equalsIgnoreCase("-1")) {
                  searchCriteria = DBUtil.andCriteria(
                     searchCriteria, new Criteria(Column.getColumn("ADSNotificationTemplatesModules", "MODULE_NAME"), value, 0, false)
                  );
               }
            } else {
               Integer firstOcc = columnId.indexOf("_");
               String tableName = columnId.substring(0, firstOcc);
               String columnName = columnId.substring(firstOcc + 1, columnId.length());
               searchCriteria = DBUtil.andCriteria(
                  searchCriteria, new Criteria(Column.getColumn(tableName, columnName), StringUtil.formatCriteriaValue(value), 12, false)
               );
            }
         }

         emberTableAdapter.addCriteria(searchCriteria);
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception while search Criteria", (Throwable)var15);
      }
   }

   @Override
   public void postAction(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ResponseBuilder responseBuilder) throws BaseStatusCode {
      try {
         JSONObject response = responseBuilder.getResponseJson();
         Hashtable params = NotificationTemplatesUtil.getNotificationTemplatesParams();
         JSONArray resultArray = response.optJSONArray("response");

         for (int i = 0; i < resultArray.length(); i++) {
            JSONObject result = resultArray.getJSONObject(i);
            result.put("ACTIONS_ENABLED", true);
            if (params != null) {
               Boolean dontShowShareOption = Boolean.parseBoolean((String)params.get("DONT_SHOW_SHARE_SETTINGS"));
               Boolean dontShowCopyOption = Boolean.parseBoolean((String)params.get("DONT_SHOW_COPY_SETTINGS"));
               result.put("DONT_SHOW_SHARE_SETTINGS", dontShowShareOption);
               result.put("DONT_SHOW_COPY_SETTINGS", dontShowCopyOption);
            }
         }

         responseBuilder.setResponse(resultArray);
      } catch (NullPointerException var11) {
         throw BaseStatusCode.getBaseStatusCode(3001);
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception in NotificationTemplate DataModel Post Action", (Throwable)var12);
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }
}
