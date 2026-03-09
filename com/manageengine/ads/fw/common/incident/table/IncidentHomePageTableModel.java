package com.manageengine.ads.fw.common.incident.table;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.incident.adapter.IncidentAdapterFactory;
import com.manageengine.ads.fw.common.incident.data.provider.IncidentBasicDataProvider;
import com.manageengine.ads.fw.common.incident.util.IncidentDBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDBDataAdapter;
import com.manageengine.ads.fw.common.table.adapter.ClientTableDataAdapter;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.StringUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IncidentHomePageTableModel extends ClientTableDBModel {
   private static final Logger LOGGER = Logger.getLogger(IncidentHomePageTableModel.class.getName());

   @Override
   public SelectQuery getDefaultSelectQuery() {
      String[] assignToArray = new String[]{"ASSIGN_TO"};
      String[] userIdArray = new String[]{"USER_ID"};
      SelectQuery selectQuery = IncidentDBUtil.getIncidentSelectQuery(null, null);
      selectQuery.removeSelectColumn(Column.getColumn(null, "*"));
      selectQuery.addJoin(new Join("ADSIncidentVsUser", "AaaUser", assignToArray, userIdArray, 1));
      return selectQuery;
   }

   @Override
   protected SortColumn getDefaultSortColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      return new SortColumn(Column.getColumn("ADSIncidents", "CREATED_TIME"), false);
   }

   @Override
   public void selectColumnsForTable(
      ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, ClientTableDataAdapter tableDataAdapter
   ) throws BaseStatusCode, JSONException {
      super.selectColumnsForTable(requestHandler, tableRequestHandler, tableDataAdapter);
      SelectQuery selectQuery = ((ClientTableDBDataAdapter)tableDataAdapter).getSelectQuery();
      Column isCustomizedSeverity = Column.getColumn("ADSIncidentSeverity", "IS_CUSTOMIZED", "ADSIncidentSeverity_IS_CUSTOMIZED");
      Column isCustomizedStatus = Column.getColumn("ADSIncidentStatus", "IS_CUSTOMIZED", "ADSIncidentStatus_IS_CUSTOMIZED");
      selectQuery.addSelectColumn(isCustomizedSeverity);
      selectQuery.addSelectColumn(isCustomizedStatus);
   }

   @Override
   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      Long userId = requestHandler.getUserID();
      boolean isOverallAccessGranted = false;

      try {
         isOverallAccessGranted = IncidentBasicDataProvider.isAccessGrantedForViewingAllIncidents(userId);
      } catch (Exception var6) {
         throw BaseStatusCode.getBaseStatusCode(65535, "ads.incident.error_while_checking_user_access");
      }

      Criteria criteria = null;
      if (!isOverallAccessGranted) {
         criteria = new Criteria(Column.getColumn("ADSIncidentVsUser", "ASSIGN_TO"), userId, 0);
      }

      return criteria;
   }

   @Override
   protected Criteria getFilterCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      Criteria criteria = null;
      String request = requestHandler.getRequestParameter("request");
      if (request != null) {
         try {
            JSONObject requestObj = new JSONObject(request);
            JSONArray filterData = new JSONArray(requestObj.get("filterData").toString());
            if (filterData != null && filterData.length() > 0) {
               for (int i = 0; i < filterData.length(); i++) {
                  String key = filterData.getJSONObject(i).getString("key");
                  JSONArray valueArr = filterData.getJSONObject(i).getJSONArray("value");
                  String[] tableAndColumn = key.split(":");
                  boolean isAssigneeFilter = tableAndColumn[0].equals("ADSIncidentVsUser") && tableAndColumn[1].equals("ASSIGN_TO");
                  if (tableAndColumn.length == 2 && valueArr != null && valueArr.length() > 0) {
                     Object[] valueObjectArray = new Object[valueArr.length()];

                     for (int j = 0; j < valueArr.length(); j++) {
                        Object value = valueArr.getJSONObject(j).get("key");
                        if (isAssigneeFilter && value != null && Long.valueOf(value.toString()) == -1L) {
                           valueObjectArray[j] = null;
                        } else {
                           valueObjectArray[j] = value;
                        }
                     }

                     if (criteria != null) {
                        criteria = criteria.and(Column.getColumn(tableAndColumn[0], tableAndColumn[1]), valueObjectArray, 8);
                     } else {
                        criteria = new Criteria(Column.getColumn(tableAndColumn[0], tableAndColumn[1]), valueObjectArray, 8);
                     }
                  }
               }
            }
         } catch (JSONException var15) {
            LOGGER.log(Level.SEVERE, "Exception while setting filters in criteria : ", (Throwable)var15);
         }
      }

      return criteria;
   }

   @Override
   public JSONArray customizeSearchResults(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, JSONArray resultJsonArray) throws BaseStatusCode {
      ADSResourceBundle adsResourceBundle = null;

      try {
         adsResourceBundle = I18N.getInstance().getBundle(requestHandler.getLocale());
      } catch (Exception var22) {
         throw BaseStatusCode.getBaseStatusCode(1003);
      }

      String isCustomStatus = "ADSIncidentStatus_IS_CUSTOMIZED";
      String isCustomSeverity = "ADSIncidentSeverity_IS_CUSTOMIZED";
      String statusColumn = "ADSIncidentStatus_STATUS";
      String severityColumn = "ADSIncidentSeverity_SEVERITY";
      String assignedUserColumn = "ADSIncidentVsUser_USER_NAME";
      String assignedUserIdColumn = "ADSIncidentVsUser_ASSIGN_TO";
      String dueDateColumn = "ADSIncidents_DUE_DATE";
      String dueDateClass = "ADSIncidents_DUE_DATE_CLASS";
      Long currentTime = System.currentTimeMillis();

      for (int i = 0; i < resultJsonArray.length(); i++) {
         JSONObject resultObj = null;

         try {
            resultObj = resultJsonArray.getJSONObject(i);
            String status = resultObj.optString(statusColumn, null);
            String severity = resultObj.optString(severityColumn, null);
            if (!StringUtil.isNullOrEmpty(status)) {
               if (resultObj.optBoolean(isCustomStatus, false)) {
                  resultObj.put(statusColumn, status);
               } else {
                  resultObj.put(statusColumn, adsResourceBundle.getString(status));
               }
            }

            if (!StringUtil.isNullOrEmpty(severity)) {
               if (resultObj.optBoolean(isCustomSeverity, false)) {
                  resultObj.put(severityColumn, severity);
               } else {
                  resultObj.put(severityColumn, adsResourceBundle.getString(severity));
               }
            }

            String assignedUser = resultObj.optString(assignedUserColumn);
            if (StringUtil.isNullOrEmpty(assignedUser)) {
               resultObj.put(assignedUserColumn, adsResourceBundle.getString("ads.incident.unassigned"));
            } else {
               try {
                  Long assigneeUserId = resultObj.optLong(assignedUserIdColumn);
                  assignedUser = UserHandler.getUserDisplayName(assigneeUserId);
                  resultObj.put(assignedUserColumn, assignedUser);
               } catch (Exception var20) {
                  LOGGER.log(Level.SEVERE, "Error occurred while getting username", (Throwable)var20);
               }
            }

            Long dueDate = resultObj.optLong(dueDateColumn, -1L);
            if (dueDate != -1L && dueDate < currentTime) {
               resultObj.put(dueDateClass, "text-red");
            }

            IncidentAdapterFactory.getIncidentDetailsAdapter().customizeTableData(resultObj, adsResourceBundle, requestHandler.getTimeZone());
         } catch (JSONException var21) {
            LOGGER.log(Level.SEVERE, "Exception while translating row in result array ", (Throwable)var21);
         }
      }

      return resultJsonArray;
   }
}
