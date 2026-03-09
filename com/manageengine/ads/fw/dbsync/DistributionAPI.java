package com.manageengine.ads.fw.dbsync;

import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import java.io.PrintWriter;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;

public class DistributionAPI {
   private static Logger out = Logger.getLogger("ADSDBSyncLogger");
   private static volatile DistributionAPI instance = null;

   protected DistributionAPI() {
   }

   public static DistributionAPI getInstance() {
      if (instance == null) {
         synchronized (DistributionAPI.class) {
            if (instance == null) {
               instance = new DistributionAPI();
            }
         }
      }

      return instance;
   }

   public String fetchEvents(HttpServletRequest request, HttpServletResponse response) {
      try {
         String productName = request.getParameter("PRODUCT_NAME");
         String lastEventId = request.getParameter("LAST_EVENT_ID");
         String forcePublish = request.getParameter("FORCE_PUBLISH");
         Long productId = CommonUtil.getProductId(productName);
         int batchSyncEventCount = -1;
         if (FeatureUtil.isFeatureEnabled(productId, "BATCH_UPDATE")) {
            batchSyncEventCount = DBSyncModulesContainer.batchSyncEventCount;
         }

         if (forcePublish != null && forcePublish.equalsIgnoreCase("true")) {
            DBSyncModulesContainer.forcePublishModules();
         }

         Distributor distributor = DBSyncModulesContainer.getDistributor();
         JSONArray toBeDistributedEvents = distributor != null ? distributor.fetchEvents(productId, lastEventId, batchSyncEventCount) : new JSONArray();
         response.setContentType("text/html");
         PrintWriter out = response.getWriter();
         out.println(toBeDistributedEvents);
         out.flush();
      } catch (Exception var11) {
         DistributionAPI.out.log(Level.INFO, " ", (Throwable)var11);
      }

      return null;
   }

   public String synchronizeNow(HttpServletRequest request, HttpServletResponse response) {
      try {
         DBSynchronizer synchronizer = new DBSynchronizer();
         JSONArray str = synchronizer.synchronize();
         response.setContentType("text/html");
         PrintWriter out = response.getWriter();
         out.println(str.toString());
         out.flush();
      } catch (Exception var7) {
         Exception e = var7;

         try {
            response.setContentType("text/html");
            PrintWriter outx = response.getWriter();
            outx.println(e.getMessage());
            outx.flush();
         } catch (Exception var6) {
            DistributionAPI.out.log(Level.INFO, " ", (Throwable)var7);
         }

         DistributionAPI.out.log(Level.INFO, " ", (Throwable)var7);
      }

      return null;
   }
}
