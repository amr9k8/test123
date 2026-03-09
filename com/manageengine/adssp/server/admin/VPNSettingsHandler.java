package com.manageengine.adssp.server.admin;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.security.ClientEncryptionHandler;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class VPNSettingsHandler {
   private static Logger logger = Logger.getLogger(VPNSettingsHandler.class.getName());
   public static final String VPN_PROVIDERS = "VPN_PROVIDERS";
   public static final String VPN_PROVIDER_SETTINGS = "VPN_PROVIDER_SETTINGS";
   public static final String VPN_PARAMS = "VPN_PARAMS";
   public static final String VPN_TYPE_VS_PARAM = "VPN_TYPE_VS_PARAM";
   public static final String VPN_PROVIDER_TABLE = "ADSVPNProvider";
   public static final String VPN_SETTINGS_TABLE = "ADSVPNProviderSettings";
   public static final String VPN_PROVIDER_PARAMS = "ADSVPNProviderParams";
   public static final String VPN_PROVIDER_ID = "VPN_PROVIDER_ID";
   public static final String PRIORITY = "PRIORITY";
   public static final String VPN_NAME = "VPN_NAME";
   public static final String VPN_DISPLAY_NAME = "VPN_DISPLAY_NAME";
   public static final String VPN_TYPE = "VPN_TYPE";
   public static final String ADSVPNPROVIDER_ID = "ADSVPNProvider_ID";
   public static final String IS_VPN_ENABLED = "IS_VPN_ENABLED";
   public static final String IS_SERVICE_ACCOUNT_CONFIGURED = "IS_SERVICE_ACCOUNT_CONFIGURED";
   public static final String VPN_SERVER_NAME = "VPN_SERVER_NAME";
   public static final String VPN_PORT_NO = "VPN_PORT_NO";
   public static final String PROVIDER_CONFIG_ID = "PROVIDER_CONFIG_ID";
   public static final String PARAM_NAME = "PARAM_NAME";
   public static final String PARAM_VALUE = "PARAM_VALUE";
   public static final String VPN_CLIENT_LOCATION = "VPN_CLIENT_LOCATION";
   public static final String CONNECT_CMD = "CONNECT_CMD";
   public static final String DISCONNECT_CMD = "DISCONNECT_CMD";
   public static final String PRE_SHARED_KEY = "PRE_SHARED_KEY";
   public static final String VPN_GROUP_NAME = "VPN_GROUP_NAME";
   public static final String VPN_DOMAIN_NAME = "VPN_DOMAIN_NAME";
   public static final String VPN_CONNECT_CMD = "VPN_CONNECT_CMD";
   public static final String VPN_DISCONNECT_CMD = "VPN_DISCONNECT_CMD";
   public static final String OPEN_VPN_DISCONNECT_CMD = "OPEN_VPN_DISCONNECT_CMD";
   public static final String IS_TP_VPN_ENABLED = "IS_TP_VPN_ENABLED";
   public static final String WINDOWS_NATIVE_VPN = "WINDOWS_NATIVE";
   public static final String CUSTOM_VPN = "CUSTOM_VPN";
   public static final String VPN_REALM_NAME = "VPN_REALM_NAME";
   public static final String SERVICE_ACCOUNT_NAME = "SERVICE_ACCOUNT_NAME";
   public static final String SERVICE_ACCOUNT_PASSWORD = "SERVICE_ACCOUNT_PASSWORD";
   public static final String SSP_DOMAIN_VS_CCU_TYPE_TABLE = "SSPDomainVsCCUType";
   public static final String DOMAIN_NAME = "DOMAIN_NAME";
   public static final String CACHE_UPDATE_TYPE = "CACHE_UPDATE_TYPE";
   public static final Long WITHOUT_VPN_CLIENT = 1L;
   public static final Long WITH_VPN_CLIENT = 2L;
   public static final String IS_CCU_ENABLED = "IS_CCU_ENABLED";
   public static final String IS_CCU_WITHOUT_VPN_ENABLED = "IS_CCU_WITHOUT_VPN_ENABLED";
   public static final String[][] VPN_TYPE_VS_PARAMS = new String[][]{
      {"VPN_CLIENT_LOCATION", "CONNECT_CMD", "DISCONNECT_CMD"},
      {"VPN_CLIENT_LOCATION"},
      {"PRE_SHARED_KEY"},
      {"VPN_GROUP_NAME", "VPN_CLIENT_LOCATION"},
      {"VPN_DOMAIN_NAME", "VPN_CLIENT_LOCATION"},
      {"VPN_CLIENT_LOCATION"},
      {"VPN_CLIENT_LOCATION", "CONNECT_CMD", "OPEN_VPN_DISCONNECT_CMD"}
   };

   public static JSONArray getVPNProviders(Criteria crit) {
      JSONArray providersList = new JSONArray();

      try {
         providersList = DBUtil.getTableData("ADSVPNProvider", crit);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "VPNSettingsHandler :: getVPNProviders : Exception - " + var3.getMessage());
      }

      return providersList;
   }

   public static JSONArray getVPNProviders() {
      return getVPNProviders((Criteria)null);
   }

   public static Object getVPNProviderColumnValue(long providerId, String columnName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSVPNProvider", "VPN_PROVIDER_ID"), providerId, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADSVPNProvider", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("ADSVPNProvider");
            if (it.hasNext()) {
               Row r = (Row)it.next();
               return r.get(columnName);
            }
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "VPNSettingsHandler :: getVPNProviderColumnValue : Exception - " + var7.getMessage());
      }

      return "";
   }

   public static JSONObject getVPNProviderSettings(boolean isSensitiveInfoRequired) {
      JSONObject providerSettings = new JSONObject();

      try {
         SelectQuery selQuery = new SelectQueryImpl(Table.getTable("ADSVPNProviderSettings"));
         selQuery.addJoin(new Join("ADSVPNProviderSettings", "ADSVPNProvider", new String[]{"ADSVPNProvider_ID"}, new String[]{"VPN_PROVIDER_ID"}, 2));
         selQuery.addSelectColumn(new Column(null, "*"));
         DataObject obj = DBUtil.getPersistence().get(selQuery);
         if (!obj.isEmpty()) {
            Row vpnProviderRow = obj.getRow("ADSVPNProvider");
            providerSettings.put("VPN_TYPE", vpnProviderRow.get("VPN_TYPE"));
            providerSettings.put("VPN_NAME", vpnProviderRow.get("VPN_NAME"));
            Row vpnSettingsRow = obj.getRow("ADSVPNProviderSettings");
            long providerId = (Long)vpnSettingsRow.get("ADSVPNProvider_ID");
            providerSettings.put("VPN_PROVIDER_ID", providerId);
            providerSettings.put("IS_VPN_ENABLED", vpnSettingsRow.get("IS_VPN_ENABLED"));
            providerSettings.put("VPN_SERVER_NAME", vpnSettingsRow.get("VPN_SERVER_NAME"));
            providerSettings.put("VPN_PORT_NO", vpnSettingsRow.get("VPN_PORT_NO"));
            providerSettings.put("IS_SERVICE_ACCOUNT_CONFIGURED", vpnSettingsRow.get("IS_SERVICE_ACCOUNT_CONFIGURED"));
            providerSettings.put("SERVICE_ACCOUNT_NAME", vpnSettingsRow.get("SERVICE_ACCOUNT_NAME"));
            if (isSensitiveInfoRequired) {
               providerSettings.put("SERVICE_ACCOUNT_PASSWORD", vpnSettingsRow.get("SERVICE_ACCOUNT_PASSWORD"));
            }

            providerSettings.put("VPN_PARAMS", getVPNProviderSettingsParams(providerId, isSensitiveInfoRequired));
         } else {
            providerSettings.put("IS_VPN_ENABLED", false);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "VPNSettingsHandler :: getVPNProviderSettings : Exception - " + var8.getMessage());
      }

      return providerSettings;
   }

   public static JSONObject getVPNProviderSettingsParams(long providerId, boolean isSensitiveInfoRequired) {
      JSONObject settingsParams = new JSONObject();

      try {
         Criteria c = new Criteria(Column.getColumn("ADSVPNProviderParams", "ADSVPNProvider_ID"), providerId, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADSVPNProviderParams", c);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("ADSVPNProviderParams");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               if (!r.get("PARAM_NAME").toString().equalsIgnoreCase("PRE_SHARED_KEY") || isSensitiveInfoRequired) {
                  settingsParams.put(r.get("PARAM_NAME").toString(), r.get("PARAM_VALUE") != null ? r.get("PARAM_VALUE") : "");
               }
            }
         }

         replaceProviderSpecificValues(settingsParams);
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return settingsParams;
   }

   private static void replaceProviderSpecificValues(JSONObject settingsParams) {
      try {
         if (settingsParams.has("VPN_REALM_NAME")) {
            String vpnRealmName = settingsParams.optString("VPN_REALM_NAME");
            String vpnConnectCmd = settingsParams.optString("CONNECT_CMD");
            String realmName = "%realmname%";
            vpnConnectCmd = vpnConnectCmd.replaceAll(realmName, vpnRealmName);
            settingsParams.put("CONNECT_CMD", vpnConnectCmd);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static boolean setVpnSettings(JSONObject vpnProps, long type) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADSVPNProviderSettings", "PROVIDER_CONFIG_ID"), null, 1);
         DBUtil.delete(criteria);
         if (vpnProps.length() > 0) {
            DataObject obj = CommonUtil.getPersistenceLite().constructDataObject();
            Row r = new Row("ADSVPNProviderSettings");
            r.set("VPN_SERVER_NAME", vpnProps.optString("VPN_SERVER_NAME"));
            r.set("VPN_PORT_NO", vpnProps.optString("VPN_PORT_NO", ""));
            r.set("IS_VPN_ENABLED", vpnProps.optBoolean("IS_VPN_ENABLED"));
            r.set("IS_SERVICE_ACCOUNT_CONFIGURED", vpnProps.optBoolean("IS_SERVICE_ACCOUNT_CONFIGURED", false));
            r.set("SERVICE_ACCOUNT_NAME", vpnProps.optString("SERVICE_ACCOUNT_NAME"));
            r.set("SERVICE_ACCOUNT_PASSWORD", vpnProps.optString("SERVICE_ACCOUNT_PASSWORD"));
            r.set("ADSVPNProvider_ID", vpnProps.optLong("VPN_PROVIDER_ID"));
            obj.addRow(r);
            CommonUtil.getPersistence().add(obj);
         }

         return setVpnSettingsParams(vpnProps, type);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "VPNSettingsHandler :: setVpnSettings : Exception - " + var6.getMessage());
         return false;
      }
   }

   public static boolean setVpnSettingsParams(JSONObject vpnProp, long vpnType) {
      try {
         long providerId = vpnProp.getLong("VPN_PROVIDER_ID");
         Criteria crit = new Criteria(Column.getColumn("ADSVPNProviderParams", "PARAM_NAME"), "CONNECT_CMD", 3, false);
         crit = crit.and(new Criteria(Column.getColumn("ADSVPNProviderParams", "PARAM_NAME"), "DISCONNECT_CMD", 3, false));
         if (isCustomVPNProvider(providerId)) {
            crit = crit.or(new Criteria(Column.getColumn("ADSVPNProviderParams", "ADSVPNProvider_ID"), providerId, 0));
         }

         DBUtil.delete(crit);
         DataObject obj = CommonUtil.getPersistence().constructDataObject();

         for (String vpnParam : VPN_TYPE_VS_PARAMS[(int)vpnType]) {
            Row row = new Row("ADSVPNProviderParams");
            row.set("ADSVPNProvider_ID", providerId);
            row.set("PARAM_NAME", vpnParam);
            row.set("PARAM_VALUE", vpnProp.opt(vpnParam));
            obj.addRow(row);
         }

         CommonUtil.getPersistence().update(obj);
         return true;
      } catch (Exception var12) {
         logger.log(Level.SEVERE, "VPNSettingsHandler :: setVpnSettingsParams : Exception - " + var12.getMessage());
         return false;
      }
   }

   public static boolean isCustomVPNProvider(Long providerId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSVPNProvider", "VPN_PROVIDER_ID"), providerId, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADSVPNProvider", crit);
         if (!obj.isEmpty()) {
            Iterator it = obj.getRows("ADSVPNProvider");

            while (it.hasNext()) {
               Row r = (Row)it.next();
               String providerName = (String)r.get("VPN_NAME");
               if (providerName.equals("CUSTOM_VPN")) {
                  return true;
               }
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "VPNSettingsHandler :: isCustomVPNProvider : Exception - " + var6.getMessage());
      }

      return false;
   }

   public static void addCCUConfiguration(Long cacheUpdateTypeBit, String domainName) {
      try {
         Criteria crit = new Criteria(Column.getColumn("SSPDomainVsCCUType", "DOMAIN_NAME"), domainName, 0);
         DataObject obj = CommonUtil.getPersistence().get("SSPDomainVsCCUType", crit);
         if (obj.isEmpty()) {
            Row row = new Row("SSPDomainVsCCUType");
            row.set("DOMAIN_NAME", domainName);
            row.set("CACHE_UPDATE_TYPE", cacheUpdateTypeBit);
            obj = DBUtil.getPersistence().constructDataObject();
            obj.addRow(row);
         } else {
            Row row = obj.getFirstRow("SSPDomainVsCCUType");
            row.set("CACHE_UPDATE_TYPE", cacheUpdateTypeBit);
            obj.updateRow(row);
         }

         DBUtil.getPersistence().update(obj);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "VPNSettingsHandler :: addCCUConfiguration : Exception - " + var5.getMessage());
      }
   }

   public static void addCCUConfiguration(String domainName) {
      try {
         Long cacheUpdateTypeBit = getCacheUpdateTypeBit(null);
         if (cacheUpdateTypeBit != null) {
            addCCUConfiguration(cacheUpdateTypeBit, domainName);
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "VPNSettingsHandler :: addCCUConfiguration : Exception - " + var2.getMessage());
      }
   }

   public static boolean isVpnEnabled() {
      boolean isVpnEnabled = false;

      try {
         isVpnEnabled = (Boolean)DBUtil.getColumnValue("ADSVPNProviderSettings", "IS_VPN_ENABLED", (Criteria)null);
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "VPNSettingsHandler :: isVpnEnabled : Exception - " + var2.getMessage());
      }

      return isVpnEnabled;
   }

   public static Long getCacheUpdateTypeBit(String domainName) {
      Long cacheUpdateTypeBit = null;

      try {
         Criteria criteria = null;
         if (!StringUtil.isEmpty(domainName)) {
            criteria = new Criteria(Column.getColumn("SSPDomainVsCCUType", "DOMAIN_NAME"), domainName, 0);
         }

         cacheUpdateTypeBit = (Long)DBUtil.getColumnValue("SSPDomainVsCCUType", "CACHE_UPDATE_TYPE", criteria);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "VPNSettingsHandler :: getCacheUpdateTypeBit : Exception - " + var3.getMessage());
      }

      return cacheUpdateTypeBit;
   }

   public static boolean isCCUTypeEnabled(Long cacheUpdateTypeBitVal, Long cacheUpdateTypeMask) {
      return (cacheUpdateTypeMask & cacheUpdateTypeBitVal) != 0L;
   }

   public static void removeVPNSettings(JSONObject requestObject, JSONObject responseObject) {
      try {
         if (requestObject.optInt("VPN_PROVIDER_ID", -1) > 0) {
            Criteria criteria = new Criteria(Column.getColumn("ADSVPNProviderSettings", "PROVIDER_CONFIG_ID"), null, 1);
            DBUtil.delete(criteria);
         }

         responseObject.put("sSTATUS", "adssp.configuration.admin_tools.vpn_settings.disabled");
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "VPNSettingsHandler :: removeVPNSettings : Exception - " + var3.getMessage());
      }
   }

   public static void removeCacheUpdateType(String domainName) {
      try {
         if (domainName != null) {
            Criteria criteria = new Criteria(Column.getColumn("SSPDomainVsCCUType", "DOMAIN_NAME"), domainName, 0);
            DBUtil.delete(criteria);
         } else {
            DBUtil.delete("SSPDomainVsCCUType", "DOMAIN_NAME", null, 1);
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "VPNSettingsHandler :: removeCCUConfiguration : Exception - " + var2.getMessage());
      }
   }

   public static void removeCCUConfiguration(JSONObject requestObject, JSONObject responseObject) {
      try {
         removeVPNSettings(requestObject, responseObject);
         removeCacheUpdateType(null);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "VPNSettingsHandler :: removeCCUConfiguration : Exception - " + var3.getMessage());
      }
   }

   public static void createCCUConfiguration(Long cacheUpdateTypeBit) {
      try {
         DataObject obj = DBUtil.getPersistence().constructDataObject();

         for (Properties p : DomainHandler.getDomainList(true)) {
            Row row = new Row("SSPDomainVsCCUType");
            row.set("DOMAIN_NAME", p.getProperty("DOMAIN_NAME"));
            row.set("CACHE_UPDATE_TYPE", cacheUpdateTypeBit);
            obj.addRow(row);
         }

         DBUtil.getPersistence().update(obj);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception in createCCUConfiguration method - " + var6.getMessage());
      }
   }

   public static boolean isCCUConfigured(String domainName) {
      return getCacheUpdateTypeBit(domainName) != null;
   }

   public static void setCCUConfiguration(Long cacheUpdateTypeBit) {
      try {
         if (!isCCUConfigured(null)) {
            createCCUConfiguration(cacheUpdateTypeBit);
         } else {
            UpdateQuery updateQuery = new UpdateQueryImpl("SSPDomainVsCCUType");
            updateQuery.setUpdateColumn("CACHE_UPDATE_TYPE", cacheUpdateTypeBit);
            DBUtil.getPersistence().update(updateQuery);
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Exception in createCCUConfiguration method - " + var2.getMessage());
      }
   }

   public static boolean preValidate(JSONObject requestObject) {
      try {
         if (requestObject.optBoolean("IS_CCU_WITHOUT_VPN_ENABLED") || requestObject.optBoolean("IS_VPN_ENABLED")) {
            if (requestObject.optBoolean("IS_VPN_ENABLED")) {
               int providerId = requestObject.optInt("VPN_PROVIDER_ID");
               if (providerId <= 0) {
                  throw new Exception("INVALID VPN_PROVIDER_ID");
               }

               long vpnType = (Long)getVPNProviderColumnValue(providerId, "VPN_TYPE");
               if (vpnType != VPNSettingsHandler.VPN_TYPES.OPEN_VPN.getVpnType() && StringUtil.isEmpty(requestObject.optString("VPN_SERVER_NAME"))) {
                  throw new Exception("INVALID VPN_SERVER_NAME");
               }

               for (String vpnParam : VPN_TYPE_VS_PARAMS[(int)vpnType]) {
                  String paramValue = requestObject.optString(vpnParam);
                  if (StringUtil.isEmpty(paramValue) && !vpnParam.equals("OPEN_VPN_DISCONNECT_CMD") && !vpnParam.equals("VPN_GROUP_NAME")) {
                     throw new Exception("INVALID " + vpnParam);
                  }
               }

               String vpnClientLocation = requestObject.optString("VPN_CLIENT_LOCATION");
               if (vpnType != VPNSettingsHandler.VPN_TYPES.WINDOWS_NATIVE.getVpnType()) {
                  if (!FileUtil.isValidFilePath(vpnClientLocation)) {
                     throw new Exception("INVALID VPN_CLIENT_LOCATION");
                  }

                  if (!ADSSPRoleHandler.isAdminUser(AuthUtil.getUserCredential().getLoginId()) && FileUtil.isUNCFilePath(vpnClientLocation)) {
                     throw new Exception("adssp.reports.schedule_reports.storage_path.unc_storage_path");
                  }
               }

               if (requestObject.has("PRE_SHARED_KEY")) {
                  String preSharedKey = requestObject.optString("PRE_SHARED_KEY");
                  preSharedKey = ClientEncryptionHandler.getPlainText(preSharedKey);
                  if (StringUtil.isEmpty(preSharedKey) || preSharedKey.length() > 255) {
                     throw new Exception("INVALID PRE_SHARED_KEY");
                  }

                  requestObject.put("PRE_SHARED_KEY", preSharedKey);
               }

               if (requestObject.has("OPEN_VPN_DISCONNECT_CMD")) {
                  String openVPNClientName = requestObject.optString("OPEN_VPN_DISCONNECT_CMD");
                  if (!StringUtil.isEmpty(openVPNClientName) && !openVPNClientName.endsWith(".exe")) {
                     throw new Exception("INVALID OPEN_VPN_DISCONNECT_CMD");
                  }
               }

               if (requestObject.optBoolean("IS_SERVICE_ACCOUNT_CONFIGURED", false)) {
                  String serviceAccountUserName = requestObject.optString("SERVICE_ACCOUNT_NAME", "");
                  String serviceAccountPassword = ClientEncryptionHandler.getPlainText(requestObject.optString("SERVICE_ACCOUNT_PASSWORD", ""), false);
                  if (StringUtil.isEmpty(serviceAccountUserName) || StringUtil.isEmpty(serviceAccountPassword)) {
                     throw new Exception("INVALID SERVICE_ACCOUNT_DATA");
                  }

                  requestObject.put("SERVICE_ACCOUNT_PASSWORD", serviceAccountPassword);
               }
            }

            return true;
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, "Exception in preValidate method - " + var9.getMessage());
      }

      return false;
   }

   public static boolean setCCUConfiguration(JSONObject requestObject, JSONObject responseObject) {
      try {
         Long cacheUpdateTypeBit = 0L;
         if (requestObject.optBoolean("IS_CCU_WITHOUT_VPN_ENABLED")) {
            cacheUpdateTypeBit = cacheUpdateTypeBit | WITHOUT_VPN_CLIENT;
         }

         if (requestObject.optBoolean("IS_VPN_ENABLED") && requestObject.optInt("VPN_PROVIDER_ID") > 0) {
            int providerId = requestObject.optInt("VPN_PROVIDER_ID");
            Long vpnType = (Long)getVPNProviderColumnValue(providerId, "VPN_TYPE");
            if (setVpnSettings(requestObject, vpnType)) {
               cacheUpdateTypeBit = cacheUpdateTypeBit | WITH_VPN_CLIENT;
            }
         } else {
            removeVPNSettings(requestObject, responseObject);
         }

         if (cacheUpdateTypeBit != 0L) {
            setCCUConfiguration(cacheUpdateTypeBit);
         }

         return true;
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "VPNSettingsHandler :: setCCUConfiguration : Exception - " + var5.getMessage());
         return false;
      }
   }

   static enum VPN_TYPES {
      FORTINET(1),
      WINDOWS_NATIVE(2),
      CISCO(1),
      CISCO_ANYCONNECT(3),
      SONIC_WALL(4),
      CHECKPOINT(5),
      CUSTOM_VPN(0),
      SONIC_WALL_GLOBAL_VPN(5),
      OPEN_VPN(6);

      private final int vpnType;

      private VPN_TYPES(int vpnType) {
         this.vpnType = vpnType;
      }

      public int getVpnType() {
         return this.vpnType;
      }
   }
}
