package com.manageengine.ads.fw.common.notificationtemplates;

import com.adventnet.ds.query.Column;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.table.transformer.CommonConfigTransformer;
import java.util.Locale;
import java.util.Map;

public class NotificationTemplateTransformer extends CommonConfigTransformer {
   public static final String DEFAULT_ARGS = "defaultargs";

   public String getModeDisplayValue(Object obj, Map<Column, Object> row, Map<Object, Object> additionalArgs) {
      Column[] defaultArgs = (Column[])additionalArgs.get("defaultargs");
      Locale locale = (Locale)additionalArgs.get("conversionLocale");

      try {
         Integer value = (Integer)row.get(defaultArgs[0]);
         return I18N.getInstance().getBundle(locale).getString(NotificationTemplatesConstants.Mode.getMode(value).getKey());
      } catch (Exception var7) {
         return row.get(defaultArgs[0]).toString();
      }
   }
}
