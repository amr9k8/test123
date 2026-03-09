package com.manageengine.adssp.client.i18n;

import com.manageengine.ads.fw.onpremise.loadbalancing.ClusterUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import java.util.Enumeration;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONObject;

public class I18NLoader {
   private static volatile I18NLoader instance = null;

   public static I18NLoader getInstance() {
      if (instance == null) {
         synchronized (I18NLoader.class) {
            if (instance == null) {
               instance = new I18NLoader();
            }
         }
      }

      return instance;
   }

   private I18NLoader() {
   }

   public void getI18NKeys(HttpServletRequest request, HttpServletResponse response) throws Exception {
      try {
         if (ClusterUtil.isClusteringEnabled() && !ClusterUtil.isPrimaryNode()) {
            if (CommonUtil.getProductParamValue("I18N_CLEAR_CACHE_" + ClusterUtil.getCurrNodeName()) != null && ResourceBundleMgr.clearCache()) {
               CommonUtil.removeProductParam(CommonUtil.getProductId(), "I18N_CLEAR_CACHE_" + ClusterUtil.getCurrNodeName());
            }
         } else if (CommonUtil.getProductParamValue("I18N_CLEAR_CACHE") != null && ResourceBundleMgr.clearCache()) {
            CommonUtil.removeProductParam(CommonUtil.getProductId(), "I18N_CLEAR_CACHE");
         }

         JSONObject i18nDataModel = new JSONObject();
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         Enumeration keys = rb.getKeys();

         while (keys.hasMoreElements()) {
            String key = (String)keys.nextElement();
            i18nDataModel.put(key, rb.getString(key));
         }

         CommonUtil.setResponseJSON(response, i18nDataModel.toString());
      } catch (Exception var7) {
         var7.printStackTrace();
      }
   }
}
