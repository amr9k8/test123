package com.zoho.mickey.server.readonly;

import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.mfw.message.MessageListener;
import com.adventnet.mfw.message.Messenger;
import com.adventnet.mfw.modulestartup.ModuleStartStopProcessor;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.mickey.MEHelper;
import com.zoho.mickey.ds.Record;
import com.zoho.mickey.ds.Records;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;
import net.openhft.chronicle.queue.ExcerptTailer;
import net.openhft.chronicle.queue.RollCycles;
import net.openhft.chronicle.queue.impl.RollingResourcesCache;
import net.openhft.chronicle.queue.impl.RollingResourcesCache.Resource;
import net.openhft.chronicle.queue.impl.single.SingleChronicleQueue;
import net.openhft.chronicle.queue.impl.single.SingleChronicleQueueBuilder;
import net.openhft.chronicle.wire.DocumentContext;
import org.json.JSONObject;

public class ROProcess implements ModuleStartStopProcessor {
   private static final Logger LOGGER = Logger.getLogger(ROProcess.class.getName());
   protected Thread readThread = null;
   private Path ro_path = Paths.get(AppResources.SERVER_HOME, "ro_data");
   private DataUpdater updateData;
   private boolean isServerStarted = false;

   public void initialize() throws Exception {
      ROUtil.getROConfig();
      if (!MEHelper.isServerReadOnly()) {
         LOGGER.info("going to subscribe to startup notification!!");
         Messenger.subscribe("startupNotification", new ROProcess.StartUpListener(), true, null);
      } else {
         System.setProperty("ignore.scheduler", "true");
      }
   }

   public void preStartProcess() throws Exception {
   }

   public void postStartProcess() throws Exception {
      this.readThread = new ROProcess.ReadAndExecuteTask();
      this.readThread.setName("ReadQueue");
      this.readThread.start();
   }

   public void stopProcess() throws Exception {
      if (!Objects.isNull(this.readThread)) {
         this.readThread.interrupt();
      }
   }

   private HttpDataSender.STATUS pushDataToDB(DataMarshall myData) {
      try {
         if (MEHelper.isServerReadOnly()) {
            return HttpDataSender.getInstance().sendData(myData);
         } else {
            if (this.updateData == null) {
               while (!this.isServerStarted) {
                  LOGGER.log(Level.INFO, "waiting for server startup!!");
                  Thread.sleep(1000L);
               }

               LOGGER.log(Level.INFO, "Server started successfully!!");
               this.updateData = this.getDataUpdaterInstance();
            }

            LOGGER.log(Level.INFO, "writing audit data in to database");
            this.updateData.writeData(myData.getKey(), new JSONObject(myData.getValue()));
            return HttpDataSender.STATUS.UPDATED;
         }
      } catch (Exception var3) {
         LOGGER.log(Level.WARNING, "exception while adding audit data in to DB :: ", (Throwable)var3);
         return HttpDataSender.STATUS.UPDATE_FAILED;
      }
   }

   protected DataUpdater getDataUpdaterInstance() throws MetaDataException {
      return new DataUpdater();
   }

   private class ReadAndExecuteTask extends Thread {
      private SingleChronicleQueue readQueue = SingleChronicleQueueBuilder.binary(ROProcess.this.ro_path).rollCycle(RollCycles.HOURLY).build();

      private ReadAndExecuteTask() {
      }

      @Override
      public void run() {
         try {
            this.readAndReplay();
         } catch (Exception var2) {
            ROProcess.LOGGER.log(Level.SEVERE, "Exception occurred while reading data from queue or while pushing data to mains server :: ", (Throwable)var2);
         }
      }

