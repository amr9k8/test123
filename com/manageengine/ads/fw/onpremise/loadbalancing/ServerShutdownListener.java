package com.manageengine.ads.fw.onpremise.loadbalancing;

import com.adventnet.mfw.message.MessageListener;
import com.manageengine.ads.fw.util.CommonUtil;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ServerShutdownListener implements MessageListener {
   public void onMessage(Object o) {
      if (ClusterUtil.isPrimaryNode() && "true".equals(ClusterUtil.getClusterParam("SHUTDOWN_DB"))) {
         BufferedInputStream bis = null;
         ProcessBuilder processBuilder = new ProcessBuilder("net", "stop", ClusterUtil.getPGSQLServiceName());

         try {
            Process process = processBuilder.start();
            process.waitFor();
            InputStream inputStream = process.getInputStream();
            bis = new BufferedInputStream(inputStream);
            int size = bis.available();
            byte[] data = new byte[size];
            bis.read(data);
            String str = new String(data);
            Logger.getLogger("ADSLogger").log(Level.INFO, "Stopping PGSQL - " + str);
         } catch (InterruptedException | IOException var12) {
            Logger.getLogger("ADSLogger").log(Level.INFO, "Error in stopping service", (Throwable)var12);
         } finally {
            CommonUtil.closeSilently(new AutoCloseable[]{bis});
         }
      }
   }
}
