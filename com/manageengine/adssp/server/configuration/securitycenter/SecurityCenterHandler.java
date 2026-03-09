package com.manageengine.adssp.server.configuration.securitycenter;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.adssp.server.db.util.DBUtil;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class SecurityCenterHandler {
   public static final String PRODUCT_SECURITY = "PRODUCT_SECURITY";
   public static final String SSP_SC_TABS_TABLE = "SSPSecurityCenterTabs";
   public static final String SSP_SC_GROUPS_TABLE = "SSPSecurityCenterGroups";
   public static final String SSP_SC_SETTINGS_TABLE = "SSPSecurityCenterSettings";
   public static final String SSP_LHS_MENUS_TABLE = "SSPLHSPanelMenus";
   private static final Logger LOGGER = Logger.getLogger(SecurityCenterHandler.class.getName());

   public static JSONObject getRecommendedSettingsData(Long userId, String tabName) {
      JSONObject recommendedTabData = new JSONObject();

      try {
         JSONObject settings = getSecuritySettings(userId, tabName, true);
         recommendedTabData.put("TOTAL_TAB_SETTINGS_COUNT", settings.optLong("RECOMMENDED_TAB_SETTINGS_COUNT", 0L));
         recommendedTabData.put("UNCONFIGURED_SETTINGS_COUNT", settings.optLong("UNCONFIGURED_RECOMMENDED_TAB_SETTINGS_COUNT", 0L));
         recommendedTabData.put("DISPLAY_NAME", settings.optString("SECURITY_TAB_TITLE"));
         recommendedTabData.put("IS_CONFIGURED", settings.optLong("UNCONFIGURED_RECOMMENDED_TAB_SETTINGS_COUNT", 0L) == 0L);
         Criteria criteria = new Criteria(new Column("SSPSecurityCenterTabs", "TAB_NAME"), tabName, 0);
         SelectQueryImpl selectQuery = new SelectQueryImpl(new Table("SSPSecurityCenterTabs"));
         Join join = new Join(new Table("SSPSecurityCenterTabs"), new Table("SSPLHSPanelMenus"), new String[]{"MENU_ID"}, new String[]{"MENU_ID"}, 2);
         selectQuery.addJoin(join);
         selectQuery.addSelectColumn(new Column("SSPLHSPanelMenus", "MENU_ID"));
         selectQuery.addSelectColumn(new Column("SSPLHSPanelMenus", "LINK_TO"));
         selectQuery.setCriteria(criteria);
         DataObject dataObject = DBUtil.getCachedPersistence().get(selectQuery);
         if (!dataObject.isEmpty()) {
            Row lhsRow = dataObject.getFirstRow("SSPLHSPanelMenus");
            recommendedTabData.put("REDIRECT_ROUTE", lhsRow.get("LINK_TO"));
         }
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, " ::Exception in the getRecommendedSettingsData:: " + var9.getMessage(), (Throwable)var9);
      }

      return recommendedTabData;
   }

   public static JSONObject getSecuritySettings(Long userId, String tabName, boolean isConfigStatusAloneNeeded) {
      JSONObject securitySettings = new JSONObject();
      JSONArray groupSettingsArray = new JSONArray();
      Long unConfiguredRecommendedTabSettingsCount = 0L;
      Long recommendedTabSettingsCount = 0L;
      Long totalTabSettingsCount = 0L;
      Long unConfiguredTabSettingsCount = 0L;

      try {
         Criteria groupCriteria = new Criteria(Column.getColumn("SSPSecurityCenterTabs", "TAB_NAME"), tabName, 0);
         SelectQueryImpl selectQuery = new SelectQueryImpl(new Table("SSPSecurityCenterTabs"));
         SortColumn sortColumn = new SortColumn(Column.getColumn("SSPSecurityCenterGroups", "PRIORITY"), true);
         Join join = new Join(new Table("SSPSecurityCenterTabs"), new Table("SSPSecurityCenterGroups"), new String[]{"TAB_ID"}, new String[]{"TAB_ID"}, 2);
         selectQuery.addJoin(join);
         selectQuery.addSortColumn(sortColumn);
         selectQuery.addSelectColumn(new Column(null, "*"));
         selectQuery.setCriteria(groupCriteria);
         DataObject dataObject = DBUtil.getCachedPersistence().get(selectQuery);
         boolean showSecurityScore = false;
         boolean showConfigCount = false;
         double score = 0.0;
         if (!dataObject.isEmpty()) {
            Row tabRow = dataObject.getFirstRow("SSPSecurityCenterTabs");
            showSecurityScore = tabRow.getBoolean("SHOW_SECURITY_SCORE");
            showConfigCount = tabRow.getBoolean("SHOW_CONFIG_COUNT");
            String className = (String)tabRow.get("CLASS_NAME");
            Iterator iterator = dataObject.getRows("SSPSecurityCenterGroups");

            while (iterator.hasNext()) {
               JSONObject groupSettings = new JSONObject();
               Row row = (Row)iterator.next();
               Long groupId = (Long)row.get("GROUP_ID");
               groupSettings.put("GROUP_NAME", (String)row.get("GROUP_DISPLAY_NAME"));
               JSONObject groupSettingsObject = getGroupSettings(userId, groupId, className, isConfigStatusAloneNeeded);
               if (groupSettingsObject.has("SETTINGS")) {
                  if (showConfigCount) {
                     unConfiguredRecommendedTabSettingsCount = unConfiguredRecommendedTabSettingsCount
                        + groupSettingsObject.optLong("UNCONFIGURED_RECOMMENDED_GROUP_SETTINGS_COUNT", 0L);
                     recommendedTabSettingsCount = recommendedTabSettingsCount + groupSettingsObject.optLong("RECOMMENDED_GROUP_SETTINGS_COUNT", 0L);
                     totalTabSettingsCount = totalTabSettingsCount + groupSettingsObject.optLong("TOTAL_GROUP_SETTINGS_COUNT", 0L);
                     unConfiguredTabSettingsCount = unConfiguredTabSettingsCount + groupSettingsObject.optLong("UNCONFIGURED_GROUP_SETTINGS_COUNT", 0L);
                  }

                  groupSettings.put("GROUP_SETTINGS", groupSettingsObject);
                  groupSettingsArray.put(groupSettings);
                  if (showSecurityScore) {
                     score += groupSettingsObject.optDouble("CONFIGURE_SCORE", 0.0);
                  }
               }
            }
         }

         securitySettings.put("SECURITY_SETTINGS", groupSettingsArray);
         securitySettings.put("SHOW_CONFIG_COUNT", showConfigCount);
         if (showConfigCount) {
            securitySettings.put("UNCONFIGURED_RECOMMENDED_TAB_SETTINGS_COUNT", unConfiguredRecommendedTabSettingsCount);
            securitySettings.put("RECOMMENDED_TAB_SETTINGS_COUNT", recommendedTabSettingsCount);
            securitySettings.put("TOTAL_TAB_SETTINGS_COUNT", totalTabSettingsCount);
            securitySettings.put("UNCONFIGURED_TAB_SETTINGS_COUNT", unConfiguredTabSettingsCount);
         }

         securitySettings.put("SHOW_SECURITY_SCORE", showSecurityScore);
         securitySettings.put("SCORE", score);
         Criteria tabCriteria = new Criteria(Column.getColumn("SSPSecurityCenterTabs", "TAB_NAME"), tabName, 0);
         DataObject tabDataObject = dataObject.getDataObject("SSPSecurityCenterTabs", tabCriteria);
         if (!tabDataObject.isEmpty()) {
            Row tabRow = tabDataObject.getFirstRow("SSPSecurityCenterTabs");
            securitySettings.put("SECURITY_TAB_TITLE", (String)tabRow.get("TAB_DISPLAY_NAME"));
         }
      } catch (Exception var25) {
         LOGGER.log(Level.SEVERE, " ::Exception in the getSecuritySettings:: " + var25.getMessage(), (Throwable)var25);
      }

      return securitySettings;
   }

   public static synchronized JSONObject getGroupSettings(Long userId, Long groupId, String className, boolean isConfigStatusAloneNeeded) {
      JSONObject settings = new JSONObject();
      JSONArray groupSettings = new JSONArray();
      long unConfiguredRecommendedSettings = 0L;
      long recommendedGroupSettingsCount = 0L;
      long totalSettingsCount = 0L;
      long unConfiguredSettingsCount = 0L;
      double skipScore = 0.0;
      double configuredScore = 0.0;
      double eligibleScore = 0.0;
      double groupScore = 0.0;
      boolean isRecommendedSettingsConfigured = true;

      try {
         SelectQueryImpl selectQuery = new SelectQueryImpl(new Table("SSPSecurityCenterSettings"));
         Criteria settingsCriteria = new Criteria(Column.getColumn("SSPSecurityCenterSettings", "GROUP_ID"), groupId, 0);
         SortColumn sortColumn = new SortColumn(Column.getColumn("SSPSecurityCenterSettings", "PRIORITY"), true);
         selectQuery.setCriteria(settingsCriteria);
         selectQuery.addSortColumn(sortColumn);
         selectQuery.addSelectColumn(new Column(null, "*"));
         DataObject dataObject = DBUtil.getCachedPersistence().get(selectQuery);
         if (!dataObject.isEmpty()) {
            Class securityCenterClass = Class.forName(className);
            SecurityCenterInterface securityCenterImplementation = (SecurityCenterInterface)securityCenterClass.newInstance();
            Iterator iterator = dataObject.getRows("SSPSecurityCenterSettings");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();

               try {
                  JSONObject settingsObject = new JSONObject();
                  boolean isRecommended = row.getBoolean("IS_RECOMMENDED");
                  settingsObject.put("SETTING_NAME", row.getString("SETTING_NAME"));
                  settingsObject.put("TITLE", row.getString("SETTING_DISPLAY_NAME"));
                  settingsObject.put("REDIRECT_ROUTE", row.getString("REDIRECT_ROUTE"));
                  settingsObject.put("HAS_POPUP", row.getBoolean("HAS_POPUP"));
                  settingsObject.put("IS_RECOMMENDED", isRecommended);
                  settingsObject.put("METHOD_NAME", row.getString("METHOD_NAME"));
                  if (!row.getBoolean("IS_ENABLED")) {
                     LOGGER.log(Level.INFO, "Skipped the setting named:: " + row.get("SETTING_NAME") + ", as it is not enabled in product.");
                  } else {
                     settingsObject = securityCenterImplementation.getSettings(userId, settingsObject, isConfigStatusAloneNeeded);
                     recommendedGroupSettingsCount += isRecommended ? 1L : 0L;
                     int weightage = row.getInt("WEIGHTAGE");
                     groupScore += weightage;
                     if (settingsObject.optBoolean("IS_SKIPPED")) {
                        skipScore += weightage;
                        groupSettings.put(settingsObject);
                        LOGGER.log(
                           Level.INFO,
                           "Skipped the setting named:: " + row.get("SETTING_NAME") + ", as the setting is not needed for the current configurations"
                        );
                     } else {
                        eligibleScore += weightage;
                        if (!settingsObject.optBoolean("IS_CONFIGURED")) {
                           unConfiguredSettingsCount++;
                           if (isRecommended) {
                              unConfiguredRecommendedSettings++;
                              isRecommendedSettingsConfigured = false;
                           }
                        } else {
                           configuredScore += weightage;
                        }

                        totalSettingsCount++;
                        groupSettings.put(settingsObject);
                     }
                  }
               } catch (Exception var34) {
                  LOGGER.log(Level.SEVERE, "::Exception in the getGroupSettings::" + var34.getMessage(), (Throwable)var34);
               }
            }

            if (!groupSettings.isEmpty()) {
               if (skipScore != 0.0) {
                  configuredScore = Math.round(configuredScore / eligibleScore * groupScore);
               }

               settings.put("SETTINGS", groupSettings);
               settings.put("IS_RECOMMENDED_SETTINGS_CONFIGURED", isRecommendedSettingsConfigured);
               settings.put("RECOMMENDED_GROUP_SETTINGS_COUNT", recommendedGroupSettingsCount);
               settings.put("UNCONFIGURED_RECOMMENDED_GROUP_SETTINGS_COUNT", unConfiguredRecommendedSettings);
               settings.put("TOTAL_GROUP_SETTINGS_COUNT", totalSettingsCount);
               settings.put("UNCONFIGURED_GROUP_SETTINGS_COUNT", unConfiguredSettingsCount);
               settings.put("CONFIGURE_SCORE", configuredScore);
            }
         }
      } catch (Exception var35) {
         LOGGER.log(Level.SEVERE, "::Exception in the getGroupSettings::" + var35.getMessage(), (Throwable)var35);
      }

      return settings;
   }
}
