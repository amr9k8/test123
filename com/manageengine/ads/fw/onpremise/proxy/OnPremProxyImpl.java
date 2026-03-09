package com.manageengine.ads.fw.onpremise.proxy;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.proxy.ProxyAdapter;
import com.manageengine.ads.fw.db.util.DBUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class OnPremProxyImpl implements ProxyAdapter {
   private static Logger out = Logger.getLogger("ADSLogger");
   private static final String TABLE_ADS_PROXY_SETTINGS = "ADSProxySettings";

   @Override
   public JSONObject getProxySettings() {
      JSONObject proxySettings = new JSONObject();

      try {
         DataObject dO = DBUtil.getDataObject("ADSProxySettings", null, null);
         if (!dO.isEmpty()) {
            proxySettings = new JSONObject();
            Row row = dO.getFirstRow("ADSProxySettings");

            for (String col : row.getColumns()) {
               if (row.get(col) != null) {
                  proxySettings.put(col, row.get(col));
               }
            }
         }
      } catch (Exception var7) {
         out.log(Level.INFO, "Exception occured while getting proxy settings", (Throwable)var7);
      }

      return proxySettings;
   }
}
