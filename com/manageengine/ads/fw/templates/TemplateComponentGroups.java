package com.manageengine.ads.fw.templates;

import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import java.util.ArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.lang3.StringUtils;
import org.json.JSONArray;
import org.json.JSONObject;

public abstract class TemplateComponentGroups implements TemplateConstants {
   protected static Logger logger = Logger.getLogger("ADSLogger");
   public Boolean isInitCompleted = false;
   public Long fieldGroupId;
   public Long parentFieldGroupId = -1L;
   public String label;
   public String helpText;
   public boolean isEnabled;
   public boolean isVisible;
   public boolean isMandatory;
   public boolean isReadOnly = false;
   public Long priority;
   public ArrayList childComponentGroups = new ArrayList();
   public Long userId = null;
   public Long templateId = null;
   public String htmlTagName;
   public String styleClasses;
   public String emberComponent;
   public String componentHandler;
   public String margin;
   public String padding;
   public String border;
   public String inlineStyles;
   public String placeHolder;
   public String toolTip;
   public String inputFieldType;
   public String value;
   public String paramName;
   public Long dataType;
   public String macros;
   public String extendedProperties;
   public String paramDisplayName;
   public String dataTableName = null;
   public Long valueMapId = null;
   public Long formatId = null;
   public boolean disableAllComps = false;
   protected ADSResourceBundle rb;

   public abstract void setDisableAllComps(boolean var1);

   public abstract boolean getDisableAllComps();

   public abstract void setFieldId(Long var1);

   public abstract void setValueMapId(Long var1);

   public abstract void setDataTableName(String var1);

   public abstract void init(Long var1);

   public abstract void init(Long var1, Long var2);

   @Override
   public abstract String toString();

   public abstract JSONObject toJSON();

   public abstract String getValue(DataObject var1);

   public abstract Object saveValue(DataObject var1, String var2, String var3);

   public abstract void init(DataObject var1, Long var2);

   public abstract void constructChildren(DataObject var1, String var2, Long var3) throws Exception;

   public abstract JSONArray childrenToJSON(ArrayList var1);

   public abstract String getDisplayValue(DataObject var1);

   public void setTemplateId(Long templateId) {
      this.templateId = templateId;
   }

   public void setUserId(Long userId) {
      this.userId = userId;
   }

   public void setResourceBundler(ADSResourceBundle rb) {
      this.rb = rb;
   }

   public ADSResourceBundle getResourceBundle() {
      try {
         if (this.rb == null) {
            this.rb = I18N.getInstance().getBundle();
         }
      } catch (Exception var2) {
         logger.log(Level.INFO, var2.getMessage(), (Throwable)var2);
      }

      return this.rb;
   }

   public String getI18nString(String i18nKey) {
      return StringUtils.isBlank(i18nKey) ? i18nKey : this.getResourceBundle().getString(i18nKey);
   }

   public void setFormatId(Long formatId) {
      this.formatId = formatId;
   }

   public boolean validateValues(String value, int queryConst, JSONObject values) {
      String rightValue = values.optString(this.paramName);
      return this.validate(value, queryConst, rightValue);
   }

   public boolean validate(String leftValue, int queryConst, String rightValue) {
      leftValue = leftValue.toLowerCase();
      rightValue = rightValue.toLowerCase();
      switch (queryConst) {
         case 0:
            return leftValue.equals(rightValue);
         case 1:
            return !leftValue.equals(rightValue);
         case 2:
         case 3:
         case 4:
         case 5:
         case 6:
         case 7:
         default:
            return false;
         case 8:
            String[] left = leftValue.split(",");
            String[] right = rightValue.split(",");

            for (String str : left) {
               for (String rstr : right) {
                  if (str.equalsIgnoreCase(rstr)) {
                     return true;
                  }
               }
            }

            return false;
         case 9:
            String[] leftr = leftValue.split(",");
            String[] rightr = rightValue.split(",");

            for (String str : leftr) {
               for (String rstrx : rightr) {
                  if (str.equalsIgnoreCase(rstrx)) {
                     return false;
                  }
               }
            }

            return true;
         case 10:
            return leftValue.startsWith(rightValue);
         case 11:
            return leftValue.endsWith(rightValue);
         case 12:
            return leftValue.contains(rightValue);
         case 13:
            return !leftValue.contains(rightValue);
      }
   }
}
