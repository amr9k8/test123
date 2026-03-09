package com.zoho.waf.agent.listener;

import com.zoho.waf.util.function.BiConsumerWithException;
import com.zoho.waf.util.json.JSONFactory;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class ConfigurationListenerManager {
   private static final Logger LOGGER = Logger.getLogger(ConfigurationListenerManager.class.getName());
   private static Map<ConfigType, List<BiConsumerWithException<ConfigType, JSONObject>>> configTypeVsListeners = new HashMap<>();
   private static final int LISTENER_LIMIT = 70;
   private static int listenerCount = 0;

   public static void addListener(ConfigType key, BiConsumerWithException<ConfigType, JSONObject> listener) {
      checkListenerLimitation();
      isValidConfigurationType(key);
      isValidListener(listener);
      populateListener(key, listener);
   }

   public static void addListener(Set<ConfigType> keys, BiConsumerWithException<ConfigType, JSONObject> listener) {
      checkListenerLimitation();
      isValidListener(listener);
      isValidConfigurationTypes(keys);

      for (ConfigType key : keys) {
         if (key == null) {
            LOGGER.log(Level.SEVERE, "key is null");
         } else {
            populateListener(key, listener);
         }
      }
   }

   public static void addListeners(ConfigType key, List<BiConsumerWithException<ConfigType, JSONObject>> listeners) {
      checkListenerLimitation();
      isValidConfigurationType(key);
      isValidListeners(listeners);

      for (BiConsumerWithException<ConfigType, JSONObject> listener : listeners) {
         if (listener == null) {
            LOGGER.log(Level.SEVERE, "listener is null");
         } else {
            populateListener(key, listener);
         }
      }
   }

   public static boolean removeListenerForKey(ConfigType key, BiConsumerWithException<ConfigType, JSONObject> listener) {
      isValidConfigurationType(key);
      isValidListener(listener);
      List<BiConsumerWithException<ConfigType, JSONObject>> listeners = configTypeVsListeners.get(key);
      if (listeners != null && !listeners.isEmpty()) {
         boolean status = listeners.remove(listener);
         if (status) {
            listenerCount--;
         }

         return status;
      } else {
         return false;
      }
   }

   private static void populateListener(ConfigType key, BiConsumerWithException<ConfigType, JSONObject> listener) {
      List<BiConsumerWithException<ConfigType, JSONObject>> listeners = configTypeVsListeners.get(key);
      if (listeners == null || listeners.isEmpty()) {
         listeners = new ArrayList<>();
         configTypeVsListeners.put(key, listeners);
      }

      if (!listeners.contains(listener)) {
         checkListenerLimitation();
         listeners.add(listener);
         listenerCount++;
      }
   }

   private static boolean notify(ConfigType key, JSONObject value) {
      List<BiConsumerWithException<ConfigType, JSONObject>> listeners = configTypeVsListeners.get(key);
      if (listeners != null && !listeners.isEmpty()) {
         for (BiConsumerWithException<ConfigType, JSONObject> listener : listeners) {
            try {
               listener.accept(key, value);
            } catch (Exception var6) {
               LOGGER.log(
                  Level.SEVERE, "Exception occured while notifying, for key " + key + " and value " + value + "with listener " + listener, (Throwable)var6
               );
               return false;
            }
         }

         return true;
      } else {
         LOGGER.log(Level.FINEST, "No listeners found for the given key : ", key.name());
         return false;
      }
   }

   public static boolean parseDataToNotify(String data) {
      JSONArray dataObj = null;

      try {
         dataObj = JSONFactory.library().desJSONArray(data);
      } catch (IOException var4) {
         LOGGER.log(Level.SEVERE, "Parsing data failed with exception:{0}", var4.getMessage());
         return false;
      }

      for (JSONObject notificationData : dataObj) {
         if (!notifyData(notificationData)) {
            return false;
         }
      }

      return true;
   }

   public static boolean notifyData(JSONObject notificationData) {
      String keyString = notificationData.optString("key");
      ConfigType key = null;

      try {
         key = ConfigType.valueOf(keyString);
      } catch (IllegalArgumentException var6) {
         LOGGER.log(Level.SEVERE, "Invalid Config Type, key : " + keyString, (Throwable)var6);
         return false;
      }

      for (JSONObject value : notificationData.optJSONArray("data")) {
         if (!notify(key, value)) {
            return false;
         }
      }

      return true;
   }

   private static void checkListenerLimitation() {
      if (listenerCount >= 70) {
         LOGGER.log(Level.SEVERE, "Listener limit ({0}) has been reached, cannot add more listeners", 70);
         throw new IllegalStateException("Listener limit has been reached");
      }
   }

   private static void isValidConfigurationType(ConfigType configurationType) {
      if (configurationType == null) {
         throw new IllegalArgumentException("Configuration Type is null");
      }
   }

   private static void isValidListener(BiConsumerWithException<ConfigType, JSONObject> listener) {
      if (listener == null) {
         throw new IllegalArgumentException("listener is null");
      }
   }

   private static void isValidConfigurationTypes(Set<ConfigType> configurationTypes) {
      if (configurationTypes == null) {
         throw new IllegalArgumentException("Configuration types set is null");
      } else if (configurationTypes.isEmpty()) {
         throw new IllegalArgumentException("Configuration types set is null");
      }
   }

   private static void isValidListeners(List<BiConsumerWithException<ConfigType, JSONObject>> listeners) {
      if (listeners == null) {
         throw new IllegalArgumentException("listeners list is null");
      } else if (listeners.isEmpty()) {
         throw new IllegalArgumentException("listeners list is empty");
      }
   }
}
