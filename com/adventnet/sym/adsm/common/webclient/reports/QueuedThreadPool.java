package com.adventnet.sym.adsm.common.webclient.reports;

import java.security.SecureRandom;
import java.util.Hashtable;
import java.util.List;
import java.util.Vector;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

public class QueuedThreadPool {
   private List runableToRun = new Vector();
   private Hashtable runnableMap = new Hashtable();
   ThreadPoolExecutor tpExec;
   private QueuedThreadPool.ThreadPooler threadPooler;
   private Object objectLock = new Object();
   private SecureRandom ram = null;
   private boolean isThreadPoolStarted;
   private int noOfInstallation = 0;
   private int runnableCount = 0;
   private boolean actionCompleted = false;

   public QueuedThreadPool(ThreadPoolExecutor tpe) {
      this.tpExec = tpe;
      this.threadPooler = new QueuedThreadPool.ThreadPooler(this.tpExec);
      this.ram = new SecureRandom();
   }

   public void startThreadPool() {
      this.isThreadPoolStarted = true;
      this.threadPooler.start();
   }

   public boolean isThreadPoolStarted() {
      return this.isThreadPoolStarted;
   }

   public QueuedThreadPool(int threadPoolCount, int totalInstallationNo) {
      this.ram = new SecureRandom();
      this.noOfInstallation = totalInstallationNo;
      this.tpExec = new ThreadPoolExecutor(threadPoolCount, threadPoolCount, 10L, TimeUnit.SECONDS, new LinkedBlockingQueue<>());
      this.threadPooler = new QueuedThreadPool.ThreadPooler(this.tpExec);
      this.threadPooler.start();
   }

   public void shutDown() {
      this.threadPooler.stopThreadPooler();
      synchronized (this.objectLock) {
         this.objectLock.notifyAll();
      }
   }

   public long addJob(Runnable tr) {
      long val = -1L;
      synchronized (this.objectLock) {
         if (tr != null) {
            System.out.println("Testing");
            val = this.ram.nextLong();
            Long value = new Long(val);
            this.runableToRun.add(value);
            this.runnableMap.put(value, tr);
            this.objectLock.notifyAll();
         }

         return val;
      }
   }

   public void removeJob(long id) {
      this.runnableMap.remove(new Long(id));
   }

   public void removeAllJobs() {
      synchronized (this.objectLock) {
         int size = this.runableToRun.size();
         int n = size;

         while (n-- > 0) {
            this.runnableMap.remove(this.runableToRun.remove(n));
         }
      }
   }

   private Runnable getNextRunnable() throws InterruptedException {
      Runnable toRun = null;
      synchronized (this.objectLock) {
         if (this.runableToRun.size() > 0) {
            Long value = (Long)this.runableToRun.remove(0);
            toRun = (Runnable)this.runnableMap.remove(value);
         } else {
            this.objectLock.wait();
            if (this.runableToRun.size() > 0) {
               Long value = (Long)this.runableToRun.remove(0);
               toRun = (Runnable)this.runnableMap.remove(value);
            }
         }

         return toRun;
      }
   }

   public int countRunnable() {
      return this.runableToRun.size();
   }

   public class ThreadPooler extends Thread {
      private ThreadPoolExecutor tpe = null;
      private boolean stopThread = false;

      public ThreadPooler() {
      }

      public ThreadPooler(ThreadPoolExecutor tpe) {
         System.out.println("Thread pooler class");
         this.tpe = tpe;
      }

      @Override
      public void run() {
         while (!this.stopThread) {
            QueuedThreadPool.this.runnableCount++;
            System.out
               .println("The runnable Count is " + QueuedThreadPool.this.runnableCount + "The size of Hashtable is " + QueuedThreadPool.this.runnableMap.size());

            try {
               Runnable r = QueuedThreadPool.this.getNextRunnable();
               if (r != null) {
                  if (QueuedThreadPool.this.runnableCount == QueuedThreadPool.this.noOfInstallation) {
                     QueuedThreadPool.this.actionCompleted = true;
                  }

                  this.tpe.execute(r);
                  System.out.println("Exited from the runnable!!!!!!!!!!!!!!!!!!!!");
               }
            } catch (Exception var3) {
               var3.printStackTrace();
            }

            if (QueuedThreadPool.this.runnableCount == QueuedThreadPool.this.noOfInstallation) {
               try {
                  Thread.sleep(3000L);
                  System.out.println("runnable count equals total Installation count");
                  this.stopThreadPooler();
                  return;
               } catch (Exception var2) {
                  System.out.println("Exception in ThreadPooler");
                  var2.printStackTrace();
               }
            }
         }
      }

      public void stopThreadPooler() {
         this.tpe.shutdown();
         this.stopThread = true;
         QueuedThreadPool.this.actionCompleted = true;
         System.out.println("ThreadPoolExecutor Stopped");
      }

      public boolean isCompleted() {
         return QueuedThreadPool.this.actionCompleted;
      }
   }
}
