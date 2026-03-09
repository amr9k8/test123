package com.manageengine.ads.fw.dashboard;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.dashboard.constants.ChartConstants;
import com.manageengine.ads.fw.util.CommonUtil;

public enum DashboardWidgetTypes {
   CHART("CHART"),
   SUMMARY("SUMMARY"),
   RECENT_ALERTS("RECENT_ALERTS");

   String moduleName;
   Long moduleId;
   String generatorClass;

   public String getModuleName() {
      return this.moduleName;
   }

   public Long getModuleId() {
      return this.moduleId;
   }

   public String getGeneratorClass() {
      return this.generatorClass;
   }

   private DashboardWidgetTypes(String moduleName) {
      try {
         this.moduleName = moduleName;
         Criteria criteria = new Criteria(Column.getColumn("ADSLayoutModules", "NAME"), moduleName, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADSLayoutModules", criteria);
         if (!dataObject.isEmpty()) {
            Row moduleRow = dataObject.getFirstRow("ADSLayoutModules");
            this.moduleId = (Long)moduleRow.get("MODULE_ID");
            this.generatorClass = (String)moduleRow.get("GENERATOR_CLASS");
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }

   public String getDefaultClientComponentName() {
      switch (this) {
         case CHART:
            return "chart-component";
         case SUMMARY:
            return "dashboard/summary-component";
         case RECENT_ALERTS:
            return "dashboard/recent-alerts";
         default:
            throw new IllegalArgumentException("Invalid module");
      }
   }

   public static String getChartModuleName() {
      return CHART.getModuleName();
   }

   public static String getSummaryModuleName() {
      return SUMMARY.getModuleName();
   }

   public static String getMultiChartComponentName() {
      return "dashboard/multi-component";
   }

   public static DashboardWidgetTypes getModule(Long moduleId) {
      for (DashboardWidgetTypes module : DashboardWidgetTypes.class.getEnumConstants()) {
         if (module.moduleId.equals(moduleId)) {
            return module;
         }
      }

      throw new IllegalArgumentException("Invalid module name");
   }

   public static boolean isChartModule(String chartType) {
      return ChartConstants.CHART_TYPES.contains(chartType);
   }
}
