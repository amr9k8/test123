package com.adventnet.mfw.notification;

import com.adventnet.mfw.message.ListenerToFilter;
import com.adventnet.mfw.message.MessageAggregator;
import com.adventnet.mfw.message.MessageFilter;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.mfw.threadpool.ThreadPoolException;
import com.adventnet.mfw.threadpool.ThreadPoolManager;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.OperationInfo;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.RollbackException;
import javax.transaction.Synchronization;
import javax.transaction.SystemException;
import javax.transaction.Transaction;

public class CommitNotifier implements Synchronization {
   private static Logger out = Logger.getLogger(CommitNotifier.class.getName());
   private static Map<Transaction, MessageAggregator> messageAggregatorMap;
   private static CommitNotifier commitNotifier;

   private CommitNotifier() throws ThreadPoolException {
   }

   public static CommitNotifier getInstance() throws ThreadPoolException {
      if (commitNotifier == null) {
         commitNotifier = new CommitNotifier();
      }

      return commitNotifier;
   }

   protected void addAndNotifyMessage(Object message) throws SystemException, ThreadPoolException {
      Transaction transaction = DataAccess.getTransactionManager().getTransaction();
      MessageAggregator messageAggregator = this.getMessageAggregatorForCurrentTransaction(transaction);
      messageAggregator.addMessage(message);
   }

   private MessageAggregator getMessageAggregatorForCurrentTransaction(Transaction transaction) {
      if (messageAggregatorMap == null) {
         messageAggregatorMap = new HashMap<>();
      }

      MessageAggregator messageAggregator = null;
      if (messageAggregatorMap.containsKey(transaction)) {
         messageAggregator = messageAggregatorMap.get(transaction);
      }

      synchronized (messageAggregatorMap) {
         if (messageAggregator == null) {
            try {
               this.registerTransaction(transaction);
               messageAggregator = new MessageAggregator();
            } catch (RollbackException | SystemException | ThreadPoolException | IllegalStateException var6) {
               out.log(Level.SEVERE, "Exception occured while creating aggregator for transaction", (Throwable)var6);
            }

            messageAggregatorMap.put(transaction, messageAggregator);
         }

         return messageAggregator;
      }
   }

   private void registerTransaction(Transaction transaction) throws IllegalStateException, RollbackException, SystemException, ThreadPoolException {
      transaction.registerSynchronization(this);
   }

   private void remove(Transaction transaction) {
      synchronized (messageAggregatorMap) {
         messageAggregatorMap.remove(transaction);
      }
   }

   private void notify(Object message) throws ThreadPoolException {
      List<ListenerToFilter> messageListeners = Messenger.getAsyncListenerToFilter(Messenger.Topics.COMMIT_TOPIC.get());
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

                  try {
                     ThreadPoolManager.getInstance().submit("Notification Processor", task);
                  } catch (ThreadPoolException var6) {
                     CommitNotifier.out.log(Level.SEVERE, "Exception while processing commit notification asynchronously");
                  }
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

   public void afterCompletion(int status) {
      Transaction transaction = null;

      try {
         if (status == 3) {
            transaction = DataAccess.getTransactionManager().getTransaction();
            MessageAggregator messageAggregator = messageAggregatorMap.get(transaction);
            ArrayList<OperationInfo> operationInfos = (ArrayList<OperationInfo>)messageAggregator.getMessage();
            if (operationInfos != null) {
               this.sendNotification(operationInfos);
            }
         }
      } catch (Exception var8) {
         out.log(Level.SEVERE, "Exception occured while publishing message to NotificationTopic", (Throwable)var8);
      } finally {
         this.remove(transaction);
      }
   }

   private void sendNotification(Serializable obj) throws Exception {
      if (obj != null) {
         List<OperationInfo> opInfos = (ArrayList)obj;
         this.notify(opInfos);
      }
   }

   public void beforeCompletion() {
   }
}
