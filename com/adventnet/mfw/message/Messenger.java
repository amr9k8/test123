package com.adventnet.mfw.message;

import com.adventnet.mfw.notification.AsynchronousNotifierImpl;
import com.adventnet.mfw.notification.Notifier;
import com.adventnet.mfw.notification.SynchronousNotifierImpl;
import com.adventnet.mfw.threadpool.ThreadPoolException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class Messenger {
   /** @deprecated */
   public static final String SERVER_STARTUP_NOTIFICATION = "startupNotification";
   /** @deprecated */
   public static final String SERVER_SHUTDOWN_NOTIFICATION = "SERVER_SHUTDOWN_NOTIFICATION";
   private static final Logger LOG = Logger.getLogger(Messenger.class.getName());
   private static HashMap asyncSubMap = new HashMap();
   private static HashMap syncSubMap = new HashMap();
   private static Notifier syncNotifier;
   private static Notifier asyncNotifier;
   private static LinkedHashMap<String, Long> moduleVsTimeTaken = new LinkedHashMap<>();

   public static LinkedHashMap<String, Long> getModuleVsTimeTaken() {
      return moduleVsTimeTaken;
   }

   public static void setModuleVsTimeTaken(String module, long time) {
      moduleVsTimeTaken.put(module, time);
   }

   public static void initializeNotifiers(boolean sync) throws ThreadPoolException {
      asyncNotifier = (Notifier)(asyncNotifier == null && !sync ? new AsynchronousNotifierImpl() : asyncNotifier);
      syncNotifier = (Notifier)(syncNotifier == null && sync ? new SynchronousNotifierImpl() : syncNotifier);
   }

   public static void publish(String topic, Object obj) throws Exception {
      if (hasListener()) {
         if (hasListener(topic, false)) {
            asyncNotifier.notify(topic, obj);
         }

         if (hasListener(topic, true)) {
            syncNotifier.notify(topic, obj);
         }
      }
   }

   public static synchronized void subscribe(String topic, MessageListener listener, boolean sync, MessageFilter filter) throws Exception {
      initializeNotifiers(sync);
      if (sync && topic.equals(Messenger.Topics.COMMIT_TOPIC.get())) {
         throw new IllegalArgumentException("CommitTopic always has to be asynchronous");
      } else {
         HashMap toOperate = syncSubMap;
         if (!sync) {
            toOperate = asyncSubMap;
         }

         ArrayList listenersList = (ArrayList)toOperate.get(topic);
         if (listenersList == null) {
            listenersList = new ArrayList();
         }

         listenersList.add(new ListenerToFilter(listener, filter));
         toOperate.put(topic, listenersList);
         LOG.log(Level.FINEST, "Subscribers list {0}", toOperate);
      }
   }

   public static synchronized void unsubscribe(String topic, MessageListener listener) throws Exception {
      unsubscribe(topic, listener, true);
      unsubscribe(topic, listener, false);
   }

   public static synchronized void unsubscribe(String topic, MessageListener listener, boolean sync) throws Exception {
      if (sync) {
         ArrayList syncListenerList = (ArrayList)syncSubMap.get(topic);
         if (syncListenerList != null) {
            for (int i = 0; i < syncListenerList.size(); i++) {
               ListenerToFilter lisToFil = (ListenerToFilter)syncListenerList.get(i);
               MessageListener lis = lisToFil.getListener();
               if (lis.equals(listener)) {
                  syncListenerList.remove(i);
               }
            }
         }
      } else {
         ArrayList asyncListenerList = (ArrayList)asyncSubMap.get(topic);
         if (asyncListenerList != null) {
            for (int ix = 0; ix < asyncListenerList.size(); ix++) {
               ListenerToFilter lisToFil = (ListenerToFilter)asyncListenerList.get(ix);
               MessageListener lis = lisToFil.getListener();
               if (lis.equals(listener)) {
                  asyncListenerList.remove(ix);
               }
            }
         }
      }
   }

   public static List getListners(String topic, Object obj) {
      if (topic != null && obj != null) {
         List suscribers = (ArrayList)syncSubMap.get(topic);
         if (suscribers == null) {
            return Collections.EMPTY_LIST;
         } else {
            ArrayList listeners = new ArrayList();

            for (int i = 0; i < suscribers.size(); i++) {
               ListenerToFilter temp = (ListenerToFilter)suscribers.get(i);
               if (temp.getFilter() == null || temp.getFilter().matches(obj)) {
                  listeners.add(temp.getListener());
               }
            }

            return listeners;
         }
      } else {
         throw new IllegalArgumentException("Topic/Obj cannot be null");
      }
   }

   public static List getSyncListenerToFilter(String topic) {
      if (topic == null) {
         throw new IllegalArgumentException("Topic/Obj cannot be null");
      } else {
         return (List)(hasListener(topic, true) ? (ArrayList)syncSubMap.get(topic) : Collections.EMPTY_LIST);
      }
   }

   public static List getAsyncListenerToFilter(String topic) {
      if (topic == null) {
         throw new IllegalArgumentException("Topic/Obj cannot be null");
      } else {
         return (List)(hasListener(topic, false) ? (ArrayList)asyncSubMap.get(topic) : Collections.EMPTY_LIST);
      }
   }

   public static Boolean hasListener(String topicName, boolean sync) {
      return sync ? syncSubMap.containsKey(topicName) : asyncSubMap.containsKey(topicName);
   }

   public static Boolean hasListener() {
      return !syncSubMap.isEmpty() || !asyncSubMap.isEmpty();
   }

   public static enum Topics {
      SERVER_STARTUP_TOPIC("StartupNotification"),
      SERVER_SHUTDOWN_TOPIC("ServerShutdownNotification"),
      COMMIT_TOPIC("CommitTopic"),
      PERSISTENCE_TOPIC("PersistenceTopic"),
      DATAMODEL_TOPIC("DataModelTopic");

      private String topicName;

      private Topics(String name) {
         this.topicName = name;
      }

      public String get() {
         return this.topicName;
      }
   }
}
