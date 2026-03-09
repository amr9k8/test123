package com.manageengine.ads.fw.mobile.mpns;

import com.eatthepath.pushy.apns.ApnsClient;
import com.eatthepath.pushy.apns.ApnsClientBuilder;
import java.io.File;
import java.io.IOException;
import java.util.concurrent.ExecutionException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class ApnsClientProvider {
   private static Logger logger = Logger.getLogger("ADSLogger");
   private static long shutDownDelay = 3600000L;
   private volatile Thread shutdownThread = null;
   private volatile ApnsClient apnsClient = null;
   private static volatile ApnsClientProvider pushClientProviderInstance = null;
   private static volatile ApnsClientProvider mdmPushClientProviderInstance = null;
   private static final String PUSH_CLIENT_INSTANCE = "PUSH_CLIENT";
   private static final String MDM_PUSH_CLIENT_INSTANCE = "MDM_PUSH_CLIENT";
   private String name;
   private String certPath;
   private String certPassword;

   private ApnsClientProvider() {
   }

   public static ApnsClientProvider getInstance(String certPath, String certPassword) throws ApnsClientProvider.KeystoreException {
      if (pushClientProviderInstance == null) {
         synchronized (ApnsClientProvider.class) {
            if (pushClientProviderInstance == null) {
               pushClientProviderInstance = new ApnsClientProvider();
               pushClientProviderInstance.setAttributes("PUSH_CLIENT", certPath, certPassword);
            }
         }
      }

      return pushClientProviderInstance;
   }

   public static ApnsClientProvider getMdmInstance(String certPath, String certPassword) throws ApnsClientProvider.KeystoreException {
      if (mdmPushClientProviderInstance == null) {
         synchronized (ApnsClientProvider.class) {
            if (mdmPushClientProviderInstance == null) {
               mdmPushClientProviderInstance = new ApnsClientProvider();
               mdmPushClientProviderInstance.setAttributes("MDM_PUSH_CLIENT", certPath, certPassword);
            }
         }
      }

      return mdmPushClientProviderInstance;
   }

   private void setAttributes(String name, String certPath, String certPassword) {
      this.name = name;
      this.certPath = certPath;
      this.certPassword = certPassword;
   }

   public ApnsClient getClient() throws ApnsClientProvider.KeystoreException {
      this.killRunningShutdownThread();
      if (this.apnsClient == null) {
         this.createClient(this.certPath, this.certPassword);
      }

      return this.apnsClient;
   }

   private void createClient(String certPath, String certPassword) throws ApnsClientProvider.KeystoreException {
      if (this.apnsClient == null) {
         try {
            File certFile = new File(certPath);
            this.apnsClient = new ApnsClientBuilder().setApnsServer("api.push.apple.com").setClientCredentials(certFile, certPassword).build();
            logger.log(Level.INFO, "Created a new " + this.name + "...");
         } catch (IOException var4) {
            throw new ApnsClientProvider.KeystoreException(var4);
         }
      }
   }

   private void killRunningShutdownThread() {
      if (this.shutdownThread != null && this.shutdownThread.isAlive()) {
         this.shutdownThread.interrupt();

         while (this.shutdownThread.isAlive()) {
         }

         logger.log(Level.INFO, "Interrupted " + this.name + " Shutdown...");
      }
   }

   public synchronized void initiateClientShutDown() {
      Runnable shutDownRunnable = () -> {
         try {
            Thread.sleep(shutDownDelay);
         } catch (InterruptedException var3) {
            return;
         }

         try {
            this.apnsClient.close().get();
            this.apnsClient = null;
            logger.log(Level.INFO, "Destroyed " + this.name + "...");
         } catch (InterruptedException | ExecutionException var2) {
            var2.printStackTrace();
         }
      };
      this.killRunningShutdownThread();
      this.shutdownThread = new Thread(shutDownRunnable);
      this.shutdownThread.start();
      logger.log(Level.INFO, "Initiated " + this.name + " shutdown...");
   }

   public static class CommunicationException extends Exception {
      public CommunicationException(Throwable e) {
         super(e);
      }

      public CommunicationException(String s) {
         super(s);
      }
   }

   public static class KeystoreException extends Exception {
      public KeystoreException(Throwable e) {
         super(e);
      }

      public KeystoreException(String s) {
         super(s);
      }
   }
}
