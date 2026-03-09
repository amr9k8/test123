package com.adventnet.tools.update.installer;

import com.adventnet.tools.update.UpdateManagerUtil;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.logging.Level;
import java.util.logging.Logger;

public class UpdateManagerConfUtil {
   private static Logger out = Logger.getLogger(UpdateManagerConfUtil.class.getName());

   public static void setProperty(String confPath, String propertyName, String propertyValue) {
      try {
         if ((propertyName.equals("ProductVersion") || propertyName.equals("Edition") || propertyName.equals("Language")) && !canSetReadmeProperty()) {
            out.warning(
               "The property "
                  + propertyName
                  + " set in update_conf.xml can be used in criteria for fetching readme files. These properties will not be considered for getting readme"
                  + " file as they are already set. Hint :: Set those conditions from patcValidator or StateTracker. "
            );
         }

         new UpdateManagerParser(confPath).setProperty(propertyName, propertyValue);
      } catch (Exception var4) {
         out.log(Level.WARNING, "Some exception occurred while updating general properties to update_conf.xml file", (Throwable)var4);
      }
   }

   private static boolean canSetReadmeProperty() {
      String patchVersion = "";
      String patchPath = UpdateManager.getPatchPath();
      if (patchPath != null && !patchPath.isEmpty()) {
         patchVersion = UpdateManagerUtil.getInfXmlData(patchPath).getPatchVersion();
      }

      return Files.exists(Paths.get(UpdateManagerUtil.getHomeDirectory(), "Patch", patchVersion, "readMeVersion.props"));
   }
}
