package com.manageengine.ads.fw.service;

import com.adventnet.ds.query.Criteria;
import com.adventnet.mfw.service.Service;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.i18n.I18NUtil;
import com.manageengine.ads.fw.integration.IntegrationHandler;
import com.manageengine.ads.fw.service.util.ProductUniqueSeqGenerator;
import com.manageengine.ads.fw.ssl.HostVerifier;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.XMLHandler;
import java.net.InetAddress;
import java.net.URLEncoder;
import java.util.Iterator;
import java.util.Properties;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ADSProductIntegration implements Service {
   public static final int NOT_RUNNING = -1;
   public static final int RUNNING = 0;
   public static final int SUCCESS = 1;
   public static final int TIMEUP = 2;
   public static final int FAILED = 3;
   public static final int STARTER_THREAD = 1000;
   public static final int INTEGRATOR_THREAD = 2000;
   public static final int NORMAL_FLOW = 3000;
   public static JSONObject status = new JSONObject();
   private Properties params;
   private JSONArray products;
   private ExecutorService executorService;
   private static Logger logger = Logger.getLogger("ADSProductIntegration");

   public void create(DataObject dataObject) {
   }

   public void start() {
      this.executorService = Executors.newSingleThreadExecutor();
      this.executorService
         .execute(
            new Runnable() {
               @Override
               public void run() {
                  String AD360 = CommonUtil.getProductName();
                  ADSProductIntegration.logger.log(Level.INFO, " Product Integration Started...");
                  if (ADSProductIntegration.status == null) {
                     ADSProductIntegration.status = new JSONObject();
                  }

                  try {
                     String localHostName = InetAddress.getLocalHost().getHostName();
                     DataObject dataobject = CommonUtil.getPersistence().get("ADSProductDetails", (Criteria)null);
                     Iterator iterator = dataobject.getRows("ADSProductDetails");

                     while (iterator.hasNext()) {
                        Row r = (Row)iterator.next();
                        String host = (String)r.get("HOST");
                        if (host.equalsIgnoreCase("localhost")) {
                           String protocol = (String)r.get("PROTOCOL");
                           r.set("HOST", HostVerifier.getValidHostName(protocol, localHostName, (Integer)r.get("PORT"), (String)r.get("CONTEXT")));
                           dataobject.updateRow(r);
                        }
                     }

                     CommonUtil.getPersistence().update(dataobject);
                  } catch (Exception var14) {
                     var14.printStackTrace();
                  }

                  try {
                     ADSProductIntegration.this.params = new Properties();
                     ADSProductIntegration.this.params.put("INTEGRATED_PRODUCT_NAME", AD360);
                     ADSProductIntegration.this.params.put("UPDATE_TYPE", "update");
                     XMLHandler serverXml = new XMLHandler("server.xml");
                     JSONObject serverSettings = serverXml.getConnectionSettings();
                     String protocol = "TRUE".equalsIgnoreCase(serverSettings.optString("SSL", null)) ? "https" : "http";
                     int port = Integer.parseInt(
                        "TRUE".equalsIgnoreCase(serverSettings.optString("SSL", null))
                           ? serverSettings.optString("HTTPS", null)
                           : serverSettings.optString("HTTP", null)
                     );
                     ADSProductIntegration.this.params.put("PROTOCOL", protocol);
                     ADSProductIntegration.this.params.put("HOST", InetAddress.getLocalHost().getHostName());
                     ADSProductIntegration.this.params.put("PORT", port);
                     ADSProductIntegration.logger.log(Level.INFO, " AD360 Properties : " + ADSProductIntegration.this.params);
                     String integrationUrl = CommonUtil.getProductParamValue("PARENT_JUMPTO_URL");
                     String productActivationUrl = CommonUtil.getProductParamValue("PARENT_ACTIVATION_URL");
                     ADSProductIntegration.this.params.put("PARENT_APP", AD360);
                     ADSProductIntegration.this.params.put("PARENT_APP_SEQNO", ProductUniqueSeqGenerator.getCurrentSeqNumber());
                     ADSProductIntegration.this.params.put("SEQUENCE_ID", ProductUniqueSeqGenerator.getCurrentSeqNumber());
                     ADSProductIntegration.this.params.put("PARENT_APP_LOCALE", I18NUtil.getProductLocale());
                     ADSProductIntegration.this.params.put("USERNAME", "admin");
                     ADSProductIntegration.this.params.put("PASSWORD", "admin");
                     if (integrationUrl != null) {
                        ADSProductIntegration.this.params.put("PARENT_JUMPTO_URL", URLEncoder.encode(integrationUrl, "UTF-8"));
                     }

                     if (productActivationUrl != null) {
                        ADSProductIntegration.this.params.put("PARENT_ACTIVATION_URL", URLEncoder.encode(productActivationUrl, "UTF-8"));
                     }
                  } catch (Exception var12) {
                     ADSProductIntegration.logger.log(Level.INFO, " Exception in getting AD360 Properties : " + var12.getMessage());
                  }

                  ADSProductIntegration.logger.log(Level.INFO, " Getting Locally installed products");
                  ADSProductIntegration.this.products = IntegrationHandler.getLocallyHostedOtherProducts();
                  ADSProductIntegration.logger.log(Level.INFO, " Product List : " + ADSProductIntegration.this.products);
                  if (ADSProductIntegration.this.products == null) {
                     ADSProductIntegration.logger.log(Level.INFO, " No Products are locally installed ...");
                  } else {
                     ADSProductIntegration.logger.log(Level.INFO, " Products length : " + ADSProductIntegration.this.products.length());
                     ADSIntegrationThread[] starter = new ADSIntegrationThread[ADSProductIntegration.this.products.length()];
                     ADSIntegrationThread[] integrator = new ADSIntegrationThread[ADSProductIntegration.this.products.length()];

                     try {
                        ADSProductIntegration.logger.log(Level.INFO, " Begin Products Starter Threads");

                        for (int index = 0; index < ADSProductIntegration.this.products.length(); index++) {
                           JSONObject product = ADSProductIntegration.this.products.getJSONObject(index);
                           starter[index] = new ADSIntegrationThread(product, 1000, 30);
                           ADSProductIntegration.logger.log(Level.INFO, " Starter Thread started for " + product);
                        }

                        ADSProductIntegration.logger.log(Level.INFO, " Wait for Starter Threads to complete");
                        boolean isRunning = true;

                        while (isRunning) {
                           isRunning = false;

                           for (int var15 = 0; var15 < ADSProductIntegration.this.products.length(); var15++) {
                              if (ADSProductIntegration.this.products.get(var15) != JSONObject.NULL) {
                                 JSONObject product = ADSProductIntegration.this.products.getJSONObject(var15);
                                 if (ADSProductIntegration.getStatus(product.getLong("PRODUCT_ID")) == 1001) {
                                    ADSProductIntegration.logger.log(Level.INFO, " Product is up " + product);
                                    if (!product.getBoolean("IS_INTEGRATED") && CommonUtil.isProductActivated(product.getLong("PRODUCT_ID"))) {
                                       ADSProductIntegration.logger.log(Level.INFO, " Product is not integrated going to integrate");
                                       IntegrationHandler.syncProductSettings(ADSProductIntegration.this.params, product);
                                       Thread.sleep(2000L);
                                       integrator[var15] = new ADSIntegrationThread(product, 2000, 5);
                                       ADSProductIntegration.logger.log(Level.INFO, " Integration threads are started ...");
                                    } else {
                                       ADSProductIntegration.logger.log(Level.INFO, " Product is already integrated or not activated ...");
                                       ADSProductIntegration.setStatus(product.getLong("PRODUCT_ID"), 3000);
                                    }

                                    CommonUtil.storeProductDetails();
                                    ADSProductIntegration.logger.log(Level.INFO, " Removing the product from the list " + product);
                                    ADSProductIntegration.this.products.put(var15, JSONObject.NULL);
                                 } else if (ADSProductIntegration.getStatus(product.getLong("PRODUCT_ID")) == 1000
                                    || ADSProductIntegration.getStatus(product.getLong("PRODUCT_ID")) == 1002) {
                                    isRunning = true;
                                 }
                              }
                           }

                           Thread.sleep(1000L);
                        }

                        for (int var16 = 0; var16 < integrator.length; var16++) {
                           if (integrator[var16] != null) {
                              ADSProductIntegration.logger.log(Level.INFO, " Integrator is running in index " + var16);
                              integrator[var16].waitForThread();
                              ADSProductIntegration.logger.log(Level.INFO, " Thread completes its execution in index " + var16);
                           }
                        }

                        ADSProductIntegration.logger.log(Level.INFO, " ADSProductIntegration completed");
                     } catch (Exception var13) {
                        ADSProductIntegration.logger.log(Level.INFO, var13.getMessage());
                     }
                  }
               }
            }
         );
      this.executorService.shutdown();
   }

   public void stop() {
      try {
         this.executorService.shutdownNow();
      } catch (Exception var2) {
         var2.printStackTrace();
      }

      logger.log(Level.INFO, "ADSProductIntegration service stoped...");
   }

   public void destroy() {
      logger.log(Level.INFO, "ADSProductIntegration service destroyed...");
   }

   public static int getStatus(Long pId) throws Exception {
      return status.has(pId.toString()) ? status.getInt(pId.toString()) : -1;
   }

   public static void setStatus(Long pId, int s) {
      try {
         status.put(pId.toString(), s);
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }
}
