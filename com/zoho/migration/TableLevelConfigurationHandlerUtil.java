package com.zoho.migration;

import com.adventnet.persistence.ActionInfo;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.WritableDataObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Logger;

public class TableLevelConfigurationHandlerUtil {
   private static Map<String, String> tableLevelConfigurationHandlerMap;
   private static Map<String, TableLevelConfigurationHandler> tableLevelConfigurationHandlerInstanceMap;
   private static final Logger OUT = Logger.getLogger(TableLevelConfigurationHandlerUtil.class.getName());

   public static void setTableLevelConfigurationHandlerMap(Map<String, String> tableLevelConfigurationHandlerMap) {
      TableLevelConfigurationHandlerUtil.tableLevelConfigurationHandlerMap = tableLevelConfigurationHandlerMap;
      tableLevelConfigurationHandlerInstanceMap = new HashMap<>();
   }

   public static void invokeHandlers(DataObject doWithOperations) throws Exception {
      if (tableLevelConfigurationHandlerMap != null) {
         invokeHandlersFor(1, doWithOperations);
         invokeHandlersFor(2, doWithOperations);
         invokeHandlersFor(3, doWithOperations);
      }
   }

   private static void invokeHandlersFor(Integer operation, DataObject doWithOperations) throws Exception {
      Map operInfo = null;
      switch (operation) {
         case 1:
            operInfo = ((WritableDataObject)doWithOperations).getActionsFor("insert");
            break;
         case 2:
            operInfo = ((WritableDataObject)doWithOperations).getActionsFor("update");
            break;
         case 3:
            operInfo = ((WritableDataObject)doWithOperations).getActionsFor("delete");
      }

      if (operInfo != null) {
         Map clonedOperInfo = (Map)((HashMap)operInfo).clone();

         for (Object tableNameObj : clonedOperInfo.keySet()) {
            String tableName = tableNameObj.toString();
            TableLevelConfigurationHandler handler = getHandlerForTable(tableName);
            if (handler == null) {
               OUT.fine("No TableLevelConfigurationHandler is configured for " + tableName);
            } else {
               for (ActionInfo info : (List)((ArrayList)clonedOperInfo.get(tableName)).clone()) {
                  switch (operation) {
                     case 1:
                        handler.handleForInsert(info.getValue(), doWithOperations);
                        break;
                     case 2:
                        handler.handleForUpdate(info.getValue(), doWithOperations);
                        break;
                     case 3:
                        handler.handleForDelete(info.getValue(), doWithOperations);
                  }
               }
            }
         }
      }
   }

   private static TableLevelConfigurationHandler getHandlerForTable(String tableName) throws Exception {
      if (tableLevelConfigurationHandlerInstanceMap.containsKey(tableName)) {
         return tableLevelConfigurationHandlerInstanceMap.get(tableName);
      } else {
         String handlerClassName = tableLevelConfigurationHandlerMap.containsKey(tableName) ? tableLevelConfigurationHandlerMap.get(tableName) : null;
         if (handlerClassName != null) {
            TableLevelConfigurationHandler instance = (TableLevelConfigurationHandler)Thread.currentThread()
               .getContextClassLoader()
               .loadClass(handlerClassName)
               .newInstance();
            tableLevelConfigurationHandlerInstanceMap.put(tableName, instance);
            return instance;
         } else {
            return null;
         }
      }
   }
}
