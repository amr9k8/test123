package com.manageengine.ads.fw.incident.imworkflow;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.time.FastDateFormat;
import org.json.JSONArray;
import org.json.JSONObject;

public class IMWorkflowStatusTableModal extends ClientTableDBModel {
   private static final Logger LOGGER = Logger.getLogger(IMWorkflowStatusTableModal.class.getName());

   @Override
   public SelectQuery getDefaultSelectQuery() {
      String[] templateId = new String[]{"TEMPLATE_ID"};
      SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ADSIMExecution"));
      selectQuery.addJoin(new Join("ADSIMExecution", "ADSIMDataTemplate", templateId, templateId, 2));
      return selectQuery;
   }

   @Override
   protected SortColumn getDefaultSortColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      return new SortColumn(Column.getColumn("ADSIMExecution", "MODIFIED_TIME"), false);
   }

   @Override
   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      Criteria criteria = null;

      try {
         Long userId = requestHandler.getUserID();
         if (!IMUtil.isAuthorised("", userId)) {
            throw BaseStatusCode.getBaseStatusCode(7426);
         }

         JSONArray executionId = tableRequestHandler.getJSONArray("EXECUTION_ID_LIST");
         if (executionId != null && executionId.length() > 0) {
            criteria = new Criteria(Column.getColumn("ADSIMExecution", "EXECUTION_ID"), JSONUtil.getObjectArray(executionId), 8);
         }

         if (!UserHandler.isAdmin()) {
            Criteria userCriteria = new Criteria(Column.getColumn("ADSIMDataTemplate", "CREATED_BY"), AuthUtil.getUserCredential().getUserId(), 0);
            userCriteria = userCriteria.or(new Criteria(Column.getColumn("ADSIMDataTemplate", "IS_DEFAULT"), true, 0));
            criteria = criteria.and(userCriteria);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.INFO, "Exception occurred in IMWorkflowStatusTableModal.getDefaultCriteria : ", (Throwable)var7);
      }

      return criteria;
   }

   @Override
   protected Column getKeyBasedSearchConditionColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      return Column.getColumn("ADSIMDataTemplate", "IS_DEFAULT");
   }

   @Override
   public JSONArray customizeSearchResults(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, JSONArray resultJsonArray) throws BaseStatusCode {
      JSONArray resultArr = new JSONArray();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(requestHandler.getRequest());

         for (int i = 0; i < resultJsonArray.length(); i++) {
            JSONObject resultObj = null;
            resultObj = resultJsonArray.getJSONObject(i);
            Long time = resultObj.getLong("ADSIMExecution_MODIFIED_TIME");
            FastDateFormat format = FastDateFormat.getInstance(requestHandler.getDateFormat(), requestHandler.getTimeZone());
            resultObj.put("ADSIMExecution_MODIFIED_TIME", format.format(time));
            boolean isDefault = resultObj.getBoolean("ADSIMDataTemplate_IS_DEFAULT");
            if (isDefault) {
               resultObj.put(
                  "ADSIMDataTemplate_TEMPLATE_NAME",
                  I18N.getInstance().getBundle(requestHandler.getLocale()).getString(resultObj.optString("ADSIMDataTemplate_TEMPLATE_NAME"))
               );
            }

            int status = resultObj.getInt("ADSIMExecution_STATUS");
            status = status != 1 && status != 2 ? 3 : status;
            JSONObject statusJson = new JSONObject();
            statusJson.put("STATUS_VALUE", status);
            statusJson.put("STATUS_MESSAGE", IMUtil.getExecutionStatusMsg(status, rb));
            statusJson.put("STATUS_CLASS", IMUtil.execStatusVsIconClass.get(status));
            resultObj.put("ADSIMExecution_STATUS_MSG", statusJson);
            resultArr.put(resultObj);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.INFO, "Exception occurred in IMWorkflowStatusTableModal.customizeSearchResults : ", (Throwable)var13);
      }

      return resultArr;
   }
}
