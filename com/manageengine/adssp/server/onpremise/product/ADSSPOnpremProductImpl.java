package com.manageengine.adssp.server.onpremise.product;

import com.adventnet.db.api.RelationalAPI;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.common.product.ProductAdapter;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.util.Locale;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ADSSPOnpremProductImpl implements ProductAdapter {
   private static Boolean isDemo = null;
   private static final Logger LOGGER = Logger.getLogger(ADSSPOnpremProductImpl.class.getName());

   public Locale getDefaultLocale(boolean getFromProductParams) throws Exception {
      Properties productDetails = CommonUtil.getProductDetails();
      Long localeId = ResourceBundleMgr.getInstance().getUserLocaleId(1L);
      if (localeId != 0L && localeId != -1L) {
         return ResourceBundleMgr.getInstance().getLocale(localeId);
      } else if (productDetails.containsKey("product.default_locale")) {
         return I18NUtil.getLocale(productDetails.getProperty("product.default_locale"));
      } else {
         return getFromProductParams && CommonUtil.getProductParamValue("DEFAULT_LOCALE") != null
            ? I18NUtil.getLocale(CommonUtil.getProductParamValue("DEFAULT_LOCALE"))
            : null;
      }
   }

   public boolean isDemo() {
      try {
         if (isDemo != null) {
            return isDemo;
         }

         Properties installProp = new Properties();
         File installFile = new File(System.getProperty("server.home") + File.separator + "conf" + File.separator + "demo.conf");
         if (installFile.exists()) {
            installProp.load(new FileInputStream(installFile));
            isDemo = installProp.getProperty("demo.isDemo").equalsIgnoreCase("true");
            return isDemo;
         }
      } catch (IOException var3) {
         LOGGER.log(Level.SEVERE, "Exception Occurred", (Throwable)var3);
      }

      return false;
   }

   public String getTranslatedText(String module, String key, Locale locale) throws Exception {
      return key;
   }

   public boolean useDomainIdForMappingADSyncTables() {
      return false;
   }

   public boolean isDBServerRunning() {
      boolean result = true;
      Connection con = null;

      try {
         con = RelationalAPI.getInstance().getConnection();
      } catch (Exception var12) {
         result = false;
      } finally {
         if (con != null) {
            try {
               con.close();
            } catch (Exception var11) {
               var11.printStackTrace();
            }
         }
      }

      return result;
   }
}
