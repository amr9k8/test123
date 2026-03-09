package com.manageengine.ads.fw.util.queue;

import com.manageengine.ads.fw.util.queue.priority.Priority;
import com.manageengine.ads.fw.util.queue.priority.PriorityQueueEntry;
import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Objects;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.PriorityBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ObjectMessenger<T> implements Messenger<T> {
   private final Lock inLock = new ReentrantLock();
   private final Lock outLock = new ReentrantLock();
   private final ObjectStore<T> liveObjectStore;
   private final ObjectStore<T> deadObjectStore;
   private final AtomicBoolean stop_messenger = new AtomicBoolean(false);
   private final AtomicInteger main_waitingRequest = new AtomicInteger(0);
   private final ExecutorService memoryToDiskService;
   private final String overflowFileName;
   private final String newMemFileName;
   private final ExecutorService diskToMemService;
   private final ScheduledExecutorService wakeupService;
   private final ObjectMessenger<T>.DiskToMemoryLoader diskData;
   private final BlockingQueue<ObjectStore<T>> overflowQueue;
   private final PriorityBlockingQueue<PriorityQueueEntry<String>> diskFiles;
   private static final Logger LOGGER = Logger.getLogger(ObjectMessenger.class.getName());
   private final Condition waitCondn = this.outLock.newCondition();

   public ObjectMessenger(String fileDir, String fileName, int limit) {
      LOGGER.log(Level.FINE, "Started initializing the messenger");
      this.liveObjectStore = new ObjectStore(limit).init();
      this.deadObjectStore = new ObjectStore(limit).init();
      this.overflowFileName = Objects.requireNonNull(fileDir + File.separator + fileName);
      this.newMemFileName = Objects.requireNonNull(fileDir + File.separator + "MEMORYDUMP.dmp");
      this.diskFiles = new PriorityBlockingQueue<>();
      this.overflowQueue = new ArrayBlockingQueue<>(1);
      this.memoryToDiskService = Executors.newSingleThreadExecutor();
      this.diskToMemService = Executors.newSingleThreadExecutor();
      this.wakeupService = Executors.newSingleThreadScheduledExecutor();
      this.memoryToDiskService.execute(new ObjectMessenger.MemoryToDiskLoader(this.diskFiles, this.overflowQueue, this.stop_messenger));
      this.diskData = new ObjectMessenger.DiskToMemoryLoader(this.diskFiles, this.stop_messenger, this.deadObjectStore);
      final String fileName_woext = ObjectQueueIO.getFileNamewithoutExtension(fileName);
      final String file_ext = ObjectQueueIO.getFileExtension(fileName);
      File newMemFile = new File(this.newMemFileName);
      this.checkAndAdd(newMemFile, Priority.MEDIUM);

      try {
         Files.walkFileTree(Paths.get(fileDir), new SimpleFileVisitor<Path>() {
            public FileVisitResult visitFile(Path path, BasicFileAttributes attrs) throws IOException {
               if (Files.isRegularFile(path) && ObjectMessenger.this.accept(path.toFile(), fileName_woext, file_ext)) {
                  File file = path.toFile();
                  if (file.getName().startsWith("MEMORYDUMP_")) {
                     ObjectMessenger.this.addCachedFiles(file, Priority.MEDIUM);
                  } else {
                     ObjectMessenger.this.addCachedFiles(file, Priority.DEFAULT);
                  }
               }

               return FileVisitResult.CONTINUE;
            }

            // $VF: synthetic method
            // $VF: bridge method
            @Override
            public FileVisitResult visitFile(Object var1, BasicFileAttributes var2) throws IOException {
               return this.visitFile((Path)var1, var2);
            }
         });
      } catch (IOException var8) {
         LOGGER.log(Level.SEVERE, "Exception while initializing the messenger", (Throwable)var8);
      }

      this.diskToMemService.execute(this.diskData);
      this.wakeupService.scheduleAtFixedRate(new Runnable() {
         @Override
         public void run() {
            ObjectMessenger.this.diskData.wakeup();
         }
      }, 1L, 1L, TimeUnit.SECONDS);
      LOGGER.log(Level.FINE, "Messenger initialization completed");
   }

   private void checkAndAdd(File file, Priority priority) {
      if (file.exists()) {
         this.addCachedFiles(file, priority);
      }
   }

   private void addCachedFiles(File file, Priority priority) {
      try {
         LOGGER.log(Level.FINE, "Found cached file from disk  {0}", file);
         PriorityQueueEntry<String> entry = new PriorityQueueEntry<>(file.getAbsolutePath(), priority);
         this.diskFiles.add(entry);
         LOGGER.log(Level.FINE, "Successfully added Cachedfile in queue  {0}", file);
      } catch (Exception var4) {
         LOGGER.log(Level.SEVERE, "Exception while adding cached files", (Throwable)var4);
      }
   }

   private boolean accept(File file, String fileName_woext, String file_ext) {
      String fileName = file.getName();
      String localName = ObjectQueueIO.getFileNamewithoutExtension(fileName);
      String localextn = ObjectQueueIO.getFileExtension(fileName);
      boolean value = false;
      if (localName.startsWith(fileName_woext) || localName.startsWith("MEMORYDUMP_")) {
         if (file_ext != null && !file_ext.isEmpty()) {
            value = localextn.equals(file_ext);
         } else {
            value = localextn == null || localextn.isEmpty();
         }
      }

      return value;
   }

   @Override
   public boolean storeMessage(T data) {
      if (this.stop_messenger.get()) {
         return false;
      } else {
         try {
            this.inLock.lock();

            boolean status;
            try {
               if (!this.liveObjectStore.store(data)) {
                  this.outLock.lock();

                  try {
                     this.liveObjectStore.blockRead();
                  } finally {
                     this.outLock.unlock();
                  }

                  LOGGER.log(Level.FINE, "Overload in live memory going to store data in disk");
                  ObjectStore exp = this.liveObjectStore.copyAndReset();
                  this.overflowQueue.put(exp);
                  status = this.liveObjectStore.store(data);
                  this.liveObjectStore.allowRead();
               } else {
                  status = true;
               }
            } finally {
               this.inLock.unlock();
            }

            if (status && this.main_waitingRequest.get() > 0) {
               this.outLock.lock();

               try {
                  this.waitCondn.signal();
               } finally {
                  this.outLock.unlock();
               }
            }

            return status;
         } catch (Exception var21) {
            LOGGER.log(Level.SEVERE, "Exception while Storing message", (Throwable)var21);
            return false;
         }
      }
   }

   @Override
   public T getMessage() {
      if (this.stop_messenger.get()) {
         return null;
      } else {
         try {
            this.outLock.lock();

            T data;
            try {
               for (data = this.getAvailableData(); data == null && !this.stop_messenger.get(); data = this.getAvailableData()) {
                  if (this.isEmpty()) {
                     this.main_waitingRequest.incrementAndGet();
                     this.waitCondn.await();
                     this.main_waitingRequest.decrementAndGet();
                  }
               }
            } finally {
               this.outLock.unlock();
            }

            return data;
         } catch (Exception var6) {
            return null;
         }
      }
   }

   private T getAvailableData() {
      T data = this.deadObjectStore.take();
      if (data == null) {
         data = this.liveObjectStore.take();
      }

      return data;
   }

   @Override
   public void shutdown() {
      LOGGER.log(Level.FINE, "Shutdow call initiated in ByteMessenger");
      this.stop_messenger.set(true);
      this.diskData.commitAndClose();
      this.outLock.lock();

      try {
         this.waitCondn.signalAll();
         if (!this.liveObjectStore.isEmpty()) {
            ObjectQueueIO.dumpObjectStore(this.overflowFileName, this.liveObjectStore);
         }
      } finally {
         this.outLock.unlock();
      }

      ObjectStore store;
      while ((store = this.overflowQueue.poll()) != null) {
         ObjectQueueIO.dumpObjectStore(this.overflowFileName, store);
      }

      this.memoryToDiskService.shutdown();
      this.diskToMemService.shutdown();
      this.wakeupService.shutdown();
      LOGGER.log(Level.FINE, "Shutdown call process completed in ByteMessenger");
   }

   @Override
   public boolean isEmpty() {
      return this.liveObjectStore.isEmpty() && this.deadObjectStore.isEmpty();
   }

   @Override
   public int size() {
      return this.liveObjectStore.size() + this.deadObjectStore.size();
   }

   private class DiskToMemoryLoader implements Runnable {
      private final Lock overFLowLock = new ReentrantLock();
      private final Condition overFLowCondn = this.overFLowLock.newCondition();
      private final AtomicInteger disk_waitRequest = new AtomicInteger(0);
      private final PriorityBlockingQueue<PriorityQueueEntry<String>> files;
      private final AtomicBoolean stop_messenger;
      private final ObjectStore<T> deadObjectStore;

      public DiskToMemoryLoader(PriorityBlockingQueue<PriorityQueueEntry<String>> files, AtomicBoolean stop_messenger, ObjectStore deadObjectStore) {
         this.files = files;
         this.deadObjectStore = deadObjectStore;
         this.stop_messenger = stop_messenger;
      }

      public void commitAndClose() {
         this.overFLowLock.lock();

         try {
            this.deadObjectStore.blockBulkUpload();
            this.overFLowCondn.signalAll();
         } finally {
            this.overFLowLock.unlock();
         }

         if (!this.deadObjectStore.isEmpty()) {
            ObjectQueueIO.dumpObjectStoreWOTimeStamp(ObjectMessenger.this.newMemFileName, this.deadObjectStore);
         }
      }

      public void wakeup() {
         this.overFLowLock.lock();

         try {
            if (this.disk_waitRequest.get() > 0) {
               this.overFLowCondn.signalAll();
            }
         } finally {
            this.overFLowLock.unlock();
         }
      }

      @Override
      public void run() {
         while (!this.stop_messenger.get()) {
            try {
               PriorityQueueEntry<String> entry = this.files.take();
               String dmpFile = entry.getData();
               ObjectMessenger.LOGGER.log(Level.FINE, "Going to process cachedfile  {0}  remaining records {1}", new Object[]{dmpFile, this.files.size()});
               File file = new File(dmpFile);
               if (!file.exists()) {
                  ObjectMessenger.LOGGER.log(Level.SEVERE, "File Not found : {0}", file.getAbsolutePath());
               } else {
                  ObjectStore<T> dataContainer = ObjectQueueIO.readObjectStore(file);
                  if (dataContainer != null) {
                     do {
                        ObjectMessenger.this.outLock.lock();

                        boolean isEmpty;
                        try {
                           isEmpty = this.deadObjectStore.isEmpty();
                        } finally {
                           ObjectMessenger.this.outLock.unlock();
                        }

                        if (isEmpty) {
                           this.deadObjectStore.blockRead();
                           this.overFLowLock.lock();

                           boolean status;
                           try {
                              status = this.deadObjectStore.bulkReload(dataContainer);
                           } finally {
                              this.overFLowLock.unlock();
                           }

                           this.deadObjectStore.allowRead();
                           if (status) {
                              if (!ObjectQueueIO.deleteFile(file)) {
                                 ObjectMessenger.LOGGER.log(Level.SEVERE, "Unable to delete file : {0}", file.getName());
                              } else {
                                 ObjectMessenger.LOGGER.log(Level.FINE, "Successfully processed cachedfile  {0}", dmpFile);
                              }
                           }
                           break;
                        }

                        this.overFLowLock.lock();

                        try {
                           this.disk_waitRequest.incrementAndGet();
                           this.overFLowCondn.await();
                           this.disk_waitRequest.decrementAndGet();
                        } finally {
                           this.overFLowLock.unlock();
                        }
                     } while (!this.stop_messenger.get());
                  } else {
                     ObjectMessenger.LOGGER.log(Level.SEVERE, "Unable to read data from file : {0}", file.getAbsolutePath());
                     ObjectQueueIO.deleteFile(file);
                  }

                  if (ObjectMessenger.this.main_waitingRequest.get() > 0) {
                     ObjectMessenger.this.outLock.lock();

                     try {
                        ObjectMessenger.this.waitCondn.signalAll();
                     } finally {
                        ObjectMessenger.this.outLock.unlock();
                     }
                  }
               }
            } catch (Exception var34) {
               ObjectMessenger.LOGGER.log(Level.FINE, "Problem while processing disk to memory", (Throwable)var34);
            }
         }
      }
   }

   private class MemoryToDiskLoader implements Runnable {
      private final PriorityBlockingQueue<PriorityQueueEntry<String>> files;
      private final AtomicBoolean stop_messenger;
      private final BlockingQueue<ObjectStore<T>> overflow;

      public MemoryToDiskLoader(PriorityBlockingQueue<PriorityQueueEntry<String>> files, BlockingQueue<ObjectStore<T>> overflow, AtomicBoolean stop_messenger) {
         this.overflow = overflow;
         this.files = files;
         this.stop_messenger = stop_messenger;
      }

      @Override
      public void run() {
         while (!this.stop_messenger.get()) {
            try {
               ObjectStore store = this.overflow.take();
               ObjectMessenger.LOGGER.log(Level.FINE, "Going to process overflow buffer");
               String tempFile = ObjectQueueIO.dumpObjectStore(ObjectMessenger.this.overflowFileName, store);
               if (tempFile != null) {
                  ObjectMessenger.LOGGER.log(Level.FINE, "Successfully stored data in disk file {0}", tempFile);
                  PriorityQueueEntry<String> entry = new PriorityQueueEntry<>(tempFile, Priority.DEFAULT);
                  this.files.put(entry);
               }
            } catch (Exception var4) {
               ObjectMessenger.LOGGER.log(Level.FINE, "Problem while processing dump", (Throwable)var4);
            }
         }
      }
   }
}
