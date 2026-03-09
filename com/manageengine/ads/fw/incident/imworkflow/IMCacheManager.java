package com.manageengine.ads.fw.incident.imworkflow;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.domain.ADSDomainHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class IMCacheManager {
   private static IMCacheManager instance;
   private static String osname = System.getProperty("os.name");
   static boolean isWindows = osname.toLowerCase().startsWith("windows");
   private HashMap<Long, JSONObject> categoryList = new LinkedHashMap<>();
   private HashMap<Long, JSONObject> blockList = new LinkedHashMap<>();
   private Hashtable<Long, JSONArray> categoryVsBlockList = new Hashtable<>();
   private Hashtable<String, ArrayList<String>> objTypeVsExcludeList = new Hashtable<>();
   protected static final Logger LOGGER = Logger.getLogger("ADSLogger");

   public static IMCacheManager getInstance() {
      if (instance == null) {
         synchronized (IMCacheManager.class) {
            if (instance == null) {
               IMCacheManager newInstance = new IMCacheManager();
               newInstance.initializeCacheData();
               newInstance.initializeExcludeList();
               instance = newInstance;
            }
         }
      }

      return instance;
   }

   public void reInitializeCache() {
      instance = null;
   }

   private void initializeCacheData() {
      try {
         LOGGER.log(Level.INFO, "Init WF cache...");
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMBlockCategory"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         query.addSortColumn(new SortColumn(Column.getColumn("ADSIMBlockCategory", "PRIORITY"), true));
         SortColumn blockSortColumn = new SortColumn(Column.getColumn("ADSIMBlock", "PRIORITY"), true);
         query.addJoin(
            new Join(Table.getTable("ADSIMBlockCategory"), Table.getTable("ADSIMBlock"), new String[]{"BLOCK_CATEG_ID"}, new String[]{"BLOCK_CATEG_ID"}, 2)
         );
         query.setCriteria(new Criteria(Column.getColumn("ADSIMBlock", "PRODUCT_ID"), CommonUtil.getProductId(), 0));
         DataObject blockCategoryDO = CommonUtil.getPersistence().get(query);
         blockCategoryDO.sortRows("ADSIMBlock", new SortColumn[]{blockSortColumn});
         if (!blockCategoryDO.isEmpty()) {
            Iterator it = blockCategoryDO.getRows("ADSIMBlockCategory");

            while (it.hasNext()) {
               Row blockCategoryRow = (Row)it.next();
               if (blockCategoryRow != null) {
                  Long blockCategoryId = (Long)blockCategoryRow.get("BLOCK_CATEG_ID");
                  JSONObject blockCategoryObj = new JSONObject();
                  blockCategoryObj.put("NAME", (String)blockCategoryRow.get("BLOCK_CATEG_NAME"));
                  blockCategoryObj.put("ID", blockCategoryId);
                  blockCategoryObj.put("PRIORITY", (Integer)blockCategoryRow.get("PRIORITY"));
                  if ((Boolean)blockCategoryRow.get("IS_INTEGRATION_REQUIRED")) {
                     blockCategoryObj.put("IS_INTEGRATION_REQUIRED", true);
                     blockCategoryObj.put("INTEGRATION_DETAILS", IMUtil.imWFInterface.getIntegrationDetails((Long)blockCategoryRow.get("BLOCK_CATEG_ID")));
                     blockCategoryObj.put("IS_NEW_CATEG", !(Boolean)blockCategoryObj.getJSONObject("INTEGRATION_DETAILS").get("IS_INTEGRATED"));
                  }

                  JSONArray blockArr = new JSONArray();
                  Iterator blockIt = blockCategoryDO.getRows("ADSIMBlock", new Criteria(Column.getColumn("ADSIMBlock", "BLOCK_CATEG_ID"), blockCategoryId, 0));

                  while (blockIt.hasNext()) {
                     Row blockRow = (Row)blockIt.next();
                     if (isWindows || !(Boolean)blockRow.get("IS_WINDOWS")) {
                        JSONObject blockObj = new JSONObject();
                        blockObj.put("ID", (Long)blockRow.get("BLOCK_ID"));
                        String blockName = (String)blockRow.get("BLOCK_NAME");
                        blockObj.put("NAME", blockName);
                        blockObj.put("TYPE", (Long)blockRow.get("BLOCK_TYPE_ID"));
                        blockObj.put("IMG_CLASS", (String)blockRow.get("BLOCK_IMG"));
                        blockObj.put("BLOCK_HANDLER_CLASS", (String)blockRow.get("BLOCK_HANDLER_CLASS"));
                        blockObj.put("PRIORITY", (Integer)blockRow.get("PRIORITY"));
                        blockObj.put("IS_DECISION", (Boolean)blockRow.get("IS_DECISION"));
                        blockObj.put("inputDetails", IMUtil.getBlockTypeInputs((Long)blockRow.get("BLOCK_TYPE_ID"), true, null));
                        if ((Boolean)blockCategoryRow.get("IS_INTEGRATION_REQUIRED")
                           && !blockCategoryObj.getJSONObject("INTEGRATION_DETAILS").getBoolean("IS_INTEGRATED")) {
                           blockObj.put("IS_DISABLED", true);
                        } else {
                           blockObj.put("IS_DISABLED", false);
                        }

                        if (blockName.equals("ads.incident_workflow.webhook")) {
                           blockObj.put("IS_WEBHOOK", true);
                           JSONObject webhookDetails = new JSONObject();
                           webhookDetails.put("ID", -1L);
                           webhookDetails.put("NAME", "");
                           webhookDetails.put("DESCRIPTION", "");
                           webhookDetails.put("URL", "");
                           webhookDetails.put("METHOD", "GET");
                           webhookDetails.put("MESSAGE_TYPE", 0);
                           webhookDetails.put("MESSAGE_BODY", "");
                           webhookDetails.put("PARAMS", new JSONArray());
                           webhookDetails.put("HEADERS", new JSONArray());
                           blockObj.put("WEBHOOK_DETAILS", webhookDetails);
                        } else {
                           blockObj.put("IS_WEBHOOK", false);
                           blockObj.put("WEBHOOK_DETAILS", new JSONObject());
                        }

                        blockArr.put(blockObj);
                        this.blockList.put((Long)blockRow.get("BLOCK_ID"), blockObj);
                     }
                  }

                  if (blockArr.length() > 0) {
                     this.categoryVsBlockList.put(blockCategoryId, blockArr);
                     this.categoryList.put(blockCategoryId, blockCategoryObj);
                  }
               }
            }
         }
      } catch (Exception var14) {
         LOGGER.log(Level.INFO, "", (Throwable)var14);
      }
   }

   private void initializeExcludeList() {
      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSIMExcludeObjectList"));
         query.addSelectColumn(Column.getColumn(null, "*"));
         DataObject dataObj = CommonUtil.getPersistence().get(query);
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows("ADSIMExcludeObjectList");
            JSONArray domainDetails = ADSDomainHandler.getDomainDetails();
            ArrayList<String> objTypeList = new ArrayList<>();

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String objType = (String)row.get("OBJ_TYPE");
               String objName = (String)row.get("OBJ_NAME");
               ArrayList<String> list = new ArrayList<>();
               if (!objName.equals("DOMAIN-DC") && !objName.equals("DOMAIN-USER")) {
                  list.add(objName);
               } else {
                  for (int i = 0; i < domainDetails.length(); i++) {
                     JSONObject domain = (JSONObject)domainDetails.get(i);
                     if (objName.equals("DOMAIN-DC") && domain.has("DC_LIST")) {
                        list.addAll((ArrayList)domain.get("DC_LIST"));
                     } else if (objName.equals("DOMAIN-USER") && domain.has("USER_NAME")) {
                        list.add(domain.optString("USER_NAME", null));
                     }
                  }
               }

               if (this.objTypeVsExcludeList.get(objType) != null) {
                  ArrayList<String> tempList = this.objTypeVsExcludeList.get(objType);
                  list.addAll(tempList);
               } else {
                  objTypeList.add(objType);
               }

               this.objTypeVsExcludeList.put(objType, list);
            }

            for (int ix = 0; ix < objTypeList.size(); ix++) {
               ArrayList<String> tempList = this.objTypeVsExcludeList.get(objTypeList.get(ix));

               for (int j = 0; j < tempList.size(); j++) {
                  tempList.set(j, tempList.get(j).toLowerCase());
               }
            }
         }
      } catch (Exception var12) {
         LOGGER.log(Level.INFO, "", (Throwable)var12);
      }
   }

   public HashMap<Long, JSONObject> getBlockCategoryList() {
      return this.categoryList;
   }

   public JSONObject getBlockCategory(Long blockCategoryId) {
      return this.categoryList.get(blockCategoryId);
   }

   public JSONObject getBlock(Long blockId) {
      return this.blockList.get(blockId);
   }

   public JSONArray getBlocksForCategory(Long blockCategoryId) {
      return this.categoryVsBlockList.get(blockCategoryId);
   }

   public boolean presentInExcludeList(String objType, String objName) {
      ArrayList<String> excludeList = this.objTypeVsExcludeList.get(objType);
      return excludeList.contains(objName.toLowerCase());
   }

   public Long getBlockCategoryId(String blockCategory) {
      for (Entry<Long, JSONObject> entry : this.categoryList.entrySet()) {
         if (entry.getValue().getString("NAME").equalsIgnoreCase(blockCategory)) {
            return entry.getKey();
         }
      }

      return -1L;
   }

   public void updateBlockValue(Long blockId, String key, Object value) {
      JSONObject block = this.blockList.get(blockId);
      block.put(key, value);
      this.blockList.put(blockId, block);
   }

   public void updateCategoryIntegration(Long blockCategoryId, boolean isIntegrated) {
      JSONObject category = this.categoryList.get(blockCategoryId);
      if (category.has("INTEGRATION_DETAILS")) {
         JSONObject integrationDetails = (JSONObject)category.get("INTEGRATION_DETAILS");
         integrationDetails.put("IS_INTEGRATED", isIntegrated);
         category.put("INTEGRATION_DETAILS", integrationDetails);
         category.put("IS_NEW_CATEG", !isIntegrated);
         this.categoryList.put(blockCategoryId, category);
         JSONArray blocks = this.getBlocksForCategory(blockCategoryId);

         for (int i = 0; i < blocks.length(); i++) {
            JSONObject blockJson = new JSONObject(blocks.getJSONObject(i).toString());
            this.updateBlockValue(blockJson.getLong("ID"), "IS_DISABLED", !isIntegrated);
         }

         IMUtil.imWFInterface.updateIntegrationDetails(blockCategoryId, isIntegrated);
      }
   }
}
