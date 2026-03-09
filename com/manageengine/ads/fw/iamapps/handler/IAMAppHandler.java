package com.manageengine.ads.fw.iamapps.handler;

import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.iamapps.IAMConstants;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Stack;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.codec.digest.DigestUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public class IAMAppHandler extends IAMConstants {
   private static Logger logger = Logger.getLogger(IAMAppHandler.class.getName());
   public static final int SSO_SUPPORT_FLAG = 1;
   public static final int PWD_SYNC_SUPPORT_FLAG = 2;
   public static final int BOTH_SSO_SYNC = 3;
   public static final int SAML_URL_FIELD_FLAG = 1;
   public static final int DOMAIN_FIELD_FLAG = 2;
   public static final int ACS_URL_FIELD_FLAG = 4;
   public static final int ENTITY_ID_FIELD_FLAG = 8;
   public static final int ALL_SSO_CONFIG_FIELD_FLAG = 15;
   public static final String PWD_SYNC_APPS_TYPE = "pwdsync";
   public static final String SSO_APPS_TYPE = "sso";
   public static final String CONFIGURED_APPS_TYPE = "configured";
   public static final String ALL_APPS = "all";
   public static final String CUSTOM_SSO_TYPE = "customSSO";

   public static JSONObject getClassLocationInJSON(long pId, String apiName) {
      JSONObject val = new JSONObject();

      try {
         ArrayList tablesList = new ArrayList();
         tablesList.add("ADSIAMAppAPIs");
         tablesList.add("ADSIAMApplications");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppAPIs", "APP_ID"), pId, 0);
         Criteria critWithAPI = c.and(new Criteria(Column.getColumn("ADSIAMAppAPIs", "API_NAME"), apiName, 0));
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, critWithAPI);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         Iterator itr = dataobject.getRows("ADSIAMAppAPIs", critWithAPI);
         Iterator itrForAPI = dataobject.getRows("ADSIAMApplications", c);

         while (itr.hasNext() && itrForAPI.hasNext()) {
            Row row = (Row)itr.next();
            Row apiRow = (Row)itrForAPI.next();
            val.put("CLASS_LOCATION", (String)row.get("API_CLASS_NAME"));
            val.put("PROVIDER_NAME", (String)apiRow.get("APP_NAME"));
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, "", (Throwable)var14);
      }

      return val;
   }

   public static String getClassLocation(long pId, String apiName) {
      new JSONObject();
      String classLocation = "";

      try {
         ArrayList tablesList = new ArrayList();
         tablesList.add("ADSIAMAppAPIs");
         tablesList.add("ADSIAMApplications");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppAPIs", "APP_ID"), pId, 0);
         Criteria c2 = c.and(new Criteria(Column.getColumn("ADSIAMAppAPIs", "API_NAME"), apiName, 0));
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c2);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         Iterator it = dataobject.getRows("ADSIAMAppAPIs", c2);

         while (it.hasNext()) {
            Row s = (Row)it.next();
            classLocation = (String)s.get("API_CLASS_NAME");
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, "", (Throwable)var13);
      }

      return classLocation;
   }

   public static String getClassLocation(String appName, String apiName) {
      return getClassLocation(apiName, "APP_NAME", appName);
   }

   public static String getClassLocation(String apiName, String proColName, Object proColValue) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMApplications", proColName), proColValue, 0);
         c = c.and(new Criteria(Column.getColumn("ADSIAMAppAPIs", "API_NAME"), apiName, 0));
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSIAMApplications");
         tableList.add("ADSIAMAppAPIs");
         DataObject dO = CommonUtil.getPersistence().get(tableList, c);
         if (!dO.isEmpty()) {
            Row row = dO.getRow("ADSIAMAppAPIs");
            return (String)row.get("API_CLASS_NAME");
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
      }

      return null;
   }

   public static Long getConfigId(String hostName) {
      Long configid = 0L;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "HOST_NAME"), hostName, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfig", c);
         if (dataobject.isEmpty()) {
            return null;
         }

         Row r = dataobject.getFirstRow("ADSIAMAppConfig");
         configid = (Long)r.get("APP_CONFIG_ID");
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return configid;
   }

   public static boolean setHostStatus(JSONArray cId, boolean status) {
      boolean ret = true;
      long[] acId = new long[cId.length()];

      try {
         for (int i = 0; i < cId.length(); i++) {
            acId[i] = Long.valueOf(cId.get(i).toString());
         }

         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_CONFIG_ID"), acId, 8, false);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfig", c);
         Iterator config = dataobject.getRows("ADSIAMAppConfig");

         while (config.hasNext()) {
            Row r = (Row)config.next();
            r.set("IS_ENABLED", status);
            dataobject.updateRow(r);
         }

         CommonUtil.getPersistence().update(dataobject);
      } catch (Exception var8) {
         ret = false;
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return ret;
   }

   public static boolean deleteHosts(JSONArray cId) {
      boolean ret = true;
      long[] acId = new long[cId.length()];

      try {
         for (int i = 0; i < cId.length(); i++) {
            acId[i] = Long.valueOf(cId.get(i).toString());
         }

         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_CONFIG_ID"), acId, 8, false);
         CommonUtil.getPersistence().delete(c);
      } catch (Exception var4) {
         ret = false;
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return ret;
   }

   public static Long getConfigId(String hostName, Long appId) {
      Long configid = 0L;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "HOST_NAME"), hostName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_ID"), appId, 0));
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfig", c);
         if (dataobject.isEmpty()) {
            return null;
         }

         Row r = dataobject.getFirstRow("ADSIAMAppConfig");
         configid = (Long)r.get("APP_CONFIG_ID");
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }

      return configid;
   }

   public static Long getAppIdForConfigId(long cId) {
      ArrayList tablesList = new ArrayList();
      tablesList.add("ADSIAMAppConfig");
      tablesList.add("ADSIAMApplications");
      boolean[] isLeftJoins = new boolean[tablesList.size()];
      Arrays.fill(isLeftJoins, true);

      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_CONFIG_ID"), cId, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSIAMApplications");
            return (Long)r.get("APP_ID");
         }
      } catch (Exception var9) {
         logger.log(Level.INFO, "", (Throwable)var9);
      }

      return null;
   }

   public static Boolean isSSOModuleEnabled(String configId) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_CONFIG_ID"), configId, 0);
         c = c.and(new Criteria(Column.getColumn("ADSIAMAppConfigParams", "PARAM_NAME"), "MODULES", 0));
         c = c.and(new Criteria(Column.getColumn("ADSIAMAppConfig", "IS_ENABLED"), true, 0));
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSIAMAppConfig");
         tableList.add("ADSIAMAppConfigParams");
         DataObject dO = CommonUtil.getPersistence().get(tableList, c);
         if (!dO.isEmpty()) {
            Iterator<Row> rowIterator = dO.getRows("ADSIAMAppConfigParams");

            while (rowIterator.hasNext()) {
               String modules = (String)rowIterator.next().get("PARAM_VALUE");
               if (modules.contains("SSO")) {
                  return true;
               }
            }
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "", (Throwable)var6);
      }

      return false;
   }

   public static JSONArray getProviders(String appType, JSONObject appFilterRequest) {
      JSONArray providers = null;
      ArrayList tablesList = new ArrayList();
      tablesList.add("ADSIAMApplications");
      tablesList.add("ADSIAMApplicationsProps");
      Criteria appsCrit = null;
      String iamAppRange = CommonUtil.getProductParamValue("IAMAppDisplayRange");
      int range = iamAppRange != null ? Integer.parseInt(iamAppRange) : 25;
      range = range > 0 ? range : 25;
      boolean[] isLeftJoins = new boolean[tablesList.size()];
      Arrays.fill(isLeftJoins, true);

      try {
         Boolean sortOrder = appFilterRequest.has("SORT_ORDER") ? appFilterRequest.getBoolean("SORT_ORDER") : null;
         String searchAppsKey = appFilterRequest.optString("SEARCH_APP", null);
         if (appType.equals("sso")) {
            appsCrit = new Criteria(Column.getColumn("ADSIAMApplicationsProps", "SUPPORTED_OPERATIONS_BIT"), 1, 0);
            appsCrit = appsCrit.or(new Criteria(Column.getColumn("ADSIAMApplicationsProps", "SUPPORTED_OPERATIONS_BIT"), 3, 0));
         } else if (appType.equals("pwdsync")) {
            appsCrit = new Criteria(Column.getColumn("ADSIAMApplicationsProps", "SUPPORTED_OPERATIONS_BIT"), 2, 0);
            appsCrit = appsCrit.or(new Criteria(Column.getColumn("ADSIAMApplicationsProps", "SUPPORTED_OPERATIONS_BIT"), 3, 0));
         } else if (appType.equals("configured")) {
            appsCrit = new Criteria(Column.getColumn("ADSIAMApplications", "APP_NAME"), getListOfConfiguredApps(), 8);
         } else if (appType.equals("customSSO")) {
            appsCrit = new Criteria(Column.getColumn("ADSIAMApplicationsProps", "IS_CUSTOM_SAML_APP"), true, 0);
         } else if (appType.equals("all")) {
            appsCrit = null;
         } else {
            long categoryId = getCategoryId(appType);
            appsCrit = new Criteria(Column.getColumn("ADSIAMApplicationsProps", "CATEGORY_ID"), categoryId, 0);
         }

         if (searchAppsKey != null && !searchAppsKey.equals("")) {
            if (appsCrit != null) {
               appsCrit = appsCrit.and(new Criteria(Column.getColumn("ADSIAMApplications", "DISPLAY_NAME"), searchAppsKey, 12));
            } else {
               appsCrit = new Criteria(Column.getColumn("ADSIAMApplications", "DISPLAY_NAME"), searchAppsKey, 12);
            }
         }

         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, appsCrit);
         if (sortOrder == null) {
            query.addSortColumn(new SortColumn(Column.getColumn("ADSIAMApplicationsProps", "IS_CUSTOM_SAML_APP"), false));
            query.addSortColumn(new SortColumn(Column.getColumn("ADSIAMApplications", "APP_ID"), true));
         } else if (sortOrder != null) {
            query.addSortColumn(new SortColumn(Column.getColumn("ADSIAMApplications", "DISPLAY_NAME"), sortOrder));
         }

         RelationalAPI rapi = RelationalAPI.getInstance();
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         if (!dataobject.isEmpty()) {
            providers = new JSONArray();
            Iterator it = dataobject.getRows("ADSIAMApplications");

            while (it.hasNext()) {
               JSONObject provider = new JSONObject();
               Row r = (Row)it.next();
               String pName = (String)r.get("APP_NAME");
               Long provId = (Long)r.get("APP_ID");
               provider.put("APP_ID", provId);
               provider.put("APP_NAME", pName);
               provider.put("ICON_STYLE", r.get("ICON_STYLE"));
               provider.put("DISPLAY_NAME", r.get("DISPLAY_NAME"));
               provider.put("PRIORITY", r.get("PRIORITY"));
               provider.put("SP_BIG_ICON", r.get("SP_BIG_ICON"));
               provider.put("SP_SMALL_ICON", r.get("SP_SMALL_ICON"));
               Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_ID"), (Long)r.get("APP_ID"), 0);
               int count = 0;
               dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfig", c);
               count = dataobject.size("ADSIAMAppConfig");
               if (count > 0) {
                  provider.put("COUNT", count);
               }

               providers.put(provider);
            }
         }
      } catch (Exception var20) {
         logger.log(Level.INFO, "", (Throwable)var20);
      }

      return providers;
   }

   public static JSONArray getProviders() {
      return getProviders("all", new JSONObject());
   }

   public static void deleteHost(long configId) {
      Criteria c = null;

      try {
         c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_CONFIG_ID"), configId, 0, false);
         CommonUtil.getPersistence().delete(c);
      } catch (Exception var4) {
         logger.log(Level.INFO, "Wrong configuration ID");
         logger.log(Level.INFO, "", (Throwable)var4);
      }
   }

   public static JSONObject getHostDetails(long cId) {
      JSONObject host = null;
      ArrayList tablesList = new ArrayList();
      tablesList.add("ADSIAMAppConfig");
      tablesList.add("ADSIAMAppConfigParams");
      boolean[] isLeftJoins = new boolean[tablesList.size()];
      Arrays.fill(isLeftJoins, true);

      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_CONFIG_ID"), cId, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         if (!dataobject.isEmpty()) {
            host = new JSONObject();
            Row r = dataobject.getFirstRow("ADSIAMAppConfig");
            host.put("APP_ID", r.get("APP_ID").toString());
            host.put("APP_CONFIG_ID", r.get("APP_CONFIG_ID").toString());
            host.put("HOST_NAME", r.get("HOST_NAME"));
            String hostDispName = (String)r.get("HOST_DISPLAY_NAME");
            if (hostDispName != null && !hostDispName.equals("")) {
               host.put("HOST_DISPLAY_NAME", hostDispName);
            }

            host.put("DESCRIPTION", r.get("DESCRIPTION"));
            host.put("AUTH_TOKEN", r.get("AUTH_TOKEN"));
            host.put("USER_NAME", r.get("USER_NAME"));
            host.put("PASSWORD", r.get("PASSWORD"));
            host.put("IS_ENABLED", r.get("IS_ENABLED"));
            host.put("IS_DEFAULT_APP", r.get("IS_DEFAULT_APP"));
            String hostConfigIdentifier = (String)r.get("CONFIG_IDENTIFIER");
            if (hostConfigIdentifier != null && !hostConfigIdentifier.equals("")) {
               host.put("CONFIG_IDENTIFIER", hostConfigIdentifier);
            }

            if (dataobject.containsTable("ADSIAMAppConfigParams")) {
               Iterator params = dataobject.getRows("ADSIAMAppConfigParams");

               while (params.hasNext()) {
                  r = (Row)params.next();
                  host.put((String)r.get("PARAM_NAME"), r.get("PARAM_VALUE"));
               }
            }
         }
      } catch (Exception var12) {
         logger.log(Level.INFO, "", (Throwable)var12);
      }

      return host;
   }

   public static JSONObject getHosts(long providerId) {
      JSONObject hosts = null;
      ArrayList tablesList = new ArrayList();
      tablesList.add("ADSIAMAppConfig");
      tablesList.add("ADSIAMAppConfigParams");
      boolean[] isLeftJoins = new boolean[tablesList.size()];
      Arrays.fill(isLeftJoins, true);

      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_ID"), providerId, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         if (!dataobject.isEmpty()) {
            hosts = new JSONObject();
            Iterator config = dataobject.getRows("ADSIAMAppConfig");

            while (config.hasNext()) {
               Row r = (Row)config.next();
               JSONObject host = new JSONObject();
               String cId = r.get("APP_CONFIG_ID").toString();
               host.put("HOST_NAME", r.get("HOST_NAME"));
               String hostDispName = (String)r.get("HOST_DISPLAY_NAME");
               if (hostDispName != null && !hostDispName.equals("")) {
                  host.put("HOST_DISPLAY_NAME", hostDispName);
               }

               host.put("DESCRIPTION", r.get("DESCRIPTION"));
               host.put("AUTH_TOKEN", r.get("AUTH_TOKEN"));
               host.put("USER_NAME", r.get("USER_NAME"));
               host.put("IS_ENABLED", r.get("IS_ENABLED"));
               host.put("IS_DEFAULT_APP", r.get("IS_DEFAULT_APP"));
               String hostConfigIdentifier = (String)r.get("CONFIG_IDENTIFIER");
               if (hostConfigIdentifier != null && !hostConfigIdentifier.equals("")) {
                  host.put("CONFIG_IDENTIFIER", hostConfigIdentifier);
               }

               if (dataobject.containsTable("ADSIAMAppConfigParams")) {
                  Iterator params = dataobject.getRows(
                     "ADSIAMAppConfigParams", new Criteria(Column.getColumn("ADSIAMAppConfigParams", "APP_CONFIG_ID"), cId, 0)
                  );

                  while (params.hasNext()) {
                     r = (Row)params.next();
                     host.put((String)r.get("PARAM_NAME"), r.get("PARAM_VALUE"));
                  }
               }

               hosts.put(cId, host);
            }
         }
      } catch (Exception var15) {
         logger.log(Level.INFO, "", (Throwable)var15);
      }

      return hosts;
   }

   public static Long getProviderId(String providerName) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMApplications", "APP_NAME"), providerName, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSIAMApplications", c);
         Row r = dataObject.getFirstRow("ADSIAMApplications");
         return Long.valueOf(r.get("APP_ID").toString());
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
         return 0L;
      }
   }

   public static String getAppName(Long appId) {
      String appName = null;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMApplications", "APP_ID"), appId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSIAMApplications", c);
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("ADSIAMApplications");
            appName = (String)r.get("APP_NAME");
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return appName;
   }

   public static long addOrUpdateHost(JSONObject host) throws Exception {
      long cId = 0L;
      boolean isUpdate = false;
      Row r;
      DataObject dataobject;
      if (host.has("APP_CONFIG_ID")) {
         isUpdate = true;
         cId = Long.valueOf(host.get("APP_CONFIG_ID").toString());
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_CONFIG_ID"), cId, 0, false);
         dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfig", c);
         r = dataobject.getFirstRow("ADSIAMAppConfig");
      } else {
         dataobject = CommonUtil.getPersistence().constructDataObject();
         r = new Row("ADSIAMAppConfig");
      }

      r.set("APP_ID", new Long((String)host.get("APP_ID")));
      r.set("HOST_NAME", (String)host.get("HOST_NAME"));
      r.set("USER_NAME", (String)host.get("USER_NAME"));
      r.set("IS_ENABLED", true);
      if (host.has("DESCRIPTION")) {
         r.set("DESCRIPTION", (String)host.get("DESCRIPTION"));
      }

      if (host.has("PASSWORD")) {
         r.set("PASSWORD", (String)host.get("PASSWORD"));
      }

      if (host.has("AUTH_TOKEN")) {
         r.set("AUTH_TOKEN", (String)host.get("AUTH_TOKEN"));
      }

      if (host.has("HOST_DISPLAY_NAME")) {
         r.set("HOST_DISPLAY_NAME", host.optString("HOST_DISPLAY_NAME", null));
      }

      try {
         if (isUpdate) {
            dataobject.updateRow(r);
            CommonUtil.getPersistence().update(dataobject);
            Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfigParams", "APP_CONFIG_ID"), cId, 0, false);
            CommonUtil.getPersistence().delete(c);
         } else {
            dataobject.addRow(r);
            CommonUtil.getPersistence().add(dataobject);
            cId = (Long)r.get("APP_CONFIG_ID");
         }
      } catch (DataAccessException var10) {
         throw new Exception("ads.config.admin_tools.pwd_sync.duplicate_host_name");
      }

      dataobject = CommonUtil.getPersistence().constructDataObject();
      if (host.has("PARAMS")) {
         JSONObject parameter = host.getJSONObject("PARAMS");
         Iterator it = parameter.keys();

         while (it.hasNext()) {
            String pName = it.next().toString();
            r = new Row("ADSIAMAppConfigParams");
            r.set("APP_CONFIG_ID", cId);
            r.set("PARAM_NAME", pName);
            r.set("PARAM_VALUE", (String)parameter.get(pName));
            dataobject.addRow(r);
         }
      }

      CommonUtil.getPersistence().add(dataobject);
      return cId;
   }

   public static boolean isDomainExists(long pId, String displayName) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_ID"), pId, 0);
         c = c.and(Column.getColumn("ADSIAMAppConfig", "HOST_DISPLAY_NAME"), displayName, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfig", c);
         if (dataobject.isEmpty()) {
            return false;
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return true;
   }

   public static void toggleEnableSettings(long cId, boolean isEnabled) throws Exception {
      Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_CONFIG_ID"), cId, 0, false);
      DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfig", c);
      Row r = dataobject.getFirstRow("ADSIAMAppConfig");
      r.set("IS_ENABLED", isEnabled);
      dataobject.updateRow(r);
      CommonUtil.getPersistence().update(dataobject);
   }

   public static void makeConfigAsDefault(long cId) throws Exception {
      Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_CONFIG_ID"), cId, 0, false);
      DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfig", c);
      Row r = dataobject.getFirstRow("ADSIAMAppConfig");
      long pid = (Long)r.get("APP_ID");
      r.set("IS_DEFAULT_APP", true);
      dataobject.updateRow(r);
      CommonUtil.getPersistence().update(dataobject);
      c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_ID"), pid, 0, false);
      dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfig", c);
      Iterator config = dataobject.getRows("ADSIAMAppConfig");

      while (config.hasNext()) {
         r = (Row)config.next();
         Long app_config_id = (Long)r.get("APP_CONFIG_ID");
         if (app_config_id != cId) {
            r.set("IS_DEFAULT_APP", false);
            dataobject.updateRow(r);
         }
      }

      CommonUtil.getPersistence().update(dataobject);
   }

   public static Object getClassInstance(Long appId, String apiName) {
      try {
         String className = getClassLocation(appId, apiName);
         if (className != null) {
            return Class.forName(className).newInstance();
         }
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "@ClassInstance Creation", (Throwable)var3);
      }

      return null;
   }

   public static void moveP12Key(String filename) throws ServletException {
      File oldKeyLoc = new File("../bin/GoogleApps/gappskey.p12");
      File newKeyLoc = new File("../bin/GoogleApps/" + filename + ".p12");
      if (newKeyLoc.exists()) {
         newKeyLoc.delete();
      }

      oldKeyLoc.renameTo(newKeyLoc);
   }

   public static long addHostDetails(JSONObject details) {
      String hostName = null;
      long cId = -1L;

      try {
         boolean updateHost = false;
         Row r;
         DataObject dataobject;
         if (details.has("APP_CONFIG_ID")) {
            updateHost = true;
            cId = Long.valueOf(details.get("APP_CONFIG_ID").toString());
            Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_CONFIG_ID"), cId, 0, false);
            dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfig", c);
            r = dataobject.getFirstRow("ADSIAMAppConfig");
         } else {
            dataobject = CommonUtil.getPersistence().constructDataObject();
            r = new Row("ADSIAMAppConfig");
         }

         String displayName = details.optString("HOST_DISPLAY_NAME", details.optString("HOST_NAME", null));
         r.set("APP_ID", new Long(details.getInt("APP_ID")));
         r.set("HOST_DISPLAY_NAME", displayName);
         hostName = details.optString("HOST_NAME", null);
         r.set("HOST_NAME", hostName.trim());
         r.set("IS_ENABLED", true);
         r.set("DESCRIPTION", details.optString("DESCRIPTION", null));
         r.set("USER_NAME", details.optString("USER_NAME", null));
         r.set("PASSWORD", details.optString("PASSWORD", null));
         if (details.has("CONFIG_IDENTIFIER")) {
            r.set("CONFIG_IDENTIFIER", details.optString("CONFIG_IDENTIFIER", null));
         }

         try {
            if (updateHost) {
               dataobject.updateRow(r);
               CommonUtil.getPersistence().update(dataobject);
               Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfigParams", "APP_CONFIG_ID"), cId, 0, false);
               CommonUtil.getPersistence().delete(c);
            } else {
               dataobject.addRow(r);
               CommonUtil.getPersistence().add(dataobject);
               cId = (Long)r.get("APP_CONFIG_ID");
            }
         } catch (DataAccessException var12) {
            throw new Exception("Duplicate Host Name");
         }

         dataobject = CommonUtil.getPersistence().constructDataObject();
         if (details.has("PARAMS")) {
            JSONObject parameter = (JSONObject)details.get("PARAMS");
            Iterator it = parameter.keys();

            while (it.hasNext()) {
               String pName = it.next().toString();
               r = new Row("ADSIAMAppConfigParams");
               r.set("APP_CONFIG_ID", cId);
               r.set("PARAM_NAME", pName);
               r.set("PARAM_VALUE", parameter.get(pName));
               dataobject.addRow(r);
            }
         }

         CommonUtil.getPersistence().add(dataobject);
      } catch (Exception var13) {
         logger.log(Level.INFO, var13.toString());
      }

      return cId;
   }

   public static boolean isSSOModuleEnabledForPolicy(Long policyId, String appConfigId) {
      try {
         String moduleValue = null;
         Row r = null;
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_CONFIG_ID"), Long.valueOf(appConfigId), 0, false);
         c = c.and(new Criteria(Column.getColumn("ADSIAMAppConfig", "IS_ENABLED"), true, 0, false));
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfig", c);
         if (!dataobject.isEmpty()) {
            ArrayList<Long> configIds = new ArrayList<>();
            ArrayList<Long> applyingApps = new ArrayList<>();
            Iterator<Row> it = dataobject.getRows("ADSIAMAppConfig");

            while (it.hasNext()) {
               configIds.add(Long.valueOf(it.next().get("APP_CONFIG_ID").toString()));
            }

            Long[] configIdsArr = new Long[configIds.size()];
            c = new Criteria(Column.getColumn("SSPPSConfPolicy", "APP_CONFIG_ID"), configIds.toArray(configIdsArr), 8, false);
            c = c.and(new Criteria(Column.getColumn("SSPPSConfPolicy", "ASSIGN_ALL_POLICIES"), true, 0, false));
            DataObject tmpDO = CommonUtil.getPersistence().get("SSPPSConfPolicy", c);
            if (!tmpDO.isEmpty()) {
               it = tmpDO.getRows("SSPPSConfPolicy");

               while (it.hasNext()) {
                  applyingApps.add(Long.valueOf(it.next().get("APP_CONFIG_ID").toString()));
               }
            }

            c = new Criteria(Column.getColumn("SSPPSPolicies", "POLICY_ID"), policyId, 0, false);
            c = c.and(new Criteria(Column.getColumn("SSPPSPolicies", "APP_CONFIG_ID"), configIds.toArray(configIdsArr), 8, false));
            tmpDO = CommonUtil.getPersistence().get("SSPPSPolicies", c);
            if (!tmpDO.isEmpty()) {
               it = tmpDO.getRows("SSPPSPolicies");

               while (it.hasNext()) {
                  Long qwe = Long.valueOf(it.next().get("APP_CONFIG_ID").toString());
                  applyingApps.add(qwe);
               }
            }

            if (applyingApps.size() == 0) {
               return false;
            }

            Long[] appliedAppsArr = new Long[applyingApps.size()];
            c = new Criteria(Column.getColumn("ADSIAMAppConfigParams", "APP_CONFIG_ID"), applyingApps.toArray(appliedAppsArr), 8, false);
            c = c.and(new Criteria(Column.getColumn("ADSIAMAppConfigParams", "PARAM_NAME"), "MODULES", 0, false));
            tmpDO = CommonUtil.getPersistence().get("ADSIAMAppConfigParams", c);
            if (!tmpDO.isEmpty()) {
               it = tmpDO.getRows("ADSIAMAppConfigParams");

               while (it.hasNext()) {
                  Row row = it.next();
                  String modules = (String)row.get("PARAM_VALUE");
                  if (modules.indexOf("SSO") != -1) {
                     return true;
                  }
               }
            }
         }
      } catch (Exception var14) {
         logger.log(Level.INFO, "", (Throwable)var14);
      }

      return false;
   }

   public static void fillAppDetails(HttpServletRequest request, String accessURL) {
      String appType = request.getParameter("appType");
      Boolean sortOrder = request.getParameter("sortOrder") != null ? Boolean.parseBoolean(request.getParameter("sortOrder")) : null;
      Long pageNum = request.getParameter("pageNo") != null ? Long.parseLong(request.getParameter("pageNo")) : 1L;
      String searchAppsKey = request.getParameter("searchApp") != null ? request.getParameter("searchApp") : "";
      JSONObject appRequest = new JSONObject();

      try {
         if (searchAppsKey != null && !searchAppsKey.equals("")) {
            appRequest.put("SEARCH_APP", searchAppsKey);
         }

         appRequest.put("SORT_ORDER", sortOrder);
         appRequest.put("PAGE_NUM", pageNum);
         String methodToCall = request.getParameter("methodToCall");
         if (appType == null
            || appType.equals("")
            || getConfigAppCount() == 0L && methodToCall.contains("delete") && appType.equals("configured")
            || getListOfCustomSSOApps() == null && methodToCall.contains("delete") && appType.equals("customSSO")) {
            appType = "all";
         }

         JSONArray selectedProvList = getProviders(appType, appRequest);
         request.setAttribute("APPS", selectedProvList);
         request.setAttribute("COUNT", selectedProvList.length());
      } catch (Exception var9) {
         logger.log(Level.INFO, "", (Throwable)var9);
      }
   }

   public static JSONObject getCategoryListProps() {
      JSONObject categoryListProps = new JSONObject();

      try {
         JSONObject appsCount = new JSONObject();
         appsCount.put("all", getListOfApps((Criteria)null).length);
         appsCount.put("sso", getListOfSSOApps().length);
         appsCount.put("pwdsync", getListOfSyncApps().length);
         String[] configuredAppsList = getListOfApps(new Criteria(Column.getColumn("ADSIAMApplications", "APP_NAME"), getListOfConfiguredApps(), 8));
         appsCount.put("configured", configuredAppsList != null ? configuredAppsList.length : 0L);
         String[] customSSOAppsList = getListOfCustomSSOApps();
         appsCount.put("customSSO", customSSOAppsList != null ? customSSOAppsList.length : 0L);
         categoryListProps.put("countOfApps", appsCount);
         categoryListProps.put("CATEGORY", getAllCategories());
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return categoryListProps;
   }

   public static void updateDomainDisplayName(String hostName, String domainDisplayName) {
      try {
         Criteria hostNameMatchCrit = new Criteria(Column.getColumn("ADSIAMAppConfig", "HOST_NAME"), hostName, 0);
         DataObject iamAppConfigDO = CommonUtil.getPersistence().get("ADSIAMAppConfig", hostNameMatchCrit);
         if (iamAppConfigDO != null) {
            Iterator iamAppConfigIterator = iamAppConfigDO.getRows("ADSIAMAppConfig");

            while (iamAppConfigIterator.hasNext()) {
               Row iamAppConfRow = (Row)iamAppConfigIterator.next();
               iamAppConfRow.set("HOST_DISPLAY_NAME", domainDisplayName);
               iamAppConfigDO.updateRow(iamAppConfRow);
            }

            CommonUtil.getPersistence().update(iamAppConfigDO);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, var6.toString());
      }
   }

   public static boolean isOnlySSOApps(Long appId) {
      try {
         int supportFuncs = Integer.valueOf(getAppProperty(appId, "SUPPORTED_OPERATIONS_BIT") + "");
         if (supportFuncs == 1) {
            return true;
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, "", (Throwable)var2);
      }

      return false;
   }

   public static String[] getListOfSyncApps() {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMApplicationsProps", "SUPPORTED_OPERATIONS_BIT"), 2, 0);
         c = c.or(new Criteria(Column.getColumn("ADSIAMApplicationsProps", "SUPPORTED_OPERATIONS_BIT"), 3, 0));
         return getListOfApps(c);
      } catch (Exception var1) {
         logger.log(Level.INFO, "", (Throwable)var1);
         return null;
      }
   }

   public static String[] getListOfSSOApps() {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMApplicationsProps", "SUPPORTED_OPERATIONS_BIT"), 1, 0);
         c = c.or(new Criteria(Column.getColumn("ADSIAMApplicationsProps", "SUPPORTED_OPERATIONS_BIT"), 3, 0));
         return getListOfApps(c);
      } catch (Exception var1) {
         logger.log(Level.INFO, "", (Throwable)var1);
         return null;
      }
   }

   public static String[] getListOfCustomSSOApps() {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMApplicationsProps", "IS_CUSTOM_SAML_APP"), true, 0);
         return getListOfApps(c);
      } catch (Exception var1) {
         logger.log(Level.INFO, "", (Throwable)var1);
         return null;
      }
   }

   public static String[] getListOfConfiguredApps() {
      List<String> appsList = new ArrayList<>();

      try {
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMApplications", (Criteria)null);
         if (!dO.isEmpty()) {
            Iterator<Row> rowIterator = dO.getRows("ADSIAMApplications");

            while (rowIterator.hasNext()) {
               Row row = rowIterator.next();
               Long appId = (Long)row.get("APP_ID");
               String appName = (String)row.get("APP_NAME");
               Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_ID"), appId, 0);
               DataObject dataObject = CommonUtil.getPersistence().get("ADSIAMAppConfig", c);
               if (!dataObject.isEmpty()) {
                  appsList.add(appName);
               }
            }

            return appsList.toArray(new String[appsList.size()]);
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return null;
   }

   public static String[] getListOfApps(Criteria criteria) {
      List<String> appsList = new ArrayList<>();

      try {
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSIAMApplications");
         tableList.add("ADSIAMApplicationsProps");
         DataObject dO = CommonUtil.getPersistence().get(tableList, criteria);
         if (!dO.isEmpty()) {
            Iterator<Row> rowIterator = dO.getRows("ADSIAMApplications");

            while (rowIterator.hasNext()) {
               appsList.add((String)rowIterator.next().get("APP_NAME"));
            }

            return appsList.toArray(new String[appsList.size()]);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return null;
   }

   public static String[] getListOfAppsForCategory(String category) {
      long categoryId = 0L;
      Criteria crit = null;
      DataObject dO = null;
      Row r = null;

      try {
         crit = new Criteria(Column.getColumn("ADSIAMApplicationsCategory", "CATEGORY_NAME"), category, 0);
         dO = CommonUtil.getPersistence().get("ADSIAMApplicationsCategory", crit);
         r = dO.getFirstRow("ADSIAMApplicationsCategory");
         categoryId = Long.parseLong(String.valueOf(r.get("CATEGORY_ID")));
         crit = new Criteria(Column.getColumn("ADSIAMApplicationsProps", "CATEGORY_ID"), categoryId, 0);
         return getListOfApps(crit);
      } catch (Exception var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
         return null;
      }
   }

   public static long getCategoryId(String categoryName) {
      long categoryId = 0L;
      Criteria crit = null;
      DataObject dO = null;
      Row r = null;

      try {
         crit = new Criteria(Column.getColumn("ADSIAMApplicationsCategory", "CATEGORY_NAME"), categoryName, 0);
         dO = CommonUtil.getPersistence().get("ADSIAMApplicationsCategory", crit);
         r = dO.getFirstRow("ADSIAMApplicationsCategory");
         return Long.parseLong(String.valueOf(r.get("CATEGORY_ID")));
      } catch (Exception var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
         return 1L;
      }
   }

   public static Object getAppProperty(Long appId, String propName) {
      try {
         Criteria attribMatchCrit = new Criteria(Column.getColumn("ADSIAMApplicationsProps", "APP_ID"), appId, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("ADSIAMApplicationsProps", attribMatchCrit);
         if (dataObj != null) {
            Row row = dataObj.getFirstRow("ADSIAMApplicationsProps");
            return row.get(propName);
         }
      } catch (Exception var5) {
         logger.log(Level.INFO, "", (Throwable)var5);
      }

      return null;
   }

   public static JSONObject getAppProps(Long appId) {
      try {
         Criteria attribMatchCrit = new Criteria(Column.getColumn("ADSIAMApplicationsProps", "APP_ID"), appId, 0);
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSIAMApplications");
         tableList.add("ADSIAMApplicationsProps");
         DataObject dataObj = CommonUtil.getPersistence().get(tableList, attribMatchCrit);
         JSONObject providerTab = JSONUtil.getTableFirstRowAsJSON(dataObj, "ADSIAMApplications");
         JSONObject providerPropsTab = JSONUtil.getTableFirstRowAsJSON(dataObj, "ADSIAMApplicationsProps");
         Iterator itr1 = providerTab.keys();

         while (itr1.hasNext()) {
            String propName = (String)itr1.next();
            if (!propName.equals("CATEGORY_ID")) {
               providerPropsTab.put(propName, providerTab.get(propName));
            }
         }

         return providerPropsTab;
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
         return null;
      }
   }

   public static String getAppProperty(String appName, String columnName) {
      try {
         ArrayList tablesList = new ArrayList();
         tablesList.add("ADSIAMApplications");
         tablesList.add("ADSIAMApplicationsProps");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("ADSIAMApplications", "APP_NAME"), appName, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSIAMApplicationsProps");
            return r.get(columnName).toString();
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return null;
   }

   public static long getConfigAppCount() {
      long count = 0L;

      try {
         Criteria c = null;
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfig", c);
         if (!dataobject.isEmpty()) {
            return dataobject.size("ADSIAMAppConfig");
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return count;
   }

   public static String getProviderName(String samlIssuer, Stack patternStack) {
      String providerName = null;
      if (!patternStack.empty()) {
         String pattern = (String)patternStack.pop();
         String[] samlIssuerPartitions = samlIssuer.split(pattern);
         providerName = getProviderNameFromSAMLIssuer(samlIssuerPartitions);
         if (providerName == null) {
            providerName = getProviderName(samlIssuer, patternStack);
         }

         return providerName;
      } else {
         return null;
      }
   }

   public static String getProviderNameFromSAMLIssuer(String[] samlIssuerPartitions) {
      try {
         Criteria providerMatchCrit = new Criteria(Column.getColumn("ADSIAMApplications", "APP_NAME"), samlIssuerPartitions, 8);
         DataObject iamApplnsDO = CommonUtil.getPersistence().get("ADSIAMApplications", providerMatchCrit);
         if (!iamApplnsDO.isEmpty()) {
            Row appMatchedRow = iamApplnsDO.getFirstRow("ADSIAMApplications");
            return (String)appMatchedRow.get("APP_NAME");
         }
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
      }

      return null;
   }

   private static Long getFileIdForIAMAppXML() {
      Long fileId = null;

      try {
         Criteria xmlFileCriteria = new Criteria(Column.getColumn("ConfFile", "URL"), "conf/adsf/IAMApplications.xml", 11);
         DataObject dataObject = DataAccess.get("ConfFile", xmlFileCriteria);
         if (dataObject.isEmpty()) {
            dataObject = DataAccess.get("ConfFile", xmlFileCriteria);
         }

         Row r = dataObject.getFirstRow("ConfFile");
         fileId = (Long)r.get("FILEID");
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return fileId;
   }

   public static void updateIAMUVHValues(long appId, JSONArray tableDetails) {
      try {
         String[] columnName = new String[]{"TABLE_NAME", "COLUMN_NAME", "PATTERN", "GENVALUES"};
         long fileId = getFileIdForIAMAppXML();

         for (int i = 0; i < tableDetails.length(); i++) {
            JSONObject uvhAppRow = tableDetails.getJSONObject(i);
            Row r = new Row("UVHVALUES");

            for (int j = 0; j < columnName.length; j++) {
               r.set(columnName[j], uvhAppRow.optString(columnName[j], null));
            }

            r.set("FILEID", fileId);
            DataObject uvhValDO = CommonUtil.getPersistence().constructDataObject();
            uvhValDO.addRow(r);
            CommonUtil.getPersistence().update(uvhValDO);
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "", (Throwable)var10);
      }
   }

   public static String getACSUrl(String providerName, String configId) {
      try {
         long appId = getProviderId(providerName);
         JSONObject customACSURLObject = getAppProps(appId);
         String customACSURL = customACSURLObject.optString("DEFAULT_ACS_URL", "");
         JSONObject hostDetails = getHostDetails(Long.parseLong(configId));
         if (customACSURL.equals("")) {
            customACSURL = hostDetails.optString("ACS_URL", "");
         }

         String subdomainName = hostDetails.has("APP_IDENTIFIER") ? (String)hostDetails.get("APP_IDENTIFIER") : "";
         return customACSURL.replaceAll("%APP_IDENTIFIER%", subdomainName);
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
         return null;
      }
   }

   public static String isHostNameExcluded(Long app_config_id) {
      String excludeHostName = "false";

      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfigParams", "APP_CONFIG_ID"), app_config_id, 0);
         c = c.and(Column.getColumn("ADSIAMAppConfigParams", "PARAM_NAME"), "EXCLUDE_HOSTNAME", 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfigParams", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("ADSIAMAppConfigParams");
            excludeHostName = (String)r.get("PARAM_VALUE");
         } else {
            Long appId = getAppIdForConfigId(app_config_id);
            Boolean defaultExcludeHostName = (Boolean)getAppProperty(appId, "EXCLUDE_HOSTNAME");
            excludeHostName = String.valueOf(defaultExcludeHostName);
         }
      } catch (Exception var6) {
         logger.log(Level.INFO, "Error in checking auto linking");
         var6.printStackTrace();
      }

      return excludeHostName;
   }

   public static String getConfigParamValue(String paramName, String configId) {
      String configParamValue = null;

      try {
         JSONObject hostDetails = getHostDetails(Long.parseLong(configId));
         return hostDetails.optString(paramName, null);
      } catch (Exception var4) {
         logger.log(Level.INFO, "", (Throwable)var4);
         return null;
      }
   }

   public static void setConfigParamValue(long appConfigId, String paramName, String paramValue) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSIAMAppConfigParams", "APP_CONFIG_ID"), appConfigId, 0, false);
         crit = crit.and(new Criteria(Column.getColumn("ADSIAMAppConfigParams", "PARAM_NAME"), paramName, 0, false));
         DataObject dataObject = CommonUtil.getPersistence().get("ADSIAMAppConfigParams", crit);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSIAMAppConfigParams");
            row.set("PARAM_VALUE", paramValue);
            dataObject.updateRow(row);
            CommonUtil.getPersistence().update(dataObject);
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
      }
   }

   public static String getAppConfigId(String providerName, String configIdentifier) {
      long appId = getProviderId(providerName);
      String configId = null;

      try {
         JSONObject hostDetails = getHosts(appId);
         Iterator hostIterator = hostDetails.keys();

         while (hostIterator.hasNext()) {
            configId = (String)hostIterator.next();
            JSONObject hostDetail = (JSONObject)hostDetails.get(configId);
            if (hostDetail.optString("MODULES").contains("SSO")) {
               if (!hostDetails.has("CONFIG_IDENTIFIER") && (configIdentifier == null || configIdentifier.equals(""))) {
                  return configId;
               }

               if (configIdentifier.equals(hostDetail.optString("CONFIG_IDENTIFIER", null))) {
                  return configId;
               }
            }
         }
      } catch (Exception var8) {
         logger.log(Level.INFO, "", (Throwable)var8);
      }

      return configId;
   }

   public static JSONArray getAllCategories() {
      JSONArray categories = new JSONArray();
      String[] appsList = null;

      try {
         new JSONObject();
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMApplicationsCategory", (Criteria)null);
         if (!dataobject.isEmpty()) {
            Iterator<Row> itrCategory = dataobject.getRows("ADSIAMApplicationsCategory");

            while (itrCategory.hasNext()) {
               JSONObject e = new JSONObject();
               Row r = itrCategory.next();
               String cId = r.get("CATEGORY_ID").toString();
               appsList = getListOfAppsForCategory((String)r.get("CATEGORY_NAME"));
               e.put("APP_COUNT", appsList != null ? appsList.length : 0);
               e.put("CATEGORY_NAME", r.get("CATEGORY_NAME"));
               e.put("DISPLAY_NAME", r.get("DISPLAY_NAME"));
               e.put("CATEGORY_ID", r.get("CATEGORY_ID"));
               categories.put(e);
            }
         }

         return categories;
      } catch (Exception var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
         return null;
      }
   }

   public static String generateConfigIdentifier() {
      try {
         String timestamp = String.valueOf(System.currentTimeMillis());
         String randNumber = UUID.randomUUID().toString();
         return DigestUtils.shaHex(timestamp + randNumber);
      } catch (Exception var2) {
         var2.printStackTrace();
         return null;
      }
   }

   public static Boolean isSSOConfiguredForApp(String providerName, String configIdentifier) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMApplications", "APP_NAME"), providerName, 0);
         c = c.and(new Criteria(Column.getColumn("ADSIAMAppConfigParams", "PARAM_NAME"), "MODULES", 0));
         c = c.and(new Criteria(Column.getColumn("ADSIAMAppConfig", "CONFIG_IDENTIFIER"), configIdentifier, 0));
         c = c.and(new Criteria(Column.getColumn("ADSIAMAppConfig", "IS_ENABLED"), true, 0));
         List<String> tableList = new ArrayList<>();
         tableList.add("ADSIAMApplications");
         tableList.add("ADSIAMAppConfig");
         tableList.add("ADSIAMAppConfigParams");
         DataObject dO = CommonUtil.getPersistence().get(tableList, c);
         if (!dO.isEmpty()) {
            Iterator<Row> rowIterator = dO.getRows("ADSIAMAppConfigParams");

            while (rowIterator.hasNext()) {
               String modules = (String)rowIterator.next().get("PARAM_VALUE");
               if (modules.contains("SSO")) {
                  return true;
               }
            }
         }
      } catch (Exception var7) {
         logger.log(Level.INFO, "", (Throwable)var7);
      }

      return false;
   }

   public static JSONObject getADAttribList(File adAttribListFile) {
      JSONObject adAttribList = new JSONObject();
      String line = "";
      int i = 0;

      try {
         JSONObject ADAttributesDetails = IAMAttributeHandler.getProductAttributes();
         JSONObject ADAttributesLDAPN = ADAttributesDetails.getJSONObject("LDAP");
         Iterator<String> keysforJS = ADAttributesLDAPN.keys();
         ArrayList ADAttributeList = new ArrayList();
         JSONArray allapps = getProviders("all", new JSONObject());

         while (keysforJS.hasNext()) {
            String objKey = keysforJS.next();
            ADAttributeList.add(ADAttributesLDAPN.optString(objKey, null));
         }

         InputStream stream = new FileInputStream(adAttribListFile);
         BufferedReader br = new BufferedReader(new InputStreamReader(stream));

         while ((line = br.readLine()) != null) {
            JSONObject adAttrib = new JSONObject();
            String[] adAttribute = line.split(",");
            if (i != 0 && !ADAttributeList.contains(adAttribute[1])) {
               return null;
            }

            adAttrib.put(adAttribute[1], adAttribute[0]);
            if (i++ > 0) {
               adAttribList.put(String.valueOf(i - 1), adAttrib);
            }
         }
      } catch (Exception var13) {
         logger.log(Level.INFO, "", (Throwable)var13);
      }

      return adAttribList;
   }

   public static boolean isSSOConfigured() {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSIAMAppConfigParams", "PARAM_NAME"), "MODULES", 0);
         DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfigParams", c);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("ADSIAMAppConfigParams");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String modules = (String)row.get("PARAM_VALUE");
               if (modules.contains("SSO")) {
                  return true;
               }
            }
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return false;
   }

   public static boolean deleteCustomApp(Long appId) {
      try {
         Criteria c = new Criteria(Column.getColumn("UVHVALUES", "PATTERN"), "ADSIAMApplications:APP_ID:" + String.valueOf(appId), 0);
         CommonUtil.getPersistence().delete(c);
         JSONArray apiIds = getApiIds(appId);

         for (int i = 0; i < apiIds.length(); i++) {
            JSONObject apiId = apiIds.getJSONObject(i);
            c = new Criteria(Column.getColumn("UVHVALUES", "PATTERN"), "ADSIAMAppAPIs:API_ID:" + apiId.optString("API_ID", null), 0);
            CommonUtil.getPersistence().delete(c);
         }

         c = new Criteria(Column.getColumn("ADSIAMApplications", "APP_ID"), appId, 0);
         CommonUtil.getPersistence().delete(c);
         return true;
      } catch (Exception var5) {
         var5.printStackTrace();
         return false;
      }
   }

   public static JSONArray getApiIds(Long appId) {
      JSONArray apiIds = new JSONArray();
      new JSONObject();

      try {
         Criteria crit = new Criteria(Column.getColumn("ADSIAMAppAPIs", "APP_ID"), appId, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMAppAPIs", crit);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("ADSIAMAppAPIs");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               JSONObject apiId = new JSONObject();
               apiId.put("API_ID", String.valueOf(r.get("API_ID")));
               apiIds.put(apiId);
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return apiIds;
   }

   public static boolean isCustomApp(Long appId) {
      return (Boolean)getAppProperty(appId, "IS_CUSTOM_SAML_APP");
   }

   public static Long getCustomAppId(String tableName, String columnName) {
      try {
         Long id = 0L;
         Criteria crit = new Criteria(Column.getColumn("ADSIAMApplicationsProps", "IS_CUSTOM_SAML_APP"), true, 0);
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMApplicationsProps", crit);
         if (dO.isEmpty()) {
            id = 10000L;
         } else {
            SelectQuery query = QueryConstructor.get(tableName, (Criteria)null);
            query.addSortColumn(new SortColumn(Column.getColumn(tableName, columnName), false));
            dO = CommonUtil.getPersistence().get(query);
            if (!dO.isEmpty()) {
               Row r = dO.getFirstRow(tableName);
               id = (Long)r.get(columnName);
            }
         }

         while (!isIDExists(id, tableName, columnName)) {
            id = id + 1L;
         }

         return id;
      } catch (Exception var7) {
         var7.printStackTrace();
         return null;
      }
   }

   public static boolean isIDExists(Long id, String tableName, String columnName) {
      try {
         Criteria crit = new Criteria(Column.getColumn(tableName, columnName), id, 0);
         DataObject dO = CommonUtil.getPersistence().get(tableName, crit);
         if (dO.isEmpty()) {
            return true;
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return false;
   }

   public static void changeStatusConfiguredApps(long appId) {
      try {
         JSONObject hostList = getHosts(appId);
         JSONArray appConfigIds = new JSONArray();
         Iterator it = hostList.keys();

         while (it.hasNext()) {
            String appConfigId = it.next().toString();
            appConfigIds.put(appConfigId);
            Criteria crit = new Criteria(Column.getColumn("ADSIAMAppConfigParams", "APP_CONFIG_ID"), appConfigId, 0);
            crit = crit.and(new Criteria(Column.getColumn("ADSIAMAppConfigParams", "PARAM_NAME"), "EDIT_CONFIG", 0));
            DataObject dataobject = CommonUtil.getPersistence().get("ADSIAMAppConfigParams", crit);
            if (dataobject.isEmpty()) {
               dataobject = CommonUtil.getPersistence().constructDataObject();
               Row r = new Row("ADSIAMAppConfigParams");
               r.set("APP_CONFIG_ID", appConfigId);
               r.set("PARAM_NAME", "EDIT_CONFIG");
               r.set("PARAM_VALUE", "true");
               dataobject.addRow(r);
               CommonUtil.getPersistence().add(dataobject);
            }
         }

         setHostStatus(appConfigIds, false);
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public static boolean isAppAlreadyExists(JSONObject appProps, HttpServletRequest request) {
      try {
         ADSResourceBundle i18n = I18N.getInstance().getBundle(request);
         Criteria crit = new Criteria(Column.getColumn("ADSIAMApplications", "APP_ID"), appProps.optString("APP_ID", null), 1);
         DataObject dO = CommonUtil.getPersistence().get("ADSIAMApplications", crit);
         if (!dO.isEmpty()) {
            Iterator it = dO.getRows("ADSIAMApplications");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String displayName = (String)r.get("DISPLAY_NAME");
               if (displayName.equals(appProps.optString("APP_TITLE", null))) {
                  return true;
               }
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return false;
   }

   public static boolean isSAPApiExists() {
      try {
         Class e = Class.forName("com.sap.conn.jco.JCoException");
         return true;
      } catch (ClassNotFoundException var1) {
         var1.printStackTrace();
         return false;
      }
   }

   public static JSONObject getAppconfigDetails(Long appConfigId) {
      JSONObject configDetails = new JSONObject();

      try {
         ArrayList tablesList = new ArrayList();
         tablesList.add("ADSIAMAppConfig");
         tablesList.add("ADSIAMAppConfigParams");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria crit = new Criteria(Column.getColumn("ADSIAMAppConfig", "APP_CONFIG_ID"), appConfigId, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, crit);
         DataObject dO = CommonUtil.getPersistence().get(query);
         if (!dO.isEmpty()) {
            Row row = dO.getFirstRow("ADSIAMAppConfig");
            configDetails.put("HOST_NAME", row.get("HOST_NAME"));
            String hostDispName = (String)row.get("HOST_DISPLAY_NAME");
            if (hostDispName != null && !hostDispName.equals("")) {
               configDetails.put("HOST_DISPLAY_NAME", hostDispName);
            }

            if (dO.containsTable("ADSIAMAppConfigParams")) {
               Iterator params = dO.getRows("ADSIAMAppConfigParams", new Criteria(Column.getColumn("ADSIAMAppConfigParams", "APP_CONFIG_ID"), appConfigId, 0));

               while (params.hasNext()) {
                  row = (Row)params.next();
                  configDetails.put((String)row.get("PARAM_NAME"), row.get("PARAM_VALUE"));
               }
            }
         }

         return configDetails;
      } catch (Exception var10) {
         var10.printStackTrace();
         return null;
      }
   }
}
