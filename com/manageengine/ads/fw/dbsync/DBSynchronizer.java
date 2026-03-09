package com.manageengine.ads.fw.dbsync;

import com.adventnet.taskengine.Task;
import com.adventnet.taskengine.TaskContext;
import com.adventnet.taskengine.TaskExecutionException;
import com.manageengine.ads.fw.api.RestAPI;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.security.SecurityManager;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.FeatureUtil;
import com.manageengine.ads.fw.version.VersionManager;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.Properties;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class DBSynchronizer implements Task {
   protected static Logger out = Logger.getLogger("ADSDBSyncLogger");
   protected static Subscriber subscriber;
   protected static Executor executor;
   protected static boolean republish = false;
   protected static Long parentProductID = null;
   public static boolean taskCompleted = true;
   protected static final Lock SYNCLOCK = new ReentrantLock();
   protected static Logger logger = Logger.getLogger("ADSLogger");

   public void executeTask(TaskContext taskContext) throws TaskExecutionException {
      try {
         this.synchronize();
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
      }
   }

   public void stopTask() {
   }

   public boolean setInstance() {
      try {
         parentProductID = CommonUtil.getProductId();
         republish = DBSyncModulesContainer.canRepublish();
         subscriber = DBSyncModulesContainer.getSubscriber();
         executor = DBSyncModulesContainer.getExecutor();
         return true;
      } catch (Exception var2) {
         out.log(Level.INFO, " ", (Throwable)var2);
         return false;
      }
   }

   public JSONArray synchronize(boolean... forcePublish) throws Exception {
      taskCompleted = false;
      JSONArray syncStatus = null;
      if (subscriber == null && !this.setInstance()) {
         out.log(Level.INFO, "Missing Subscription Configuration hence returning");
         return syncStatus;
      } else {
         int numberofEvents = 0;
         SYNCLOCK.lock();

         try {
            if (forcePublish.length > 0 && forcePublish[0]) {
               out.log(Level.INFO, "Force publish started");
               DBSyncModulesContainer.forcePublishModules();
            }

            if (FeatureUtil.isFeatureEnabled(CommonUtil.getProductId(), "BATCH_UPDATE")) {
               out.log(Level.INFO, "DBsync batch synchronize called");
               this.setInstance();
               syncStatus = dBSyncBatchSynchronize(forcePublish);
               subscriber.storeSubscriptionDetails();
            } else {
               syncStatus = dBSyncSynchorinze(forcePublish);
            }

            out.log(Level.INFO, "DBsync completed");
         } catch (Exception var5) {
            logger.log(Level.INFO, "Exception during dbSync", (Throwable)var5);
            throw var5;
         }

         return this.postSynchronize(syncStatus);
      }
   }

   protected JSONArray postSynchronize(JSONArray syncStatus) {
      SecurityManager.resetAllowedDomainValues();
      VersionManager.resetCachedProductVersion(null);
      taskCompleted = true;
      return syncStatus;
   }

   public static void syncWithSubscribers() {
      out.log(Level.INFO, "syncWithSubscribers");
      JSONArray productIds = DBSyncModulesContainer.getDistributionProductIds();

      for (int i = 0; i < productIds.length(); i++) {
         out.log(Level.INFO, productIds.toString());

         try {
            out.log(Level.INFO, "Inside Sync With Subscribers:" + productIds.getLong(i));
            RestAPI restAPI = new RestAPI();
            Properties properties = new Properties();
            restAPI.execute(productIds.getLong(i), "SYNC_NOW", properties);
         } catch (Exception var4) {
            out.log(Level.INFO, "DBSynchronizer:syncWithSubscribers:" + var4.getMessage());
         }
      }
   }

   public static JSONArray syncWithSubscribers(JSONObject settings) {
      JSONArray synchronizedProducts = new JSONArray();

      try {
         ADSResourceBundle resourceBundle = I18N.getInstance().getBundle();
         JSONArray productIds = DBSyncModulesContainer.getDistributionProductIds();
         if (settings.length() > 0) {
            JSONArray syncProductIds = new JSONArray();

            for (int i = 0; i < productIds.length(); i++) {
               String pid = productIds.optString(i, null);
               if (settings.has(pid) && settings.getBoolean(pid)) {
                  syncProductIds.put(productIds.getLong(i));
               }
            }

            if (syncProductIds.length() > 0) {
               productIds = syncProductIds;
            }
         }

         for (int ix = 0; ix < productIds.length(); ix++) {
            JSONObject products = new JSONObject();

            try {
               Long productId = productIds.getLong(ix);
               products.put("PRODUCT_NAME", CommonUtil.getProductDisplayName(productId));
               RestAPI restAPI = new RestAPI();
               Properties properties = new Properties();
               restAPI.execute(productId, "SYNC_NOW", properties);
               String responseText = restAPI.getResponseText();
               boolean syncStatus = false;
               if (responseText != null) {
                  syncStatus = true;
                  JSONArray syncStatusArray = new JSONArray(responseText);

                  for (int j = 0; j < syncStatusArray.length(); j++) {
                     JSONObject productStatus = syncStatusArray.getJSONObject(j);
                     if (productStatus.optString("FETCH_STATUS").equalsIgnoreCase("failure")
                        || productStatus.optString("EXEC_STATUS").equalsIgnoreCase("failure")) {
                        syncStatus = false;
                     }
                  }
               }

               products.put("STATUS", syncStatus);
            } catch (Exception var14) {
               out.log(Level.INFO, "Exception in DBSynchronizer:syncWithSubscribers:" + var14.getMessage());
               products.put("EXCEPTION", getStatusMessage(var14.getMessage(), resourceBundle));
            }

            synchronizedProducts.put(products);
         }
      } catch (Exception var15) {
         var15.printStackTrace();
      }

      return synchronizedProducts;
   }

   public static String getStatusMessage(String status, ADSResourceBundle resourceBundle) {
      String statusMessage = "";

      try {
         JSONObject sstatus = new JSONObject(status);
         String statusCode = sstatus.optString("ERROR_CODE", null);
         if (statusCode.equalsIgnoreCase("00000001")) {
            statusMessage = "ads.admin.integration_settings.sync_now.no_product_configured";
         } else if (statusCode.equalsIgnoreCase("00000002")) {
            statusMessage = "ads.admin.integration_settings.sync_now.service_unavailable";
         } else if (statusCode.equalsIgnoreCase("00000003")) {
            statusMessage = MessageFormat.format(
               resourceBundle.getString("ads.admin.integration_settings.sync_now.hskey_auth_failed"), CommonUtil.getParentAppDisplayName()
            );
         } else if (statusCode.equalsIgnoreCase("00000004")) {
            statusMessage = "ads.admin.integration_settings.sync_now.no_user_found";
         } else if (statusCode.equalsIgnoreCase("00000005")) {
            statusMessage = "ads.admin.integration_settings.sync_now.no_domain_access";
         } else if (statusCode.equalsIgnoreCase("00000006")) {
            statusMessage = MessageFormat.format(
               resourceBundle.getString("ads.admin.integration_settings.sync_now.api_not_found"), CommonUtil.getParentAppDisplayName()
            );
         } else if (statusCode.equalsIgnoreCase("00000007")) {
            statusMessage = "ads.admin.integration_settings.sync_now.invalid_params";
         } else if (statusCode.equalsIgnoreCase("00000008")) {
            statusMessage = "ads.admin.integration_settings.sync_now.user_not_authorized";
         } else if (statusCode.equalsIgnoreCase("00000009")) {
            statusMessage = "ads.admin.integration_settings.sync_now.api_not_authorized";
         } else if (statusCode.equalsIgnoreCase("00000010")) {
            statusMessage = "ads.admin.integration_settings.sync_now.domain_not_found";
         } else if (statusCode.equalsIgnoreCase("00000011")) {
            statusMessage = MessageFormat.format(
               resourceBundle.getString("ads.admin.integration_settings.sync_now.connection_problem"), CommonUtil.getParentAppDisplayName()
            );
         } else {
            statusMessage = MessageFormat.format(
               resourceBundle.getString("ads.admin.integration_settings.sync_now.unexpected_error"), CommonUtil.getParentAppSupportEmail(Locale.ENGLISH)
            );
         }
      } catch (Exception var5) {
         statusMessage = MessageFormat.format(
            resourceBundle.getString("ads.admin.integration_settings.sync_now.connection_problem"), CommonUtil.getParentAppDisplayName()
         );
      }

      return resourceBundle.getString(statusMessage);
   }

   private static JSONArray dBSyncBatchSynchronize(boolean... forcePublish) {
      JSONArray syncStatus = null;
      int batchEventsCount = 0;
      Long totalEventsCount = 0L;

      try {
         totalEventsCount = subscriber.getTotalEventsCount();
         if (totalEventsCount <= 0L) {
            do {
               syncStatus = subscriber.fetchEvents(forcePublish);
               batchEventsCount = subscriber.getBatchEventsCount();
               if (forcePublish != null && forcePublish.length > 0) {
                  forcePublish[0] = false;
               }
            } while (batchEventsCount >= DBSyncModulesContainer.batchSyncEventCount);
         }

         totalEventsCount = subscriber.getTotalEventsCount();
         int batchSyncEventCount = DBSyncModulesContainer.batchSyncEventCount;
         out.log(Level.INFO, "Inside batch Sync With Subscribers: total event count " + totalEventsCount);

         for (int e = 0; e < totalEventsCount; e += batchSyncEventCount) {
            JSONArray events = subscriber.getBatchEventsToExecute(e, batchSyncEventCount);
            if (DBSyncModulesContainer.getActiveSubscriberList().length() > 1) {
               events = new EventConflictResolver(events, true).getResolvedEvents();
            }

            executeEventData(events, syncStatus);
         }

         out.log(Level.INFO, "deleting temp events ");
         subscriber.deleteBatchEvents();
      } catch (Exception var10) {
         logger.log(Level.INFO, "Exception during dbSync batch sync", (Throwable)var10);
         throw var10;
      } finally {
         SYNCLOCK.unlock();
      }

      if (totalEventsCount > 0L) {
         syncWithSubscribers();
      }

      return syncStatus;
   }

   private static JSONArray dBSyncSynchorinze(boolean... forcePublish) {
      int numberofEvents = 0;
      JSONArray syncStatus = null;

      try {
         syncStatus = subscriber.fetchEvents(forcePublish);
         subscriber.sortEvents();
         JSONArray events = subscriber.getEventsToExecute();
         if (events != null) {
            numberofEvents = events.length();
         }

         if (DBSyncModulesContainer.getActiveSubscriberList().length() > 1) {
            events = new EventConflictResolver(events).getResolvedEvents();
         }

         out.log(Level.INFO, "Execute non batch update event data count value " + numberofEvents);
         executeEventData(events, syncStatus);
      } catch (Exception var7) {
         logger.log(Level.INFO, "Exception during dbSync", (Throwable)var7);
         throw var7;
      } finally {
         SYNCLOCK.unlock();
      }

      if (numberofEvents > 0) {
         syncWithSubscribers();
      }

      return syncStatus;
   }

   protected static void executeEventData(JSONArray events, JSONArray syncStatus) {
      JSONObject executionStatusObject = new JSONObject();
      if (events != null) {
         int numberofEvents = events.length();
         out.log(Level.INFO, "Number of dbsync events to be executed - {0}", numberofEvents);

         for (int i = 0; i < numberofEvents; i++) {
            JSONObject event = events.getJSONObject(i);
            String productId = String.valueOf(event.getLong("PRODUCT_ID"));
            JSONArray rows = event.getJSONArray("ROWS");

            try {
               if (rows != null) {
                  for (int j = 0; j < rows.length(); j++) {
                     JSONObject row = rows.getJSONObject(j);
                     if (executor.canExecute(row)) {
                        String executionResult = executor.execute(row);
                        if (!executionResult.equalsIgnoreCase("success")) {
                           JSONArray productExecErrorList = null;
                           if (executionStatusObject.has(productId)) {
                              productExecErrorList = executionStatusObject.getJSONArray(productId);
                           } else {
                              productExecErrorList = new JSONArray();
                              executionStatusObject.put(productId, productExecErrorList);
                           }

                           JSONObject rowDetails = new JSONObject();
                           rowDetails.put("ROW", row);
                           rowDetails.put("ERROR_MSG", executionResult);
                           productExecErrorList.put(rowDetails);
                        }
                     }
                  }
               }
            } catch (Exception var13) {
               out.log(Level.INFO, " ", (Throwable)var13);
            }

            if (republish) {
               event.put("PRODUCT_ID", parentProductID);
               DBSyncLogHandler.addEvent(DBSyncModulesContainer.getRepublishableEvent(event));
            }
         }

         subscriber.storeSubscriptionDetails();
         if (syncStatus != null) {
            for (int i = 0; i < syncStatus.length(); i++) {
               JSONObject productStatus = syncStatus.getJSONObject(i);
               String productId = productStatus.optString("PRODUCT_ID", null);
               if (executionStatusObject.has(productId)) {
                  productStatus.put("EXEC_STATUS", "failure");
                  productStatus.put("EXEC_ERROR", executionStatusObject.getJSONArray(productId));
               } else {
                  productStatus.put("EXEC_STATUS", "success");
               }
            }
         }
      }

      out.log(Level.INFO, "Events execution complete");
   }
}
