package com.manageengine.ads.fw.common.search.handlers;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.logtypefields.LogtypeFieldHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.search.SearchDataFactory;
import com.manageengine.ads.fw.common.search.constants.SearchTableConstants;
import com.manageengine.ads.fw.common.search.util.SavedSearchUtil;
import com.manageengine.ads.fw.common.search.util.SearchUtil;
import com.manageengine.ads.fw.common.technician.TechnicianAdapter;
import com.manageengine.ads.fw.common.technician.TechnicianHandler;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class SaveSearchHandler {
   private static final Logger LOGGER = Logger.getLogger(SaveSearchHandler.class.getName());
   private HashMap<Long, HashMap<Long, Long>> logtypeFieldMap = null;

   public void saveSearch(JSONObject request) throws BaseStatusCode {
      try {
         String searchName = request.optString("SEARCH_NAME", null);
         SavedSearchUtil.validateSSName(searchName);
         String criteriaType = request.optString("CRITERIA_TYPE", null);
         String criteria = request.optString(criteriaType.equalsIgnoreCase("basic") ? "BASIC_CRITERIA" : "ADV_FORMATTED_CRITERIA", null);
         SelectQuery saveSearchQuery = new SelectQueryImpl(Table.getTable("ADSSavedSearches"));
         saveSearchQuery.addJoin(new Join("ADSSavedSearches", "ADSSavedSearchDelegations", new String[]{"SAVEDSEARCH_ID"}, new String[]{"SAVEDSEARCH_ID"}, 1));
         saveSearchQuery.addSelectColumn(Column.getColumn("ADSSavedSearches", "*"));
         saveSearchQuery.addSelectColumn(Column.getColumn("ADSSavedSearchDelegations", "*"));
         saveSearchQuery.setCriteria(
            new Criteria(Column.getColumn("ADSSavedSearchDelegations", "USER_ID"), UserHandler.getUserId(), 0)
               .and(new Criteria(Column.getColumn("ADSSavedSearches", "TYPE"), 1, 0))
         );
         DataObject savedSearchDO = DBHandler.getPersistenceObject().get(saveSearchQuery);
         int totNumRow = savedSearchDO.size("ADSSavedSearches");
         SavedSearchUtil.validateFeatureLimit(totNumRow);
         Row rowsWithSearchName = savedSearchDO.getRow("ADSSavedSearches", new Criteria(Column.getColumn("ADSSavedSearches", "SEARCH_NAME"), searchName, 0));
         if (rowsWithSearchName != null) {
            throw BaseStatusCode.getBaseStatusCode(2000, "ads.search.ss.errormsg.duplicate");
         } else {
            DataObject saveSearchDO = new WritableDataObject();
            Row adsSearchRow = new Row("ADSSavedSearches");
            adsSearchRow.set("SEARCH_NAME", searchName);
            adsSearchRow.set("CRITERIA_TYPE", criteriaType);
            adsSearchRow.set("CRITERIA", criteria);
            adsSearchRow.set("TYPE", 1);
            saveSearchDO.addRow(adsSearchRow);
            Row adsSavedSearchDelegationsRow = new Row("ADSSavedSearchDelegations");
            adsSavedSearchDelegationsRow.set("USER_ID", UserHandler.getUserId());
            adsSavedSearchDelegationsRow.set("SAVEDSEARCH_ID", adsSearchRow.get("SAVEDSEARCH_ID"));
            saveSearchDO.addRow(adsSavedSearchDelegationsRow);
            if (SearchDataFactory.getFeatureAdapter().isEnabled("SEARCH_SS_SAVELOGTYPES") && !request.getBoolean("ALL_LOGTYPES")) {
               JSONArray selectedLogTypes = SavedSearchUtil.getLogtypeIdsArray(request.getJSONArray("LOGTYPE"));

               for (int index = 0; index < selectedLogTypes.length(); index++) {
                  long logtype_ID = selectedLogTypes.getLong(index);
                  Row savedSearchLogTypesRow = new Row("ADSSavedSearchLogTypes");
                  savedSearchLogTypesRow.set("SAVEDSEARCH_ID", adsSearchRow.get("SAVEDSEARCH_ID"));
                  savedSearchLogTypesRow.set("LOGTYPE_ID", logtype_ID);
                  saveSearchDO.addRow(savedSearchLogTypesRow);
               }
            }

            if (SearchUtil.isFsEnabled()) {
               FieldSelectionHandler fieldSelectionHandler = new FieldSelectionHandler();
               HashMap<Long, ArrayList<Long>> currentFields = fieldSelectionHandler.getCurrentUserFields();
               if (currentFields != null) {
                  for (Long logtypeID : currentFields.keySet()) {
                     Iterator<Long> selectedFields = currentFields.get(logtypeID).iterator();
                     int order = 0;

                     while (selectedFields.hasNext()) {
                        Long field = selectedFields.next();
                        Long mapID = this.getMapId(logtypeID, field);
                        Row fieldRow = new Row("ADSSavedSearchLogTypesVsFields");
                        fieldRow.set("SAVEDSEARCH_ID", adsSearchRow.get("SAVEDSEARCH_ID"));
                        fieldRow.set("MAP_ID", mapID);
                        fieldRow.set("PRIORITY", order++);
                        saveSearchDO.addRow(fieldRow);
                     }
                  }
               }
            }

            JSONObject adsSearchPreferences = SearchUtil.getADSSearchPreferenceValues();
            SearchTableConstants.ADSSEARCHPREFERENCES.KEYS[] keys = SearchTableConstants.ADSSEARCHPREFERENCES.KEYS.values();

            for (SearchTableConstants.ADSSEARCHPREFERENCES.KEYS key : keys) {
               String value = adsSearchPreferences.optString(key.toString());
               Row adsSavedSearchPreferenceRow = new Row("ADSSavedSearchPreferences");
               adsSavedSearchPreferenceRow.set("SAVEDSEARCH_ID", adsSearchRow.get("SAVEDSEARCH_ID"));
               adsSavedSearchPreferenceRow.set("KEY", key.toString());
               adsSavedSearchPreferenceRow.set("VALUE", value);
               saveSearchDO.addRow(adsSavedSearchPreferenceRow);
            }

            Row adsSavedSearchPreferenceFromTimeRow = new Row("ADSSavedSearchPreferences");
            adsSavedSearchPreferenceFromTimeRow.set("SAVEDSEARCH_ID", adsSearchRow.get("SAVEDSEARCH_ID"));
            adsSavedSearchPreferenceFromTimeRow.set("KEY", SearchTableConstants.ADSSAVEDSEARCHPREFERENCES.KEYS.FROM_TIME);
            JSONObject date = request.getJSONObject("DATE");
            adsSavedSearchPreferenceFromTimeRow.set("VALUE", date.getLong("startTime"));
            saveSearchDO.addRow(adsSavedSearchPreferenceFromTimeRow);
            Row adsSavedSearchPreferenceToTimeRow = new Row("ADSSavedSearchPreferences");
            adsSavedSearchPreferenceToTimeRow.set("SAVEDSEARCH_ID", adsSearchRow.get("SAVEDSEARCH_ID"));
            adsSavedSearchPreferenceToTimeRow.set("KEY", SearchTableConstants.ADSSAVEDSEARCHPREFERENCES.KEYS.TO_TIME);
            adsSavedSearchPreferenceToTimeRow.set("VALUE", date.getLong("endTime"));
            saveSearchDO.addRow(adsSavedSearchPreferenceToTimeRow);
            SearchDataFactory.getSaveSearchImpl().modifySaveSearchDO(request, adsSearchRow, saveSearchDO);
            DBHandler.getPersistenceObject().add(saveSearchDO);
         }
      } catch (DataAccessException var21) {
         LOGGER.log(Level.SEVERE, "Exception while saving Search", (Throwable)var21);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (BaseStatusCode var22) {
         throw var22;
      } catch (Exception var23) {
         LOGGER.log(Level.SEVERE, "Exception while saving Search", (Throwable)var23);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public JSONObject getAllSavedSearch() throws BaseStatusCode {
      LOGGER.log(Level.INFO, "Getting saved searches ");
      JSONArray savedSearchArray = new JSONArray();
      JSONArray sharedSearchArray = new JSONArray();

      try {
         Table table = Table.getTable("ADSSavedSearches");
         SelectQuery savedSearchQuery = new SelectQueryImpl(table);
         savedSearchQuery.addSelectColumn(Column.getColumn("ADSSavedSearches", "*"));
         if (SearchDataFactory.getFeatureAdapter().isEnabled("SEARCH_SS_SAVELOGTYPES")) {
            savedSearchQuery.addJoin(new Join("ADSSavedSearches", "ADSSavedSearchLogTypes", new String[]{"SAVEDSEARCH_ID"}, new String[]{"SAVEDSEARCH_ID"}, 1));
            savedSearchQuery.addSelectColumn(Column.getColumn("ADSSavedSearchLogTypes", "*"));
            savedSearchQuery.addJoin(new Join("ADSSavedSearchLogTypes", "ADSLogTypes", new String[]{"LOGTYPE_ID"}, new String[]{"LOGTYPE_ID"}, 1));
            savedSearchQuery.addSelectColumn(Column.getColumn("ADSLogTypes", "*"));
         }

         savedSearchQuery.addJoin(new Join("ADSSavedSearches", "ADSSavedSearchDelegations", new String[]{"SAVEDSEARCH_ID"}, new String[]{"SAVEDSEARCH_ID"}, 1));
         savedSearchQuery.addJoin(new Join("ADSSavedSearches", "ADSSavedSearchPreferences", new String[]{"SAVEDSEARCH_ID"}, new String[]{"SAVEDSEARCH_ID"}, 1));
         savedSearchQuery.addSelectColumn(Column.getColumn("ADSSavedSearchDelegations", "*"));
         savedSearchQuery.addSelectColumn(Column.getColumn("ADSSavedSearchPreferences", "*"));
         Long roleId = ((TechnicianAdapter)ObjectFactory.getInstance().getImpl("TECHNICIAN_SELECTOR_IMPL")).getCurrentUserRoleId();
         Criteria crit = new Criteria(Column.getColumn("ADSSavedSearchDelegations", "USER_ID"), UserHandler.getUserId(), 0)
            .or(
               new Criteria(Column.getColumn("ADSSavedSearchDelegations", "SHARED_BY"), UserHandler.getUserId(), 0)
                  .or(new Criteria(Column.getColumn("ADSSavedSearchDelegations", "ROLE_ID"), roleId, 0))
            );
         savedSearchQuery.setCriteria(crit);
         savedSearchQuery.addSortColumn(new SortColumn(Column.getColumn("ADSSavedSearches", "SEARCH_NAME"), true));
         SearchDataFactory.getSaveSearchImpl().modifySavedSearchQuery(savedSearchQuery);
         DataObject savedSearchDO = DBHandler.getPersistenceObject().get(savedSearchQuery);
         ADSResourceBundle adsResourceBundle = I18N.getInstance().getBundle();
         if (!savedSearchDO.isEmpty()) {
            Iterator<?> savedSearches = savedSearchDO.getRows("ADSSavedSearches");

            while (savedSearches.hasNext()) {
               Row adsSearchesRow = (Row)savedSearches.next();
               JSONObject search = SearchDataFactory.getSaveSearchImpl().getCustomParams(savedSearchDO, (Long)adsSearchesRow.get("SAVEDSEARCH_ID"));
               search.put("SEARCH_NAME", adsSearchesRow.get("SEARCH_NAME"));
               search.put("SID", adsSearchesRow.get("SAVEDSEARCH_ID"));
               String type = (String)adsSearchesRow.get("CRITERIA_TYPE");
               search.put("CRITERIA_TYPE", type);
               String savedCriteria = (String)adsSearchesRow.get("CRITERIA");
               if (savedCriteria != null) {
                  String key = type.equals("basic") ? "BASIC_CRITERIA" : "ADV_FORMATTED_CRITERIA";
                  search.put(key, savedCriteria);
               }

               if (SearchDataFactory.getFeatureAdapter().isEnabled("SEARCH_SS_SAVELOGTYPES")) {
                  Iterator savedLogtypes = savedSearchDO.getRows(
                     "ADSSavedSearchLogTypes",
                     new Criteria(Column.getColumn("ADSSavedSearchLogTypes", "SAVEDSEARCH_ID"), adsSearchesRow.get("SAVEDSEARCH_ID"), 0)
                  );
                  JSONArray logtypeIds = new JSONArray();
                  JSONArray logtypeServerValues = new JSONArray();

                  while (savedLogtypes.hasNext()) {
                     Row savedLogTypeRow = (Row)savedLogtypes.next();
                     Row logTypeRow = savedSearchDO.getRow(
                        "ADSLogTypes", new Criteria(Column.getColumn("ADSLogTypes", "LOGTYPE_ID"), (Long)savedLogTypeRow.get("LOGTYPE_ID"), 0)
                     );
                     logtypeServerValues.put(logTypeRow.get("SERVER_VALUE"));
                  }

                  if (logtypeServerValues.length() == 0) {
                     search.put("IS_ALL_LOGTYPES", true);
                     search.put("SELECTED_LOG_TYPES", logtypeIds);
                  } else {
                     search.put("IS_ALL_LOGTYPES", false);
                     search.put("SELECTED_LOG_TYPES", logtypeServerValues);
                  }
               }

               Criteria savedSearchDelegationCriteria = new Criteria(Column.getColumn("ADSSavedSearchDelegations", "USER_ID"), UserHandler.getUserId(), 0)
                  .and(new Criteria(Column.getColumn("ADSSavedSearchDelegations", "SAVEDSEARCH_ID"), search.get("SID"), 0));
               Row savedSearchDelegationsRow = savedSearchDO.getRow("ADSSavedSearchDelegations", savedSearchDelegationCriteria);
               Criteria sharedSearchDelegationCriteria = new Criteria(Column.getColumn("ADSSavedSearchDelegations", "USER_ID"), UserHandler.getUserId(), 0)
                  .or(new Criteria(Column.getColumn("ADSSavedSearchDelegations", "ROLE_ID"), roleId, 0))
                  .and(new Criteria(Column.getColumn("ADSSavedSearchDelegations", "SAVEDSEARCH_ID"), search.get("SID"), 0));
               Row sharedSearchDelegationsRow = savedSearchDO.getRow("ADSSavedSearchDelegations", sharedSearchDelegationCriteria);
               boolean isSavedSearch = false;
               if (savedSearchDelegationsRow != null && savedSearchDelegationsRow.get("IS_SHARED").equals(false)) {
                  Row searchDetailsRows = savedSearchDO.getRow(
                     "ADSSavedSearchDelegations",
                     new Criteria(Column.getColumn("ADSSavedSearchDelegations", "SHARED_BY"), UserHandler.getUserId(), 0)
                        .and(Column.getColumn("ADSSavedSearchDelegations", "SAVEDSEARCH_ID"), adsSearchesRow.get("SAVEDSEARCH_ID"), 0)
                  );
                  if (searchDetailsRows != null) {
                     search.put("SEARCH_SHARED", true);
                  }

                  search.put("IS_DELETABLE", true);
                  savedSearchArray.put(search);
                  isSavedSearch = true;
               }

               if (sharedSearchDelegationsRow != null && sharedSearchDelegationsRow.get("IS_SHARED").equals(true) && !isSavedSearch) {
                  if (sharedSearchDelegationsRow.get("SHARED_BY") != null) {
                     search.put("SHARED_BY", UserHandler.getUserDisplayName((Long)sharedSearchDelegationsRow.get("SHARED_BY")));
                  }

                  if (sharedSearchDelegationsRow.get("USER_ID") != null && !SavedSearchUtil.isShareSearchDeleteEnabled()) {
                     search.put("IS_DELETABLE", true);
                  } else {
                     search.put("IS_DELETABLE", false);
                  }

                  if (sharedSearchDelegationsRow.get("USER_ID") != sharedSearchDelegationsRow.get("SHARED_BY")) {
                     sharedSearchArray.put(search);
                  }
               }

               new JSONObject();
               Iterator<Row> preferenceRows = savedSearchDO.getRows(
                  "ADSSavedSearchPreferences",
                  new Criteria(Column.getColumn("ADSSavedSearchPreferences", "SAVEDSEARCH_ID"), adsSearchesRow.get("SAVEDSEARCH_ID"), 0)
               );
               JSONObject var31 = SearchUtil.getDefaultSearchPreferences();

               while (preferenceRows.hasNext()) {
                  Row preferenceRow = preferenceRows.next();
                  var31.put((String)preferenceRow.get("KEY"), preferenceRow.get("VALUE"));
               }

               search.put("SAVED_SEARCH_PREFERENCES", var31);
            }
         }
      } catch (DataAccessException var22) {
         LOGGER.log(Level.SEVERE, "Exception while getting all saved search", (Throwable)var22);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (BaseStatusCode var23) {
         throw var23;
      } catch (Exception var24) {
         LOGGER.log(Level.SEVERE, "Exception while getting all saved search", (Throwable)var24);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }

      return new JSONObject().put("SAVED_SEARCH_LIST", savedSearchArray).put("SHARED_SEARCH_LIST", sharedSearchArray);
   }

   public void deleteSavedSearch(long sID, String type) throws BaseStatusCode {
      try {
         SelectQuery savedSearchQuery = new SelectQueryImpl(Table.getTable("ADSSavedSearches"));
         savedSearchQuery.addJoin(new Join("ADSSavedSearches", "ADSSavedSearchDelegations", new String[]{"SAVEDSEARCH_ID"}, new String[]{"SAVEDSEARCH_ID"}, 1));
         savedSearchQuery.addSelectColumn(Column.getColumn("ADSSavedSearches", "*"));
         savedSearchQuery.addSelectColumn(Column.getColumn("ADSSavedSearchDelegations", "*"));
         savedSearchQuery.setCriteria(new Criteria(Column.getColumn("ADSSavedSearches", "SAVEDSEARCH_ID"), sID, 0));
         DataObject savedSearchDO = DBHandler.getPersistenceObject().get(savedSearchQuery);
         if (savedSearchDO.isEmpty()) {
            throw BaseStatusCode.getBaseStatusCode(7430, "ads.search.ss.errormsg.notfound");
         }

         Row adsSearchDelegationsRow = savedSearchDO.getRow("ADSSavedSearchDelegations");
         long userID = (Long)adsSearchDelegationsRow.get("USER_ID");
         if (type.equals("SavedSearch")) {
            if (userID != UserHandler.getUserId()) {
               throw BaseStatusCode.getBaseStatusCode(7426);
            }

            this.sendDeleteSearchNotification(sID, savedSearchDO);
            DBHandler.getPersistenceObject().delete(new Criteria(Column.getColumn("ADSSavedSearches", "SAVEDSEARCH_ID"), sID, 0));
         } else if (type.equals("SharedSearch")) {
            Criteria deleteCriteria = new Criteria(Column.getColumn("ADSSavedSearchDelegations", "SAVEDSEARCH_ID"), sID, 0)
               .and(new Criteria(Column.getColumn("ADSSavedSearchDelegations", "USER_ID"), UserHandler.getUserId(), 0))
               .and(new Criteria(Column.getColumn("ADSSavedSearchDelegations", "IS_SHARED"), true, 0));
            DBHandler.getPersistenceObject().delete(deleteCriteria);
         }
      } catch (DataAccessException var10) {
         LOGGER.log(Level.SEVERE, "Exception while deleting saved search", (Throwable)var10);
      } catch (BaseStatusCode var11) {
         throw var11;
      } catch (Exception var12) {
         LOGGER.log(Level.SEVERE, "Exception while saving Search", (Throwable)var12);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public JSONObject getAllSavedFields(long sID) throws BaseStatusCode {
      try {
         JSONObject logtypeVsField = new JSONObject();
         SelectQuery savedSearchQuery = new SelectQueryImpl(Table.getTable("ADSSavedSearches"));
         savedSearchQuery.addJoin(
            new Join("ADSSavedSearches", "ADSSavedSearchLogTypesVsFields", new String[]{"SAVEDSEARCH_ID"}, new String[]{"SAVEDSEARCH_ID"}, 1)
         );
         savedSearchQuery.addJoin(new Join("ADSSavedSearchLogTypesVsFields", "ADSLogTypeVsFields", new String[]{"MAP_ID"}, new String[]{"MAP_ID"}, 1));
         savedSearchQuery.addJoin(new Join("ADSLogTypeVsFields", "ADSFields", new String[]{"FIELD_ID"}, new String[]{"FIELD_ID"}, 1));
         savedSearchQuery.addSelectColumn(Column.getColumn("ADSSavedSearchLogTypesVsFields", "*"));
         savedSearchQuery.addSelectColumn(Column.getColumn("ADSLogTypeVsFields", "*"));
         savedSearchQuery.addSelectColumn(Column.getColumn("ADSFields", "*"));
         savedSearchQuery.setCriteria(new Criteria(Column.getColumn("ADSSavedSearchLogTypesVsFields", "SAVEDSEARCH_ID"), sID, 0));
         savedSearchQuery.addSortColumn(new SortColumn(Column.getColumn("ADSSavedSearchLogTypesVsFields", "PRIORITY"), true));
         DataObject savedSearchDO = DBHandler.getPersistenceObject().get(savedSearchQuery);
         if (!savedSearchDO.isEmpty()) {
            Iterator<?> fieldsVsFormatNames = savedSearchDO.getRows("ADSSavedSearchLogTypesVsFields");

            while (fieldsVsFormatNames.hasNext()) {
               Row field = (Row)fieldsVsFormatNames.next();
               Long mapId = (Long)field.get("MAP_ID");
               Row logtypeVsFieldRow = savedSearchDO.getRow("ADSLogTypeVsFields", new Criteria(Column.getColumn("ADSLogTypeVsFields", "MAP_ID"), mapId, 0));
               String logtypeID = String.valueOf((Long)logtypeVsFieldRow.get("LOGTYPE_ID"));
               Long fieldID = (Long)logtypeVsFieldRow.get("FIELD_ID");
               String fieldsList = "";
               if (logtypeVsField.has(logtypeID)) {
                  fieldsList = logtypeVsField.optString(logtypeID, null);
               }

               fieldsList = fieldsList.isEmpty() ? fieldID.toString() : fieldsList + "," + fieldID;
               logtypeVsField.put(String.valueOf(logtypeID), fieldsList);
            }

            return logtypeVsField;
         } else {
            throw BaseStatusCode.getBaseStatusCode(7430);
         }
      } catch (DataAccessException var13) {
         LOGGER.log(Level.SEVERE, "Exception while getting saved Fields", (Throwable)var13);
         throw BaseStatusCode.getBaseStatusCode(7429);
      } catch (BaseStatusCode var14) {
         throw var14;
      } catch (Exception var15) {
         LOGGER.log(Level.SEVERE, "Exception while getting saved Fields", (Throwable)var15);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   private long getMapId(long logtypeID, long fieldID) throws BaseStatusCode {
      try {
         if (this.logtypeFieldMap == null) {
            LogtypeFieldHandler logtypeFieldHandler = new LogtypeFieldHandler();
            this.logtypeFieldMap = logtypeFieldHandler.getAllMapIDs();
         }

         return this.logtypeFieldMap.get(logtypeID).get(fieldID);
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Exception while getting LogtypeVsFields rows", (Throwable)var6);
         throw BaseStatusCode.getBaseStatusCode(65535);
      }
   }

   public static String getSaveSearchName(Long saveSearchId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSSavedSearches", "SAVEDSEARCH_ID"), saveSearchId, 0);
         DataObject dataObject = DBHandler.getPersistenceObject().get("ADSSavedSearches", criteria);
         return dataObject.isEmpty() ? null : (String)dataObject.getRow("ADSSavedSearches").get("SEARCH_NAME");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception while getSaveSearchName", (Throwable)var3);
         return null;
      }
   }

   public JSONObject getSavedSearchDetails(Long saveSearchId) throws Exception {
      TechnicianHandler technicianHandler = new TechnicianHandler();
      SelectQuery searchQuery = new SelectQueryImpl(Table.getTable("ADSSavedSearches"));
      searchQuery.addJoin(new Join("ADSSavedSearches", "ADSSavedSearchDelegations", new String[]{"SAVEDSEARCH_ID"}, new String[]{"SAVEDSEARCH_ID"}, 1));
      searchQuery.addSelectColumn(Column.getColumn("ADSSavedSearches", "SAVEDSEARCH_ID"));
      searchQuery.addSelectColumn(Column.getColumn("ADSSavedSearchDelegations", "*"));
      searchQuery.setCriteria(
         new Criteria(Column.getColumn("ADSSavedSearches", "SAVEDSEARCH_ID"), saveSearchId, 0)
            .and(
               new Criteria(Column.getColumn("ADSSavedSearchDelegations", "USER_ID"), UserHandler.getUserId(), 0)
                  .or(new Criteria(Column.getColumn("ADSSavedSearchDelegations", "SHARED_BY"), UserHandler.getUserId(), 0))
            )
      );
      DataObject searchDetailsDO = DBHandler.getPersistenceObject().get(searchQuery);
      JSONObject searchDetails = new JSONObject();
      List<String> userIds = new ArrayList<>();
      JSONArray roles = new JSONArray();
      LinkedHashMap<Long, String> roleIdVsName = technicianHandler.getRoleIdVsName();
      if (searchDetailsDO.isEmpty()) {
         throw BaseStatusCode.getBaseStatusCode(7426);
      } else {
         Iterator<Row> searchDetailsRows = searchDetailsDO.getRows("ADSSavedSearchDelegations");

         while (searchDetailsRows.hasNext()) {
            Row searchDetailsRow = searchDetailsRows.next();
            Long userId = (Long)searchDetailsRow.get("USER_ID");
            if (userId != null && !userId.equals(UserHandler.getUserId()) && !userIds.contains(userId + "#ELEMENT")) {
               userIds.add(Long.toString(userId) + "#ELEMENT");
            } else if (searchDetailsRow.get("ROLE_ID") != null) {
               long roleId = (Long)searchDetailsRow.get("ROLE_ID");
               JSONObject role = new JSONObject();
               role.put("SERVER_VALUE", roleIdVsName.get(roleId));
               roles.put(role);
            }
         }

         searchDetails.put(
            "USERS", ((TechnicianAdapter)ObjectFactory.getInstance().getImpl("TECHNICIAN_SELECTOR_IMPL")).formatSelectedUsers(userIds, roles, false)
         );
         return searchDetails;
      }
   }

   public JSONObject shareSearch(JSONObject reqJSONObject) throws Exception {
      return this.editShareSearch(
         reqJSONObject.optLong("SID"), reqJSONObject.optJSONArray("USERS"), reqJSONObject.optJSONArray("ROLES"), reqJSONObject.optBoolean("SEND_MAIL_NOTIF")
      );
   }

   public JSONObject editShareSearch(Long sid, JSONArray users, JSONArray roles, boolean sendMailNotification) throws Exception {
      ArrayList<Row> toBeDeletedRows = new ArrayList<>();
      JSONArray deletedUsers = new JSONArray();
      JSONArray deletedRoles = new JSONArray();
      List<Long> usersList = SavedSearchUtil.convertToLongList(users);
      List<Long> rolesList = SavedSearchUtil.convertToLongList(roles);
      SelectQuery savedSearchQuery = new SelectQueryImpl(Table.getTable("ADSSavedSearches"));
      savedSearchQuery.addJoin(new Join("ADSSavedSearches", "ADSSavedSearchDelegations", new String[]{"SAVEDSEARCH_ID"}, new String[]{"SAVEDSEARCH_ID"}, 1));
      savedSearchQuery.addSelectColumn(Column.getColumn("ADSSavedSearches", "*"));
      savedSearchQuery.addSelectColumn(Column.getColumn("ADSSavedSearchDelegations", "*"));
      savedSearchQuery.setCriteria(new Criteria(Column.getColumn("ADSSavedSearches", "SAVEDSEARCH_ID"), sid, 0));
      DataObject savedSearchDO = DBHandler.getPersistenceObject().get(savedSearchQuery);
      if (!savedSearchDO.isEmpty()) {
         Iterator<Row> savedSearchDelegationItr = savedSearchDO.getRows(
            "ADSSavedSearchDelegations", new Criteria(Column.getColumn("ADSSavedSearchDelegations", "IS_SHARED"), true, 0)
         );

         while (savedSearchDelegationItr.hasNext()) {
            Row savedSearchDelegationRow = savedSearchDelegationItr.next();
            Long userId = (Long)savedSearchDelegationRow.get("USER_ID");
            Long roleId = (Long)savedSearchDelegationRow.get("ROLE_ID");
            if (userId != null) {
               if (usersList.contains(userId)) {
                  users.remove(usersList.indexOf(userId));
                  usersList.remove(userId);
               } else {
                  toBeDeletedRows.add(savedSearchDelegationRow);
                  deletedUsers.put(userId);
               }
            } else if (roleId != null) {
               if (rolesList.contains(roleId)) {
                  roles.remove(rolesList.indexOf(roleId));
                  rolesList.remove(roleId);
               } else {
                  toBeDeletedRows.add(savedSearchDelegationRow);
                  deletedRoles.put(roleId);
               }
            }
         }

         for (Row deleteRow : toBeDeletedRows) {
            savedSearchDO.deleteRow(deleteRow);
         }
      }

      Long currentUser = UserHandler.getUserId();

      for (int index = 0; index < users.length(); index++) {
         Row adsSearchDelegationsRow = new Row("ADSSavedSearchDelegations");
         adsSearchDelegationsRow.set("SHARED_BY", currentUser);
         adsSearchDelegationsRow.set("USER_ID", users.getLong(index));
         adsSearchDelegationsRow.set("SAVEDSEARCH_ID", sid);
         adsSearchDelegationsRow.set("IS_SHARED", true);
         savedSearchDO.addRow(adsSearchDelegationsRow);
      }

      for (int index = 0; index < roles.length(); index++) {
         Row adsSearchDelegationsRow = new Row("ADSSavedSearchDelegations");
         adsSearchDelegationsRow.set("SHARED_BY", currentUser);
         adsSearchDelegationsRow.set("SAVEDSEARCH_ID", sid);
         adsSearchDelegationsRow.set("ROLE_ID", roles.getLong(index));
         adsSearchDelegationsRow.set("IS_SHARED", true);
         savedSearchDO.addRow(adsSearchDelegationsRow);
      }

      DBHandler.getPersistenceObject().update(savedSearchDO);
      if (users.length() > 0 || roles.length() > 0 || deletedUsers.length() > 0 || deletedRoles.length() > 0) {
         Row savedSearchRow = savedSearchDO.getRow("ADSSavedSearches");
         SearchDataFactory.getSearchProductCustomizationImpl(true)
            .sendShareSearchNotification(users, roles, deletedUsers, deletedRoles, (String)savedSearchRow.get("SEARCH_NAME"), sid, sendMailNotification);
      }

      return this.getAllSavedSearch();
   }

   public JSONObject revokeShareSearch(JSONObject reqJSONObject) throws Exception {
      return this.editShareSearch(reqJSONObject.optLong("SID"), new JSONArray(), new JSONArray(), false);
   }

   public JSONObject getUserSearchPreference(Long userId) throws Exception {
      JSONObject preferences = new JSONObject();
      SelectQuery preferenceQuery = new SelectQueryImpl(Table.getTable("ADSSearchPreferences"));
      preferenceQuery.setCriteria(new Criteria(Column.getColumn("ADSSearchPreferences", "USER_ID"), userId, 0));
      preferenceQuery.addSelectColumn(Column.getColumn("ADSSearchPreferences", "*"));
      DataObject preferenceDO = DBHandler.getPersistenceObject().get(preferenceQuery);
      if (!preferenceDO.isEmpty()) {
         Iterator<Row> preferenceRows = preferenceDO.getRows("ADSSearchPreferences");

         while (preferenceRows.hasNext()) {
            Row preferenceRow = preferenceRows.next();
            preferences.put((String)preferenceRow.get("KEY"), preferenceRow.get("VALUE"));
         }
      }

      return preferences;
   }

   public JSONObject getSavedSearchPreferences(Long searchId) throws Exception {
      JSONObject preferences = new JSONObject();
      SelectQuery preferenceQuery = new SelectQueryImpl(Table.getTable("ADSSavedSearchPreferences"));
      preferenceQuery.setCriteria(new Criteria(Column.getColumn("ADSSavedSearchPreferences", "SAVEDSEARCH_ID"), searchId, 0));
      preferenceQuery.addSelectColumn(Column.getColumn("ADSSavedSearchPreferences", "*"));
      DataObject preferenceDO = DBHandler.getPersistenceObject().get(preferenceQuery);
      if (!preferenceDO.isEmpty()) {
         Iterator preferenceRows = preferenceDO.getRows("ADSSavedSearchPreferences");

         while (preferenceRows.hasNext()) {
            Row preferenceRow = (Row)preferenceRows.next();
            preferences.put((String)preferenceRow.get("KEY"), preferenceRow.get("VALUE"));
         }
      }

      return preferences;
   }

   public void sendDeleteSearchNotification(long searchId, DataObject searchDO) throws Exception {
      Row searchRow = searchDO.getFirstRow("ADSSavedSearches");
      String searchName = (String)searchRow.get("SEARCH_NAME");
      Iterator<Row> searchDelegationsItr = searchDO.getRows("ADSSavedSearchDelegations");
      JSONArray users = new JSONArray();
      JSONArray roles = new JSONArray();

      while (searchDelegationsItr.hasNext()) {
         Row searchDelegationsRow = searchDelegationsItr.next();
         Long userId = (Long)searchDelegationsRow.get("USER_ID");
         if (userId == null) {
            roles.put((Long)searchDelegationsRow.get("ROLE_ID"));
         } else {
            users.put(userId);
         }
      }

      SearchDataFactory.getSearchProductCustomizationImpl(true).sendDeleteSearchNotification(users, roles, UserHandler.getUserId(), searchName, searchId);
   }
}
