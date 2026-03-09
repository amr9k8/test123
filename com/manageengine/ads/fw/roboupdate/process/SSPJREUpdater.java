package com.manageengine.ads.fw.roboupdate.process;

import com.manageengine.ads.fw.roboupdate.process.preprocess.JREUpdater;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.apache.commons.io.FileUtils;

public class SSPJREUpdater extends JREUpdater {
   private static Logger logger = Logger.getLogger("SSPJREUpdater");

   public Properties preInstall(String version, String buildNo, String ppmLocation) {
      logger.log(Level.INFO, "SSPJREUpdater preinstall");
      removeJRECorrectorInWrapper();
      return new Properties();
   }

   public static void removeJRECorrectorInWrapper() {
      try {
         logger.log(Level.INFO, "going to add the ADSChangeJRE.bat");
         String homeDir = "..";
         String wrapperLocation = homeDir + File.separator + "conf" + File.separator + "wrapper.conf";
         List<String> wrapperData = FileUtils.readLines(new File(wrapperLocation), (String)null);
         List<String> jreCorrecotorData = new ArrayList<>();
         boolean writeToFile = false;
         jreCorrecotorData.add("wrapper.event.jvm_prelaunch.command.argv.1=.." + File.separator + "bin" + File.separator + "jreCorrector.bat");
         jreCorrecotorData.add("wrapper.event.jvm_prelaunch.command.argv.1=\".." + File.separator + "bin" + File.separator + "jreCorrector.bat\"");
         jreCorrecotorData.add(
            "wrapper.event.jvm_prelaunch.command.argv.1=\".." + File.separator + "bin" + File.separator + "adsf" + File.separator + "ADSChangeJRE.bat\""
         );
         jreCorrecotorData.add(
            "wrapper.event.jvm_prelaunch.command.argv.1=.." + File.separator + "bin" + File.separator + "adsf" + File.separator + "ADSChangeJRE.bat"
         );
         List<String> wrapperContent = new ArrayList<>(wrapperData);

         for (int i = 0; i < wrapperData.size(); i++) {
            String line = wrapperData.get(i).trim();
            if (jreCorrecotorData.contains(line)) {
               wrapperContent.remove(line);
               writeToFile = true;
            }
         }

         if (writeToFile) {
            FileUtils.writeLines(new File(wrapperLocation), (String)null, wrapperContent);
         }

         logger.log(Level.INFO, "Removed Jre Corrector for wrapper");
      } catch (Exception var8) {
         logger.log(Level.SEVERE, ":: Exception while trying to remove jre connector from wrapper file :: ", var8.getMessage());
      }
   }
}
