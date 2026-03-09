package com.manageengine.ads.fw.common.incident.data.updater;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.incident.adapter.IncidentAdapterFactory;
import com.manageengine.ads.fw.common.incident.data.repository.IncidentActivityRepository;
import com.manageengine.ads.fw.common.incident.data.validator.IncidentDataValidator;
import com.manageengine.ads.fw.common.incident.util.IncidentDBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IncidentBasicDataUpdater {
   private static final Logger LOGGER = Logger.getLogger(IncidentBasicDataUpdater.class.getName());

   public static boolean isAccessGrantedForEditIncident(Long userID, Long incidentId) {
      try {
         return IncidentAdapterFactory.getIncidentUtilAdapter().isAccessGrantedForEditIncident(userID, incidentId);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting access info for an incident : ", (Throwable)var3);
         return false;
      }
   }

   public static boolean isAccessGrantedToDeleteIncidents(Long userID, Long[] incidentIds) {
      try {
         return IncidentAdapterFactory.getIncidentUtilAdapter().isAccessGrantedToDeleteIncidents(userID, incidentIds);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getting access info for an incident : ", (Throwable)var3);
         return false;
      }
   }

   public static JSONObject updateIncidentDetails(Long incidentId, Long userID, JSONObject updateJSON, Locale locale) throws BaseStatusCode, DataAccessException {
      JSONObject updatedJSONObject = new JSONObject();
      if (updateJSON != null && updateJSON.length() > 0) {
         JSONArray updateData = new JSONArray();
         if (updateJSON.has("UPDATED_DATA")) {
            updateData = updateJSON.getJSONArray("UPDATED_DATA");
         } else {
            updateData.put(updateJSON);
         }

         for (int i = 0; i < updateData.length(); i++) {
            JSONObject updateJSONData = updateData.getJSONObject(i);
            String updateKey = updateJSONData.getString("KEY");
            StringBuilder activityName = new StringBuilder(IncidentActivityRepository.IncidentActivities.UPDATE.name());
            activityName.append(IncidentActivityRepository.getInstance().getIncidentActivityKeySeparator());
            activityName.append(updateKey);
            ADSResourceBundle adsResourceBundle = null;

            try {
               adsResourceBundle = I18N.getInstance().getBundle(locale);
            } catch (Exception var23) {
               throw BaseStatusCode.getBaseStatusCode(1003);
            }

            SelectQuery selectQuery = IncidentDBUtil.getIncidentSelectQuery(null, new Criteria(Column.getColumn("ADSIncidents", "INCIDENT_ID"), incidentId, 0));
            DataObject incidentDO = DBHandler.getPersistenceObject().get(selectQuery);
            if (!incidentDO.containsTable("ADSIncidents")) {
               throw BaseStatusCode.getBaseStatusCode(7430);
            }

            Row incidentRow = incidentDO.getRow("ADSIncidents");
            Long incidentCreationTime = (Long)incidentRow.get("CREATED_TIME");
            if ("INCIDENT_NAME".equals(updateKey) || "INCIDENT_DESCRIPTION".equals(updateKey)) {
               String oldIncidentNameOrDescription = (String)incidentRow.get(updateKey);
               String newIncidentNameOrDescription = updateJSONData.getString("VALUE");
               if ("INCIDENT_NAME".equals(updateKey) && !IncidentDataValidator.isValidIncidentName(newIncidentNameOrDescription, incidentId)) {
                  throw BaseStatusCode.getBaseStatusCode(7427, "ads.incident.invalid_name");
               }

               if (!IncidentDataValidator.isValidIncidentDescription(newIncidentNameOrDescription)) {
                  throw BaseStatusCode.getBaseStatusCode(7427, "ads.incident.invalid_description");
               }

               persistValueInDB(incidentDO, incidentRow, updateKey, newIncidentNameOrDescription);
               if (oldIncidentNameOrDescription == null || oldIncidentNameOrDescription.isEmpty()) {
                  oldIncidentNameOrDescription = "-";
               }

               IncidentAdapterFactory.getIncidentTabDataAdapter()
                  .saveActivityData(
                     incidentId, incidentCreationTime, activityName.toString(), userID, oldIncidentNameOrDescription, newIncidentNameOrDescription
                  );
            } else if (!"SEVERITY".equals(updateKey) && !"STATUS".equals(updateKey)) {
               if ("ASSIGNEE".equals(updateKey) && IncidentAdapterFactory.getIncidentUtilAdapter().isAccessGrantedForAssigningTechnicians(userID)) {
                  JSONObject updateValue = new JSONObject(updateJSONData.get("VALUE").toString());
                  String oldUser = null;
                  String newUser = updateValue.getString("CLIENT_VALUE");
                  Long newUserId = updateValue.getLong("SERVER_VALUE");
                  if (incidentDO.containsTable("ADSIncidentVsUser")) {
                     Row incidentVsUserRow = incidentDO.getRow("ADSIncidentVsUser");
                     oldUser = (String)incidentVsUserRow.get("USER_NAME");
                     if (newUserId != -1L) {
                        try {
                           incidentVsUserRow.set("ASSIGN_TO", newUserId);
                           persistValueInDB(incidentDO, incidentVsUserRow, "USER_NAME", newUser);
                        } catch (DataAccessException var22) {
                           throw BaseStatusCode.getBaseStatusCode(7432, "ads.incident.assignee_not_found");
                        }
                     } else {
                        activityName.replace(
                           0, IncidentActivityRepository.IncidentActivities.UPDATE.name().length(), IncidentActivityRepository.IncidentActivities.DELETE.name()
                        );
                        incidentDO.deleteRow(incidentVsUserRow);
                        DBHandler.getPersistenceObject().update(incidentDO);
                     }
                  } else if (newUserId != -1L) {
                     activityName.replace(
                        0, IncidentActivityRepository.IncidentActivities.UPDATE.name().length(), IncidentActivityRepository.IncidentActivities.CREATE.name()
                     );
                     Row incidentVsUserRow = new Row("ADSIncidentVsUser");
                     incidentVsUserRow.set("INCIDENT_ID", incidentId);
                     incidentVsUserRow.set("ASSIGN_TO", newUserId);
                     incidentVsUserRow.set("USER_NAME", newUser);
                     incidentDO.addRow(incidentVsUserRow);

                     try {
                        DBHandler.getPersistenceObject().update(incidentDO);
                     } catch (DataAccessException var21) {
                        throw BaseStatusCode.getBaseStatusCode(7432, "ads.incident.assignee_not_found");
                     }

                     oldUser = "-";
                  }

                  IncidentAdapterFactory.getIncidentTabDataAdapter()
                     .saveActivityData(incidentId, incidentCreationTime, activityName.toString(), userID, oldUser, newUser);
               } else {
                  if (!"DUE_DATE".equals(updateKey)) {
                     throw BaseStatusCode.getBaseStatusCode(7427);
                  }

                  Object dueDateObject = updateJSONData.get("VALUE");
                  Long dueDate = dueDateObject instanceof JSONObject
                     ? ((JSONObject)dueDateObject).getLong("CLIENT_VALUE")
                     : Long.valueOf((String)dueDateObject);
                  Long oldDueDate = (Long)incidentRow.get("DUE_DATE");
                  if (IncidentDataValidator.isValidDueDate(dueDate, incidentRow)) {
                     persistValueInDB(incidentDO, incidentRow, "DUE_DATE", dueDate);
                     if (oldDueDate == null) {
                        activityName.replace(
                           0, IncidentActivityRepository.IncidentActivities.UPDATE.name().length(), IncidentActivityRepository.IncidentActivities.CREATE.name()
                        );
                     }
                  } else {
                     if (dueDate != -1L) {
                        throw BaseStatusCode.getBaseStatusCode(7427, "ads.incident.invalid_due_date");
                     }

                     persistValueInDB(incidentDO, incidentRow, "DUE_DATE", null);
                     activityName.replace(
                        0, IncidentActivityRepository.IncidentActivities.UPDATE.name().length(), IncidentActivityRepository.IncidentActivities.DELETE.name()
                     );
                  }

                  IncidentAdapterFactory.getIncidentTabDataAdapter()
                     .saveActivityData(incidentId, incidentCreationTime, activityName.toString(), userID, String.valueOf(oldDueDate), String.valueOf(dueDate));
               }
            } else {
               boolean isSeverityUpdate = false;
               if (updateKey.equals("SEVERITY")) {
                  isSeverityUpdate = true;
               }

               updateSeverityOrStatusColumn(
                  isSeverityUpdate, incidentDO, incidentRow, updateJSONData, adsResourceBundle, incidentId, activityName, userID, updatedJSONObject
               );
            }
         }

         return updatedJSONObject;
      } else {
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public static JSONObject createIncident(Long userId, JSONObject createJSON, boolean isNotesAvailable, Locale locale, boolean isFromRule) throws BaseStatusCode, DataAccessException {
      if (!isFromRule && !IncidentDataValidator.isValidIncidentName(createJSON.getString("INCIDENT_NAME"), null)) {
         throw BaseStatusCode.getBaseStatusCode(7427, "ads.incident.invalid_name");
      } else {
         String incidentName = createJSON.getString("INCIDENT_NAME");
         Row incidentRow = new Row("ADSIncidents");
         incidentRow.set("INCIDENT_NAME", incidentName);
         incidentRow.set("CREATED_BY_USER_ID", userId);
         incidentRow.set("CREATED_BY", IncidentAdapterFactory.getIncidentDetailsAdapter().getUserName(userId));
         Long incidentCreatedTime = createJSON.optLong("CREATED_TIME", 0L);
         if (incidentCreatedTime == 0L) {
            incidentCreatedTime = System.currentTimeMillis();
         }

         incidentRow.set("CREATED_TIME", incidentCreatedTime);
         incidentRow.set("IS_NOTES_AVAILABLE", isNotesAvailable);
         if (createJSON.has("DUE_DATE")) {
            incidentRow.set("DUE_DATE", createJSON.getLong("DUE_DATE"));
         }

         JSONObject severityJSON = createJSON.optJSONObject("SEVERITY");
         if (severityJSON != null && severityJSON.has("SERVER_VALUE")) {
            incidentRow.set("SEVERITY_ID", severityJSON.getLong("SERVER_VALUE"));
         }

         JSONObject statusJSON = createJSON.optJSONObject("STATUS");
         String statusUpdateAction = null;
         if (statusJSON != null && statusJSON.has("SERVER_VALUE")) {
            incidentRow.set("STATUS_ID", statusJSON.getLong("SERVER_VALUE"));
            statusUpdateAction = statusJSON.optString("STATUS_UPDATE_ACTION", null);
         }

         String description = createJSON.optString("INCIDENT_DESCRIPTION", null);
         if (IncidentDataValidator.isValidIncidentDescription(description)) {
            incidentRow.set("INCIDENT_DESCRIPTION", createJSON.getString("INCIDENT_DESCRIPTION"));
         } else if (description != null) {
            throw BaseStatusCode.getBaseStatusCode(7427, "ads.incident.invalid_description");
         }

         Persistence persistence = DBHandler.getPersistenceObject();
         DataObject dataObject = persistence.constructDataObject();
         dataObject.addRow(incidentRow);
         if (statusUpdateAction != null) {
            IncidentAdapterFactory.getIncidentDetailsAdapter()
               .updateStatusAction(
                  dataObject, incidentRow, statusUpdateAction, "", new StringBuilder(IncidentActivityRepository.IncidentActivities.CREATE.name())
               );
         }

         if (createJSON.has("ASSIGNEE")) {
            JSONObject assignToValues = createJSON.getJSONObject("ASSIGNEE");
            Long assignTo = assignToValues.optLong("SERVER_VALUE", -1L);
            if (assignTo != -1L && assignToValues.has("CLIENT_VALUE")) {
               Row incidentVsUserRow = new Row("ADSIncidentVsUser");
               incidentVsUserRow.set("USER_NAME", assignToValues.getString("CLIENT_VALUE"));
               incidentVsUserRow.set("ASSIGN_TO", assignToValues.getLong("SERVER_VALUE"));
               incidentVsUserRow.set("INCIDENT_ID", incidentRow.get("INCIDENT_ID"));
               dataObject.addRow(incidentVsUserRow);
            }
         }

         persistence.add(dataObject);
         incidentRow = dataObject.getRow("ADSIncidents");
         Long incidentId = (Long)incidentRow.get("INCIDENT_ID");
         String activityName = IncidentActivityRepository.IncidentActivities.CREATE.name()
            + IncidentActivityRepository.getInstance().getIncidentActivityKeySeparator()
            + "INCIDENT_NAME";
         IncidentAdapterFactory.getIncidentTabDataAdapter().saveActivityData(incidentId, incidentCreatedTime, activityName, userId, null, incidentName);
         createJSON.put("INCIDENT_ID", incidentId);
         createJSON.put("CREATED_TIME", incidentCreatedTime);
         return createJSON;
      }
   }

   public static boolean deleteIncident(Long[] incidentIds) throws BaseStatusCode {
      boolean result = false;
      DeleteQuery deleteQuery = new DeleteQueryImpl("ADSIncidents");
      deleteQuery.setCriteria(new Criteria(Column.getColumn("ADSIncidents", "INCIDENT_ID"), incidentIds, 8));

      try {
         DBHandler.getPersistenceObject().delete(deleteQuery);
         result = true;
      } catch (DataAccessException var4) {
         LOGGER.log(Level.SEVERE, "Exception while deleting incident : ", (Throwable)var4);
      }

      return result;
   }

   private static void updateSeverityOrStatusColumn(
      boolean isSeverityUpdate,
      DataObject incidentDO,
      Row incidentRow,
      JSONObject updateJSON,
      ADSResourceBundle adsResourceBundle,
      Long incidentId,
      StringBuilder activityName,
      Long userID,
      JSONObject updatedJSONObject
   ) throws DataAccessException, BaseStatusCode {
      String idColumn = "STATUS_ID";
      String nameColumn = "STATUS";
      String tableName = "ADSIncidentStatus";
      if (isSeverityUpdate) {
         idColumn = "SEVERITY_ID";
         nameColumn = "SEVERITY";
         tableName = "ADSIncidentSeverity";
      }

      Long oldIdValue = (Long)incidentRow.get(idColumn);
      JSONObject updatedValue = new JSONObject(updateJSON.get("VALUE").toString());
      Long newIdValue = updatedValue.getLong("SERVER_VALUE");
      Criteria oldCriteria = new Criteria(Column.getColumn(tableName, idColumn), oldIdValue, 0);
      Criteria newCriteria = new Criteria(Column.getColumn(tableName, idColumn), newIdValue, 0);
      DataObject severityOrStatusDO = null;
      if (isSeverityUpdate) {
         severityOrStatusDO = IncidentDBUtil.getSeverityDO(oldCriteria.or(newCriteria));
      } else {
         severityOrStatusDO = IncidentDBUtil.getStatusDO(oldCriteria.or(newCriteria));
      }

      Row oldRow = severityOrStatusDO.getRow(tableName, oldCriteria);
      Row newRow = severityOrStatusDO.getRow(tableName, newCriteria);
      String oldSeverityOrStatus = null;
      Boolean isCustomized = false;
      if (oldIdValue == null) {
         oldSeverityOrStatus = adsResourceBundle.getString("ads.incident.not_selected");
      } else {
         isCustomized = (Boolean)oldRow.get("IS_CUSTOMIZED");
         oldSeverityOrStatus = (String)oldRow.get(nameColumn);
         if (!isCustomized) {
            oldSeverityOrStatus = adsResourceBundle.getString(oldSeverityOrStatus);
         }
      }

      if (newRow == null) {
         throw BaseStatusCode.getBaseStatusCode(7427);
      } else {
         isCustomized = (Boolean)newRow.get("IS_CUSTOMIZED");
         String newSeverityOrStatus = (String)newRow.get(nameColumn);
         if (!isCustomized) {
            newSeverityOrStatus = adsResourceBundle.getString(newSeverityOrStatus);
         }

         if (!isSeverityUpdate) {
            String newStatusUpdateActionValue = null;
            String oldStatusUpdateActionValue = null;
            if (newRow != null) {
               newStatusUpdateActionValue = (String)newRow.get("STATUS_UPDATE_ACTION");
            }

            if (oldRow != null) {
               oldStatusUpdateActionValue = (String)oldRow.get("STATUS_UPDATE_ACTION");
            }

            IncidentAdapterFactory.getIncidentDetailsAdapter()
               .updateStatusAction(incidentDO, incidentRow, newStatusUpdateActionValue, oldStatusUpdateActionValue, activityName);
            Long closedTime = (Long)incidentRow.get("CLOSED_TIME");
            JSONObject updatedValues = new JSONObject();
            Long incidentAge = System.currentTimeMillis() - (Long)incidentRow.get("CREATED_TIME");
            updatedValues.put("INCIDENT_AGE", incidentAge);
            updatedValues.put("IS_CLOSED", closedTime != -1L);
            updatedJSONObject.put("updatedValues", updatedValues);
         }

         persistValueInDB(incidentDO, incidentRow, idColumn, newIdValue);
         IncidentAdapterFactory.getIncidentTabDataAdapter()
            .saveActivityData(incidentId, (Long)incidentRow.get("CREATED_TIME"), activityName.toString(), userID, oldSeverityOrStatus, newSeverityOrStatus);
      }
   }

   private static void persistValueInDB(DataObject dataObject, Row incidentRow, String columnName, Object newValue) throws DataAccessException {
      incidentRow.set(columnName, newValue);
      dataObject.updateRow(incidentRow);
      DBHandler.getPersistenceObject().update(dataObject);
   }

   public static void setIsNotesAvailable(Long incidentId, boolean notesAvailable) throws DataAccessException {
      UpdateQuery updateQuery = new UpdateQueryImpl("ADSIncidents");
      updateQuery.setUpdateColumn("IS_NOTES_AVAILABLE", notesAvailable);
      updateQuery.setCriteria(new Criteria(Column.getColumn("ADSIncidents", "INCIDENT_ID"), incidentId, 0));
      DBHandler.getPersistenceObject().update(updateQuery);
   }
}
