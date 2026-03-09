package com.manageengine.ads.fw.templates;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class TemplateHandler implements TemplateConstants {
   protected static Logger logger = Logger.getLogger("ADSLogger");

   public static void deleteTemplate(Long templateId) throws Exception {
      CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("ADSUITemplates", "TEMPLATE_ID"), templateId, 0));
   }

   public static void updateTemplateValues(Long templateId, JSONArray uiElements) {
      updateTemplateValues(templateId, null, uiElements);
   }

   public static void updateTemplateValues(Long templateId, Long userId, JSONArray uiElements) {
      try {
         WritableDataObject dO = new WritableDataObject();
         Row row = new Row("ADSTemplateValueMap");
         row.set("TEMPLATE_ID", templateId);
         dO.addRow(row);
         List<String> columns = null;
         int length = uiElements.length();

         for (int i = 0; i < length; i++) {
            JSONObject object = uiElements.getJSONObject(i);
            Row valueRow = new Row("ADSTemplateFieldValues");
            valueRow.set("FIELD_VALUE_MAP_ID", row.get("FIELD_VALUE_MAP_ID"));
            if (object.has("FIELD_ID")) {
               valueRow.set("TEMPLATE_COMP_UNIQUE_ID", object.get("FIELD_ID"));
            }

            if (object.has("VALUE")) {
               valueRow.set("VALUE", object.get("VALUE"));
            }

            dO.addRow(valueRow);
         }

         if (length > 0) {
            CommonUtil.getPersistence().update(dO);
         }
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception", (Throwable)var10);
      }
   }
}
