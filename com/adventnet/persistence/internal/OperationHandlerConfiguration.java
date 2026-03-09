package com.adventnet.persistence.internal;

import com.adventnet.persistence.ConfigurationParser;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;

public class OperationHandlerConfiguration {
   private static List<String> skippedTables;
   private static List<String> includedTables;
   private static Properties tableMaxCountForInsert;
   private static Properties tableMaxCountForUpdate;
   private static Properties tableMaxCountForDelete;
   private static Properties tableMaxCount;
   private static Long maxCountForInsert;
   private static Long maxCountForUpdate;
   private static Long maxCountForDelete;
   private static List<String> skippedTablesForInsert;
   private static List<String> skippedTablesForUpdate;
   private static List<String> skippedTablesForDelete;
   private static List<String> includedTablesForInsert;
   private static List<String> includedTablesForUpdate;
   private static List<String> includedTablesForDelete;
   private static boolean isTableSpecificCountConfigured;
   private static ConfigurationParser parser;

   public static void load(ConfigurationParser configurationParser) {
      parser = configurationParser;
      isTableSpecificCountConfigured = false;
      Properties opHandlerProps = parser.getConfigurationProps("OperationHandler");
      if (opHandlerProps != null) {
         isTableSpecificCountConfigured = opHandlerProps.getProperty("max-rows-per-operation") == null
            && opHandlerProps.getProperty("max-rows-per-table") == null;
         if (!isTableSpecificCountConfigured && opHandlerProps.size() > 2) {
            isTableSpecificCountConfigured = true;
         }
      }

      if (isTableSpecificCountConfigured) {
         initVariables();
         loadGlobalConfigurations();
         loadTableSpecificConfigurations();
         loadSkippedAndIncludedTables();
      }
   }

   public static boolean isTableSpecificCountConfigured() {
      return isTableSpecificCountConfigured;
   }

   private static void initVariables() {
      tableMaxCountForInsert = new Properties();
      tableMaxCountForUpdate = new Properties();
      tableMaxCountForDelete = new Properties();
      tableMaxCount = new Properties();
      maxCountForInsert = -1L;
      maxCountForUpdate = -1L;
      maxCountForDelete = -1L;
      skippedTables = new ArrayList<>();
      skippedTablesForInsert = new ArrayList<>();
      skippedTablesForUpdate = new ArrayList<>();
      skippedTablesForDelete = new ArrayList<>();
      includedTables = new ArrayList<>();
      includedTablesForInsert = new ArrayList<>();
      includedTablesForUpdate = new ArrayList<>();
      includedTablesForDelete = new ArrayList<>();
   }

   private static void loadGlobalConfigurations() {
      Properties props = parser.getConfigurationProps("OperationHandler");
      if (props.getProperty("operation.insert") != null) {
         maxCountForInsert = Long.valueOf(props.getProperty("operation.insert"));
      }

      if (props.getProperty("operation.update") != null) {
         maxCountForUpdate = Long.valueOf(props.getProperty("operation.update"));
      }

      if (props.getProperty("operation.delete") != null) {
         maxCountForDelete = Long.valueOf(props.getProperty("operation.delete"));
      }
   }

   private static void loadTableSpecificConfigurations() {
      Properties props = parser.getConfigurationProps("OperationHandler");

      for (Object key : props.keySet()) {
         String operationKey = (String)key;
         if (operationKey.matches("operation\\.insert\\..*")) {
            String tabName = operationKey.substring("operation.insert.".length(), operationKey.length());
            tableMaxCountForInsert.put(tabName, props.get(operationKey));
         } else if (operationKey.matches("operation\\.update\\..*")) {
            String tabName = operationKey.substring("operation.update.".length(), operationKey.length());
            tableMaxCountForUpdate.put(tabName, props.get(operationKey));
         } else if (operationKey.matches("operation\\.delete\\..*")) {
            String tabName = operationKey.substring("operation.delete.".length(), operationKey.length());
            tableMaxCountForDelete.put(tabName, props.get(operationKey));
         } else if (operationKey.matches("operation\\..*")
            && !operationKey.equals("operation.insert")
            && !operationKey.equals("operation.update")
            && !operationKey.equals("operation.delete")
            && !operationKey.contains("operation.skippedTables")
            && !operationKey.contains("operation.includedTables")) {
            String tableName = operationKey.substring("operation.".length(), operationKey.length());
            tableMaxCount.put(tableName, props.get(operationKey));
         }
      }
   }

