package com.manageengine.ads.fw.common.technicianaudit;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.export.itext.ExportDataList;
import com.manageengine.ads.fw.common.technicianaudit.adapter.OperationAdapter;
import com.manageengine.ads.fw.common.technicianaudit.adapter.TechnicianAuditAdapter;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.MethodUtil;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class TechnicianAuditHandler {
   private static final Logger LOGGER = Logger.getLogger(TechnicianAuditHandler.class.getName());
   private static TechnicianAuditAdapter technicianAuditAdapter = null;
   private static Boolean isTechnicianAuditEnabled = null;
   private static JSONObject apiVsActions = null;
   private static JSONObject operationAdapterCache = new JSONObject();
   private static JSONObject additionalConfig = null;

   public static TechnicianAuditAdapter getTechnicianAuditAdapter() {
      if (technicianAuditAdapter == null) {
         try {
            technicianAuditAdapter = (TechnicianAuditAdapter)ObjectFactory.getInstance().getImpl("TECHNICIAN_AUDIT_IMPL_CLASS");
         } catch (Exception var1) {
            LOGGER.log(Level.SEVERE, "Exception while getting TechnicianAuditImpl class", (Throwable)var1);
         }
      }

      return technicianAuditAdapter;
   }

   private static JSONObject getApiVsActions() {
      if (apiVsActions == null) {
         try {
            loadApiVsActions();
         } catch (Exception var1) {
            LOGGER.log(Level.SEVERE, "Exception while loading api vs actions", (Throwable)var1);
            return null;
         }
      }

      return apiVsActions;
   }

   private static void loadApiVsActions() throws Exception {
      LOGGER.log(Level.INFO, "Going to load apiVsActions");
      apiVsActions = new JSONObject();
      SelectQueryImpl actionSelectQuery = getActionSelectQuery();
      DataObject actionsDO = DBHandler.getPersistenceObject().get(actionSelectQuery);
      SelectQueryImpl apiSelectQuery = new SelectQueryImpl(new Table("ADSProductAPIs"));
      apiSelectQuery.addJoin(new Join("ADSProductAPIs", "ADSActionVsAPI", new String[]{"API_ID"}, new String[]{"API_ID"}, 2));
      apiSelectQuery.addSelectColumn(Column.getColumn("ADSProductAPIs", "API_ID"));
      apiSelectQuery.addSelectColumn(Column.getColumn("ADSProductAPIs", "API_URL"));
      apiSelectQuery.addSelectColumn(Column.getColumn("ADSProductAPIs", "MTCALL_NAME"));
      apiSelectQuery.addSelectColumn(Column.getColumn("ADSProductAPIs", "MTCALL_VALUE"));
      DataObject apisDO = DBHandler.getPersistenceObject().get(apiSelectQuery);
      SelectQueryImpl moduleSelectQuery = new SelectQueryImpl(new Table("ADSTechnicianAuditModules"));
      moduleSelectQuery.addJoin(
         new Join("ADSTechnicianAuditModules", "ADSTechnicianAuditModuleVsActions", new String[]{"MODULE_ID"}, new String[]{"MODULE_ID"}, 2)
      );
      moduleSelectQuery.addSelectColumn(Column.getColumn("ADSTechnicianAuditModules", "*"));
      DataObject modulesDO = DBHandler.getPersistenceObject().get(moduleSelectQuery);
      Iterator<?> actionIterator = actionsDO.getRows("ADSActions");

      while (actionIterator.hasNext()) {
         Row actionRow = (Row)actionIterator.next();
         Long actionId = (Long)actionRow.get("ACTION_ID");
         Long moduleId = (Long)actionsDO.getRow(
               "ADSTechnicianAuditModuleVsActions", new Criteria(Column.getColumn("ADSTechnicianAuditModuleVsActions", "ACTION_ID"), actionId, 0)
            )
            .get("MODULE_ID");
         Long apiId = (Long)actionsDO.getRow("ADSActionVsAPI", new Criteria(Column.getColumn("ADSActionVsAPI", "ACTION_ID"), actionId, 0)).get("API_ID");
         Row actionTypeRow = actionsDO.getRow("ADSActionTypes", new Criteria(Column.getColumn("ADSActionTypes", "TYPE_ID"), actionRow.get("ACTION_TYPE_ID"), 0));
         String actionType = (String)actionTypeRow.get("TYPE_NAME");
         Row apiRow = apisDO.getRow("ADSProductAPIs", new Criteria(Column.getColumn("ADSProductAPIs", "API_ID"), apiId, 0));
         Row moduleRow = modulesDO.getRow("ADSTechnicianAuditModules", new Criteria(Column.getColumn("ADSTechnicianAuditModules", "MODULE_ID"), moduleId, 0));
         Iterator<?> paramIterator = actionsDO.getRows(
            "ADSTechnicianAuditActionParams", new Criteria(Column.getColumn("ADSTechnicianAuditActionParams", "ACTION_ID"), actionId, 0)
         );
         Iterator<?> statusIterator = actionsDO.getRows(
            "ADSTechnicianAuditActionStatus", new Criteria(Column.getColumn("ADSTechnicianAuditActionStatus", "ACTION_ID"), actionId, 0)
         );
         String uri = (String)apiRow.get("API_URL");
         JSONObject operation = formOperationObject(actionType, apiRow, moduleRow, actionRow, paramIterator, statusIterator);
         JSONArray operations = apiVsActions.optJSONArray(uri);
         if (operations == null) {
            apiVsActions.put(uri, new JSONArray().put(operation));
         } else {
            operations.put(operation);
         }
      }

      LOGGER.log(Level.INFO, "Loaded apiVsActions: {0}", new Object[]{apiVsActions.length()});
   }

   public static SelectQueryImpl getActionSelectQuery() {
      SelectQueryImpl actionSelectQuery = new SelectQueryImpl(new Table("ADSActionTypes"));
      actionSelectQuery.addSelectColumn(Column.getColumn(null, "*"));
      actionSelectQuery.addJoin(new Join("ADSActionTypes", "ADSActions", new String[]{"TYPE_ID"}, new String[]{"ACTION_TYPE_ID"}, 2));
      actionSelectQuery.addJoin(new Join("ADSActions", "ADSActionVsAPI", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 2));
      actionSelectQuery.addJoin(new Join("ADSActions", "ADSTechnicianAuditModuleVsActions", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 2));
      actionSelectQuery.addJoin(new Join("ADSActions", "ADSTechnicianAuditActionParams", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 1));
      actionSelectQuery.addJoin(new Join("ADSActions", "ADSTechnicianAuditActionStatus", new String[]{"ACTION_ID"}, new String[]{"ACTION_ID"}, 1));
      return actionSelectQuery;
   }

   public static JSONObject formOperationObject(
      String actionType, Row apiRow, Row moduleRow, Row actionRow, Iterator<?> paramIterator, Iterator<?> statusIterator
   ) throws JSONException {
      JSONObject operation = new JSONObject();
      operation.put("ACTION", actionType);
      operation.put("OPERATION_PARAM_KEY", apiRow.get("MTCALL_NAME"));
      operation.put("OPERATION_PARAM_VALUE", apiRow.get("MTCALL_VALUE"));
      operation.put("MODULE", moduleRow.get("MODULE_NAME"));
      operation.put("HANDLER_CLASS_NAME", moduleRow.get("HANDLER_CLASS_NAME"));
      operation.put("OPERATION_NAME", actionRow.get("ACTION_NAME"));
      JSONArray paramArr = new JSONArray();

      while (paramIterator.hasNext()) {
         Row paramRow = (Row)paramIterator.next();
         JSONObject param = new JSONObject();
         param.put("PARAM_NAME", paramRow.get("PARAM_NAME"));
         param.put("REQUEST_PARAM_NAMES", paramRow.get("REQUEST_PARAM_NAMES"));
         param.put("METHOD", paramRow.get("METHOD"));
         param.put("METHOD_ARGS", paramRow.get("METHOD_ARGS"));
         param.put("IS_INSTANCE_METHOD", paramRow.get("IS_INSTANCE_METHOD"));
         paramArr.put(param);
      }

      operation.put("PARAMS", paramArr);
      JSONArray statusArr = new JSONArray();

      while (statusIterator.hasNext()) {
         Row statusRow = (Row)statusIterator.next();
         JSONObject status = new JSONObject();
         status.put("STATUS", statusRow.get("STATUS"));
         status.put("RESPONSE_KEY", statusRow.get("RESPONSE_KEY"));
         status.put("RESPONSE_VALUE", statusRow.get("RESPONSE_VALUE"));
         status.put("STATUS_MESSAGE", statusRow.get("STATUS_MESSAGE"));
         statusArr.put(status);
      }

      operation.put("STATUS", statusArr);
      return operation;
   }

   public static boolean isTechnicianAuditEnabled() {
      if (isTechnicianAuditEnabled == null) {
         isTechnicianAuditEnabled = Boolean.parseBoolean(ObjectFactory.getServiceProperty("ads.technician_audit.enabled", Boolean.FALSE.toString()));
      }

      return isTechnicianAuditEnabled;
   }

   public static void indexAuditLog(HttpServletRequest request, JSONObject log) {
      if (isTechnicianAuditEnabled()) {
         getTechnicianAuditAdapter().indexAuditLog(request, log);
      }
   }

   public static JSONObject getAuditLog(TechnicianAuditLog auditLog) {
      JSONObject log = new JSONObject();

      try {
         log.put("module", auditLog.getModule());
         log.put("operation", auditLog.getOperation());
         log.put("action", auditLog.getAction());
         log.put("status", auditLog.getStatus());
         log.put("oldvalue", auditLog.getOldValue());
         log.put("newvalue", auditLog.getNewValue());
         log.put("message", auditLog.getMessage());
         log.put("time", auditLog.getTime());
         log.put("processtime", auditLog.getProcessTime());
      } catch (JSONException var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting auditLog", (Throwable)var3);
      }

      return log;
   }

   public static JSONObject getAuditLog(TechnicianAuditLog auditLog, JSONObject additionalParams) {
      JSONObject log = getAuditLog(auditLog);

      try {
         if (getAdditionalConfig().optBoolean("uppercaseKeys")) {
            JSONObject result = new JSONObject();

            for (String key : log.keySet()) {
               result.put(key.toUpperCase(), log.get(key));
            }

            log = result;
         }

         if (additionalParams != null) {
            Iterator<String> iterator = additionalParams.keys();

            while (iterator.hasNext()) {
               String key = iterator.next();
               String value = additionalParams.optString(key);
               if (getAdditionalConfig().optBoolean("removeEscapeChar", true)) {
                  value = value.replaceAll("(?<!\\\\\\\\)(\\\\)(?![A-Za-z0-9])", "");
               }

               log.put(key, value);
            }
         }
      } catch (JSONException var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting auditLog", (Throwable)var6);
      }

      return log;
   }

   public static ExportDataList getExportDataList(JSONObject exportDetails) throws Exception {
      return getTechnicianAuditAdapter().getExportDataList(exportDetails);
   }

   public static boolean handlePreAudit() {
      return getTechnicianAuditAdapter().handlePreAudit();
   }

   public static void handlePostAudit() {
      getTechnicianAuditAdapter().handlePostAudit();
   }

   public static JSONObject getTechnicianDetails() throws Exception {
      JSONObject technicianDetails = new JSONObject();
      JSONArray userRoles = UserHandler.getAllUserRoles();
      JSONArray usersInfo = UserHandler.getAllUsersInfo();
      technicianDetails.put("USER_ROLES", userRoles);
      technicianDetails.put("USERS_INFO", usersInfo);
      return technicianDetails;
   }

   public static JSONArray getOperationsForURI(String uri) {
      return getApiVsActions().optJSONArray(uri);
   }

   public static void ignoreCurrentOperation(HttpServletRequest request) {
      request.setAttribute("ignoreCurrentOperation", Boolean.TRUE.toString());
   }

   public static void handleOperation(
      HttpServletRequest request, HttpServletResponse response, JSONObject auditOperationJSON, JSONObject additionalParams, boolean isOperationCompleted
   ) {
      try {
         String adapterClassName = auditOperationJSON.optString("HANDLER_CLASS_NAME");
         OperationAdapter operationAdapter = getAdapterInstance(adapterClassName);
         if (operationAdapter != null) {
            if (isOperationCompleted) {
               operationAdapter.handlePostOperation(request, response, auditOperationJSON, additionalParams);
            } else {
               operationAdapter.handlePreOperation(request, response, auditOperationJSON, additionalParams);
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Exception while executing adapter method", (Throwable)var7);
      }
   }

   private static OperationAdapter getAdapterInstance(String clasName) {
      OperationAdapter operationAdapter = null;

      try {
         if (operationAdapterCache.has(clasName)) {
            return (OperationAdapter)operationAdapterCache.get(clasName);
         }

         operationAdapter = (OperationAdapter)Class.forName(clasName).newInstance();
         operationAdapterCache.put(clasName, operationAdapter);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting auditAdapter", (Throwable)var3);
      }

      return operationAdapter;
   }

   private static JSONObject getAdditionalConfig() {
      if (additionalConfig == null) {
         additionalConfig = new JSONObject();
         getTechnicianAuditAdapter().loadAdditionalConfig(additionalConfig);
      }

      return additionalConfig;
   }

   public static Object executeStaticMethod(String className, String methodName, Object arg) throws Exception {
      return arg == null
         ? MethodUtil.executeStaticMethod(className, methodName)
         : MethodUtil.executeStaticMethod(className, methodName, new Class[]{Object.class}, new Object[]{arg});
   }

   public static Object executeInstanceMethod(Class<?> additionalParamsClass, Object additionalParamsInstance, String methodName, Object arg) throws Exception {
      return arg == null
         ? additionalParamsClass.getDeclaredMethod(methodName).invoke(additionalParamsInstance)
         : additionalParamsClass.getDeclaredMethod(methodName, Object.class).invoke(additionalParamsInstance, arg);
   }
}
