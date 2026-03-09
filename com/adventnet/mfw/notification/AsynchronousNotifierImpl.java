package com.adventnet.mfw.notification;

import com.adventnet.mfw.message.ListenerToFilter;
import com.adventnet.mfw.message.MessageFilter;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.mfw.threadpool.ThreadPoolException;
import com.adventnet.mfw.threadpool.ThreadPoolManager;
import com.adventnet.persistence.PersistenceInitializer;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.function.Consumer;

public class AsynchronousNotifierImpl implements Notifier {
   ThreadPoolExecutor executor;

   public AsynchronousNotifierImpl(ThreadPoolExecutor threadPoolExecutor) {
      this.executor = threadPoolExecutor;
   }

   public AsynchronousNotifierImpl() throws ThreadPoolException {
      Properties asyncPoolProps = PersistenceInitializer.getConfigurationProps("AsynchronousNotifier");
      Integer poolSize = asyncPoolProps != null && asyncPoolProps.getProperty("PoolSize") != null
         ? Integer.parseInt(asyncPoolProps.getProperty("PoolSize"))
         : 10;
      Integer maxPoolSize = asyncPoolProps != null && asyncPoolProps.getProperty("MaxPoolSize") != null
         ? Integer.parseInt(asyncPoolProps.getProperty("MaxPoolSize"))
         : 10;
      Long aliveTime = asyncPoolProps != null && asyncPoolProps.getProperty("AliveTime") != null
         ? Long.parseLong(asyncPoolProps.getProperty("AliveTime"))
         : null;
      Integer queueSize = asyncPoolProps != null && asyncPoolProps.getProperty("QueueSize") != null
         ? Integer.parseInt(asyncPoolProps.getProperty("QueueSize"))
         : null;
      if (asyncPoolProps != null) {
         this.executor = ThreadPoolManager.getInstance().createThreadPoolExecutor("Notification Processor", poolSize, maxPoolSize, aliveTime, queueSize);
      } else {
         this.executor = ThreadPoolManager.getInstance().createDefaultExecutor("Notification Processor");
      }
   }

   @Override
   public void notify(String topicName, Object message) {
      if (topicName.equals(Messenger.Topics.COMMIT_TOPIC.get())) {
         try {
            CommitNotifier commitNotifier = CommitNotifier.getInstance();
            commitNotifier.addAndNotifyMessage(message);
         } catch (Exception var4) {
            throw new RuntimeException("Exception while adding message to CommitTopic - " + var4);
         }
      } else {
         this.notifyAsync(topicName, message);
      }
   }

   private void notifyAsync(String topicName, Object message) {
      List<ListenerToFilter> messageListeners = Messenger.getAsyncListenerToFilter(topicName);
      if (messageListeners != null) {
         final Object publishObject = message;
         messageListeners.forEach(new Consumer<ListenerToFilter>() {
            public void accept(ListenerToFilter lisToFil) {
               MessageListener ml = lisToFil.getListener();
               MessageFilter filter = lisToFil.getFilter();
               if (filter == null || filter != null && filter.matches(publishObject)) {
                  Runnable task = () -> {
                     ml.onMessage(publishObject);
                  };
                  AsynchronousNotifierImpl.this.executor.submit(task);
               }
            }

            // $VF: synthetic method
            // $VF: bridge method
            @Override
            public void accept(Object var1) {
               this.accept((ListenerToFilter)var1);
            }
         });
      }
   }
}
