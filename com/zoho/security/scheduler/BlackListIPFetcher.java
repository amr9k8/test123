package com.zoho.security.scheduler;

import com.adventnet.iam.security.IPUtil;
import com.adventnet.iam.security.SecurityFilterProperties;
import com.adventnet.iam.security.SecurityUtil;
import com.zoho.security.agent.HttpCall;
import com.zoho.security.util.HashUtil;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Timer;
import java.util.TimerTask;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;
import org.json.JSONTokener;
import org.roaringbitmap.longlong.Roaring64NavigableMap;

public class BlackListIPFetcher extends TimerTask {
   private static final Logger LOGGER = Logger.getLogger(BlackListIPFetcher.class.getName());
   private static final String APPSENSE_BLACKLIST_IP_FETCH_URI = "/appsense/tip/ipcategory";
   private static final long TIME_INTERVAL_IN_MILLIS = 1800000L;
   private static final long DELAY_IN_MILLIS = 30000L;
   private static final String TOR_EXIT_NODE = "TOR_EXIT_NODE";
   private static Timer timer;
   private static String latestStreamHash = null;

   public static synchronized void schedule() {
      timer = new Timer("BlackListIPFetcher");
      timer.schedule(new BlackListIPFetcher(), 30000L, 1800000L);
      LOGGER.log(Level.INFO, "Timer task 'BlackListIPFetcher' scheduled with delay (ms) : {0} & time interval (ms) : {1}", new Object[]{30000L, 1800000L});
   }

   @Override
   public void run() {
      long startTime = System.currentTimeMillis();

      try {
         this.fetchBlacklistedIPsFromAppSense();
      } catch (IOException var5) {
         LOGGER.log(Level.SEVERE, "Error occurred while fetching tor IPs from appsense : {0}", var5.getMessage());
      } catch (Exception var6) {
         LOGGER.log(Level.SEVERE, "Error occurred while storing tor IPs in memory : {0}", var6.getMessage());
      }

      long sizeInBytes = SecurityUtil.torIPBitMap != null ? SecurityUtil.torIPBitMap.getLongSizeInBytes() : 0L;
      LOGGER.log(
         Level.INFO,
         "Timer task 'BlackListIPFetcher' execution time (ms): {0}, Size (bytes): {1}",
         new Object[]{System.currentTimeMillis() - startTime, sizeInBytes}
      );
   }

   private void fetchBlacklistedIPsFromAppSense() throws Exception {
      LOGGER.log(Level.INFO, "Timer task {0} started ", BlackListIPFetcher.class.getName());

      String iscSignature;
      try {
         iscSignature = SecurityUtil.sign();
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Error occurred while generating iscsignature to fetch tor IPs : {0}", var9.getMessage());
         return;
      }

      String blackListIPFetchURL = SecurityFilterProperties.getZohoSecurityServerHost() + "/appsense/tip/ipcategory";
      HttpCall httpCall = new HttpCall(blackListIPFetchURL, "GET");
      httpCall.addHeader("Authorization", "SystemAuth " + iscSignature);
      httpCall.setConnectTimeout(10000);
      httpCall.setReadTimeout(10000);
      int statusCode = httpCall.getResponseCode();
      if (statusCode == 200) {
         InputStream inStream = httpCall.getResponseStream();
         if (inStream == null) {
            LOGGER.log(Level.SEVERE, "Blacklisted tor IPs fetched from appsense is null");
         } else {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            this.copy(inStream, baos);
            byte[] bytes = baos.toByteArray();
            String incomingStreamHash = HashUtil.computeHash(new ByteArrayInputStream(bytes));
            if (latestStreamHash != null && latestStreamHash.equals(incomingStreamHash)) {
               LOGGER.log(Level.INFO, "Both the latest & incoming contents are same so ignoring content update");
            } else {
               latestStreamHash = incomingStreamHash;
               this.storeIPInMemory(new ByteArrayInputStream(bytes));
            }
         }
      } else {
         LOGGER.log(Level.SEVERE, "Request to get the blacklisted tor IPs from appsense failed with status code : {0}", statusCode);
      }
   }

   private void storeIPInMemory(InputStream inStream) {
      JSONObject jsonObj = new JSONObject(new JSONTokener(inStream));
      if (jsonObj.has("TOR_EXIT_NODE")) {
         JSONArray torIPsArray = (JSONArray)jsonObj.get("TOR_EXIT_NODE");
         Roaring64NavigableMap tempTorIPBitMap = new Roaring64NavigableMap();

         for (int i = 0; i < torIPsArray.length(); i++) {
            String ipAddress = torIPsArray.get(i).toString();
            if (IPUtil.isValidIPv4(ipAddress)) {
               long address = IPUtil.IP_LONG(ipAddress);
               tempTorIPBitMap.add(new long[]{address});
            }
         }

         if (!tempTorIPBitMap.isEmpty()) {
            SecurityUtil.torIPBitMap = tempTorIPBitMap;
         }
      }
   }

   private void copy(InputStream in, OutputStream out) throws IOException {
      byte[] buffer = new byte[8192];

      try {
         int n = 0;

         while ((n = in.read(buffer)) != -1) {
            out.write(buffer, 0, n);
         }
      } finally {
         if (in != null) {
            in.close();
         }

         if (out != null) {
            out.close();
         }
      }
   }

   public static void cancelTask() {
      if (timer != null) {
         timer.cancel();
         LOGGER.log(Level.INFO, "Timer task 'BlackListIPFetcher' cancelled");
      }
   }
}
