package com.manageengine.idmf.fw.iamapps.server.impl;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.idmf.fw.iamapps.server.interfaces.IDMAppAttributeInterface;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public abstract class IDMAbstractAppAttributeImpl implements IDMAppAttributeInterface {
   private static final Logger LOGGER = Logger.getLogger(IDMAbstractAppAttributeImpl.class.getName());

   @Override
   public Long getDirectoryTypeId() {
      try {
         DataObject directoryTypesDO = DBUtil.getDataObject("IDMFDirectoryTypes", "TAG_NAME", this.getDirectoryTagName());
         if (directoryTypesDO.containsTable("IDMFDirectoryTypes")) {
            Row r = directoryTypesDO.getFirstRow("IDMFDirectoryTypes");
            return (Long)r.get("DIRECTORY_TYPE_ID");
         }
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
      }

      return null;
   }

   @Override
   public JSONObject getAttributeProps(Long attrId) {
      try {
         Criteria attributesCriteria = new Criteria(Column.getColumn("IDMFAttributes", "ATTRIBUTE_ID"), attrId, 0);
         DataObject attributesDO = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFAttributes", attributesCriteria.and(new Criteria(Column.getColumn("IDMFAttributes", "DIRECTORY_TYPE_ID"), this.getDirectoryTypeId(), 0)));
         if (attributesDO.containsTable("IDMFAttributes")) {
            return JSONUtil.getTableFirstRowAsJSON(attributesDO, "IDMFAttributes");
         }
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting the attribute properties :: " + var4.getMessage(), (Throwable)var4);
      }

      return null;
   }

   @Override
   public Long getAttributeId(String attrName) {
      try {
         Criteria attributesCriteria = new Criteria(Column.getColumn("IDMFAttributes", "ATTRIBUTE_NAME"), attrName, 0);
         DataObject attributesDO = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFAttributes", attributesCriteria.and(new Criteria(Column.getColumn("IDMFAttributes", "DIRECTORY_TYPE_ID"), this.getDirectoryTypeId(), 0)));
         if (attributesDO.containsTable("IDMFAttributes")) {
            Row attributeRow = attributesDO.getFirstRow("IDMFAttributes");
            return (Long)attributeRow.get("ATTRIBUTE_ID");
         }
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting an attribute's id :: " + var5.getMessage(), (Throwable)var5);
      }

      return null;
   }

   @Override
   public JSONObject getAttributesList() {
      Criteria attributesCriteria = new Criteria(Column.getColumn("IDMFAttributes", "DIRECTORY_TYPE_ID"), this.getDirectoryTypeId(), 0);
      return this.getAttributesList(attributesCriteria);
   }

   @Override
   public JSONObject getAttributesList(String columnName, String columnValue) {
      Criteria attributesCriteria = new Criteria(Column.getColumn("IDMFAttributes", "DIRECTORY_TYPE_ID"), this.getDirectoryTypeId(), 0);
      attributesCriteria = attributesCriteria.and(new Criteria(Column.getColumn("IDMFAttributes", columnName), columnValue, 0));
      return this.getAttributesList(attributesCriteria);
   }

   @Override
   public JSONObject getAttributesList(Criteria attributesCriteria) {
      JSONObject attribList = new JSONObject();

      try {
         DataObject attributesDO = CommonUtil.getPersistence(new boolean[0]).get("IDMFAttributes", attributesCriteria);
         if (attributesDO.containsTable("IDMFAttributes")) {
            ADSResourceBundle rb = I18N.getInstance().getBundle();
            Iterator<Row> attributesRowIterator = attributesDO.getRows("IDMFAttributes");

            while (attributesRowIterator.hasNext()) {
               Row attributeRow = attributesRowIterator.next();
               attribList.put((String)attributeRow.get("ATTRIBUTE_NAME"), rb.getString((String)attributeRow.get("DISPLAY_NAME")));
            }
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting attributes list :: " + var7.getMessage(), (Throwable)var7);
      }

      return attribList;
   }

   @Override
   public Object getAttributeProperty(Long attrId, String property) {
      try {
         Criteria attributesCriteria = new Criteria(Column.getColumn("IDMFAttributes", "ATTRIBUTE_ID"), attrId, 0);
         DataObject attributesDO = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFAttributes", attributesCriteria.and(new Criteria(Column.getColumn("IDMFAttributes", "DIRECTORY_TYPE_ID"), this.getDirectoryTypeId(), 0)));
         if (attributesDO.containsTable("IDMFAttributes")) {
            Row attributeRow = attributesDO.getFirstRow("IDMFAttributes");
            return attributeRow.get(property);
         }
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error occurred while getting the attribute property :: " + var6.getMessage(), (Throwable)var6);
      }

      return null;
   }

   @Override
   public void addAttribute(JSONObject attrProps) {
      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         DataObject attributeDO = persistence.constructDataObject();
         Row attributeRow = new Row("IDMFAttributes");
         attributeRow.set("DISPLAY_NAME", attrProps.optString("DISPLAY_NAME", null));
         attributeRow.set("ATTRIBUTE_NAME", attrProps.optString("ATTRIBUTE_NAME", null));
         attributeRow.set("DATA_TYPE", attrProps.optString("DATA_TYPE", null));
         attributeRow.set("OBJECT_TYPE", attrProps.optString("OBJECT_TYPE", null));
         attributeRow.set("DIRECTORY_TYPE_ID", this.getDirectoryTypeId());
         attributeDO.addRow(attributeRow);
         persistence.add(attributeDO);
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Error occurred while adding an attribute :: " + var5.getMessage(), (Throwable)var5);
      }
   }

   @Override
   public void updateAttribute(Long attrId, JSONObject attrProps) {
      try {
         Persistence persistence = CommonUtil.getPersistence(new boolean[0]);
         Criteria attributeCriteria = new Criteria(Column.getColumn("IDMFAttributes", "ATTRIBUTE_ID"), attrId, 0);
         DataObject attributeDO = persistence.get("IDMFAttributes", attributeCriteria);
         if (attributeDO.containsTable("IDMFAttributes")) {
            Row attributeRow = attributeDO.getFirstRow("IDMFAttributes");
            attributeRow.set("DISPLAY_NAME", attrProps.optString("DISPLAY_NAME", null));
            attributeRow.set("ATTRIBUTE_NAME", attrProps.optString("ATTRIBUTE_NAME", null));
            attributeRow.set("DATA_TYPE", attrProps.optString("DATA_TYPE", null));
            attributeDO.updateRow(attributeRow);
            persistence.update(attributeDO);
         }
      } catch (Exception var7) {
         LOGGER.log(Level.SEVERE, "Error occurred while updating an attribute :: " + var7.getMessage(), (Throwable)var7);
      }
   }

   @Override
   public void deleteAttribute(Long attrId) {
      try {
         Criteria attributeCriteria = new Criteria(Column.getColumn("IDMFAttributes", "ATTRIBUTE_ID"), attrId, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(attributeCriteria);
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Error occurred while deleting an attribute :: " + var3.getMessage(), (Throwable)var3);
      }
   }
}
