package com.adventnet.mfw.notification;

import com.adventnet.mfw.message.ListenerToFilter;
import com.adventnet.mfw.message.MessageFilter;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.mfw.message.Messenger;
import java.util.List;

public class SynchronousNotifierImpl implements Notifier {
   @Override
   public void notify(String topicName, Object message) {
      List messageListeners = Messenger.getSyncListenerToFilter(topicName);
      MessageListener listener = null;
      MessageFilter filter = null;

      for (int i = 0; i < messageListeners.size(); i++) {
         ListenerToFilter lisToFil = (ListenerToFilter)messageListeners.get(i);
         filter = lisToFil.getFilter();
         listener = lisToFil.getListener();
         if (filter == null || filter != null && filter.matches(message)) {
            try {
               listener.onMessage(message);
            } catch (Throwable var9) {
               if (!Boolean.parseBoolean(System.getProperty("ignore.notification.listener.exception", "false"))) {
                  throw var9;
               }

               var9.printStackTrace();
            }
         }
      }
   }
}
