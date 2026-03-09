package com.zoho.mickey.tools;

import com.adventnet.mfw.service.Service;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.internal.AppResources;
import com.zoho.conf.Configuration;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.logging.Level;
import java.util.logging.Logger;

public class PatchUpdaterService implements Service {
   private static final Logger OUT = Logger.getLogger(PatchUpdaterService.class.getName());

   public void create(DataObject dataObject) {
   }

   public void start() {
      if (Boolean.parseBoolean(Configuration.getString("patchupdater.autoinvoke", "false"))) {
         Path fixesDirectory = Paths.get(AppResources.SERVER_HOME, "fixes");
         if (!Files.isDirectory(fixesDirectory)) {
            OUT.log(Level.SEVERE, "Creating fixes directory :: {0}", new File(fixesDirectory.toString()).mkdir());
         }

         Thread t = new Thread(new FixesWatcher(), "fixesWatcher");
         t.setDaemon(true);
         t.start();
         OUT.log(Level.INFO, "Directory monitoring engaged on fixes directory.");
      } else {
         OUT.log(Level.INFO, "Directory monitoring on fixes directory is not enabled.");
      }
   }

   public void stop() {
   }

   public void destroy() {
   }
}
