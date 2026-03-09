package com.zoho.mickey.tools;

import com.adventnet.persistence.internal.AppResources;
import com.zoho.conf.Configuration;
import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.logging.Level;
import java.util.logging.Logger;

public class FixesWatcher implements Runnable {
   private static final Logger LOGGER = Logger.getLogger(FixesWatcher.class.getName());

   @Override
   public void run() {
      Path fixesPath = Paths.get(AppResources.SERVER_HOME + File.separator + "fixes");
      RuntimePatchUpdater runtimePatchUpdaterInstance = null;

      try {
         Class<?> runtimePatchUpdaterClass = Thread.currentThread()
            .getContextClassLoader()
            .loadClass(Configuration.getString("patchUpdater.runtimePatchUpdaterClass", "com.zoho.mickey.tools.RuntimePatchUpdaterImpl"));
         runtimePatchUpdaterInstance = (RuntimePatchUpdater)runtimePatchUpdaterClass.newInstance();
      } catch (InstantiationException | ClassNotFoundException | IllegalAccessException var17) {
         LOGGER.log(Level.SEVERE, var17.toString(), (Throwable)var17);
      }

      try (WatchService fixesWatchService = fixesPath.getFileSystem().newWatchService()) {
         fixesPath.register(fixesWatchService, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_MODIFY);
         boolean fjarAdded = false;

         while (true) {
            WatchKey fixesWatchKey = fixesWatchService.take();

            for (WatchEvent<?> event : fixesWatchKey.pollEvents()) {
               if (event.kind() == StandardWatchEventKinds.ENTRY_CREATE && event.context().toString().endsWith(".fjar")) {
                  fjarAdded = true;
               }
            }

            if (fjarAdded) {
               LOGGER.info("fjar(s) added in fixes directory.");
               runtimePatchUpdaterInstance.loadPatches();
               fjarAdded = false;
            }

            fixesWatchKey.reset();
         }
      } catch (Exception var20) {
         LOGGER.log(Level.SEVERE, var20.toString(), (Throwable)var20);
      }
   }
}
