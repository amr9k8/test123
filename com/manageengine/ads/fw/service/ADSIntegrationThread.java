package com.manageengine.ads.fw.service;

import com.manageengine.ads.fw.dbsync.DBSyncModulesContainer;
import com.manageengine.ads.fw.integration.IntegrationHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSIntegrationThread implements Runnable {
   private int function;
   private int life_time;
   private Thread thread;
   private JSONObject productdetails;
   private static Logger logger = Logger.getLogger("ADSProductIntegration");

   public ADSIntegrationThread(JSONObject details, int function, int min) throws Exception {
      this.productdetails = details;
      this.function = function;
      this.life_time = min;
      this.thread = new Thread(this);
      this.thread.start();
      ADSProductIntegration.setStatus(this.productdetails.getLong("PRODUCT_ID"), function + 0);
   }

   public void waitForThread() {
      try {
         this.thread.join();
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   @Override
   public void run() {
      logger.log(Level.INFO, "In Product Integration Thread Function : " + this.function);

      int count;
      for (count = this.life_time * 20; count > 0; count--) {
         try {
            Thread.sleep(3000L);
            if (this.function == 1000) {
               if (count == (this.life_time - 4) * 20) {
                  logger.log(Level.INFO, "First Timeout on product startup");
                  ADSProductIntegration.setStatus(this.productdetails.getLong("PRODUCT_ID"), this.function + 2);
               }

               if (IntegrationHandler.testConnection(this.productdetails)) {
                  ADSProductIntegration.setStatus(this.productdetails.getLong("PRODUCT_ID"), this.function + 1);
                  break;
               }
            } else if (this.function == 2000) {
               Long productId = this.productdetails.getLong("PRODUCT_ID");
               JSONArray events = DBSyncModulesContainer.getAllEventsFromServer(productId);
               if (events != null) {
                  logger.log(Level.INFO, "Got events from the server for product ID " + productId);
                  String productType = CommonUtil.getProductType(productId);
                  logger.log(Level.INFO, "Product type " + productType);
                  if (productType != null && productType.equals("TENANT_BASED_PRODUCT")
                     || events.toString().contains("DomainName") && events.toString().contains("DomainDNSName")) {
                     try {
                        logger.log(Level.INFO, " Sync_now is called");
                        IntegrationHandler.synchronizeNow((HttpServletRequest)null);
                     } catch (Exception var7) {
                        logger.log(Level.INFO, "Exception in sync now ... " + var7.getMessage());
                     }

                     ADSProductIntegration.setStatus(this.productdetails.getLong("PRODUCT_ID"), this.function + 1);
                     break;
                  }
               }
            }
         } catch (Exception var8) {
            logger.log(Level.FINE, "Exception in Product Integration Thread : " + var8.getMessage());
         }
      }

      try {
         if (count == 0) {
            logger.log(Level.INFO, this.function + " Failed");
            if (this.function == 2000 && !IntegrationHandler.testConnection(this.productdetails)) {
               ADSProductIntegration.setStatus(this.productdetails.getLong("PRODUCT_ID"), 1003);
               return;
            }

            ADSProductIntegration.setStatus(this.productdetails.getLong("PRODUCT_ID"), this.function + 3);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }
}