   private static void loadSkippedAndIncludedTables() {
      Properties props = parser.getConfigurationProps("OperationHandler");
      String insertSkippedTables = props.getProperty("operation.skippedTables.insert");
      if (insertSkippedTables != null) {
         String[] insertSkippedTableArr = insertSkippedTables.split(",");
         skippedTablesForInsert.addAll(Arrays.asList(insertSkippedTableArr));
      }

      String updateSkippedTables = props.getProperty("operation.skippedTables.update");
      if (updateSkippedTables != null) {
         String[] updateSkippedTableArr = updateSkippedTables.split(",");
         skippedTablesForUpdate.addAll(Arrays.asList(updateSkippedTableArr));
      }

      String deleteSkippedTables = props.getProperty("operation.skippedTables.delete");
      if (deleteSkippedTables != null) {
         String[] deleteSkippedTableArr = deleteSkippedTables.split(",");
         skippedTablesForDelete.addAll(Arrays.asList(deleteSkippedTableArr));
      }

      String globalSkippedTableString = props.getProperty("operation.skippedTables");
      if (globalSkippedTableString != null) {
         String[] skippedTableArr = globalSkippedTableString.split(",");
         skippedTables.addAll(Arrays.asList(skippedTableArr));
      }

      String insertIncludedTables = props.getProperty("operation.includedTables.insert");
      if (insertIncludedTables != null) {
         String[] insertIncludedTableArr = insertIncludedTables.split(",");
         includedTablesForInsert.addAll(Arrays.asList(insertIncludedTableArr));
      }

      String updateIncludedTables = props.getProperty("operation.includedTables.update");
      if (updateIncludedTables != null) {
         String[] updateIncludedTableArr = updateIncludedTables.split(",");
         includedTablesForUpdate.addAll(Arrays.asList(updateIncludedTableArr));
      }

      String deleteIncludedTables = props.getProperty("operation.includedTables.delete");
      if (deleteIncludedTables != null) {
         String[] deleteIncludedTableArr = deleteIncludedTables.split(",");
         includedTablesForDelete.addAll(Arrays.asList(deleteIncludedTableArr));
      }

      String globalIncludedTableString = props.getProperty("operation.includedTables");
      if (globalIncludedTableString != null) {
         String[] includedTableArr = globalIncludedTableString.split(",");
         includedTables.addAll(Arrays.asList(includedTableArr));
      }
   }

   private static void validate() {
      if (!isTableSpecificCountConfigured) {
         throw new UnsupportedOperationException("Please check the configuration.");
      }
   }

   public static boolean isTableSkipped(String operation, String tableName) {
      validate();
      return skippedTables.contains(tableName)
         || operation.equals("insert") && skippedTablesForInsert.contains(tableName)
         || operation.equals("update") && skippedTablesForUpdate.contains(tableName)
         || operation.equals("delete") && skippedTablesForDelete.contains(tableName);
   }

   public static boolean isTableIncluded(String operation, String tableName) {
      validate();
      return includedTables.contains(tableName)
         || operation.equals("insert") && includedTablesForInsert.contains(tableName)
         || operation.equals("update") && includedTablesForUpdate.contains(tableName)
         || operation.equals("delete") && includedTablesForDelete.contains(tableName);
   }

   public static boolean isTablesIncludedExplicitly() {
      return !includedTables.isEmpty() || !includedTablesForInsert.isEmpty() || !includedTablesForUpdate.isEmpty() || !includedTablesForDelete.isEmpty();
   }

   public static Long getRowCount(String operation, String tableName) {
      validate();
      if (operation.equals("insert")) {
         if (tableMaxCountForInsert.containsKey(tableName)) {
            return Long.valueOf(tableMaxCountForInsert.getProperty(tableName));
         }

         if (tableMaxCount.containsKey(tableName)) {
            return Long.valueOf(tableMaxCount.getProperty(tableName));
         }

         if (maxCountForInsert != null) {
            return maxCountForInsert;
         }
      }

      if (operation.equals("update")) {
         if (tableMaxCountForUpdate.containsKey(tableName)) {
            return Long.valueOf(tableMaxCountForUpdate.getProperty(tableName));
         }

         if (tableMaxCount.containsKey(tableName)) {
            return Long.valueOf(tableMaxCount.getProperty(tableName));
         }

         if (maxCountForUpdate != null) {
            return maxCountForUpdate;
         }
      }

      if (operation.equals("delete")) {
         if (tableMaxCountForDelete.containsKey(tableName)) {
            return Long.valueOf(tableMaxCountForDelete.getProperty(tableName));
         }

         if (tableMaxCount.containsKey(tableName)) {
            return Long.valueOf(tableMaxCount.getProperty(tableName));
         }

         if (maxCountForDelete != null) {
            return maxCountForDelete;
         }
      }

      return -1L;
   }
}