      private void readAndReplay() {
         ROProcess.LOGGER.log(Level.INFO, "Going to create a tailer and wait for the data!!");
         ExcerptTailer tailer = this.readQueue.createTailer("tailer");

         while (!Thread.currentThread().isInterrupted()) {
            DataMarshall myData = null;
            long index = 0L;

            try {
               try {
                  DocumentContext dc = tailer.readingDocument();
                  Throwable status = null;

                  try {
                     if (!dc.isPresent()) {
                        ROProcess.LOGGER.log(Level.FINE, "nothing here!! Going to wait for a minute");

                        try {
                           RollingResourcesCache cache = new RollingResourcesCache(this.readQueue.rollCycle(), this.readQueue.epoch(), File::new, File::getName);
                           Resource currentResource = cache.resourceFor(tailer.cycle());

                           try (Stream<Path> roPath = Files.list(ROProcess.this.ro_path)) {
                              roPath.sorted().filter(path -> {
                                 return !path.toFile().getName().startsWith(currentResource.path.getName()) && !path.getFileName().endsWith("metadata.cq4t");
                              }).forEach(path -> {
                                 ROProcess.LOGGER.log(Level.INFO, "Going to delete old file :: " + path);
                                 path.toFile().delete();
                              });
                           }
                        } catch (Exception var42) {
                           ROProcess.LOGGER.log(Level.SEVERE, "Exception occurred while deleting old peristed files!!", (Throwable)var42);
                        }

                        if (!MEHelper.isServerReadOnly()) {
                           Thread.currentThread().interrupt();
                        } else {
                           Thread.sleep(60000L);
                        }
                        continue;
                     }

                     index = dc.index();
                     myData = (DataMarshall)dc.wire().getValueIn().typedMarshallable();
                     ROProcess.LOGGER.log(Level.FINE, "Going to process data :: KEY :: {0} :: value :: {1}", new Object[]{myData.getKey(), myData.getValue()});
                  } catch (Throwable var43) {
                     status = var43;
                     throw var43;
                  } finally {
                     if (dc != null) {
                        if (status != null) {
                           try {
                              dc.close();
                           } catch (Throwable var38) {
                              status.addSuppressed(var38);
                           }
                        } else {
                           dc.close();
                        }
                     }
                  }
               } catch (InterruptedException var45) {
                  if (index > 0L) {
                     tailer.moveToIndex(index);
                  }

                  ROProcess.LOGGER.log(Level.WARNING, "Interrupted exception is thrown", (Throwable)var45);
                  continue;
               }

               Long oldIndex = index;
               index = tailer.index();
               tailer.moveToIndex(oldIndex);
               HttpDataSender.STATUS status = ROProcess.this.pushDataToDB(myData);
               if (status == HttpDataSender.STATUS.UPDATED) {
                  tailer.moveToIndex(index);
               }

               if (status == HttpDataSender.STATUS.SERVER_DOWN || status == HttpDataSender.STATUS.UNIQUEID_NOT_LOADED || status == HttpDataSender.STATUS.RETRY) {
                  ROProcess.LOGGER.log(Level.FINE, "server down || UNIQUEID mismatch");
                  Thread.sleep(300000L);
               }

               if (status == HttpDataSender.STATUS.UPDATE_FAILED) {
                  ROProcess.LOGGER.log(Level.WARNING, "Data updation is failed for :: {0}", myData.getValue());
                  tailer.moveToIndex(index);
               }

               if (status == HttpDataSender.STATUS.BAD_REQUEST) {
                  ROProcess.LOGGER.log(Level.INFO, "Going to wait for 5 minutes before retrying the request termed as bad request");
                  Thread.sleep(300000L);
                  ROProcess.LOGGER.log(Level.INFO, "Going to retry the request");
                  if (ROProcess.this.pushDataToDB(myData) == HttpDataSender.STATUS.UPDATED) {
                     ROProcess.LOGGER.log(Level.INFO, "Data is successfully updated!!");
                  } else {
                     ROProcess.LOGGER.log(Level.WARNING, "Request is termed as bad request for data :: {0} :: even after retry", myData.getValue());
                  }

                  tailer.moveToIndex(index);
               }
            } catch (InterruptedException var46) {
               ROProcess.LOGGER.log(Level.WARNING, "Interrupted exception is thrown", (Throwable)var46);
            }
         }
      }
   }

   private class StartUpListener implements MessageListener {
      private final Logger out = Logger.getLogger(ROProcess.StartUpListener.class.getName());

      public StartUpListener() {
         this.out.info("StartUpListener instance created");
      }

      public void onMessage(Object msgArg) {
         this.out.log(Level.INFO, "Startup notification received. Going to renew keys used for RO server communication");
         SelectQuery selectQuery = new SelectQueryImpl(Table.getTable("ROInfo"));
         selectQuery.addSelectColumn(Column.getColumn("ROInfo", "SERVER"));

         try (Stream<Record> ro_servers = Records.query(selectQuery).stream()) {
            ro_servers.forEach(ro_server -> {
               try {
                  ROUtil.createSecret(ro_server.getString("SERVER"));
               } catch (Exception var3x) {
                  this.out.log(Level.SEVERE, "Exception occured while updating ROSERVER keys", (Throwable)var3x);
                  throw new RuntimeException("Exception occured while updating ROSERVER keys", var3x);
               }
            });
         }

         ROProcess.this.isServerStarted = true;
      }
   }
}
