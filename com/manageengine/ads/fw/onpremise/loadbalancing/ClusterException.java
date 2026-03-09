package com.manageengine.ads.fw.onpremise.loadbalancing;

import com.manageengine.ads.fw.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.i18n.I18N;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ClusterException extends Exception {
   private static ADSResourceBundle adsResourceBundle;

   public ClusterException(String message) {
      super(message);
   }

   public ClusterException(String message, Exception e) {
      super(message, e);
   }

   @Override
   public String getLocalizedMessage() {
      if (adsResourceBundle == null) {
         try {
            adsResourceBundle = I18N.getInstance().getBundle();
         } catch (Exception var2) {
            Logger.getLogger("ADSLogger").log(Level.INFO, "", (Throwable)var2);
         }
      }

      return adsResourceBundle.getString(this.getMessage());
   }
}
