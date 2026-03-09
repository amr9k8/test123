package com.adventnet.sym.adsm.common.server.popup;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.ArrayList;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class PopupDataModel {
   private Long advancedFilterId;
   private Long popupDataModelId;
   private Integer viewModelId;
   private Integer priority;
   private boolean isDefaultSelected;
   private Integer isSingleOrMultiple;
   private ArrayList menuItemList;
   private String viewModelName;
   private String viewModelImage;
   private String moduleName = "";

   public PopupDataModel() {
      this.advancedFilterId = 1L;
      this.popupDataModelId = 1L;
      this.viewModelId = 1;
      this.viewModelName = null;
      this.priority = 1;
      this.isDefaultSelected = false;
      this.isSingleOrMultiple = 1;
      this.menuItemList = new ArrayList();
      this.viewModelImage = null;
   }

   public void init(Row r, PopupSelection popupSelection) {
      try {
         this.advancedFilterId = (Long)r.get("ADVANCED_FILTER_ID");
         this.popupDataModelId = (Long)r.get("POPUP_DATA_MODEL_ID");
         this.viewModelId = (Integer)r.get("VIEW_MODEL_ID");
         this.viewModelName = (String)r.get("VIEW_MODEL_NAME");
         this.priority = (Integer)r.get("PRIORITY");
         this.isDefaultSelected = (Boolean)r.get("IS_DEFAULT_SELECTED");
         this.isSingleOrMultiple = (Integer)r.get("IS_SINGLE_OR_MULTIPLE");
         this.setMenuList(popupSelection);
         this.moduleName = (String)r.get("MODULE_NAME");
         this.viewModelImage = (String)r.get("VIEW_MODEL_IMAGE");
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   private void setMenuList(PopupSelection popupSelection) {
      try {
         DataObject popupDO = popupSelection.getPopupDO();
         Iterator itr = popupDO.getRows(
            "ADSMPopupMenuMapping", new Criteria(Column.getColumn("ADSMPopupMenuMapping", "POPUP_DATA_MODEL_ID"), this.popupDataModelId, 0)
         );
         this.menuItemList = new ArrayList();

         while (itr.hasNext()) {
            Row r = (Row)itr.next();
            this.menuItemList.add((Integer)r.get("POPUP_MENU_ID"));
         }
      } catch (DataAccessException var5) {
         var5.printStackTrace();
      }
   }

   private JSONObject setRangeNavigationConfig() {
      JSONObject jsonObj = new JSONObject();

      try {
         jsonObj.put("start", 1);
         jsonObj.put("end", 10);
         jsonObj.put("rangeList", new JSONArray("[10,25,50,100]"));
         jsonObj.put("url", "");
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return jsonObj;
   }

   public Object toJSONObject() {
      JSONObject jsonObj = new JSONObject();

      try {
         jsonObj.put("advancedFilterId", this.getAfoId());
         jsonObj.put("popupDataModelId", this.popupDataModelId);
         jsonObj.put("viewModelId", this.viewModelId);
         jsonObj.put("priority", this.priority);
         jsonObj.put("isDefaultSelected", this.isDefaultSelected);
         jsonObj.put("isSingleOrMultiple", this.isSingleOrMultiple);
         jsonObj.put("viewModelName", this.viewModelName);
         JSONArray jsonAFArray = new JSONArray();

         for (Integer menuItem : this.menuItemList) {
            jsonAFArray.put(menuItem);
         }

         jsonObj.put("menuItemList", jsonAFArray);
         jsonObj.put("rangeNavigationConfig", this.setRangeNavigationConfig());
      } catch (JSONException var5) {
         var5.printStackTrace();
      }

      return jsonObj;
   }

   public Long getAfoId() {
      return this.advancedFilterId;
   }

   public Long getPopupDataModelId() {
      return this.popupDataModelId;
   }

   public Integer getViewModelId() {
      return this.viewModelId;
   }

   public Integer getPriority() {
      return this.priority;
   }

   public boolean isDefaultSelected() {
      return this.isDefaultSelected;
   }

   public Integer getIsSingleOrMultiple() {
      return this.isSingleOrMultiple;
   }

   public ArrayList getMenuItemList() {
      return this.menuItemList;
   }

   public String getModuleName() {
      return this.moduleName;
   }

   public String getViewModelName() {
      return this.viewModelName;
   }

   public String getViewModelImage() {
      return this.viewModelImage;
   }
}
