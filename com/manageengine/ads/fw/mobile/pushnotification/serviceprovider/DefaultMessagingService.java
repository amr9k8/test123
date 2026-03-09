package com.manageengine.ads.fw.mobile.pushnotification.serviceprovider;

import com.manageengine.ads.fw.mobile.mpns.ApnsClientProvider;
import com.manageengine.ads.fw.mobile.mpns.PNHandler;
import com.manageengine.ads.fw.mobile.mpns.PNInterface;
import com.manageengine.ads.fw.mobile.pushnotification.PNServiceProviderInterface;
import com.manageengine.ads.fw.mobile.pushnotification.PushNotificationConstants;
import java.io.IOException;
import java.util.Iterator;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class DefaultMessagingService implements PNServiceProviderInterface, PushNotificationConstants {
   private static Logger logger = Logger.getLogger("ADSLogger");

   @Override
   public String sendSingleMsgNotification(JSONObject platformBasedDataObject, JSONObject messageBody, int deviceCount, String machineDomainNames) throws Exception {
      JSONObject notificationStatus = new JSONObject();
      JSONObject responseBody = new JSONObject();
      String platformkey = "";
      Iterator notificationObjIterator = platformBasedDataObject.keys();
      notificationStatus.put("STATUS", "ERROR_CODE:70050A");
      JSONArray deviceToken = null;

      while (notificationObjIterator.hasNext()) {
         try {
            platformkey = (String)notificationObjIterator.next();
            JSONObject configData = PNHandler.fetchKeys(platformkey);
            if (configData != null) {
               String providerClass = (String)configData.get("MPNS_IMPL_CLASS");
               deviceToken = (JSONArray)platformBasedDataObject.get(platformkey);
               PNHandler.getThreadLimit(configData);
               PNInterface a = PNHandler.getPushNotificationInstance(providerClass);
               JSONObject DevicePNstatus = a.sendNotification(deviceToken, messageBody, configData);
               JSONObject failureDevices = DevicePNstatus.getJSONObject("FAILURE_DEVICES");
               responseBody.put(platformkey, DevicePNstatus);
               notificationStatus.put(platformkey, "SUCCESS");
               notificationStatus.put("STATUS", "SUCCESS");
            } else {
               notificationStatus.put(platformkey, "ERROR_CODE:70050A");
            }
         } catch (ApnsClientProvider.KeystoreException var15) {
            notificationStatus.put(platformkey, "ERROR_CODE:70050CF");
            logger.log(Level.INFO, " ", (Throwable)var15);
         } catch (ApnsClientProvider.CommunicationException var16) {
            notificationStatus.put(platformkey, "ERROR_CODE:70050PF");
            logger.log(Level.INFO, " ", (Throwable)var16);
         } catch (ExecutionException var17) {
            notificationStatus.put(platformkey, "ERROR_CODE:70050PF");
            logger.log(Level.INFO, " ", (Throwable)var17);
         } catch (IOException var18) {
            notificationStatus.put(platformkey, "ERROR_CODE:70050PF");
            logger.log(Level.INFO, " ", (Throwable)var18);
         } catch (Exception var19) {
            notificationStatus.put(platformkey, "ERROR_CODE:70050A");
            logger.log(Level.INFO, " ", (Throwable)var19);
         }
      }

      responseBody.put("STATUS_BLOCK", notificationStatus);
      return responseBody.toString();
   }

   @Override
   public String sendPerDeviceMsgNotification(JSONObject platformBasedDataObject, int deviceCount, String machineDomainNames) throws Exception {
      JSONObject notificationStatus = new JSONObject();
      JSONObject responseBody = new JSONObject();
      String platformkey = "";
      Iterator notificationObjIterator = platformBasedDataObject.keys();
      notificationStatus.put("STATUS", "ERROR_CODE:70050A");
      JSONArray deviceToken = null;
      JSONObject messageBody = new JSONObject();

      while (notificationObjIterator.hasNext()) {
         try {
            platformkey = (String)notificationObjIterator.next();
            JSONObject configData = PNHandler.fetchKeys(platformkey);
            if (configData != null) {
               String providerClass = configData.get("MPNS_IMPL_CLASS") + "";
               deviceToken = (JSONArray)platformBasedDataObject.get(platformkey);
               PNHandler.getThreadLimit(configData);
               configData.put("THREAD_POOL_SIZE", configData.getInt("THREAD_POOL_SIZE") * 2);
               configData.put("DEVICE_TOKEN_LIMIT", "1");
               PNInterface a = PNHandler.getPushNotificationInstance(providerClass);
               JSONObject DevicePNstatus = a.sendNotification(deviceToken, messageBody, configData);
               JSONObject failureDevices = DevicePNstatus.getJSONObject("FAILURE_DEVICES");
               responseBody.put(platformkey, DevicePNstatus);
               notificationStatus.put(platformkey, "SUCCESS");
               notificationStatus.put("STATUS", "SUCCESS");
            } else {
               notificationStatus.put(platformkey, "ERROR_CODE:70050A");
            }
         } catch (ApnsClientProvider.KeystoreException var15) {
            notificationStatus.put(platformkey, "ERROR_CODE:70050CF");
            logger.log(Level.INFO, " ", (Throwable)var15);
         } catch (ApnsClientProvider.CommunicationException var16) {
            notificationStatus.put(platformkey, "ERROR_CODE:70050PF");
            logger.log(Level.INFO, " ", (Throwable)var16);
         } catch (ExecutionException var17) {
            notificationStatus.put(platformkey, "ERROR_CODE:70050PF");
            logger.log(Level.INFO, " ", (Throwable)var17);
         } catch (IOException var18) {
            notificationStatus.put(platformkey, "ERROR_CODE:70050PF");
            logger.log(Level.INFO, " ", (Throwable)var18);
         } catch (Exception var19) {
            notificationStatus.put(platformkey, "ERROR_CODE:70050A");
            logger.log(Level.INFO, " ", (Throwable)var19);
         }
      }

      responseBody.put("STATUS_BLOCK", notificationStatus);
      return responseBody.toString();
   }
}
