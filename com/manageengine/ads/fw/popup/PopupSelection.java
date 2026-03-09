package com.manageengine.ads.fw.popup;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class PopupSelection {
   private Long popupId = 1L;
   private Long popupTypeId = 1L;
   private Long popupScriptConfigId = 1L;
   private DataObject popupDO;
   private ArrayList popupTabs;
   private String buttonName = null;
   private boolean needsSummmary;
   private HashMap popupHeaderMenuItems;
   private ArrayList popupHeaderMenuDataModelList;

   public PopupSelection() {
      this.popupDO = null;
      this.popupTabs = new ArrayList();
      this.needsSummmary = false;
      this.popupHeaderMenuItems = new HashMap();
      this.popupHeaderMenuDataModelList = new ArrayList();
   }

   public void init(Long popupId) {
      try {
         this.popupId = popupId;
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSObjectPopup"));
         query.addSelectColumn(new Column(null, "*"));
         query.addJoin(new Join("ADSObjectPopup", "ADSPopupHeaderMenuMapping", new String[]{"POPUP_TYPE_ID"}, new String[]{"POPUP_TYPE_ID"}, 1));
         query.addJoin(
            new Join(
               "ADSPopupHeaderMenuMapping",
               "ADSPopupHeaderMenuToDataModel",
               new String[]{"POPUP_MENU_DATA_MODEL_ID"},
               new String[]{"POPUP_MENU_DATA_MODEL_ID"},
               1
            )
         );
         query.addJoin(new Join("ADSObjectPopup", "ADSPopupTabMappping", new String[]{"POPUP_TYPE_ID"}, new String[]{"POPUP_TYPE_ID"}, 1));
         query.addSortColumn(new SortColumn(Column.getColumn("ADSPopupTabMappping", "PRIORITY"), true));
         query.addJoin(new Join("ADSObjectPopup", "ADSPopupSelection", new String[]{"POPUP_TYPE_ID"}, new String[]{"POPUP_TYPE_ID"}, 1));
         query.addJoin(new Join("ADSPopupTabMappping", "ADSPopupAdvancedFilter", new String[]{"POPUP_TAB_ID"}, new String[]{"POPUP_TAB_ID"}, 1));
         query.addSortColumn(new SortColumn(Column.getColumn("ADSPopupAdvancedFilter", "PRIORITY"), true));
         query.addJoin(new Join("ADSPopupAdvancedFilter", "ADSFilterToViewModel", new String[]{"ADVANCED_FILTER_ID"}, new String[]{"ADVANCED_FILTER_ID"}, 1));
         query.addSortColumn(new SortColumn(Column.getColumn("ADSFilterToViewModel", "PRIORITY"), true));
         query.addJoin(new Join("ADSFilterToViewModel", "ADSPopupMenuMapping", new String[]{"POPUP_DATA_MODEL_ID"}, new String[]{"POPUP_DATA_MODEL_ID"}, 1));
         Criteria criteria = new Criteria(Column.getColumn("ADSObjectPopup", "POPUP_ID"), this.popupId, 0);
         query.setCriteria(criteria);
         this.popupDO = DataAccess.get(query);
         this.setPopupSelection();
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   private void setPopupButtonName(String buttonName) {
      this.buttonName = buttonName;
   }

   private void setPopupSelection() {
      try {
         Row r = this.popupDO.getRow("ADSObjectPopup");
         this.setPopupTypeId((Long)r.get("POPUP_TYPE_ID"));
         this.setPopupScriptConfigId((Long)r.get("POPUP_SCRIPT_CONFIG_ID"));
         r = this.popupDO.getRow("ADSPopupSelection");
         this.setPopupButtonName((String)r.get("BUTTON_NAME"));
         this.needsSummmary = (Boolean)r.get("NEEDS_SUMMARY");
         this.setPopupTabs();
         this.setPopupHeaderMenuItems();
      } catch (DataAccessException var2) {
         var2.printStackTrace();
      }
   }

   private void setPopupTabs() {
      try {
         Iterator itr = this.popupDO.getRows("ADSPopupTabMappping");

         while (itr.hasNext()) {
            Row r = (Row)itr.next();
            PopupTabObject popupTabObj = new PopupTabObject();
            this.popupTabs.add(popupTabObj);
            popupTabObj.init(r, this);
         }
      } catch (DataAccessException var4) {
         var4.printStackTrace();
      }
   }

   public PopupTabObject getPopupTab(Long tabId) {
      PopupTabObject popupTab = null;

      for (PopupTabObject tab : this.popupTabs) {
         if (popupTab.getTabId().intValue() == tabId.intValue()) {
            popupTab = tab;
            break;
         }
      }

      return popupTab;
   }

   public AdvancedFilterObject getAFO(Long afoId) {
      AdvancedFilterObject afO = null;

      for (PopupTabObject tab : this.popupTabs) {
         for (AdvancedFilterObject afo : tab.getAfoList()) {
            if (afo.getAfoId().intValue() == afoId.intValue()) {
               afO = afo;
               break;
            }
         }
      }

      return afO;
   }

   public PopupDataModel getPDM(Long pdmId) {
      PopupDataModel pdmObject = null;

      for (PopupTabObject tab : this.popupTabs) {
         for (AdvancedFilterObject afo : tab.getAfoList()) {
            for (PopupDataModel pdm : afo.getPopupDataModelList()) {
               if (pdm.getPopupDataModelId().intValue() == pdmId.intValue()) {
                  return pdm;
               }
            }
         }
      }

      return pdmObject;
   }

   public JSONObject toJSONObject() {
      JSONObject jsonObj = new JSONObject();

      try {
         jsonObj.put("popupId", this.popupId);
         jsonObj.put("popupTypeId", this.popupTypeId);
         jsonObj.put("popupScriptConfigId", this.popupScriptConfigId);
         jsonObj.put("buttonName", this.buttonName);
         jsonObj.put("needsSummmary", this.needsSummmary);
         jsonObj.put("popupHeaderMenuItems", new JSONObject(this.popupHeaderMenuItems));
         jsonObj.put("popupHeaderMenuDataModelList", new JSONArray(this.popupHeaderMenuDataModelList));
         JSONArray popObjArray = new JSONArray();

         for (PopupTabObject popupTabObj : this.popupTabs) {
            popObjArray.put(popupTabObj.toJSONObject());
         }

         jsonObj.put("popupTabs", popObjArray);
      } catch (JSONException var5) {
         var5.printStackTrace();
      }

      return jsonObj;
   }

   private void setPopupScriptConfigId(Long long1) {
      this.popupScriptConfigId = long1;
   }

   private void setPopupTypeId(Long long1) {
      this.popupTypeId = long1;
   }

   private void setPopupHeaderMenuItems() {
      try {
         Iterator itr = this.popupDO.getRows("ADSPopupHeaderMenuMapping");

         while (itr.hasNext()) {
            JSONObject json = new JSONObject();
            Row r = (Row)itr.next();
            Integer menuId = (Integer)r.get("POPUP_MENU_ID");
            json.put("menuId", menuId);
            Long menuDataModelId = (Long)r.get("POPUP_MENU_DATA_MODEL_ID");
            Criteria crit = new Criteria(Column.getColumn("ADSPopupHeaderMenuToDataModel", "POPUP_MENU_DATA_MODEL_ID"), menuDataModelId, 0);
            Iterator iterator = this.popupDO.getRows("ADSPopupHeaderMenuToDataModel", crit);

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               json.put("headerMenuDataModelId", menuDataModelId);
               this.popupHeaderMenuDataModelList.add(menuDataModelId);
               json.put("viewModelId", (Integer)row.get("VIEW_MODEL_ID"));
               json.put("objectTypeId", (Integer)row.get("OBJECT_TYPE_ID"));
               this.popupHeaderMenuItems.put(menuDataModelId, json);
            }
         }
      } catch (Exception var9) {
         var9.printStackTrace();
      }
   }

   public DataObject getPopupDO() {
      return this.popupDO;
   }

   public ArrayList getPopupTabs() {
      return this.popupTabs;
   }

   public boolean isNeedSummary() {
      return this.needsSummmary;
   }

   public HashMap getPopupHeaderMenuItems() {
      return this.popupHeaderMenuItems;
   }

   public ArrayList getPopupHeaderMenuDataModelList() {
      return this.popupHeaderMenuDataModelList;
   }
}
