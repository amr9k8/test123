package com.manageengine.ads.fw.i18n;

import java.util.Locale;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class I18N extends com.manageengine.ads.fw.common.i18n.I18N {
   private static I18N i18n = null;
   private static I18N systemI18n = null;
   private static final String RESOURCE_BUNDLE_NAME = "RESOURCE_BUNDLE_NAME";
   private static final String JS_RESOURCE_BUNDLE_NAME = "JS_RESOURCE_BUNDLE_NAME";
   private static Logger out = Logger.getLogger("ADSLogger");

   public static I18N getInstance() throws Exception {
      if (i18n == null) {
         i18n = new I18N();
         com.manageengine.ads.fw.common.i18n.I18N.getInstance();
      }

      return i18n;
   }

   public static I18N getSystemInstance() throws Exception {
      if (systemI18n == null) {
         systemI18n = new I18N();
         com.manageengine.ads.fw.common.i18n.I18N.getSystemInstance();
      }

      return systemI18n;
   }

   public ADSResourceBundle getBundle() throws Exception {
      return new ADSResourceBundle(com.manageengine.ads.fw.common.i18n.I18N.getInstance().getBundle());
   }

   public ADSResourceBundle getBundle(Long userId) throws Exception {
      return new ADSResourceBundle(com.manageengine.ads.fw.common.i18n.I18N.getInstance().getBundle(userId));
   }

   public ADSResourceBundle getBundle(HttpServletRequest request) throws Exception {
      return new ADSResourceBundle(com.manageengine.ads.fw.common.i18n.I18N.getInstance().getBundle(request));
   }

   public ADSResourceBundle getBundle(Locale locale) throws Exception {
      return new ADSResourceBundle(com.manageengine.ads.fw.common.i18n.I18N.getInstance().getBundle(locale));
   }

   public ADSResourceBundle getBundle(HttpServletRequest request, String propType) throws Exception {
      return this.getBundle(I18NUtil.getLocale(request), propType);
   }

   public ADSResourceBundle getBundle(String propType) throws Exception {
      return this.getBundle(I18NUtil.getDefaultLocale(), propType);
   }

   public ADSResourceBundle getBundle(Locale locale, String proptype) throws Exception {
      return new ADSResourceBundle(com.manageengine.ads.fw.common.i18n.I18N.getInstance().getBundle(locale, proptype));
   }

   public ADSResourceBundle getBundle(String baseName, Locale locale) throws Exception {
      return new ADSResourceBundle(com.manageengine.ads.fw.common.i18n.I18N.getInstance().getBundle(baseName, locale));
   }

   public ADSResourceBundle getBundle(String baseName, HttpServletRequest request) throws Exception {
      return new ADSResourceBundle(com.manageengine.ads.fw.common.i18n.I18N.getInstance().getBundle(baseName, I18NUtil.getLocale(request)));
   }

   public ADSResourceBundle getSystemBundle() throws Exception {
      return new ADSResourceBundle(
         com.manageengine.ads.fw.common.i18n.I18N.getInstance()
            .getSystemBundle(com.manageengine.ads.fw.common.i18n.I18N.getInstance().getDefaultSystemBaseName(), I18NUtil.getLocalizedSystemLocale())
      );
   }

   public ADSResourceBundle getSystemBundle(HttpServletRequest request) throws Exception {
      return new ADSResourceBundle(
         com.manageengine.ads.fw.common.i18n.I18N.getInstance()
            .getSystemBundle(com.manageengine.ads.fw.common.i18n.I18N.getInstance().getDefaultSystemBaseName(), I18NUtil.getLocale(request))
      );
   }

   public ADSResourceBundle getSystemBundle(String baseName, Locale locale) throws Exception {
      return new ADSResourceBundle(com.manageengine.ads.fw.common.i18n.I18N.getInstance().getSystemBundle(baseName, locale));
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public com.manageengine.ads.fw.common.i18n.ADSResourceBundle getSystemBundle(String var1, Locale var2) throws Exception {
      return this.getSystemBundle(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public com.manageengine.ads.fw.common.i18n.ADSResourceBundle getSystemBundle(HttpServletRequest var1) throws Exception {
      return this.getSystemBundle(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public com.manageengine.ads.fw.common.i18n.ADSResourceBundle getSystemBundle() throws Exception {
      return this.getSystemBundle();
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public com.manageengine.ads.fw.common.i18n.ADSResourceBundle getBundle(String var1, HttpServletRequest var2) throws Exception {
      return this.getBundle(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public com.manageengine.ads.fw.common.i18n.ADSResourceBundle getBundle(String var1, Locale var2) throws Exception {
      return this.getBundle(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public com.manageengine.ads.fw.common.i18n.ADSResourceBundle getBundle(Locale var1, String var2) throws Exception {
      return this.getBundle(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public com.manageengine.ads.fw.common.i18n.ADSResourceBundle getBundle(String var1) throws Exception {
      return this.getBundle(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public com.manageengine.ads.fw.common.i18n.ADSResourceBundle getBundle(HttpServletRequest var1, String var2) throws Exception {
      return this.getBundle(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public com.manageengine.ads.fw.common.i18n.ADSResourceBundle getBundle(Locale var1) throws Exception {
      return this.getBundle(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public com.manageengine.ads.fw.common.i18n.ADSResourceBundle getBundle(HttpServletRequest var1) throws Exception {
      return this.getBundle(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public com.manageengine.ads.fw.common.i18n.ADSResourceBundle getBundle(Long var1) throws Exception {
      return this.getBundle(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public com.manageengine.ads.fw.common.i18n.ADSResourceBundle getBundle() throws Exception {
      return this.getBundle();
   }
}
