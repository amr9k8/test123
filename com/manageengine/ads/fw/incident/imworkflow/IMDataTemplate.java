package com.manageengine.ads.fw.incident.imworkflow;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IMDataTemplate {
   private long templateId;
   private String templateName;
   private String templateDescription;
   private long createdBy;
   private Long createdOn;
   private Long lastModified;
   private int status;
   private ArrayList<IMDBlock> imDataBlockList = null;
   private ArrayList<IMDLink> imDataLinkList = null;
   protected static final Logger LOGGER = Logger.getLogger("ADSLogger");

   public IMDataTemplate() {
   }

   public IMDataTemplate(Long templateId) {
      this.init(templateId);
   }

   public IMDataTemplate(JSONObject templateJSON) {
      try {
         this.templateId = templateJSON.getLong("TEMPLATE_ID");
         this.templateName = templateJSON.optString("TEMPLATE_NAME", null);
         this.templateDescription = templateJSON.optString("TEMPLATE_DESCRIPTION", null);
         this.createdBy = templateJSON.getLong("CREATED_BY");
         this.createdOn = templateJSON.getLong("CREATED_ON");
         this.lastModified = templateJSON.getLong("LAST_MODIFIED");
         this.status = templateJSON.getInt("STATUS");
         this.imDataBlockList = new ArrayList<>();
         this.imDataLinkList = new ArrayList<>();
         JSONArray imDBlockArray = templateJSON.getJSONArray("imDBlockArray");

         for (int i = 0; i < imDBlockArray.length(); i++) {
            JSONObject imDBlockJsonObj = imDBlockArray.getJSONObject(i);
            imDBlockJsonObj.put("templateId", this.templateId);
            IMDBlock imDBlock = new IMDBlock();
            imDBlock.init(imDBlockJsonObj);
            this.imDataBlockList.add(imDBlock);
         }

         JSONArray imDLinkArray = templateJSON.getJSONArray("imDLinkArray");

         for (int i = 0; i < imDLinkArray.length(); i++) {
            JSONObject imDLinkJsonObj = imDLinkArray.getJSONObject(i);
            imDLinkJsonObj.put("templateId", this.templateId);
            IMDLink imDLink = new IMDLink();
            imDLink.init(imDLinkJsonObj);
            this.imDataLinkList.add(imDLink);
         }
      } catch (JSONException var7) {
         LOGGER.log(Level.INFO, "", (Throwable)var7);
      }
   }

   public void init(Long templateId) {
      this.init(templateId, false);
   }

   public void init(Long templateId, Boolean isCopy) {
      try {
         DataObject dataObj = CommonUtil.getPersistence()
            .get("ADSIMDataTemplate", new Criteria(Column.getColumn("ADSIMDataTemplate", "TEMPLATE_ID"), templateId, 0));
         Row row = dataObj.getRow("ADSIMDataTemplate");
         this.templateId = (Long)row.get("TEMPLATE_ID");
         this.createdBy = (Long)row.get("CREATED_BY");
         ADSResourceBundle rb = I18N.getInstance().getBundle(this.createdBy);
         boolean is_default = (Boolean)row.get("IS_DEFAULT");
         if (is_default) {
            this.templateName = rb.getString((String)row.get("TEMPLATE_NAME"));
            this.templateDescription = rb.getString((String)row.get("TEMPLATE_DESCRIPTION"));
         } else {
            this.templateName = (String)row.get("TEMPLATE_NAME");
            this.templateDescription = (String)row.get("TEMPLATE_DESCRIPTION");
         }

         this.createdOn = (Long)row.get("CREATED_ON");
         this.lastModified = (Long)row.get("LAST_MODIFIED");
         this.status = Integer.parseInt(row.get("STATUS").toString());
         dataObj = CommonUtil.getPersistence().get("ADSIMDataBlock", new Criteria(Column.getColumn("ADSIMDataBlock", "TEMPLATE_ID"), templateId, 0));
         this.imDataBlockList = new ArrayList<>();
         this.imDataLinkList = new ArrayList<>();
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows("ADSIMDataBlock");

            while (it.hasNext()) {
               row = (Row)it.next();
               if (row != null) {
                  IMDBlock imDBlock = new IMDBlock();
                  imDBlock.init(row, isCopy, rb, is_default);
                  this.imDataBlockList.add(imDBlock);
               }
            }
         }

         dataObj = CommonUtil.getPersistence().get("ADSIMDataLink", new Criteria(Column.getColumn("ADSIMDataLink", "TEMPLATE_ID"), templateId, 0));
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows("ADSIMDataLink");

            while (it.hasNext()) {
               row = (Row)it.next();
               if (row != null) {
                  IMDLink imDLink = new IMDLink();
                  imDLink.init(row);
                  this.imDataLinkList.add(imDLink);
               }
            }
         }
      } catch (Exception var9) {
         LOGGER.log(Level.INFO, "", (Throwable)var9);
      }
   }

   public Row addRow() {
      Row row = new Row("ADSIMDataTemplate");

      try {
         row.set("TEMPLATE_NAME", this.templateName);
         row.set("TEMPLATE_DESCRIPTION", this.templateDescription);
         row.set("CREATED_BY", this.createdBy);
         row.set("CREATED_ON", this.createdOn);
         row.set("LAST_MODIFIED", this.lastModified);
         row.set("STATUS", this.status);
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "", (Throwable)var3);
      }

      return row;
   }

   public void setTemplateName(String templateName) {
      this.templateName = templateName;
   }

   public void setCreatedOn(Long createdOn) {
      this.createdOn = createdOn;
   }

   public void setLastModified(Long lastModified) {
      this.lastModified = lastModified;
   }

   public Long getCreatedBy() {
      return this.createdBy;
   }

   public void setCreatedBy(Long createdBy) {
      this.createdBy = createdBy;
   }

   public Long getTemplateId() {
      return this.templateId;
   }

   public String getTemplateName() {
      return this.templateName;
   }

   public String getTemplateDescription() {
      return this.templateDescription;
   }

   public ArrayList<IMDBlock> getDBlockList() {
      return this.imDataBlockList;
   }

   public ArrayList<IMDLink> getDLinkList() {
      return this.imDataLinkList;
   }

   public int getStatus() {
      return this.status;
   }

   public void updateTemplate(DataObject templateDO) {
      try {
         Row row = templateDO.getRow("ADSIMDataTemplate");
         row.set("TEMPLATE_NAME", this.templateName);
         row.set("TEMPLATE_DESCRIPTION", this.templateDescription);
         row.set("CREATED_BY", this.createdBy);
         row.set("CREATED_ON", this.createdOn);
         row.set("LAST_MODIFIED", this.lastModified);
         row.set("STATUS", this.status);
         templateDO.updateRow(row);
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "", (Throwable)var3);
      }
   }

   public JSONObject serializeToJson() {
      JSONObject returnJson = new JSONObject();

      try {
         returnJson.put("TEMPLATE_ID", this.templateId);
         returnJson.put("TEMPLATE_NAME", this.templateName);
         returnJson.put("TEMPLATE_DESCRIPTION", this.templateDescription);
         returnJson.put("CREATED_BY", this.createdBy);
         returnJson.put("CREATED_ON", this.createdOn);
         returnJson.put("LAST_MODIFIED", this.lastModified);
         returnJson.put("STATUS", this.status);
         JSONArray jsonArray = new JSONArray();
         ADSResourceBundle rb = I18N.getInstance().getBundle(this.createdBy);

         for (int i = 0; i < this.imDataBlockList.size(); i++) {
            IMDBlock imDBlock = this.imDataBlockList.get(i);
            jsonArray.put(imDBlock.serializeToJson(rb));
         }

         returnJson.put("imDBlockArray", jsonArray);
         jsonArray = new JSONArray();

         for (int i = 0; i < this.imDataLinkList.size(); i++) {
            IMDLink imDLink = this.imDataLinkList.get(i);
            jsonArray.put(imDLink.serializeToJson());
         }

         returnJson.put("imDLinkArray", jsonArray);
      } catch (Exception var6) {
         LOGGER.log(Level.INFO, "", (Throwable)var6);
      }

      return returnJson;
   }
}
