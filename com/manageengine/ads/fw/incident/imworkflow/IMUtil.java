package com.manageengine.ads.fw.incident.imworkflow;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.iam.security.UploadedFileItem;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.credentials.BaseCredential;
import com.manageengine.ads.fw.common.credentials.CredentialHandler;
import com.manageengine.ads.fw.common.credentials.handler.BaseCredentialHandler;
import com.manageengine.ads.fw.common.credentials.handler.CredentialType;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.security.SecurityFileUtil;
import com.manageengine.ads.fw.common.user.UserHandler;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import com.manageengine.ads.fw.webhook.WebhookTemplate;
import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLHandshakeException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.apache.commons.io.FileUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IMUtil {
   protected static final Logger LOGGER = Logger.getLogger("ADSLogger");
   public static Hashtable execStatusVsReadableForm = new Hashtable();
   public static Hashtable execStatusVsIconClass = new Hashtable();
   public static IMWorkflowInterface imWFInterface = null;

   public static boolean isAuthorised(String action, Long userId) {
      return imWFInterface.isAuthorised(action, userId);
   }

   public static boolean isAuthorised(String action, HttpServletRequest request) {
      return imWFInterface.isAuthorised(action, request);
   }

   public static JSONArray getInputOptions(String name) throws Exception {
      return imWFInterface.getInputOptions(name);
   }

   public static void addDelegationDetails(JSONObject responseJson, Long userId) {
      try {
         imWFInterface.addDelegationDetails(responseJson, userId);
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public static String getIntegratedWFParam(String paramName) {
      String paramValue = null;

      try {
         DataObject dataObj = CommonUtil.getPersistence()
            .get("ADSIMWorkflowParams", new Criteria(Column.getColumn("ADSIMWorkflowParams", "PARAM_NAME"), paramName, 0));
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getRow("ADSIMWorkflowParams");
            paramValue = (String)row.get("PARAM_VALUE");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.INFO, "", (Throwable)var4);
      }

      return paramValue;
   }

   public static Properties getCredentials(Properties details, boolean getCommonCred) throws Exception {
      Properties prop = new Properties();
      if (!getCommonCred) {
         prop = imWFInterface.getWFCredentials(details);
         if (prop != null && !prop.isEmpty()) {
            prop.put("isCommonCred", false);
            return prop;
         }
      }

      if (details.get("credentialType") != null) {
         String credentialType = (String)details.get("credentialType");
         JSONArray credArr = getCredentialList(null, credentialType, true);
         if (!credArr.isEmpty()) {
            try {
               prop = JSONUtil.getProperties(credArr.getJSONObject(0));
               prop.put("isCommonCred", true);
            } catch (JSONException var6) {
               LOGGER.log(Level.INFO, "", (Throwable)var6);
            }
         }
      }

      return prop;
   }

   public static Long getAuthCredentialId(String credtype) {
      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMCredentials"));
         Criteria crit = new Criteria(Column.getColumn("ADSIMCredentials", "CRED_TYPE"), credtype, 0);
         query.addJoin(
            new Join(
               Table.getTable("ADSIMCredentials"), Table.getTable("ADSIMCredentialsVsAuthCredentials"), new String[]{"CRED_ID"}, new String[]{"CRED_ID"}, 2
            )
         );
         query.addSelectColumn(Column.getColumn("ADSIMCredentials", "*"));
         query.addSelectColumn(Column.getColumn("ADSIMCredentialsVsAuthCredentials", "*"));
         query.setCriteria(crit);
         DataObject dataObj = CommonUtil.getPersistence().get(query);
         return (Long)dataObj.getFirstRow("ADSIMCredentialsVsAuthCredentials").get("AUTH_CREDENTIAL_ID");
      } catch (DataAccessException var5) {
         LOGGER.log(Level.SEVERE, "Failed to get authCredentialId", (Throwable)var5);
         return -1L;
      }
   }

   public static boolean containsWindowsBlock(Long templateId) {
      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMDataBlock"));
         query.addJoin(new Join(Table.getTable("ADSIMDataBlock"), Table.getTable("ADSIMBlock"), new String[]{"BLOCK_ID"}, new String[]{"BLOCK_ID"}, 2));
         Criteria crit = new Criteria(Column.getColumn("ADSIMDataBlock", "TEMPLATE_ID"), templateId, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSIMBlock", "IS_WINDOWS"), true, 0));
         query.addSelectColumn(Column.getColumn("ADSIMBlock", "*"));
         query.addSelectColumn(Column.getColumn("ADSIMDataBlock", "*"));
         query.setCriteria(crit);
         DataObject dataObj = CommonUtil.getPersistence().get(query);
         if (!dataObj.isEmpty()) {
            return true;
         }
      } catch (Exception var4) {
         LOGGER.log(Level.INFO, "", (Throwable)var4);
      }

      return false;
   }

   public static boolean isDefaultTemplate(Long dataBlockId) {
      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMDataTemplate"));
         query.addJoin(
            new Join(Table.getTable("ADSIMDataTemplate"), Table.getTable("ADSIMDataBlock"), new String[]{"TEMPLATE_ID"}, new String[]{"TEMPLATE_ID"}, 2)
         );
         Criteria crit = new Criteria(Column.getColumn("ADSIMDataBlock", "DATA_BLOCK_ID"), dataBlockId, 0);
         query.addSelectColumn(Column.getColumn("ADSIMDataTemplate", "*"));
         query.addSelectColumn(Column.getColumn("ADSIMDataBlock", "*"));
         query.setCriteria(crit);
         DataObject dataObj = CommonUtil.getPersistence().get(query);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getRow("ADSIMDataTemplate");
            return (Boolean)row.get("IS_DEFAULT");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "", (Throwable)var5);
      }

      return false;
   }

   public static boolean isAllowedToEditTemplate(Long templateId, Long userId) {
      return isAllowedToEditTemplate(templateId, userId, "");
   }

   public static boolean isAllowedToEditTemplate(Long templateId, Long userId, String action) {
      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMDataTemplate"));
         Criteria crit = new Criteria(Column.getColumn("ADSIMDataTemplate", "STATUS"), 3, 1);
         crit = crit.and(new Criteria(Column.getColumn("ADSIMDataTemplate", "TEMPLATE_ID"), templateId, 0));
         if (!action.equals("disable") && !action.equals("enable") && !action.equals("view")) {
            crit = crit.and(new Criteria(Column.getColumn("ADSIMDataTemplate", "IS_DEFAULT"), false, 0));
         }

         if (!imWFInterface.isAdminUser(userId)) {
            Criteria userCriteria = new Criteria(Column.getColumn("ADSIMDataTemplate", "CREATED_BY"), userId, 0);
            if (action.equals("view")) {
               userCriteria = userCriteria.or(new Criteria(Column.getColumn("ADSIMDataTemplate", "IS_DEFAULT"), true, 0));
            }

            crit = crit.and(userCriteria);
         }

         query.addSelectColumn(Column.getColumn(null, "*"));
         query.setCriteria(crit);
         DataObject templateDO = CommonUtil.getPersistence().get(query);
         if (templateDO.isEmpty()) {
            return false;
         }
      } catch (Exception var6) {
         LOGGER.log(Level.INFO, "", (Throwable)var6);
      }

      return true;
   }

   public static boolean isAllowedToViewTemplate(Long templateId, Long userId) {
      return imWFInterface.isAllowedToViewTemplate(templateId, userId);
   }

   public static void getTemplateTableData(Long userId, JSONObject params, JSONObject templateJson, ADSResourceBundle rb) {
      try {
         JSONArray templatesJSONArr = new JSONArray();
         List<JSONObject> tempSortList = new ArrayList<>();
         JSONArray columnList = getTemplateDisplayColumnList();
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMDataTemplate"));
         Criteria crit = new Criteria(Column.getColumn("ADSIMDataTemplate", "STATUS"), 3, 1);
         if (!imWFInterface.isAdminUser(userId)) {
            Criteria userCriteria = new Criteria(Column.getColumn("ADSIMDataTemplate", "CREATED_BY"), userId, 0);
            userCriteria = userCriteria.or(new Criteria(Column.getColumn("ADSIMDataTemplate", "IS_DEFAULT"), true, 0));
            crit = crit.and(userCriteria);
         }

         final String sortColumn = params.optString("SORT_COLUMN", "TEMPLATE_NAME");
         final Boolean sortOrder = params.optBoolean("SORT_ORDER", true);
         String searchText = new String();
         boolean isSearch = params.optBoolean("IS_SEARCH");
         if (isSearch) {
            searchText = params.optString("SEARCH_TEXT", null).toLowerCase();
         }

         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addSortColumn(new SortColumn(Column.getColumn("ADSIMDataTemplate", sortColumn), sortOrder));
         if (crit != null) {
            query.setCriteria(crit);
         }

         DataObject templateDO = CommonUtil.getPersistence().get(query);
         if (!templateDO.isEmpty()) {
            boolean isWindows = System.getProperty("os.name").toLowerCase().startsWith("windows");
            Iterator it = templateDO.getRows("ADSIMDataTemplate");

            while (it.hasNext()) {
               Row templateRow = (Row)it.next();
               if (templateRow != null) {
                  JSONObject templateObj = new JSONObject();
                  Long templateId = (Long)templateRow.get("TEMPLATE_ID");
                  String templateName = rb.getString((String)templateRow.get("TEMPLATE_NAME"));
                  if ((!isSearch || templateName.toLowerCase().contains(searchText))
                     && (!(Boolean)templateRow.get("IS_DEFAULT") || isWindows || !containsWindowsBlock(templateId))) {
                     for (int i = 0; i < columnList.length(); i++) {
                        JSONObject colObj = columnList.getJSONObject(i);
                        String colName = colObj.optString("COLUMN_NAME", null);
                        templateObj.put("TEMPLATE_ID", templateId);
                        templateObj.put("STATUS", templateRow.get("STATUS"));
                        if (colObj.optBoolean("IS_EXT_SOURCE", false)) {
                           templateObj.put(colName, imWFInterface.getColumnValue(templateId, colName));
                        } else if (!colName.equalsIgnoreCase("ACTIONS") && !colName.equalsIgnoreCase("WORKFLOW_HISTORY")) {
                           if ((Boolean)templateRow.get("IS_DEFAULT")) {
                              templateObj.put(colName, StrUtil.htmlEscape(rb.getString(templateRow.get(colName).toString())));
                           } else {
                              templateObj.put(colName, rb.getString(StrUtil.htmlEscape(templateRow.get(colName).toString())));
                           }
                        }
                     }

                     templateObj.put("IS_DEFAULT", (Boolean)templateRow.get("IS_DEFAULT"));
                     tempSortList.add(templateObj);
                  }
               }
            }

            Collections.sort(tempSortList, new Comparator<JSONObject>() {
               public int compare(JSONObject o1, JSONObject o2) {
                  try {
                     String val1 = o1.optString(sortColumn).toLowerCase();
                     String val2 = o2.optString(sortColumn).toLowerCase();
                     return sortOrder ? val1.compareTo(val2) : val2.compareTo(val1);
                  } catch (Exception var5) {
                     IMUtil.LOGGER.log(Level.INFO, "", (Throwable)var5);
                     return 0;
                  }
               }

               // $VF: synthetic method
               // $VF: bridge method
               @Override
               public int compare(Object var1, Object var2) {
                  return this.compare((JSONObject)var1, (JSONObject)var2);
               }
            });
            int startIndex = 1;
            int range = tempSortList.size();
            if (params.has("RANGE") && params.has("START_INDEX")) {
               startIndex = params.getInt("START_INDEX");
               range = params.getInt("RANGE") + startIndex - 1;
            }

            if (range > tempSortList.size()) {
               range = tempSortList.size();
            }

            for (int ix = startIndex - 1; ix < range; ix++) {
               templatesJSONArr.put(tempSortList.get(ix));
            }
         }

         templateJson.put("columnList", columnList);
         templateJson.put("templateList", templatesJSONArr);
         templateJson.put("totalCount", tempSortList.size());
      } catch (Exception var23) {
         LOGGER.log(Level.INFO, "", (Throwable)var23);
      }
   }

   public static JSONArray getTemplateListJSON(long userId, JSONObject params) {
      return getTemplateListJSON(userId, params, true);
   }

   public static JSONArray getTemplateListJSON(Long userId, JSONObject params, Boolean includeDisabled) {
      Locale locale = I18NUtil.getLocale(I18NUtil.getLocaleId(userId));
      return getTemplateListJSON(userId, params, includeDisabled, locale);
   }

   public static JSONArray getTemplateListJSON(Long userId, JSONObject params, Boolean includeDisabled, Locale locale) {
      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(locale);
         return getTemplateListJSON(userId, params, includeDisabled, rb);
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "", (Throwable)var5);
         return null;
      }
   }

   public static JSONArray getTemplateListJSON(Long userId, JSONObject params, Boolean includeDisabled, ADSResourceBundle rb) throws Exception {
      JSONArray templatesJSONArr = new JSONArray();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMDataTemplate"));
         Criteria crit = new Criteria(Column.getColumn("ADSIMDataTemplate", "STATUS"), 3, 1);
         if (!imWFInterface.isAdminUser(userId)) {
            Criteria userCriteria = new Criteria(Column.getColumn("ADSIMDataTemplate", "CREATED_BY"), userId, 0);
            userCriteria = userCriteria.or(new Criteria(Column.getColumn("ADSIMDataTemplate", "IS_DEFAULT"), true, 0));
            crit = crit.and(userCriteria);
         }

         if (!includeDisabled) {
            crit = crit.and(new Criteria(Column.getColumn("ADSIMDataTemplate", "STATUS"), 2, 1));
         }

         if (params.optBoolean("IS_SEARCH")) {
            String searchText = params.optString("SEARCH_TEXT", null);
            crit = crit.and(new Criteria(Column.getColumn("ADSIMDataTemplate", "TEMPLATE_NAME"), searchText, 12));
         }

         Criteria customProductCriteria = imWFInterface.getCustomProductCriteria(params);
         if (Objects.nonNull(customProductCriteria)) {
            crit = crit.and(customProductCriteria);
         }

         String sortColumn = params.optString("SORT_COLUMN", "TEMPLATE_NAME");
         Boolean sortOrder = params.optBoolean("SORT_ORDER", true);
         if (params.has("RANGE") && params.has("START_INDEX")) {
            int startIndex = params.getInt("START_INDEX");
            int range = params.getInt("RANGE");
            query.setRange(new Range(startIndex, range));
         }

         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addSortColumn(new SortColumn(Column.getColumn("ADSIMDataTemplate", sortColumn), sortOrder));
         if (crit != null) {
            query.setCriteria(crit);
         }

         DataObject templateDO = CommonUtil.getPersistence().get(query);
         if (!templateDO.isEmpty()) {
            boolean isWindows = System.getProperty("os.name").toLowerCase().startsWith("windows");
            Iterator it = templateDO.getRows("ADSIMDataTemplate");

            while (it.hasNext()) {
               Row templateRow = (Row)it.next();
               if ((isWindows || !(Boolean)templateRow.get("IS_DEFAULT") || !containsWindowsBlock((Long)templateRow.get("TEMPLATE_ID"))) && templateRow != null
                  )
                {
                  JSONObject templateObj = new JSONObject();
                  templateObj.put("TEMPLATE_ID", templateRow.get("TEMPLATE_ID"));
                  boolean is_default = (Boolean)templateRow.get("IS_DEFAULT");
                  if (is_default) {
                     templateObj.put("TEMPLATE_NAME", rb.getString((String)templateRow.get("TEMPLATE_NAME")));
                     templateObj.put("TEMPLATE_DESCRIPTION", rb.getString((String)templateRow.get("TEMPLATE_DESCRIPTION")));
                  } else {
                     templateObj.put("TEMPLATE_NAME", (String)templateRow.get("TEMPLATE_NAME"));
                     templateObj.put("TEMPLATE_DESCRIPTION", (String)templateRow.get("TEMPLATE_DESCRIPTION"));
                  }

                  templateObj.put("CREATED_BY", templateRow.get("CREATED_BY"));
                  templateObj.put("CREATED_ON", templateRow.get("CREATED_ON"));
                  templateObj.put("LAST_MODIFIED", templateRow.get("LAST_MODIFIED"));
                  templateObj.put("STATUS", templateRow.get("STATUS"));
                  templatesJSONArr.put(templateObj);
               }
            }
         }

         return templatesJSONArr;
      } catch (Exception var16) {
         LOGGER.log(Level.INFO, "", (Throwable)var16);
         throw var16;
      }
   }

   public static String getTemplateName(Long userId, Long templateId) throws Exception {
      String templateName = null;
      if (templateId != null) {
         try {
            ADSResourceBundle rb = I18N.getInstance().getBundle(userId);
            SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMDataTemplate"));
            query.addSelectColumn(Column.getColumn(null, "*"));
            Criteria crit = new Criteria(Column.getColumn("ADSIMDataTemplate", "TEMPLATE_ID"), templateId, 0);
            if (crit != null) {
               query.setCriteria(crit);
            }

            DataObject templateDO = CommonUtil.getPersistence().get(query);
            if (!templateDO.isEmpty()) {
               Iterator it = templateDO.getRows("ADSIMDataTemplate");
               if (it.hasNext()) {
                  Row templateRow = (Row)it.next();
                  if (templateRow != null) {
                     boolean is_default = (Boolean)templateRow.get("IS_DEFAULT");
                     if (is_default) {
                        templateName = rb.getString((String)templateRow.get("TEMPLATE_NAME"));
                     } else {
                        templateName = (String)templateRow.get("TEMPLATE_NAME");
                     }
                  }
               }
            }
         } catch (Exception var10) {
            LOGGER.log(Level.INFO, "", (Throwable)var10);
            throw var10;
         }
      }

      return templateName;
   }

   public static JSONArray getTemplateDisplayColumnList() {
      JSONArray columnList = new JSONArray();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMTemplateColumns"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addSortColumn(new SortColumn(Column.getColumn("ADSIMTemplateColumns", "PRIORITY"), true));
         DataObject dataObj = CommonUtil.getPersistence().get(query);
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows("ADSIMTemplateColumns");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               if (row != null) {
                  JSONObject colObj = new JSONObject();
                  colObj.put("COLUMN_ID", (Long)row.get("COLUMN_ID"));
                  colObj.put("COLUMN_NAME", (String)row.get("COLUMN_NAME"));
                  colObj.put("COLUMN_DISPLAY_NAME", (String)row.get("COLUMN_DISPLAY_NAME"));
                  colObj.put("COLUMN_WIDTH", row.get("COLUMN_WIDTH") + "%");
                  colObj.put("PRIORITY", (Integer)row.get("PRIORITY"));
                  colObj.put("IS_SORTABLE", (Boolean)row.get("IS_SORTABLE"));
                  colObj.put("IS_EXT_SOURCE", (Boolean)row.get("IS_EXT_SOURCE"));
                  columnList.put(colObj);
               }
            }
         }
      } catch (Exception var6) {
         LOGGER.log(Level.INFO, "", (Throwable)var6);
      }

      return columnList;
   }

   public static Long getTemplateCount(Long userId, JSONObject params) {
      Long totalCount = 0L;

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSIMDataTemplate", "STATUS"), 3, 1);
         if (params.optBoolean("IS_SEARCH")) {
            String searchText = params.optString("SEARCH_TEXT", null);
            crit = new Criteria(Column.getColumn("ADSIMDataTemplate", "TEMPLATE_NAME"), searchText, 12);
         }

         totalCount = DBUtil.getCount("ADSIMDataTemplate", crit);
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "", (Throwable)var5);
      }

      return totalCount;
   }

   public static JSONArray getBlockTypeInputs(Long blockTypeId, boolean isForCache, JSONObject valueJson) {
      JSONArray blockInputOption = new JSONArray();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMBlockTypeInput"));
         query.setCriteria(new Criteria(Column.getColumn("ADSIMBlockTypeInput", "BLOCK_TYPE_ID"), blockTypeId, 0));
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addSortColumn(new SortColumn("ADSIMBlockTypeInput", "BLOCK_TYPE_INPUT_ID", true));
         DataObject dataObj = CommonUtil.getPersistence().get(query);
         Iterator it = dataObj.getRows("ADSIMBlockTypeInput");

         while (it.hasNext()) {
            JSONObject inputObj = new JSONObject();
            Row row = (Row)it.next();
            String value = "";
            if (row.get("DEFAULT_VALUE") != null) {
               value = isForCache ? (String)row.get("DEFAULT_VALUE") : rb.getString((String)row.get("DEFAULT_VALUE"));
            }

            String attribName = (String)row.get("ATTRIBUTE_NAME");
            if (valueJson != null) {
               value = valueJson.optString(attribName, null);
            }

            inputObj.put("ID", (Long)row.get("BLOCK_TYPE_INPUT_ID"));
            if (isForCache) {
               inputObj.put("LABEL", (String)row.get("LABEL"));
            } else {
               inputObj.put("LABEL", rb.getString((String)row.get("LABEL")));
            }

            if (((String)row.get("INPUT_TYPE")).equals("imworkflow/ad-reset-password")) {
               JSONObject pwdInp = new JSONObject(value);
               if (pwdInp.getString("RADIO").equalsIgnoreCase("custom")) {
                  pwdInp.put("customText", imWFInterface.decryptRequestString(pwdInp.getJSONArray("customText").toString()));
                  inputObj.put("VALUE", pwdInp.toString());
               } else {
                  inputObj.put("VALUE", value);
               }
            } else {
               inputObj.put("VALUE", value);
            }

            inputObj.put("ATTRIB_NAME", attribName);
            inputObj.put("INPUT_TYPE", (String)row.get("INPUT_TYPE"));
            inputObj.put("IS_EDITABLE", (Boolean)row.get("IS_EDITABLE"));
            inputObj.put("IS_VISIBLE", (Boolean)row.get("IS_VISIBLE"));
            inputObj.put("IS_MANDATORY", (Boolean)row.get("IS_MANDATORY"));
            inputObj.put("MAX_LENGTH", (Integer)row.get("MAX_LENGTH"));
            inputObj.put("MIN_VALUE", (Integer)row.get("MIN_VALUE"));
            inputObj.put("IS_CUSTOM_INPUT", (Boolean)row.get("IS_CUSTOM_INPUT"));
            if (row.get("PLACE_HOLDER_TEXT") != null) {
               inputObj.put("PLACE_HOLDER_TEXT", isForCache ? (String)row.get("PLACE_HOLDER_TEXT") : rb.getString((String)row.get("PLACE_HOLDER_TEXT")));
            }

            if (row.get("HELP_TEXT") != null) {
               inputObj.put("HELP_TEXT", isForCache ? (String)row.get("HELP_TEXT") : rb.getString((String)row.get("HELP_TEXT")));
            }

            inputObj.put("VALIDATION_IDS", getValidationIds((Long)row.get("BLOCK_TYPE_INPUT_ID"), (Boolean)row.get("IS_MANDATORY")));
            if (!isForCache) {
               inputObj.put(
                  "MAX_LEN_TEXT",
                  rb.handleGetObject(
                     "ads.incident_workflow.label_max_length", new String[]{rb.getString((String)row.get("LABEL")), row.get("MAX_LENGTH").toString()}
                  )
               );
            }

            if (isForCache) {
               getInputOptions((Long)row.get("BLOCK_TYPE_INPUT_ID"), null, inputObj);
               inputObj.put("MACROS", getInputMacros((Long)row.get("BLOCK_TYPE_INPUT_ID"), null));
            } else {
               getInputOptions((Long)row.get("BLOCK_TYPE_INPUT_ID"), rb, inputObj);
               inputObj.put("MACROS", getInputMacros((Long)row.get("BLOCK_TYPE_INPUT_ID"), rb));
            }

            blockInputOption.put(inputObj);
         }
      } catch (Exception var13) {
         LOGGER.log(Level.INFO, "", (Throwable)var13);
      }

      return blockInputOption;
   }

   public static JSONArray getBlockDataInput(Long dBlockId, ADSResourceBundle rb) {
      JSONArray blockInput = new JSONArray();

      try {
         boolean isDefaultTemplate = isDefaultTemplate(dBlockId);
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMDBlockInput"));
         query.addJoin(
            new Join(
               Table.getTable("ADSIMDBlockInput"),
               Table.getTable("ADSIMBlockTypeInput"),
               new String[]{"BLOCK_TYPE_INPUT_ID"},
               new String[]{"BLOCK_TYPE_INPUT_ID"},
               1
            )
         );
         query.addSelectColumn(Column.getColumn(null, "*"));
         Criteria crit = new Criteria(Column.getColumn("ADSIMDBlockInput", "DATA_BLOCK_ID"), dBlockId, 0);
         query.setCriteria(crit);
         DataObject dataBlockDO = CommonUtil.getPersistence().get(query);
         if (!dataBlockDO.isEmpty()) {
            Iterator it = dataBlockDO.getRows("ADSIMDBlockInput");

            while (it.hasNext()) {
               Row dataBlockRow = (Row)it.next();
               if (dataBlockRow != null) {
                  JSONObject dataBlockObj = new JSONObject();
                  Row row = dataBlockDO.getRow(
                     "ADSIMBlockTypeInput",
                     new Criteria(Column.getColumn("ADSIMBlockTypeInput", "BLOCK_TYPE_INPUT_ID"), (Long)dataBlockRow.get("BLOCK_TYPE_INPUT_ID"), 0)
                  );
                  String attribName = (String)row.get("ATTRIBUTE_NAME");
                  dataBlockObj.put("ID", (Long)row.get("BLOCK_TYPE_INPUT_ID"));
                  dataBlockObj.put("ATTRIB_NAME", attribName);
                  if (isDefaultTemplate) {
                     dataBlockObj.put("VALUE", rb.getString((String)dataBlockRow.get("VALUE")));
                     dataBlockObj.put("TEMPLATE_VALUE", rb.getString((String)dataBlockRow.get("VALUE")));
                  } else if (attribName.equalsIgnoreCase("passwordType")) {
                     JSONObject pwdInp = new JSONObject((String)dataBlockRow.get("VALUE"));
                     if (pwdInp.getString("RADIO").equalsIgnoreCase("custom")) {
                        pwdInp.put("customText", imWFInterface.decryptRequestString(pwdInp.getJSONArray("customText").toString()));
                        dataBlockObj.put("VALUE", pwdInp.toString());
                     } else {
                        dataBlockObj.put("VALUE", (String)dataBlockRow.get("VALUE"));
                     }
                  } else {
                     dataBlockObj.put("VALUE", (String)dataBlockRow.get("VALUE"));
                     dataBlockObj.put("TEMPLATE_VALUE", (String)dataBlockRow.get("VALUE"));
                  }

                  if (attribName.equalsIgnoreCase("webhookId")) {
                     WebhookTemplate template = new WebhookTemplate(Long.parseLong((String)dataBlockRow.get("VALUE")));
                     dataBlockObj.put("WEBHOOK_DETAILS", template.serializeToJson());
                  }

                  dataBlockObj.put("LABEL", rb.getString((String)row.get("LABEL")));
                  dataBlockObj.put("VALIDATION_IDS", getValidationIds((Long)row.get("BLOCK_TYPE_INPUT_ID"), (Boolean)row.get("IS_MANDATORY")));
                  dataBlockObj.put(
                     "MAX_LEN_TEXT",
                     rb.handleGetObject(
                        "ads.incident_workflow.label_max_length", new String[]{rb.getString((String)row.get("LABEL")), row.get("MAX_LENGTH").toString()}
                     )
                  );
                  dataBlockObj.put("INPUT_TYPE", (String)row.get("INPUT_TYPE"));
                  if (((String)row.get("INPUT_TYPE")).equalsIgnoreCase("select")) {
                     getInputOptions((Long)row.get("BLOCK_TYPE_INPUT_ID"), rb, dataBlockObj);
                     if ((Boolean)dataBlockObj.get("allOptions")) {
                        dataBlockObj.put("OPTIONS", imWFInterface.getInputOptions("ALL_FIELDS"));
                     }
                  } else {
                     dataBlockObj.put("MACROS", getInputMacros((Long)row.get("BLOCK_TYPE_INPUT_ID"), rb));
                  }

                  dataBlockObj.put("IS_EDITABLE", (Boolean)row.get("IS_EDITABLE"));
                  dataBlockObj.put("IS_VISIBLE", (Boolean)row.get("IS_VISIBLE"));
                  dataBlockObj.put("IS_MANDATORY", (Boolean)row.get("IS_MANDATORY"));
                  dataBlockObj.put("MAX_LENGTH", (Integer)row.get("MAX_LENGTH"));
                  dataBlockObj.put("MIN_VALUE", (Integer)row.get("MIN_VALUE"));
                  dataBlockObj.put("IS_CUSTOM_INPUT", (Boolean)row.get("IS_CUSTOM_INPUT"));
                  if (row.get("HELP_TEXT") != null) {
                     dataBlockObj.put("HELP_TEXT", rb.getString((String)row.get("HELP_TEXT")));
                  }

                  if (row.get("PLACE_HOLDER_TEXT") != null) {
                     dataBlockObj.put("PLACE_HOLDER_TEXT", rb.getString((String)row.get("PLACE_HOLDER_TEXT")));
                  }

                  blockInput.put(dataBlockObj);
               }
            }
         }
      } catch (Exception var13) {
         LOGGER.log(Level.INFO, "", (Throwable)var13);
      }

      return blockInput;
   }

   public static String getTemplateValue(Long dBlockId, Long blockTypeInputId, ADSResourceBundle rb) {
      String value = new String();

      try {
         boolean isDefaultTemplate = isDefaultTemplate(dBlockId);
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMDBlockInput"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         Criteria crit = new Criteria(Column.getColumn("ADSIMDBlockInput", "BLOCK_TYPE_INPUT_ID"), blockTypeInputId, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSIMDBlockInput", "DATA_BLOCK_ID"), dBlockId, 0));
         query.setCriteria(crit);
         DataObject dataObj = CommonUtil.getPersistence().get(query);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getRow("ADSIMDBlockInput");
            if (row.get("VALUE") != null) {
               if (isDefaultTemplate) {
                  value = rb.getString((String)row.get("VALUE"));
               } else {
                  value = (String)row.get("VALUE");
               }
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.INFO, "", (Throwable)var9);
      }

      return value;
   }

   public static void getInputOptions(Long blockTypeInputId, ADSResourceBundle rb, JSONObject json) throws Exception {
      JSONArray options = new JSONArray();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMBlockTypeInputOptions"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         Criteria crit = new Criteria(Column.getColumn("ADSIMBlockTypeInputOptions", "BLOCK_TYPE_INPUT_ID"), blockTypeInputId, 0);
         query.setCriteria(crit);
         DataObject dataObj = CommonUtil.getPersistence().get(query);
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows("ADSIMBlockTypeInputOptions");

            while (it.hasNext()) {
               JSONObject optObj = new JSONObject();
               Row row = (Row)it.next();
               if ((Boolean)row.get("IS_ALL_OPTIONS")) {
                  json.put("allOptions", true);
                  json.put("OPTIONS", options);
                  return;
               }

               if (row.get("EXT_SOURCE_NAME") != null) {
                  options = imWFInterface.getInputOptions((String)row.get("EXT_SOURCE_NAME"));
               } else {
                  if (rb == null) {
                     optObj.put("LABEL", (String)row.get("LABEL"));
                  } else {
                     optObj.put("LABEL", rb.getString((String)row.get("LABEL")));
                  }

                  optObj.put("VALUE", (String)row.get("VALUE"));
                  optObj.put("IS_SELECTED", (Boolean)row.get("IS_SELECTED"));
                  options.put(optObj);
               }
            }
         }
      } catch (Exception var10) {
         LOGGER.log(Level.INFO, "", (Throwable)var10);
      }

      json.put("allOptions", false);
      json.put("OPTIONS", options);
   }

   public static JSONArray getInputMacros(Long blockTypeInputId, ADSResourceBundle rb) {
      JSONArray options = new JSONArray();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMBlockTypeInputMacros"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         Criteria crit = new Criteria(Column.getColumn("ADSIMBlockTypeInputMacros", "BLOCK_TYPE_INPUT_ID"), blockTypeInputId, 0);
         query.setCriteria(crit);
         DataObject dataObj = CommonUtil.getPersistence().get(query);
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows("ADSIMBlockTypeInputMacros");

            while (it.hasNext()) {
               JSONObject optObj = new JSONObject();
               Row row = (Row)it.next();
               if (rb == null) {
                  optObj.put("title", (String)row.get("LABEL"));
               } else {
                  optObj.put("title", rb.getString((String)row.get("LABEL")));
               }

               optObj.put("value", (String)row.get("VALUE"));
               options.put(optObj);
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.INFO, "", (Throwable)var9);
      }

      return options;
   }

   public static String getValidationIds(Long blockTypeInputId, boolean isMandatory) {
      StringBuilder validationIds = new StringBuilder("validate-max-length");

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMBlockInputValidationIds"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addJoin(
            new Join(
               Table.getTable("ADSIMBlockInputValidationIds"),
               Table.getTable("ADSIMBlockInputVsValidationId"),
               new String[]{"VALIDATION_ID"},
               new String[]{"VALIDATION_ID"},
               2
            )
         );
         Criteria crit = new Criteria(Column.getColumn("ADSIMBlockInputVsValidationId", "BLOCK_TYPE_INPUT_ID"), blockTypeInputId, 0);
         query.setCriteria(crit);
         DataObject dataObj = CommonUtil.getPersistence().get(query);
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows("ADSIMBlockInputValidationIds");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               validationIds.append(" ");
               validationIds.append((String)row.get("VALIDATION_TYPE_NAME"));
            }
         }

         if (!validationIds.toString().contains("validate-number") && isMandatory) {
            validationIds.append(" validate-text");
         }
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "", (Throwable)var8);
      }

      return validationIds.toString();
   }

   public static void setDataBlockInput(Object dBlockId, JSONObject inputJson, DataObject dataObj) {
      try {
         Iterator it = inputJson.keys();

         while (it.hasNext()) {
            String key = (String)it.next();
            Row row = new Row("ADSIMDBlockInput");
            row.set("DATA_BLOCK_ID", dBlockId);
            row.set("BLOCK_TYPE_INPUT_ID", Long.parseLong(key));
            row.set("VALUE", inputJson.get(key));
            dataObj.addRow(row);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.INFO, "", (Throwable)var6);
      }
   }

   public static String getAttribName(Long inputTypeId) {
      String attribName = new String();

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         DataObject dataObj = CommonUtil.getPersistence()
            .get("ADSIMBlockTypeInput", new Criteria(Column.getColumn("ADSIMBlockTypeInput", "BLOCK_TYPE_INPUT_ID"), inputTypeId, 0));
         Row row = dataObj.getRow("ADSIMBlockTypeInput");
         attribName = (String)row.get("ATTRIBUTE_NAME");
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "", (Throwable)var5);
      }

      return attribName;
   }

   public static JSONObject getDataBlockInputJson(Long dBlockId, Boolean isCopy, ADSResourceBundle rb) {
      JSONObject blockInput = new JSONObject();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         boolean isDefaultTemplate = isDefaultTemplate(dBlockId);
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMDBlockInput"));
         query.addJoin(
            new Join(
               Table.getTable("ADSIMDBlockInput"),
               Table.getTable("ADSIMBlockTypeInput"),
               new String[]{"BLOCK_TYPE_INPUT_ID"},
               new String[]{"BLOCK_TYPE_INPUT_ID"},
               1
            )
         );
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.setCriteria(new Criteria(Column.getColumn("ADSIMDBlockInput", "DATA_BLOCK_ID"), dBlockId, 0));
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            if (isCopy) {
               if (isDefaultTemplate) {
                  blockInput.put(dataSet.getValue("BLOCK_TYPE_INPUT_ID").toString(), rb.getString((String)dataSet.getValue("VALUE")));
               } else {
                  blockInput.put(dataSet.getValue("BLOCK_TYPE_INPUT_ID").toString(), (String)dataSet.getValue("VALUE"));
               }
            } else if (isDefaultTemplate) {
               blockInput.put((String)dataSet.getValue("ATTRIBUTE_NAME"), rb.getString((String)dataSet.getValue("VALUE")));
            } else {
               blockInput.put((String)dataSet.getValue("ATTRIBUTE_NAME"), (String)dataSet.getValue("VALUE"));
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.INFO, "", (Throwable)var12);
      } finally {
         DBUtil.safeClose(null, dataSet, null, null, connection);
      }

      return blockInput;
   }

   public static JSONArray getBlockDataForEdit(Long templateId, ADSResourceBundle rb) {
      JSONArray blockInput = new JSONArray();

      try {
         DataObject dataBlockDO = CommonUtil.getPersistence()
            .get("ADSIMDataBlock", new Criteria(Column.getColumn("ADSIMDataBlock", "TEMPLATE_ID"), templateId, 0));
         if (!dataBlockDO.isEmpty()) {
            Iterator it = dataBlockDO.getRows("ADSIMDataBlock");

            while (it.hasNext()) {
               Row dataBlockRow = (Row)it.next();
               if (dataBlockRow != null) {
                  Long dataBlockId = (Long)dataBlockRow.get("DATA_BLOCK_ID");
                  JSONObject dataBlockObj = new JSONObject();
                  dataBlockObj.put("NAME", rb.getString((String)dataBlockRow.get("DATA_BLOCK_NAME")));
                  dataBlockObj.put("ID", dataBlockId);
                  dataBlockObj.put("INPUT", getBlockDataInput(dataBlockId, rb));
                  blockInput.put(dataBlockObj);
               }
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "", (Throwable)var8);
      }

      return blockInput;
   }

   public static JSONObject checkTemplateStatus(Long templateId, ADSResourceBundle rb) {
      JSONObject returnJson = new JSONObject();

      try {
         if (IMExecutionHandler.getInstance().isTemplateExecuting(templateId)) {
            returnJson.put("isExecuting", true);
         } else {
            returnJson.put("isExecuting", false);
         }

         String response = imWFInterface.checkTemplateStatus(templateId);
         if (response != null) {
            returnJson.put("message", response);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.INFO, "", (Throwable)var4);
      }

      return returnJson;
   }

   public static JSONArray getCredentialList(ADSResourceBundle rb) {
      return getCredentialList(rb, null, false);
   }

   public static JSONArray getCredentialList(ADSResourceBundle rb, String type, Boolean includePassword) {
      JSONArray credArr = new JSONArray();

      try {
         Criteria criteria = type != null ? new Criteria(Column.getColumn("ADSIMCredentials", "CRED_TYPE"), type, 0) : null;
         Iterator itr = DBUtil.getRows("ADSIMCredentials", "CRED_ID", true, criteria);

         while (itr != null && itr.hasNext()) {
            Row row = (Row)itr.next();
            JSONObject credJson = getCredentials((Long)row.get("CRED_ID"), Boolean.valueOf(!includePassword));
            credJson.put("CRED_TYPE", row.get("CRED_TYPE"));
            if (rb != null) {
               credJson.put("CRED_NAME", rb.getString((String)row.get("CRED_NAME")));
               if (row.get("PASSWORD_TYPE") != null) {
                  credJson.put("PASSWORD_TYPE", rb.getString((String)row.get("PASSWORD_TYPE")));
               } else {
                  credJson.put("PASSWORD_TYPE", "");
               }
            }

            credArr.put(credJson);
         }
      } catch (Exception var8) {
         LOGGER.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
      }

      return credArr;
   }

   public static JSONObject getCredentials(Long credId, Boolean hidePassword) {
      JSONObject credentialObj = new JSONObject();

      try {
         Iterator itr = DBUtil.getRows(
            "ADSIMCredentialsVsAuthCredentials", new Criteria(Column.getColumn("ADSIMCredentialsVsAuthCredentials", "CRED_ID"), credId, 0)
         );
         if (itr == null) {
            Row imCredRow = DBUtil.getFirstRow("ADSIMCredentials", new Criteria(Column.getColumn("ADSIMCredentials", "CRED_ID"), credId, 0));
            if (imCredRow != null) {
               CredentialType credType = new CredentialType((Long)imCredRow.get("AUTH_TYPE_ID"));
               WhitelistedReflectionHandler whitelistedReflectionHandler = new WhitelistedReflectionHandler();
               whitelistedReflectionHandler.forName(credType.getHandlerClass(), BaseCredentialHandler.class.getCanonicalName(), "");
               BaseCredentialHandler credHandler = (BaseCredentialHandler)whitelistedReflectionHandler.getConstructor(new Class[]{credType.getClass()})
                  .newInstance(credType);
               BaseCredential credentials = credHandler.getCredentialInstance();
               credentials.setCredentialType(credType);
               credentialObj = credentials.credentialJson(true);
               credentialObj.put("isEditCred", false);
            }
         } else {
            while (itr.hasNext()) {
               Row row = (Row)itr.next();
               Long authId = (Long)row.get("AUTH_CREDENTIAL_ID");
               BaseCredentialHandler credentialHandler = CredentialHandler.getInstanceFromId(authId);
               BaseCredential credentials = credentialHandler.getCredential(authId);
               credentialObj = credentials.credentialObject(hidePassword);
               credentialObj.put("AUTH_CREDENTIAL_ID", authId);
            }

            if (!credentialObj.has("isEditCred")) {
               credentialObj.put("isEditCred", true);
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, var9.getMessage(), (Throwable)var9);
      }

      return credentialObj;
   }

   public static HashMap addWFCredential(String type, JSONObject credentials, Boolean isEdit) {
      HashMap addStatus = new HashMap();

      try {
         BaseCredential credential = CredentialHandler.getCustomCredential(credentials);
         if (credentials.has("AUTH_CREDENTIAL_ID")) {
            credential.setAuthCredentialId(credentials.getLong("AUTH_CREDENTIAL_ID"));
            CredentialHandler.updateCredentialEntry(credential);
         } else {
            SelectQuery adsImCredentials = new SelectQueryImpl(Table.getTable("ADSIMCredentials"));
            adsImCredentials.addJoin(new Join("ADSIMCredentials", "ADSAuthCredentialTypes", new String[]{"AUTH_TYPE_ID"}, new String[]{"AUTH_TYPE_ID"}, 2));
            adsImCredentials.setCriteria(new Criteria(Column.getColumn("ADSIMCredentials", "CRED_TYPE"), type, 0));
            adsImCredentials.addSelectColumn(Column.getColumn("ADSIMCredentials", "CRED_ID"));
            adsImCredentials.addSelectColumn(Column.getColumn("ADSAuthCredentialTypes", "AUTH_TYPE_ID"));
            adsImCredentials.addSelectColumn(Column.getColumn("ADSAuthCredentialTypes", "AUTH_TYPE_NAME"));
            DataObject dObj = CommonUtil.getPersistence().get(adsImCredentials);
            String credType = (String)dObj.getFirstRow("ADSAuthCredentialTypes").get("AUTH_TYPE_NAME");
            long credID = (Long)dObj.getFirstRow("ADSIMCredentials").get("CRED_ID");
            credentials.put("TYPE", credType);
            addNewWfCredential(credential, credID);
         }

         addStatus.put("AUTH_ID", credential.getAuthCredentialId());
         imWFInterface.auditCredentialChange(0, type);
         if (credential.getAuthCredentialId() > 0L) {
            addStatus.put("STATUS_CODE", "0");
         } else {
            addStatus.put("STATUS_CODE", "-1");
         }
      } catch (Exception var10) {
         LOGGER.log(Level.INFO, "add workflow credential fail : " + var10.getMessage());
         addStatus.put("STATUS_CODE", var10.getMessage());
      }

      return addStatus;
   }

   public static void addNewWfCredential(BaseCredential credential, long credId) throws Exception {
      CredentialHandler.createNewCredentialEntry(credential);
      DataObject authDataObj = CommonUtil.getPersistence().constructDataObject();
      Row adsImCredVsAuthRow = new Row("ADSIMCredentialsVsAuthCredentials");
      adsImCredVsAuthRow.set("CRED_ID", credId);
      adsImCredVsAuthRow.set("AUTH_CREDENTIAL_ID", credential.getAuthCredentialId());
      authDataObj.addRow(adsImCredVsAuthRow);
      CommonUtil.getPersistence().add(authDataObj);
   }

   public static JSONObject getTemplateExecutionAudit(Long executionId, ADSResourceBundle rb, HttpSession session) {
      JSONObject executionJson = new JSONObject();
      DataSet dataSet = null;
      Connection connection = null;

      try {
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMExecutionAudit"));
         query.addSortColumn(new SortColumn(Column.getColumn("ADSIMExecutionAudit", "AUDIT_ID"), false));
         Criteria crit = new Criteria(Column.getColumn("ADSIMExecutionAudit", "EXECUTION_ID"), executionId, 0);
         if (!UserHandler.isAdmin()) {
            query.addJoin(new Join("ADSIMExecutionAudit", "ADSIMExecution", new String[]{"EXECUTION_ID"}, new String[]{"EXECUTION_ID"}, 2));
            query.addJoin(new Join("ADSIMExecution", "ADSIMDataTemplate", new String[]{"TEMPLATE_ID"}, new String[]{"TEMPLATE_ID"}, 2));
            Criteria userCriteria = new Criteria(Column.getColumn("ADSIMDataTemplate", "CREATED_BY"), UserHandler.getUserId(), 0);
            userCriteria = userCriteria.or(new Criteria(Column.getColumn("ADSIMDataTemplate", "IS_DEFAULT"), true, 0));
            crit = crit.and(userCriteria);
         }

         query.addSelectColumn(Column.getColumn(null, "*"));
         query.setCriteria(crit);
         dataSet = relationalAPI.executeQuery(query, connection);
         JSONArray executionArr = new JSONArray();

         while (dataSet.next()) {
            JSONObject jsonObj = new JSONObject();
            jsonObj.put("time", imWFInterface.formatDate((Long)dataSet.getValue("MODIFIED_TIME"), session));
            jsonObj.put("blockName", dataSet.getValue("BLOCK_NAME"));
            jsonObj.put("statusReadable", rb.getString((String)execStatusVsReadableForm.get((Integer)dataSet.getValue("STATUS"))));
            jsonObj.put("status", dataSet.getValue("STATUS"));
            String statusMessage = (String)dataSet.getValue("STATUS_MSG");
            if (statusMessage.length() > 1000) {
               jsonObj.put("isTruncate", true);
               jsonObj.put("fullMessage", statusMessage);
               jsonObj.put("statusMessage", statusMessage.substring(0, 30));
            } else {
               jsonObj.put("statusMessage", statusMessage);
               jsonObj.put("isTruncate", false);
            }

            executionArr.put(jsonObj);
         }

         executionJson.put("tableData", executionArr);
         executionJson.put("executionId", executionId);
         executionJson.put("isExecuting", IMExecutionHandler.getInstance().checkTemplateExecuting(executionId));
      } catch (Exception var15) {
         LOGGER.log(Level.INFO, "", (Throwable)var15);
      } finally {
         DBUtil.safeClose(null, dataSet, null, null, connection);
      }

      return executionJson;
   }

   public static JSONObject getExecutionHistory(
      Long templateId, int startIndex, int range, Long startDate, Long endDate, ADSResourceBundle rb, int resultFilter, HttpSession session, String searchText
   ) {
      JSONObject executionJson = new JSONObject();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMExecution"));
         Criteria crit = new Criteria(Column.getColumn("ADSIMExecution", "TEMPLATE_ID"), templateId, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSIMExecution", "MODIFIED_TIME"), startDate, 5));
         crit = crit.and(new Criteria(Column.getColumn("ADSIMExecution", "MODIFIED_TIME"), endDate, 7));
         if (resultFilter != -1) {
            crit = crit.and(new Criteria(Column.getColumn("ADSIMExecution", "STATUS"), resultFilter, 0));
         }

         Criteria searchCriteria = new Criteria(Column.getColumn("ADSIMExecution", "INPUT_NAME"), searchText, 12);
         JSONObject productCustomQueries = imWFInterface.getProductCustomQueries(searchText);
         if (productCustomQueries != null) {
            if (productCustomQueries.has("joins")) {
               for (Object join : (JSONArray)productCustomQueries.get("joins")) {
                  query.addJoin((Join)join);
               }
            }

            if (productCustomQueries.has("criterias")) {
               for (Object criteria : (JSONArray)productCustomQueries.get("criterias")) {
                  crit = crit.and((Criteria)criteria);
               }
            }

            if (productCustomQueries.has("searchCriterias")) {
               for (Object criteria : (JSONArray)productCustomQueries.get("searchCriterias")) {
                  searchCriteria = searchCriteria.or((Criteria)criteria);
               }
            }
         }

         if (searchText != null && searchText.length() > 0) {
            crit = crit.and(searchCriteria);
         }

         query.setCriteria(crit);
         if (productCustomQueries != null && productCustomQueries.has("selectColumns")) {
            ArrayList selectColumnList = new ArrayList();
            JSONArray selectColumnArray = productCustomQueries.getJSONArray("selectColumns");

            for (int i = 0; i < selectColumnArray.length(); i++) {
               Column selectColumn = (Column)selectColumnArray.get(i);
               selectColumnList.add(selectColumn);
            }

            query.addSelectColumns(selectColumnList);
         } else {
            query.addSelectColumn(Column.getColumn(null, "*"));
         }

         Long totalCount = DBUtil.getCount(query);
         query.addSortColumn(new SortColumn(Column.getColumn("ADSIMExecution", "EXECUTION_ID"), false));
         if (startIndex != -1 && range != -1) {
            query.setRange(new Range(startIndex, range));
         }

         DataObject dataObj = CommonUtil.getPersistence().get(query);
         boolean isExecuting = false;
         if (dataObj.isEmpty()) {
            executionJson.put("tableData", new JSONArray());
            executionJson.put("totalCount", 0);
         } else {
            executionJson.put("totalCount", totalCount);
            JSONArray executionArr = new JSONArray();
            Iterator it = dataObj.getRows("ADSIMExecution");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               if (row != null) {
                  JSONObject jsonObj = new JSONObject();
                  jsonObj.put("executionId", row.get("EXECUTION_ID"));
                  jsonObj.put("time", imWFInterface.formatDate((Long)row.get("MODIFIED_TIME"), session));
                  jsonObj.put("inputName", row.get("INPUT_NAME"));
                  imWFInterface.setProductCustomData(jsonObj, dataObj, (Long)row.get("EXECUTION_ID"));
                  int status = (Integer)row.get("STATUS");
                  if (status == 1) {
                     isExecuting = true;
                  }

                  jsonObj.put("status", status);
                  jsonObj.put("statusReadable", rb.getString((String)execStatusVsReadableForm.get((Integer)row.get("STATUS"))));
                  executionArr.put(jsonObj);
               }
            }

            executionJson.put("tableData", executionArr);
         }

         executionJson.put("isExecuting", isExecuting);
      } catch (Exception var22) {
         LOGGER.log(Level.INFO, "", (Throwable)var22);
      }

      return executionJson;
   }

   public static Long saveIMDataTemplate(IMDataTemplate templateObj, Long userId) {
      Long templateId = -1L;

      try {
         DataObject templateDO = CommonUtil.getPersistence().constructDataObject();
         Row row = templateObj.addRow();
         templateDO.addRow(row);
         DataAccess.fillGeneratedValues(templateDO);
         templateId = (Long)row.get("TEMPLATE_ID");
         JSONObject temp = new JSONObject();
         ArrayList<IMDBlock> imDataBlockList = templateObj.getDBlockList();

         for (int i = 0; i < imDataBlockList.size(); i++) {
            IMDBlock imDBlock = imDataBlockList.get(i);
            row = imDBlock.addRow(templateId);
            templateDO.addRow(row);
            setDataBlockInput(row.get("DATA_BLOCK_ID"), imDBlock.getInputDetails(), templateDO);
            temp.put(imDBlock.getDBlockId().toString(), row.get("DATA_BLOCK_ID"));
         }

         ArrayList<IMDLink> imDataLinkList = templateObj.getDLinkList();

         for (int i = 0; i < imDataLinkList.size(); i++) {
            IMDLink imDLink = imDataLinkList.get(i);
            row = imDLink.addRow(templateId, temp);
            templateDO.addRow(row);
         }

         CommonUtil.getPersistence().add(templateDO);
         auditTemplate(templateId, 0, userId, templateObj.getTemplateName());
      } catch (Exception var10) {
         LOGGER.log(Level.INFO, "", (Throwable)var10);
      }

      return templateId;
   }

   public static void updateIMDataTemplate(JSONObject templateData, Long userId, boolean isOverwrite) {
      try {
         IMDataTemplate templateObj = new IMDataTemplate(templateData);
         IMDataTemplate oldTemplateObj = new IMDataTemplate(templateObj.getTemplateId());
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMDataTemplate"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addJoin(
            new Join(Table.getTable("ADSIMDataTemplate"), Table.getTable("ADSIMDataBlock"), new String[]{"TEMPLATE_ID"}, new String[]{"TEMPLATE_ID"}, 1)
         );
         query.addJoin(
            new Join(Table.getTable("ADSIMDataBlock"), Table.getTable("ADSIMDBlockInput"), new String[]{"DATA_BLOCK_ID"}, new String[]{"DATA_BLOCK_ID"}, 1)
         );
         query.addJoin(
            new Join(Table.getTable("ADSIMDataTemplate"), Table.getTable("ADSIMDataLink"), new String[]{"TEMPLATE_ID"}, new String[]{"TEMPLATE_ID"}, 1)
         );
         Criteria crit = new Criteria(Column.getColumn("ADSIMDataTemplate", "TEMPLATE_ID"), templateObj.getTemplateId(), 0);
         query.setCriteria(crit);
         JSONArray imDBlockArray = templateData.getJSONArray("imDBlockArray");
         ArrayList<Long> dBlockIdList = new ArrayList<>();

         for (int i = 0; i < imDBlockArray.length(); i++) {
            dBlockIdList.add(imDBlockArray.getJSONObject(i).getLong("dBlockId"));
         }

         Criteria delCriteria = new Criteria(Column.getColumn("ADSIMDataBlock", "TEMPLATE_ID"), templateObj.getTemplateId(), 0);
         delCriteria = delCriteria.and(new Criteria(Column.getColumn("ADSIMDataBlock", "DATA_BLOCK_ID"), dBlockIdList.toArray(new Long[0]), 9));
         DataObject templateDO = CommonUtil.getPersistence().get(query);
         templateDO.deleteRows("ADSIMDataBlock", delCriteria);
         templateDO.deleteRows("ADSIMDataLink", new Criteria(Column.getColumn("ADSIMDataLink", "TEMPLATE_ID"), templateObj.getTemplateId(), 0));
         templateDO.deleteRows("ADSIMDBlockInput", new Criteria(Column.getColumn("ADSIMDBlockInput", "DATA_BLOCK_ID"), dBlockIdList.toArray(new Long[0]), 8));
         templateObj.updateTemplate(templateDO);
         ArrayList<IMDBlock> imDataBlockList = templateObj.getDBlockList();
         Row row = null;
         JSONObject temp = new JSONObject();
         JSONArray blockInputArray = new JSONArray();
         dBlockIdList = new ArrayList<>();

         for (int i = 0; i < imDataBlockList.size(); i++) {
            IMDBlock imDBlock = imDataBlockList.get(i);
            row = templateDO.getRow("ADSIMDataBlock", new Criteria(Column.getColumn("ADSIMDataBlock", "DATA_BLOCK_ID"), imDBlock.getDBlockId(), 0));
            if (row != null) {
               imDBlock.updateRow(row);
               templateDO.updateRow(row);
               dBlockIdList.add((Long)row.get("DATA_BLOCK_ID"));
               if (isOverwrite) {
                  JSONObject dataBlockObj = new JSONObject();
                  dataBlockObj.put("ID", row.get("DATA_BLOCK_ID"));
                  dataBlockObj.put("INPUT", imDBlock.getInputDetails());
                  blockInputArray.put(dataBlockObj);
               }
            } else {
               row = imDBlock.addRow(templateObj.getTemplateId());
               templateDO.addRow(row);
               JSONObject dataBlockObj = new JSONObject();
               dataBlockObj.put("ID", row.get("DATA_BLOCK_ID"));
               dataBlockObj.put("INPUT", imDBlock.getInputDetails());
               blockInputArray.put(dataBlockObj);
            }

            setDataBlockInput(row.get("DATA_BLOCK_ID"), imDBlock.getInputDetails(), templateDO);
            temp.put(imDBlock.getDBlockId().toString(), row.get("DATA_BLOCK_ID"));
         }

         ArrayList<IMDLink> imDataLinkList = templateObj.getDLinkList();

         for (int i = 0; i < imDataLinkList.size(); i++) {
            IMDLink imDLink = imDataLinkList.get(i);
            row = imDLink.addRow(templateObj.getTemplateId(), temp);
            templateDO.addRow(row);
         }

         CommonUtil.getPersistence().update(templateDO);
         ADSResourceBundle rb = I18N.getInstance().getBundle(userId);
         auditTemplate(templateObj.getTemplateId(), 4, userId, rb.getString(templateObj.getTemplateName()));
         IMDataTemplate newTemplateObj = new IMDataTemplate(templateObj.getTemplateId());
         imWFInterface.updateIMWFInputs(oldTemplateObj, newTemplateObj, templateObj.getTemplateId(), blockInputArray, dBlockIdList, isOverwrite);
      } catch (Exception var18) {
         LOGGER.log(Level.INFO, "", (Throwable)var18);
      }
   }

   public static Boolean getTemplateStatus(Long templateId, int status) {
      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMDataTemplate"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         Criteria crit = new Criteria(Column.getColumn("ADSIMDataTemplate", "TEMPLATE_ID"), templateId, 0);
         crit = crit.and(new Criteria(Column.getColumn("ADSIMDataTemplate", "STATUS"), status, 0));
         query.setCriteria(crit);
         DataObject dataObj = CommonUtil.getPersistence().get(query);
         return dataObj.isEmpty() ? false : true;
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "", (Throwable)var5);
         return false;
      }
   }

   public static JSONObject updateTemplateStatus(JSONObject params, ADSResourceBundle rb) {
      JSONObject status = new JSONObject();

      try {
         String action = params.optString("action", null);
         Long templateId = params.getLong("templateId");
         int templateStatus = 2;
         String sSTATUS = "ads.incident_workflow.successfully_disabled";
         if (params.optBoolean("isConfirm") && !IMExecutionHandler.getInstance().interruptTask(templateId, params.getLong("USER_ID"))) {
            status.put("eSTATUS", rb.getString("ads.incident_workflow.error_occured"));
            return status;
         }

         if (action.equals("enable")) {
            templateStatus = 1;
            sSTATUS = rb.getString("ads.incident_workflow.successfully_enabled");
         } else if (action.equals("delete")) {
            templateStatus = 3;
            sSTATUS = "ads.incident_workflow.successfully_deleted";
            LOGGER.log(Level.INFO, "Workflow template delete :: " + templateId);
         }

         DataObject templateDO = CommonUtil.getPersistence()
            .get("ADSIMDataTemplate", new Criteria(Column.getColumn("ADSIMDataTemplate", "TEMPLATE_ID"), templateId, 0));
         Row row = templateDO.getRow("ADSIMDataTemplate");
         row.set("STATUS", templateStatus);
         templateDO.updateRow(row);
         CommonUtil.getPersistence().update(templateDO);
         auditTemplate(templateId, templateStatus, params.getLong("USER_ID"), rb.getString((String)row.get("TEMPLATE_NAME")));
         status.put("sSTATUS", sSTATUS);
      } catch (Exception var10) {
         Exception ex = var10;

         try {
            status.put("eSTATUS", ex.getMessage());
         } catch (Exception var9) {
            LOGGER.log(Level.INFO, "", (Throwable)var9);
         }

         LOGGER.log(Level.INFO, "", (Throwable)var10);
      }

      return status;
   }

   public static void auditTemplate(Long templateId, int changeType, Long userId, String templateName) {
      try {
         DataObject dataObj = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("ADSIMTemplateAudit");
         row.set("TEMPLATE_ID", templateId);
         row.set("CHANGE_TYPE", changeType);
         row.set("MODIFIED_BY", userId);
         row.set("MODIFIED_TIME", System.currentTimeMillis());
         dataObj.addRow(row);
         CommonUtil.getPersistence().add(dataObj);
         imWFInterface.auditTemplateChange(dataObj, templateName);
      } catch (Exception var6) {
         LOGGER.log(Level.INFO, "", (Throwable)var6);
      }
   }

   public static JSONObject executeWorkflow(JSONObject requestJSON) throws Exception {
      JSONObject response = new JSONObject();
      Long templateId = requestJSON.getLong("TEMPLATE_ID");
      String templateName = requestJSON.optString("TEMPLATE_NAME");
      String inputName = requestJSON.optString("INPUT_NAME", null);
      JSONObject customInputs = new JSONObject(requestJSON.optString("CUSTOM_INPUT", null));
      String inputId = requestJSON.optString("INPUT_ID", null);
      Long profileId = requestJSON.optLong("PROFILE_ID", 0L);
      if (!getTemplateStatus(templateId, 1)) {
         LOGGER.info("The IM Workflow template is not enabled so skipping template execution...");
         throw BaseStatusCode.getBaseStatusCode(7427);
      } else {
         HashMap inputDetails = imWFInterface.getInputDetails(customInputs, inputId, templateId, inputName, true, profileId);
         Long executionId = executeWorkflow(templateId, inputName, inputDetails);
         if (executionId != IMWorkflowConstants.DEFAULT_EXECUTION_ID) {
            response.put("EXECUTION_ID", executionId);
            imWFInterface.updateExecutionStatus(inputId, executionId, templateName, inputName);
            return response;
         } else {
            throw BaseStatusCode.getBaseStatusCode(65535);
         }
      }
   }

   public static synchronized Long executeWorkflow(Long templateId, String inputName, HashMap inputDetails) {
      Long executionId = IMWorkflowConstants.DEFAULT_EXECUTION_ID;

      try {
         DataObject dataObj = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("ADSIMExecution");
         row.set("TEMPLATE_ID", templateId);
         row.set("INPUT_NAME", inputName);
         row.set("MODIFIED_TIME", System.currentTimeMillis());
         row.set("STATUS", 1);
         row.set("STATUS_MSG", "ads.incident_workflow.status.inputs_received");
         dataObj.addRow(row);
         CommonUtil.getPersistence().add(dataObj);
         executionId = (Long)row.get("EXECUTION_ID");
         IMExecuteTemplateAction task = new IMExecuteTemplateAction(templateId, executionId, inputDetails);
         IMExecutionHandler.getInstance().addTask(task, executionId, templateId);
      } catch (Exception var7) {
         LOGGER.log(Level.INFO, "", (Throwable)var7);
      }

      return executionId;
   }

   public static synchronized void auditExecutionCompleted(Long executionId, int status, String statusMessage) {
      try {
         DataObject dataObj = CommonUtil.getPersistence()
            .get("ADSIMExecution", new Criteria(Column.getColumn("ADSIMExecution", "EXECUTION_ID"), executionId, 0));
         Row row = dataObj.getRow("ADSIMExecution");
         row.set("MODIFIED_TIME", System.currentTimeMillis());
         row.set("STATUS", status);
         row.set("STATUS_MSG", statusMessage);
         dataObj.updateRow(row);
         CommonUtil.getPersistence().update(dataObj);
      } catch (Exception var5) {
         LOGGER.log(Level.INFO, "", (Throwable)var5);
      }
   }

   public static Boolean checkTemplateName(String templateName, ADSResourceBundle rb) {
      Boolean isExists = true;

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSIMDataTemplate", "STATUS"), 3, 1);
         DataObject dataObj = CommonUtil.getPersistence().get("ADSIMDataTemplate", crit);
         Row row = dataObj.getRow("ADSIMDataTemplate", new Criteria(Column.getColumn("ADSIMDataTemplate", "TEMPLATE_NAME"), templateName, 0));
         if (row == null) {
            isExists = false;
         }

         Iterator it = dataObj.getRows("ADSIMDataTemplate", new Criteria(Column.getColumn("ADSIMDataTemplate", "IS_DEFAULT"), true, 0));

         while (it.hasNext()) {
            row = (Row)it.next();
            String name = rb.getString((String)row.get("TEMPLATE_NAME"));
            if (name.equalsIgnoreCase(templateName)) {
               isExists = true;
               break;
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "", (Throwable)var8);
      }

      return isExists;
   }

   public static Boolean checkTemplateExists(Long templateId, JSONArray inputArray) {
      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMDataTemplate"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addJoin(
            new Join(Table.getTable("ADSIMDataTemplate"), Table.getTable("ADSIMDataBlock"), new String[]{"TEMPLATE_ID"}, new String[]{"TEMPLATE_ID"}, 2)
         );
         Criteria crit = new Criteria(Column.getColumn("ADSIMDataTemplate", "STATUS"), 3, 1);
         crit = crit.and(new Criteria(Column.getColumn("ADSIMDataTemplate", "TEMPLATE_ID"), templateId, 0));
         query.setCriteria(crit);
         DataObject dataObj = CommonUtil.getPersistence().get(query);
         if (dataObj.isEmpty()) {
            return false;
         }

         if (inputArray != null) {
            for (int i = 0; i < inputArray.length(); i++) {
               JSONObject input = inputArray.getJSONObject(i);
               Row row = dataObj.getRow(
                  "ADSIMDataBlock", new Criteria(Column.getColumn("ADSIMDataBlock", "DATA_BLOCK_ID"), Long.parseLong(input.get("DATA_BLOCK_ID").toString()), 0)
               );
               if (row == null) {
                  return false;
               }
            }
         }
      } catch (Exception var8) {
         LOGGER.log(Level.INFO, "", (Throwable)var8);
         return false;
      }

      return true;
   }

   public static Hashtable<Long, JSONObject> getExecutionStatus(JSONArray executionIdList, ADSResourceBundle rb) {
      Hashtable<Long, JSONObject> executionStatus = new Hashtable<>();

      try {
         Long[] executionIdArray = JSONUtil.toLongArray(executionIdList);
         DataObject dataObj = getExecutionStatusDO(executionIdArray);
         if (!dataObj.isEmpty()) {
            Iterator<Row> iterator = dataObj.getRows("ADSIMExecution");

            while (iterator.hasNext()) {
               Row row = iterator.next();
               int status = (Integer)row.get("STATUS");
               Long executionId = (Long)row.get("EXECUTION_ID");
               executionStatus.put(executionId, getExecutionStatus(status, rb));
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.INFO, "", (Throwable)var9);
      }

      return executionStatus;
   }

   public static JSONObject getExecutionStatus(Long executionId, ADSResourceBundle rb) {
      int status = executionId != IMWorkflowConstants.DEFAULT_EXECUTION_ID ? getExecutionStatusValue(executionId) : -1;
      return getExecutionStatus(status, rb);
   }

   public static JSONObject getExecutionStatus(int status, ADSResourceBundle rb) {
      JSONObject executionStatus = new JSONObject();
      if (status == -1) {
         executionStatus.put("STATUS_CODE", 0);
         executionStatus.put("STATUS", "-");
      } else if (status != 2 && status != 1) {
         executionStatus.put("STATUS_CODE", 3);
         executionStatus.put("STATUS", getExecutionStatusMsg(3, rb));
      } else {
         executionStatus.put("STATUS_CODE", status);
         executionStatus.put("STATUS", getExecutionStatusMsg(status, rb));
      }

      return executionStatus;
   }

   public static Properties getExecutionStatus(Long executionId) {
      Properties props = new Properties();
      int status = getExecutionStatusValue(executionId);
      props.put("status", status);
      props.put("statusReadable", (String)execStatusVsReadableForm.get(status));
      return props;
   }

   public static String getExecutionStatusMsg(Long executionId, ADSResourceBundle rb) {
      return rb.getString((String)execStatusVsReadableForm.get(getExecutionStatusValue(executionId)));
   }

   public static String getExecutionStatusMsg(int status, ADSResourceBundle rb) {
      return rb.getString((String)execStatusVsReadableForm.get(status));
   }

   public static int getExecutionStatusValue(Long executionId) {
      int status = 0;

      try {
         DataObject dataObj = getExecutionStatusDO(executionId);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getRow("ADSIMExecution");
            status = (Integer)row.get("STATUS");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.INFO, "", (Throwable)var4);
      }

      return status;
   }

   public static DataObject getExecutionStatusDO(Long[] executionId) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("ADSIMExecution", "EXECUTION_ID"), executionId, 8);
      return getExecutionStatusDO(criteria);
   }

   public static DataObject getExecutionStatusDO(Long executionId) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("ADSIMExecution", "EXECUTION_ID"), executionId, 0);
      return getExecutionStatusDO(criteria);
   }

   public static DataObject getExecutionStatusDO(Criteria criteria) throws Exception {
      SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMExecution"));
      if (!UserHandler.isAdmin()) {
         query.addJoin(new Join("ADSIMExecution", "ADSIMDataTemplate", new String[]{"TEMPLATE_ID"}, new String[]{"TEMPLATE_ID"}, 2));
         Criteria userCriteria = new Criteria(Column.getColumn("ADSIMDataTemplate", "CREATED_BY"), AuthUtil.getUserCredential().getUserId(), 0);
         userCriteria = userCriteria.or(new Criteria(Column.getColumn("ADSIMDataTemplate", "IS_DEFAULT"), true, 0));
         criteria = criteria.and(userCriteria);
      }

      query.addSelectColumn(Column.getColumn(null, "*"));
      query.setCriteria(criteria);
      return CommonUtil.getPersistence().get(query);
   }

   public static JSONObject getLocalFilePath(HttpServletRequest request, File file, boolean isDuplicateFileCheck, String time) throws Exception {
      JSONObject returnJson = null;
      List<UploadedFileItem> uploadedFileItems = SecurityRequestWrapper.getInstance(request).getMultipartFiles();
      File uploadedFile = null;
      if (!file.exists()) {
         file.mkdirs();
      }

      if (uploadedFileItems.size() == 0) {
         returnJson = new JSONObject();
         returnJson.put("status", "fileNotFound");
         return returnJson;
      } else {
         for (UploadedFileItem uploadedFileItem : uploadedFileItems) {
            String fileName = uploadedFileItem.getFileName();
            uploadedFile = new File(file + File.separator + fileName);
            if (SecurityFileUtil.getFile(uploadedFile.getCanonicalPath(), file + File.separator) != null) {
               if (uploadedFile.exists() && isDuplicateFileCheck) {
                  returnJson = new JSONObject();
                  returnJson.put("status", "duplicate");
                  returnJson.put("fileLocation", time + File.separator + uploadedFile.getName());
                  return returnJson;
               }

               FileUtils.moveFile(uploadedFileItem.getUploadedFile(), uploadedFile);
            }
         }

         returnJson = new JSONObject();
         returnJson.put("status", "success");
         returnJson.put("fileLocation", time + File.separator + uploadedFile.getName());
         return returnJson;
      }
   }

   public static String exportAction(JSONObject details) {
      return imWFInterface.exportAction(details);
   }

   public static void downloadFile(HttpServletRequest request, HttpServletResponse response) {
      imWFInterface.downloadFile(request, response);
   }

   public static String getEmailBody(String message, JSONObject mailProps) {
      return imWFInterface.getEmailBody(message, mailProps);
   }

   public static void stopIncidentWorkflows() {
      try {
         DataObject dataObj = CommonUtil.getPersistence().get("ADSIMExecution", new Criteria(Column.getColumn("ADSIMExecution", "STATUS"), 1, 0));
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows("ADSIMExecution");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               row.set("MODIFIED_TIME", System.currentTimeMillis());
               row.set("STATUS", 6);
               row.set("STATUS_MSG", "ads.incident_workflow.help_text.exec_interrupted");
               dataObj.updateRow(row);
            }
         }

         CommonUtil.getPersistence().update(dataObj);
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public static IMDBlock getFirstBlockForExecution(ArrayList<IMDBlock> imDataBlockList, ArrayList<IMDLink> imDataLinkList) {
      Long firstBlockId = -1L;
      new Hashtable();
      if (imDataBlockList.size() == 1) {
         return imDataBlockList.get(0);
      } else {
         if (imDataLinkList.size() == 1) {
            firstBlockId = imDataLinkList.get(0).getSourceBlockId();
         } else {
            ArrayList<Long> srcIdList = new ArrayList<>();
            ArrayList<Long> destIdList = new ArrayList<>();

            for (IMDLink imDLink : imDataLinkList) {
               srcIdList.add(imDLink.getSourceBlockId());
               destIdList.add(imDLink.getDestinationBlockId());
            }

            for (Long id : srcIdList) {
               if (!destIdList.contains(id)) {
                  firstBlockId = id;
                  break;
               }
            }
         }

         return getDataBlock(firstBlockId, imDataBlockList);
      }
   }

   public static IMDBlock getDataBlock(Long imDBlockId, ArrayList<IMDBlock> imDataBlockList) {
      for (IMDBlock imDBlock : imDataBlockList) {
         if (imDBlockId.equals(imDBlock.getDBlockId())) {
            return imDBlock;
         }
      }

      return null;
   }

   public static boolean isDailyLimitExceeded(String notifType) {
      return imWFInterface.isDailyLimitExceeded(notifType);
   }

   public static void updateDailyCount(String notifType) {
      imWFInterface.updateDailyCount(notifType);
   }

   public static String getSeverityString(String severity, String hostType, String formatID) {
      return imWFInterface.getSeverityString(severity, hostType, formatID);
   }

   public static boolean checkCredentials(String deviceType) {
      JSONArray credArr = getCredentialList(null, deviceType, true);
      if (credArr.length() != 0) {
         try {
            JSONObject prop = (JSONObject)credArr.get(0);
            if (prop.has("USERNAME") && !prop.isNull("USERNAME") && prop.getString("USERNAME") != "") {
               return false;
            }
         } catch (JSONException var3) {
            LOGGER.log(Level.INFO, "", (Throwable)var3);
         }
      }

      return imWFInterface.checkCredentials(deviceType);
   }

   public static JSONObject updateWorkflowDetailsInProfile(JSONObject requestJSON, Long userId) throws Exception {
      Long templateId = requestJSON.getLong("TEMPLATE_ID");
      if (!getTemplateStatus(templateId, 1)) {
         LOGGER.info("The IM Workflow template is not enabled so skipping template execution...");
         throw BaseStatusCode.getBaseStatusCode(7427);
      } else {
         Boolean status = imWFInterface.updateWorkflowDetailsInProfile(requestJSON, userId);
         if (!status) {
            throw BaseStatusCode.getBaseStatusCode(7426);
         } else {
            return new JSONObject().put("STATUS", status);
         }
      }
   }

   public static JSONObject getConfiguredWorkFlow(JSONObject requestJSON, Long userId) throws Exception {
      try {
         Long profileId = requestJSON.getLong("PROFILE_ID");
         JSONObject response = imWFInterface.getConfiguredWorkFlow(profileId, userId);
         if (response == null) {
            throw BaseStatusCode.getBaseStatusCode(7427);
         } else if (!response.optBoolean("STATUS", false)) {
            throw BaseStatusCode.getBaseStatusCode(7426);
         } else {
            return response;
         }
      } catch (Exception var4) {
         LOGGER.log(Level.INFO, "Exception occurred in IMUtil.getConfiguredWorkFlow : ", (Throwable)var4);
         throw BaseStatusCode.getBaseStatusCode(7427);
      }
   }

   public static String inputStreamToStr(InputStream input) {
      StringBuilder totalOutput = new StringBuilder();
      String output = "";

      try {
         BufferedReader br1 = new BufferedReader(new InputStreamReader(input));

         while ((output = br1.readLine()) != null) {
            totalOutput.append(output);
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return totalOutput.toString();
   }

   public static Integer getAPIResponseCode(HttpURLConnection connection) throws Exception {
      try {
         return connection.getResponseCode();
      } catch (UnknownHostException var2) {
         LOGGER.log(Level.WARNING, var2.getMessage());
         throw new Exception("00000002");
      } catch (SocketTimeoutException var3) {
         LOGGER.log(Level.WARNING, var3.getMessage());
         throw new Exception("00000524");
      } catch (SSLHandshakeException var4) {
         LOGGER.log(Level.WARNING, var4.getMessage());
         throw new Exception("00000006");
      } catch (SSLException var5) {
         LOGGER.log(Level.WARNING, var5.getMessage());
         throw new Exception("00000004");
      } catch (SocketException var6) {
         LOGGER.log(Level.WARNING, var6.getMessage());
         throw new Exception("00000524");
      } catch (MalformedURLException var7) {
         throw new Exception("00000524");
      } catch (Exception var8) {
         throw new Exception(var8.getMessage());
      }
   }

   static {
      try {
         String imWFInterfaceStr = CommonUtil.getProductParamValue("IM_WF_INTERFACE");
         if (imWFInterfaceStr != null && imWFInterfaceStr.length() > 0) {
            Class imWFInterfaceClass = Class.forName(imWFInterfaceStr);
            imWFInterface = (IMWorkflowInterface)imWFInterfaceClass.newInstance();
         }
      } catch (Exception var2) {
         LOGGER.log(Level.INFO, "", (Throwable)var2);
      }

      execStatusVsReadableForm.put(0, "ads.incident_workflow.exec_status.unknown");
      execStatusVsReadableForm.put(1, "ads.incident_workflow.exec_status.executing");
      execStatusVsReadableForm.put(2, "ads.incident_workflow.success");
      execStatusVsReadableForm.put(3, "ads.incident_workflow.failed");
      execStatusVsReadableForm.put(4, "ads.incident_workflow.exec_status.completed_unknown");
      execStatusVsReadableForm.put(5, "ads.incident_workflow.exec_status.completed_errors_occured");
      execStatusVsReadableForm.put(6, "ads.incident_workflow.exec_status.interrupted");
      execStatusVsReadableForm.put(7, "ads.incident_workflow.exec_status.scheduled");
      execStatusVsIconClass.put(1, "fw-make-inline-block icon-loading-sm");
      execStatusVsIconClass.put(2, "fw-inline-icon fw-icn-status-alert-success fw-mr-4 fw-ml-m4");
      execStatusVsIconClass.put(3, "fw-inline-icon fw-icn-status-alert-danger fw-mr-4 fw-ml-m4");
   }
}
