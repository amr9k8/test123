package com.manageengine.adssp.server.api;

import com.manageengine.ads.fw.onpremise.user.OnPremUserImpl;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.idmf.fw.util.IDMThreadLocal;
import java.util.Locale;

public class ADSUserAdapterImpl extends OnPremUserImpl {
   public Locale getLocale(Long userId) throws Exception {
      ResourceBundleMgr resourceBundleMgr = ResourceBundleMgr.getInstance();
      Long localeId = null;
      if (userId == null && IDMThreadLocal.getCurrentRequest() == null) {
         localeId = resourceBundleMgr.getUserLocaleId(1L);
         if (localeId == 0L) {
            localeId = resourceBundleMgr.getLocaleId(resourceBundleMgr.getDefaultLocale().toString());
         }
      } else {
         localeId = resourceBundleMgr.getUserLocaleId(userId);
      }

      return resourceBundleMgr.getLocale(localeId);
   }
}
