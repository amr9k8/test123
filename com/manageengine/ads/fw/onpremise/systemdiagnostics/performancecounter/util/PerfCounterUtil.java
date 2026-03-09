package com.manageengine.ads.fw.onpremise.systemdiagnostics.performancecounter.util;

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
import com.manageengine.ads.fw.common.db.DBHandler;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.ObjectFactory;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.common.util.WhitelistedReflectionHandler;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.jni.PerfCounterJNIHandler;
import com.manageengine.ads.fw.onpremise.systemdiagnostics.GenericHandlerUtil;
import com.manageengine.ads.fw.onpremise.systemdiagnostics.performancecounter.PerfCounterProductHandler;
import com.manageengine.ads.fw.onpremise.systemdiagnostics.performancecounter.categories.PerfCounterBase;
import com.manageengine.ads.fw.util.CommonUtil;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class PerfCounterUtil {
   private static final Logger LOGGER = Logger.getLogger(PerfCounterUtil.class.getName());
   private static final HashSet<String> PC_SAFELIST = GenericHandlerUtil.getCategoriesImplList("FwPerfCounterCategories");
   private static DecimalFormat df = new DecimalFormat("0.0");
   private static Long[] configCategoryList = initConfigCategoryList();
   private static Map<String, Long[]> categoryAttributeMap = initCategoryAttributeMap();
   private static Map<String, String> categoryDisplayMap = initCategoryDisplayMap();
   private static Map<String, ArrayList<Double>> cpuMap = new HashMap<>();
   private static Map<String, ArrayList<Double>> memMap = new HashMap<>();
   private static long datetime = TimeUtil.getTodayEpoch();
   private static final Long PC_TREND_INTERVAL_IN_MILLIS = Long.parseLong(CommonUtil.getProductParamValue("PC_TREND_INTERVAL_IN_MINS", String.valueOf(1440L)))
      * 60000L;
   private static PerfCounterProductHandler pcProductHandler;

   private static Long[] initConfigCategoryList() {
      List<Long> attrMap = new ArrayList<>();

      try {
         pcProductHandler = (PerfCounterProductHandler)ObjectFactory.getInstance().getImpl("PERFCOUNTER_PRODUCT_HANDLER_IMPL");
         Iterator rows = DBUtil.getRows("FwPerfCounterConfigCategoryMapping", null);

         while (rows.hasNext()) {
            Row mappingRow = (Row)rows.next();
            boolean isValid = pcProductHandler.checkIfScheduleAllowed((Long)mappingRow.get("CONFIG_CATEGORY_ID"));
            if (isValid) {
               attrMap.add((Long)mappingRow.get("CONFIG_CATEGORY_ID"));
            }
         }
      } catch (Exception var4) {
         LOGGER.warning("Exception during initConfigCategoryList(): " + var4.getMessage());
      }

      Long[] configCategoryIds = new Long[attrMap.size()];
      attrMap.toArray(configCategoryIds);
      return configCategoryIds;
   }

   private static Map<String, Long[]> initCategoryAttributeMap() {
      Map<String, Long[]> map = new HashMap<>();

      try {
         SelectQuery sql = new SelectQueryImpl(Table.getTable("FwPerfCounterAttributes"));
         sql.addJoin(
            new Join("FwPerfCounterAttributes", "FwPerfCounterCategoryAttributeMapping", new String[]{"ATTRIBUTE_ID"}, new String[]{"ATTRIBUTE_ID"}, 2)
         );
         sql.addSelectColumn(Column.getColumn("FwPerfCounterCategoryAttributeMapping", "*"));
         sql.addSelectColumn(Column.getColumn("FwPerfCounterAttributes", "*"));
         DataObject dataObject = DBHandler.getPersistenceObject().get(sql);
         if (!dataObject.isEmpty()) {
            Iterator attributeRows = dataObject.getRows("FwPerfCounterAttributes");

            while (attributeRows.hasNext()) {
               List ids = new ArrayList();
               Row attributeRow = (Row)attributeRows.next();
               Iterator mapRows = dataObject.getRows("FwPerfCounterCategoryAttributeMapping", attributeRow);

               while (mapRows.hasNext()) {
                  Row mapRow = (Row)mapRows.next();
                  ids.add(mapRow.get("CATEGORY_ATTRIBUTE_ID"));
               }

               Long[] idArr = new Long[ids.size()];
               ids.toArray(idArr);
               map.put((String)attributeRow.get("ATTRIBUTE_NAME"), idArr);
            }
         }
      } catch (Exception var8) {
         LOGGER.warning("Exception during initCatAttrMap(): " + var8.getMessage());
      }

      return map;
   }

   private static Map<String, String> initCategoryDisplayMap() {
      Map<String, String> map = new HashMap<>();

      try {
         DataObject doo = getCategoryDO(null);
         Iterator categoryIter = doo.getRows("FwPerfCounterCategories");

         while (categoryIter.hasNext()) {
            Row categoryRow = (Row)categoryIter.next();
            String categoryImpl = (String)categoryRow.get("CATEGORY_IMPLEMENTATION");
            if (categoryImpl == null) {
               String cmdOptions = categoryRow.get("ADDITIONAL_OPTIONS") != null ? (String)categoryRow.get("ADDITIONAL_OPTIONS") : "";
               String key = (String)categoryRow.get("CATEGORY_FILENAME");
               if (key != null) {
                  map.put(key + cmdOptions, (String)categoryRow.get("CATEGORY_DESCRIPTION"));
               }
            } else {
               PerfCounterBase pcb = (PerfCounterBase)new WhitelistedReflectionHandler().forName(categoryImpl, PC_SAFELIST).newInstance();
               String key = pcb.getFileName() + pcb.getAdditionalOptions();
               map.put(key, (String)categoryRow.get("CATEGORY_DESCRIPTION"));
            }
         }
      } catch (Exception var7) {
         LOGGER.warning("Exception occured during initCatDisplayMap: " + var7.getMessage());
      }

      return map;
   }

   public static DataObject getCategoryDO(Criteria categoryCri) {
      try {
         SelectQuery sql = new SelectQueryImpl(Table.getTable("FwPerfCounterCategories"));
         sql.addJoin(new Join("FwPerfCounterCategories", "FwPerfCounterCategoryAttributeMapping", new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 2));
         sql.addJoin(new Join("FwPerfCounterCategories", "FwPerfCounterConfigCategoryMapping", new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 2));
         sql.addSelectColumn(Column.getColumn("FwPerfCounterCategories", "*"));
         sql.addSelectColumn(Column.getColumn("FwPerfCounterCategoryAttributeMapping", "*"));
         sql.addSelectColumn(Column.getColumn("FwPerfCounterConfigCategoryMapping", "*"));
         sql.addSortColumn(new SortColumn("FwPerfCounterCategories", "CATEGORY_ID", true));
         sql.setCriteria(categoryCri);
         return DBHandler.getPersistenceObject().get(sql);
      } catch (Exception var2) {
         LOGGER.log(Level.WARNING, "Exception in getCategoryDO", (Throwable)var2);
         return null;
      }
   }

   private static String getLocFromSystemProperty(String location) {
      if (location != null && location.contains("{") && location.contains("}")) {
         String propKey = location.substring(location.indexOf("{") + 1, location.lastIndexOf("}"));
         String loc = System.getProperty(propKey).concat(location.substring(location.lastIndexOf("}") + 1));
         location = loc.replaceAll("\\\\", "/");
         if (CommonUtil.isWindows()) {
            location = location.replaceAll("/", "\\\\");
         }
      }

      return location;
   }

   public static DataObject getCategoryDOWithCri(String attributeName) {
      Criteria categoryAttributeCri = new Criteria(
         Column.getColumn("FwPerfCounterCategoryAttributeMapping", "CATEGORY_ATTRIBUTE_ID"), categoryAttributeMap.get(attributeName), 8
      );
      Criteria configCategoryCri = new Criteria(Column.getColumn("FwPerfCounterConfigCategoryMapping", "CONFIG_CATEGORY_ID"), configCategoryList, 8);
      return getCategoryDO(categoryAttributeCri.and(configCategoryCri));
   }

   public static JSONObject storePCMethodInvoker(String attrReq) {
      return fetchPCMethodInvoker(attrReq, true);
   }

   public static JSONObject fetchPCMethodInvoker(String attributeName, boolean storeTrendAlone) {
      List<String> procName = new ArrayList<>();
      List<String> procPath = new ArrayList<>();
      List<String> cmdLineOptions = new ArrayList<>();

      try {
         DataObject dObj = getCategoryDOWithCri(attributeName);
         if (!dObj.isEmpty()) {
            Iterator rows = dObj.getRows("FwPerfCounterCategories");

            while (rows.hasNext()) {
               Row categoryRow = (Row)rows.next();
               if ((String)categoryRow.get("CATEGORY_IMPLEMENTATION") == null) {
                  String fileName = (String)categoryRow.get("CATEGORY_FILENAME");
                  String location = getLocFromSystemProperty((String)categoryRow.get("CATEGORY_LOCATION"));
                  if (fileName != null && location != null) {
                     procName.add(fileName);
                     procPath.add(location);
                     String cmdOptions = categoryRow.get("ADDITIONAL_OPTIONS") != null ? (String)categoryRow.get("ADDITIONAL_OPTIONS") : "";
                     cmdLineOptions.add(cmdOptions);
                  }
               } else {
                  PerfCounterBase pcb = (PerfCounterBase)new WhitelistedReflectionHandler()
                     .forName((String)categoryRow.get("CATEGORY_IMPLEMENTATION"), PC_SAFELIST)
                     .newInstance();
                  procName.add(pcb.getFileName());
                  procPath.add(pcb.getLocation());
                  cmdLineOptions.add(pcb.getAdditionalOptions());
               }
            }
         }
      } catch (Exception var11) {
         LOGGER.log(Level.WARNING, "Exception occurred in fetchPCMethodInvoker", (Throwable)var11);
      }

      String[] processesPath = new String[procPath.size()];
      procPath.toArray(processesPath);
      String[] processesName = new String[procName.size()];
      procName.toArray(processesName);
      String[] cmdOptions = new String[cmdLineOptions.size()];
      cmdLineOptions.toArray(cmdOptions);
      return getCurrentPerfCounterValue(attributeName, processesPath, processesName, cmdOptions, storeTrendAlone);
   }

   private static JSONObject getCurrentPerfCounterValue(
      String attributeName, String[] processesPath, String[] processesName, String[] cmdOptions, boolean storeTrendAlone
   ) {
      HashMap<String, Double> valueMap = new HashMap<>();

      try {
         switch (attributeName) {
            case "CPU_USAGE":
               valueMap = new PerfCounterJNIHandler().GetAsyncCPUUsage(processesPath, processesName, cmdOptions);
               break;
            case "MEMORY_USAGE":
               valueMap = new PerfCounterJNIHandler().GetAsyncRAMUsage(processesPath, processesName, cmdOptions);
         }

         storeValue(valueMap, attributeName);
         if (storeTrendAlone) {
            return new JSONObject();
         }
      } catch (Exception var8) {
         LOGGER.log(Level.WARNING, "Exception occurred in getCurrentPerfCounterValue", (Throwable)var8);
      }

      return handleResponse(valueMap, attributeName);
   }

   private static JSONObject handleResponse(HashMap<String, Double> valueMap, String attributeName) {
      JSONObject res = new JSONObject();
      JSONArray pcAttr = new JSONArray();
      JSONObject obj = new JSONObject();
      Double total = 0.0;

      try {
         for (Entry<String, Double> attr : valueMap.entrySet()) {
            JSONObject json = new JSONObject();
            if (!attr.getKey().equals("TotalCPUUsed") && !attr.getKey().equals("TotalRAMUsed") && !attr.getKey().equals("TotalRAMAvailable")) {
               String displayName = categoryDisplayMap.get(attr.getKey());
               json.put("name", I18N.getInstance().getBundle().getString(displayName));
               json.put("WIDTH", pcProductHandler.getCategoryWidth(displayName));
               total = total + attr.getValue();
               switch (attributeName) {
                  case "MEMORY_USAGE":
                     json.put("USAGE", GenericHandlerUtil.convertSizeForDisplay(String.valueOf(attr.getValue() * 1024.0 * 1024.0), "0.0"));
                     json.put("TOOLTIP", Math.round(attr.getValue() / valueMap.get("TotalRAMAvailable") * 1000.0) / 10.0 + "%");
                     break;
                  case "CPU_USAGE":
                     json.put("USAGE", df.format(attr.getValue()).concat("%"));
                     break;
                  default:
                     json.put("USAGE", attr.getValue());
               }

               obj.put(displayName, json);
            }
         }

         String[] processesOrder = pcProductHandler.getCategoryOrder();

         for (String process : processesOrder) {
            if (!obj.isNull(process)) {
               pcAttr.put(obj.getJSONObject(process));
            }
         }

         JSONArray alerts = new JSONArray();
         switch (attributeName) {
            case "MEMORY_USAGE":
               Double usedRam = GenericHandlerUtil.convertMBToGB(valueMap.get("TotalRAMUsed"));
               Double availRam = GenericHandlerUtil.convertMBToGB(valueMap.get("TotalRAMAvailable"));
               String val = String.format("%.1f", usedRam) + "/" + String.format("%.1f", availRam).concat(" GB");
               res.put("SYSTEM_USAGE", val);
               Double percent = valueMap.get("TotalRAMUsed") / valueMap.get("TotalRAMAvailable") * 100.0;
               res.put("SYSTEM_PERCENT_USED", percent.intValue());
               res.put("SYSTEM_TOOLTIP", percent.intValue() + "%");
               Double productPercent = Math.round(total / valueMap.get("TotalRAMAvailable") * 1000.0) / 10.0;
               res.put("TOOLTIP", productPercent + "%")
                  .put("TOTAL_USAGE", GenericHandlerUtil.convertSizeForDisplay(String.valueOf(total * 1024.0 * 1024.0), "0.0"));
               res.put("ALERT_LEVEL", GenericHandlerUtil.getGaugeWarningStatus(percent.intValue()));
               alerts.put(pcProductHandler.getAlertJson("MEMORY_USAGE").put("ALERT_LEVEL", GenericHandlerUtil.getGaugeWarningStatus(productPercent.intValue())));
               break;
            case "CPU_USAGE":
               int totCPU = (int)Math.ceil(valueMap.get("TotalCPUUsed"));
               res.put("SYSTEM_PERCENT_USED", totCPU);
               res.put("SYSTEM_USAGE", totCPU + "%");
               res.put("TOTAL_USAGE", df.format(total).concat("%"));
               res.put("ALERT_LEVEL", GenericHandlerUtil.getGaugeWarningStatus(totCPU));
               alerts.put(pcProductHandler.getAlertJson("CPU_USAGE").put("ALERT_LEVEL", GenericHandlerUtil.getGaugeWarningStatus(total.intValue())));
         }

         res.put("ALERTS", alerts);
         res.put("PROCESSES", pcAttr);
      } catch (Exception var16) {
         LOGGER.log(Level.WARNING, "Exception occurred in handleResponse", (Throwable)var16);
      }

      return res;
   }

   private static Double getAvgPCValue(String categoryName, Double attributeValue, String attributeName) {
      if (!attributeName.equals("CPU_USAGE") && !attributeName.equals("MEMORY_USAGE")) {
         return attributeValue;
      } else {
         if (datetime != TimeUtil.getTodayEpoch()) {
            datetime = TimeUtil.getTodayEpoch();
            cpuMap.clear();
            memMap.clear();
         }

         Map<String, ArrayList<Double>> map;
         if (attributeName.equals("CPU_USAGE")) {
            map = cpuMap;
         } else {
            map = memMap;
         }

         ArrayList<Double> values;
         if (map.containsKey(categoryName)) {
            values = map.get(categoryName);
            values.add(attributeValue);
         } else {
            values = new ArrayList<>();
            values.add(attributeValue);
            map.put(categoryName, values);
         }

         double total = 0.0;

         for (Double val : values) {
            total += val;
         }

         return total / values.size();
      }
   }

   private static Double getValueFromMap(HashMap<String, Double> valueMap, Row categoryRow, String attributeName) throws Exception {
      switch (attributeName) {
         case "CPU_USAGE":
         case "MEMORY_USAGE":
            if (categoryRow.get("CATEGORY_NAME").equals("SYSTEM_USAGE")) {
               if (attributeName.equals("CPU_USAGE")) {
                  return valueMap.get("TotalCPUUsed");
               }

               return valueMap.get("TotalRAMUsed");
            } else {
               String categoryImpl = (String)categoryRow.get("CATEGORY_IMPLEMENTATION");
               if (categoryImpl == null) {
                  String cmdOptions = categoryRow.get("ADDITIONAL_OPTIONS") != null ? (String)categoryRow.get("ADDITIONAL_OPTIONS") : "";
                  String key = categoryRow.get("CATEGORY_FILENAME") + cmdOptions;
                  return valueMap.get(key);
               }

               PerfCounterBase pcb = (PerfCounterBase)new WhitelistedReflectionHandler().forName(categoryImpl, PC_SAFELIST).newInstance();
               return valueMap.get(pcb.getFileName() + pcb.getAdditionalOptions());
            }
         case "READ_THROUGHPUT":
            return valueMap.get("DiskReadThroughput");
         case "READ_IOPS":
            return valueMap.get("DiskReadIOPS");
         case "WRITE_THROUGHPUT":
            return valueMap.get("DiskWriteThroughput");
         case "WRITE_IOPS":
            return valueMap.get("DiskWriteIOPS");
         default:
            return 0.0;
      }
   }

   private static JSONObject getAttributeDetails(double value, String attribute) {
      JSONObject attributeDetail = new JSONObject();

      try {
         attributeDetail.put(attribute, df.format(value));
      } catch (Exception var5) {
         LOGGER.log(Level.WARNING, "Exception occurred in getAttributeDetails", (Throwable)var5);
      }

      return attributeDetail;
   }

   public static JSONObject calcAndStoreForPCAttr(
      String location, String fileName, String additionalOptions, long categoryAttributeId, long configCategoryId, long currentTime
   ) {
      JSONObject pcAttr = new JSONObject();

      try {
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("FwPerfCounterCategoryAttributeMapping"));
         selectQuery.addJoin(
            new Join("FwPerfCounterCategoryAttributeMapping", "FwPerfCounterAttributes", new String[]{"ATTRIBUTE_ID"}, new String[]{"ATTRIBUTE_ID"}, 1)
         );
         selectQuery.addJoin(
            new Join("FwPerfCounterCategoryAttributeMapping", "FwPerfCounterCategories", new String[]{"CATEGORY_ID"}, new String[]{"CATEGORY_ID"}, 1)
         );
         selectQuery.addSelectColumn(Column.getColumn("FwPerfCounterCategoryAttributeMapping", "*"));
         selectQuery.addSelectColumn(Column.getColumn("FwPerfCounterAttributes", "*"));
         selectQuery.addSelectColumn(Column.getColumn("FwPerfCounterCategories", "*"));
         selectQuery.setCriteria(new Criteria(Column.getColumn("FwPerfCounterCategoryAttributeMapping", "CATEGORY_ATTRIBUTE_ID"), categoryAttributeId, 0));
         DataObject doo = DBHandler.getPersistenceLiteObject().get(selectQuery);
         if (!doo.isEmpty()) {
            Row attributeRow = doo.getRow("FwPerfCounterAttributes");
            String attributeName = (String)attributeRow.get("ATTRIBUTE_NAME");
            double value = 0.0;
            switch (attributeName) {
               case "CPU_USAGE": {
                  HashMap<String, Double> valueMap = new PerfCounterJNIHandler().GetProcessCPUUsage(location, fileName, additionalOptions);
                  value = valueMap.get("CPUUsed");
                  break;
               }
               case "MEMORY_USAGE": {
                  HashMap<String, Double> valueMap = new PerfCounterJNIHandler().GetProcessRAMUsage(location, fileName, additionalOptions);
                  value = valueMap.get("RAMUsed");
               }
            }

            String catName = (String)doo.getRow("ADDITIONAL_OPTIONS").get("CATEGORY_NAME");
            value = getAvgPCValue(catName, value, attributeName);
            storePCTrend(currentTime, configCategoryId, categoryAttributeId, value);
            pcAttr.put(attributeName, getAttributeDetails(value, attributeName));
         }
      } catch (JSONException | DataAccessException var19) {
         LOGGER.log(Level.WARNING, "Exception occurred in calcAndStoreForPCAttr", (Throwable)var19);
      }

      return pcAttr;
   }

   private static void storeValue(HashMap<String, Double> valueMap, String attributeName) {
      try {
         DataObject dObj = getCategoryDOWithCri(attributeName);
         if (dObj != null && !dObj.isEmpty()) {
            Iterator categoryIter = dObj.getRows("FwPerfCounterCategories");

            while (categoryIter.hasNext()) {
               Row categoryRow = (Row)categoryIter.next();
               long time;
               if (PC_TREND_INTERVAL_IN_MILLIS == 86400000L) {
                  time = TimeUtil.getTodayEpoch();
               } else {
                  time = System.currentTimeMillis();
               }

               Row categoryAttributeRow = dObj.getRow("FwPerfCounterCategoryAttributeMapping", categoryRow);
               Row configCategoryegoryRow = dObj.getRow("FwPerfCounterConfigCategoryMapping", categoryRow);
               Long categoryAttributeId = (Long)categoryAttributeRow.get("CATEGORY_ATTRIBUTE_ID");
               Long configCategoryId = (Long)configCategoryegoryRow.get("CONFIG_CATEGORY_ID");
               Double attributeValue = getValueFromMap(valueMap, categoryRow, attributeName);
               if (attributeName.equals("CPU_USAGE") || attributeName.equals("MEMORY_USAGE")) {
                  attributeValue = getAvgPCValue((String)categoryRow.get("CATEGORY_NAME"), attributeValue, attributeName);
               }

               storePCTrend(time, configCategoryId, categoryAttributeId, attributeValue);
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.WARNING, "Exception occurred in storeValue", (Throwable)var12);
      }
   }

   public static void storePCTrend(long currentTime, long configCategoryId, long categoryAttributeId, double value) {
      try {
         SelectQuery sql = new SelectQueryImpl(Table.getTable("FwPerfCounterTrend"));
         Criteria configCategoryCri = new Criteria(Column.getColumn("FwPerfCounterTrend", "CONFIG_CATEGORY_ID"), configCategoryId, 0);
         Criteria categoryAttributeCri = new Criteria(Column.getColumn("FwPerfCounterTrend", "CATEGORY_ATTRIBUTE_ID"), categoryAttributeId, 0);
         sql.setCriteria(configCategoryCri.and(categoryAttributeCri));
         sql.addSelectColumn(Column.getColumn("FwPerfCounterTrend", "*"));
         sql.addSortColumn(new SortColumn("FwPerfCounterTrend", "TIME", false));
         DataObject dataObject = DBHandler.getPersistenceObject().get(sql);
         if (!dataObject.isEmpty()) {
            Row pcTrendRow = dataObject.getFirstRow("FwPerfCounterTrend");
            if (pcTrendRow != null) {
               long timeInDB = (Long)pcTrendRow.get("TIME");
               if (currentTime - timeInDB < PC_TREND_INTERVAL_IN_MILLIS) {
                  pcTrendRow.set("VALUE", value);
                  dataObject.updateRow(pcTrendRow);
                  DBHandler.getPersistenceObject().update(dataObject);
                  return;
               }
            }
         }

         Row pcTrendRow = new Row("FwPerfCounterTrend");
         pcTrendRow.set("TIME", currentTime);
         pcTrendRow.set("CATEGORY_ATTRIBUTE_ID", categoryAttributeId);
         pcTrendRow.set("CONFIG_CATEGORY_ID", configCategoryId);
         pcTrendRow.set("VALUE", value);
         dataObject.addRow(pcTrendRow);
         DBHandler.getPersistenceObject().update(dataObject);
      } catch (DataAccessException var15) {
         LOGGER.log(Level.WARNING, "Exception occurred in storePCTrend", (Throwable)var15);
      }
   }

   public static JSONArray fetchTrend(long categoryAttributeId, long configCategoryId, long[] startAndEndTime) {
      JSONArray trend = new JSONArray();
      DecimalFormat df = new DecimalFormat("0.0");

      try {
         SelectQuery sql = new SelectQueryImpl(Table.getTable("FwPerfCounterTrend"));
         sql.addJoin(
            new Join(
               "FwPerfCounterTrend", "FwPerfCounterCategoryAttributeMapping", new String[]{"CATEGORY_ATTRIBUTE_ID"}, new String[]{"CATEGORY_ATTRIBUTE_ID"}, 1
            )
         );
         sql.addJoin(
            new Join("FwPerfCounterTrend", "FwPerfCounterConfigCategoryMapping", new String[]{"CONFIG_CATEGORY_ID"}, new String[]{"CONFIG_CATEGORY_ID"}, 1)
         );
         sql.addJoin(
            new Join("FwPerfCounterCategoryAttributeMapping", "FwPerfCounterAttributes", new String[]{"ATTRIBUTE_ID"}, new String[]{"ATTRIBUTE_ID"}, 1)
         );
         Criteria categoryAttributeCri = new Criteria(Column.getColumn("FwPerfCounterTrend", "CATEGORY_ATTRIBUTE_ID"), categoryAttributeId, 0);
         Criteria configCategoryCri = new Criteria(Column.getColumn("FwPerfCounterTrend", "CONFIG_CATEGORY_ID"), configCategoryId, 0);
         Criteria timeCri = new Criteria(Column.getColumn("FwPerfCounterTrend", "TIME"), startAndEndTime, 14);
         sql.setCriteria(categoryAttributeCri.and(configCategoryCri.and(timeCri)));
         sql.addSelectColumn(Column.getColumn("FwPerfCounterTrend", "*"));
         sql.addSelectColumn(Column.getColumn("FwPerfCounterCategoryAttributeMapping", "*"));
         sql.addSelectColumn(Column.getColumn("FwPerfCounterAttributes", "*"));
         sql.addSortColumn(new SortColumn("FwPerfCounterTrend", "TIME", true));
         DataObject dataObject = DBHandler.getPersistenceObject().get(sql);
         Iterator trendItr = dataObject.getRows("FwPerfCounterTrend");

         while (trendItr.hasNext()) {
            Row trendRow = (Row)trendItr.next();
            JSONObject timeObject = new JSONObject();
            Double val = Double.parseDouble(df.format((Double)trendRow.get("VALUE")));
            timeObject.put("name", TimeUtil.convertEpochToDate("MMM dd", (Long)trendRow.get("TIME")));
            timeObject.put("y", val);
            Row categoryAttributeRow = dataObject.getRow("FwPerfCounterCategoryAttributeMapping", trendRow);
            Row attributeRow = dataObject.getRow("FwPerfCounterAttributes", categoryAttributeRow);
            String attributeName = (String)attributeRow.get("ATTRIBUTE_NAME");
            if (attributeName.equals("CPU_USAGE")) {
               timeObject.put("category", val + "%");
            } else if (attributeName.equals("MEMORY_USAGE")) {
               timeObject.put("category", GenericHandlerUtil.convertSizeForDisplay(String.valueOf(val * 1024.0 * 1024.0), "0.0"));
            } else {
               timeObject.put("category", val);
            }

            trend.put(timeObject);
         }
      } catch (JSONException | DataAccessException var19) {
         LOGGER.log(Level.WARNING, "Exception occurred in fetchPCTrend", (Throwable)var19);
      }

      return trend;
   }
}
