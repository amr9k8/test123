package com.manageengine.ads.fw.common.i18n;

import java.util.Locale;

public abstract class I18NBundleAdapter {
   public ADSResourceBundle getAdditionalBundles(ADSResourceBundle parentRb, Locale locale) {
      return parentRb;
   }
}
