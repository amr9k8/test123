package com.zoho.waf.core.template;

import com.zoho.waf.agent.WAFApp;
import com.zoho.waf.core.template.error.TemplateErrorCode;
import com.zoho.waf.core.template.error.TemplateException;
import com.zoho.waf.util.WAFCommonUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class Template {
   public static final String NAME = "NAME";
   public static final String TYPE = "TYPE";
   public static final String MAX_SIZE = "MAX_SIZE";
   private static final int DEFAULT_TEMPLATE_SIZE = 10;
   public static final String KEY = "KEY";
   public static final String INDEX = "INDEX";
   private String templateName;
   private int maxSize;
   private String type;

   public Template(DataFormat dataFormat) throws TemplateException {
      this.templateName = dataFormat.getString("NAME");
      this.maxSize = WAFCommonUtil.toInt(dataFormat.get("MAX_SIZE"));
      if (this.maxSize == -1) {
         this.maxSize = 10;
      }

      this.type = dataFormat.getString("TYPE");
   }

   public String getType() {
      return this.type;
   }

   public int getMaxSize() {
      return this.maxSize;
   }

   public String getTemplateName() {
      return this.templateName;
   }

   public static Template getInstance(WAFApp app, String type, DataFormat data) throws TemplateException {
      if (type.equalsIgnoreCase("KEY")) {
         return new KeyValueTemplate(app, data);
      } else if (type.equalsIgnoreCase("INDEX")) {
         return new IndexValueTemplate(app, data);
      } else {
         throw new TemplateException(TemplateErrorCode.INVALID_TEMPLATE_TYPE);
      }
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat dataFormat = formatter.newInstance();
      if (this.templateName != null) {
         dataFormat.put("NAME", this.templateName);
      }

      if (this.type != null) {
         dataFormat.put("TYPE", this.type);
      }

      if (this.maxSize != -1) {
         dataFormat.put("MAX_SIZE", this.maxSize);
      }

      return dataFormat;
   }
}
