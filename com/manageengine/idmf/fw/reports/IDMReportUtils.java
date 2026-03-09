package com.manageengine.idmf.fw.reports;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.google.gson.Gson;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.iamapps.server.handler.IDMAppHandler;
import com.manageengine.idmf.fw.util.IDMCommonUtil;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.EnumUtils;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;

public class IDMReportUtils {
   private static Logger logger = Logger.getLogger(IDMReportUtils.class.getName());
   private static Set<String> mapRequestAttribute = new HashSet<>(Arrays.asList("ACTIVE", "INACTIVE", "OPEN", "SUPER_ADMIN", "ADMINISTRATOR", "USER"));

   public static ArrayList<String> getResourceFieldsList(String resourceName) {
      long userId = IDMCommonUtil.getCurrentUserId();
      ArrayList fieldsList = new ArrayList();

      try {
         SelectQuery userFieldsQuery = new SelectQueryImpl(Table.getTable("IDMFUsersResourceFieldsMapping"));
         userFieldsQuery.setCriteria(new Criteria(Column.getColumn("IDMFUsersResourceFieldsMapping", "USER_ID"), userId, 0));
         userFieldsQuery.addSelectColumn(Column.getColumn("IDMFUsersResourceFieldsMapping", "*"));
         DataObject userFieldsDO = CommonUtil.getPersistence(new boolean[0]).get(userFieldsQuery);
         SelectQuery fieldQuery = new SelectQueryImpl(Table.getTable("IDMFResourceFields"));
         fieldQuery.addJoin(new Join("IDMFResourceFields", "IDMFResources", new String[]{"RESOURCE_ID"}, new String[]{"RESOURCE_ID"}, 2));
         fieldQuery.setCriteria(new Criteria(Column.getColumn("IDMFResources", "RESOURCE_NAME"), resourceName, 0, false));
         fieldQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "*"));
         DataObject fieldDO = CommonUtil.getPersistence(new boolean[0]).get(fieldQuery);
         Iterator<Row> rows = fieldDO.getRows("IDMFResourceFields");

