package com.manageengine.ads.fw.dbsync;

import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class DistributorImpl implements Distributor {
   protected static Logger out = Logger.getLogger("ADSDBSyncLogger");
   protected static JSONObject productNames = new JSONObject();

   @Override
   public JSONArray fetchEvents(Long productId, String lastReadEvent) {
      return this.fetchEvents(productId, lastReadEvent, -1);
   }

   @Override
   public JSONArray fetchEvents(Long productId, String lastReadEvent, int batchSyncEventCount) {
      JSONArray toBeDistributedEvents = null;

      try {
         String productIdStr = productId.toString();
         if (!productNames.has(productIdStr)) {
            productNames.put(productIdStr, CommonUtil.getProductName(productIdStr));
         }

         if (DBSyncModulesContainer.storeDistributionDetails(productId, lastReadEvent)) {
            JSONArray eventList = DBSyncLogHandler.getAllEventsAfter(lastReadEvent, batchSyncEventCount, productId);
            if (eventList != null) {
               toBeDistributedEvents = new JSONArray();

               for (int i = 0; i < eventList.length(); i++) {
                  JSONObject event = this.checkAndDistribute(productId, eventList.getJSONObject(i));
                  if (event != null) {
                     toBeDistributedEvents.put(event);
                  }
               }
            }
         }
      } catch (Exception var9) {
         out.log(Level.INFO, " ", (Throwable)var9);
      }

      return toBeDistributedEvents;
   }

   @Override
   public JSONObject checkAndDistribute(Long productId, JSONObject event) {
      try {
         if (event != null) {
            String productName = productNames.optString(productId.toString(), null);
            Long eventProductId = event.getLong("PRODUCT_ID");
            String publishedFor = event.optString("PUBLISHED_FOR", null);
            if (productId.equals(eventProductId) || publishedFor != null && !productName.equalsIgnoreCase(publishedFor)) {
               return null;
            }
         }
      } catch (Exception var6) {
         out.log(Level.INFO, " ", (Throwable)var6);
      }

      return event;
   }
}
