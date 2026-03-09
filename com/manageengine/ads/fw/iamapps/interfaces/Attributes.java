package com.manageengine.ads.fw.iamapps.interfaces;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.iamapps.IAMConstants;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.JSONUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public abstract class Attributes implements AttributesInterface {
   protected String tableName = null;
   protected Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public JSONObject getAttributeDetails(String attribName, String objectType) {
      try {
         Criteria attribMatchCrit = new Criteria(Column.getColumn(this.tableName, "ATTRIB_NAME"), attribName, 0);
         attribMatchCrit = attribMatchCrit.and(new Criteria(Column.getColumn(this.tableName, "OBJECT_TYPE"), objectType, 0));
         DataObject dataObj = CommonUtil.getCachedPersistence().get(this.tableName, attribMatchCrit);
         return JSONUtil.getTableFirstRowAsJSON(dataObj, this.tableName);
      } catch (Exception var5) {
         this.logger.log(Level.INFO, "", (Throwable)var5);
         return null;
      }
   }

   @Override
   public JSONObject getAttributeDetails(Long attribId) {
      try {
         Criteria attribIDMatchCrit = new Criteria(Column.getColumn(this.tableName, "ATTRIB_ID"), attribId, 0);
         DataObject dataObj = CommonUtil.getCachedPersistence().get(this.tableName, attribIDMatchCrit);
         return JSONUtil.getTableFirstRowAsJSON(dataObj, this.tableName);
      } catch (Exception var4) {
         this.logger.log(Level.INFO, "", (Throwable)var4);
         return null;
      }
   }

   @Override
   public JSONObject getAttributeDetails(Long[] attribIds) {
      try {
         Criteria attribMatchCrit = new Criteria(Column.getColumn(this.tableName, "ATTRIB_ID"), attribIds, 8);
         DataObject dataObj = CommonUtil.getCachedPersistence().get(this.tableName, attribMatchCrit);
         return JSONUtil.getTableDataAsJSON(dataObj, this.tableName, "ATTRIB_ID");
      } catch (Exception var5) {
         this.logger.log(Level.INFO, "", (Throwable)var5);
         return null;
      }
   }

   @Override
   public JSONArray getAttributes() {
      try {
         DataObject dataObj = CommonUtil.getCachedPersistence().get(this.tableName, (Criteria)null);
         return JSONUtil.getTableDataAsJSON(dataObj, this.tableName);
      } catch (Exception var3) {
         this.logger.log(Level.INFO, "", (Throwable)var3);
         return null;
      }
   }

   @Override
   public JSONArray getAttributes(String objectType) {
      try {
         Criteria attribMatchCrit = new Criteria(Column.getColumn(this.tableName, "OBJECT_TYPE"), objectType, 0);
         DataObject dataObj = CommonUtil.getCachedPersistence().get(this.tableName, attribMatchCrit);
         return JSONUtil.getTableDataAsJSON(dataObj, this.tableName);
      } catch (Exception var5) {
         this.logger.log(Level.INFO, "", (Throwable)var5);
         return null;
      }
   }

   @Override
   public JSONArray getCustomAttributes() {
      try {
         Criteria customAttMatchCrit = new Criteria(Column.getColumn(this.tableName, "IS_CUSTOM"), true, 0);
         DataObject dataObj = CommonUtil.getCachedPersistence().get(this.tableName, customAttMatchCrit);
         return JSONUtil.getTableDataAsJSON(dataObj, this.tableName);
      } catch (Exception var4) {
         this.logger.log(Level.INFO, "", (Throwable)var4);
         return null;
      }
   }

   @Override
   public JSONArray getCustomAttributes(String objectType) {
      try {
         Criteria customAttMatchCrit = new Criteria(Column.getColumn(this.tableName, "OBJECT_TYPE"), objectType, 0);
         customAttMatchCrit.and(new Criteria(Column.getColumn(this.tableName, "IS_CUSTOM"), true, 0));
         DataObject dataObj = CommonUtil.getCachedPersistence().get(this.tableName, customAttMatchCrit);
         return JSONUtil.getTableDataAsJSON(dataObj, this.tableName);
      } catch (Exception var5) {
         this.logger.log(Level.INFO, "", (Throwable)var5);
         return null;
      }
   }

   @Override
   public Long addCustomAttribute(JSONObject attribProp) {
      try {
         if (attribProp != null) {
            attribProp.put("IS_CUSTOM", "true");
            if (!CommonUtil.isRowExist(this.tableName, IAMConstants.ATTRIB_PRIMARY_COLUMNS, attribProp)) {
               return (Long)CommonUtil.addJSONToTable(this.tableName, "ATTRIB_ID", attribProp);
            }
         }
      } catch (Exception var3) {
         this.logger.log(Level.INFO, "", (Throwable)var3);
      }

      return null;
   }

   @Override
   public void deleteCustomAttribute(Long attribId) throws Exception {
      if (attribId != null) {
         Criteria deleteAttrIdCrit = new Criteria(Column.getColumn(this.tableName, "ATTRIB_ID"), attribId, 0);
         deleteAttrIdCrit = deleteAttrIdCrit.and(new Criteria(Column.getColumn(this.tableName, "IS_CUSTOM"), true, 0));
         CommonUtil.getPersistence().delete(deleteAttrIdCrit);
      }
   }

   @Override
   public void updateCustomAttribute(JSONObject attribDetJSON) throws Exception {
      if (attribDetJSON != null) {
         if (attribDetJSON.has("IS_CUSTOM")) {
            attribDetJSON.remove("IS_CUSTOM");
         }

         Criteria updateAttrIdCrit = new Criteria(Column.getColumn(this.tableName, "ATTRIB_ID"), (Long)attribDetJSON.get("ATTRIB_ID"), 0);
         updateAttrIdCrit = updateAttrIdCrit.and(new Criteria(Column.getColumn(this.tableName, "IS_CUSTOM"), true, 0));
         CommonUtil.updateRow(this.tableName, updateAttrIdCrit, attribDetJSON);
      }
   }
}