         while (rows.hasNext()) {
            Row row = rows.next();
            Criteria fieldCriteria = new Criteria(Column.getColumn("IDMFUsersResourceFieldsMapping", "FIELD_ID"), row.get("FIELD_ID"), 0);
            Row fieldRow = userFieldsDO.getRow("IDMFUsersResourceFieldsMapping", fieldCriteria);
            if (userFieldsDO.isEmpty() || fieldRow == null) {
               fieldsList.add(row.get("FIELD_NAME"));
            } else if ((Boolean)fieldRow.get("IS_VISIBLE")) {
               fieldsList.add(row.get("FIELD_NAME"));
            }
         }
      } catch (Exception var12) {
         logger.log(Level.SEVERE, var12.getMessage(), (Throwable)var12);
      }

      return fieldsList;
   }

   public static Row getDefaultSortColumn(String resourceName) {
      Row defaultSortRow = null;

      try {
         SelectQuery fieldQuery = new SelectQueryImpl(Table.getTable("IDMFResourceFields"));
         fieldQuery.addJoin(new Join("IDMFResourceFields", "IDMFResources", new String[]{"RESOURCE_ID"}, new String[]{"RESOURCE_ID"}, 2));
         Criteria defaultSortCriteria = new Criteria(Column.getColumn("IDMFResources", "RESOURCE_NAME"), resourceName, 0, false);
         defaultSortCriteria = defaultSortCriteria.and(new Criteria(Column.getColumn("IDMFResourceFields", "IS_DEFAULT_SORT"), true, 0));
         fieldQuery.setCriteria(defaultSortCriteria);
         fieldQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "FIELD_ID"));
         fieldQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "FIELD_NAME"));
         fieldQuery.addSelectColumn(Column.getColumn("IDMFResourceFields", "IS_ASCENDING"));
         DataObject fieldDO = CommonUtil.getPersistence(new boolean[0]).get(fieldQuery);
         defaultSortRow = fieldDO.isEmpty() ? null : fieldDO.getFirstRow("IDMFResourceFields");
      } catch (Exception var5) {
         logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }

      return defaultSortRow;
   }

   public static Column getColumnObject(DataObject columnDO, String resourceName, String fieldName, boolean onlyQueryColumn) {
      Column queryColumn = null;

      try {
         Row r = columnDO.getRow("IDMFResourceFields", new Criteria(Column.getColumn("IDMFResourceFields", "FIELD_NAME"), fieldName, 0));
         if (!(Boolean)r.get("IS_QUERY_COLUMN") && onlyQueryColumn) {
            return null;
         }

         String tableName = (String)r.get("TABLE_NAME");
         String queryColumnName = r.get("DB_COLUMN_NAME") != null ? (String)r.get("DB_COLUMN_NAME") : fieldName;
         if (r.get("DB_COLUMN_NAME") != null) {
            queryColumn = new Column(tableName, (String)r.get("DB_COLUMN_NAME"));
            queryColumn = IDMReportsHandler.getAggregateColumn(queryColumn, r.get("COLUMN_AGGREGATE_FUNCTION"));
            queryColumn.setColumnAlias(fieldName);
         } else {
            queryColumn = Column.getColumn(tableName, fieldName);
            queryColumn = IDMReportsHandler.getAggregateColumn(queryColumn, r.get("COLUMN_AGGREGATE_FUNCTION"));
         }

         if (r.get("COLUMN_AGGREGATE_FUNCTION") != null) {
            queryColumn.setColumnName(queryColumnName);
         }

         if (r.get("FUNCTION") != null) {
            JSONObject resourceParams = new JSONObject();
            resourceParams.put("RESOURCE_NAME", resourceName);
            resourceParams.put("ROW_INFO", r);
            resourceParams.put("FIELD_NAME", fieldName);
            Column functionColumn = IDMReportsHandler.getFunctionForColumn(resourceParams);
            queryColumn = (Column)(functionColumn != null ? functionColumn : Column.createFunction((String)r.get("FUNCTION"), new Object[]{queryColumn}));
            queryColumn.setColumnAlias(fieldName);
         }
      } catch (Exception var10) {
         logger.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
      }

      return queryColumn;
   }

   public static ArrayList<String> getNonDBColumns(DataObject columnsDO) throws DataAccessException {
      ArrayList<String> columnNames = new ArrayList<>();
      Iterator<Row> rows = columnsDO.getRows("IDMFResourceFields", new Criteria(Column.getColumn("IDMFResourceFields", "IS_QUERY_COLUMN"), false, 0));

      while (rows.hasNext()) {
         Row r = rows.next();
         columnNames.add((String)r.get("FIELD_NAME"));
      }

      return columnNames;
   }

   public static Criteria getCriteriaForDate(String tableName, String columnName, JSONArray dateRange, int query) {
      return getCriteriaForDate(Column.getColumn(tableName, columnName), dateRange, query);
   }

   public static Criteria getCriteriaForDate(Column tableCol, JSONArray dateRange, int query) {
      Criteria subCrit = null;

      try {
         Object[] dateRangeArr = new Object[dateRange.length()];

         for (int i = 0; i < dateRange.length(); i++) {
            dateRangeArr[i] = dateRange.get(i);
         }

         if (query == 0 || query == 14) {
            subCrit = new Criteria(tableCol, dateRangeArr, 14);
         }

         if (query == 1 || query == 15) {
            subCrit = new Criteria(tableCol, dateRangeArr, 15);
         } else if (query == 5) {
            Long endDate = Long.parseLong((String)dateRange.get(1));
            subCrit = new Criteria(tableCol, endDate, query);
         } else if (query == 7) {
            Long startDate = Long.parseLong((String)dateRange.get(0));
            subCrit = new Criteria(tableCol, startDate, 7);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }

      return subCrit;
   }

   public static Object parseDataValue(String columnName, Object columnValue, ADSResourceBundle rb) {
      LinkedHashMap<String, Object> lhm = new LinkedHashMap<>();
      JSONObject jsonObject = null;

      try {
         if (!columnName.equalsIgnoreCase("SUBJECT_ATTRIBUTES") && !columnName.equalsIgnoreCase("CLIENT_DETAILS")) {
            if (columnName.equalsIgnoreCase("REMARKS")) {
               try {
                  String value = (String)columnValue;
                  JSONTokener jt = new JSONTokener(value);
                  Object obj = jt.nextValue();
                  if (obj instanceof JSONObject) {
                     jsonObject = (JSONObject)obj;
                     if (jsonObject.length() == 0) {
                        return "-";
                     }

                     String[] name = null;
                     if (jsonObject.has("Params")) {
                        JSONArray params = jsonObject.optJSONArray("Params");
                        name = new String[params.length()];

                        for (int j = 0; j < params.length(); j++) {
                           name[j] = (String)params.get(j);
                        }
                     }

                     return jsonObject.has("Params")
                        ? MessageFormat.format(rb.getString(jsonObject.getString("key")), name)
                        : rb.getString(jsonObject.getString("key"));
                  }

                  if (obj instanceof JSONArray) {
                     JSONArray errors = (JSONArray)obj;
                     if (errors.length() == 0) {
                        return "-";
                     }

                     for (int i = 0; i < errors.length(); i++) {
                        JSONObject errorObject = errors.getJSONObject(i);
                        String details = errorObject.getString("detail");
                        String[] name = null;
                        String pointer = errorObject.getJSONObject("source").getString("pointer");
                        pointer = pointer.substring(pointer.lastIndexOf("/"));
                        if (pointer.length() > 1) {
                           pointer.substring(1);
                        } else {
                           String var10000 = "";
                        }

                        if (errorObject.has("Params")) {
                           JSONArray params = errorObject.optJSONArray("Params");
                           name = new String[params.length()];

                           for (int j = 0; j < params.length(); j++) {
                              name[j] = (String)params.get(j);
                           }
                        }

                        details = errorObject.has("Params") ? MessageFormat.format(rb.getString(details), name) : rb.getString(details);
                        errorObject.remove("Params");
                        errorObject.put("detail", details);
                     }

                     return errors.toString();
                  }
               } catch (Exception var16) {
                  logger.log(Level.SEVERE, "Error occured while parsing I18N audit data", (Throwable)var16);
               }
            }

            return columnValue;
         }

         jsonObject = new JSONObject((String)columnValue);
         List<String> requiredList = checkForValidRequestAttributes(jsonObject, null, rb);
         if (requiredList.size() < 1) {
            return null;
         }

         for (String key : requiredList) {
            String dispColumnName = getClientDisplayName(key, jsonObject, rb);
            String parseMethod = IDMReportUtils.RequestAttributes.valueOf(key).getParseMethod();
            Object valuex = jsonObject.get(key);
            if (parseMethod.length() > 0) {
               if (!key.startsWith("SAML_IDENTIFIER") && !key.startsWith("AUTH_IDENTIFIER") && !key.equals("SCIM_API_KEY")) {
                  Object customValue = IDMReportsHandler.getCustomSubjectAttributes(key, jsonObject.getString(key));
                  if ((!key.equalsIgnoreCase("LOGIN_REDIRECT_URI") || !customValue.equals("")) && customValue != null) {
                     lhm.put(dispColumnName, customValue);
                  }
               } else if (jsonObject.has("MODEL_ID")) {
                  dispColumnName = IDMAppHandler.getCustomAppAttributeName(key, String.valueOf(jsonObject.get("MODEL_ID")));
                  if (valuex != null && valuex != "") {
                     lhm.put(rb.getString(dispColumnName), valuex);
                  }
               }
            } else if (valuex instanceof String) {
               if (!StringUtils.isBlank((String)valuex)) {
                  valuex = checkIfChangeRequired((String)valuex, rb);
                  lhm.put(dispColumnName, valuex);
               } else {
                  lhm.put(dispColumnName, "-");
               }
            } else if (valuex instanceof Boolean) {
               String readableValue = rb.getString("idmf.common.text.failed");
               if ((Boolean)valuex) {
                  readableValue = rb.getString("idmf.common.text.successful");
               }

               lhm.put(dispColumnName, readableValue);
            } else {
               lhm.put(dispColumnName, valuex);
            }
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, var17.getMessage(), (Throwable)var17);
      }

      return new Gson().toJson(lhm, LinkedHashMap.class);
   }

   public static String parseLabel(String key) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle();
      return rb.getString(IDMReportUtils.RequestAttributes.valueOf(key).getClientMsg());
   }

   public static List<String> checkForValidRequestAttributes(JSONObject jsonObject, String[] additionalVisibility, ADSResourceBundle rb) {
      List<String> requiredList = new ArrayList<>();

      try {
         Iterator it = jsonObject.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            Object value = jsonObject.get(key);
            if (EnumUtils.isValidEnum(IDMReportUtils.RequestAttributes.class, key)) {
               IDMReportUtils.RequestAttributes VALUE = IDMReportUtils.RequestAttributes.valueOf(key);
               if (VALUE.getVisibility()) {
                  requiredList.add(key);
                  String data = value.toString();
                  if (!"".equals(VALUE.getDefaultMsg(rb))) {
                     data = VALUE.getDefaultMsg(rb);
                  }

                  if ("checkbox".equalsIgnoreCase(VALUE.getDataFieldType())) {
                     Boolean isEnabled = Boolean.parseBoolean(value.toString());
                     data = isEnabled ? VALUE.getEnabledMsg(rb) : VALUE.getDisabledMsg(rb);
                  }

                  jsonObject.put(key, data);
               }
            }
         }

         if (additionalVisibility != null) {
            for (String key : additionalVisibility) {
               requiredList.add(key);
            }
         }

         Collections.sort(requiredList, new Comparator<String>() {
            public int compare(String s, String t1) {
               try {
                  int sPriority = IDMReportUtils.RequestAttributes.valueOf(s).getPriority();
                  int t1Priority = IDMReportUtils.RequestAttributes.valueOf(t1).getPriority();
                  return sPriority - t1Priority;
               } catch (Exception var5) {
                  IDMReportUtils.logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
                  return 0;
               }
            }

            // $VF: synthetic method
            // $VF: bridge method
            @Override
            public int compare(Object var1, Object var2) {
               return this.compare((String)var1, (String)var2);
            }
         });
      } catch (Exception var10) {
         logger.log(Level.SEVERE, var10.getMessage(), (Throwable)var10);
      }

      return requiredList;
   }

   public static String getMapping(String key, JSONObject params, ADSResourceBundle rb) {
      try {
         if (EnumUtils.isValidEnum(IDMReportUtils.RequestAttributes.class, key)) {
            IDMReportUtils.RequestAttributes val = IDMReportUtils.RequestAttributes.valueOf(key);
            String keyLabel = val.getLabel();
            if (keyLabel != null && keyLabel.length() > 0 && params != null && params.has(keyLabel)) {
               return rb.getString(params.getString(keyLabel));
            }

            key = val.getClientMsg();
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }

      return key;
   }

   public static String getClientDisplayName(String key, JSONObject params, ADSResourceBundle rb) {
      try {
         String msgMap = getMapping(key, params, rb);
         if (msgMap != null) {
            key = rb.getString(msgMap);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return key;
   }

   public static String checkIfChangeRequired(String value, ADSResourceBundle rb) {
      try {
         if (mapRequestAttribute.contains(value)) {
            String msgMap = getMapping(value, null, rb);
            if (msgMap != null) {
               value = rb.getString(msgMap);
            }
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, var3.getMessage(), (Throwable)var3);
      }

      return value;
   }

   public static enum RequestAttributes {
      ENTITYID("idmf.applications.config.fields.entity_id", true, "", "", "", "", "", 145, "", ""),
      ACS_URL("idmf.applications.add_application.fields.acs_url", true, "", "", "", "", "", 147, "", ""),
      APP_NAME("idmf.applications.list_applications.columns.name.application_name", true, "", "", "", "", "", 142, "", ""),
      APPLICATION_NAME("idmf.applications.list_applications.columns.name.application_name", true, "", "", "", "", "", 141, "", ""),
      LOGIN_URL("idmf.applications.idp_info.login_url", true, "", "", "", "", "", 140, "", ""),
      DOMAIN_LABEL("idmf.applications.config.fields.domain_name", false, "", "", "", "", "", 50, "", ""),
      DOMAIN_IDENTIFIER("idmf.applications.config.fields.domain_id", true, "", "", "", "", "", 147, "DOMAIN_LABEL", ""),
      CUSTOM_LABEL("idmf.applications.config.fields.customdomain", false, "", "", "", "", "", 148, "", ""),
      CUSTOM_IDENTIFIER("idmf.applications.config.fields.customdomain", true, "", "", "", "", "", 149, "CUSTOM_LABEL", ""),
      IS_IDP_INITIATED_FLOW("idmf.applications.config.is_idp_initiated", false, "", "", "", "", "", 90, "", ""),
      IS_SCIM_ENABLED(
         "idmf.applications.config.is_scim_enabled", true, "", "", "checkbox", "idmf.common.text.enabled", "idmf.common.text.disabled", 100, "", ""
      ),
      IS_CREATE_USER(
         "idmf.applications.config.is_create_user_enabled", true, "", "", "checkbox", "idmf.common.text.enabled", "idmf.common.text.disabled", 120, "", ""
      ),
      IS_DELETE_USER(
         "idmf.applications.config.is_delete_user_enabled", true, "", "", "checkbox", "idmf.common.text.enabled", "idmf.common.text.disabled", 130, "", ""
      ),
      SCIM_IDENTIFIER("idmf.applications.config.fields.scim_id", true, "", "", "", "", "", 102, "SCIM_IDENTIFIER_LABEL", ""),
      SCIM_API_KEY("idmf.applications.config.fields.scim_api_key", true, "", "", "", "", "", 105, "SCIM_API_KEY_LABEL", "******"),
      BASE_DOMAIN_NAME("idmf.directory.add_directory.label.tenant_identifier", true, "", "", "", "", "", 150, "", ""),
      DAILY_SYNC_TIME_MIN("idmf.directory.directory_list.schedule.sync.time_min", true, "", "", "", "", "", 160, "", ""),
      DAILY_SYNC_TIME_HOUR("idmf.directory.directory_list.schedule.sync.time_hour", true, "", "", "", "", "", 170, "", ""),
      LAST_SYNCHED_STATUS("idmf.directory.columns.last_sync_status.name", false, "", "", "", "", "", 180, "", ""),
      SYNC_SETUP("idmf.directory.directory_list.sync_setup", true, "", "", "", "", "", 190, "", ""),
      STATUS("idmf.user.status.text.label", true, "", "", "", "", "", 200, "", ""),
      IS_ENABLED("idmf.applications.config.is_enabled", true, "", "", "checkbox", "idmf.common.text.enabled", "idmf.common.text.disabled", 205, "", ""),
      AZURE_AUTH_TOKEN_ID("idmf.directory.add_directory.azure_token_id", false, "", "", "", "", "", 210, "", ""),
      LDAP_SSL("idmf.directory.add_directory.label.ldap_ssl", false, "", "", "", "", "", 220, "", ""),
      CLIENT_IP("idmf.reports.app_access.columns.client_ip.label", true, "", "", "", "", "", 230, "", ""),
      CLIENT_OS("idmf.reports.app_access.columns.client_os.label", true, "", "", "", "", "", 240, "", ""),
      CLOSE_ACCOUNT_REASON("idmf.subscriptions.close_account.label.reason", true, "", "", "", "", "", 250, "", ""),
      CLOSE_ACCOUNT_COMMENTS("idmf.subscriptions.close_account.label.comments", true, "", "", "", "", "", 260, "", ""),
      CLIENT_BROWSER("idmf.reports.app_access.columns.client_browser.label", true, "", "", "", "", "", 270, "", ""),
      CLIENT_DEVICE("idmf.reports.app_access.columns.client_device.label", true, "", "", "", "", "", 280, "", ""),
      LDAP_PORT("idmf.directory.add_directory.label.ldap_port", false, "", "", "", "", "", 290, "", ""),
      LDAP_SERVER("idmf.directory.add_directory.label.ldap_server", false, "", "", "", "", "", 300, "", ""),
      DIRECTORY_NAME("idmf.directory.add_directory.label.directory_name", true, "", "", "", "", "", 310, "", ""),
      DIRECTORY_DISPLAY_NAME("idmf.directory.add_directory.label.directory_name", true, "", "", "", "", "", 320, "", ""),
      DIRECTORY_PROVIDER("idmf.directory.add_directory.label.directory_type_name", true, "", "", "", "", "", 330, "", ""),
      OPEN("idmf.subscription.text.account_restored", true, "", "", "", "", "", 340, "", ""),
      ACTIVE("idmf.common.text.enabled", true, "", "", "", "", "", 350, "", ""),
      INACTIVE("idmf.common.text.disabled", true, "", "", "", "", "", 360, "", ""),
      RELAY_STATE("idmf.applications.edit_application.labels.relay_state", true, "", "", "", "", "", 370, "", ""),
      ROLE("idmf.directory.users.columns.role.name", true, "", "", "", "", "", 380, "", ""),
      SYNCHED_OBJECTS("idmf.directory.columns.synched_objects.name", true, "", "", "", "", "", 390, "", ""),
      LOGOUT_URL("idmf.applications.idp_info.logout_url", true, "", "", "", "", "", 400, "", ""),
      ICON("idmf.applications.add_application.update_icon", true, "idmf.common.text.upload_file", "", "", "", "", 410, "", ""),
      DESCRIPTION("idmf.applications.add_application.fields.description", true, "", "", "", "", "", 420, "", ""),
      SP_METADATA("idmf.applications.add_application.from_metadata", true, "idmf.common.text.upload_file", "", "", "", "", 440, "", ""),
      VERIFICATION_MODE("idmf.domains.verification.verify_mode", true, "", "parseVerificationMode", "", "", "", 470, "", ""),
      IS_VERIFYING("idmf.domains.verification.is_verification", false, "", "", "", "", "", 460, "", ""),
      DOMAIN_NAME("idmf.domains.add_domain.domain_name", true, "", "", "", "", "", 450, "", ""),
      EMAIL_ID("idmf.common.text.email", true, "", "", "", "", "", 480, "", ""),
      FIRST_NAME("idmf.common.text.first_name", true, "", "", "", "", "", 490, "", ""),
      LAST_NAME("idmf.common.text.last_name", true, "", "", "", "", "", 500, "", ""),
      FULL_NAME("idmf.common.text.full_name", true, "", "", "", "", "", 510, "", ""),
      SET_ONPREM_LICENSE("idmf.subscription.onprem_license.upload", true, "idmf.common.text.upload_file", "", "", "", "", 520, "", ""),
      LICENSE_XML("idmf.common.text.license_file", false, "", "", "", "", "", 530, "", ""),
      EXPORT_DESCRIPTION("idmf.reports.export_description.name", true, "", "", "", "", "", 540, "", ""),
      PROFILE_NAME_FORMAT("idmf.personalise_settings.profile_name_format", true, "", "parseDropDownList", "", "", "", 550, "", ""),
      PRODUCT_LOGO("idmf.personalise_settings.product_logo", true, "idmf.common.text.upload_file", "", "", "", "", 560, "", ""),
      FAV_ICON("idmf.personalise_settings.fav_icon", true, "idmf.common.text.upload_file", "", "", "", "", 570, "", ""),
      SUPER_ADMIN("idmf.directory.users.role.super_admin"),
      ADMINISTRATOR("idmf.directory.users.role.admin"),
      USER("idmf.directory.users.role.user"),
      LOGO_IN_ALL_HEADER("idmf.reports.export_logo.text", true, "", "", "checkbox", "Enabled", "Disabled", 590, "", ""),
      BROWSER_TITLE("idmf.personalise_settings.browser_title_format", true, "", "", "", "", "", 580, "", ""),
      SCHEDULE_ENABLED(
         "idmf.admin.manage_license.license_scheduler_config.label.scheduler_enabled",
         true,
         "",
         "",
         "checkbox",
         "idmf.common.text.enabled",
         "idmf.common.text.disabled",
         590,
         "",
         ""
      ),
      SCHEDULE_TYPE("idmf.admin.manage_license.license_scheduler_config.label.scheduler_type", true, "", "", "", "", "", 600, "", ""),
      SCHEDULE_DAY_OF_WEEK("idmf.admin.manage_license.license_scheduler_config.label.scheduler_day_of_week", true, "", "", "", "", "", 605, "", ""),
      SCHEDULE_DATE_OF_MONTH("idmf.admin.manage_license.license_scheduler_config.label.scheduler_date_of_month", true, "", "", "", "", "", 608, "", ""),
      SCHEDULE_TIME_HOUR("idmf.admin.manage_license.license_scheduler_config.label.scheduler_time_hour", true, "", "", "", "", "", 610, "", ""),
      SCHEDULE_TIME_MIN("idmf.admin.manage_license.license_scheduler_config.label.scheduler_time_min", true, "", "", "", "", "", 620, "", ""),
      RUN_NOW("idmf.admin.manage_license.license_scheduler_config.label.run_now", true, "", "", "", "", "", 630, "", ""),
      HAS_MANAGE_LICENSE_CRITERIA("idmf.admin.manage_license.license_scheduler_config.label.has_manage_license_criteria", true, "", "", "", "", "", 640, "", ""),
      HAS_UNMANAGE_LICENSE_CRITERIA(
         "idmf.admin.manage_license.license_scheduler_config.label.has_unmanage_license_criteria", true, "", "", "", "", "", 650, "", ""
      ),
      IS_EXPIRATION_ALERT_ENABLED(
         "idmf.admin.manage_license.license_alert_config.label.expiration_alert_status",
         true,
         "",
         "",
         "checkbox",
         "idmf.common.text.enabled",
         "idmf.common.text.disabled",
         660,
         "",
         ""
      ),
      IS_COUNT_ALERT_ENABLED(
         "idmf.admin.manage_license.license_alert_config.label.license_alert_status",
         true,
         "",
         "",
         "checkbox",
         "idmf.common.text.enabled",
         "idmf.common.text.disabled",
         670,
         "",
         ""
      ),
      DAYS_TO_EXPIRE("idmf.admin.manage_license.license_alert_config.label.days_to_expire", true, "", "parseDropDownList", "", "", "", 680, "", ""),
      LICENSE_COUNT("idmf.admin.manage_license.license_alert_config.label.remaining_license_count", true, "", "", "", "", "", 690, "", ""),
      ADMIN_EMAILS("idmf.admin.manage_license.license_alert_config.label.admin_email_address", true, "", "", "", "", "", 700, "", ""),
      SUB_DOMAIN("idmf.common.text.sub_domain", true, "", "", "", "", "", 710, "", ""),
      IS_AUTH_PROVIDER_ENABLED(
         "idmf.admin.logon_settings.authentication_provider.status",
         true,
         "",
         "",
         "checkbox",
         "idmf.common.text.enabled",
         "idmf.common.text.disabled",
         720,
         "",
         ""
      ),
      LOGIN_REDIRECT_URI("idm.iamapps.config.fields.login_redirect_uri", true, "", "parseOAuthRedirectUrls", "", "", "", 740, "", ""),
      IDP_INITIATE_URL("idm.iamapps.app_config.fields.idp_initiate_url", true, "", "", "", "", "", 750, "", ""),
      JWKS_URL("idm.iamapps.custom.sso.oauth.jwks_url", true, "", "", "", "", "", 760, "", ""),
      ACCESS_TOKEN_LIFE_TIME("idm.iamapps.custom.sso.oauth.access_token_validity", true, "", "", "", "", "", 770, "", ""),
      CLIENT_AUTHENTICATION_METHOD("idm.iamapps.custom.sso.oauth.client_auth", true, "", "parseAppModules", "", "", "", 780, "", ""),
      OAUTH_KEY_ALGORITHM("idm.iamapps.custom.sso.oauth.key_algorithm", true, "", "", "", "", "", 790, "", ""),
      OAUTH_GRANT_TYPES("idm.iamapps.custom.sso.oauth.response_type", true, "", "parseAppModules", "", "", "", 800, "", ""),
      REFRESH_TOKEN_STATUS(
         "idm.iamapps.custom.sso.oauth.allow_refresh_token", true, "", "", "checkbox", "idmf.common.text.enabled", "idmf.common.text.disabled", 810, "", ""
      ),
      SCOPE("idm.iamapps.config.fields.default_scope", true, "", "parseAppModules", "", "", "", 820, "", ""),
      MODULES("idm.iamapps.app_config.module", true, "", "parseAppModules", "", "", "", 830, "", ""),
      AUTH_IDENTIFIER_1("", true, "", "parseCustomAppAttributeName", "", "", "", 840, "", ""),
      AUTH_IDENTIFIER_2("", true, "", "parseCustomAppAttributeName", "", "", "", 850, "", ""),
      AUTH_IDENTIFIER_3("", true, "", "parseCustomAppAttributeName", "", "", "", 860, "", ""),
      SAML_IDENTIFIER_1("", true, "", "parseCustomAppAttributeName", "", "", "", 870, "", ""),
      SAML_IDENTIFIER_2("", true, "", "parseCustomAppAttributeName", "", "", "", 880, "", ""),
      IS_AUTH_AUTHENTICATOR_ENABLED(
         "idmf.admin.logon_settings.authenticator.status", true, "", "", "checkbox", "idmf.common.text.enabled", "idmf.common.text.disabled", 730, "", ""
      ),
      LOGO_IN_ALL_HEADERS("idmf.reports.export_logo.text", true, "", "", "checkbox", "Enabled", "Disabled", 590, "", "");

      private final String respName;
      private final boolean isVisible;
      private final String defaultMsg;
      private final String dataFieldType;
      private final String parseMethod;
      private final String enabledMsg;
      private final String disabledMsg;
      private final int priority;
      private final String parseLabel;
      private final String maskedData;

      private RequestAttributes(
         String name,
         boolean visible,
         String defaultMsg,
         String parseMethod,
         String dataFieldType,
         String enabledMsg,
         String disabledMsg,
         int priority,
         String parseLabel,
         String maskedData
      ) {
         this.respName = name;
         this.isVisible = visible;
         this.defaultMsg = defaultMsg;
         this.parseMethod = parseMethod;
         this.dataFieldType = dataFieldType;
         this.enabledMsg = enabledMsg;
         this.disabledMsg = disabledMsg;
         this.priority = priority;
         this.parseLabel = parseLabel;
         this.maskedData = maskedData;
      }

      private RequestAttributes(String name) {
         this(name, true, null, null, null, null, null, -1, null, null);
      }

      public String getClientMsg() {
         return this.respName;
      }

      public boolean getVisibility() {
         return this.isVisible;
      }

      public String getDefaultMsg(ADSResourceBundle rb) throws Exception {
         return rb.getString(this.defaultMsg);
      }

      public String getParseMethod() throws Exception {
         return this.parseMethod;
      }

      public String getDataFieldType() {
         return this.dataFieldType;
      }

      public String getEnabledMsg(ADSResourceBundle rb) throws Exception {
         return rb.getString(this.enabledMsg);
      }

      public String getDisabledMsg(ADSResourceBundle rb) throws Exception {
         return rb.getString(this.disabledMsg);
      }

      public int getPriority() throws Exception {
         return this.priority;
      }

      public String getLabel() {
         return this.parseLabel;
      }

      public String getMaskedData() {
         return this.maskedData;
      }
   }

   public static enum UserImportType {
      MANUALLY("idmf.admin_audit.remarks.import_manually"),
      CSV("idmf.admin_audit.remarks.import_csv"),
      DIRECTORY("idmf.admin_audit.remarks.import_directory"),
      DIRECTORYSYNC("idmf.admin_audit.remarks.directory_sync");

      private final String template;

      private UserImportType(String templ) {
         this.template = templ;
      }

      public String getTemplate() {
         return this.template;
      }
   }
}
