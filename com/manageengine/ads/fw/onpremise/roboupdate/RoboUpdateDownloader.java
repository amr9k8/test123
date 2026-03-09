package com.manageengine.ads.fw.onpremise.roboupdate;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.URL;
import java.net.URLConnection;
import java.net.Proxy.Type;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.mail.internet.MimeUtility;
import javax.net.ssl.HttpsURLConnection;
import org.json.JSONObject;

public class RoboUpdateDownloader extends Thread {
   JSONObject proxySettings = null;
   private Properties patchDetails;
   private String filePath = null;
   private boolean downloadStatus = false;
   private Logger logger = Logger.getLogger("ADSLogger");

   public RoboUpdateDownloader() {
   }

   public boolean getDownloadStatus() {
      return this.downloadStatus;
   }

   public void setDownloadStatus(boolean downloadStatus) {
      this.downloadStatus = downloadStatus;
   }

   public String getFilePath() {
      return this.filePath;
   }

   public RoboUpdateDownloader(Properties patchDetails) {
      this.patchDetails = patchDetails;
   }

   @Override
   public void run() {
      try {
         this.doAction(this.patchDetails);
      } catch (Exception var2) {
         this.logger.log(Level.INFO, " ", (Throwable)var2);
      }
   }

   public void setProxy(JSONObject proxySettings) {
      this.proxySettings = proxySettings;
   }

   public void doAction(Properties patchDetails) throws Exception {
      URLConnection connection = null;
      FileOutputStream outputStream = null;
      File ppmFile = null;
      InputStream inputStream = null;
      String ppmName = null;
      String folder = patchDetails.get("PATCH_LOCATION") != null ? (String)patchDetails.get("PATCH_LOCATION") : "/Patch/Roboupdate";
      folder = RoboUpdateUtil.createFolder(folder);

      try {
         String httpAddress = patchDetails.get("PPM_URL") != null ? (String)patchDetails.get("PPM_URL") : (String)patchDetails.get("PATCH_URL");
         URL url = new URL(httpAddress);
         String protocolType = url.getProtocol();
         if (this.proxySettings != null && this.proxySettings.length() > 0) {
            Proxy proxy = new Proxy(
               Type.HTTP, new InetSocketAddress((String)this.proxySettings.get("SERVER_NAME"), Integer.parseInt(this.proxySettings.get("PORT").toString()))
            );
            if (protocolType.equals("http")) {
               connection = (HttpURLConnection)url.openConnection(proxy);
            } else {
               connection = (HttpsURLConnection)url.openConnection(proxy);
            }

            if (this.proxySettings.has("USER_NAME")) {
               String encodedUserPwd = MimeUtility.encodeText((String)this.proxySettings.get("USER_NAME") + ":" + (String)this.proxySettings.get("PASSWORD"));
               connection.setRequestProperty("Proxy-Authorization", "Basic " + encodedUserPwd);
            }
         } else if (protocolType.equals("http")) {
            connection = (HttpURLConnection)url.openConnection();
         } else {
            connection = (HttpsURLConnection)url.openConnection();
         }

         connection.setReadTimeout(10000);
         connection.setConnectTimeout(30000);
         ppmName = httpAddress.substring(httpAddress.lastIndexOf("/") + 1, httpAddress.length());
         ppmFile = new File(folder, ppmName);

         try {
            outputStream = new FileOutputStream(ppmFile);
         } catch (FileNotFoundException var17) {
            RoboUpdateUtil.setPatchFolderPermission();
            folder = RoboUpdateUtil.createFolder(folder);
            ppmFile = new File(folder, ppmName);
            outputStream = new FileOutputStream(ppmFile);
         }

         inputStream = connection.getInputStream();
         int bytesRead = 0;
         byte[] buffer = new byte[153600];

         while ((bytesRead = inputStream.read(buffer)) != -1) {
            outputStream.write(buffer, 0, bytesRead);
         }

         this.logger.log(Level.INFO, "Successfully downloaded the patch and stored in " + folder + " folder");
         this.downloadStatus = true;
         this.filePath = folder + File.separator + ppmName;
      } catch (Exception var18) {
         this.logger.log(Level.INFO, " ", (Throwable)var18);
         throw new Exception(var18);
      } finally {
         if (inputStream != null) {
            inputStream.close();
         }

         if (outputStream != null) {
            outputStream.close();
            if (!this.downloadStatus && ppmFile != null && ppmFile.exists()) {
               ppmFile.delete();
            }
         }

         if (connection != null) {
            connection = null;
         }
      }
   }
}
