package com.manageengine.ads.fw.i18n;

import java.util.Locale;
import java.util.ResourceBundle;

public class ADSResourceBundle extends com.manageengine.ads.fw.common.i18n.ADSResourceBundle {
   public ADSResourceBundle(com.manageengine.ads.fw.common.i18n.ADSResourceBundle rb) {
      super(rb);
   }

   public ADSResourceBundle(String baseName, Locale locale, Locale defaultLocale) {
      super(baseName, locale, defaultLocale);
   }

   public ADSResourceBundle(String baseName, Locale locale, Locale defaultLocale, ResourceBundle parentRb) {
      super(baseName, locale, defaultLocale, parentRb);
   }
}
