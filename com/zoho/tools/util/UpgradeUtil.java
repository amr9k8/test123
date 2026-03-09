package com.zoho.tools.util;

import com.adventnet.tools.update.UpdateManagerUtil;
import com.adventnet.tools.update.XmlData;
import com.adventnet.tools.update.installer.ConsoleOut;
import com.adventnet.tools.update.installer.CustomPatchStateTracker;
import com.adventnet.tools.update.installer.PatchInstallationState;
import com.adventnet.tools.update.installer.PatchInstallationStateTracker;
import com.adventnet.tools.update.installer.UpdateManager;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JDialog;
import javax.swing.JLabel;

public class UpgradeUtil {
   private static final Logger LOGGER = Logger.getLogger(UpgradeUtil.class.getName());

   public static void showMessageOnClient(String message, int watitimeInMilliseconds) {
      if (UpdateManager.isGUI()) {
         StringBuilder sb = new StringBuilder();
         sb.append("<html>");
         String[] splitString = message.split("\\.");

         for (int n = 0; n < splitString.length; n++) {
            sb.append(splitString[n].trim()).append(".");
            if (n < splitString.length - 1) {
               sb.append("<br/>");
            }
         }

         sb.append("</html>");
         JDialog jd = new JDialog();
         jd.setDefaultCloseOperation(0);
         jd.setResizable(false);
         jd.setSize(700, 100);
         jd.setLocationRelativeTo(UpdateManagerUtil.getParent());
         jd.setTitle("Update Manager");
         JLabel jl = new JLabel(sb.toString(), 0);
         jd.add(jl);
         jd.setVisible(true);

         try {
            if (watitimeInMilliseconds < 1) {
               watitimeInMilliseconds = 3000;
            }

            Thread.sleep(watitimeInMilliseconds);
         } catch (InterruptedException var7) {
         }

         jd.dispose();
      } else {
         ConsoleOut.println("\n\n" + message + "\n");
      }
   }

   public static void extractFileFromPatch(InputStream is, String filePath) throws IOException {
      new File(filePath).getParentFile().mkdirs();

      try (FileOutputStream fos = new FileOutputStream(filePath)) {
         int length = 0;
         byte[] dataRead = new byte[10240];

         while (length != -1) {
            length = is.read(dataRead);
            if (length == -1) {
               break;
            }

            fos.write(dataRead, 0, length);
         }
      }
   }

   public static void notifyStatus(Path patchFilePath, XmlData infXmlData, PatchInstallationState installationState) {
      PatchInstallationStateTracker trackerInstance = null;
      CustomPatchStateTracker customPatchStateTracker = infXmlData.getCustomPatchStateTracker();
      if (customPatchStateTracker != null) {
         try {
            trackerInstance = customPatchStateTracker.getTrackerInstance(patchFilePath);
         } catch (Exception var7) {
            LOGGER.log(Level.SEVERE, "Problem while creating patch installation tracker instance", (Throwable)var7);
            throw new IllegalArgumentException(var7);
         }

         trackerInstance.onNotify(patchFilePath.toString(), installationState);

         try {
            customPatchStateTracker.cleanup();
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, "Problem while closing the Classloader loaded for updating the status", (Throwable)var6);
         }
      }
   }
}
