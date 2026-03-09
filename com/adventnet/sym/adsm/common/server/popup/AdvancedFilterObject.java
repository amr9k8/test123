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

public class AdvancedFilterObject {
   private Long advancedFilterId = 0L;
   private Integer objectTypeId = 1;
   private String advancedFilterName = "";
   private Integer priority = 1;
   private boolean isDefaultSelected = false;
   private String advancedFilterDesc = "";
   private ArrayList popupDataModelList;
   private String filterButtonName = null;

   public AdvancedFilterObject() {
      this.popupDataModelList = new ArrayList();
   }

   public void init(Row r, PopupSelection popupSelection) {
      this.advancedFilterId = (Long)r.get("ADVANCED_FILTER_ID");
      this.advancedFilterName = (String)r.get("ADVANCED_FILTER_NAME");
      this.priority = (Integer)r.get("PRIORITY");
      this.isDefaultSelected = (Boolean)r.get("IS_DEFAULT_SELECTED");
      this.objectTypeId = (Integer)r.get("OBJECT_TYPE_ID");
      this.filterButtonName = (String)r.get("FILTER_BUTTON_NAME");
      this.setPopupDataModelList(popupSelection);
   }

   private void setPopupDataModelList(PopupSelection popupSelection) {
      try {
         DataObject popupDO = popupSelection.getPopupDO();
         Iterator itr = popupDO.getRows(
            "ADSMFilterToViewModel", new Criteria(Column.getColumn("ADSMFilterToViewModel", "ADVANCED_FILTER_ID"), this.advancedFilterId, 0)
         );
         this.popupDataModelList = new ArrayList();

         while (itr.hasNext()) {
            Row r = (Row)itr.next();
            PopupDataModel pdm = new PopupDataModel();
            pdm.init(r, popupSelection);
            this.popupDataModelList.add(pdm);
         }
      } catch (DataAccessException var6) {
         var6.printStackTrace();
      }
   }

   public PopupDataModel getPDM(Long pdmId) {
      PopupDataModel pdmObject = null;

      for (PopupDataModel pdm : this.popupDataModelList) {
         if (pdm.getPopupDataModelId().intValue() == pdmId.intValue()) {
            pdmObject = pdm;
            break;
         }
      }

      return pdmObject;
   }

   public Object toJSONObject() {
      JSONObject jsonObj = new JSONObject();

      try {
         jsonObj.put("objectTypeId", this.objectTypeId);
         jsonObj.put("isDefaultSelected", this.isDefaultSelected);
         jsonObj.put("advancedFilterId", this.advancedFilterId);
         jsonObj.put("filterButtonName", this.filterButtonName);
         JSONArray jsonAFArray = new JSONArray();

         for (PopupDataModel popupDataModel : this.popupDataModelList) {
            jsonAFArray.put(popupDataModel.toJSONObject());
         }

         jsonObj.put("popupDataModelList", jsonAFArray);
      } catch (JSONException var5) {
         var5.printStackTrace();
      }

      return jsonObj;
   }

   public String getAfoName() {
      return this.advancedFilterName;
   }

   public Long getAfoId() {
      return this.advancedFilterId;
   }

   public Integer getObjectTypeId() {
      return this.objectTypeId;
   }

   public Integer getPriority() {
      return this.priority;
   }

   public boolean getIsDefaultSelected() {
      return this.isDefaultSelected;
   }

   public String getAfoDesc() {
      return this.advancedFilterDesc;
   }

   public ArrayList getPopupDataModelList() {
      return this.popupDataModelList;
   }
}
