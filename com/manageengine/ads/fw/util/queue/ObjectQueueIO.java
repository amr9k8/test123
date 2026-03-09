package com.manageengine.ads.fw.util.queue;

import com.esotericsoftware.kryo.Kryo;
import com.esotericsoftware.kryo.Kryo.DefaultInstantiatorStrategy;
import com.esotericsoftware.kryo.io.Input;
import com.esotericsoftware.kryo.io.Output;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.objenesis.strategy.StdInstantiatorStrategy;

public class ObjectQueueIO {
   private static final Logger LOGGER = Logger.getLogger(ObjectQueueIO.class.getName());
   private static final Kryo KRYO_SERIALIZER = new Kryo();
   private static final Kryo KRYO_DESERIALIZER = new Kryo();
   private static final Lock SYNC_SERIALIZER = new ReentrantLock();
   private static final Lock SYNC_DESERIALIZER = new ReentrantLock();

   public static String dumpObjectStore(String overflowFileName, ObjectStore store) {
      String file = getTempFilePath(overflowFileName);
      if (!storeObjectInFile_KRYO(store, new File(file))) {
         LOGGER.log(Level.SEVERE, "Unable to store Object in file  {0}", file);
         return null;
      } else {
         return file;
      }
   }

   public static String dumpObjectStoreWOTimeStamp(String fileName, ObjectStore store) {
      if (!storeObjectInFile_KRYO(store, new File(fileName))) {
         LOGGER.log(Level.SEVERE, "Unable to store Object in file  {0}", fileName);
         return null;
      } else {
         return fileName;
      }
   }

   public static ObjectStore readObjectStore(File file) {
      return readObjectFromFile_KRYO(file);
   }

   private static boolean storeObjectInFile_KRYO(ObjectStore dataContainer, File file) {
      long time = System.currentTimeMillis();
      SYNC_SERIALIZER.lock();

      label198: {
         boolean var5;
         try (RandomAccessFile raf = new RandomAccessFile(file, "rw")) {
            Output output = new Output(new FileOutputStream(raf.getFD()), 4096);
            Throwable var7 = null;

            try {
               KRYO_SERIALIZER.writeObject(output, dataContainer);
               break label198;
            } catch (Throwable var45) {
               var7 = var45;
               throw var45;
            } finally {
               if (output != null) {
                  if (var7 != null) {
                     try {
                        output.close();
                     } catch (Throwable var44) {
                        var7.addSuppressed(var44);
                     }
                  } else {
                     output.close();
                  }
               }
            }
         } catch (Exception var49) {
            var5 = false;
         } finally {
            SYNC_SERIALIZER.unlock();
         }

         return var5;
      }

      LOGGER.log(Level.FINE, "Time taken to store object in file : {0}", System.currentTimeMillis() - time);
      return true;
   }

   private static ObjectStore readObjectFromFile_KRYO(File file) {
      long time = System.currentTimeMillis();
      SYNC_DESERIALIZER.lock();

      try (RandomAccessFile raf = new RandomAccessFile(file, "rw")) {
         Input input = new Input(new FileInputStream(raf.getFD()));
         Throwable var6 = null;

         try {
            return (ObjectStore)KRYO_DESERIALIZER.readObject(input, ObjectStore.class);
         } catch (Throwable var45) {
            var6 = var45;
            throw var45;
         } finally {
            if (input != null) {
               if (var6 != null) {
                  try {
                     input.close();
                  } catch (Throwable var44) {
                     var6.addSuppressed(var44);
                  }
               } else {
                  input.close();
               }
            }
         }
      } catch (Exception var49) {
         LOGGER.log(Level.SEVERE, "Exception while reading object from file kryo", (Throwable)var49);
      } finally {
         SYNC_DESERIALIZER.unlock();
      }

      LOGGER.log(Level.FINEST, "Time taken to read object in file : {0}", System.currentTimeMillis() - time);
      return null;
   }

   public static String getFileExtension(String absolutePath) {
      int index = indexOfExtension(absolutePath);
      return index == -1 ? "" : absolutePath.substring(index + 1);
   }

   public static String getFileNamewithoutExtension(String fileNameInput) {
      int index = indexOfExtension(fileNameInput);
      return index == -1 ? fileNameInput : fileNameInput.substring(0, index);
   }

   private static int indexOfExtension(String filename) {
      if (filename == null) {
         return -1;
      } else {
         int extensionPos = filename.lastIndexOf(46);
         int lastSeparator = filename.lastIndexOf(File.separator);
         return lastSeparator > extensionPos ? -1 : extensionPos;
      }
   }

   private static String getTempFilePath(String absolutePath) {
      String extension = getFileExtension(absolutePath);
      String fileName = getFileNamewithoutExtension(absolutePath);
      return fileName + "_" + System.nanoTime() + "." + extension;
   }

   public static boolean deleteFile(File file) {
      try {
         file.delete();
      } catch (Exception var2) {
      }

      return !file.exists();
   }

   static {
      KRYO_SERIALIZER.register(ObjectStore.class);
      KRYO_SERIALIZER.register(AtomicInteger.class);
      KRYO_SERIALIZER.register(AtomicLong.class);
      KRYO_SERIALIZER.setInstantiatorStrategy(new DefaultInstantiatorStrategy(new StdInstantiatorStrategy()));
      KRYO_DESERIALIZER.register(ObjectStore.class);
      KRYO_DESERIALIZER.register(AtomicInteger.class);
      KRYO_DESERIALIZER.register(AtomicLong.class);
      KRYO_SERIALIZER.setInstantiatorStrategy(new DefaultInstantiatorStrategy(new StdInstantiatorStrategy()));
   }
}
