package com.manageengine.ads.fw.util;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import java.io.File;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class HtmlUtil {
   private static Logger out = Logger.getLogger("ADSLogger");

   public static String constructTemplate(JSONObject params, Long templateId) {
      return constructTemplate(params, templateId, null);
   }

   public static String constructTemplate(JSONObject params, Long templateId, String customTemplateCriteria) {
      String template = null;

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(I18NUtil.getProductLocale());
         String keyVal = "";
         String paramVal = "";
         new JSONObject();
         String filePath = "";
         JSONObject templateKeys = new JSONObject();
         Long customTemplateId = null;
         if (customTemplateCriteria != null) {
            Criteria customCriteria = new Criteria(Column.getColumn("ADSCustomHtmlTemplates", "TEMPLATE_ID"), templateId, 0);
            customCriteria = customCriteria.and(new Criteria(Column.getColumn("ADSCustomHtmlTemplates", "CRITERIA"), customTemplateCriteria, 0, false));
            DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSCustomHtmlTemplates", customCriteria);
            if (!dObj.isEmpty()) {
               Row row = dObj.getRow("ADSCustomHtmlTemplates");
               if (row != null) {
                  filePath = (String)row.get("PATH");
                  customTemplateId = (Long)row.get("CUSTOM_TEMPLATE_ID");
               }
            }

            if (customTemplateId != null) {
               Criteria cri = new Criteria(Column.getColumn("ADSCustomHtmlTemplateConfig", "CUSTOM_TEMPLATE_ID"), customTemplateId, 0);
               DataObject confObj = CommonUtil.getPersistence(new boolean[0]).get("ADSCustomHtmlTemplateConfig", cri);
               templateKeys = JSONUtil.getTableDataAsJSON(confObj, "ADSCustomHtmlTemplateConfig", "INDEX");
            }
         }

         if (customTemplateId == null) {
            Criteria c = new Criteria(Column.getColumn("ADSHtmlTemplates", "TEMPLATE_ID"), templateId, 0);
            DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSHtmlTemplates", c);
            Row r = dO.getRow("ADSHtmlTemplates");
            filePath = (String)r.get("PATH");
            Criteria cri = new Criteria(Column.getColumn("ADSHtmlTemplateConfig", "TEMPLATE_ID"), templateId, 0);
            DataObject confObj = CommonUtil.getPersistence(new boolean[0]).get("ADSHtmlTemplateConfig", cri);
            templateKeys = JSONUtil.getTableDataAsJSON(confObj, "ADSHtmlTemplateConfig", "INDEX");
         }

         filePath = System.getProperty("server.dir") + File.separator + filePath;
         int index = 0;
         ArrayList<Object> mailerList = new ArrayList<>();

         while (index < JSONUtil.getJSONLength(templateKeys)) {
            if (templateKeys.has(Integer.toString(index))) {
               JSONObject indexJson = templateKeys.getJSONObject(Integer.toString(index));
               String appendObj;
               if (indexJson.has("KEY_NAME") && indexJson.has("PARAM_NAME")) {
                  ArrayList<Object> keyParams = new ArrayList<>();
                  new ArrayList();
                  keyVal = (String)indexJson.get("KEY_NAME");
                  paramVal = (String)indexJson.get("PARAM_NAME");

                  for (String temp : Arrays.asList(paramVal.split("\\s*,\\s*"))) {
                     if (params.has(temp)) {
                        keyParams.add(params.get(temp));
                     }
                  }

                  appendObj = MessageFormat.format(rb.getString(keyVal), keyParams.toArray());
               } else if (indexJson.has("KEY_NAME")) {
                  keyVal = (String)indexJson.get("KEY_NAME");
                  appendObj = rb.getString(keyVal);
               } else {
                  paramVal = (String)indexJson.get("PARAM_NAME");
                  appendObj = (String)params.get(paramVal);
               }

               mailerList.add(appendObj);
               index++;
            }
         }

         String modTemplate = FileUtil.getFileContent(filePath, "");
         template = MessageFormat.format(modTemplate, mailerList.toArray());
      } catch (Exception var18) {
         out.log(Level.INFO, " ", (Throwable)var18);
      }

      return template;
   }

   public static String constructDynamicTemplate(JSONObject params, Long templateId, JSONArray enclosingTags, String modTemplate) {
      String template = null;

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle();
         String paramVal = "";
         new JSONObject();
         if (templateId != null) {
            Criteria c = new Criteria(Column.getColumn("ADSHtmlTemplates", "TEMPLATE_ID"), templateId, 0);
            DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSHtmlTemplates", c);
            Row r = dO.getRow("ADSHtmlTemplates");
            String filePath = (String)r.get("PATH");
            filePath = System.getProperty("server.dir") + File.separator + filePath;
            template = modTemplate != null ? modTemplate : FileUtil.getFileContent(filePath, "");
         } else {
            template = modTemplate;
         }

         Object[] appendObj = new Object[0];
         ArrayList<Object> appendList = new ArrayList<>();

         for (int index = 0; index < JSONUtil.getJSONLength(params); index++) {
            JSONObject indexJson = params.getJSONObject(Integer.toString(index));
            String message = "";

            for (int i = 0; i < JSONUtil.getJSONLength(indexJson); i++) {
               JSONArray json = indexJson.getJSONArray(Integer.toString(i));

               for (int j = 0; j < json.length(); j++) {
                  JSONObject paramJSON = json.getJSONObject(j);
                  String key = (String)paramJSON.keys().next();
                  ArrayList<Object> keyParams = new ArrayList<>();
                  new ArrayList();
                  paramVal = (String)paramJSON.get(key);

                  for (String temp : Arrays.asList(paramVal.split("\\s*,\\s*"))) {
                     keyParams.add(rb.getString(temp));
                  }

                  message = message + MessageFormat.format(rb.getString(key), keyParams.toArray());
               }

               message = enclosingTags != null && enclosingTags.optString(i, null) != null && !enclosingTags.optString(i).equals("")
                  ? MessageFormat.format(rb.getString(enclosingTags.optString(i, null)), message)
                  : message;
            }

            appendList.add(message);
         }

         template = MessageFormat.format(template, appendList.toArray());
      } catch (Exception var21) {
         out.log(Level.INFO, " ", (Throwable)var21);
      }

      return template;
   }

   public static Long getTemplateId(String name) {
      Long id = 0L;

      try {
         Criteria c = new Criteria(Column.getColumn("ADSHtmlTemplates", "NAME"), name, 0);
         DataObject dO = CommonUtil.getPersistence(new boolean[0]).get("ADSHtmlTemplates", c);
         Row r = dO.getRow("ADSHtmlTemplates");
         id = (Long)r.get("TEMPLATE_ID");
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return id;
   }
}
