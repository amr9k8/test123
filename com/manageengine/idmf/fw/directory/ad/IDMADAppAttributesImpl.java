package com.manageengine.idmf.fw.directory.ad;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.idmf.fw.iamapps.server.impl.IDMAbstractAppAttributeImpl;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class IDMADAppAttributesImpl extends IDMAbstractAppAttributeImpl {
   private static Logger logger = Logger.getLogger(IDMADAppAttributesImpl.class.getName());
   public static final String TAG_NAME = "ActiveDirectory";

   @Override
   public String getDirectoryTagName() {
      return "ActiveDirectory";
   }

   @Override
   public JSONObject getDefReqSAMLRespAttributes() {
      JSONObject defaultADAttributeList = new JSONObject();

      try {
         defaultADAttributeList.put("last_name", "sn");
         defaultADAttributeList.put("first_name", "givenName");
         defaultADAttributeList.put("mail", "mail");
      } catch (JSONException var3) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
      }

      return defaultADAttributeList;
   }

   @Override
   public JSONObject getAttributesList() {
      return this.getAttributesList((Criteria)null);
   }

   @Override
   public JSONObject getAttributesList(String columnName, String columnValue) {
      Criteria attributesCriteria = new Criteria(Column.getColumn("IDMFAttributes", columnName), columnValue, 0);
      return this.getAttributesList(attributesCriteria);
   }

   @Override
   public JSONObject getAttributesList(Criteria attributesCriteria) {
      JSONObject attribList = new JSONObject();

      try {
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFAttributes", attributesCriteria);
         if (!dataObj.isEmpty()) {
            Iterator<Row> rowIterator = dataObj.getRows("IDMFAttributes");

            while (rowIterator.hasNext()) {
               Row row = rowIterator.next();
               attribList.put((String)row.get("ATTRIBUTE_NAME"), (String)row.get("ATTRIBUTE_NAME"));
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var6);
      }

      return attribList;
   }

   @Override
   public JSONObject getAttributeProps(Long attrId) {
      try {
         Criteria c = new Criteria(Column.getColumn("IDMFAttributes", "ATTRIBUTE_ID"), attrId, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFAttributes", c);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getRow("IDMFAttributes");
            return JSONUtil.rowToJSON(row);
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var5);
      }

      return null;
   }

   @Override
   public Long getAttributeId(String attrName) {
      try {
         Criteria c = new Criteria(Column.getColumn("IDMFAttributes", "ATTRIBUTE_NAME"), attrName, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFAttributes", c);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getRow("IDMFAttributes");
            return (Long)row.get("ATTRIBUTE_ID");
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var5);
      }

      return null;
   }

   @Override
   public Object getAttributeProperty(Long attrId, String property) {
      try {
         Criteria c = new Criteria(Column.getColumn("IDMFAttributes", "ATTRIBUTE_ID"), attrId, 0);
         DataObject dataObj = CommonUtil.getPersistence(new boolean[0]).get("IDMFAttributes", c);
         if (!dataObj.isEmpty()) {
            Row row = dataObj.getRow("IDMFAttributes");
            return row.get(property);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var6);
      }

      return null;
   }

   @Override
   public void addAttribute(JSONObject attrProps) {
      try {
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row r = new Row("IDMFAttributes");
         r.set("DISPLAY_NAME", attrProps.getString("DISPLAY_NAME"));
         r.set("DIRECTORY_TYPE_ID", attrProps.getLong("DIRECTORY_TYPE_ID"));
         r.set("ATTRIBUTE_NAME", attrProps.getString("ATTRIBUTE_NAME"));
         r.set("DATA_TYPE", attrProps.getString("DATA_TYPE"));
         r.set("OBJECT_TYPE", attrProps.getString("OBJECT_TYPE"));
         dObj.addRow(r);
         CommonUtil.getPersistence(new boolean[0]).add(dObj);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var4);
      }
   }

   @Override
   public void updateAttribute(Long attrId, JSONObject attrProps) {
      try {
         Criteria c = new Criteria(Column.getColumn("IDMFAttributes", "ATTRIBUTE_ID"), attrId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("IDMFAttributes", c);
         if (!obj.isEmpty()) {
            Row r = obj.getFirstRow("IDMFAttributes");
            r.set("DISPLAY_NAME", attrProps.getString("DISPLAY_NAME"));
            r.set("ATTRIBUTE_NAME", attrProps.getString("ATTRIBUTE_NAME"));
            r.set("DATA_TYPE", attrProps.getString("DATA_TYPE"));
            obj.updateRow(r);
            CommonUtil.getPersistence(new boolean[0]).update(obj);
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var6);
      }
   }

   @Override
   public void deleteAttribute(Long attrId) {
      try {
         Criteria crit = new Criteria(Column.getColumn("IDMFAttributes", "ATTRIBUTE_ID"), attrId, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(crit);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
      }
   }
}
