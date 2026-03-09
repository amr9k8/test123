package com.zoho.mickey.tools;

import com.zoho.conf.Configuration;
import com.zoho.net.handshake.HandShakePacket;
import com.zoho.net.handshake.HandShakeServerMessageHandler;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RuntimePatchUpdaterListener implements HandShakeServerMessageHandler {
   private static final Logger LOGGER = Logger.getLogger(RuntimePatchUpdaterListener.class.getName());

   public String getResponseMessage(HandShakePacket handShakePacket) {
      String message = handShakePacket.getMessage();
      return message.startsWith("patchUpdater") ? "PATCH_UPDATER " + message.substring("patchUpdater".length()).trim() : "UNKNOWN_PING_MESSAGE";
   }

   public void responsePacketSent(HandShakePacket handShakePacket) {
      String message = handShakePacket.getMessage();
      if (message.startsWith("PATCH_UPDATER")) {
         try {
            String className = Configuration.getString("RuntimePatchUpdaterClass", "com.zoho.mickey.tools.RuntimePatchUpdaterImpl");
            RuntimePatchUpdater runtimeJarSwapper = (RuntimePatchUpdater)Thread.currentThread().getContextClassLoader().loadClass(className).newInstance();
            message = message.replace("PATCH_UPDATER ", "");
            if (message.isEmpty()) {
               throw new Exception("Arguments not supplied.");
            }

            if (message.trim().equalsIgnoreCase("swap")) {
               runtimeJarSwapper.loadPatches();
            } else if (message.trim().startsWith("revert")) {
               List<String> classesToRevert = null;
               if (message.split(" ").length > 0) {
                  classesToRevert = new ArrayList<>();

                  for (String thisClass : message.split(" ")) {
                     if (!thisClass.equalsIgnoreCase("revert")) {
                        classesToRevert.add(thisClass.trim());
                     }
                  }
               }

               LOGGER.log(Level.INFO, "Classes to be reverted ::: {0}", classesToRevert);
               runtimeJarSwapper.loadOriginalClasses(classesToRevert == null ? null : classesToRevert.toArray(new String[0]));
            } else if (message.trim().equalsIgnoreCase("reload")) {
               runtimeJarSwapper.reloadPatches();
            } else {
               LOGGER.log(Level.WARNING, "Message undefined :: {0}.", message);
            }
         } catch (Exception var10) {
            LOGGER.log(Level.SEVERE, var10.toString(), (Throwable)var10);
         }
      }
   }
}
