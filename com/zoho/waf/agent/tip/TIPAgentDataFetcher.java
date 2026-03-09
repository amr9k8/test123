package com.zoho.waf.agent.tip;

import com.adventnet.iam.security.SecurityFilterProperties;
import com.adventnet.iam.security.SecurityUtil;
import com.zoho.waf.agent.WAFAgentPeriodicScheduleTask;
import com.zoho.waf.util.IOUtil;
import java.io.File;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TIPAgentDataFetcher extends WAFAgentPeriodicScheduleTask {
   private static final Logger LOGGER = Logger.getLogger(TIPAgentDataFetcher.class.getName());

   public TIPAgentDataFetcher(String name, long scheduleTime) {
      super(name, scheduleTime);
   }

   @Override
   public void process() {
      LOGGER.log(Level.INFO, "TIPAgentData Fetcher Started");
      this.write();
      LOGGER.log(Level.INFO, "TIPAgentData Fetcher Completed");
   }

   private void write() {
      List<String> downloadedFiles = new ArrayList<>();

      for (Indicators ind : TIPAgentManager.getLoadedIndicators()) {
         String filePath = TIPAgentManager.getDirectoryPath() + ind.getIndicatorType() + ".bin";

         try {
            this.writeData(ind.getIndicatorType());
            this.rename(filePath);
            TIPAgentManager.setBufferReader(ind);
            downloadedFiles.add(ind.getIndicatorType());
         } catch (Exception var6) {
            LOGGER.log(Level.SEVERE, "Exception occured while updating tip agent data for {0} , Message : {1} ", new Object[]{ind.getIndicatorType(), var6});
         }
      }

      LOGGER.log(Level.INFO, "Binary File Updated for Indicators : {0} ", new Object[]{downloadedFiles});
   }

   private void writeData(String indicator) throws Exception {
      File dir = new File(TIPAgentManager.getDirectoryPath());
      if (!dir.exists()) {
         dir.mkdirs();
      }

      String url = generateUrl(indicator.toLowerCase());
      InputStream responseStream = TipAgentUtil.getResponseStream(url);
      File file = new File(TIPAgentConstants.TIP_AGENT_TEMP_FILE);
      Files.copy(responseStream, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
      IOUtil.close(responseStream);
   }

   private boolean rename(String filePath) {
      File tempFile = new File(TIPAgentConstants.TIP_AGENT_TEMP_FILE);
      File dataFile = new File(filePath);
      dataFile.delete();
      return tempFile.renameTo(dataFile);
   }

   public static String generateUrl(String indicator) throws Exception {
      String url;
      if (TIPAgentManager.isDev()) {
         url = "http://appsense.ct1.localzoho.com/tipAgent/downloadIndicator?indicatorType=" + indicator;
      } else {
         url = SecurityFilterProperties.getZohoSecurityServerHost()
            + "/tipAgent/downloadIndicator?indicatorType="
            + indicator
            + "&iscsignature="
            + SecurityUtil.sign();
      }

      return url;
   }
}
