package com.zoho.waf.api.ma.client.clamav;

import com.zoho.waf.api.ma.FileInput;
import com.zoho.waf.api.ma.FileScanResult;
import com.zoho.waf.api.ma.MalwareScanFailureInfo;
import com.zoho.waf.api.ma.client.AntiMalwareClient;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.net.Socket;
import java.nio.channels.UnresolvedAddressException;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CLAMVendorAV extends AntiMalwareClient {
   private static final Logger LOGGER = Logger.getLogger(CLAMVendorAV.class.getName());
   private static final String SCAN_ENGINE_NAME = "ClamAV";
   private final CLAMAVConfiguration config;
   private transient Socket socket;
   private transient ClamAvInstrumentation clamAvInstruemntation;

   private CLAMVendorAV(CLAMAVConfiguration localConfig) {
      super("ClamAV");
      this.config = localConfig;
   }

   public static CLAMVendorAV getInstance(CLAMAVConfiguration localConfig) {
      return newNonPersistentInstance(localConfig);
   }

   public static CLAMVendorAV newNonPersistentInstance(CLAMAVConfiguration localConfig) {
      return new CLAMVendorAV(localConfig);
   }

   @Override
   protected FileScanResult init() {
      return this.initImpl(false);
   }

   @Override
   protected FileScanResult scanImpl(FileInput fileInput) {
      try {
         return this.scanImpl(fileInput, false);
      } catch (FileNotFoundException var3) {
         return FileScanResult.failed(MalwareScanFailureInfo.FailedCause.MALWARE_OTHER_FAILURE_CASES, var3.getMessage());
      }
   }

   @Override
   public void closeImpl() {
      try {
         if (this.socket != null && !this.socket.isClosed()) {
            this.socket.close();
         }
      } catch (IOException var2) {
         LOGGER.log(
            Level.WARNING,
            String.format(
               "ZohoSecurity ClamAV Host: %s and Port: %d. Socket connection to anti-virus host could not be closed ",
               this.config.getHost(),
               this.config.getPort()
            ),
            (Throwable)var2
         );
      }
   }

   private FileScanResult initImpl(boolean explicitNonPersistentScan) {
      try {
         this.socket = ClamAVMalwareScan.initScan(this.config);
         this.clamAvInstruemntation = ClamAVMalwareScan.getClamAvInstrumentation(this.config);
      } catch (IOException | UnresolvedAddressException var3) {
         LOGGER.log(
            Level.SEVERE,
            String.format(
               "ZohoSecurity ClamAV Host: %s and Port: %d. Could not create new connection to Clam AV server ", this.config.getHost(), this.config.getPort()
            ),
            (Throwable)var3
         );
         return FileScanResult.failed(
            MalwareScanFailureInfo.FailedCause.CONNECTION_FAILED, "Couldn't create new connection to Clam AV server " + var3.getMessage()
         );
      } catch (Exception var4) {
         LOGGER.log(
            Level.SEVERE,
            String.format(
               "ZohoSecurity ClamAV Host: %s and Port: %d. Exception occurs while initializing clam av ", this.config.getHost(), this.config.getPort()
            ),
            (Throwable)var4
         );
         return FileScanResult.failed(MalwareScanFailureInfo.FailedCause.MALWARE_OTHER_FAILURE_CASES, var4.getMessage());
      }

      return FileScanResult.completed();
   }

   private FileScanResult scanImpl(FileInput fileInput, boolean explicitNonPersistentScan) throws FileNotFoundException {
      return ClamAVMalwareScan.scanCall(fileInput.getContent(), this.socket, this.clamAvInstruemntation);
   }
}
